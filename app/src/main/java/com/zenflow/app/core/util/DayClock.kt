package com.zenflow.app.core.util

import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

val localMinutes = flow {
    while (true) {
        emit(LocalDateTime.now())
        delay(60000L - System.currentTimeMillis() % 60000L)
    }
}
val localDates = localMinutes.map { it.toLocalDate().toString() }.distinctUntilChanged()
