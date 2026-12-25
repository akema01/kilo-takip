package com.akema.kilotakip

import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val ConfettiColors = GEMS + Chalk

private class Particle(
    val cx: Float, val cy: Float, val angle: Float, val speed: Float,
    val color: Color, val radius: Float, val delay: Float,
)

/**
 * Antrenman bitince yeni kristal yuvasına düşer ve konfeti patlar. weekly = haftanın 4. antrenmanı: art arda havai fişekler.
 * Dokununca ya da animasyon bitince kapanır.
 */
@Composable
fun Celebration(week: List<Int>, weekly: Boolean, title: String, subtitle: String, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val pop = remember { Animatable(0.3f) }
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 250f)) }
        progress.animateTo(1f, tween(if (weekly) 3800 else 2300, easing = LinearEasing))
        onDone()
    }
    val particles = remember {
        val rnd = Random(System.nanoTime())
        val bursts = if (weekly) {
            listOf(0.5f to 0.3f, 0.22f to 0.2f, 0.78f to 0.24f, 0.3f to 0.55f, 0.7f to 0.5f, 0.5f to 0.68f)
        } else {
            listOf(0.5f to 0.42f)
        }
        bursts.flatMapIndexed { i, (cx, cy) ->
            List(if (weekly) 60 else 110) {
                Particle(
                    cx, cy,
                    angle = rnd.nextFloat() * 2f * PI.toFloat(),
                    speed = 0.15f + rnd.nextFloat() * 0.5f,
                    color = ConfettiColors[rnd.nextInt(ConfettiColors.size)],
                    radius = 3f + rnd.nextFloat() * 5f,
                    delay = i * 0.1f,
                )
            }
        }
    }
    val t0 = progress.value
    val fade = if (t0 > 0.85f) (1f - t0) / 0.15f else 1f

    Box(
        Modifier
            .fillMaxSize()
            .background(Bg.copy(alpha = 0.88f * fade))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            particles.forEach { p ->
                val t = ((t0 - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) return@forEach
                val dist = p.speed * size.minDimension * (1f - (1f - t).pow(3))
                val x = p.cx * size.width + cos(p.angle) * dist
                val y = p.cy * size.height + sin(p.angle) * dist + t * t * size.height * 0.2f
                val alpha = (1f - t).coerceIn(0f, 1f)
                if (weekly) {
                    // Havai fişek izi: merkeze doğru sönen kuyruk.
                    val tail = 0.82f
                    drawLine(
                        p.color.copy(alpha = alpha * 0.5f),
                        Offset(p.cx * size.width + cos(p.angle) * dist * tail, p.cy * size.height + sin(p.angle) * dist * tail + t * t * size.height * 0.2f),
                        Offset(x, y),
                        strokeWidth = p.radius.dp.toPx() * 0.5f,
                    )
                }
                val side = p.radius.dp.toPx() * 1.6f
                drawRect(p.color.copy(alpha = alpha), Offset(x - side / 2, y - side / 2), Size(side, side))
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                alpha = fade
            },
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Sprite(if (weekly) R.drawable.hero_crown else R.drawable.hero, 4.dp, Modifier.graphicsLayer { translationY = -abs(sin(t0 * 16f)) * 28.dp.toPx() })
                Spacer(Modifier.width(24.dp))
                Sprite(if (weekly) R.drawable.boss_down else R.drawable.boss, 4.dp, Modifier.graphicsLayer { if (!weekly) translationX = sin(t0 * 60f) * 4.dp.toPx() * (1f - t0) })
            }
            Spacer(Modifier.height(28.dp))
            Trail(week, Modifier.fillMaxWidth(0.88f).height(72.dp))
            Spacer(Modifier.height(20.dp))
            Text(title, color = Chalk, fontFamily = Display, fontSize = 36.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Seriyle renk değiştiren, iki kareyle titreyen piksel alev ve yükselen kıvılcımlar; seri yoksa sönük durur. */
@Composable
fun Flame(streak: Int, modifier: Modifier = Modifier, pixel: Dp = 3.dp) {
    val level = flameOf(streak)
    val frames = level.frames.map { pix(it) }
    val rise by rememberInfiniteTransition(label = "flame")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "rise")
    Canvas(modifier.size(pixel * 16, pixel * 18)) {
        val s = pixel.toPx()
        if (streak > 0) repeat(6) { i ->
            val p = (rise + i / 6f) % 1f
            val x = (2 + (i * 5) % 12) * s
            val y = ((1f - p) * 14).toInt() * s
            drawRect((if (i % 2 == 0) level.outer else level.inner).copy(alpha = 1f - p), Offset(x, y), Size(s, s))
        }
        pixels(frames[if (streak > 0) (rise * 8).toInt() % 2 else 0], 2 * s, 3 * s, s)
    }
}

/** Kiloda hedefin 1 kg yakını, belde (atMost) hedefin altı da ulaşılmış sayılır. */
fun goalReached(current: Double, target: Double, atMost: Boolean): Boolean =
    if (atMost) current <= target + 0.05 else abs(current - target) <= 1.0

/** Hedefe kalan mesafe, yönüyle. */
fun goalNote(current: Double, target: Double, unit: String, atMost: Boolean): String = when {
    goalReached(current, target, atMost) -> "Hedefe ulaştın"
    else -> "${fmt(abs(current - target))} $unit " + if (atMost) "incelmelisin" else if (current < target) "almalısın" else "vermelisin"
}
