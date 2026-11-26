package com.codewithaj.pixelisland.ui.style

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.codewithaj.pixelisland.data.IslandSettings
import com.codewithaj.pixelisland.data.MusicBackground
import com.codewithaj.pixelisland.data.MusicBarStyle
import com.codewithaj.pixelisland.data.MusicColor
import com.codewithaj.pixelisland.island.IslandActivity
import com.codewithaj.pixelisland.island.skin.SkinPainter
import com.codewithaj.pixelisland.island.skin.SkinStyle
import com.codewithaj.pixelisland.island.skin.label
import com.codewithaj.pixelisland.island.view.Presentation
import com.codewithaj.pixelisland.island.view.content.MediaRenderer
import com.codewithaj.pixelisland.media.ArtProcessor
import com.codewithaj.pixelisland.media.MediaInfo
import com.codewithaj.pixelisland.ui.components.GroupCard

/*
 * Music card section of the Island style screen. The previews draw with the island's own
 * MediaRenderer and SkinPainter (plain Canvas code), so every bar effect looks exactly as it
 * will on the island. They animate only while this screen is open.
 */

/** Natural size of the expanded music card (dp), scaled down to fit each preview. */
private const val CARD_W_DP = 380f
private const val CARD_H_DP = 196f
private const val CARD_RADIUS_DP = 44f

/** A frame clock for the previews (uptime ms, like the island). Ticks only while composed. */
@Composable
internal fun rememberFrameClock(): MutableLongState {
    val t = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) withFrameMillis { t.longValue = SystemClock.uptimeMillis() }
    }
    return t
}

/** A made-up song with generated cover art, playing slowly so the bar creeps forward. */
@Composable
internal fun rememberPreviewMedia(): IslandActivity.Media = remember {
    val px = ArtProcessor.MAX_ART_PX
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    p.shader = LinearGradient(0f, 0f, px.toFloat(), px.toFloat(), ART_A.toInt(), ART_B.toInt(), Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, px.toFloat(), px.toFloat(), p)
    p.shader = null
    p.color = 0x66FFFFFF
    c.drawCircle(px * 0.68f, px * 0.36f, px * 0.24f, p)
    p.color = 0x553A0CA3
    c.drawCircle(px * 0.25f, px * 0.8f, px * 0.3f, p)
    val r = ArtProcessor.process(bmp)
    IslandActivity.Media(
        MediaInfo(
            packageName = "preview",
            title = "Song title",
            artist = "Artist",
            durationMs = 200_000L,
            playing = true,
            positionMs = 74_000L,
            positionUpdatedAt = SystemClock.elapsedRealtime(),
            speed = 0.25f,
            canPrevious = true,
            canNext = true,
            canSeek = true,
            art = r?.bitmap ?: bmp,
            accent = r?.accent ?: ART_A.toInt(),
            backdrop = r?.backdrop,
            sessionActivity = null,
        ),
    )
}

private val NoActions = object : MediaRenderer.Actions {
    override fun onPlayPause() = Unit
    override fun onNext() = Unit
    override fun onPrevious() = Unit
    override fun onSeek(positionMs: Long) = Unit
}

/** One renderer + painter + scratch objects per preview, reused every frame. */
private class CardDrawer(density: Float) {
    val painter = SkinPainter(density)
    val renderer = MediaRenderer(density, NoActions)
    val rect = RectF()
    val clip = Path()
}

@Composable
private fun rememberCardDrawer(): CardDrawer {
    val density = LocalDensity.current.density
    return remember(density) { CardDrawer(density) }
}

/** The expanded music card in [style] with seek bar [bar], scaled to fit this DrawScope. */
private fun DrawScope.drawMusicCard(d: CardDrawer, style: SkinStyle, bar: MusicBarStyle, media: IslandActivity.Media, now: Long) {
    val w = CARD_W_DP * density
    val h = CARD_H_DP * density
    val s = minOf(size.width / w, size.height / h)
    d.painter.setStyle(style)
    d.renderer.skinAccent = style.accent
    d.renderer.skinBar = bar
    d.renderer.skinBackdrop = style.mediaBackdrop
    drawIntoCanvas { cv ->
        val c = cv.nativeCanvas
        c.save()
        c.translate((size.width - w * s) / 2f, (size.height - h * s) / 2f)
        c.scale(s, s)
        d.rect.set(0f, 0f, w, h)
        val radius = CARD_RADIUS_DP * density
        d.painter.drawStatic(c, d.rect, radius, idle = false)
        d.clip.rewind()
        d.clip.addRoundRect(d.rect, radius, radius, Path.Direction.CW)
        c.clipPath(d.clip)
        d.renderer.draw(c, d.rect, Presentation.EXPANDED, 1f, now, media)
        c.restore()
    }
}

/** Big live preview of the music card with all current choices. */
@Composable
internal fun MusicCardPreview(style: SkinStyle, media: IslandActivity.Media, now: () -> Long) {
    val d = rememberCardDrawer()
    Surface(
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Preview of the music card" },
    ) {
        Box(Modifier.fillMaxWidth().background(PreviewBackground).padding(14.dp)) {
            Canvas(Modifier.fillMaxWidth().height(190.dp)) {
                drawMusicCard(d, style, style.mediaBar, media, now())
            }
        }
    }
}

/** Every bar effect side by side, each animating in a mini card with the current skin. */
@Composable
internal fun BarStyleGrid(
    settings: IslandSettings,
    style: SkinStyle,
    media: IslandActivity.Media,
    now: () -> Long,
    update: ((IslandSettings) -> IslandSettings) -> Unit,
) {
    val skinBar = SkinStyle.of(settings.islandSkin).mediaBar
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MusicBarStyle.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { bar ->
                    val shown = if (bar == MusicBarStyle.SKIN) skinBar else bar
                    BarTile(
                        title = if (bar == MusicBarStyle.SKIN) "Skin's own (${skinBar.label})" else bar.label,
                        selected = settings.musicBar == bar,
                        style = style,
                        bar = shown,
                        media = media,
                        now = now,
                        modifier = Modifier.weight(1f),
                    ) { update { it.copy(musicBar = bar) } }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BarTile(
    title: String,
    selected: Boolean,
    style: SkinStyle,
    bar: MusicBarStyle,
    media: IslandActivity.Media,
    now: () -> Long,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val d = rememberCardDrawer()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        border = if (selected) BorderStroke(2.dp, scheme.primary) else BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(Modifier.padding(10.dp)) {
            Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(14.dp)).background(PreviewBackground)) {
                Canvas(Modifier.fillMaxWidth().height(92.dp).padding(6.dp)) {
                    drawMusicCard(d, style, bar, media, now())
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

/** Card background and bar colour choices. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MusicOptionsCard(settings: IslandSettings, style: SkinStyle, update: ((IslandSettings) -> IslandSettings) -> Unit) {
    GroupCard {
        OptionTitle("Card background")
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Skin's own", settings.musicBackground == MusicBackground.SKIN) { update { it.copy(musicBackground = MusicBackground.SKIN) } }
            Chip("Plain", settings.musicBackground == MusicBackground.PLAIN) { update { it.copy(musicBackground = MusicBackground.PLAIN) } }
            Chip("Blurred album art", settings.musicBackground == MusicBackground.ALBUM_BLUR) { update { it.copy(musicBackground = MusicBackground.ALBUM_BLUR) } }
        }
        OptionTitle("Bar colour")
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Skin's own", settings.musicColor == MusicColor.SKIN) { update { it.copy(musicColor = MusicColor.SKIN) } }
            Chip("Album art", settings.musicColor == MusicColor.ALBUM) { update { it.copy(musicColor = MusicColor.ALBUM) } }
            Chip("Border colour", settings.musicColor == MusicColor.BORDER) { update { it.copy(musicColor = MusicColor.BORDER) } }
        }
        val hint = when (settings.musicColor) {
            MusicColor.SKIN -> if (SkinStyle.of(settings.islandSkin).accent != 0) "The colour that comes with the skin." else "This skin has no colour of its own, so the album art picks it."
            MusicColor.ALBUM -> "Changes with every song's cover."
            MusicColor.BORDER -> if (style.border != 0) "Matches the island's border." else "No border right now, so the skin's colour is used."
        }
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun OptionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}
