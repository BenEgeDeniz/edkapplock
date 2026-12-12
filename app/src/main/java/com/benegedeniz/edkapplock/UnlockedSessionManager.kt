package com.benegedeniz.edkapplock

import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap

object UnlockedSessionManager {
    private val unlockedPackages = ConcurrentHashMap<String, Long>()

    fun isUnlocked(packageName: String): Boolean {
        val expiresAt = unlockedPackages[packageName] ?: return false
        if (expiresAt == 0L || SystemClock.elapsedRealtime() < expiresAt) return true
        unlockedPackages.remove(packageName, expiresAt)
        return false
    }

    fun unlock(packageName: String, timeoutMillis: Long = 0L) {
        val expiresAt = if (timeoutMillis <= 0L) 0L else SystemClock.elapsedRealtime() + timeoutMillis
        unlockedPackages[packageName] = expiresAt
    }

    fun lock(packageName: String) {
        unlockedPackages.remove(packageName)
    }

    fun clear() {
        unlockedPackages.clear()
    }
}
