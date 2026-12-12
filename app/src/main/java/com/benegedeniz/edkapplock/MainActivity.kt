package com.benegedeniz.edkapplock

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import androidx.activity.compose.setContent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch

private data class LaunchableApp(
    val packageName: String,
    val label: String,
    val icon: android.graphics.Bitmap?,
)

class MainActivity : ComponentActivity() {
    private var permissionRefresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AppLockSetupScreen(permissionRefresh)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionRefresh++
    }
}

@Composable
private fun AppLockSetupScreen(permissionRefresh: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppPreferences.settings(context).collectAsState(initial = LockSettings())
    val apps = remember {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (android.os.Build.VERSION.SDK_INT >= 33) {
            context.packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, 0)
        }
        activities.asSequence()
            .mapNotNull { it.toLaunchableApp(context.packageManager) }
            .filter { it.packageName != context.packageName }
            .distinctBy(LaunchableApp::packageName)
            .sortedBy { it.label.lowercase() }
            .toList()
    }
    var search by remember { androidx.compose.runtime.mutableStateOf("") }
    val filteredApps = remember(apps, search) {
        apps.filter { it.label.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true) }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("App Lock", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Choose which apps require biometric or device-credential authentication.",
            style = MaterialTheme.typography.bodyMedium,
        )

        Text("Permissions", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
        val accessibilityEnabled = remember(permissionRefresh) { isAccessibilityEnabled(context) }
        val overlayAllowed = remember(permissionRefresh) { Settings.canDrawOverlays(context) }
        val batteryUnrestricted = remember(permissionRefresh) {
            context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        }
        PermissionCard(
            title = "Accessibility service",
            detail = if (accessibilityEnabled) "Enabled" else "Required to detect protected apps",
            enabled = accessibilityEnabled,
            actionLabel = "Open settings",
            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
        )
        Text(
            "After enabling the service, also allow restricted settings in App info on Android 14+ or One UI if the app was sideloaded.",
            style = MaterialTheme.typography.bodySmall,
        )
        PermissionCard(
            title = "Display over other apps",
            detail = if (overlayAllowed) "Allowed" else "Recommended for reliable lock-screen launches",
            enabled = overlayAllowed,
            actionLabel = "Grant access",
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                )
            },
        )
        PermissionCard(
            title = "Unrestricted battery usage",
            detail = if (batteryUnrestricted) "Allowed" else "Recommended to keep protection active",
            enabled = batteryUnrestricted,
            actionLabel = "Open settings",
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                    )
                }.onFailure {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            },
        )

        Divider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Lock when screen turns off", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (settings.lockOnScreenOff) "Keep apps unlocked until screen-off" else "Re-lock as soon as you leave an app",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = settings.lockOnScreenOff,
                onCheckedChange = { enabled -> scope.launch { AppPreferences.setLockOnScreenOff(context, enabled) } },
            )
        }
        Text("Installed apps", style = MaterialTheme.typography.titleLarge)
        BasicTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            singleLine = true,
            decorationBox = { innerTextField ->
                if (search.isEmpty()) Text("Search apps", color = MaterialTheme.colorScheme.onSurfaceVariant)
                innerTextField()
            },
        )
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(filteredApps, key = LaunchableApp::packageName) { app ->
                AppRow(
                    app = app,
                    locked = app.packageName in settings.lockedPackages,
                    onLockedChange = { locked ->
                        scope.launch { AppPreferences.setLocked(context, app.packageName, locked) }
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    detail: String,
    enabled: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
            Text(if (enabled) "✓" else actionLabel, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AppRow(app: LaunchableApp, locked: Boolean, onLockedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        app.icon?.let {
            Image(bitmap = it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(42.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(app.label, style = MaterialTheme.typography.titleSmall)
            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = locked, onCheckedChange = onLockedChange)
    }
}

private fun ResolveInfo.toLaunchableApp(packageManager: PackageManager): LaunchableApp? {
    val info = activityInfo?.applicationInfo ?: return null
    val packageName = info.packageName
    val label = runCatching { loadLabel(packageManager).toString() }.getOrDefault(packageName)
    val bitmap = runCatching { loadIcon(packageManager).toBitmap(width = 96, height = 96) }.getOrNull()
    return LaunchableApp(packageName, label, bitmap)
}

private fun isAccessibilityEnabled(context: android.content.Context): Boolean {
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ).orEmpty()
    val service = ComponentName(context, AppLockAccessibilityService::class.java).flattenToString()
    return enabledServices.split(':').any { it.equals(service, ignoreCase = true) }
}
