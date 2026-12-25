@file:OptIn(ExperimentalMaterial3Api::class)

package com.akema.kilotakip

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
fun HomeScreen(
    data: AppData,
    tabBar: @Composable () -> Unit,
    onStart: (Int) -> Unit,
    onOpen: (String) -> Unit,
    onCardio: (Cardio?) -> Unit,
    onImport: (AppData) -> Unit,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var importDialog by remember { mutableStateOf(false) }
    var cardioDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val done = data.thisWeek().map { it.workout }.toSet()
    val next = data.nextWorkout()
    // Sıradaki antrenman açık gelir; dokununca diğerleri açılır.
    var open by rememberSaveable(next) { mutableIntStateOf(next) }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Store.toJson(data).toByteArray()) }
            }.isSuccess
            Toast.makeText(context, if (ok) "Yedek kaydedildi" else "Yedek kaydedilemedi", Toast.LENGTH_SHORT).show()
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                Store.fromJson(context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
            }.onSuccess {
                onImport(it)
                Toast.makeText(context, "Yedek yüklendi", Toast.LENGTH_SHORT).show()
            }.onFailure { Toast.makeText(context, "Yedek okunamadı", Toast.LENGTH_SHORT).show() }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Antreman Takip", fontFamily = Display, fontSize = 24.sp) },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menü") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            @Composable
                            fun entry(text: String, action: () -> Unit) =
                                DropdownMenuItem(text = { Text(text) }, onClick = { menu = false; action() })
                            entry("Widget'ı ana ekrana ekle") {
                                if (!pinWidget(context)) {
                                    Toast.makeText(context, "Ana ekranda boş yere basılı tut → Widget'lar → Antreman Takip", Toast.LENGTH_LONG).show()
                                }
                            }
                            entry("Yedek dosyası kaydet") { saveFile.launch("antreman-yedek-${LocalDate.now()}.json") }
                            entry("Yedek dosyası aç") { openFile.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
                            entry("Yedek metni yapıştır") { importDialog = true }
                            entry("Verileri sıfırla") { confirmReset = true }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
            )
        },
        bottomBar = tabBar,
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding() + 4.dp,
                bottom = pad.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { WeekHero(data) }
            val last = weekStart(LocalDate.now()).minusWeeks(1)
            if (data.seenWeek != last.toString() && data.sessionsOf(last).isNotEmpty()) {
                item { LastWeekCard(data, last) { onImport(data.copy(seenWeek = last.toString())) } }
            }
            itemsIndexed(PROGRAM.chunked(2)) { row, pair ->
                SideBySide {
                    pair.forEachIndexed { k, w ->
                        val i = row * 2 + k
                        WorkoutTile(i, w, isNext = i == next, isDone = i in done, selected = open == i, Modifier.weight(1f).fillMaxHeight()) { open = if (open == i) -1 else i }
                    }
                }
            }
            if (open >= 0) item { WorkoutDetail(open, data, isDone = open in done, { onStart(open) }, onOpen) { cardioDialog = true } }
        }
    }

    if (importDialog) {
        ImportDialog(
            onDismiss = { importDialog = false },
            onImport = { onImport(it); importDialog = false },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Veriler sıfırlansın mı?") },
            text = { Text("Bütün setler, kilolar, antrenmanlar, ölçüler ve seri silinir. Geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = {
                    onImport(AppData(start = LocalDate.now().toString()))
                    confirmReset = false
                }) { Text("Sıfırla", color = Down) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Vazgeç") } },
        )
    }

    if (cardioDialog) {
        var speed by remember { mutableStateOf(data.cardio?.speed?.let(::fmt) ?: "") }
        var incline by remember { mutableStateOf(data.cardio?.incline?.let(::fmt) ?: "") }
        var minutes by remember { mutableStateOf(data.cardio?.minutes?.toString() ?: "") }
        AlertDialog(
            onDismissRequest = { cardioDialog = false },
            title = { Text("Kardiyo") },
            text = { CardioFields(speed, incline, minutes, { speed = it }, { incline = it }, { minutes = it }) },
            confirmButton = {
                TextButton(onClick = {
                    onCardio(cardioOf(speed, incline, minutes))
                    cardioDialog = false
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { cardioDialog = false }) { Text("Vazgeç") } },
        )
    }
}

/** Haftanın yolu ve seri: uygulamanın yüzü. */
@Composable
fun WeekHero(data: AppData) {
    val week = data.thisWeek()
    val streak = data.streak()
    val left = WEEKLY_TARGET - week.size
    val daysLeft = 8 - LocalDate.now().dayOfWeek.value
    PixelCard {
        Duel(week.size)
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Flame(streak)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("$streak antrenman", fontFamily = Display, fontSize = 19.sp, color = if (streak > 0) flameOf(streak).outer else Chalk)
                    Text(if (streak > 0) "seri" else "İlk antrenmanını bitir, serin başlasın", color = Muted, fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Bu hafta ${week.size}/$WEEKLY_TARGET", color = if (left <= 0) Up else Chalk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (left > 0) Text("$daysLeft gün var", color = Muted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Trail(week.map { it.workout }, Modifier.fillMaxWidth().height(46.dp))
        }
    }
}

/** Dört antrenman 2×2 durur; dokununca ayrıntısı altta açılır. */
@Composable
private fun WorkoutTile(index: Int, workout: Workout, isNext: Boolean, isDone: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    PixelCard(modifier, frame = if (selected) gem(index) else Frame) {
        Row(Modifier.fillMaxSize().clickable(onClick = onClick).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GemBadge(index, 32.dp, filled = isNext || isDone)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(workout.name, fontFamily = Display, fontSize = 14.sp, maxLines = 1)
                Text(workout.focus, color = Muted, fontSize = 12.sp, lineHeight = 15.sp)
                if (isDone) Text("✓ Yapıldı", color = Up, fontSize = 12.sp)
                if (isNext) Text("Sıradaki", color = Up, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Seçili antrenman: başlatma düğmesi ve iki sütun hareketler. */
@Composable
private fun WorkoutDetail(index: Int, data: AppData, isDone: Boolean, onStart: () -> Unit, onOpen: (String) -> Unit, onCardio: () -> Unit) {
    val cells: List<Exercise?> = PROGRAM[index].exercises + null // null = kardiyo
    PixelCard(frame = gem(index)) {
        PixelButton(if (isDone) "Tekrar yap" else "Başla", index, Modifier.fillMaxWidth().padding(8.dp).height(48.dp), onClick = onStart)
        cells.chunked(2).forEach { pair ->
            HorizontalDivider(color = Line)
            Row {
                pair.forEach { ex ->
                    if (ex == null) {
                        Cell(CARDIO, data.cardio?.text?.ifEmpty { null } ?: "—", Modifier.weight(1f), onCardio) {
                            if (data.missedLast(CARDIO)) Text("Son sefer yapmadın", color = Muted, fontSize = 12.sp)
                        }
                    } else {
                        Cell(ex.name, "${ex.sets}×${ex.reps} · ${ex.note}" + if (ex.superset) " · Süper set" else "", Modifier.weight(1f), { onOpen(ex.name) }) {
                            val last = if (data.missedLast(ex.name)) "yapmadın" else data.previousLog(ex.name, null)?.sets?.joinToString(" · ") { "${it.reps}" }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(data.weight(ex.name)?.let { "${fmt(it)} kg" } ?: "—", fontFamily = Display, fontSize = 16.sp)
                                if (last != null) Text("  $last", color = Muted, fontSize = 12.sp)
                            }
                            data.stall(ex.name)?.let { Text("▼ Takıldın: ${fmt(it)} kg dene", color = GEMS[2], fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            data.suggestion(ex.name)?.let { Text("▲ Kiloyu artır: ${fmt(it)} kg", color = Up, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Cell(title: String, label: String, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp)) {
        Text(title, fontSize = 14.sp, lineHeight = 17.sp)
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 15.sp)
        content()
    }
}
