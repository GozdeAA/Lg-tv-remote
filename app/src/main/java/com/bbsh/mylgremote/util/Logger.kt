package com.bbsh.mylgremote.util

import android.util.Log
import com.bbsh.mylgremote.BuildConfig

/** Debug-only warning log: in release builds nothing is logged and [message] is never built. */
inline fun logW(tag: String, message: () -> String) {
    if (BuildConfig.DEBUG) Log.w(tag, message())
}
