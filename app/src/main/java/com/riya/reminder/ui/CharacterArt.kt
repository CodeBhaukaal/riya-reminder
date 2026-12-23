package com.riya.reminder.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.riya.reminder.Persona
import kotlinx.coroutines.delay
import kotlin.random.Random

/** Figures are centred on x = 160; the stage is wider to leave room for the waving hand. */
private const val W = 356f
private const val H = 360f

private data class Face(val mouth: Float, val open: Float, val sway: Float, val wave: Float?, val happy: Boolean)

/** An animated character: breathes, blinks, moves its lips with [mouth] and waves when [waving]. */
@Composable
fun Character(who: Persona, modifier: Modifier = Modifier, mouth: Float = 0f, waving: Boolean = false, happy: Boolean = false, animated: Boolean = true) {
    val lips by animateFloatAsState(mouth, tween(70), label = "lips")
    var sway = 0f; var swing = 0f; var open = 1f
    if (animated) {
        val t = rememberInfiniteTransition(label = "idle")
        sway = t.animateFloat(-1f, 1f, infiniteRepeatable(tween(1900, easing = EaseInOutSine), RepeatMode.Reverse), label = "sway").value
        if (waving) swing = t.animateFloat(-20f, 9f, infiniteRepeatable(tween(360, easing = EaseInOutSine), RepeatMode.Reverse), label = "wave").value
        val lid = remember { Animatable(1f) }
        LaunchedEffect(Unit) {
            while (true) { delay(Random.nextLong(1800, 4600)); lid.animateTo(.05f, tween(70)); lid.animateTo(1f, tween(110)) }
        }
        open = lid.value
    }
    val face = Face(lips, if (happy) .05f else open, sway, if (waving) swing else null, happy)
    Canvas(modifier.semantics { contentDescription = who.name }) {
        val s = minOf(size.width / W, size.height / H)
        withTransform({ translate(size.width / 2 - 160 * s, size.height - H * s); scale(s, s, Offset.Zero) }) {
            when (who.id) {
                "arjun" -> arjun(face); "dadi" -> dadi(face); "doctor" -> doctor(face); "mithu" -> mithu(face); else -> riya(face)
            }
        }
    }
}

private fun c(v: Long) = Color(v)
private fun path(f: Path.() -> Unit) = Path().apply(f)
private fun DrawScope.oval(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) = drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
private fun DrawScope.line(color: Color, w: Float, f: Path.() -> Unit) = drawPath(path(f), color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))

private class Skin(val base: Color, val shade: Color, val blush: Color)
private val FAIR = Skin(c(0xFFF3BE93), c(0xFFDD9C70), c(0x66F0705E))
private val WHEAT = Skin(c(0xFFDFA174), c(0xFFC48255), c(0x55E0604E))

// ---- shared body parts ----

private fun DrawScope.torso(main: Color, dark: Color, wide: Float = 0f) {
    drawPath(path {
        moveTo(132f, 238f); cubicTo(100f - wide, 246f, 66f - wide, 254f, 56f - wide, 300f); lineTo(46f - wide, 362f)
        lineTo(274f + wide, 362f); lineTo(264f + wide, 300f); cubicTo(254f + wide, 254f, 220f + wide, 246f, 188f, 238f); close()
    }, Brush.verticalGradient(listOf(main, dark), 238f, 362f))
}

private fun DrawScope.neck(s: Skin) {
    drawPath(path { moveTo(136f, 196f); lineTo(184f, 196f); lineTo(188f, 242f); quadraticTo(160f, 266f, 132f, 242f); close() }, s.shade)
}

/** Raised right hand; the forearm turns around the elbow. */
private fun DrawScope.waveArm(f: Face, sleeve: Color, sleeveDark: Color, s: Skin, bangles: Color? = null) {
    val a = f.wave ?: return
    line(sleeveDark, 40f) { moveTo(246f, 284f); lineTo(276f, 318f) }
    rotate(a, Offset(276f, 318f)) {
        line(s.base, 25f) { moveTo(276f, 312f); lineTo(280f, 236f) }
        line(sleeve, 38f) { moveTo(276f, 318f); lineTo(278f, 282f) }
        if (bangles != null) for (i in 0..2) line(bangles, 4f) { moveTo(265f, 257f - i * 7); quadraticTo(279f, 262f - i * 7, 293f, 257f - i * 7) }
        // hand
        line(s.base, 10f) { moveTo(270f, 214f); lineTo(263f, 184f) }
        line(s.base, 10f) { moveTo(279f, 212f); lineTo(277f, 178f) }
        line(s.base, 10f) { moveTo(288f, 212f); lineTo(291f, 181f) }
        line(s.base, 9f) { moveTo(296f, 216f); lineTo(304f, 191f) }
        line(s.base, 11f) { moveTo(268f, 226f); lineTo(252f, 209f) }
        oval(s.base, 281f, 220f, 19f, 19f)
        line(s.shade, 2.5f) { moveTo(272f, 224f); quadraticTo(281f, 231f, 290f, 223f) }
    }
}

private fun DrawScope.head(s: Skin, ears: Boolean = true) {
    if (ears) { oval(s.shade, 98f, 146f, 11f, 16f); oval(s.shade, 222f, 146f, 11f, 16f); oval(s.base, 100f, 145f, 8f, 13f); oval(s.base, 220f, 145f, 8f, 13f) }
    drawPath(path {
        moveTo(100f, 126f); cubicTo(100f, 74f, 220f, 74f, 220f, 126f)
        cubicTo(222f, 176f, 194f, 214f, 160f, 216f); cubicTo(126f, 214f, 98f, 176f, 100f, 126f); close()
    }, s.base)
    oval(s.blush, 124f, 173f, 12f, 8f); oval(s.blush, 196f, 173f, 12f, 8f)
}

private fun DrawScope.eyes(f: Face, iris: Color, lash: Color, lashes: Boolean) {
    for (x in listOf(133f, 187f)) {
        val out = if (x < 160) -1 else 1
        if (f.happy || f.open < .2f) {
            line(lash, 4.5f) { moveTo(x - 13, 146f); quadraticTo(x, if (f.happy) 132f else 151f, x + 13, 146f) }
            continue
        }
        val ry = 16.5f * f.open
        oval(Color.White, x, 145f, 14.5f, ry)
        clip(x, 145f, 14.5f, ry) {
            oval(iris, x, 146f, 10.5f, 11.5f); oval(c(0xFF1A1020), x, 146f, 5.8f, 6.6f)
            oval(Color.White, x + 4, 141f, 3.6f, 3.8f); oval(Color.White.copy(.7f), x - 4, 150f, 1.8f, 1.8f)
        }
        line(lash, if (lashes) 5f else 3.8f) { moveTo(x - 15, 146f - ry * .35f); quadraticTo(x, 144f - ry * 1.35f, x + 15, 146f - ry * .35f) }
        if (lashes) line(lash, 3.4f) { moveTo(x + 14 * out, 141f - ry * .2f); lineTo(x + 21 * out, 133f - ry * .2f) }
    }
}

private fun DrawScope.clip(x: Float, y: Float, rx: Float, ry: Float, f: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.canvas.clipPath(path { addOval(androidx.compose.ui.geometry.Rect(x - rx, y - ry, x + rx, y + ry)) })
    f(); drawContext.canvas.restore()
}

private fun DrawScope.brows(color: Color, w: Float, lift: Float) {
    line(color, w) { moveTo(118f, 119f - lift); quadraticTo(132f, 109f - lift, 147f, 117f - lift) }
    line(color, w) { moveTo(202f, 119f - lift); quadraticTo(188f, 109f - lift, 173f, 117f - lift) }
}

private fun DrawScope.nose(s: Skin) = line(s.shade, 3.6f) { moveTo(156f, 165f); quadraticTo(161f, 171f, 167f, 165f) }

private fun DrawScope.mouth(f: Face, lip: Color) {
    val o = maxOf(f.mouth, if (f.happy) .75f else 0f)
    if (o < .07f) { line(lip, 4.4f) { moveTo(143f, 185f); quadraticTo(160f, 199f, 177f, 185f) }; return }
    val w = 15f + 5f * o; val h = 7f + 20f * o
    val shape = path { moveTo(160 - w, 183f); quadraticTo(160f, 187f, 160 + w, 183f); cubicTo(160 + w, 183 + h, 160 - w, 183 + h, 160 - w, 183f); close() }
    drawPath(shape, c(0xFF7A1F33))
    drawContext.canvas.save(); drawContext.canvas.clipPath(shape)
    oval(c(0xFFF0727F), 160f, 185f + h, w * .72f, h * .45f)
    drawRoundRect(Color.White, Offset(160 - w * .8f, 179f), Size(w * 1.6f, 5f + 5f * o), CornerRadius(4f))
    drawContext.canvas.restore()
    drawPath(shape, lip, style = Stroke(3.4f, join = StrokeJoin.Round))
}

private inline fun DrawScope.bob(f: Face, crossinline block: DrawScope.() -> Unit) = translate(0f, f.sway * 2.2f) { rotate(f.sway * 1.5f + f.mouth * 1.2f, Offset(160f, 230f)) { block() } }

// ---- people ----

private fun DrawScope.riya(f: Face) {
    val hair = c(0xFF2A1A2E); val shine = c(0xFF4C3150)
    bob(f) { drawPath(path {      // long hair behind
        moveTo(160f, 52f); cubicTo(86f, 50f, 74f, 118f, 80f, 176f); cubicTo(82f, 226f, 66f, 262f, 74f, 304f); cubicTo(104f, 318f, 122f, 292f, 128f, 262f)
        lineTo(194f, 262f); cubicTo(200f, 292f, 216f, 316f, 246f, 302f); cubicTo(254f, 262f, 238f, 226f, 240f, 176f); cubicTo(246f, 118f, 234f, 50f, 160f, 52f); close() }, hair) }
    neck(FAIR)
    torso(c(0xFFFFC145), c(0xFFF29A2E))
    drawPath(path { moveTo(132f, 238f); quadraticTo(160f, 292f, 188f, 238f); lineTo(182f, 233f); quadraticTo(160f, 262f, 138f, 233f); close() }, c(0xFFD6336C))
    for (i in 0..3) oval(c(0xFFD6336C), 160f, 284f + i * 20, 3.6f, 3.6f)
    drawPath(path { moveTo(66f, 270f); cubicTo(92f, 254f, 112f, 250f, 128f, 246f); cubicTo(116f, 290f, 104f, 326f, 104f, 362f); lineTo(58f, 362f); close() }, c(0xFFE0447B))   // dupatta
    line(c(0xFFFFE08A), 3f) { moveTo(122f, 260f); cubicTo(112f, 294f, 100f, 330f, 100f, 362f) }
    waveArm(f, c(0xFFFFC145), c(0xFFEFA032), FAIR, c(0xFFD6336C))
    bob(f) {
        head(FAIR); eyes(f, c(0xFF6B3F2A), hair, true); brows(hair, 4.6f, f.mouth * 3)
        nose(FAIR); mouth(f, c(0xFFC93A55))
        oval(c(0xFFC2185B), 160f, 116f, 4.2f, 4.2f)      // bindi
        drawPath(path { moveTo(162f, 66f); cubicTo(112f, 62f, 92f, 98f, 95f, 146f); cubicTo(108f, 132f, 134f, 112f, 162f, 76f); cubicTo(180f, 112f, 210f, 128f, 225f, 146f); cubicTo(228f, 98f, 208f, 62f, 162f, 66f); close() }, hair)
        line(shine, 5f) { moveTo(118f, 92f); cubicTo(126f, 82f, 134f, 78f, 144f, 76f) }
        line(shine, 4f) { moveTo(192f, 82f); cubicTo(202f, 88f, 208f, 96f, 211f, 104f) }
        for (x in listOf(95f, 225f)) { oval(c(0xFFFFC145), x, 168f, 5f, 5f); drawPath(path { moveTo(x - 9, 174f); quadraticTo(x, 166f, x + 9, 174f); lineTo(x + 6, 184f); lineTo(x - 6, 184f); close() }, c(0xFFFFC145)); oval(c(0xFFD6336C), x, 189f, 3f, 3.4f) }
        // flower
        for (k in 0..4) rotate(k * 72f, Offset(214f, 92f)) { oval(Color.White, 214f, 83f, 6f, 8f) }
        oval(c(0xFFFFC145), 214f, 92f, 5f, 5f)
    }
}

private fun DrawScope.arjun(f: Face) {
    val hair = c(0xFF2B1D18)
    neck(WHEAT)
    torso(c(0xFFFF7A59), c(0xFFDE5238), 6f)
    drawPath(path { moveTo(118f, 240f); cubicTo(110f, 268f, 140f, 286f, 160f, 286f); cubicTo(180f, 286f, 210f, 268f, 202f, 240f); cubicTo(190f, 262f, 130f, 262f, 118f, 240f); close() }, c(0xFFC94530))   // hood
    for (x in listOf(142f, 178f)) { line(Color.White, 4f) { moveTo(x, 276f); lineTo(x + (x - 160) * .12f, 314f) } }
    line(c(0xFFC94530), 4f) { moveTo(108f, 362f); lineTo(118f, 330f); lineTo(202f, 330f); lineTo(212f, 362f) }
    waveArm(f, c(0xFFFF7A59), c(0xFFE8623F), WHEAT)
    bob(f) {
        head(WHEAT)
        oval(c(0x222B1D18), 160f, 200f, 34f, 13f)
        eyes(f, c(0xFF4A2C1D), hair, false); brows(hair, 7f, f.mouth * 3); nose(WHEAT); mouth(f, c(0xFFA9483F))
        drawPath(path { moveTo(96f, 138f); cubicTo(84f, 92f, 100f, 58f, 134f, 62f); cubicTo(146f, 40f, 204f, 42f, 214f, 74f); cubicTo(236f, 84f, 232f, 116f, 224f, 138f)
            cubicTo(220f, 122f, 214f, 112f, 204f, 104f); cubicTo(186f, 112f, 170f, 106f, 158f, 96f); cubicTo(146f, 108f, 124f, 110f, 112f, 108f); cubicTo(104f, 116f, 100f, 126f, 96f, 138f); close() }, hair)
        line(c(0xFF5A4034), 5f) { moveTo(150f, 64f); cubicTo(164f, 56f, 182f, 58f, 194f, 68f) }
        line(c(0xFF1D3557), 9f) { moveTo(92f, 130f); cubicTo(88f, 26f, 232f, 26f, 228f, 130f) }      // headphones
        for (x in listOf(90f, 230f)) { drawRoundRect(c(0xFF1D3557), Offset(x - 13, 122f), Size(26f, 46f), CornerRadius(12f)); drawRoundRect(c(0xFF56CFE1), Offset(x - 6, 132f), Size(12f, 26f), CornerRadius(6f)) }
    }
}

private fun DrawScope.dadi(f: Face) {
    val hair = c(0xFFE4E3EA); val shade = c(0xFFBDBBC9)
    bob(f) { oval(shade, 160f, 58f, 36f, 32f); oval(hair, 160f, 55f, 32f, 28f); line(shade, 3f) { moveTo(138f, 56f); cubicTo(150f, 40f, 172f, 42f, 180f, 58f) }
        for (i in 0..5) oval(if (i % 2 == 0) Color.White else c(0xFFFFE3A3), 128f + i * 13f, 80f - (if (i in 1..4) 4f else 0f), 7f, 7f) }
    neck(FAIR)
    torso(c(0xFF2F9E8F), c(0xFF1F7A70))
    drawPath(path { moveTo(188f, 238f); cubicTo(222f, 246f, 256f, 256f, 264f, 300f); lineTo(272f, 362f); lineTo(70f, 362f); cubicTo(96f, 316f, 146f, 272f, 188f, 238f); close() }, Brush.verticalGradient(listOf(c(0xFFFFF1DC), c(0xFFF7D9B4)), 238f, 362f))   // saree
    line(c(0xFFC2185B), 8f) { moveTo(186f, 242f); cubicTo(146f, 274f, 98f, 318f, 74f, 360f) }
    line(c(0xFFFFC145), 2.5f) { moveTo(192f, 248f); cubicTo(154f, 280f, 108f, 322f, 86f, 360f) }
    for (p in listOf(178f to 300f, 214f to 284f, 226f to 326f, 150f to 336f, 190f to 344f)) oval(c(0xFFE58A9F), p.first, p.second, 4f, 4f)
    line(c(0xFFFFC145), 4f) { moveTo(134f, 240f); quadraticTo(160f, 276f, 186f, 240f) }
    waveArm(f, c(0xFF2F9E8F), c(0xFF238577), FAIR, c(0xFFFFC145))
    bob(f) {
        head(FAIR)
        for (s in listOf(-1, 1)) { line(FAIR.shade, 2.4f) { moveTo(160f + s * 32, 178f); quadraticTo(160f + s * 38, 188f, 160f + s * 33, 198f) }; line(FAIR.shade, 2f) { moveTo(160f + s * 50, 140f); lineTo(160f + s * 57, 137f) }; line(FAIR.shade, 2f) { moveTo(160f + s * 50, 147f); lineTo(160f + s * 57, 149f) } }
        eyes(f, c(0xFF5C4033), c(0xFF5B4A55), false); brows(shade, 5f, f.mouth * 3); nose(FAIR); mouth(f, c(0xFFB5485A))
        oval(c(0xFFC2185B), 160f, 112f, 6f, 6f)
        drawPath(path { moveTo(160f, 76f); cubicTo(110f, 68f, 92f, 100f, 95f, 142f); cubicTo(104f, 118f, 132f, 100f, 160f, 84f); cubicTo(188f, 100f, 216f, 118f, 225f, 142f); cubicTo(228f, 100f, 210f, 68f, 160f, 76f); close() }, hair)
        line(shade, 2.6f) { moveTo(108f, 108f); cubicTo(120f, 94f, 136f, 88f, 150f, 82f) }; line(shade, 2.6f) { moveTo(212f, 108f); cubicTo(200f, 94f, 184f, 88f, 170f, 82f) }
        val frame = c(0xFF6B4226)
        for (x in listOf(133f, 187f)) { drawCircle(Color.White.copy(.16f), 23f, Offset(x, 146f)); drawCircle(frame, 23f, Offset(x, 146f), style = Stroke(4f)) }
        line(frame, 4f) { moveTo(156f, 144f); quadraticTo(160f, 140f, 164f, 144f) }
        line(frame, 4f) { moveTo(110f, 143f); lineTo(99f, 140f) }; line(frame, 4f) { moveTo(210f, 143f); lineTo(221f, 140f) }
        for (x in listOf(96f, 224f)) oval(c(0xFFFFC145), x, 164f, 5.5f, 5.5f)
    }
}

private fun DrawScope.doctor(f: Face) {
    val hair = c(0xFF3A3A44); val grey = c(0xFF9A9AA8)
    neck(WHEAT)
    torso(c(0xFFFFFFFF), c(0xFFDCE6F0), 6f)
    drawPath(path { moveTo(134f, 236f); lineTo(160f, 330f); lineTo(186f, 236f); quadraticTo(160f, 262f, 134f, 236f); close() }, c(0xFF8EC5F2))
    drawPath(path { moveTo(152f, 254f); lineTo(168f, 254f); lineTo(164f, 268f); lineTo(172f, 318f); lineTo(160f, 332f); lineTo(148f, 318f); lineTo(156f, 268f); close() }, c(0xFF24478F))
    for (s in listOf(-1, 1)) drawPath(path { moveTo(160f + s * 27, 236f); lineTo(160f + s * 48, 262f); lineTo(160f + s * 34, 276f); lineTo(160f, 334f); close() }, c(0xFFC9D6E4))
    line(c(0xFFB4C3D3), 3f) { moveTo(160f, 334f); lineTo(160f, 362f) }
    val tube = c(0xFF2E3A4D)
    line(tube, 6f) { moveTo(122f, 244f); cubicTo(108f, 292f, 122f, 312f, 134f, 316f) }; line(tube, 6f) { moveTo(198f, 244f); cubicTo(214f, 280f, 210f, 298f, 204f, 312f) }
    drawCircle(c(0xFFAFBCCB), 11f, Offset(204f, 320f)); drawCircle(tube, 5f, Offset(204f, 320f)); drawCircle(tube, 5f, Offset(135f, 317f))
    drawRoundRect(c(0xFFE4384F), Offset(86f, 304f), Size(18f, 6f), CornerRadius(2f)); drawRoundRect(c(0xFFE4384F), Offset(92f, 298f), Size(6f, 18f), CornerRadius(2f))
    waveArm(f, c(0xFFFFFFFF), c(0xFFDCE6F0), WHEAT)
    bob(f) {
        head(WHEAT); eyes(f, c(0xFF4A2C1D), hair, false); brows(hair, 6.5f, f.mouth * 3); nose(WHEAT)
        translate(0f, 5f) { mouth(f, c(0xFFA0453E)) }
        drawPath(path { moveTo(160f, 174f); cubicTo(148f, 168f, 134f, 176f, 126f, 188f); cubicTo(140f, 190f, 152f, 188f, 160f, 183f); cubicTo(168f, 188f, 180f, 190f, 194f, 188f); cubicTo(186f, 176f, 172f, 168f, 160f, 174f); close() }, hair)
        drawPath(path { moveTo(97f, 140f); cubicTo(88f, 82f, 120f, 56f, 168f, 58f); cubicTo(214f, 58f, 232f, 90f, 223f, 140f); cubicTo(218f, 120f, 212f, 108f, 204f, 98f); cubicTo(176f, 108f, 146f, 106f, 126f, 100f); cubicTo(112f, 106f, 104f, 120f, 97f, 140f); close() }, hair)
        line(grey, 5f) { moveTo(100f, 128f); quadraticTo(102f, 112f, 109f, 102f) }; line(grey, 5f) { moveTo(220f, 128f); quadraticTo(218f, 112f, 211f, 102f) }
        val frame = c(0xFF24478F)
        for (x in listOf(133f, 187f)) drawRoundRect(frame, Offset(x - 21, 127f), Size(42f, 36f), CornerRadius(13f), Stroke(3.8f))
        line(frame, 3.8f) { moveTo(154f, 142f); lineTo(166f, 142f) }
    }
}

private fun DrawScope.mithu(f: Face) {
    val green = c(0xFF3FB55B); val dark = c(0xFF23874A); val light = c(0xFFA8E07A)
    line(c(0xFF8A5A33), 16f) { moveTo(40f, 338f); lineTo(280f, 338f) }; line(c(0xFFA9744A), 5f) { moveTo(44f, 334f); lineTo(272f, 334f) }
    drawPath(path { moveTo(134f, 300f); lineTo(126f, 362f); lineTo(160f, 352f); lineTo(194f, 362f); lineTo(186f, 300f); close() }, c(0xFF2D6FB3))
    translate(0f, f.sway * 2) {
        drawPath(path { moveTo(160f, 120f); cubicTo(74f, 140f, 78f, 330f, 160f, 332f); cubicTo(242f, 330f, 246f, 140f, 160f, 120f); close() }, Brush.verticalGradient(listOf(green, c(0xFF35A354)), 120f, 332f))
        drawPath(path { moveTo(160f, 200f); cubicTo(114f, 214f, 118f, 316f, 160f, 320f); cubicTo(202f, 316f, 206f, 214f, 160f, 200f); close() }, light)
        for ((x, y) in listOf(146f to 244f, 174f to 244f, 160f to 264f, 146f to 284f, 174f to 284f)) line(c(0xFF86C95C), 3.5f) { moveTo(x - 7, y); quadraticTo(x, y + 8, x + 7, y) }
        fun wing(flip: Float, up: Float) = withTransform({ scale(flip, 1f, Offset(160f, 0f)); rotate(up, Offset(218f, 214f)) }) {
            drawPath(path { moveTo(206f, 196f); cubicTo(252f, 206f, 260f, 270f, 232f, 314f); cubicTo(210f, 290f, 200f, 240f, 206f, 196f); close() }, dark)
            line(c(0xFFFFD166), 6f) { moveTo(222f, 240f); quadraticTo(236f, 262f, 232f, 288f) }
        }
        wing(-1f, if (f.happy) -50f else 0f); wing(1f, f.wave?.let { -105f + it * 1.6f } ?: if (f.happy) -50f else 0f)
        for (x in listOf(140f, 180f)) for (d in -1..1) line(c(0xFFF28C38), 6f) { moveTo(x, 328f); lineTo(x + d * 8, 340f) }
    }
    bob(f) {
        line(dark, 8f) { moveTo(158f, 66f); cubicTo(150f, 44f, 136f, 38f, 126f, 40f) }; line(green, 8f) { moveTo(162f, 64f); cubicTo(162f, 40f, 154f, 26f, 146f, 24f) }; line(light, 7f) { moveTo(166f, 66f); cubicTo(176f, 46f, 184f, 42f, 194f, 44f) }
        oval(green, 160f, 130f, 72f, 70f)
        line(c(0xFFE4384F), 9f) { moveTo(100f, 176f); cubicTo(122f, 210f, 198f, 210f, 220f, 176f) }
        line(c(0xFF22303C), 4f) { moveTo(107f, 172f); cubicTo(128f, 199f, 192f, 199f, 213f, 172f) }
        for (x in listOf(126f, 194f)) {
            oval(c(0xFFEAF8DC), x, 122f, 25f, 27f)
            if (f.happy || f.open < .2f) line(c(0xFF22303C), 5f) { moveTo(x - 13, 124f); quadraticTo(x, if (f.happy) 108f else 131f, x + 13, 124f) }
            else { oval(c(0xFF22303C), x, 122f, 13f, 14.5f * f.open); oval(Color.White, x + 5, 116f, 4.5f, 4.5f * f.open); oval(Color.White.copy(.7f), x - 4, 128f, 2.2f, 2.2f * f.open) }
        }
        oval(c(0x55FF6B6B), 106f, 156f, 11f, 7f); oval(c(0x55FF6B6B), 214f, 156f, 11f, 7f)
        val o = maxOf(f.mouth, if (f.happy) .6f else 0f) * 20
        if (o > 1) oval(c(0xFF7A1F33), 160f, 164f + o * .4f, 13f, 7f + o * .6f)
        drawPath(path { moveTo(146f, 160f + o); quadraticTo(160f, 172f + o, 174f, 160f + o); quadraticTo(170f, 182f + o, 160f, 184f + o); quadraticTo(150f, 182f + o, 146f, 160f + o); close() }, c(0xFFC42B40))
        drawPath(path { moveTo(138f, 150f); cubicTo(142f, 130f, 178f, 130f, 182f, 150f); cubicTo(180f, 166f, 168f, 170f, 160f, 182f); cubicTo(152f, 170f, 140f, 166f, 138f, 150f); close() }, c(0xFFE4384F))
        line(c(0xFFFF8A94), 4f) { moveTo(150f, 145f); quadraticTo(158f, 139f, 166f, 142f) }
    }
}
