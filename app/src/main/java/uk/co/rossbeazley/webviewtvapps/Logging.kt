package uk.co.rossbeazley.webviewtvapps

import android.util.Log
import com.google.android.exoplayer2.util.Log as ExoLog

// Flip to false and recompile to compile out the diagnostics.
const val doLogging = false

const val TAG = "exobridge"

private object ExoPlayerLogForwarder : ExoLog.Logger {
    override fun d(tag: String, message: String) {
        Log.d(TAG, "[$tag] $message")
    }

    override fun i(tag: String, message: String) {
        Log.i(TAG, "[$tag] $message")
    }

    override fun w(tag: String, message: String) {
        Log.w(TAG, "[$tag] $message")
    }

    override fun e(tag: String, message: String) {
        Log.e(TAG, "[$tag] $message")
    }
}

fun installLogging() {
    if (!doLogging) return
    ExoLog.setLogger(ExoPlayerLogForwarder)
    Log.i(TAG, "logging installed, ExoPlayer logs forwarded to tag=$TAG")
}

@Suppress("NOTHING_TO_INLINE")
inline fun logI(message: String) {
    if (doLogging) Log.i(TAG, message)
}

@Suppress("NOTHING_TO_INLINE")
inline fun logW(message: String, throwable: Throwable? = null) {
    if (doLogging) {
        if (throwable != null) Log.w(TAG, message, throwable) else Log.w(TAG, message)
    }
}

@Suppress("NOTHING_TO_INLINE")
inline fun logE(message: String, throwable: Throwable? = null) {
    if (doLogging) {
        if (throwable != null) Log.e(TAG, message, throwable) else Log.e(TAG, message)
    }
}

@Suppress("NOTHING_TO_INLINE")
inline fun logD(message: String) {
    if (doLogging) Log.d(TAG, message)
}
