package com.engquest.app

import android.content.Context
import okhttp3.OkHttpClient

/** This build talks to the real server; only the trial build (src/trial) has pretend students. */
object TestCopy {
    const val on = false
    val students: List<TestStudent> = emptyList()
    fun client(@Suppress("UNUSED_PARAMETER") context: Context): OkHttpClient? = null
}
