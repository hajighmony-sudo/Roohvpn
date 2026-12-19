package com.roohvpn.ghost

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

/**
 * Long-press helper for the bottom Settings button.
 * Hold 2000ms -> open Smart Settings (GHOST MOD entry point).
 * Short tap -> normal settings behavior.
 */
class GhostLongPressHelper(
    private val targetView: View,
    private val onLongPress: () -> Unit,
    private val onShortTap: (() -> Unit)? = null,
    private val longPressTimeoutMs: Long = 2000L
) {
    private val handler = Handler(Looper.getMainLooper())
    private var longPressTriggered = false
    private var downTime = 0L

    private val longPressRunnable = Runnable {
        longPressTriggered = true
        targetView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        onLongPress()
    }

    init {
        targetView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    longPressTriggered = false
                    downTime = System.currentTimeMillis()
                    handler.postDelayed(longPressRunnable, longPressTimeoutMs)
                    targetView.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100).start()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    targetView.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    if (!longPressTriggered && event.actionMasked == MotionEvent.ACTION_UP) {
                        val elapsed = System.currentTimeMillis() - downTime
                        if (elapsed < longPressTimeoutMs) {
                            onShortTap?.invoke()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    fun detach() {
        handler.removeCallbacks(longPressRunnable)
        targetView.setOnTouchListener(null)
    }
}
