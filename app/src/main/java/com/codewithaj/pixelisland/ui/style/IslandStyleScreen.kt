package com.codewithaj.pixelisland.ui.style

import android.graphics.RectF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.codewithaj.pixelisland.ServiceLocator
import com.codewithaj.pixelisland.data.BorderMode
import com.codewithaj.pixelisland.data.IslandSettings
import com.codewithaj.pixelisland.data.IslandSkin
import com.codewithaj.pixelisland.island.skin.SkinPainter
import com.codewithaj.pixelisland.island.skin.SkinStyle
import com.codewithaj.pixelisland.island.skin.blurb
import com.codewithaj.pixelisland.island.skin.label
import com.codewithaj.pixelisland.ui.components.GroupCard
import com.codewithaj.pixelisland.ui.components.IsletTopBar
import com.codewithaj.pixelisland.ui.components.SectionTitle
import com.codewithaj.pixelisland.ui.components.SwitchRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Skins and border colour. Every choice is written straight to settings, so the real island at
 * the top of the screen changes live; the previews here use the island's own painter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslandStyleScreen(settings: IslandSettings, onBack: () -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val update: ((IslandSettings) -> IslandSettings) -> Unit = { t ->
        ServiceLocator.appScope.launch { ServiceLocator.settings.update(t) }
    }
    val style = remember(settings.islandSkin, settings.borderMode, settings.borderColor, settings.borderGlow, settings.musicBar, settings.musicBackground, settings.musicColor) {
        SkinStyle.resolve(settings)
    }

    val media = rememberPreviewMedia()
    val frame = rememberFrameClock()
    val painterNow: () -> Long = { frame.longValue }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { IsletTopBar("Island style", scroll, onBack = onBack) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item { StylePreview(style) }
            item {
                Text(
                    "The island at the top of your screen changes as you choose. Skins only change the look: " +
                        "everything works exactly the same.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }

            item { SectionTitle("Skin") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    IslandSkin.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { skin ->
                                SkinCard(
                                    skin = skin,
                                    selected = skin == settings.islandSkin,
                                    modifier = Modifier.weight(1f),
                                ) { update { it.copy(islandSkin = skin) } }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            item { SectionTitle("Border") }
            item { BorderCard(settings, style, update) }

            item { SectionTitle("Music card") }
            item { MusicCardPreview(style, media, painterNow) }
            item {
                Text(
                    "Bar effects work on every skin. Tap one to use it; the moving styles only move while music plays.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                )
            }
            item { BarStyleGrid(settings, style, media, painterNow, update) }
            item { MusicOptionsCard(settings, style, update) }
        }
    }
}

// ---- Previews ------------------------------------------------------------------------------------

internal val PreviewBackground = Brush.verticalGradient(listOf(Color(0xFF5C6079), Color(0xFF2A2C38)))
internal const val ART_A = 0xFFFF375F
internal const val ART_B = 0xFFFF9F0A
private const val DEFAULT_EQ = 0xFF30D158

/** A phone's top edge with the idle island, and the same skin showing music. */
@Composable
private fun StylePreview(style: SkinStyle) {
    Surface(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Preview of the island style" }) {
        Box(Modifier.fillMaxWidth().height(176.dp).background(PreviewBackground)) {
            val painter = rememberPainter()
            val rect = remember { RectF() }
            Canvas(Modifier.fillMaxWidth().height(176.dp)) {
                painter.setStyle(style)
                // Status bar.
                val sb = 11.dp.toPx()
                drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(22.dp.toPx(), sb))
                drawLine(Color.White.copy(alpha = 0.85f), Offset(30.dp.toPx(), sb), Offset(48.dp.toPx(), sb), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(size.width - 44.dp.toPx(), sb), Offset(size.width - 22.dp.toPx(), sb), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)

                // Idle pill over the "camera".
                val h = 26.dp.toPx()
                val w = h * 3.4f
                rect.set(center.x - w / 2f, 4.dp.toPx(), center.x + w / 2f, 4.dp.toPx() + h)
                drawIntoCanvas { painter.drawStatic(it.nativeCanvas, rect, h / 2f, idle = true) }

                // Compact music pill.
                val ch = 36.dp.toPx()
                val cw = (size.width * 0.72f).coerceAtMost(300.dp.toPx())
                val top = 92.dp.toPx()
                rect.set(center.x - cw / 2f, top, center.x + cw / 2f, top + ch)
                drawIntoCanvas { painter.drawStatic(it.nativeCanvas, rect, ch / 2f, idle = false) }
                drawMusicContent(rect, ch, style)
            }
        }
    }
}

/** Album art on the left and four equaliser bars (skin accent, else the "art" colour) on the right. */
private fun DrawScope.drawMusicContent(rect: RectF, h: Float, style: SkinStyle) {
    val art = h * 0.64f
    val artLeft = rect.left + (h - art) / 2f
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(ART_A), Color(ART_B)), start = Offset(artLeft, rect.top), end = Offset(artLeft + art, rect.bottom)),
        topLeft = Offset(artLeft, rect.centerY() - art / 2f),
        size = androidx.compose.ui.geometry.Size(art, art),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(art * 0.24f),
    )
    val eq = Color(if (style.accent != 0) style.accent else DEFAULT_EQ.toInt())
    val barW = h * 0.09f
    val levels = floatArrayOf(0.55f, 0.9f, 0.4f, 0.7f)
    for (i in 0 until 4) {
        val x = rect.right - h * 0.5f - (3 - i) * barW * 1.8f
        val bh = h * 0.5f * levels[i]
        drawLine(eq, Offset(x, rect.centerY() - bh / 2f), Offset(x, rect.centerY() + bh / 2f), strokeWidth = barW, cap = StrokeCap.Round)
    }
}

@Composable
internal fun rememberPainter(): SkinPainter {
    val density = LocalDensity.current.density
    return remember(density) { SkinPainter(density) }
}

@Composable
private fun SkinCard(skin: IslandSkin, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        border = if (selected) BorderStroke(2.dp, scheme.primary) else BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(Modifier.padding(10.dp)) {
            val painter = rememberPainter()
            val rect = remember { RectF() }
            val skinStyle = remember(skin) { SkinStyle.of(skin) }
            Box(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(14.dp)).background(PreviewBackground)) {
                Canvas(Modifier.fillMaxWidth().height(70.dp)) {
                    painter.setStyle(skinStyle)
                    val h = 22.dp.toPx()
                    val w = h * 3.4f
                    rect.set(center.x - w / 2f, 10.dp.toPx(), center.x + w / 2f, 10.dp.toPx() + h)
                    drawIntoCanvas { painter.drawStatic(it.nativeCanvas, rect, h / 2f, idle = true) }
                }
                if (selected) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).background(scheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Check, contentDescription = "Selected", tint = scheme.onPrimary, modifier = Modifier.size(14.dp)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(skin.label, style = MaterialTheme.typography.titleSmall)
            Text(skin.blurb, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, minLines = 2)
        }
    }
}

// ---- Border --------------------------------------------------------------------------------------

private val PRESETS = intArrayOf(
    0xFFFFC21A.toInt(), // gold
    0xFFFF2B2B.toInt(), // red
    0xFFFF3EA5.toInt(), // pink
    0xFFA855F7.toInt(), // purple
    0xFF3B82F6.toInt(), // blue
    0xFF22D3EE.toInt(), // cyan
    0xFF34D399.toInt(), // green
    0xFFFFFFFF.toInt(), // white
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BorderCard(settings: IslandSettings, style: SkinStyle, update: ((IslandSettings) -> IslandSettings) -> Unit) {
    GroupCard {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BorderModeChip("Skin's own", settings.borderMode == BorderMode.SKIN) { update { it.copy(borderMode = BorderMode.SKIN) } }
            BorderModeChip("Custom", settings.borderMode == BorderMode.CUSTOM) { update { it.copy(borderMode = BorderMode.CUSTOM) } }
            BorderModeChip("None", settings.borderMode == BorderMode.NONE) { update { it.copy(borderMode = BorderMode.NONE) } }
        }
        val hint = when (settings.borderMode) {
            BorderMode.SKIN -> if (SkinStyle.of(settings.islandSkin).border != 0) "Uses the colour that comes with the skin." else
                "${settings.islandSkin.label} has no border. Pick Custom to add one."
            BorderMode.CUSTOM -> "Your colour, on any skin."
            BorderMode.NONE -> "No border, even on skins that have one."
        }
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (settings.borderMode == BorderMode.CUSTOM) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PRESETS.forEach { c ->
                    Swatch(c, selected = settings.borderColor == c) { update { it.copy(borderColor = c) } }
                }
            }
            ColorPicker(settings.borderColor) { c -> update { it.copy(borderColor = c) } }
        }

        SwitchRow(
            "Glow",
            subtitle = if (style.border == 0) "Needs a border" else "Soft light around the border",
            checked = settings.borderGlow,
            enabled = style.border != 0,
        ) { v -> update { it.copy(borderGlow = v) } }
    }
}

@Composable
private fun BorderModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun Swatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color(color))
            .border(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else scheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Border colour" },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            val light = android.graphics.Color.luminance(color) > 0.6f
            Icon(Icons.Filled.Check, contentDescription = null, tint = if (light) Color.Black else Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Hue + shade sliders. Shade runs dark → pure colour → pastel/white. The sliders keep their own
 * positions while dragging and write the colour with a short debounce, like Calibration.
 */
@Composable
private fun ColorPicker(color: Int, onColor: (Int) -> Unit) {
    var hue by remember { mutableFloatStateOf(hueShadeOf(color).first) }
    var shade by remember { mutableFloatStateOf(hueShadeOf(color).second) }
    // Only write after the user moved a slider (opening the picker must not nudge a preset colour).
    var moved by remember { mutableStateOf(false) }
    val picked = colorFrom(hue, shade)

    // A swatch tap changes the colour from outside: move the sliders to match.
    // Our own debounced writes come back equal to `picked` and leave them alone.
    LaunchedEffect(color) {
        if (color != colorFrom(hue, shade)) {
            moved = false
            val (h, s) = hueShadeOf(color)
            hue = h
            shade = s
        }
    }

    LaunchedEffect(hue, shade) {
        if (!moved) return@LaunchedEffect
        delay(WRITE_DEBOUNCE_MS)
        if (picked != color) onColor(picked)
    }

    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(Color(picked)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
            Spacer(Modifier.size(10.dp))
            Text("Pick any colour", style = MaterialTheme.typography.bodyMedium)
        }
        GradientSlider(
            label = "Hue",
            value = hue,
            range = 0f..360f,
            brush = Brush.horizontalGradient((0..6).map { i -> Color(android.graphics.Color.HSVToColor(floatArrayOf(i * 60f, 1f, 1f))) }),
            thumb = Color(colorFrom(hue, 0.5f)),
        ) { hue = it; moved = true }
        GradientSlider(
            label = "Shade",
            value = shade,
            range = 0f..1f,
            brush = Brush.horizontalGradient(listOf(Color(colorFrom(hue, 0f)), Color(colorFrom(hue, 0.5f)), Color.White)),
            thumb = Color(picked),
        ) { shade = it; moved = true }
    }
}

@Composable
private fun GradientSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    brush: Brush,
    thumb: Color,
    onChange: (Float) -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(10.dp).clip(CircleShape).background(brush))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = thumb,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

private const val WRITE_DEBOUNCE_MS = 60L
private const val DARKEST = 0.35f

/** shade 0 = dark, 0.5 = pure colour, 1 = white. */
private fun colorFrom(hue: Float, shade: Float): Int {
    val s: Float
    val v: Float
    if (shade <= 0.5f) {
        s = 1f
        v = DARKEST + (1f - DARKEST) * (shade / 0.5f)
    } else {
        s = 1f - (shade - 0.5f) / 0.5f
        v = 1f
    }
    return android.graphics.Color.HSVToColor(floatArrayOf(hue, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
}

private fun hueShadeOf(color: Int): Pair<Float, Float> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color, hsv)
    val shade = if (hsv[2] >= 0.999f) 0.5f + (1f - hsv[1]) * 0.5f
    else ((hsv[2] - DARKEST) / (1f - DARKEST) * 0.5f).coerceIn(0f, 0.5f)
    return hsv[0] to shade
}
