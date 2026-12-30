package com.android.bluetooth.bthelper.pods

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent

class EarDetectionController(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var prevLeftInEar = false
    private var prevRightInEar = false
    private var pausedByEarDetection = false

    fun onEarStateChanged(
        leftInEar: Boolean,
        rightInEar: Boolean,
        earDetectionEnabled: Boolean,
        onePodMode: Boolean,
        onDisconnectAudio: () -> Unit,
        disconnectWhenNotWearing: Boolean,
    ) {
        val wasWearing = if (onePodMode) prevLeftInEar || prevRightInEar else prevLeftInEar && prevRightInEar
        val nowWearing = if (onePodMode) leftInEar || rightInEar else leftInEar && rightInEar

        prevLeftInEar = leftInEar
        prevRightInEar = rightInEar

        if (!earDetectionEnabled) return

        if (wasWearing && !nowWearing) {
            if (audioManager?.isMusicActive == true) {
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
                pausedByEarDetection = true
            }
            if (!leftInEar && !rightInEar && disconnectWhenNotWearing) {
                onDisconnectAudio()
            }
        } else if (!wasWearing && nowWearing && pausedByEarDetection) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            pausedByEarDetection = false
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }
}
