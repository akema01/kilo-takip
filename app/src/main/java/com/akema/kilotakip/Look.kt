package com.akema.kilotakip

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import android.app.Activity
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/*
 * Görsel dil: piksel art. İki dünya var: Alaz'ın alacakaranlık şehri ve Zümrüt Han'ın demir kalesi.
 * Resimlerin ve yazı tipinin kaynağı tools/art.js dosyasıdır.
 */
val LocalCastle = compositionLocalOf { false }

val Bg: Color @Composable get() = if (LocalCastle.current) Color(0xFF0C1613) else Color(0xFF161129)
val CardBg: Color @Composable get() = if (LocalCastle.current) Color(0xFF14261F) else Color(0xFF281E45)
val Line: Color @Composable get() = if (LocalCastle.current) Color(0xFF2A4A3D) else Color(0xFF463870)
/** Panellerin piksel çerçevesi. */
val Frame: Color @Composable get() = if (LocalCastle.current) Color(0xFF3C8A66) else Color(0xFFA83A54)
val Chalk = Color(0xFFFBF1DC)
val Muted = Color(0xFFC9BEDD)
val Up = Color(0xFF7BE58C)
val Down = Color(0xFFFF8F80)
private val Ink = Color(0xFF1A1024)

/** A kostüm kızılı, B zümrüt, C altın, D ametist. */
val GEMS = listOf(Color(0xFFD92F43), Color(0xFF2FBF7A), Color(0xFFF5CB4B), Color(0xFF9A86EA))
fun gem(workout: Int): Color = GEMS.getOrElse(workout) { Muted }

/** Kristalin üstüne yazılacak renk. */
fun onGem(workout: Int): Color = if (workout == 0) Color.White else Ink

/** Rakam ve başlıklar için piksel yazı tipi. */
val Display = FontFamily(Font(R.font.piksel))

/** Köşesi tek basamak kesik dikdörtgen. */
class PixelShape(private val corner: CornerSize) : CornerBasedShape(corner, corner, corner, corner) {
    constructor(step: Dp) : this(CornerSize(step))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) = PixelShape(topStart)

    override fun createOutline(size: Size, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection): Outline {
        val u = topStart
        val w = size.width
        val h = size.height
        return Outline.Generic(Path().apply {
            moveTo(u, 0f); lineTo(w - u, 0f); lineTo(w - u, u); lineTo(w, u)
            lineTo(w, h - u); lineTo(w - u, h - u); lineTo(w - u, h); lineTo(u, h)
            lineTo(u, h - u); lineTo(0f, h - u); lineTo(0f, u); lineTo(u, u)
            close()
        })
    }
}

val Pixel = PixelShape(4.dp)
private val PixelShapes = Shapes(Pixel, Pixel, Pixel, Pixel, Pixel)

/** Ekranı iki dünyadan birine geçirir ve arkasına o dünyanın manzarasını koyar. */
@Composable
fun World(castle: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCastle provides castle) {
        val bar = Bg.toArgb()
        val window = (LocalContext.current as? Activity)?.window
        SideEffect {
            window?.statusBarColor = bar
            window?.navigationBarColor = bar
        }
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = if (castle) Color(0xFF4FE08F) else GEMS[2],
                onPrimary = Ink,
                secondaryContainer = Line,
                onSecondaryContainer = Chalk,
                background = Bg,
                onBackground = Chalk,
                surface = Bg,
                onSurface = Chalk,
                onSurfaceVariant = Muted,
                outline = Frame,
                surfaceContainer = CardBg,
                surfaceContainerHigh = CardBg,
                surfaceContainerHighest = CardBg,
            ),
            shapes = PixelShapes,
        ) {
            val view = pix(if (castle) R.drawable.bg_castle else R.drawable.bg_city)
            Box(Modifier.fillMaxSize().background(Bg)) {
                Canvas(Modifier.fillMaxSize()) {
                    val s = maxOf(size.width / view.width, size.height / view.height)
                    pixels(view, (size.width - view.width * s) / 2, size.height - view.height * s, s)
                }
                content()
            }
        }
    }
}

@Composable
fun pix(id: Int): ImageBitmap = ImageBitmap.imageResource(id)

/** Resmi, her pikseli s büyüklüğünde keskin bir kare olacak şekilde çizer. */
fun DrawScope.pixels(image: ImageBitmap, x: Float, y: Float, s: Float) = drawImage(
    image,
    dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
    dstSize = IntSize((image.width * s).roundToInt(), (image.height * s).roundToInt()),
    filterQuality = FilterQuality.None,
)

@Composable
fun Sprite(id: Int, pixel: Dp, modifier: Modifier = Modifier) {
    val image = pix(id)
    Canvas(modifier.size(pixel * image.width, pixel * image.height)) { pixels(image, 0f, 0f, size.width / image.width) }
}

/** Piksel çerçeveli panel. */
@Composable
fun PixelCard(modifier: Modifier = Modifier, frame: Color = Frame, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(Pixel)
            .background(CardBg)
            .border(3.dp, frame, Pixel)
            .padding(3.dp),
        content = content,
    )
}

/** Eşit yükseklikte yan yana kutular; içindekiler weight ve fillMaxHeight alır. */
@Composable
fun SideBySide(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)

/** Üstü aydınlık, altı gölgeli düğme yüzeyi. */
fun Modifier.bevel(color: Color): Modifier = clip(Pixel).drawBehind {
    drawRect(color)
    drawRect(lerp(color, Color.White, 0.35f), size = Size(size.width, 3.dp.toPx()))
    drawRect(lerp(color, Color.Black, 0.35f), Offset(0f, size.height - 5.dp.toPx()), Size(size.width, 5.dp.toPx()))
}

@Composable
fun PixelButton(text: String, workout: Int, modifier: Modifier = Modifier, fontSize: TextUnit = 20.sp, onClick: () -> Unit) {
    Box(
        modifier
            .bevel(gem(workout))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 8.dp, bottom = 3.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = onGem(workout), fontFamily = Display, fontSize = fontSize, textAlign = TextAlign.Center) }
}

/** from: serideki antrenman sayısı. Alevin rengi seriyle koyu yeşilden zümrüde parlar. frames: titremenin iki karesi. */
class FlameLevel(val from: Int, val outer: Color, val inner: Color, val frames: List<Int>)

val FLAMES = listOf(
    FlameLevel(0, Color(0xFF4D4466), Color(0xFF3A3350), listOf(R.drawable.flame0_0, R.drawable.flame0_1)),
    FlameLevel(1, Color(0xFF52C78A), Color(0xFF6FD79B), listOf(R.drawable.flame1_0, R.drawable.flame1_1)),
    FlameLevel(8, Color(0xFF34D17A), Color(0xFF9BF5B8), listOf(R.drawable.flame2_0, R.drawable.flame2_1)),
    FlameLevel(24, Color(0xFFA4E63C), Color(0xFFDDFB8A), listOf(R.drawable.flame3_0, R.drawable.flame3_1)),
    FlameLevel(48, Color(0xFF3CE8D0), Color(0xFFA8FFF0), listOf(R.drawable.flame4_0, R.drawable.flame4_1)),
)

fun flameOf(streak: Int): FlameLevel = FLAMES.last { streak >= it.from }

private val CROWN = listOf(
    "h......hm......h", "mm.....mm.....mm", "hm....hmmm....hm", "hmm...hmmm...hmm", "hmmm.hmmmmm.hmmm", "hmmmmmmmmmmmmmmm",
    "ssssssssssssssss", "ssssssssssssssss", "ssssssssssssssss", ".hhhhhhhhhhhhhh.", ".mmmmmmmmmmmmmm.",
)
private val GEM = listOf(6, 8, 10, 12, 12, 10, 8, 6, 4, 2)

/**
 * Haftanın yolu: biten her antrenman kendi renginde bir kristal kazandırır, kalan yuvalar boş durur;
 * yolun sonunda Zümrüt Han'ın tacı durur. slide 1'den 0'a inerken son kristal yukarıdan yuvasına düşer.
 * Uygulama ve widget aynı çizimi kullanır.
 */
fun drawTrail(c: android.graphics.Canvas, w: Float, h: Float, workouts: List<Int>, slide: Float = 0f) {
    val slots = maxOf(WEEKLY_TARGET, workouts.size)
    val s = minOf(w / (slots * 17 + 16), h / 16f)
    val ox = (w - (slots * 17 + 16) * s) / 2
    val oy = (h - 16 * s) / 2
    val p = Paint()
    fun r(x: Int, y: Int, rw: Int, rh: Int, color: Color) {
        p.color = color.toArgb()
        c.drawRect(ox + x * s, oy + y * s, ox + (x + rw) * s, oy + (y + rh) * s, p)
    }
    fun shape(x: Int, y: Int, color: (Int) -> Color) = GEM.forEachIndexed { i, n ->
        r(x + (12 - n) / 2, y + i, n, 1, color(i))
    }
    repeat(slots) { i ->
        val x = i * 17
        val done = workouts.getOrNull(i)
        r(x + 13, 8, 1, 1, if (done != null) Chalk else Color(0xFF7A6AA6))
        r(x + 15, 8, 1, 1, if (done != null) Chalk else Color(0xFF7A6AA6))
        shape(x, 4) { Color(0xFF7A6AA6) }
        GEM.forEachIndexed { k, n -> if (k in 1..8 && n > 2) r(x + (12 - n) / 2 + 1, 4 + k, n - 2, 1, Color(0xFF1C1433)) }
        if (done != null) {
            val fall = if (i == workouts.lastIndex) (slide * 4).roundToInt() else 0
            val color = gem(done)
            shape(x, 4 - fall) { if (it < 3) lerp(color, Color.White, 0.35f) else if (it > 6) lerp(color, Color.Black, 0.3f) else color }
            r(x + 3, 5 - fall, 2, 2, Color.White)
            r(x + 7, 7 - fall, 2, 4, lerp(color, Color.Black, 0.18f))
        }
    }
    // Zümrüt Han'ın tacı: her antrenman bir taşını yakar, dördüncüde altına döner.
    val x = slots * 17
    val lit = workouts.size - if (slide < 0.3f) 0 else 1
    val won = lit >= WEEKLY_TARGET
    val metal = if (won) Color(0xFFFFD257) else Color(0xFF55776A)
    val shade = if (won) Color(0xFFC08A2A) else Color(0xFF31493F)
    CROWN.forEachIndexed { y, row ->
        row.forEachIndexed { i, ch ->
            if (ch != '.') r(x + i, y + 2, 1, 1, if (ch == 's') shade else if (ch == 'h') lerp(metal, Color.White, 0.5f) else metal)
        }
    }
    repeat(4) { i ->
        r(x + 1 + i * 4, 9, 2, 2, if (i < lit) gem(workouts[i]) else Color(0xFF1C1433))
        if (i < lit) r(x + 1 + i * 4, 9, 1, 1, Color.White)
    }
    if (won) listOf(4 to 2, 11 to 1, 2 to 0).forEach { (dx, y) -> r(x + dx, y, 1, 1, Color(0xFFFFF3C4)) }
}

/** Yeni antrenmanın kristali yuvasına düşerek gelir. */
@Composable
fun Trail(workouts: List<Int>, modifier: Modifier = Modifier, animate: Boolean = true) {
    val slide = remember { Animatable(if (animate && workouts.isNotEmpty()) 1f else 0f) }
    LaunchedEffect(workouts.size) {
        if (animate && workouts.isNotEmpty()) {
            slide.snapTo(1f)
            slide.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 180f))
        }
    }
    Canvas(modifier) {
        drawIntoCanvas { drawTrail(it.nativeCanvas, size.width, size.height, workouts, slide.value.coerceIn(0f, 1f)) }
    }
}

private val BADGE = listOf(4, 6, 8, 10, 12, 12, 12, 12, 10, 8, 6, 4)

/** Antrenmanın harfini taşıyan kristal. */
@Composable
fun GemBadge(workout: Int, size: Dp, filled: Boolean = true) {
    val color = gem(workout)
    val hollow = Bg
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.width / 12
            fun row(y: Int, n: Int, c: Color) {
                val top = (y * s).roundToInt().toFloat()
                drawRect(c, Offset((12 - n) / 2 * s, top), Size(n * s, ((y + 1) * s).roundToInt() - top))
            }
            BADGE.forEachIndexed { y, n ->
                row(y, n, if (y < 2) lerp(color, Color.White, 0.4f) else if (y > 9) lerp(color, Color.Black, 0.35f) else color)
                if (!filled && y in 1..10) row(y, n - 2, hollow)
            }
        }
        Text(
            PROGRAM[workout].letter,
            color = if (filled) onGem(workout) else Chalk,
            fontFamily = Display,
            fontSize = (size.value * 0.5f).sp,
        )
    }
}

/** Sahnenin yer kazanmak için üstten ve alttan kırpılan görünür bölümü. */
private const val DUEL_TOP = 7f
private const val DUEL_H = 50f

/** Haftanın düellosu: her antrenman Zümrüt Han'ın canından bir parça götürür, dördüncüde Han devrilir, taç Alaz'a geçer. */
@Composable
fun Duel(done: Int, modifier: Modifier = Modifier) {
    val scene = pix(R.drawable.duel)
    val life = (WEEKLY_TARGET - done).coerceAtLeast(0)
    val hero = pix(if (life > 0) R.drawable.hero else R.drawable.hero_crown)
    val boss = pix(if (life > 0) R.drawable.boss else R.drawable.boss_down)
    val beat by rememberInfiniteTransition(label = "duel")
        .animateFloat(0f, 2f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "beat")
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(scene.width / DUEL_H)
            .clipToBounds()
            .semantics { contentDescription = "Bu hafta $done/$WEEKLY_TARGET antrenman" },
    ) {
        val s = size.width / scene.width
        val up = beat.toInt()
        translate(top = -DUEL_TOP * s) {
        pixels(scene, 0f, 0f, s)
        pixels(hero, 20 * s, (26 - up) * s, s)
        pixels(boss, 92 * s, (26 - if (life > 0) 1 - up else 0) * s, s)
        if (life > 0) {
            drawRect(Ink, Offset(91 * s, 17 * s), Size(29 * s, 5 * s))
            repeat(WEEKLY_TARGET) {
                drawRect(if (it < life) Color(0xFFFF5A4A) else Color(0xFF4A3A5C), Offset((92 + it * 7) * s, 18 * s), Size(6 * s, 3 * s))
            }
        }
        }
    }
}
