package com.zenflow.app.core.util

fun remainingMillis(savedEnd: Long, now: Long, savedSeconds: Int): Long =
    (savedEnd - now).coerceIn(0L, savedSeconds.coerceAtLeast(0) * 1000L)
