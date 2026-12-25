@file:OptIn(ExperimentalMaterial3Api::class)

package com.akema.kilotakip

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun rirText(rir: Int?) = when (rir) {
    null -> "–"
    3 -> "3+"
    else -> "$rir"
}

private fun num(s: String) = s.replace(',', '.').toDoubleOrNull()

/** Hareket hareket, set set ilerleyen antrenman. Her set kaydedildiği anda diske yazılır. */
@Composable
fun WorkoutScreen(
    index: Int,
    step: Int,
    day: String,
    data: AppData,
    onStep: (Int) -> Unit,
    onSets: (String, List<SetRec>) -> Unit,
    onSkip: (String, Boolean) -> Unit,
    onCardio: (Cardio?) -> Unit,
    onFinish: () -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val workout = PROGRAM[index]
    val color = gem(index)
    // Hareketlerden sonraki son adım kardiyo; o adımda ex null.
    val ex = workout.exercises.getOrNull(step)
    val total = workout.exercises.size + 1

    val log = ex?.let { data.logFor(it.name, index, day) }
    val prev = ex?.let { data.previousLog(it.name, log) }
    val sets = log?.sets ?: emptyList()
    val skipped = data.isSkipped(ex?.name ?: CARDIO, index, day)

    fun repsFor(i: Int): String = (sets.getOrNull(i)?.reps ?: prev?.sets?.getOrNull(i)?.reps ?: ex?.repHigh ?: 0).toString()

    // Girilmekte olan set; ex.sets'e eşitse hareket tamam.
    var cur by rememberSaveable(step) { mutableIntStateOf(sets.size) }
    var kg by rememberSaveable(step) {
        mutableStateOf((sets.lastOrNull()?.kg ?: ex?.let { data.weight(it.name) })?.let(::fmt) ?: "")
    }
    var reps by rememberSaveable(step) { mutableStateOf(repsFor(sets.size)) }
    // Set bitince daha yapılabilecek tekrar; -1 = seçilmedi.
    var rir by rememberSaveable(step) { mutableIntStateOf(-1) }
    var confirmExit by remember { mutableStateOf(false) }
    var speed by rememberSaveable { mutableStateOf(data.cardio?.speed?.let(::fmt) ?: "") }
    var incline by rememberSaveable { mutableStateOf(data.cardio?.incline?.let(::fmt) ?: "") }
    var minutes by rememberSaveable { mutableStateOf(data.cardio?.minutes?.toString() ?: "") }

    fun select(i: Int) {
        cur = i
        sets.getOrNull(i)?.let { kg = fmt(it.kg) }
        reps = repsFor(i)
        rir = sets.getOrNull(i)?.rir ?: -1
    }

    fun saveSet() {
        val k = num(kg)
        val r = reps.toIntOrNull()
        if (k == null || k < 0) return Toast.makeText(context, "Önce kiloyu gir", Toast.LENGTH_SHORT).show()
        if (r == null || r < 1) return Toast.makeText(context, "Önce tekrar sayısını gir", Toast.LENGTH_SHORT).show()
        val rec = SetRec(k, r, rir.takeIf { it >= 0 })
        val new = if (cur < sets.size) sets.toMutableList().also { it[cur] = rec } else sets + rec
        onSets(ex!!.name, new)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        focus.clearFocus()
        cur = new.size
        rir = -1
        reps = (prev?.sets?.getOrNull(new.size)?.reps ?: ex.repHigh).toString()
    }

    BackHandler { confirmExit = true }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GemBadge(index, 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(if (ex == null) "Son adım" else "Hareket ${step + 1}/${total - 1}", fontFamily = Display, fontSize = 20.sp)
                    }
                },
                navigationIcon = { IconButton(onClick = { confirmExit = true }) { Icon(Icons.Default.Close, "Çık") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
            )
        },
        bottomBar = {
            Row(
                Modifier
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val finished = ex == null || cur >= ex.sets
                OutlinedButton(
                    onClick = { onStep(step - 1) },
                    enabled = step > 0,
                    shape = Pixel,
                    border = BorderStroke(3.dp, Frame),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBg, disabledContainerColor = CardBg),
                    modifier = Modifier.height(60.dp),
                ) { Text("Geri") }
                PixelButton(
                    when {
                        ex == null -> "Antrenmanı bitir"
                        !finished -> "Set ${cur + 1} tamam"
                        step == total - 2 -> "Kardiyoya geç"
                        else -> "Sonraki hareket"
                    },
                    index,
                    Modifier
                        .weight(1f)
                        .height(60.dp),
                    onClick = {
                        when {
                            ex == null -> {
                                if (!skipped) cardioOf(speed, incline, minutes)?.let { if (it != data.cardio) onCardio(it) }
                                onFinish()
                            }
                            !finished -> saveSet()
                            else -> onStep(step + 1)
                        }
                    },
                )
                if (ex != null && !finished) {
                    // Hiç set girilmediyse atlanan hareket "yapılmadı" diye kaydedilir; sonradan set girilirse işaret kalkar.
                    val miss = sets.isEmpty() && !skipped
                    OutlinedButton(
                        onClick = {
                            if (miss) onSkip(ex.name, true)
                            onStep(step + 1)
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        shape = Pixel,
                        border = BorderStroke(3.dp, Frame),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBg, disabledContainerColor = CardBg),
                        modifier = Modifier.height(60.dp),
                    ) { Text(if (miss) "Yapmadım" else "Geç") }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            StepBar(workout, index, step, data, day)
            Spacer(Modifier.height(22.dp))
            if (ex == null) {
                Text("Kardiyo", fontFamily = Display, fontSize = 28.sp)
                Spacer(Modifier.height(20.dp))
                if (skipped) SkippedNote("Bugün kardiyo yapmadın.")
                else CardioFields(speed, incline, minutes, { speed = it }, { incline = it }, { minutes = it })
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { onSkip(CARDIO, !skipped) },
                    shape = Pixel,
                    border = BorderStroke(3.dp, Frame),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBg),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text(if (skipped) "Geri al" else "Yapmadım") }
                return@Column
            }

            Text(ex.name, fontFamily = Display, fontSize = 26.sp, lineHeight = 32.sp)
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(Pixel)
                    .background(CardBg)
                    .border(3.dp, color, Pixel)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("Önerilen", color = Muted, fontSize = 13.sp)
                Text("${ex.sets} set × ${ex.reps} tekrar", fontFamily = Display, fontSize = 22.sp)
                Text(ex.note + if (ex.superset) " · Süper set" else "", color = Muted, fontSize = 14.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                prev?.let { "Geçen sefer (${shortDate(it.date)}): ${it.text}" }
                    ?: data.weight(ex.name)?.let { "Kayıtlı kilon ${fmt(it)} kg. Tekrarlarını ilk kez giriyorsun." }
                    ?: "Bu hareketi ilk kez giriyorsun.",
                color = Muted,
                fontSize = 14.sp,
            )

            if (sets.isEmpty()) num(kg)?.let(::warmup)?.takeIf { it.isNotEmpty() }?.let { w ->
                Spacer(Modifier.height(6.dp))
                Text("Isınma: " + w.joinToString(" · ") { it.text }, fontSize = 14.sp)
            }
            if (skipped) {
                Spacer(Modifier.height(12.dp))
                SkippedNote("Bu hareketi yapmadın. Yaptıysan setini kaydet, işaret kalkar.")
            }

            val finished = cur >= ex.sets
            val target = if (sets.isEmpty()) data.suggestion(ex.name) else null
            if (target != null && (num(kg) ?: 0.0) < target) {
                Spacer(Modifier.height(12.dp))
                UpBanner("Geçen sefer bütün setlerde ${ex.repHigh} tekrara ulaştın.", "Kiloyu artır: ${fmt(target)} kg") { kg = fmt(target) }
            }

            val down = if (sets.isEmpty()) data.stall(ex.name) else null
            if (down != null && (num(kg) ?: 0.0) > down) {
                Spacer(Modifier.height(12.dp))
                UpBanner("Son 3 antrenmanda ilerleme yok. Biraz düşür, yeniden çık.", "Kiloyu düşür: ${fmt(down)} kg", up = false) { kg = fmt(down) }
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(maxOf(ex.sets, sets.size)) { i ->
                    SetSlot(i, sets.getOrNull(i), prev?.sets?.getOrNull(i), i == cur, index, ex.rir, Modifier.weight(1f)) {
                        if (i <= sets.size) select(i)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            if (finished) {
                log?.let { l ->
                    logChange(l, prev)?.let { c ->
                        Text(
                            when (c.sign) {
                                1 -> "Geçen sefere göre ${c.text}. İlerliyorsun!"
                                0 -> "Geçen seferle aynı."
                                else -> "Geçen sefere göre ${c.text}."
                            },
                            color = if (c.sign == 1) Up else Chalk,
                            fontFamily = Display,
                            fontSize = 20.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    nextWeight(l)?.let { UpBanner("Bütün setlerde üst sınıra ulaştın.", "Bir dahaki sefere ${fmt(it)} kg dene", onClick = null) }
                }
                val rated = sets.mapNotNull { it.rir }
                if (rated.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Zorluk hedefi ${ex.note}: ${rated.count { it in ex.rir }}/${rated.size} set tuttu." +
                            if (rated.any { it > ex.rir.last }) " Biraz daha zorlayabilirsin." else "",
                        fontSize = 14.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Düzeltmek için sete dokun.", color = Muted, fontSize = 13.sp)
            } else {
                Stepper("Kilo", "kg", kg, STEP, decimal = true) { kg = it }
                Spacer(Modifier.height(12.dp))
                Stepper("Yaptığın tekrar", "tekrar", reps, 1.0, decimal = false) { reps = it }
                Spacer(Modifier.height(12.dp))
                RirPicker(rir, index) { rir = it }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Antrenmandan çık?") },
            text = { Text("Kaydettiğin setler durur. Bugün tekrar başlatırsan kaldığın yerden devam edersin. Bitirmeden çıkarsan antrenman sayılmaz, serin artmaz.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onExit() }) { Text("Çık") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Devam et") } },
        )
    }
}

@Composable
private fun SkippedNote(text: String) {
    Text(
        text,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(Pixel)
            .background(CardBg)
            .border(3.dp, Down, Pixel)
            .padding(14.dp),
    )
}

/** Her hareket bir parça: dolu = setleri tamam, kızıl = yapılmadı, açık renk = şu anki. */
@Composable
private fun StepBar(workout: Workout, index: Int, step: Int, data: AppData, day: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(workout.exercises.size + 1) { i ->
            val e = workout.exercises.getOrNull(i)
            val full = e != null && (data.logFor(e.name, index, day)?.sets?.size ?: 0) >= e.sets
            val missed = data.isSkipped(e?.name ?: CARDIO, index, day)
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(Pixel)
                    .background(if (full) gem(index) else if (i == step) Chalk else if (missed) Down.copy(alpha = 0.6f) else Line)
            )
        }
    }
}

@Composable
private fun SetSlot(i: Int, rec: SetRec?, prev: SetRec?, active: Boolean, workout: Int, target: IntRange, modifier: Modifier, onClick: () -> Unit) {
    val shape = Pixel
    val ink = if (rec != null) onGem(workout) else Chalk
    Column(
        modifier
            .height(94.dp)
            .clip(shape)
            .background(if (rec != null) gem(workout) else CardBg)
            .border(3.dp, if (active) Chalk else if (rec != null) Color.Transparent else Line, shape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val rir = rec?.rir?.let { " · RIR ${rirText(it)}" + if (it in target) " ✓" else "" } ?: ""
        Text("Set ${i + 1}$rir", color = ink.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1)
        Text(rec?.text ?: "—", color = ink, fontFamily = Display, fontSize = 20.sp, maxLines = 1)
        if (rec != null) setChange(rec, prev)?.let {
            Text((if (it.sign > 0) "▲ " else "") + it.text, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** İsteğe bağlı: set bitince kaç tekrar daha çıkardı? Seçiliye dokununca seçim kalkar. */
@Composable
private fun RirPicker(value: Int, workout: Int, onChange: (Int) -> Unit) {
    Column {
        Text("Kaç tekrar daha yapabilirdin? (istersen)", color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) { i ->
                val on = value == i
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(Pixel)
                        .background(if (on) gem(workout) else CardBg)
                        .border(3.dp, if (on) Color.Transparent else Line, Pixel)
                        .clickable { onChange(if (on) -1 else i) }
                        .semantics { contentDescription = "${rirText(i)} tekrar daha" },
                    contentAlignment = Alignment.Center,
                ) { Text(rirText(i), color = if (on) onGem(workout) else Chalk, fontFamily = Display, fontSize = 20.sp) }
            }
        }
    }
}

/** up = false: kiloyu düşürme önerisi, altın renkli. */
@Composable
fun UpBanner(reason: String, action: String, up: Boolean = true, onClick: (() -> Unit)?) {
    val tone = if (up) Up else GEMS[2]
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Pixel)
            .background(if (up) Color(0xFF1F4038) else Color(0xFF3D3420))
            .border(3.dp, tone, Pixel)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (up) "▲" else "▼", color = tone, fontSize = 22.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(reason, fontSize = 13.sp, color = Chalk)
            Text(action, fontFamily = Display, fontSize = 20.sp, color = tone)
        }
        if (onClick != null) Text("Uygula", color = tone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

/** Ter içinde de basılabilen büyük − / + ve ortada elle yazılabilen sayı. */
@Composable
fun Stepper(label: String, unit: String, value: String, step: Double, decimal: Boolean, onChange: (String) -> Unit) {
    fun bump(d: Double) = onChange(fmt(((num(value) ?: 0.0) + d).coerceAtLeast(0.0)))
    Column {
        Text(label, color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(Pixel)
                .background(CardBg)
                .border(3.dp, Frame, Pixel)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton("−", "$label azalt") { bump(-step) }
            BasicTextField(
                value = value,
                onValueChange = { v ->
                    onChange(if (decimal) decimalOnly(v) else v.filter { it.isDigit() }.take(3))
                },
                singleLine = true,
                textStyle = TextStyle(color = Chalk, fontFamily = Display, fontSize = 38.sp, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Chalk),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = label },
                decorationBox = { field ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            if (value.isEmpty()) Text("0", color = Line, fontFamily = Display, fontSize = 38.sp)
                            field()
                        }
                        Text(unit, color = Muted, fontSize = 13.sp)
                    }
                },
            )
            StepButton("+", "$label artır") { bump(step) }
        }
    }
}

@Composable
private fun StepButton(text: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(68.dp)
            .bevel(Line)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, fontFamily = Display, fontSize = 32.sp, color = Chalk) }
}
