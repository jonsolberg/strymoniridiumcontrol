package se.jonsolberg.iridium.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.jonsolberg.iridium.model.pct
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

val FaceText = Color(0xFFF1EEE8)
val FaceTextDim = Color(0xFF9C9890)
val LedRed = Color(0xFFFF3B30)
val LedBlue = Color(0xFF3D8BFF)
val LedGreen = Color(0xFF34D058)

private val labelStyle = TextStyle(
    color = FaceText, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.2.sp,
)

/**
 * Matte black powder-coated enclosure top, like the Iridium: flat colour, fine grain,
 * a soft bevel along the front edge and small corner radii.
 */
fun Modifier.brushedMetal(corner: Dp = 10.dp): Modifier = this.drawWithCache {
    val rnd = Random(7)
    val grain = List((size.width * size.height / 700f).toInt().coerceAtMost(6000)) {
        Triple(Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height), rnd.nextFloat() * 0.045f, rnd.nextBoolean())
    }
    val base = Brush.verticalGradient(listOf(Color(0xFF1D1D1F), Color(0xFF19191A), Color(0xFF151516)))
    val edge = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.09f), 0.025f to Color.Transparent,
        0.96f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f),
    )
    val r = CornerRadius(corner.toPx())
    onDrawBehind {
        drawRoundRect(base, cornerRadius = r)
        grain.forEach { (o, a, light) ->
            drawCircle((if (light) Color.White else Color.Black).copy(alpha = a), radius = 0.9f, center = o)
        }
        drawRoundRect(edge, cornerRadius = r)
        drawRoundRect(Color.White.copy(alpha = 0.06f), cornerRadius = r, style = Stroke(1.2f))
    }
}

/** The tops of the input/output jacks that stick up behind the pedal. */
fun DrawScope.drawJacks(xs: List<Float>, jackW: Float) {
    val h = size.height
    xs.forEach { fx ->
        val cx = size.width * fx
        val tl = Offset(cx - jackW / 2, h * 0.15f)
        drawRoundRect(
            Brush.horizontalGradient(
                listOf(Color(0xFF5E6064), Color(0xFFC9CBCE), Color(0xFF8A8D91), Color(0xFF4A4C50)),
                startX = tl.x, endX = tl.x + jackW,
            ),
            topLeft = tl, size = Size(jackW, h), cornerRadius = CornerRadius(jackW * 0.18f),
        )
    }
}

// ------------------------------------------------------------------ knob

/**
 * Rotary knob, 0..127, label underneath like on the pedal.
 * Drag up/right to turn clockwise, double-tap to centre. The value shows while turning.
 */
@Composable
fun PedalKnob(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    knobSize: Dp = 68.dp,
    format: (Int) -> String = { "${pct(it)}" },
    showLabel: Boolean = true,
) {
    var dragging by remember { mutableStateOf(false) }
    var accum by remember { mutableFloatStateOf(value.toFloat()) }
    val latestValue by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) { if (!dragging) accum = value.toFloat() }
    val pxPerStep = with(LocalDensity.current) { 1.5.dp.toPx() }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(knobSize)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            dragging = true
                            accum = latestValue.toFloat()
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, drag ->
                        change.consume()
                        accum = (accum + (drag.x - drag.y) / pxPerStep).coerceIn(0f, 127f)
                        val nv = accum.roundToInt()
                        if (nv != latestValue) latestChange(nv)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { latestChange(64) })
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) { drawKnob(value) }
            if (dragging) {
                Box(
                    Modifier
                        .background(Color(0xE0101010), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(format(value), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(label, style = labelStyle, maxLines = 1)
        }
    }
}

private val aluminium = listOf(
    Color(0xFF6F7277), Color(0xFFBFC2C6), Color(0xFFF7F7F8), Color(0xFFDADCDF),
    Color(0xFF8E9196), Color(0xFFB9BCC0), Color(0xFF75787D),
)

private fun DrawScope.drawKnob(value: Int) {
    val r = size.minDimension / 2f
    val c = center
    // soft shadow on the enclosure
    drawCircle(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), center = c + Offset(0f, r * 0.12f), radius = r * 1.02f),
        radius = r * 1.02f, center = c + Offset(0f, r * 0.12f),
    )
    // black skirt with broad flutes, like the Strymon knob
    val flutes = 9
    val path = androidx.compose.ui.graphics.Path()
    val steps = 180
    for (i in 0..steps) {
        val t = i * 2.0 * Math.PI / steps
        val rr = r * (0.935f + 0.035f * cos(flutes * t).toFloat())
        val p = c + Offset((cos(t) * rr).toFloat(), (sin(t) * rr).toFloat())
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, Brush.radialGradient(listOf(Color(0xFF2E2E31), Color(0xFF151517), Color(0xFF060607)), center = c - Offset(r * 0.2f, r * 0.3f), radius = r * 1.3f))
    // flute shading: faint light/dark wedges
    for (i in 0 until flutes) {
        val a = i * 2.0 * Math.PI / flutes
        val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
        drawLine(Color.White.copy(alpha = 0.05f), c + Offset(ca * r * 0.62f, sa * r * 0.62f), c + Offset(ca * r * 0.93f, sa * r * 0.93f), strokeWidth = r * 0.10f, cap = StrokeCap.Round)
    }
    drawPath(path, Color.White.copy(alpha = 0.10f), style = Stroke(1.2f))
    // white pointer line on the skirt
    val pa = Math.toRadians((120f + 300f * value / 127f).toDouble())
    val pc = cos(pa).toFloat(); val ps = sin(pa).toFloat()
    drawLine(
        Color(0xFFF7F5F0), c + Offset(pc * r * 0.66f, ps * r * 0.66f), c + Offset(pc * r * 0.90f, ps * r * 0.90f),
        strokeWidth = r * 0.065f, cap = StrokeCap.Round,
    )
    // polished aluminium cap: bright vertical band, darker sides
    val cap = r * 0.56f
    drawCircle(Color.Black.copy(alpha = 0.75f), radius = cap * 1.06f, center = c)
    drawCircle(Brush.horizontalGradient(aluminium, startX = c.x - cap, endX = c.x + cap), radius = cap, center = c)
    drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), center = c - Offset(cap * 0.15f, cap * 0.45f), radius = cap * 0.8f),
        radius = cap, center = c,
    )
    for (k in 1..6) drawCircle(Color.Black.copy(alpha = 0.04f), radius = cap * k / 7f, center = c, style = Stroke(0.8f))
    drawCircle(Color.Black.copy(alpha = 0.35f), radius = cap, center = c, style = Stroke(1.2f))
}

// ------------------------------------------------------------------ 3-way mini toggle

/**
 * Mini toggle switch with its title above and the position names beside it,
 * on the left ([labelsLeft]) or right, as printed on the pedal.
 */
@Composable
fun ThreeWayToggle(
    label: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelsLeft: Boolean = false,
    height: Dp = 60.dp,
) {
    val latestSelect by rememberUpdatedState(onSelect)
    val labels = @Composable {
        Column(
            Modifier.height(height),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = if (labelsLeft) Alignment.End else Alignment.Start,
        ) {
            options.forEachIndexed { i, o ->
                Text(
                    o,
                    color = if (i == selected) FaceText else FaceTextDim.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { latestSelect(i) },
                )
            }
        }
    }
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
        if (labelsLeft) {
            labels()
            Spacer(Modifier.size(6.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = labelStyle)
            Spacer(Modifier.height(2.dp))
            Canvas(
                Modifier
                    .size(width = height * 0.5f, height = height)
                    .pointerInput(Unit) {
                        detectTapGestures { off ->
                            latestSelect((off.y / size.height * 3).toInt().coerceIn(0, 2))
                        }
                    },
            ) { drawToggle(selected) }
        }
        if (!labelsLeft) {
            Spacer(Modifier.size(6.dp))
            labels()
        }
    }
}

/** Just the mini toggle (no text): tap the top, middle or bottom third to choose a position. */
@Composable
fun MiniToggle(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val latestSelect by rememberUpdatedState(onSelect)
    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures { off -> latestSelect((off.y / size.height * 3).toInt().coerceIn(0, 2)) }
        },
    ) { drawToggle(selected) }
}

/** Just the footswitch (no label or LED). */
@Composable
fun Stomp(onTap: () -> Unit, modifier: Modifier = Modifier, onLongPress: (() -> Unit)? = null) {
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { tap() },
                onLongPress = { long?.invoke() },
            )
        },
    ) { drawFootswitch(pressed) }
}

private val chrome = listOf(Color(0xFFF2F2F2), Color(0xFF8C8F94), Color(0xFFE0E0E0), Color(0xFF6B6E73), Color(0xFFF2F2F2))

private fun DrawScope.drawToggle(pos: Int) {
    val w = size.width
    val c = center
    // hex nut
    drawCircle(Color.Black.copy(alpha = 0.5f), radius = w * 0.40f, center = c + Offset(0f, w * 0.05f))
    drawCircle(Brush.sweepGradient(chrome, c), radius = w * 0.36f, center = c)
    drawCircle(Color(0xFF2B2C2F), radius = w * 0.20f, center = c)
    val tipY = when (pos) {
        0 -> size.height * 0.16f
        2 -> size.height * 0.84f
        else -> c.y
    }
    if (pos == 1) {
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF8A8D92)), center = c, radius = w * 0.2f), radius = w * 0.17f, center = c)
    } else {
        val tip = Offset(c.x, tipY)
        drawLine(
            Brush.linearGradient(listOf(Color(0xFFE0E0E0), Color(0xFF7B7E83)), start = Offset(c.x - w * 0.08f, 0f), end = Offset(c.x + w * 0.08f, 0f)),
            c, tip, strokeWidth = w * 0.14f, cap = StrokeCap.Round,
        )
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF9A9DA2)), center = tip, radius = w * 0.14f), radius = w * 0.12f, center = tip)
    }
}

// ------------------------------------------------------------------ footswitch & LED

@Composable
fun Led(color: Color, on: Boolean, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        if (on) {
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent), center = center, radius = r), radius = r)
            drawCircle(Brush.radialGradient(listOf(Color.White, color), center = center, radius = r * 0.45f), radius = r * 0.40f)
        } else {
            drawCircle(color.copy(alpha = 0.22f), radius = r * 0.40f)
            drawCircle(Color.Black.copy(alpha = 0.4f), radius = r * 0.40f, style = Stroke(1f))
        }
    }
}

/** Label and LED above, chrome square-cap footswitch below, as on the pedal. */
@Composable
fun Footswitch(
    label: String,
    ledColor: Color,
    ledOn: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    switchSize: Dp = 64.dp,
    gap: Dp = 12.dp,
) {
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = labelStyle)
        Spacer(Modifier.height(4.dp))
        Led(ledColor, ledOn)
        Spacer(Modifier.height(gap))
        Canvas(
            Modifier
                .size(switchSize)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            tryAwaitRelease()
                            pressed = false
                        },
                        onTap = { tap() },
                        onLongPress = { long?.invoke() },
                    )
                },
        ) { drawFootswitch(pressed) }
    }
}

/**
 * Footswitch as on the Iridium: a rounded-square chrome bezel, a dark gap and a
 * rounded-square brushed-silver cap that moves down a little when pressed.
 */
private fun DrawScope.drawFootswitch(pressed: Boolean) {
    val s = size.minDimension * 0.74f
    val c = center
    fun rr(side: Float, radius: Float, dy: Float = 0f) = Pair(Offset(c.x - side / 2, c.y - side / 2 + dy), Size(side, side)) to CornerRadius(side * radius)

    // shadow on the enclosure
    val (sh, shr) = rr(s * 0.94f, 0.30f, s * 0.05f)
    drawRoundRect(Color.Black.copy(alpha = 0.55f), topLeft = sh.first, size = sh.second, cornerRadius = shr)
    // chrome bezel
    val (bz, bzr) = rr(s * 0.92f, 0.30f)
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFFF4F5F6), Color(0xFF9DA0A5), Color(0xFFE3E4E6), Color(0xFF6E7176)), start = bz.first, end = bz.first + Offset(bz.second.width, bz.second.height)),
        topLeft = bz.first, size = bz.second, cornerRadius = bzr,
    )
    drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft = bz.first, size = bz.second, cornerRadius = bzr, style = Stroke(1.2f))
    val (kn, knr) = rr(s * 0.86f, 0.28f)
    drawRoundRect(
        Color.Black.copy(alpha = 0.22f), topLeft = kn.first, size = kn.second, cornerRadius = knr,
        style = Stroke(width = s * 0.035f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(s * 0.012f, s * 0.018f))),
    )
    // dark gap
    val (gp, gpr) = rr(s * 0.80f, 0.26f)
    drawRoundRect(Color(0xFF0E0E10), topLeft = gp.first, size = gp.second, cornerRadius = gpr)
    // brushed-silver cap
    val k = if (pressed) 0.93f else 1f
    val (cp, cpr) = rr(s * 0.74f * k, 0.26f, if (pressed) s * 0.01f else -s * 0.01f)
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFFF3F4F5), Color(0xFFCFD1D4), Color(0xFFB2B5B9), Color(0xFF9A9DA2)), startY = cp.first.y, endY = cp.first.y + cp.second.height),
        topLeft = cp.first, size = cp.second, cornerRadius = cpr,
    )
    val lines = 14
    for (i in 1 until lines) {
        val y = cp.first.y + cp.second.height * i / lines
        drawLine(Color.White.copy(alpha = 0.10f), Offset(cp.first.x + cp.second.width * 0.12f, y), Offset(cp.first.x + cp.second.width * 0.88f, y), strokeWidth = 0.8f)
    }
    drawRoundRect(
        Brush.radialGradient(listOf(Color.White.copy(alpha = if (pressed) 0.15f else 0.35f), Color.Transparent), center = cp.first + Offset(cp.second.width * 0.4f, cp.second.height * 0.25f), radius = cp.second.width * 0.6f),
        topLeft = cp.first, size = cp.second, cornerRadius = cpr,
    )
    drawRoundRect(Color.Black.copy(alpha = 0.30f), topLeft = cp.first, size = cp.second, cornerRadius = cpr, style = Stroke(1.2f))
}
