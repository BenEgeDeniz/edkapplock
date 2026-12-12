package com.benegedeniz.edkapplock

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class AppLockAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile private var lockedPackages: Set<String> = emptySet()
    @Volatile private var lockOnScreenOff = true
    private var inputMethodPackages: Set<String> = emptySet()
    private var previousForegroundPackage: String? = null
    private var foregroundPackage: String? = null
    private var overlayLaunchedFor: String? = null
    private val ignoredPackages = setOf(
        "com.android.systemui",
        "com.sec.android.app.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher",
        "com.android.launcher3",
        "com.miui.home",
        "com.huawei.android.launcher",
        "com.oppo.launcher",
        "net.oneplus.launcher",
    )

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                UnlockedSessionManager.clear()
                foregroundPackage = null
                overlayLaunchedFor = null
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        inputMethodPackages = getSystemService(InputMethodManager::class.java)
            .enabledInputMethodList
            .map { it.packageName }
            .toSet()
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
        serviceScope.launch {
            AppPreferences.settings(this@AppLockAccessibilityService).collect { settings ->
                lockedPackages = settings.lockedPackages
                lockOnScreenOff = settings.lockOnScreenOff
            }
        }
        serviceScope.launch {
            while (true) {
                delay(500)
                val currentPackage = foregroundPackage ?: continue
                if (currentPackage !in lockedPackages) continue
                if (UnlockedSessionManager.isUnlocked(currentPackage)) {
                    if (overlayLaunchedFor == currentPackage) overlayLaunchedFor = null
                } else if (overlayLaunchedFor != currentPackage) {
                    launchLockOverlay(currentPackage)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString()?.takeIf(String::isNotBlank) ?: return
        if (isIgnoredPackage(packageName)) {
            foregroundPackage = null
            return
        }

        val previous = previousForegroundPackage
        if (!lockOnScreenOff && previous != null && previous != packageName &&
            previous != applicationContext.packageName
        ) {
            UnlockedSessionManager.lock(previous)
        }
        previousForegroundPackage = packageName
        foregroundPackage = packageName
        if (overlayLaunchedFor != packageName) overlayLaunchedFor = null

        if (packageName !in lockedPackages || UnlockedSessionManager.isUnlocked(packageName)) return
        launchLockOverlay(packageName)
    }

    private fun launchLockOverlay(packageName: String) {
        overlayLaunchedFor = packageName
        val lockIntent = Intent(this, LockOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(LockOverlayActivity.EXTRA_TARGET_PACKAGE, packageName)
        }
        runCatching { startActivity(lockIntent) }
    }

    private fun isIgnoredPackage(packageName: String): Boolean {
        if (packageName == applicationContext.packageName || packageName in ignoredPackages) return true
        return packageName in inputMethodPackages
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOffReceiver) }
        UnlockedSessionManager.clear()
        serviceScope.cancel()
        super.onDestroy()
    }
}
