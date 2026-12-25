@file:OptIn(ExperimentalLayoutApi::class)

package com.akema.kilotakip

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

private fun toStep(kg: Double) = (kg / STEP).roundToInt() * STEP

/** Çalışma kilosuna göre iki ısınma seti; hafif kilolarda gerek yok. */
fun warmup(kg: Double): List<SetRec> =
    if (kg < 20) emptyList() else listOf(SetRec(toStep(kg * 0.5), 8), SetRec(toStep(kg * 0.75), 4))

/**
 * Son 3 antrenman, aynı kiloyla öncekinden iyi geçmediyse denenecek daha hafif kilo.
 * Kilo değiştirildiyse (artırıldı ya da düşürüldü) sayım baştan başlar.
 */
fun AppData.stall(exercise: String): Double? {
    val last = logsOf(exercise).takeLast(4)
    if (last.size < 4 || suggestion(exercise) != null) return null
    val kg = last[0].sets.maxOf { it.kg }
    if (last.drop(1).any { l -> abs(l.sets.maxOf { it.kg } - kg) > 0.001 || (logChange(l, last[0])?.sign ?: 0) > 0 }) return null
    if ((weight(exercise) ?: kg) < kg - 0.001) return null
    return minOf(toStep(kg * 0.9), kg - STEP).takeIf { it > 0 }
}

/** Bir haftanın özeti; ölçü farkları o hafta ölçü girildiyse doludur. */
data class WeekSummary(val workouts: Int, val improved: Int, val proteinDays: Int, val weight: Double?, val waist: Double?)

fun AppData.summary(start: LocalDate): WeekSummary {
    val days = (0L..6L).map { start.plusDays(it).toString() }
    fun delta(series: List<Pair<String, Double>>): Double? {
        val now = series.lastOrNull { it.first in days } ?: return null
        val before = series.lastOrNull { it.first < days.first() } ?: return null
        return now.second - before.second
    }
    return WeekSummary(
        workouts = sessionsOf(start).size,
        improved = logs.filter { it.date in days && logChange(it, previousLog(it.exercise, it))?.sign == 1 }.map { it.exercise }.distinct().size,
        proteinDays = days.count { (protein[it] ?: 0) >= proteinTarget() },
        weight = delta(bodySeries { it.weight }),
        waist = delta(bodySeries { it.waist }),
    )
}

data class MuscleSets(val name: String, val done: Int, val plan: Int)

/** Kas grubu başına o hafta yapılan set ve programın haftalık seti. */
fun AppData.muscles(start: LocalDate): List<MuscleSets> {
    val week = logs.filter { weekStart(LocalDate.parse(it.date)) == start }
    return MUSCLES.map { (name, exercises) ->
        MuscleSets(
            name,
            week.filter { it.exercise in exercises }.sumOf { it.sets.size },
            PROGRAM.flatMap { it.exercises }.filter { it.name in exercises }.sumOf { it.sets },
        )
    }
}

private fun signed(d: Double, unit: String) = (if (d > 0.001) "+" else if (d < -0.001) "−" else "") + "${fmt(abs(d))} $unit"

@Composable
fun SummaryRows(s: WeekSummary, workouts: Boolean, columns: Int = 3) {
    val cells = listOfNotNull(
        if (workouts) "Antrenman" to "${s.workouts}/$WEEKLY_TARGET" else null,
        "İlerleyen" to "${s.improved}",
        "Protein günü" to "${s.proteinDays}/7",
        s.weight?.let { "Kilo" to signed(it, "kg") },
        s.waist?.let { "Bel" to signed(it, "cm") },
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cells.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(columns) { i -> row.getOrNull(i)?.let { Tally(it.first, it.second, Modifier.weight(1f), size = if (columns == 2) 14.sp else 18.sp) } ?: Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** Biten haftanın özeti; "Tamam" denince o hafta için bir daha çıkmaz. */
@Composable
fun LastWeekCard(data: AppData, start: LocalDate, onDone: () -> Unit) {
    PixelCard {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Geçen hafta", fontFamily = Display, fontSize = 18.sp)
                Text("  ${shortDate(start.toString())} – ${shortDate(start.plusDays(6).toString())}", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onDone) { Text("Tamam") }
            }
            SummaryRows(data.summary(start), workouts = true)
        }
    }
}

@Composable
fun MuscleCard(data: AppData, modifier: Modifier = Modifier) {
    PixelCard(modifier) {
        Column(Modifier.fillMaxHeight().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Kas grupları", fontFamily = Display, fontSize = 16.sp)
                Text("Bu haftaki setler", color = Muted, fontSize = 12.sp)
            }
            data.muscles(weekStart(LocalDate.now())).forEach { m ->
                val full = m.done >= m.plan
                Column {
                    Row {
                        Text(m.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("${m.done}/${m.plan}", color = if (full) Up else Muted, fontSize = 13.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(9.dp).background(Line)) {
                        Box(Modifier.fillMaxWidth((m.done / m.plan.toFloat()).coerceAtMost(1f)).fillMaxHeight().background(if (full) GEMS[2] else GEMS[1]))
                    }
                }
            }
        }
    }
}

private val DAYS = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

@Composable
fun ReminderCard(data: AppData, onChange: (AppData) -> Unit) {
    var streak by remember { mutableStateOf(false) }
    var measure by remember { mutableStateOf(false) }
    var day by remember { mutableIntStateOf(data.measureDay) }
    val pickStreak = reminderPicker(data.streakTime, LocalTime.of(12, 0)) { onChange(data.copy(streakTime = it)) }
    val pickMeasure = reminderPicker(data.measureTime, LocalTime.of(9, 0)) { onChange(data.copy(measureTime = it, measureDay = day)) }
    SideBySide {
        ReminderBox("Seri", data.streakTime, Modifier.weight(1f)) { if (data.streakTime == null) pickStreak() else streak = true }
        ReminderBox("Ölçü", data.measureTime?.let { "${DAYS[data.measureDay - 1]} $it" }, Modifier.weight(1f)) {
            day = data.measureDay
            measure = true
        }
    }
    if (streak) ReminderDialog("Seri hatırlatması", true, { streak = false }, pickStreak, { onChange(data.copy(streakTime = null)) }) {
        Text("Serini korumak için kalan her gün antrenman yapman gerekiyorsa bildirim gelir. Saat: ${data.streakTime}")
    }
    if (measure) ReminderDialog("Ölçü hatırlatması", data.measureTime != null, { measure = false }, pickMeasure, { onChange(data.copy(measureTime = null)) }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DAYS.forEachIndexed { i, name -> FilterChip(selected = day == i + 1, onClick = { day = i + 1 }, label = { Text(name) }) }
        }
    }
}

@Composable
private fun ReminderBox(title: String, value: String?, modifier: Modifier, onClick: () -> Unit) {
    val allowed = Reminder.allowed(LocalContext.current)
    PixelCard(modifier) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontFamily = Display, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(if (value == null) "Kur" else if (allowed) value else "İzin kapalı", color = Up, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ReminderDialog(title: String, on: Boolean, onDismiss: () -> Unit, onPick: () -> Unit, onOff: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { content() },
        confirmButton = { TextButton(onClick = { onDismiss(); onPick() }) { Text(if (on) "Saati değiştir" else "Saati seç") } },
        dismissButton = {
            if (on) TextButton(onClick = { onDismiss(); onOff() }) { Text("Kapat", color = Down) }
            else TextButton(onClick = onDismiss) { Text("Vazgeç") }
        },
    )
}
