package com.codewithaj.pixelisland.ui.home

import android.Manifest
import android.content.Intent
import androidx.compose.material3.TextButton
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.codewithaj.pixelisland.data.AppFilterMode
import com.codewithaj.pixelisland.data.PopUpChannel
import com.codewithaj.pixelisland.util.startFirstResolvable
import android.provider.Settings
import com.codewithaj.pixelisland.util.AdbCommands
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import com.codewithaj.pixelisland.service.IslandOverlayController
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Palette
import com.codewithaj.pixelisland.data.BorderMode
import com.codewithaj.pixelisland.island.skin.label
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.codewithaj.pixelisland.BuildConfig
import com.codewithaj.pixelisland.ServiceLocator
import com.codewithaj.pixelisland.data.AnimationSpeed
import com.codewithaj.pixelisland.data.IslandSettings
import com.codewithaj.pixelisland.service.OverlayFallbackService
import com.codewithaj.pixelisland.ui.Screen
import com.codewithaj.pixelisland.ui.components.GroupCard
import com.codewithaj.pixelisland.ui.components.IsletTopBar
import com.codewithaj.pixelisland.ui.components.NavRow
import com.codewithaj.pixelisland.ui.components.SectionTitle
import com.codewithaj.pixelisland.ui.components.SwitchRow
import com.codewithaj.pixelisland.ui.components.rememberPermissionStatus
import com.codewithaj.pixelisland.ui.theme.SuccessGreen
import com.codewithaj.pixelisland.util.PermissionStatus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(settings: IslandSettings, navigate: (Screen) -> Unit) {
    val context = LocalContext.current
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val update: ((IslandSettings) -> IslandSettings) -> Unit = { t ->
        ServiceLocator.appScope.launch { ServiceLocator.settings.update(t) }
    }
    // The status refreshes on resume; the permission dialog doesn't pause us, so re-read here.
    var bluetoothGranted by remember { mutableStateOf(false) }
    val bluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        bluetoothGranted = granted
        if (!granted) update { it.copy(alertBluetooth = false) }
    }
    val status = rememberPermissionStatus().let { if (bluetoothGranted) it.copy(bluetooth = true) else it }


    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { IsletTopBar("Pixel Island", scroll, showLogo = true) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item { StatusCard(settings, status, onFix = { navigate(Screen.Setup) }) }

            // ---- 1. The basics -------------------------------------------------------------
            item { SectionTitle("Island", hint = "Turn the island on and choose when it's visible.") }
            item {
                GroupCard {
                    SwitchRow(
                        "Show island",
                        subtitle = "Turns Pixel Island on or off",
                        checked = settings.islandEnabled,
                    ) { v -> update { it.copy(islandEnabled = v) } }
                    SwitchRow(
                        "Show when nothing is happening",
                        subtitle = "Keep the small pill around the camera even when there's no music, call or alert",
                        checked = settings.showIdlePill,
                    ) { v -> update { it.copy(showIdlePill = v) } }
                    SwitchRow(
                        "Hide when the phone is sideways",
                        subtitle = "Hides the island in landscape",
                        checked = settings.hideInLandscape,
                    ) { v -> update { it.copy(hideInLandscape = v) } }
                    SwitchRow(
                        "Hide in full-screen apps and games",
                        subtitle = "Videos, games and other apps that hide the status bar. Works on most phones",
                        checked = settings.hideInFullscreen,
                    ) { v -> update { it.copy(hideInFullscreen = v) } }
                }
            }

            // ---- 2. How it looks -----------------------------------------------------------
            item { SectionTitle("Look", hint = "Skins, colours, size and speed. Nothing here changes what the island does.") }
            item {
                GroupCard {
                    NavRow(Icons.Outlined.Palette, "Island style", styleSummary(settings) + " · skins, border, music bar") { navigate(Screen.Style) }
                    NavRow(Icons.Outlined.Straighten, "Position & size", "Fit the pill over your camera; widths with content") { navigate(Screen.Calibration) }
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Animation speed", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "How quickly the island grows, shrinks and changes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.size(8.dp))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            val options = AnimationSpeed.entries
                            options.forEachIndexed { i, speed ->
                                SegmentedButton(
                                    selected = settings.animationSpeed == speed,
                                    onClick = { update { it.copy(animationSpeed = speed) } },
                                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                                ) { Text(speedLabel(speed)) }
                            }
                        }
                    }
                }
            }

            // ---- 3. What it shows ----------------------------------------------------------
            item {
                SectionTitle(
                    "Things in progress",
                    hint = "Stay on the island while they're going on. Tap to open the app; hold or swipe down for the big view; swipe up to make it small again.",
                )
            }
            item {
                GroupCard {
                    SwitchRow("Music & media", subtitle = "What's playing in any music or video app, with controls", checked = settings.showMedia) { v ->
                        update { it.copy(showMedia = v) }
                    }
                    SwitchRow("Phone calls", subtitle = "Answer or decline incoming calls; call timer while you talk", checked = settings.showCalls) { v ->
                        update { it.copy(showCalls = v) }
                    }
                    SwitchRow("Timers & stopwatch", subtitle = "Countdowns and stopwatches from your Clock app", checked = settings.showTimers) { v ->
                        update { it.copy(showTimers = v) }
                    }
                    SwitchRow(
                        "Directions, deliveries & progress",
                        subtitle = "Maps turn-by-turn, food orders, rides and downloads (apps that support Android Live Updates)",
                        checked = settings.showLiveUpdates,
                    ) { v -> update { it.copy(showLiveUpdates = v) } }
                }
            }

            item { SectionTitle("Quick pop-ups", hint = "Short messages when something on your phone changes. They go away by themselves.") }
            item {
                GroupCard {
                    SwitchRow("Charging & low battery", subtitle = "When you plug in, unplug, or the battery runs low", checked = settings.alertCharging) { v ->
                        update { it.copy(alertCharging = v) }
                    }
                    SwitchRow("Sound mode", subtitle = "When you switch between ring, vibrate and silent", checked = settings.alertRinger) { v ->
                        update { it.copy(alertRinger = v) }
                    }
                    SwitchRow(
                        "Bluetooth devices",
                        subtitle = if (status.bluetooth) "When headphones or a watch connect, with their battery level"
                        else "When headphones or a watch connect. Needs the \"Nearby devices\" permission",
                        checked = settings.alertBluetooth && status.bluetooth,
                    ) { v ->
                        if (v && !status.bluetooth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            bluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                        update { it.copy(alertBluetooth = v) }
                    }
                    SwitchRow("VPN & hotspot", subtitle = "When a VPN connects, or your hotspot turns on or off", checked = settings.alertConnectivity) { v ->
                        update { it.copy(alertConnectivity = v) }
                    }
                }
            }

            item { SectionTitle("Notifications", hint = "Messages from your apps.") }
            item {
                GroupCard {
                    SwitchRow(
                        "Show notifications on the island",
                        subtitle = if (!status.notificationListener) "Needs notification access (see Setup & permissions below)"
                        else "New messages drop down from the island. If an app already shows its own pop-up, the island stays out of the way",
                        checked = settings.notificationPreviews,
                    ) { v -> update { it.copy(notificationPreviews = v) } }
                    val nativePopUpApps = settings.popUpChannels
                        .mapNotNull { PopUpChannel.decode(it)?.packageName }.toSet()
                        .count { settings.allowsApp(it) && context.packageManager.getLaunchIntentForPackage(it) != null }
                    NavRow(
                        Icons.Outlined.Apps,
                        "Choose which apps",
                        buildString {
                            append(
                                when (settings.appFilterMode) {
                                    AppFilterMode.ALL_EXCEPT_BLOCKED ->
                                        if (settings.appFilterPackages.isEmpty()) "All apps can appear"
                                        else "All apps except ${settings.appFilterPackages.size} blocked"
                                    AppFilterMode.ONLY_SELECTED -> "Only ${settings.appFilterPackages.size} selected apps"
                                },
                            )
                            if (settings.notificationPreviews && nativePopUpApps > 0) {
                                append(" · $nativePopUpApps use Android's pop-up")
                            }
                            if (settings.appFilterLiveActivities) append(". Also applies to music, calls & timers")
                        },
                    ) { navigate(Screen.AppFilter) }
                }
            }

            // ---- 4. Try it -----------------------------------------------------------------
            item { SectionTitle("Try it out", hint = "Play a demo on the real island to see how it moves.") }
            item { PlaygroundCard(enabled = status.canShowIsland && settings.islandEnabled) }

            // ---- 5. Setup ------------------------------------------------------------------
            item { SectionTitle("Setup & permissions", hint = "Only needed once, or when something stops working.") }
            item {
                GroupCard {
                    NavRow(Icons.Outlined.AutoAwesome, "Guided setup", "Step by step, with animated how-tos") { navigate(Screen.Setup) }
                    NavRow(Icons.Outlined.Security, "All permissions", "See what's on or off and change each one") { navigate(Screen.Onboarding) }
                    SwitchRow(
                        "Backup mode",
                        subtitle = if (status.overlay) "Shows the island even when the Accessibility service is off. " +
                            "It then sits below the status bar, and the status bar takes taps there"
                        else "Shows the island without the Accessibility service. Needs \"Display over other apps\"",
                        checked = settings.useFallbackOverlay,
                        enabled = status.overlay,
                    ) { v ->
                        update { it.copy(useFallbackOverlay = v) }
                        if (v && !status.accessibility) OverlayFallbackService.start(context) else OverlayFallbackService.stop(context)
                    }
                    val adbItems = AdbCommands.items(context, status)
                    val requiredMissing = adbItems.count { it.level == AdbCommands.Level.REQUIRED && !it.done }
                    NavRow(
                        Icons.Outlined.Terminal,
                        "Setup from a computer (ADB)",
                        if (requiredMissing > 0) "$requiredMissing required step(s) missing" else "For advanced users · all required steps done",
                    ) { navigate(Screen.Adb) }
                }
            }

            item { SectionTitle("About") }
            item {
                GroupCard {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Pixel Island ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Everything runs on your phone; Pixel Island has no internet permission and sends nothing anywhere. " +
                                "The island runs separately from these settings, which close completely when you leave.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Drives the island with demo content so the springs can be judged before real activities
 * exist. Commands go to the island process as a package-private broadcast.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaygroundCard(enabled: Boolean) {
    val context = LocalContext.current
    fun send(cmd: String) = context.sendBroadcast(
        Intent(IslandOverlayController.ACTION_PLAYGROUND)
            .setPackage(context.packageName)
            .putExtra(IslandOverlayController.EXTRA_CMD, cmd),
    )
    GroupCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                if (enabled) "Tap the buttons, then try tapping, holding or swiping the island itself. \"Two at once\" shows a second item in a small bubble."
                else "Turn the island on first (Accessibility service or backup mode).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                FilledTonalButton(enabled = enabled, onClick = { send(IslandOverlayController.CMD_SHOW) }) { Text("Start demo") }
                FilledTonalButton(enabled = enabled, onClick = { send(IslandOverlayController.CMD_SWITCH) }) { Text("Change content") }
                FilledTonalButton(enabled = enabled, onClick = { send(IslandOverlayController.CMD_SPLIT) }) { Text("Two at once") }
                FilledTonalButton(enabled = enabled, onClick = { send(IslandOverlayController.CMD_EXPAND) }) { Text("Big view") }
                FilledTonalButton(enabled = enabled, onClick = { send(IslandOverlayController.CMD_COLLAPSE) }) { Text("Small view") }
                OutlinedButton(enabled = enabled, onClick = { send(IslandOverlayController.CMD_CLEAR) }) { Text("Stop demo") }
            }
        }
    }
}

@Composable
private fun StatusCard(settings: IslandSettings, status: PermissionStatus, onFix: () -> Unit) {
    val (label, detail, ok) = when {
        !settings.islandEnabled -> Triple("Island off", "Turn on \"Show island\" below.", false)
        status.accessibility -> Triple("Island running", "Shown over the camera, above the status bar.", true)
        settings.useFallbackOverlay && status.overlay -> Triple(
            "Running in backup mode",
            "In this mode the status bar sits above the island and takes taps on it. " +
                "Turn on the Accessibility service (tap here) for the real island over the camera.",
            true,
        )
        else -> Triple("Island not running", "Tap to finish setup.", false)
    }
    Card(
        onClick = onFix,
        colors = CardDefaults.cardColors(
            containerColor = if (ok) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = if (ok) SuccessGreen else Color(0xFFFF453A), modifier = Modifier.size(12.dp)) {}
            Spacer(Modifier.width(14.dp))
            Column {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium)
                if (!status.notificationListener) {
                    Text("Notification access is off: music, timers and notifications won't appear.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** "Golden glow · custom border" style subtitle for the Island style row. */
private fun styleSummary(s: IslandSettings): String = buildString {
    append(s.islandSkin.label)
    when (s.borderMode) {
        BorderMode.SKIN -> Unit
        BorderMode.CUSTOM -> append(" · custom border")
        BorderMode.NONE -> append(" · no border")
    }
}

/** Plain words for the animation speed buttons. */
private fun speedLabel(speed: AnimationSpeed): String = when (speed) {
    AnimationSpeed.RELAXED -> "Relaxed"
    AnimationSpeed.NORMAL -> "Normal"
    AnimationSpeed.SNAPPY -> "Fast"
}
