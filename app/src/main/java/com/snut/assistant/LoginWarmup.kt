package com.snut.assistant

import kotlinx.coroutines.Deferred

/** Main-thread, one-shot handoff from Settings to the login dialog. */
internal class LoginWarmup<T>(private val now: () -> Long = { System.nanoTime() / 1_000_000L }) {
    private var pending: Deferred<Result<T>>? = null
    private var started = 0L

    fun warm(start: () -> Deferred<Result<T>>) {
        if (pending != null && now() - started < 30_000L) return
        clear()
        started = now()
        pending = start()
    }

    fun take(): Deferred<Result<T>>? {
        val task = pending ?: return null
        pending = null
        if (task.isCancelled || now() - started >= 30_000L) {
            task.cancel()
            return null
        }
        return task
    }

    fun clear() {
        pending?.cancel()
        pending = null
    }
}
