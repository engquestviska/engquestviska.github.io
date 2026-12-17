package com.engquest.teacher

import android.content.Context
import com.engquest.teacher.data.Creds
import okhttp3.OkHttpClient

/** This build talks to the real server; only the trial build (src/trial) has pretend classes. */
object TestCopy {
    const val on = false
    val teacher: Creds? = null
    fun client(@Suppress("UNUSED_PARAMETER") context: Context): OkHttpClient? = null
}
