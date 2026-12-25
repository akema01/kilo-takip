package com.akema.kilotakip

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime

/** Günün proteini ve kreatini. */
@Composable
fun TodayCard(data: AppData, today: String, onChange: (AppData) -> Unit) {
    val context = LocalContext.current
    val eaten = data.protein[today] ?: 0
    val target = data.proteinTarget()
    var menu by remember { mutableStateOf(false) }
    val taken = today in data.creatine
    var edit by remember { mutableStateOf(false) }
    var goal by remember { mutableStateOf(false) }
    var reminder by remember { mutableStateOf(false) }

    var foods by remember { mutableStateOf(false) }
    val pickTime = reminderPicker(data.creatineTime, LocalTime.of(10, 0)) { onChange(data.copy(creatineTime = it)) }

    SideBySide {
        PixelCard(Modifier.weight(1.75f).fillMaxHeight()) {
            Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sprite(R.drawable.ic_protein, 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("$eaten / $target g", fontFamily = Display, fontSize = 18.sp)
                        Text(
                            if (eaten >= target) "Protein tamam!" else "Protein · ${target - eaten} g kaldı",
                            color = if (eaten >= target) Up else Muted,
                            fontSize = 11.sp,
                        )
                    }
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp, 40.dp)) { Icon(Icons.Default.MoreVert, "Protein seçenekleri") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            listOf<Pair<String, () -> Unit>>("Hedefi değiştir" to { goal = true }, "Bugünü düzelt" to { edit = true }, "Kısayollar" to { foods = true }).forEach { (text, action) ->
                                DropdownMenuItem(text = { Text(text) }, onClick = { menu = false; action() })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SegmentBar(eaten / target.toFloat())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 25, 40).forEach { g ->
                        PixelButton("+$g", 1, Modifier.weight(1f).height(44.dp), 16.sp) { onChange(data.setProtein(today, eaten + g)) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    data.foods.forEach { f ->
                        FilterChip(selected = false, onClick = { onChange(data.setProtein(today, eaten + f.grams)) }, label = { Text("${f.name} ${f.grams} g") })
                    }
                    if (data.foods.isEmpty()) Link("+ Kısayol ekle") { foods = true }
                }
            }
        }
        PixelCard(Modifier.weight(1f).fillMaxHeight()) {
            Column(
                Modifier.fillMaxSize().padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sprite(R.drawable.ic_kreatin, 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Kreatin", fontFamily = Display, fontSize = 15.sp)
                }
                if (taken) {
                    TextButton(onClick = { onChange(data.setCreatine(today, false)) }) { Text("✓ İçildi", color = Up, fontSize = 15.sp) }
                } else {
                    PixelButton("İçtim", 1, Modifier.fillMaxWidth().height(44.dp), 16.sp) { onChange(data.setCreatine(today, true)) }
                }
                Link(data.creatineTime?.let { if (Reminder.allowed(context)) "Hatırlatma $it" else "Bildirim izni kapalı" } ?: "Hatırlatma kur") {
                    if (data.creatineTime == null || !Reminder.allowed(context)) pickTime() else reminder = true
                }
            }
        }
    }

    if (foods) FoodDialog(data.foods, { foods = false }) { onChange(data.copy(foods = it)) }
    if (edit) GramDialog("Bugünkü protein", "Toplam", eaten, 0, { edit = false }) { onChange(data.setProtein(today, it)) }
    if (goal) GramDialog("Protein hedefi", "Günlük hedef", target, 1, { goal = false }) { onChange(data.copy(proteinGoal = it)) }
    if (reminder) {
        AlertDialog(
            onDismissRequest = { reminder = false },
            title = { Text("Kreatin hatırlatması") },
            text = { Text("Her gün ${data.creatineTime}. O gün içtiysen bildirim gelmez.") },
            confirmButton = { TextButton(onClick = { reminder = false; pickTime() }) { Text("Saati değiştir") } },
            dismissButton = { TextButton(onClick = { reminder = false; onChange(data.copy(creatineTime = null)) }) { Text("Kapat", color = Down) } },
        )
    }
}

@Composable
private fun Link(text: String, onClick: () -> Unit) {
    Text(text, color = Up, fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 14.dp))
}

@Composable
private fun GramDialog(title: String, label: String, value: Int, min: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by remember { mutableStateOf(value.toString()) }
    val grams = text.toIntOrNull()?.takeIf { it >= min }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { UnitField(label, "g", text) { v -> text = v.filter { it.isDigit() }.take(3) } },
        confirmButton = { TextButton(enabled = grams != null, onClick = { onSave(grams!!); onDismiss() }) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun FoodDialog(foods: List<Food>, onDismiss: () -> Unit, onChange: (List<Food>) -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Protein kısayolları") },
    text = { FoodEditor(foods, onChange) },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
)

/** Sık yenenlerin listesi: ekle, sil. */
@Composable
fun FoodEditor(foods: List<Food>, onChange: (List<Food>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var grams by remember { mutableStateOf("") }
    val g = grams.toIntOrNull()?.takeIf { it > 0 }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        foods.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${f.name} · ${f.grams} g", Modifier.weight(1f))
                IconButton(onClick = { onChange(foods - f) }) { Icon(Icons.Default.Delete, "${f.name} sil", tint = Muted) }
            }
        }
        OutlinedTextField(name, { name = it.take(20) }, label = { Text("Adı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        UnitField("Protein", "g", grams) { v -> grams = v.filter { it.isDigit() }.take(3) }
        FilledTonalButton(
            enabled = name.isNotBlank() && g != null,
            onClick = {
                onChange((foods + Food(name.trim(), g!!)).distinct())
                name = ""
                grams = ""
            },
            shape = Pixel,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Ekle") }
    }
}

/** 20 parçalı piksel çubuk; hedef dolunca altına döner. */
@Composable
private fun SegmentBar(progress: Float) {
    val empty = Line
    Canvas(Modifier.fillMaxWidth().height(16.dp)) {
        val gap = 2.dp.toPx()
        val w = (size.width - gap * 19) / 20
        val color = if (progress >= 1f) GEMS[2] else GEMS[1]
        repeat(20) { i ->
            val on = progress >= (i + 1) / 20f - 0.0001f || (i == 0 && progress > 0f)
            val x = i * (w + gap)
            drawRect(if (on) color else empty, Offset(x, 0f), Size(w, size.height))
            if (on) drawRect(lerp(color, Color.White, 0.4f), Offset(x, 0f), Size(w, 4.dp.toPx()))
        }
    }
}

private const val LOT_W = 16
private const val LOT_H = 56
private const val LOT_DP = 1.9f
private const val GROUND = 51

/**
 * Haftalar bir şehir olur: her hafta bir bina, her antrenman kendi renginde ışıkları yanan bir kat.
 * Hedefi tutan haftanın çatısına altın kule konur; bu haftanın binasında vinç çalışır.
 */
@Composable
fun WeekCity(data: AppData, modifier: Modifier = Modifier) {
    val weeks = data.weeks()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val (start, count) = weeks[selected.coerceIn(weeks.indices)]
    PixelCard(modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (selected == 0) "Bu hafta" else "${weeks.size - selected}. hafta", fontFamily = Display, fontSize = 16.sp)
                Text("${shortDate(start.toString())} – ${shortDate(start.plusDays(6).toString())}", color = Muted, fontSize = 12.sp)
            }
            Text("$count/$WEEKLY_TARGET", fontFamily = Display, fontSize = 20.sp, color = if (count >= WEEKLY_TARGET) Up else Chalk)
        }
        // Sabit yükseklik: yan yana kutuların boyu ölçülürken listenin içine bakılmaz.
        LazyRow(reverseLayout = true, modifier = Modifier.fillMaxWidth().height((LOT_H * LOT_DP).dp)) {
            // Yeni kullanıcıda da ufuk dolu görünsün diye boş arsalar eklenir.
            items(maxOf(weeks.size, 10)) { i ->
                val week = weeks.getOrNull(i)
                val floors = week?.let { data.sessionsOf(it.first).map { s -> s.workout } }
                Building(
                    floors, i, i == selected,
                    if (week == null) Modifier else Modifier
                        .clickable(remember { MutableInteractionSource() }, null) { selected = i }
                        .semantics { contentDescription = "${shortDate(week.first.toString())} haftası, ${week.second}/$WEEKLY_TARGET antrenman" },
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp).height(26.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val done = data.sessionsOf(start)
            if (done.isEmpty()) Text("Antrenman yok", color = Muted, fontSize = 13.sp)
            done.forEach { GemBadge(it.workout, 26.dp) }
        }
        Box(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) { SummaryRows(data.summary(start), workouts = false, columns = 2) }
    }
}

@Composable
private fun Building(floors: List<Int>?, index: Int, selected: Boolean, modifier: Modifier) {
    Box(modifier) {
        Canvas(Modifier.size((LOT_W * LOT_DP).dp, (LOT_H * LOT_DP).dp)) {
            val s = size.width / LOT_W
            fun r(x: Int, y: Int, w: Int, h: Int, c: Color) = drawRect(c, Offset(x * s, y * s), Size(w * s, h * s))
            r(0, 0, LOT_W, LOT_H, if (selected && floors != null) Color(0xFF21423A) else Color(0xFF0B1720))
            if (!selected) r((index * 7) % 14, 2 + (index * 5) % 12, 1, 1, Color(0xFF6F9C8A))
            r(0, GROUND, LOT_W, LOT_H - GROUND, Color(0xFF24382F))
            r(0, GROUND, LOT_W, 1, Color(0xFF3C8A66))
            if (floors == null) return@Canvas
            if (floors.isEmpty()) {
                r(3, GROUND - 1, 3, 1, Color(0xFF5A5470))
                r(8, GROUND - 2, 4, 2, Color(0xFF4A4560))
            }
            val wall = listOf(Color(0xFF4F4966), Color(0xFF3F4A66), Color(0xFF5A4660))[index % 3]
            val shown = floors.take(5)
            shown.forEachIndexed { f, workout ->
                val y = GROUND - (f + 1) * 8
                r(2, y, 12, 8, wall)
                r(2, y, 1, 8, lerp(wall, Color.White, 0.2f))
                r(13, y, 1, 8, lerp(wall, Color.Black, 0.35f))
                r(2, y + 7, 12, 1, lerp(wall, Color.Black, 0.35f))
                for (x in listOf(4, 7, 10)) {
                    r(x, y + 2, 2, 4, gem(workout))
                    r(x, y + 2, 2, 1, lerp(gem(workout), Color.White, 0.55f))
                }
            }
            val top = GROUND - shown.size * 8
            if (floors.size >= WEEKLY_TARGET) {
                r(1, top - 1, 14, 1, Color(0xFFFFD257))
                r(5, top - 3, 6, 2, Color(0xFFC08A2A))
                r(7, top - 6, 2, 3, Color(0xFFFFD257))
            } else {
                if (floors.isNotEmpty()) r(1, top - 1, 14, 1, lerp(wall, Color.Black, 0.35f))
                if (index == 0) {
                    r(12, top - 13, 1, 13, Color(0xFFF5CB4B))
                    r(3, top - 13, 12, 1, Color(0xFFF5CB4B))
                    r(5, top - 12, 1, 5, Color(0xFFD5CEE2))
                    r(4, top - 7, 3, 2, Color(0xFFD92F43))
                }
            }
        }
    }
}
