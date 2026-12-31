package com.example.overlay

import android.graphics.Color
import android.graphics.drawable.GradientDrawable

/**
 * Caches reusable GradientDrawable instances for Native View overlays
 * styled with a clean matte charcoal & steel-blue hardware aesthetic.
 */
object OverlayDrawableCache {

    private val hudPillBg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 24f
        setColor(Color.parseColor("#E611151C"))
        setStroke(2, Color.parseColor("#883898FF"))
    }

    private val hudPillWarnBg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 24f
        setColor(Color.parseColor("#E62A1F0C"))
        setStroke(2, Color.parseColor("#CCE5A235"))
    }

    private val edgeHandleBg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 16f
        setColor(Color.parseColor("#DD3898FF"))
        setStroke(1, Color.parseColor("#66EDF1F7"))
    }

    private val sidebarPanelBg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 20f
        setColor(Color.parseColor("#F212161E"))
        setStroke(2, Color.parseColor("#FF283140"))
    }

    private val actionButtonBg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 14f
        setColor(Color.parseColor("#FF1E2531"))
        setStroke(2, Color.parseColor("#FF2D3748"))
    }

    private val dangerButtonBg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 14f
        setColor(Color.parseColor("#FF2B1116"))
        setStroke(2, Color.parseColor("#88E05260"))
    }

    private val afkUnlockBtnBg = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 28f
        setColor(Color.parseColor("#2E1E2531"))
        setStroke(2, Color.parseColor("#669AA7BA"))
    }

    fun hudPill(warning: Boolean): GradientDrawable = if (warning) hudPillWarnBg else hudPillBg
    fun edgeHandle(): GradientDrawable = edgeHandleBg
    fun sidebarPanel(): GradientDrawable = sidebarPanelBg
    fun actionButton(): GradientDrawable = actionButtonBg
    fun dangerButton(): GradientDrawable = dangerButtonBg
    fun afkUnlockButton(): GradientDrawable = afkUnlockBtnBg
}
