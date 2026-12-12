package com.benegedeniz.edkapplock

import java.util.concurrent.ConcurrentHashMap

object UnlockedSessionManager {
    private val unlockedPackages = ConcurrentHashMap.newKeySet<String>()

    fun isUnlocked(packageName: String): Boolean = packageName in unlockedPackages

    fun unlock(packageName: String) {
        unlockedPackages.add(packageName)
    }

    fun lock(packageName: String) {
        unlockedPackages.remove(packageName)
    }

    fun clear() {
        unlockedPackages.clear()
    }
}
