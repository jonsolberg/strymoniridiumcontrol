package se.jonsolberg.iridium.ui

import androidx.compose.ui.graphics.Path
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
    val light = Math.toRadians(-125.0) // light from the upper left
    // soft shadow on the enclosure
    drawCircle(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), center = c + Offset(0f, r * 0.10f), radius = r * 1.04f),
        radius = r * 1.04f, center = c + Offset(0f, r * 0.10f),
    )
    // lower part: smooth, round, glossy black base
    val base = r * 0.97f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF1C1C1E), Color(0xFF0B0B0C), Color(0xFF030303)), center = c, radius = base), base, c)
    drawArc(
        Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent), center = c),
        startAngle = 180f, sweepAngle = 110f, useCenter = false,
        topLeft = c - Offset(base * 0.95f, base * 0.95f), size = Size(base * 1.9f, base * 1.9f), style = Stroke(r * 0.05f, cap = StrokeCap.Round),
    )
    drawCircle(Color.White.copy(alpha = 0.08f), base, c, style = Stroke(1f))

    // upper part: eight soft flutes
    val flutes = 8
    val top = r * 0.80f
    val path = Path()
    val steps = 240
    for (i in 0..steps) {
        val t = i * 2.0 * Math.PI / steps
        val rr = top * (0.94f + 0.06f * cos(flutes * t).toFloat())
        val p = c + Offset((cos(t) * rr).toFloat(), (sin(t) * rr).toFloat())
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, Color.Black.copy(alpha = 0.7f), style = Stroke(r * 0.04f))
    drawPath(path, Brush.radialGradient(listOf(Color(0xFF26262A), Color(0xFF131315), Color(0xFF070708)), center = c - Offset(r * 0.15f, r * 0.25f), radius = top * 1.2f))
    // lit edge of the flutes (upper left) and a soft sheen on each lobe
    drawPath(
        path,
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.06f), Color.Transparent), start = c - Offset(top, top), end = c + Offset(top * 0.6f, top * 0.6f)),
        style = Stroke(r * 0.03f),
    )
    for (i in 0 until flutes) {
        val a = i * 2.0 * Math.PI / flutes
        val lit = ((cos(a - light) + 1) / 2).toFloat()
        val p = c + Offset(cos(a).toFloat() * top * 0.84f, sin(a).toFloat() * top * 0.84f)
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.03f + 0.13f * lit * lit), Color.Transparent), center = p, radius = r * 0.16f),
            r * 0.16f, p,
        )
    }
    // white pointer line on the fluted part
    val pa = Math.toRadians((120f + 300f * value / 127f).toDouble())
    val pc = cos(pa).toFloat(); val ps = sin(pa).toFloat()
    drawLine(
        Color(0xFFF7F5F0), c + Offset(pc * r * 0.62f, ps * r * 0.62f), c + Offset(pc * r * 0.80f, ps * r * 0.80f),
        strokeWidth = r * 0.06f, cap = StrokeCap.Butt,
    )
    // spun aluminium cap: light streaks across opposite corners
    val cap = r * 0.56f
    drawCircle(Color.Black.copy(alpha = 0.8f), radius = cap * 1.05f, center = c)
    drawCircle(Brush.linearGradient(listOf(Color(0xFF9DA0A4), Color(0xFF85888D), Color(0xFFA3A6AA)), start = c - Offset(cap, -cap), end = c + Offset(cap, -cap)), cap, c)
    val capBox = Size(cap * 2, cap * 2)
    val capTl = c - Offset(cap, cap)
    for ((w, al) in listOf(40f to 0.10f, 26f to 0.16f, 14f to 0.22f, 6f to 0.30f)) {
        for (mid in listOf(225f, 45f)) {
            drawArc(Color.White.copy(alpha = al), mid - w / 2, w, useCenter = true, topLeft = capTl, size = capBox)
        }
    }
    for (k in 1..9) drawCircle(Color.Black.copy(alpha = 0.035f), radius = cap * k / 10f, center = c, style = Stroke(0.7f))
    drawCircle(Color.White.copy(alpha = 0.35f), radius = cap * 0.97f, center = c, style = Stroke(1f))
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
    val r = w * 0.48f
    // hex nut, points left and right
    val hex = Path().apply {
        for (i in 0 until 6) {
            val t = Math.toRadians(60.0 * i)
            val p = Offset(c.x + r * cos(t).toFloat(), c.y + r * sin(t).toFloat())
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(hex, Color.Black.copy(alpha = 0.5f), style = Stroke(w * 0.08f))
    drawPath(hex, Brush.linearGradient(listOf(Color(0xFFFAFAFA), Color(0xFFB7BABE), Color(0xFFE9EAEB), Color(0xFF8C8F94)), start = c - Offset(r, r), end = c + Offset(r, r)))
    drawPath(hex, Color.Black.copy(alpha = 0.3f), style = Stroke(1f))
    // two round chrome washers with a dark gap
    drawCircle(Brush.linearGradient(listOf(Color(0xFFF5F5F6), Color(0xFF8A8D92)), start = c - Offset(0f, r), end = c + Offset(0f, r)), r * 0.78f, c)
    drawCircle(Color(0xFF3A3B3E), r * 0.62f, c)
    drawCircle(Brush.linearGradient(listOf(Color(0xFF9A9DA1), Color(0xFFF2F2F3)), start = c - Offset(0f, r), end = c + Offset(0f, r)), r * 0.54f, c)
    drawCircle(Color(0xFF0C0C0D), r * 0.40f, c)
    // lever seen from above: leans toward the chosen position
    val tip = when (pos) {
        0 -> Offset(c.x, size.height * 0.15f)
        2 -> Offset(c.x, size.height * 0.85f)
        else -> c
    }
    if (pos != 1) {
        drawLine(
            Brush.horizontalGradient(listOf(Color(0xFF7B7E83), Color(0xFFEDEDED), Color(0xFF7B7E83)), startX = c.x - r * 0.18f, endX = c.x + r * 0.18f),
            c, tip, strokeWidth = r * 0.34f, cap = StrokeCap.Round,
        )
    }
    val ball = r * 0.30f
    drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFB9BCC0), Color(0xFF6E7176)), center = tip - Offset(ball * 0.3f, ball * 0.3f), radius = ball * 1.3f), ball, tip)
    // knurled tip
    for (i in 0 until 8) {
        val t = i * Math.PI / 4
        val d = Offset(cos(t).toFloat(), sin(t).toFloat())
        drawLine(Color.Black.copy(alpha = 0.45f), tip + d * (ball * 0.45f), tip + d * (ball * 0.95f), strokeWidth = 1.1f)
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
 * Footswitch as on the Iridium: a polished hex nut, a round chrome collar with a small
 * notch at the top, and a flat matte-grey cap sitting slightly low in the collar.
 */
private fun DrawScope.drawFootswitch(pressed: Boolean) {
    val r = size.minDimension * 0.40f
    val c = center
    val chrome = listOf(Color(0xFFFDFDFD), Color(0xFFB9BBBE), Color(0xFFEDEEEF), Color(0xFF8F9296), Color(0xFFE6E7E8))

    // shadow on the enclosure
    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), center = c + Offset(0f, r * 0.12f), radius = r * 1.2f), r * 1.2f, c + Offset(0f, r * 0.12f))

    // hex nut, a little rotated, points left and right
    val hex = Path().apply {
        for (i in 0 until 6) {
            val t = Math.toRadians(8.0 + 60.0 * i)
            val p = Offset(c.x + r * cos(t).toFloat(), c.y + r * 0.97f * sin(t).toFloat())
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(hex, Brush.linearGradient(chrome, start = c - Offset(r, r * 0.6f), end = c + Offset(r, r * 0.6f)))
    drawPath(hex, Color.Black.copy(alpha = 0.35f), style = Stroke(1.2f))

    // round chrome collar
    val collar = r * 0.88f
    drawCircle(Brush.linearGradient(listOf(Color(0xFFF7F7F8), Color(0xFF9EA1A5), Color(0xFFDDDEE0)), start = c - Offset(collar, collar), end = c + Offset(collar, collar)), collar, c)
    drawCircle(Color.Black.copy(alpha = 0.30f), collar, c, style = Stroke(1.2f))
    // inner bevel ring
    drawCircle(Brush.linearGradient(listOf(Color(0xFF7D8085), Color(0xFFE9EAEB)), start = c - Offset(0f, collar), end = c + Offset(0f, collar)), collar * 0.86f, c)
    // notch at the top
    drawRect(Color(0xFF2A2B2D), topLeft = Offset(c.x - r * 0.05f, c.y - collar * 0.86f + r * 0.01f), size = Size(r * 0.10f, r * 0.08f))

    // cap: flat matte grey, sitting low-left; lower still when pressed
    val drop = if (pressed) r * 0.06f else 0f
    val capC = c + Offset(-r * 0.05f, r * 0.08f + drop)
    val capR = collar * 0.70f
    drawCircle(Color.Black.copy(alpha = 0.35f), capR * 1.05f, capC + Offset(r * 0.02f, -r * 0.03f))
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFFA6A7A9), Color(0xFF8A8B8E), Color(0xFF76777A)), start = capC - Offset(capR, capR), end = capC + Offset(capR, capR)),
        capR, capC,
    )
    drawCircle(Color.White.copy(alpha = if (pressed) 0.10f else 0.22f), capR, capC, style = Stroke(1.4f))
}
