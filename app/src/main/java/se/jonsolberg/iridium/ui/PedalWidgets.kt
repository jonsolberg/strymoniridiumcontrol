package se.jonsolberg.iridium.ui

import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.graphics.drawscope.translate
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
            Spacer(Modifier.fillMaxSize().cachedDraw { drawKnob(value) })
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

/**
 * Draws [block] once into a bitmap (with room around it for soft shadows) and reuses it
 * until the size or anything [block] reads changes, so scrolling doesn't redraw the metal.
 */
fun Modifier.cachedDraw(block: DrawScope.() -> Unit): Modifier = this.drawWithCache {
    val pad = (size.minDimension * 0.2f).roundToInt()
    val w = size.width.roundToInt().coerceAtLeast(1) + pad * 2
    val h = size.height.roundToInt().coerceAtLeast(1) + pad * 2
    val bmp = ImageBitmap(w, h)
    CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(bmp), Size(w.toFloat(), h.toFloat())) {
        translate(pad.toFloat(), pad.toFloat()) {
            val inner = this@drawWithCache.size
            drawContext.size = inner
            block()
        }
    }
    onDrawBehind { drawImage(bmp, topLeft = Offset(-pad.toFloat(), -pad.toFloat())) }
}

// ------------------------------------------------------------------ metal helpers

private val LIGHT = Math.toRadians(-125.0) // light from the upper left

private fun litBy(angle: Double) = ((cos(angle - LIGHT) + 1) / 2).toFloat()

private fun grey(v: Float, alpha: Float = 1f): Color {
    val x = v.coerceIn(0f, 1f)
    return Color(x * 0.98f, x * 0.99f, x, alpha)
}

/** Chamfered hex nut: the six outer faces are lit by their own angle, the top face is a soft gradient. */
private fun DrawScope.hexNut(c: Offset, r: Float, rotDeg: Double, ry: Float = r) {
    fun pt(i: Int, k: Float): Offset {
        val t = Math.toRadians(rotDeg + 60.0 * i)
        return Offset(c.x + r * k * cos(t).toFloat(), c.y + ry * k * sin(t).toFloat())
    }
    val outer = Path().apply { for (i in 0..5) { val q = pt(i, 1f); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close() }
    drawPath(outer, Color.Black.copy(alpha = 0.45f), style = Stroke(r * 0.10f))
    for (i in 0..5) {
        val face = Path().apply {
            val a = pt(i, 1f); val b = pt(i + 1, 1f); val bi = pt(i + 1, 0.84f); val ai = pt(i, 0.84f)
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(bi.x, bi.y); lineTo(ai.x, ai.y); close()
        }
        val lit = litBy(Math.toRadians(rotDeg + 60.0 * i + 30.0))
        drawPath(face, grey(0.42f + 0.55f * lit * lit))
    }
    val top = Path().apply { for (i in 0..5) { val q = pt(i, 0.84f); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close() }
    drawPath(top, Brush.linearGradient(listOf(grey(0.93f), grey(0.74f), grey(0.86f), grey(0.66f)), start = c - Offset(r, ry), end = c + Offset(r, ry)))
    drawPath(outer, Color.Black.copy(alpha = 0.35f), style = Stroke(1f))
}

/** Flat round washer under a nut: brushed steel disc with a bright upper-left edge. */
private fun DrawScope.flatWasher(c: Offset, rad: Float) {
    drawCircle(Color.Black.copy(alpha = 0.5f), rad * 1.02f, c + Offset(0f, rad * 0.04f))
    drawCircle(Brush.linearGradient(listOf(grey(0.82f), grey(0.58f), grey(0.74f), grey(0.48f)), start = c - Offset(rad, rad), end = c + Offset(rad, rad)), rad, c)
    for (k in 1..6) drawCircle(Color.Black.copy(alpha = 0.04f), rad * (0.86f + k * 0.02f), c, style = Stroke(0.7f))
    drawArc(Color.White.copy(alpha = 0.7f), 195f, 70f, false, topLeft = c - Offset(rad * 0.97f, rad * 0.97f), size = Size(rad * 1.94f, rad * 1.94f), style = Stroke(rad * 0.04f, cap = StrokeCap.Round))
    drawCircle(Color.Black.copy(alpha = 0.45f), rad, c, style = Stroke(1f))
}

/** Polished ring with a rounded profile: bright on the outer upper left and the inner lower right. */
private fun DrawScope.chromeRing(c: Offset, rOut: Float, rIn: Float) {
    val mid = (rOut + rIn) / 2; val w = rOut - rIn
    drawCircle(
        Brush.linearGradient(listOf(grey(0.90f), grey(0.62f), grey(0.80f), grey(0.50f)), start = c - Offset(rOut, rOut), end = c + Offset(rOut, rOut)),
        mid, c, style = Stroke(w),
    )
    fun arc(rad: Float, start: Float, sweep: Float, width: Float, col: Color) =
        drawArc(col, start, sweep, false, topLeft = c - Offset(rad, rad), size = Size(rad * 2, rad * 2), style = Stroke(width, cap = StrokeCap.Round))
    arc(mid + w * 0.18f, 190f, 80f, w * 0.30f, Color.White.copy(alpha = 0.85f))
    arc(mid + w * 0.18f, 175f, 110f, w * 0.45f, Color.White.copy(alpha = 0.25f))
    arc(mid - w * 0.20f, 15f, 70f, w * 0.25f, Color.White.copy(alpha = 0.55f))
    arc(mid - w * 0.15f, 200f, 60f, w * 0.30f, Color.Black.copy(alpha = 0.25f))
    drawCircle(Color.Black.copy(alpha = 0.40f), rOut, c, style = Stroke(1f))
    drawCircle(Color.Black.copy(alpha = 0.50f), rIn, c, style = Stroke(1f))
}

/** White pointer line: from the cap across the ribs and down over the round base to its edge. */
private fun DrawScope.drawKnobPointer(value: Int) {
    val r = size.minDimension / 2f
    val c = center
    val pa = Math.toRadians((120f + 300f * value / 127f).toDouble())
    val pc = cos(pa).toFloat(); val ps = sin(pa).toFloat()
    drawLine(
        Color(0xFFF7F5F0), c + Offset(pc * r * 0.60f, ps * r * 0.60f), c + Offset(pc * r * 0.95f, ps * r * 0.95f),
        strokeWidth = r * 0.055f, cap = StrokeCap.Butt,
    )
    // a faint shadow where the line steps down from the ribs to the round base
    drawLine(
        Color.Black.copy(alpha = 0.35f), c + Offset(pc * r * 0.80f, ps * r * 0.80f), c + Offset(pc * r * 0.84f, ps * r * 0.84f),
        strokeWidth = r * 0.055f, cap = StrokeCap.Butt,
    )
}

/** (x, y) turned by [deg] degrees around the origin. */
private fun turned(x: Float, y: Float, deg: Float): Offset {
    val a = Math.toRadians(deg.toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
    return Offset(x * ca - y * sa, x * sa + y * ca)
}

private fun DrawScope.drawKnob(value: Int) {
    val r = size.minDimension / 2f
    val c = center
    // soft shadow on the enclosure
    drawCircle(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent), center = c + Offset(0f, r * 0.10f), radius = r * 1.04f),
        radius = r * 1.04f, center = c + Offset(0f, r * 0.10f),
    )
    // the whole black body (base and ribs, with their shine) turns with the knob as one piece;
    // turn = how far the knob is from noon, in degrees
    val turn = 120f + 300f * value / 127f - 270f
    // lower part: smooth, round, glossy black base with a rounded edge
    val base = r * 0.97f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF151517), Color(0xFF0C0C0D), Color(0xFF1A1A1C), Color(0xFF040404)), center = c, radius = base), base, c)
    fun rim(rad: Float, start: Float, sweep: Float, width: Float, col: Color) =
        drawArc(col, start, sweep, false, topLeft = c - Offset(rad, rad), size = Size(rad * 2, rad * 2), style = Stroke(width, cap = StrokeCap.Round))
    rim(base * 0.93f, 195f + turn, 70f, r * 0.05f, Color.White.copy(alpha = 0.35f))
    rim(base * 0.93f, 180f + turn, 100f, r * 0.10f, Color.White.copy(alpha = 0.07f))
    rim(base * 0.92f, 20f + turn, 50f, r * 0.03f, Color.White.copy(alpha = 0.14f))
    drawCircle(Color.Black, base, c, style = Stroke(1.2f))

    // upper part: eight broad flutes, a rib under the pointer
    val flutes = 8
    val top = r * 0.80f
    val rot = Math.toRadians((120f + 300f * value / 127f).toDouble())
    fun rf(t: Double) = top * (0.93f + 0.07f * cos(flutes * (t - rot)).toFloat())
    val outline = Path().apply {
        for (i in 0..240) {
            val t = i * 2.0 * Math.PI / 240
            val p = c + Offset((cos(t) * rf(t)).toFloat(), (sin(t) * rf(t)).toFloat())
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    // step shadow of the fluted part onto the base
    for (k in 1..4) {
        translate(0f, r * 0.018f * k) { drawPath(outline, Color.Black.copy(alpha = 0.22f)) }
    }
    drawPath(outline, Color(0xFF0E0E10))
    for (i in 0 until flutes) {
        val a0 = rot + (i - 0.5) * 2.0 * Math.PI / flutes
        val a1 = rot + (i + 0.5) * 2.0 * Math.PI / flutes
        val lobe = Path().apply {
            moveTo(c.x, c.y)
            for (j in 0..24) {
                val t = a0 + (a1 - a0) * j / 24
                lineTo(c.x + (cos(t) * rf(t)).toFloat(), c.y + (sin(t) * rf(t)).toFloat())
            }
            close()
        }
        val am = (a0 + a1) / 2
        val lit = litBy(am - Math.toRadians(turn.toDouble()))
        val ridge = c + Offset(cos(am).toFloat() * top * 0.86f, sin(am).toFloat() * top * 0.86f)
        drawPath(
            lobe,
            Brush.radialGradient(listOf(grey(0.07f + 0.30f * lit * lit * lit), grey(0.05f + 0.06f * lit), Color(0xFF0A0A0B)), center = ridge, radius = top * 0.42f),
        )
    }
    // crisp highlight along the lit edge of the flutes
    drawPath(
        outline,
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f), Color.Transparent), start = c + turned(-top * 0.8f, -top, turn), end = c + turned(top * 0.3f, top * 0.3f, turn)),
        style = Stroke(r * 0.025f),
    )
    drawKnobPointer(value)
    // spun aluminium cap in a dark groove
    val cap = r * 0.55f
    drawCircle(Color.Black.copy(alpha = 0.85f), radius = cap * 1.07f, center = c)
    drawCircle(Brush.linearGradient(listOf(grey(0.66f), grey(0.52f), grey(0.68f)), start = c - Offset(cap, -cap), end = c + Offset(cap, -cap)), cap, c)
    val capBox = Size(cap * 2, cap * 2)
    val capTl = c - Offset(cap, cap)
    for ((w, al) in listOf(50f to 0.08f, 32f to 0.12f, 18f to 0.18f, 8f to 0.26f, 3f to 0.30f)) {
        drawArc(Color.White.copy(alpha = al), 225f - w / 2, w, useCenter = true, topLeft = capTl, size = capBox)
        drawArc(Color.White.copy(alpha = al * 0.8f), 45f - w / 2, w, useCenter = true, topLeft = capTl, size = capBox)
    }
    for ((w, al) in listOf(40f to 0.06f, 18f to 0.10f)) {
        drawArc(Color.Black.copy(alpha = al), 135f - w / 2, w, useCenter = true, topLeft = capTl, size = capBox)
        drawArc(Color.Black.copy(alpha = al), 315f - w / 2, w, useCenter = true, topLeft = capTl, size = capBox)
    }
    for (k in 1..14) drawCircle(Color.Black.copy(alpha = if (k % 2 == 0) 0.03f else 0.015f), radius = cap * k / 15f, center = c, style = Stroke(0.6f))
    rim(cap * 0.985f, 190f, 90f, 1.4f, Color.White.copy(alpha = 0.6f))
    drawCircle(Color.Black.copy(alpha = 0.35f), cap, c, style = Stroke(0.8f))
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
            Spacer(
                Modifier
                    .size(width = height * 0.5f, height = height)
                    .pointerInput(Unit) {
                        detectTapGestures { off ->
                            latestSelect((off.y / size.height * 3).toInt().coerceIn(0, 2))
                        }
                    }.cachedDraw { drawToggle(selected) },
            )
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
    Spacer(
        modifier.pointerInput(Unit) {
            detectTapGestures { off -> latestSelect((off.y / size.height * 3).toInt().coerceIn(0, 2)) }
        }.cachedDraw { drawToggle(selected) },
    )
}

/** Just the footswitch (no label or LED). */
@Composable
fun Stomp(onTap: () -> Unit, modifier: Modifier = Modifier, onLongPress: (() -> Unit)? = null) {
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    Spacer(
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
        }.cachedDraw { drawFootswitch(pressed) },
    )
}

private val chrome = listOf(Color(0xFFF2F2F2), Color(0xFF8C8F94), Color(0xFFE0E0E0), Color(0xFF6B6E73), Color(0xFFF2F2F2))

private fun DrawScope.drawToggle(pos: Int) {
    val w = size.width
    val c = center
    val r = w * 0.48f
    // shadow, nut and two polished washers around a dark bore
    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), center = c + Offset(0f, r * 0.15f), radius = r * 1.15f), r * 1.15f, c + Offset(0f, r * 0.15f))
    hexNut(c, r, 0.0)
    chromeRing(c, r * 0.80f, r * 0.62f)
    drawCircle(Color(0xFF1B1B1D), r * 0.62f, c)
    chromeRing(c, r * 0.56f, r * 0.40f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFF000000), Color(0xFF151517)), center = c, radius = r * 0.40f), r * 0.40f, c)
    // lever seen from above: leans toward the chosen position
    val tip = when (pos) {
        0 -> Offset(c.x, size.height * 0.15f)
        2 -> Offset(c.x, size.height * 0.85f)
        else -> c
    }
    val lw = r * 0.34f
    if (pos != 1) {
        drawLine(Color.Black.copy(alpha = 0.4f), c + Offset(r * 0.06f, r * 0.08f), tip + Offset(r * 0.06f, r * 0.08f), strokeWidth = lw, cap = StrokeCap.Round)
        drawLine(
            Brush.horizontalGradient(listOf(grey(0.45f), grey(0.97f), grey(0.70f), grey(0.40f)), startX = c.x - lw / 2, endX = c.x + lw / 2),
            c, tip, strokeWidth = lw, cap = StrokeCap.Round,
        )
    }
    val ball = r * 0.29f
    drawCircle(Color.Black.copy(alpha = 0.45f), ball * 1.08f, tip + Offset(r * 0.04f, r * 0.06f))
    drawCircle(Brush.radialGradient(listOf(Color.White, grey(0.80f), grey(0.45f)), center = tip - Offset(ball * 0.35f, ball * 0.35f), radius = ball * 1.4f), ball, tip)
    // knurled end
    for (i in 0 until 12) {
        val t = i * Math.PI / 6
        val d = Offset(cos(t).toFloat(), sin(t).toFloat())
        drawLine(Color.Black.copy(alpha = 0.40f), tip + d * (ball * 0.40f), tip + d * (ball * 0.90f), strokeWidth = 1f)
    }
    drawCircle(grey(0.88f), ball * 0.32f, tip)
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
        Spacer(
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
                }.cachedDraw { drawFootswitch(pressed) },
        )
    }
}

/**
 * Footswitch as on the Iridium: a polished hex nut, a round chrome collar with a small
 * notch at the top, and a flat matte-grey cap sitting slightly low in the collar.
 */
private fun DrawScope.drawFootswitch(pressed: Boolean) {
    val r = size.minDimension * 0.40f
    val c = center
    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent), center = c + Offset(0f, r * 0.12f), radius = r * 1.2f), r * 1.2f, c + Offset(0f, r * 0.12f))
    flatWasher(c, r * 0.98f)
    hexNut(c, r * 0.94f, 8.0)
    // domed collar and the dark bore inside it
    chromeRing(c, r * 0.84f, r * 0.60f)
    drawCircle(Color(0xFF101012), r * 0.60f, c)
    drawRect(Color(0xFF1A1A1C), topLeft = Offset(c.x - r * 0.05f, c.y - r * 0.80f), size = Size(r * 0.10f, r * 0.10f))
    // cap: flat matte grey, centred in the collar; moves down a little when pressed
    val drop = if (pressed) r * 0.02f else 0f
    val capC = c + Offset(0f, drop)
    val capR = r * 0.535f
    drawCircle(Brush.linearGradient(listOf(grey(0.74f), grey(0.62f), grey(0.55f)), start = capC - Offset(capR, capR), end = capC + Offset(capR, capR)), capR, capC)
    drawArc(Color.White.copy(alpha = if (pressed) 0.25f else 0.55f), 190f, 90f, false, topLeft = capC - Offset(capR * 0.96f, capR * 0.96f), size = Size(capR * 1.92f, capR * 1.92f), style = Stroke(r * 0.04f, cap = StrokeCap.Round))
    drawArc(Color.Black.copy(alpha = 0.35f), 10f, 120f, false, topLeft = capC - Offset(capR * 0.97f, capR * 0.97f), size = Size(capR * 1.94f, capR * 1.94f), style = Stroke(r * 0.04f, cap = StrokeCap.Round))
    if (pressed) drawCircle(Color.Black.copy(alpha = 0.12f), capR, capC)
}
