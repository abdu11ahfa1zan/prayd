package com.prayd.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Launch intro, plays on every cold start (tap to skip), about 2.4 s.
 *   0.00-0.35  the logo mark fades in
 *   0.35-0.95  it slides a little left while "Pra" slides out from behind it
 *   0.95-1.50  it morphs into a "y": the right arm draws in, the top of the stem retracts,
 *              the arms steepen and the tail shortens
 *   1.50-2.00  "d" slides out to the right
 *   2.15-2.40  fade out, then the app appears
 * Tweak the numbers below if you want it faster, bigger or tighter.
 */
private const val TOTAL_MS = 2400f
private const val TEXT_SP = 64f      // wordmark size
private const val X_HEIGHT = 0.546f  // x-height as a fraction of font size (Inter)
private const val HALF_WIDTH = 0.26f // half the y's arm span
private const val TAIL = 0.20f       // length of the y's tail below the baseline

private fun seg(t: Float, a: Float, b: Float): Float =
    FastOutSlowInEasing.transform(((t - a) / (b - a)).coerceIn(0f, 1f))

private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

@Composable
fun Intro(onDone: () -> Unit) {
    val fg = MaterialTheme.colorScheme.onBackground
    val family = MaterialTheme.typography.bodyLarge.fontFamily
    val measurer = rememberTextMeasurer()
    val style = remember(family) {
        TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = TEXT_SP.sp)
    }
    val pra = remember(style) { measurer.measure("Pra", style) }
    val dd = remember(style) { measurer.measure("d", style) }
    val clock = remember { Animatable(0f) }
    var finished by remember { mutableStateOf(false) }

    fun finish() {
        if (!finished) { finished = true; onDone() }
    }

    LaunchedEffect(Unit) {
        clock.animateTo(TOTAL_MS, tween(TOTAL_MS.toInt(), easing = LinearEasing))
        finish()
    }

    Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { finish() } }) {
        val t = clock.value
        val s = TEXT_SP.sp.toPx()
        val xh = X_HEIGHT * s
        val hw = HALF_WIDTH * s
        val tail = TAIL * s
        val sw = 0.085f * s          // stroke width, matches the letter weight
        val gap = 0.07f * s
        val wP = pra.size.width.toFloat()
        val wD = dd.size.width.toFloat()

        // final layout, centered: Pra | y | d
        val total = wP + gap + 2 * hw + gap + wD
        val jFinal = (size.width - total) / 2 + wP + gap + hw   // x of the y's joint
        val base = size.height / 2 + 0.265f * s                 // baseline

        val fadeIn = seg(t, 0f, 350f)
        val slide = seg(t, 350f, 950f)
        val morph = seg(t, 950f, 1500f)
        val dOut = seg(t, 1500f, 2000f)
        val alpha = fadeIn * (1f - seg(t, 2150f, 2400f))

        // the joint starts a little to the right and slides left into place
        val jx = jFinal + 28.dp.toPx() * (1f - slide)

        // mark geometry, relative to the joint (starts as the logo, ends as a y)
        val ax = mix(-xh, -hw, morph)        // left arm tip x
        val ay = -xh                         // arm tip height
        val bx = hw * morph                  // right arm tip x (draws in)
        val by = -xh * morph
        val stemTop = -xh * (1f - morph)     // retracts into the joint
        val stemBottom = mix(xh, tail, morph)

        drawLine(fg, Offset(jx + ax, base + ay), Offset(jx, base), sw, StrokeCap.Round, alpha = alpha)
        drawLine(fg, Offset(jx, base), Offset(jx + bx, base + by), sw, StrokeCap.Round, alpha = alpha)
        drawLine(fg, Offset(jx, base + stemTop), Offset(jx, base + stemBottom), sw, StrokeCap.Round, alpha = alpha)

        // "Pra" comes out from behind the mark, to the left
        val markLeft = jx + ax - sw / 2
        val praLeft = jx + ax - gap - wP + (1f - slide) * (wP + gap)
        clipRect(right = markLeft) {
            drawText(pra, color = fg, topLeft = Offset(praLeft, base - pra.firstBaseline), alpha = alpha)
        }

        // "d" comes out from behind the y, to the right
        val markRight = jx + bx + sw / 2
        val dLeft = jx + bx + gap - (1f - dOut) * (wD + gap + sw)
        clipRect(left = markRight) {
            drawText(dd, color = fg, topLeft = Offset(dLeft, base - dd.firstBaseline), alpha = alpha)
        }
    }
}
