package com.benegedeniz.edkapplock

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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

private enum class AppSection(val title: String) {
    Setup("Setup"),
    Apps("Apps"),
    Settings("Settings"),
}

private val appLockLightColors = lightColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF365B4D),
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = androidx.compose.ui.graphics.Color(0xFFD8E9DF),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF183B2E),
    secondary = androidx.compose.ui.graphics.Color(0xFF52645A),
    background = androidx.compose.ui.graphics.Color(0xFFF7F8F5),
    surface = androidx.compose.ui.graphics.Color(0xFFF7F8F5),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE9EDE7),
    outline = androidx.compose.ui.graphics.Color(0xFF747C73),
)

private val appLockDarkColors = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFFA5D0B8),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF17382C),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF365B4D),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD8E9DF),
)

class MainActivity : ComponentActivity() {
    private var permissionRefresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = if (androidx.compose.foundation.isSystemInDarkTheme()) {
                    appLockDarkColors
                } else {
                    appLockLightColors
                },
            ) {
                AppLockApp(permissionRefresh)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionRefresh++
    }
}

@Composable
private fun AppLockApp(permissionRefresh: Int) {
    var selectedSection by remember { mutableStateOf(AppSection.Setup) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                AppSection.entries.forEach { section ->
                    NavigationBarItem(
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                        icon = {},
                        label = { Text(section.title) },
                    )
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedSection) {
                AppSection.Setup -> SetupScreen(
                    permissionRefresh = permissionRefresh,
                    onChooseApps = { selectedSection = AppSection.Apps },
                )
                AppSection.Apps -> AppsScreen(permissionRefresh)
                AppSection.Settings -> SettingsScreen()
            }
        }
    }
}

@Composable
private fun SetupScreen(permissionRefresh: Int, onChooseApps: () -> Unit) {
    val context = LocalContext.current
    val settings by AppPreferences.settings(context).collectAsState(initial = LockSettings())
    val accessibilityEnabled = remember(permissionRefresh) { isAccessibilityEnabled(context) }
    val overlayAllowed = remember(permissionRefresh) { Settings.canDrawOverlays(context) }
    val batteryUnrestricted = remember(permissionRefresh) {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }
    val completeSteps = listOf(accessibilityEnabled, settings.lockedPackages.isNotEmpty()).count { it }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("App Lock", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("A little more privacy.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Finish these two steps to protect the apps you choose.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Setup progress", style = MaterialTheme.typography.titleSmall)
                    Text("$completeSteps of 2 steps complete", style = MaterialTheme.typography.bodyMedium)
                }
                Text("$completeSteps/2", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
        }

        Text("1. Turn on app monitoring", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        SetupAction(
            title = "Accessibility service",
            detail = if (accessibilityEnabled) "Ready to watch for protected apps" else "Needed to detect which app is open",
            status = if (accessibilityEnabled) "On" else "Set up",
            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
        )
        Text(
            "If installed outside the Play Store, Android 14+ may ask you to allow restricted settings in App info.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("2. Choose apps to protect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        SetupAction(
            title = if (settings.lockedPackages.isEmpty()) "Select your first apps" else "Manage protected apps",
            detail = if (settings.lockedPackages.isEmpty()) "Pick apps from the list; you can change this anytime" else "${settings.lockedPackages.size} apps protected",
            status = if (settings.lockedPackages.isEmpty()) "Choose" else "Edit",
            onClick = onChooseApps,
        )

        Text("Optional", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SetupAction(
            title = "Display over other apps",
            detail = if (overlayAllowed) "Allowed" else "Optional; may help Android start the lock screen reliably",
            status = if (overlayAllowed) "On" else "Set up",
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                )
            },
        )
        SetupAction(
            title = "Unrestricted battery use",
            detail = if (batteryUnrestricted) "Allowed" else "Optional; may help keep monitoring active",
            status = if (batteryUnrestricted) "On" else "Set up",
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
        Text(
            "Unlock with a strong fingerprint or face biometric when your device supports it, or use your screen lock.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetupAction(title: String, detail: String, status: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(status, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AppsScreen(permissionRefresh: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppPreferences.settings(context).collectAsState(initial = LockSettings())
    val apps = remember(permissionRefresh) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = context.packageManager.queryIntentActivities(
            intent,
            PackageManager.ResolveInfoFlags.of(0L),
        )
        activities.asSequence()
            .mapNotNull { it.toLaunchableApp(context.packageManager) }
            .filter { it.packageName != context.packageName }
            .distinctBy(LaunchableApp::packageName)
            .sortedBy { it.label.lowercase() }
            .toList()
    }
    var search by remember { mutableStateOf("") }
    var showProtectedOnly by remember { mutableStateOf(false) }
    val filteredApps = remember(apps, search, showProtectedOnly, settings.lockedPackages) {
        apps.filter { app ->
            (app.label.contains(search, ignoreCase = true) || app.packageName.contains(search, ignoreCase = true)) &&
                (!showProtectedOnly || app.packageName in settings.lockedPackages)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text("Your apps", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "${settings.lockedPackages.size} protected · ${apps.size} installed",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
        )
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search apps") },
        )
        FilterChip(
            selected = showProtectedOnly,
            onClick = { showProtectedOnly = !showProtectedOnly },
            label = { Text(if (showProtectedOnly) "Showing protected" else "Protected only") },
        )
        LazyColumn(
            modifier = Modifier.weight(1f).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(filteredApps, key = LaunchableApp::packageName) { app ->
                AppRow(
                    app = app,
                    locked = app.packageName in settings.lockedPackages,
                    onLockedChange = { locked ->
                        scope.launch { AppPreferences.setLocked(context, app.packageName, locked) }
                    },
                )
            }
            if (filteredApps.isEmpty()) {
                item {
                    Text(
                        if (showProtectedOnly) "No protected apps match this search." else "No apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by AppPreferences.settings(context).collectAsState(initial = LockSettings())
    val timeoutOptions = listOf(
        0L to "Until screen turns off",
        60_000L to "1 minute",
        300_000L to "5 minutes",
    )
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text("Choose how protected apps behave after you unlock them.", style = MaterialTheme.typography.bodyMedium)
        SettingRow(
            title = "Lock when screen turns off",
            detail = if (settings.lockOnScreenOff) {
                "Unlocked apps stay available until the screen turns off or their timer ends."
            } else {
                "Unlocked apps lock again when you leave them."
            },
        ) {
            Switch(
                checked = settings.lockOnScreenOff,
                onCheckedChange = { enabled ->
                    scope.launch { AppPreferences.setLockOnScreenOff(context, enabled) }
                },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Unlock duration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(
                if (settings.lockOnScreenOff) {
                    "Choose how long an app stays unlocked, or keep it open until the screen turns off."
                } else {
                    "Turn on screen-off relocking to use a timer. Apps lock as soon as you leave them while this is off."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            timeoutOptions.forEach { (duration, label) ->
                val selected = settings.unlockTimeoutMillis == duration
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = settings.lockOnScreenOff) {
                        scope.launch { AppPreferences.setUnlockTimeout(context, duration) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected && settings.lockOnScreenOff) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        if (selected) Text("Selected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Button(onClick = UnlockedSessionManager::clear, modifier = Modifier.fillMaxWidth()) {
            Text("Lock all apps now")
        }
        SettingRow(
            title = "Biometric unlock",
            detail = "Uses strong fingerprint or face biometrics supported by your device. Device PIN, pattern, or password is available as a fallback.",
        ) {}
        Text(
            "Your selected apps and preferences stay on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingRow(title: String, detail: String, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun AppRow(app: LaunchableApp, locked: Boolean, onLockedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        app.icon?.let {
            Image(bitmap = it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(44.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(app.label, style = MaterialTheme.typography.titleSmall)
            Text(
                app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
