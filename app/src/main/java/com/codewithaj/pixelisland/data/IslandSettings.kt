package com.codewithaj.pixelisland.data

/**
 * Immutable snapshot of everything the user can configure.
 *
 * Calibration values are stored in dp. A value of [AUTO] means "derive from the display cutout",
 * so the island adapts if the same backup is restored on a different phone.
 */
data class IslandSettings(
    val islandEnabled: Boolean = true,
    val showIdlePill: Boolean = true,
    val hideInLandscape: Boolean = true,
    val hideInFullscreen: Boolean = true,
    /**
     * On by default: it only takes effect when the accessibility service is off and
     * "Display over other apps" is granted, and then it's the only way to show the island.
     */
    val useFallbackOverlay: Boolean = true,
    val onboardingDone: Boolean = false,
    /** True while the calibration screen is open; the overlay draws a guide outline. */
    val calibrating: Boolean = false,
    val calibration: Calibration = Calibration(),
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,

    // ---- Feature toggles ----
    val showMedia: Boolean = true,
    val showCalls: Boolean = true,
    val showTimers: Boolean = true,
    /** Navigation, deliveries/rides (Android 16 Live Updates) and determinate progress. */
    val showLiveUpdates: Boolean = true,
    val alertCharging: Boolean = true,
    val alertRinger: Boolean = true,
    val alertBluetooth: Boolean = true,
    /** VPN connected/disconnected and hotspot on/off. */
    val alertConnectivity: Boolean = true,
    val notificationPreviews: Boolean = true,
    /**
     * Channels of island-allowed apps that still pop up natively ([PopUpChannel] entries),
     * shown in Settings with a one-tap "turn off pop-up" fix.
     */
    val popUpChannels: Set<String> = emptySet(),

    // ---- Per-app filter (applies to notification previews and app-owned live activities) ----
    val appFilterMode: AppFilterMode = AppFilterMode.ALL_EXCEPT_BLOCKED,
    val appFilterPackages: Set<String> = emptySet(),
    /**
     * Also apply the per-app filter to music, calls, timers and live updates. Off: the filter is
     * for notifications only, so every music player works (2026-11-30, A12 report).
     */
    val appFilterLiveActivities: Boolean = false,

    // ---- Look (skins change colours and decorations only, never behaviour) ----
    val islandSkin: IslandSkin = IslandSkin.CLASSIC,
    val borderMode: BorderMode = BorderMode.SKIN,
    /** ARGB colour used when [borderMode] is [BorderMode.CUSTOM]. */
    val borderColor: Int = DEFAULT_CUSTOM_BORDER,
    /** Soft glow around the border (skin or custom). */
    val borderGlow: Boolean = true,
    // Music card looks, independent of the skin.
    val musicBar: MusicBarStyle = MusicBarStyle.SKIN,
    val musicBackground: MusicBackground = MusicBackground.SKIN,
    val musicColor: MusicColor = MusicColor.SKIN,
) {
    fun allowsApp(packageName: String): Boolean = when (appFilterMode) {
        AppFilterMode.ALL_EXCEPT_BLOCKED -> packageName !in appFilterPackages
        AppFilterMode.ONLY_SELECTED -> packageName in appFilterPackages
    }

    companion object {
        const val AUTO = -1f
        /** Gold: the first custom colour offered. */
        const val DEFAULT_CUSTOM_BORDER = 0xFFFFC21A.toInt()
    }
}

/** Island skins. [CLASSIC] is the original plain black pill and the default. */
enum class IslandSkin { CLASSIC, NEON, GOLD, NINJA, DRIP, WEB, NIGHT_BAT, CAT_EYES, RED_ARMOR }

/** Look of the music seek bar. [SKIN] = whatever the chosen skin comes with. */
enum class MusicBarStyle { SKIN, CLASSIC, GLOW, WAVE, PULSE, SPECTRUM }

/** Background of the expanded music card. [SKIN] = the skin's own choice. */
enum class MusicBackground { SKIN, PLAIN, ALBUM_BLUR }

/** Colour of the music bar and equaliser. */
enum class MusicColor {
    /** The skin's colour (album-art colour if the skin has none). */
    SKIN,
    /** Always the album-art colour. */
    ALBUM,
    /** The island's border colour (skin or custom), if there is a border. */
    BORDER,
}

/** Where the island's border colour comes from. */
enum class BorderMode {
    /** The skin's own border (Classic and Drip have none). */
    SKIN,
    /** [IslandSettings.borderColor], on any skin. */
    CUSTOM,
    /** No border, even if the skin has one. */
    NONE,
}

data class Calibration(
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val widthDp: Float = IslandSettings.AUTO,
    val heightDp: Float = IslandSettings.AUTO,
    /** [IslandSettings.AUTO] = fully rounded ends (height / 2). */
    val cornerRadiusDp: Float = IslandSettings.AUTO,
    /** Extra width (dp, can be negative) of the pill while it shows compact content (music, timers). */
    val compactExtraDp: Float = 0f,
    /** Width of the expanded card; [IslandSettings.AUTO] = screen width minus margins (max 420 dp). */
    val expandedWidthDp: Float = IslandSettings.AUTO,
)

/** "package · channel id · channel name" stored as one string in a DataStore string set. */
object PopUpChannel {
    private const val SEP = '\u001F' // unit separator: never appears in package/channel ids

    data class Entry(val packageName: String, val channelId: String, val channelName: String)

    fun prefix(packageName: String, channelId: String) = "$packageName$SEP$channelId$SEP"
    fun encode(packageName: String, channelId: String, channelName: String) =
        prefix(packageName, channelId) + channelName

    fun decode(s: String): Entry? {
        val parts = s.split(SEP)
        return if (parts.size == 3) Entry(parts[0], parts[1], parts[2]) else null
    }
}

/** How [IslandSettings.appFilterPackages] is interpreted. */
enum class AppFilterMode {
    /** Every app may appear, except the listed ones (blocklist). */
    ALL_EXCEPT_BLOCKED,
    /** Only the listed apps may appear (allowlist). */
    ONLY_SELECTED,
}

/** Global multiplier applied to spring stiffness (see island/animation/AnimationSpec, Phase 2). */
enum class AnimationSpeed(val stiffnessMultiplier: Float) {
    RELAXED(0.7f),
    NORMAL(1f),
    SNAPPY(1.4f),
}
