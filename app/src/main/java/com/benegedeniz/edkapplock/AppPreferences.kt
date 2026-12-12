package com.benegedeniz.edkapplock

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.preferencesDataStore by preferencesDataStore(name = "app_lock_settings")

data class LockSettings(
    val lockedPackages: Set<String> = emptySet(),
    val lockOnScreenOff: Boolean = true,
)

object AppPreferences {
    private val lockedPackagesKey = stringSetPreferencesKey("locked_packages")
    private val lockOnScreenOffKey = booleanPreferencesKey("lock_on_screen_off")

    fun settings(context: Context): Flow<LockSettings> =
        context.preferencesDataStore.data.map { preferences ->
            LockSettings(
                lockedPackages = preferences[lockedPackagesKey] ?: emptySet(),
                lockOnScreenOff = preferences[lockOnScreenOffKey] ?: true,
            )
        }

    suspend fun setLocked(context: Context, packageName: String, locked: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            val packages = (preferences[lockedPackagesKey] ?: emptySet()).toMutableSet()
            if (locked) packages.add(packageName) else packages.remove(packageName)
            preferences[lockedPackagesKey] = packages
        }
    }

    suspend fun setLockOnScreenOff(context: Context, lockOnScreenOff: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[lockOnScreenOffKey] = lockOnScreenOff
        }
    }
}
