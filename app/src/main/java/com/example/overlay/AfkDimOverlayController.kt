package com.example.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.model.OverlayControlSnapshot
import kotlin.math.abs

/**
 * Native View AFK OLED Dim Overlay.
 * - Background #F5000000
 * - screenBrightness = 0.01f
 * - Anti burn-in OLED text shift every 15s
 * - Unlock by double-tap OR long-press unlock button
 */
class AfkDimOverlayController(
    private val context: Context,
    private val onDismissed: () -> Unit = {}
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: FrameLayout? = null
    private var infoContainer: LinearLayout? = null
    private var statusText: TextView? = null
    private var hintText: TextView? = null
    private var unlockButton: TextView? = null

    private var antiBurnInEnabled = true
    private var shiftStep = 0
    private var lastTapTimeMs = 0L

    val isShowing: Boolean get() = rootView != null

    private val shiftOffsets = listOf(
        0 to -60,
        42 to 36,
        -48 to 48,
        36 to -20,
        -32 to -72,
        0 to 16
    )

    private val antiBurnInRunnable = object : Runnable {
        override fun run() {
            if (rootView == null) return
            if (antiBurnInEnabled) {
                val (dx, dy) = shiftOffsets[shiftStep % shiftOffsets.size]
                shiftStep++
                infoContainer?.animate()
                    ?.translationX(dp(dx).toFloat())
                    ?.translationY(dp(dy).toFloat())
                    ?.setDuration(450L)
                    ?.start()
            }
            mainHandler.postDelayed(this, 15_000L)
        }
    }

    fun show(snapshot: OverlayControlSnapshot, antiBurnIn: Boolean): Boolean {
        if (rootView != null) {
            update(snapshot)
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            return false
        }
        antiBurnInEnabled = antiBurnIn

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            screenBrightness = 0.01f
            gravity = Gravity.CENTER
        }

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#F5000000"))
            isClickable = true
            setOnClickListener {
                val now = System.currentTimeMillis()
                if (now - lastTapTimeMs < 350L) {
                    dismiss()
                } else {
                    lastTapTimeMs = now
                }
            }
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val title = TextView(context).apply {
            text = "AFK DIM • OLED SHIELD"
            setTextColor(Color.parseColor("#6638BDF8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
        }

        val status = TextView(context).apply {
            setTextColor(Color.parseColor("#99BAE6FD"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(6))
        }

        val hint = TextView(context).apply {
            text = "Ketuk 2× layar atau tahan tombol di bawah untuk membuka"
            setTextColor(Color.parseColor("#6694A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(22))
        }

        val unlock = TextView(context).apply {
            text = "TAHAN UNTUK BUKA"
            setTextColor(Color.parseColor("#CCBAE6FD"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            background = OverlayDrawableCache.afkUnlockButton()
            minWidth = dp(200)
            minHeight = dp(52)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            var holdRunnable: Runnable? = null
            var startX = 0f
            var startY = 0f
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.rawX
                        startY = event.rawY
                        text = "MENAHAN..."
                        alpha = 1f
                        val r = Runnable { dismiss() }
                        holdRunnable = r
                        mainHandler.postDelayed(r, 850L)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (abs(event.rawX - startX) > dp(24) || abs(event.rawY - startY) > dp(24)) {
                            holdRunnable?.let { mainHandler.removeCallbacks(it) }
                            holdRunnable = null
                            text = "TAHAN UNTUK BUKA"
                            alpha = 0.85f
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        holdRunnable?.let { mainHandler.removeCallbacks(it) }
                        holdRunnable = null
                        text = "TAHAN UNTUK BUKA"
                        alpha = 0.85f
                        v.performClick()
                        true
                    }
                    else -> false
                }
            }
        }

        container.addView(title)
        container.addView(status)
        container.addView(hint)
        container.addView(unlock)

        root.addView(
            container,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        rootView = root
        infoContainer = container
        statusText = status
        hintText = hint
        unlockButton = unlock

        update(snapshot)

        return runCatching {
            windowManager.addView(root, params)
            mainHandler.postDelayed(antiBurnInRunnable, 15_000L)
            true
        }.getOrElse {
            cleanupRefs()
            false
        }
    }

    fun update(snapshot: OverlayControlSnapshot) {
        val temp = snapshot.batteryTempC?.let { String.format("%.1f°C", it) } ?: "N/A"
        val bat = snapshot.batteryPercent?.let { "$it%" } ?: "N/A"
        val fpsLine = if (snapshot.fpsLabel == "N/A") {
            snapshot.fpsSource
        } else {
            "${snapshot.fpsLabel} FPS (${snapshot.fpsSource})"
        }
        statusText?.text = "$fpsLine  •  RAM ${snapshot.ramPercent}%\nBaterai $bat  •  $temp"
    }

    fun dismiss() {
        mainHandler.removeCallbacks(antiBurnInRunnable)
        rootView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        cleanupRefs()
        onDismissed()
    }

    private fun cleanupRefs() {
        rootView = null
        infoContainer = null
        statusText = null
        hintText = null
        unlockButton = null
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
}
