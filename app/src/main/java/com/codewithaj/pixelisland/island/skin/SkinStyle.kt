package com.codewithaj.pixelisland.island.skin

import com.codewithaj.pixelisland.data.BorderMode
import com.codewithaj.pixelisland.data.IslandSettings
import com.codewithaj.pixelisland.data.IslandSkin
import com.codewithaj.pixelisland.data.MusicBackground
import com.codewithaj.pixelisland.data.MusicBarStyle
import com.codewithaj.pixelisland.data.MusicColor

/** Extra character drawn on top of the plain shape. */
enum class Decoration(
    /** Shown only while the island is idle (no content to cover); fades out when content comes. */
    val idleOnly: Boolean,
) {
    NONE(false),
    /** Paint drips hanging from the bottom edge (all modes). */
    DRIPS(false),
    /** Two angry eyes either side of the camera. */
    EYES(true),
    /** Two small bat silhouettes either side of the camera. */
    BATS(true),
    /** Two glowing almond cat eyes with slit pupils. */
    CAT_EYES(true),
    /** A glowing power-core ring around the camera. */
    CORE(true),
}

/** Faint lines drawn inside the shape, behind the content. Stronger while idle. */
enum class Pattern {
    NONE,
    /** A spider web spun around the camera. */
    WEB,
    /** Armour panel seams. */
    PLATES,
}

/**
 * Fully resolved look of the island: the skin plus the user's border and music choices. Skins only
 * change how things are painted; geometry, content, gestures and timing are untouched.
 */
data class SkinStyle(
    /** Fill gradient, top to bottom. Equal colours = solid fill. */
    val fillTop: Int = BLACK,
    val fillBottom: Int = BLACK,
    /** Border colour; 0 = no border (and then no glow). */
    val border: Int = 0,
    val borderWidthDp: Float = 1.5f,
    /** Glow radius around the border; 0 = no glow. */
    val glowDp: Float = 0f,
    val decoration: Decoration = Decoration.NONE,
    /** Colour of the decoration (bats, cat eyes, core); 0 = the decoration's own colours. */
    val decorColor: Int = 0,
    val pattern: Pattern = Pattern.NONE,
    val patternColor: Int = BLACK,
    /** Music seek bar + equaliser colour; 0 = default (colour from the album art). */
    val accent: Int = 0,
    /** Music seek bar look (never [MusicBarStyle.SKIN] once resolved). */
    val mediaBar: MusicBarStyle = MusicBarStyle.CLASSIC,
    /** Blurred album art behind the expanded music card. */
    val mediaBackdrop: Boolean = false,
) {
    val isGradient: Boolean get() = fillTop != fillBottom
    private val glowsDp: Float get() = if (border != 0) glowDp else 0f

    /** How far the skin paints below the shape (glow, drips), so windows can make room. */
    val outsetBottomDp: Float get() = maxOf(glowsDp, if (decoration == Decoration.DRIPS) DRIP_OUTSET_DP else 0f)

    /** How far the skin paints beside the shape (glow). */
    val outsetSideDp: Float get() = glowsDp

    /** Something fades between idle and content (idle-only decoration or a pattern). */
    val hasIdleFade: Boolean get() = decoration.idleOnly || pattern != Pattern.NONE

    companion object {
        const val BLACK = 0xFF000000.toInt()
        const val DEFAULT_GLOW_DP = 10f
        /** Longest drip incl. its drop (see [SkinPainter.drawDrips]) plus a little room. */
        const val DRIP_OUTSET_DP = 38f

        val CLASSIC = SkinStyle()

        fun of(skin: IslandSkin): SkinStyle = when (skin) {
            IslandSkin.CLASSIC -> CLASSIC
            IslandSkin.NEON -> SkinStyle(
                fillTop = 0xFF3B1153.toInt(),
                fillBottom = 0xFF14061D.toInt(),
                border = NEON_PINK,
                glowDp = 10f,
                accent = NEON_PINK,
                mediaBar = MusicBarStyle.WAVE,
                mediaBackdrop = true,
            )
            IslandSkin.GOLD -> SkinStyle(
                border = GOLD, borderWidthDp = 2f, glowDp = 12f,
                accent = GOLD, mediaBar = MusicBarStyle.GLOW,
            )
            IslandSkin.NINJA -> SkinStyle(
                fillTop = 0xFF1C1C21.toInt(),
                fillBottom = 0xFF060607.toInt(),
                border = NINJA_RED,
                glowDp = 10f,
                decoration = Decoration.EYES,
                accent = NINJA_RED,
                mediaBar = MusicBarStyle.PULSE,
            )
            IslandSkin.DRIP -> SkinStyle(decoration = Decoration.DRIPS)
            IslandSkin.WEB -> SkinStyle(
                fillTop = 0xFFD0142C.toInt(),
                fillBottom = 0xFF7A0A1C.toInt(),
                border = WEB_BLUE,
                borderWidthDp = 2f,
                glowDp = 8f,
                pattern = Pattern.WEB,
                patternColor = 0xFF14050A.toInt(),
                accent = WEB_BLUE,
                mediaBar = MusicBarStyle.WAVE,
            )
            IslandSkin.NIGHT_BAT -> SkinStyle(
                fillTop = 0xFF2B2D33.toInt(),
                fillBottom = 0xFF0A0B0E.toInt(),
                border = BAT_YELLOW,
                glowDp = 8f,
                decoration = Decoration.BATS,
                decorColor = BAT_YELLOW,
                accent = BAT_YELLOW,
                mediaBar = MusicBarStyle.GLOW,
            )
            IslandSkin.CAT_EYES -> SkinStyle(
                fillTop = 0xFF2A1238.toInt(),
                fillBottom = 0xFF0B0510.toInt(),
                border = CAT_PURPLE,
                glowDp = 10f,
                decoration = Decoration.CAT_EYES,
                decorColor = 0xFF8CFF5A.toInt(),
                accent = CAT_PURPLE,
                mediaBar = MusicBarStyle.PULSE,
                mediaBackdrop = true,
            )
            IslandSkin.RED_ARMOR -> SkinStyle(
                fillTop = 0xFFB3121B.toInt(),
                fillBottom = 0xFF4E080C.toInt(),
                border = ARMOR_GOLD,
                borderWidthDp = 2f,
                glowDp = 8f,
                decoration = Decoration.CORE,
                decorColor = 0xFF9FF3FF.toInt(),
                pattern = Pattern.PLATES,
                patternColor = ARMOR_GOLD,
                accent = ARMOR_GOLD,
                mediaBar = MusicBarStyle.SPECTRUM,
            )
        }

        /** The chosen skin with the user's border, glow and music choices applied. */
        fun resolve(s: IslandSettings): SkinStyle {
            val base = of(s.islandSkin)
            val bordered = when (s.borderMode) {
                BorderMode.SKIN -> base
                BorderMode.CUSTOM -> base.copy(
                    border = s.borderColor,
                    glowDp = if (base.glowDp > 0f) base.glowDp else DEFAULT_GLOW_DP,
                )
                BorderMode.NONE -> base.copy(border = 0)
            }
            val glowed = if (s.borderGlow) bordered else bordered.copy(glowDp = 0f)
            return glowed.copy(
                mediaBar = if (s.musicBar == MusicBarStyle.SKIN) base.mediaBar else s.musicBar,
                mediaBackdrop = when (s.musicBackground) {
                    MusicBackground.SKIN -> base.mediaBackdrop
                    MusicBackground.PLAIN -> false
                    MusicBackground.ALBUM_BLUR -> true
                },
                accent = when (s.musicColor) {
                    MusicColor.SKIN -> base.accent
                    MusicColor.ALBUM -> 0
                    MusicColor.BORDER -> if (glowed.border != 0) glowed.border else base.accent
                },
            )
        }

        private const val NEON_PINK = 0xFFFF3EA5.toInt()
        private const val GOLD = 0xFFFFC21A.toInt()
        private const val NINJA_RED = 0xFFFF2B2B.toInt()
        private const val WEB_BLUE = 0xFF2F6BFF.toInt()
        private const val BAT_YELLOW = 0xFFFFD21F.toInt()
        private const val CAT_PURPLE = 0xFFB266FF.toInt()
        private const val ARMOR_GOLD = 0xFFFFC94A.toInt()
    }
}

val IslandSkin.label: String
    get() = when (this) {
        IslandSkin.CLASSIC -> "Classic"
        IslandSkin.NEON -> "Neon"
        IslandSkin.GOLD -> "Golden glow"
        IslandSkin.NINJA -> "Ninja"
        IslandSkin.DRIP -> "Drip"
        IslandSkin.WEB -> "Web slinger"
        IslandSkin.NIGHT_BAT -> "Night bat"
        IslandSkin.CAT_EYES -> "Cat eyes"
        IslandSkin.RED_ARMOR -> "Red armor"
    }

val IslandSkin.blurb: String
    get() = when (this) {
        IslandSkin.CLASSIC -> "The original black pill"
        IslandSkin.NEON -> "Violet glass, pink glow, wavy music bar"
        IslandSkin.GOLD -> "Black with a warm golden halo"
        IslandSkin.NINJA -> "Red glow and watchful eyes while idle"
        IslandSkin.DRIP -> "Ink dripping from the edge"
        IslandSkin.WEB -> "Red with a web around the camera, blue glow"
        IslandSkin.NIGHT_BAT -> "Dark grey, yellow glow, bats while idle"
        IslandSkin.CAT_EYES -> "Purple night with glowing cat eyes"
        IslandSkin.RED_ARMOR -> "Red and gold plates with a glowing core"
    }

val MusicBarStyle.label: String
    get() = when (this) {
        MusicBarStyle.SKIN -> "Skin's own"
        MusicBarStyle.CLASSIC -> "Classic"
        MusicBarStyle.GLOW -> "Glow"
        MusicBarStyle.WAVE -> "Wave"
        MusicBarStyle.PULSE -> "Pulse"
        MusicBarStyle.SPECTRUM -> "Spectrum"
    }
