package com.example.overlay

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.RielzGameBoostApp
import com.example.data.local.RielzPrefsState
import com.example.data.model.OverlayControlSnapshot
import com.example.service.EmergencyRestoreReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pure Native View Foreground Service hosting:
 * 1. Compact Floating Telemetry HUD pill (draggable)
 * 2. Edge Sidebar Cockpit (brightness via Shizuku, media volume via AudioManager always, RAM Purge, AFK Dim, Crosshair, Emergency Restore)
 * 3. Ultra-lightweight Crosshair View
 * 4. Backup Watchdog: takes over real telemetry sampling if MainViewModel snapshot is stale > 3.5s
 */
class FloatingHudService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager
    private lateinit var afkController: AfkDimOverlayController

    private var hudPillView: TextView? = null
    private var hudPillParams: WindowManager.LayoutParams? = null
    private var edgeHandleView: TextView? = null
    private var edgeHandleParams: WindowManager.LayoutParams? = null
    private var sidebarPanelView: LinearLayout? = null
    private var sidebarParams: WindowManager.LayoutParams? = null
    private var crosshairView: CrosshairNativeView? = null

    private var sidebarFpsLabel: TextView? = null
    private var sidebarTempLabel: TextView? = null
    private var sidebarBrightnessStatus: TextView? = null
    private var brightnessSeekBar: SeekBar? = null
    private var volumeSeekBar: SeekBar? = null

    private var latestSnapshot: OverlayControlSnapshot = OverlayControlSnapshot()
    private var isSidebarExpanded = false
    private var edgeSidebarEnabled = true
    private var sidebarOnRight = true
    private var antiBurnInEnabled = true
    private var crosshairEnabled = false
    private var crosshairColor = Color.parseColor("#38BDF8")
    private var crosshairSizeDp = 18

    private val watchdogRunnable = object : Runnable {
        override fun run() {
            val staleMs = System.currentTimeMillis() - latestSnapshot.timestampMs
            if (staleMs > 3500L) {
                runBackupWatchdogSample()
            } else {
                refreshOverlayUi(latestSnapshot)
            }
            mainHandler.postDelayed(this, 2500L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        afkController = AfkDimOverlayController(this)
        isRunning = true

        createNotificationChannels()
        startForegroundSafe()

        loadLocalPrefs()
        if (canDrawOverlays()) {
            attachHudPill()
            if (edgeSidebarEnabled) attachEdgeHandle()
            if (crosshairEnabled) attachCrosshair()
        }

        mainHandler.postDelayed(watchdogRunnable, 2500L)
        activeInstanceSnapshotListener = { snap ->
            mainHandler.post {
                latestSnapshot = snap
                refreshOverlayUi(snap)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && intent.getBooleanExtra(EXTRA_HAS_PREFS, false)) {
            applyAndSavePrefsFromIntent(intent)
        }
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW_AFK_DIM -> {
                if (canDrawOverlays()) {
                    afkController.show(latestSnapshot, antiBurnInEnabled)
                }
            }
            ACTION_HIDE_AFK_DIM -> afkController.dismiss()
            ACTION_TOGGLE_CROSSHAIR -> {
                crosshairEnabled = !crosshairEnabled
                saveLocalPrefs()
                if (crosshairEnabled && canDrawOverlays()) {
                    attachCrosshair()
                } else {
                    detachCrosshair()
                }
            }
            ACTION_RELOAD_PREFS -> {
                loadLocalPrefs()
                detachCrosshair()
                if (crosshairEnabled && canDrawOverlays()) attachCrosshair()
                detachEdgeHandle()
                if (edgeSidebarEnabled && canDrawOverlays()) attachEdgeHandle()
            }
            null -> {
                // START_STICKY restart or plain start: ensure views are attached using local cache
                loadLocalPrefs()
                if (canDrawOverlays()) {
                    attachHudPill()
                    detachEdgeHandle()
                    if (edgeSidebarEnabled) attachEdgeHandle()
                    detachCrosshair()
                    if (crosshairEnabled) attachCrosshair()
                }
            }
        }
        return START_STICKY
    }

    private fun loadLocalPrefs() {
        val sp = getSharedPreferences(HUD_PREFS_NAME, Context.MODE_PRIVATE)
        edgeSidebarEnabled = sp.getBoolean(EXTRA_EDGE_SIDEBAR, true)
        sidebarOnRight = sp.getBoolean(EXTRA_SIDEBAR_RIGHT, true)
        antiBurnInEnabled = sp.getBoolean(EXTRA_ANTI_BURN_IN, true)
        crosshairEnabled = sp.getBoolean(EXTRA_CROSSHAIR_ENABLED, false)
        val hex = sp.getString(EXTRA_CROSSHAIR_COLOR, "#38BDF8") ?: "#38BDF8"
        crosshairColor = runCatching { Color.parseColor(hex) }.getOrDefault(Color.parseColor("#38BDF8"))
        crosshairSizeDp = sp.getInt(EXTRA_CROSSHAIR_SIZE, 18)
    }

    private fun saveLocalPrefs(crosshairHex: String? = null) {
        val sp = getSharedPreferences(HUD_PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putBoolean(EXTRA_EDGE_SIDEBAR, edgeSidebarEnabled)
            .putBoolean(EXTRA_SIDEBAR_RIGHT, sidebarOnRight)
            .putBoolean(EXTRA_ANTI_BURN_IN, antiBurnInEnabled)
            .putBoolean(EXTRA_CROSSHAIR_ENABLED, crosshairEnabled)
            .putInt(EXTRA_CROSSHAIR_SIZE, crosshairSizeDp)
            .apply {
                if (crosshairHex != null) putString(EXTRA_CROSSHAIR_COLOR, crosshairHex)
            }
            .apply()
    }

    private fun applyAndSavePrefsFromIntent(intent: Intent) {
        edgeSidebarEnabled = intent.getBooleanExtra(EXTRA_EDGE_SIDEBAR, edgeSidebarEnabled)
        sidebarOnRight = intent.getBooleanExtra(EXTRA_SIDEBAR_RIGHT, sidebarOnRight)
        antiBurnInEnabled = intent.getBooleanExtra(EXTRA_ANTI_BURN_IN, antiBurnInEnabled)
        crosshairEnabled = intent.getBooleanExtra(EXTRA_CROSSHAIR_ENABLED, crosshairEnabled)
        val hex = intent.getStringExtra(EXTRA_CROSSHAIR_COLOR) ?: "#38BDF8"
        crosshairColor = runCatching { Color.parseColor(hex) }.getOrDefault(Color.parseColor("#38BDF8"))
        crosshairSizeDp = intent.getIntExtra(EXTRA_CROSSHAIR_SIZE, crosshairSizeDp)
        saveLocalPrefs(hex)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        activeInstanceSnapshotListener = null
        mainHandler.removeCallbacks(watchdogRunnable)
        serviceScope.cancel()
        afkController.dismiss()
        detachSidebar()
        detachEdgeHandle()
        detachHudPill()
        detachCrosshair()
        super.onDestroy()
    }

    private fun runBackupWatchdogSample() {
        val app = application as RielzGameBoostApp
        serviceScope.launch(Dispatchers.IO) {
            val ram = app.container.telemetryReader.readRam()
            val bat = app.container.telemetryReader.readBattery()
            val (fgPkg, _) = app.container.telemetryReader.detectForegroundPackage()
            val launchers = app.container.ramPurgeEngine.resolveLauncherPackages()
            val targetPkg = fgPkg?.takeIf { it != packageName && it !in launchers }
            val fps = app.container.fpsEngine.sample(targetPkg, packageName)
            val snap = OverlayControlSnapshot(
                fpsLabel = fps.avgFps?.let { String.format("%.0f", it) } ?: "N/A",
                fpsSource = fps.source,
                ramPercent = ram.usedPercent,
                batteryTempC = bat.tempCelsius,
                batteryPercent = bat.levelPercent,
                activeGameLabel = targetPkg,
                isShizukuConnected = app.container.shizukuBridge.status.value.isOperational,
                isSuperLowRam = ram.usedPercent >= 82,
                isThermalWarning = (bat.tempCelsius ?: 0f) >= 43f,
                timestampMs = System.currentTimeMillis()
            )
            mainHandler.post {
                latestSnapshot = snap
                refreshOverlayUi(snap)
            }
        }
    }

    private fun refreshOverlayUi(snap: OverlayControlSnapshot) {
        val tempStr = snap.batteryTempC?.let { String.format("%.1f°", it) } ?: "—"
        val fpsText = if (snap.fpsLabel == "N/A") snap.fpsSource else "${snap.fpsLabel} ${snap.fpsSource}"
        hudPillView?.apply {
            text = "$fpsText  •  ${snap.ramPercent}%  •  $tempStr"
            background = OverlayDrawableCache.hudPill(snap.isThermalWarning)
        }
        sidebarFpsLabel?.text = if (snap.fpsLabel == "N/A") {
            "FPS: — (${snap.fpsSource})"
        } else {
            "FPS: ${snap.fpsLabel} (${snap.fpsSource})"
        }
        sidebarTempLabel?.text = "RAM ${snap.ramPercent}% • Baterai ${snap.batteryPercent ?: 0}% • $tempStr"
        sidebarBrightnessStatus?.text = if (snap.isShizukuConnected) {
            "Kecerahan (Shizuku)"
        } else {
            "Kecerahan (NO_SHIZUKU)"
        }
        if (afkController.isShowing) {
            afkController.update(snap)
        }
    }

    private fun attachHudPill() {
        if (hudPillView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(48)
        }

        val pill = TextView(this).apply {
            background = OverlayDrawableCache.hudPill(false)
            setTextColor(Color.parseColor("#E0F2FE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            text = "Rielz HUD"
            var initX = 0
            var initY = 0
            var touchX = 0f
            var touchY = 0f
            var moved = false
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        initX = params.x
                        initY = params.y
                        touchX = e.rawX
                        touchY = e.rawY
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - touchX).toInt()
                        val dy = (e.rawY - touchY).toInt()
                        if (abs(dx) > 6 || abs(dy) > 6) moved = true
                        params.x = initX + dx
                        params.y = initY + dy
                        runCatching { windowManager.updateViewLayout(v, params) }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) toggleSidebar()
                        true
                    }
                    else -> false
                }
            }
        }
        hudPillView = pill
        hudPillParams = params
        runCatching { windowManager.addView(pill, params) }
    }

    private fun detachHudPill() {
        hudPillView?.let { runCatching { windowManager.removeView(it) } }
        hudPillView = null
        hudPillParams = null
    }

    private fun attachEdgeHandle() {
        if (edgeHandleView != null) return
        val params = WindowManager.LayoutParams(
            dp(10),
            dp(76),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (sidebarOnRight) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            y = -dp(40)
        }

        val handle = TextView(this).apply {
            background = OverlayDrawableCache.edgeHandle()
            contentDescription = "Buka Edge Sidebar Cockpit"
            setOnClickListener { toggleSidebar() }
        }
        edgeHandleView = handle
        edgeHandleParams = params
        runCatching { windowManager.addView(handle, params) }
    }

    private fun detachEdgeHandle() {
        edgeHandleView?.let { runCatching { windowManager.removeView(it) } }
        edgeHandleView = null
        edgeHandleParams = null
    }

    private fun toggleSidebar() {
        if (isSidebarExpanded) detachSidebar() else attachSidebar()
    }

    private fun attachSidebar() {
        if (sidebarPanelView != null || !canDrawOverlays()) return
        val params = WindowManager.LayoutParams(
            dp(236),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (sidebarOnRight) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            x = dp(12)
        }

        val app = application as RielzGameBoostApp

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = OverlayDrawableCache.sidebarPanel()
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "RIELZ COCKPIT"
            setTextColor(Color.parseColor("#38BDF8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            minWidth = dp(36)
            minHeight = dp(36)
            setOnClickListener { detachSidebar() }
        }
        headerRow.addView(title)
        headerRow.addView(closeBtn)
        panel.addView(headerRow)

        val fpsTxt = TextView(this).apply {
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, dp(4), 0, 0)
        }
        val tempTxt = TextView(this).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(2), 0, dp(10))
        }
        sidebarFpsLabel = fpsTxt
        sidebarTempLabel = tempTxt
        panel.addView(fpsTxt)
        panel.addView(tempTxt)

        // Media Volume Slider (ALWAYS works without Shizuku!)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        panel.addView(label("Volume Media"))
        volumeSeekBar = SeekBar(this).apply {
            max = maxVol
            progress = curVol
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        panel.addView(volumeSeekBar)

        // Brightness Slider (via Shizuku)
        val brightLabel = label("Kecerahan (Shizuku)")
        sidebarBrightnessStatus = brightLabel
        panel.addView(brightLabel)
        brightnessSeekBar = SeekBar(this).apply {
            max = 255
            progress = 128
            serviceScope.launch {
                app.container.shizukuBridge.getScreenBrightness()?.let { progress = it }
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        serviceScope.launch {
                            app.container.shizukuBridge.setScreenBrightness(progress.coerceAtLeast(10))
                        }
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        panel.addView(brightnessSeekBar)

        panel.addView(actionBtn("Deep Safe RAM Purge", false) {
            serviceScope.launch {
                app.container.ramPurgeEngine.executeDeepSafePurge(latestSnapshot.activeGameLabel)
                runBackupWatchdogSample()
            }
        })
        panel.addView(actionBtn("AFK Layar Gelap (OLED)", false) {
            detachSidebar()
            afkController.show(latestSnapshot, antiBurnInEnabled)
        })
        panel.addView(actionBtn(if (crosshairEnabled) "Matikan Crosshair" else "Aktifkan Crosshair", false) {
            crosshairEnabled = !crosshairEnabled
            saveLocalPrefs()
            if (crosshairEnabled) attachCrosshair() else detachCrosshair()
            detachSidebar()
        })
        panel.addView(actionBtn("Pulihkan Sistem (Restore)", true) {
            serviceScope.launch {
                app.container.tweakEngine.restoreAllSnapshots()
                detachSidebar()
            }
        })

        sidebarPanelView = panel
        sidebarParams = params
        isSidebarExpanded = true
        refreshOverlayUi(latestSnapshot)
        runCatching { windowManager.addView(panel, params) }
    }

    private fun detachSidebar() {
        sidebarPanelView?.let { runCatching { windowManager.removeView(it) } }
        sidebarPanelView = null
        sidebarParams = null
        sidebarFpsLabel = null
        sidebarTempLabel = null
        sidebarBrightnessStatus = null
        isSidebarExpanded = false
    }

    private fun attachCrosshair() {
        if (crosshairView != null || !canDrawOverlays()) return
        val params = WindowManager.LayoutParams(
            dp(crosshairSizeDp + 16),
            dp(crosshairSizeDp + 16),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        val view = CrosshairNativeView(this, crosshairColor, dp(crosshairSizeDp).toFloat())
        crosshairView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun detachCrosshair() {
        crosshairView?.let { runCatching { windowManager.removeView(it) } }
        crosshairView = null
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(Color.parseColor("#94A3B8"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        setPadding(0, dp(8), 0, dp(2))
    }

    private fun actionBtn(text: String, danger: Boolean, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        setTextColor(if (danger) Color.parseColor("#FCA5A5") else Color.parseColor("#E0F2FE"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        gravity = Gravity.CENTER
        background = if (danger) OverlayDrawableCache.dangerButton() else OverlayDrawableCache.actionButton()
        minHeight = dp(42)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(8)
        }
        setOnClickListener { onClick() }
    }

    private fun canDrawOverlays(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

    private fun overlayType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_HUD,
                    getString(R.string.notif_channel_hud),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALERT,
                    getString(R.string.notif_channel_alert),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    private fun startForegroundSafe() {
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val restoreIntent = PendingIntent.getBroadcast(
            this,
            2,
            Intent(this, EmergencyRestoreReceiver::class.java).setAction(EmergencyRestoreReceiver.ACTION_RESTORE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getBroadcast(
            this,
            3,
            Intent(this, EmergencyRestoreReceiver::class.java).setAction(EmergencyRestoreReceiver.ACTION_STOP_HUD),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_HUD)
            .setSmallIcon(R.drawable.ic_tile_boost)
            .setContentTitle(getString(R.string.notif_hud_title))
            .setContentText(getString(R.string.notif_hud_text))
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.action_emergency_restore), restoreIntent)
            .addAction(0, getString(R.string.action_stop_hud), stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    private class CrosshairNativeView(
        context: Context,
        color: Int,
        private val sizePx: Float
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = sizePx / 2f
            val gap = r * 0.35f
            canvas.drawLine(cx - r, cy, cx - gap, cy, paint)
            canvas.drawLine(cx + gap, cy, cx + r, cy, paint)
            canvas.drawLine(cx, cy - r, cx, cy - gap, paint)
            canvas.drawLine(cx, cy + gap, cx, cy + r, paint)
            canvas.drawCircle(cx, cy, 2.5f, dotPaint)
        }
    }

    companion object {
        const val CHANNEL_HUD = "rielz_hud_channel"
        const val CHANNEL_ALERT = "rielz_alert_channel"
        const val NOTIF_ID = 4201

        const val ACTION_STOP = "com.aistudio.rielzgameboost.zmrqtv.HUD_STOP"
        const val ACTION_SHOW_AFK_DIM = "com.aistudio.rielzgameboost.zmrqtv.AFK_DIM_SHOW"
        const val ACTION_HIDE_AFK_DIM = "com.aistudio.rielzgameboost.zmrqtv.AFK_DIM_HIDE"
        const val ACTION_TOGGLE_CROSSHAIR = "com.aistudio.rielzgameboost.zmrqtv.TOGGLE_CROSSHAIR"
        const val ACTION_RELOAD_PREFS = "com.aistudio.rielzgameboost.zmrqtv.RELOAD_PREFS"

        private const val HUD_PREFS_NAME = "hud_local_prefs"
        private const val EXTRA_HAS_PREFS = "extra_has_prefs"
        private const val EXTRA_EDGE_SIDEBAR = "extra_edge_sidebar"
        private const val EXTRA_SIDEBAR_RIGHT = "extra_sidebar_right"
        private const val EXTRA_ANTI_BURN_IN = "extra_anti_burn_in"
        private const val EXTRA_CROSSHAIR_ENABLED = "extra_crosshair_enabled"
        private const val EXTRA_CROSSHAIR_COLOR = "extra_crosshair_color"
        private const val EXTRA_CROSSHAIR_SIZE = "extra_crosshair_size"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var activeInstanceSnapshotListener: ((OverlayControlSnapshot) -> Unit)? = null

        @Suppress("DEPRECATION")
        fun isServiceAlive(context: Context): Boolean {
            if (isRunning) return true
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            return runCatching {
                am.getRunningServices(50).any { it.service.className == FloatingHudService::class.java.name }
            }.getOrDefault(false)
        }

        fun start(context: Context, action: String? = null, prefs: RielzPrefsState? = null) {
            val intent = Intent(context, FloatingHudService::class.java).apply {
                this.action = action
                if (prefs != null) {
                    putExtra(EXTRA_HAS_PREFS, true)
                    putExtra(EXTRA_EDGE_SIDEBAR, prefs.edgeSidebarEnabled)
                    putExtra(EXTRA_SIDEBAR_RIGHT, prefs.sidebarOnRight)
                    putExtra(EXTRA_ANTI_BURN_IN, prefs.oledAntiBurnInEnabled)
                    putExtra(EXTRA_CROSSHAIR_ENABLED, prefs.crosshairEnabled)
                    putExtra(EXTRA_CROSSHAIR_COLOR, prefs.crosshairColorHex)
                    putExtra(EXTRA_CROSSHAIR_SIZE, prefs.crosshairSizeDp)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingHudService::class.java))
        }
    }
}
