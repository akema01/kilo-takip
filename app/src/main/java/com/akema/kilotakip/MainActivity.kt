@file:OptIn(ExperimentalMaterial3Api::class)

package com.akema.kilotakip

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxHeight
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    /** Widget'taki "başlat" düğmesine basıldı; App okuyup sıfırlar. */
    private val startRequested = mutableStateOf(false)
    private val trackRequested = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        if (savedInstanceState == null) read(intent)
        setContent {
            App(store, startRequested, trackRequested)
        }
    }

    /** Arka planda geçen gün değişimini ve bildirimden işaretlenen kreatini yakalar. */
    override fun onResume() {
        super.onResume()
        Store.changed.intValue++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    /** Widget'taki düğme antrenmanı başlatır, kreatin bildirimi Takip'i açar. */
    private fun read(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_START, false)) startRequested.value = true
        if (intent.getBooleanExtra(EXTRA_TRACK, false)) trackRequested.value = true
    }
}

@Composable
fun App(store: Store, startRequested: MutableState<Boolean>, trackRequested: MutableState<Boolean>) {
    val context = LocalContext.current
    var data by remember { mutableStateOf(store.load()) }
    var today by remember { mutableStateOf(LocalDate.now().toString()) }
    LaunchedEffect(Store.changed.intValue) {
        data = store.load()
        today = LocalDate.now().toString()
    }
    LaunchedEffect(data.creatineTime, data.streakTime, data.measureTime) { Reminder.schedule(context, data) }
    val update: (AppData) -> Unit = {
        data = it
        store.save(it)
        StreakWidget.refresh(context, it)
        Reminder.tidy(context, it)
    }
    var running by rememberSaveable { mutableIntStateOf(-1) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    // Gece yarısını geçen antrenman başladığı güne yazılır.
    var day by rememberSaveable { mutableStateOf("") }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // 0: yok, 1: antrenman bitti, 2: haftanın 4. antrenmanı bitti
    var celebrate by rememberSaveable { mutableIntStateOf(0) }

    // Bugün yarım kalan antrenman, setleri eksik ilk hareketten devam eder.
    fun start(i: Int) {
        val date = LocalDate.now().toString()
        val ex = PROGRAM[i].exercises
        val firstOpen = ex.indexOfFirst { (data.logFor(it.name, i, date)?.sets?.size ?: 0) < it.sets && !data.isSkipped(it.name, i, date) }
        val begun = ex.any { data.logFor(it.name, i, date) != null || data.isSkipped(it.name, i, date) }
        day = date
        step = if (!begun) 0 else if (firstOpen < 0) ex.size else firstOpen
        running = i
    }
    LaunchedEffect(startRequested.value) {
        if (startRequested.value) {
            startRequested.value = false
            if (running < 0) start(data.nextWorkout())
        }
    }

    LaunchedEffect(trackRequested.value) {
        if (trackRequested.value) {
            trackRequested.value = false
            detail = null
            tab = 1
        }
    }

    // Takip ile B ve D antrenmanları Han'ın kalesinde, kalanı Alaz'ın şehrinde geçer.
    World(castle = if (running >= 0) running % 2 == 1 else tab == 1) {
        CompositionLocalProvider(LocalContentColor provides Chalk) {
            when {
                running >= 0 -> WorkoutScreen(
                    index = running,
                    step = step,
                    day = day,
                    data = data,
                    onStep = { step = it },
                    onSets = { ex, sets -> update(data.logSets(ex, running, day, sets)) },
                    onSkip = { ex, skip -> update(data.setSkip(ex, running, day, skip)) },
                    onCardio = { update(data.copy(cardio = it)) },
                    onFinish = {
                        update(data.finish(running, day))
                        running = -1
                        celebrate = if (data.thisWeek().size == WEEKLY_TARGET) 2 else 1
                    },
                    onExit = { running = -1 },
                )
                detail != null -> {
                    BackHandler { detail = null }
                    DetailScreen(
                        exercise = detail!!,
                        data = data,
                        onBack = { detail = null },
                        onWeight = { ex, kg -> update(data.setWeight(ex, kg)) },
                        onDelete = { c -> update(data.copy(history = data.history - c)) },
                        onDeleteLog = { l -> update(data.copy(logs = data.logs - l)) },
                    )
                }
                tab == 1 -> TrackScreen(
                    data = data,
                    tabBar = { TabBar(tab) { tab = it } },
                    onBody = { w, b, h -> update(data.addBody(w, b, h)) },
                    today = today,
                    onChange = update,
                    onOpen = { detail = it },
                )
                else -> HomeScreen(
                    data = data,
                    tabBar = { TabBar(tab) { tab = it } },
                    onStart = ::start,
                    onOpen = { detail = it },
                    onCardio = { update(data.copy(cardio = it)) },
                    onImport = update,
                )
            }
        }

        if (celebrate > 0) {
            val week = data.thisWeek().map { it.workout }
            val weekly = celebrate == 2
            Celebration(
                week = week,
                weekly = weekly,
                title = if (weekly) "Hafta tamam" else "Antrenman tamam",
                subtitle = "Seri ${data.streak()} · Bu hafta ${week.size}/$WEEKLY_TARGET",
                onDone = { celebrate = 0 },
            )
        }
    }
}

@Composable
fun TabBar(tab: Int, onTab: (Int) -> Unit) {
    NavigationBar(containerColor = CardBg) {
        NavigationBarItem(
            selected = tab == 1,
            onClick = { onTab(1) },
            icon = { Sprite(R.drawable.ic_boss, 1.5.dp) },
            label = { Text("Takip") },
        )
        NavigationBarItem(
            selected = tab == 0,
            onClick = { onTab(0) },
            icon = { Sprite(R.drawable.ic_hero, 1.5.dp) },
            label = { Text("Antrenman") },
        )
    }
}

fun decimalOnly(v: String) = v.filter { it.isDigit() || it == ',' || it == '.' }.take(6)

fun cardioOf(speed: String, incline: String, minutes: String): Cardio? =
    Cardio(
        speed.replace(',', '.').toDoubleOrNull(),
        incline.replace(',', '.').toDoubleOrNull(),
        minutes.toIntOrNull(),
    ).takeIf { it.speed != null || it.incline != null || it.minutes != null }

@Composable
fun CardioFields(
    speed: String,
    incline: String,
    minutes: String,
    onSpeed: (String) -> Unit,
    onIncline: (String) -> Unit,
    onMinutes: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = speed,
            onValueChange = { onSpeed(decimalOnly(it)) },
            label = { Text("Hız") },
            suffix = { Text("km/s") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = incline,
            onValueChange = { onIncline(decimalOnly(it)) },
            label = { Text("Eğim") },
            suffix = { Text("%") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = minutes,
            onValueChange = { v -> onMinutes(v.filter { it.isDigit() }.take(3)) },
            label = { Text("Süre") },
            suffix = { Text("dk") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun DetailScreen(
    exercise: String,
    data: AppData,
    onBack: () -> Unit,
    onWeight: (String, Double) -> Unit,
    onDelete: (WeightChange) -> Unit,
    onDeleteLog: (SetLog) -> Unit,
) {
    val context = LocalContext.current
    val hist = data.historyOf(exercise)
    val logs = data.logsOf(exercise).asReversed()
    var logToDelete by remember { mutableStateOf<SetLog?>(null) }
    var toDelete by remember { mutableStateOf<WeightChange?>(null) }
    val rev = hist.asReversed()
    val current = hist.lastOrNull()?.kg
    var kg by remember(current) { mutableStateOf(current?.let(::fmt) ?: "") }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(exercise, fontFamily = Display, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
            )
        },
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding() + 4.dp,
                bottom = pad.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                PixelCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            current?.let { "Şu an: ${fmt(it)} kg" } ?: "Henüz kilo girilmedi",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        // Antrenmanı beklemeden kiloyu buradan değiştirebilmek için.
                        Stepper("Çalışma kilon", "kg", kg, STEP, decimal = true) { kg = it }
                        Button(
                            onClick = {
                                val v = kg.replace(',', '.').toDoubleOrNull()
                                if (v == null) {
                                    Toast.makeText(context, "Kilo geçersiz", Toast.LENGTH_SHORT).show()
                                } else {
                                    onWeight(exercise, v)
                                    Toast.makeText(context, "Kaydedildi", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = Pixel,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Kiloyu kaydet") }
                    }
                }
            }
            data.suggestion(exercise)?.let { up ->
                item { UpBanner("Bütün setlerde üst tekrar sınırına ulaştın.", "Kiloyu artır: ${fmt(up)} kg") { onWeight(exercise, up) } }
            }
            data.stall(exercise)?.let { down ->
                item { UpBanner("Son 3 antrenmanda ilerleme yok. Biraz düşür, yeniden çık.", "Kiloyu düşür: ${fmt(down)} kg", up = false) { onWeight(exercise, down) } }
            }
            data.bestSet(exercise)?.let { (best, date) ->
                item {
                    PixelCard {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("En iyi setin", color = Muted, fontSize = 13.sp)
                                Text(shortDate(date), color = Muted, fontSize = 13.sp)
                            }
                            Text("${fmt(best.kg)} kg × ${best.reps}", fontFamily = Display, fontSize = 26.sp, color = GEMS[2])
                        }
                    }
                }
            }
            if (hist.size >= 2) item { TimeChart("Kilo", hist.map { it.date to it.kg }, "kg", step = true) }
            if (logs.isNotEmpty()) item { SectionTitle("Setlerin") }
            itemsIndexed(logs, key = { _, l -> "log${l.id}" }) { idx, l ->
                PixelCard {
                    Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${shortDate(l.date)} · ${PROGRAM.getOrNull(l.workout)?.name ?: ""}", color = Muted, fontSize = 13.sp)
                            Text(l.text, fontFamily = Display, fontSize = 20.sp)
                            if (l.sets.any { it.rir != null }) Text("Kalan tekrar: " + l.sets.joinToString(" · ") { rirText(it.rir) }, color = Muted, fontSize = 13.sp)
                        }
                        ChangeBadge(logChange(l, logs.getOrNull(idx + 1)))
                        IconButton(onClick = { logToDelete = l }) {
                            Icon(Icons.Default.Delete, "Sil", tint = Muted, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            val missed = data.skipped.filter { it.exercise == exercise }.map { it.date }.distinct().sortedDescending()
            if (missed.isNotEmpty()) item {
                Text("Yapmadığın günler: ${missed.take(8).joinToString { shortDate(it) }}", color = Muted, fontSize = 13.sp)
            }
            if (hist.isNotEmpty()) item {
                Text("Kilo değişiklikleri", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp))
            }
            itemsIndexed(rev, key = { _, c -> c.id }) { idx, c ->
                PixelCard {
                    Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(longDate(c.date), color = Muted, fontSize = 13.sp)
                            Text("${fmt(c.kg)} kg", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                        ChangeBadge(change(c.kg, rev.getOrNull(idx + 1)?.kg))
                        IconButton(onClick = { toDelete = c }) {
                            Icon(Icons.Default.Delete, "Sil", tint = Muted, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    logToDelete?.let { l ->
        AlertDialog(
            onDismissRequest = { logToDelete = null },
            title = { Text("Setler silinsin mi?") },
            text = { Text("${longDate(l.date)}: ${l.text}") },
            confirmButton = { TextButton(onClick = { onDeleteLog(l); logToDelete = null }) { Text("Sil", color = Down) } },
            dismissButton = { TextButton(onClick = { logToDelete = null }) { Text("Vazgeç") } },
        )
    }

    toDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Kayıt silinsin mi?") },
            text = { Text("${longDate(c.date)}: ${fmt(c.kg)} kg") },
            confirmButton = { TextButton(onClick = { onDelete(c); toDelete = null }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Vazgeç") } },
        )
    }
}

/** Programdaki bütün hareketler, ilk geçtikleri sırayla ve tekrarsız. */
private val ALL_EXERCISES = PROGRAM.flatMap { w -> w.exercises.map { it.name } }.distinct()

@Composable
fun TrackScreen(
    data: AppData,
    tabBar: @Composable () -> Unit,
    onBody: (Double?, Double?, Double?) -> Unit,
    today: String,
    onChange: (AppData) -> Unit,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    var bodyDialog by remember { mutableStateOf(false) }
    var selected by rememberSaveable {
        mutableStateOf(ALL_EXERCISES.firstOrNull { data.historyOf(it).isNotEmpty() } ?: ALL_EXERCISES.first())
    }
    val streak = data.streak()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Takip", fontFamily = Display, fontSize = 24.sp) },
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
            item { TodayCard(data, today, onChange) }
            item {
                PixelCard {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Flame(streak, pixel = 2.5.dp)
                        Tally("Seri", "$streak", Modifier.weight(0.8f), if (streak > 0) flameOf(streak).outer else Chalk)
                        Tally("En uzun seri", "${data.bestStreak()}", Modifier.weight(1.1f))
                        Tally("Antrenman", "${data.sessions.size}", Modifier.weight(1f))
                        Tally("Tam hafta", "${data.fullWeeks()}", Modifier.weight(1f))
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Vücut", fontFamily = Display, fontSize = 18.sp)
                        Text("Hedef: ${fmt(data.height() ?: HEIGHT_CM)} cm boyunda, spor yapan biri", color = Muted, fontSize = 12.sp)
                    }
                    FilledTonalButton(onClick = { bodyDialog = true }, shape = Pixel, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Ölçü gir") }
                }
            }
            item {
                SideBySide {
                    BodyChart("Kilo", "kg", data.bodySeries { it.weight }, data.goalWeight(), atMost = false, Modifier.weight(1f).fillMaxHeight())
                    BodyChart("Bel", "cm", data.bodySeries { it.waist }, data.goalWaist(), atMost = true, Modifier.weight(1f).fillMaxHeight())
                }
            }
            item {
                SideBySide {
                    WeekCity(data, Modifier.weight(1f).fillMaxHeight())
                    MuscleCard(data, Modifier.weight(1f).fillMaxHeight())
                }
            }

            item { SectionTitle("Ağırlık grafiği") }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ALL_EXERCISES.forEach { name ->
                        FilterChip(selected = name == selected, onClick = { selected = name }, label = { Text(name) })
                    }
                }
            }
            item {
                val hist = data.historyOf(selected)
                if (hist.isEmpty()) {
                    Text("$selected için henüz kilo girilmedi", color = Muted, fontSize = 14.sp)
                } else {
                    TimeChart(selected, hist.map { it.date to it.kg }, "kg", step = true, note = "${fmt(hist.first().kg)} → ${fmt(hist.last().kg)} kg", height = 96.dp, onTitle = { onOpen(selected) })
                }
            }

            item { SectionTitle("Hatırlatmalar") }
            item { ReminderCard(data, onChange) }
        }
    }

    if (bodyDialog) {
        var weight by remember { mutableStateOf(data.bodyWeight()?.let(::fmt) ?: "") }
        var waist by remember { mutableStateOf(data.waist()?.let(::fmt) ?: "") }
        var height by remember { mutableStateOf(fmt(data.height() ?: HEIGHT_CM)) }
        AlertDialog(
            onDismissRequest = { bodyDialog = false },
            title = { Text("Ölçü gir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    UnitField("Kilo", "kg", weight) { weight = decimalOnly(it) }
                    UnitField("Bel çevresi", "cm", waist) { waist = decimalOnly(it) }
                    UnitField("Boy", "cm", height) { height = decimalOnly(it) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val w = weight.replace(',', '.').toDoubleOrNull()
                    val b = waist.replace(',', '.').toDoubleOrNull()
                    val h = height.replace(',', '.').toDoubleOrNull()
                    if (w == null && b == null && h == null) {
                        Toast.makeText(context, "En az bir ölçü gir", Toast.LENGTH_SHORT).show()
                    } else {
                        onBody(w, b, h)
                        bodyDialog = false
                        Toast.makeText(context, "Kaydedildi", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { bodyDialog = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontFamily = Display, fontSize = 18.sp, modifier = Modifier.padding(top = 4.dp))
}

@Composable
fun Tally(label: String, value: String, modifier: Modifier, color: Color = Color.Unspecified, size: TextUnit = 18.sp) {
    Column(modifier) {
        Text(value, fontFamily = Display, fontSize = size, color = color, maxLines = 1)
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 14.sp)
    }
}

@Composable
fun UnitField(label: String, unit: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        suffix = { Text(unit) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Vücut ölçüsü: şimdiki değer, hedefe kalan ve hedef çizgili küçük grafik. */
@Composable
private fun BodyChart(title: String, unit: String, points: List<Pair<String, Double>>, goal: Double, atMost: Boolean, modifier: Modifier) {
    val current = points.lastOrNull()?.second
    if (current == null) {
        PixelCard(modifier) {
            Column(Modifier.padding(10.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text("Hedef ${fmt(goal)} $unit. Ölçü girince grafik başlar.", color = Muted, fontSize = 13.sp)
            }
        }
    } else {
        TimeChart("$title · ${fmt(current)} $unit", points, unit, step = false, modifier, goal, goalNote(current, goal, unit, atMost), 84.dp, stacked = true)
    }
}

/**
 * Değerlerin zamana göre grafiği; yatay eksen gerçek tarihler, çizgi bugüne uzanır.
 * step: kaldırılan kilo gibi bir sonraki değişikliğe kadar sabit kalan değerler için basamaklı çizim.
 * goal: hedef kesikli çizgiyle çizilir, değerle arası hafifçe boyanır.
 * Grafiğe dokununca en yakın noktanın tarihi ve değeri başlıkta gösterilir.
 */
@Composable
fun TimeChart(
    title: String,
    points: List<Pair<String, Double>>,
    unit: String,
    step: Boolean,
    modifier: Modifier = Modifier,
    goal: Double? = null,
    note: String? = null,
    height: Dp = 150.dp,
    stacked: Boolean = false,
    onTitle: (() -> Unit)? = null,
) {
    val color = MaterialTheme.colorScheme.primary
    val first = LocalDate.parse(points.first().first)
    val days = ChronoUnit.DAYS.between(first, LocalDate.now()).coerceAtLeast(1).toFloat()
    val min = minOf(points.minOf { it.second }, goal ?: Double.MAX_VALUE)
    val max = maxOf(points.maxOf { it.second }, goal ?: -Double.MAX_VALUE)
    // Gün cinsinden konum, 0..1 arası; dokunma ve çizim aynı hesabı kullanır.
    val xs = remember(points) { points.map { ChronoUnit.DAYS.between(first, LocalDate.parse(it.first)) / days } }
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    PixelCard(modifier) {
        Column(Modifier.padding(10.dp)) {
            val heading = @Composable { m: Modifier ->
                Text(
                    title + if (onTitle != null) " ›" else "",
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = if (onTitle != null) m.clickable(onClick = onTitle) else m,
                )
            }
            val value = @Composable {
                val sel = selected?.let { points.getOrNull(it) }
                Text(
                    sel?.let { "${shortDate(it.first)}: ${fmt(it.second)} $unit" } ?: note ?: "${fmt(min)} – ${fmt(max)} $unit",
                    color = if (sel != null) color else Muted,
                    fontWeight = if (sel != null) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp,
                )
            }
            // Dar kutuda başlık ve değer alt alta.
            if (stacked) {
                heading(Modifier)
                value()
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                heading(Modifier.weight(1f))
                value()
            }
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .padding(top = 8.dp, bottom = 4.dp, start = 6.dp, end = 6.dp)
                    .pointerInput(points) {
                        detectTapGestures { tap ->
                            val fx = tap.x / size.width
                            selected = xs.indices.minByOrNull { abs(xs[it] - fx) * 10_000 - it * 0.0001f }
                        }
                    }
            ) {
                val range = (max - min).takeIf { it > 0 } ?: 1.0
                fun x(date: String) = ChronoUnit.DAYS.between(first, LocalDate.parse(date)) / days * size.width
                fun y(v: Double) = size.height - ((v - min) / range * size.height * 0.85 + size.height * 0.075).toFloat()
                fun dot(c: Color, r: Float, cx: Float, cy: Float) = drawRect(c, Offset(cx - r, cy - r), Size(r * 2, r * 2))
                selected?.let { i ->
                    val sx = xs[i] * size.width
                    drawLine(color.copy(alpha = 0.5f), Offset(sx, 0f), Offset(sx, size.height), 1.5.dp.toPx())
                }
                if (goal == null) listOf(min, max).forEach {
                    drawLine(Muted.copy(alpha = 0.2f), Offset(0f, y(it)), Offset(size.width, y(it)), 1.dp.toPx())
                }
                val path = Path()
                points.forEachIndexed { i, (d, v) ->
                    if (i == 0) path.moveTo(x(d), y(v))
                    else {
                        if (step) path.lineTo(x(d), y(points[i - 1].second))
                        path.lineTo(x(d), y(v))
                    }
                }
                path.lineTo(size.width, y(points.last().second))
                if (goal != null) {
                    val gap = Path().apply {
                        addPath(path)
                        lineTo(size.width, y(goal))
                        lineTo(0f, y(goal))
                        close()
                    }
                    drawPath(gap, color.copy(alpha = 0.12f))
                    val dash = 6.dp.toPx()
                    drawLine(GEMS[2], Offset(0f, y(goal)), Offset(size.width, y(goal)), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
                }
                drawPath(path, color, style = Stroke(width = 2.5.dp.toPx()))
                points.forEachIndexed { i, (d, v) ->
                    if (i == selected) {
                        dot(Color.White, 7.dp.toPx(), x(d), y(v))
                        dot(color, 5.dp.toPx(), x(d), y(v))
                    } else {
                        dot(color, 4.dp.toPx(), x(d), y(v))
                    }
                }
            }
            Row {
                Text(shortDate(points.first().first), color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("Bugün", color = Muted, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            }
            if (goal != null) Text("- - hedef ${fmt(goal)} $unit", color = Chalk, fontSize = 12.sp)
        }
    }
}

@Composable
fun ChangeBadge(c: Change?) {
    if (c == null) return
    val color = when (c.sign) {
        1 -> Up
        -1 -> Down
        else -> Muted
    }
    val arrow = when (c.sign) {
        1 -> "▲ "
        -1 -> "▼ "
        else -> ""
    }
    Surface(color = color.copy(alpha = 0.15f), shape = Pixel) {
        Text(
            arrow + c.text,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun ImportDialog(onDismiss: () -> Unit, onImport: (AppData) -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yedek yükle") },
        text = {
            Column {
                Text("Paylaştığın yedek metnini yapıştır. Mevcut kayıtların yerini alır.", color = Muted, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = text, onValueChange = { text = it }, maxLines = 6, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { Store.fromJson(text.trim()) }
                    .onSuccess {
                        onImport(it)
                        Toast.makeText(context, "Yedek yüklendi", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(context, "Yedek okunamadı", Toast.LENGTH_SHORT).show() }
            }) { Text("Yükle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

private val TR = Locale("tr")
fun shortDate(d: String) = LocalDate.parse(d).format(DateTimeFormatter.ofPattern("d MMM", TR))
fun longDate(d: String) = LocalDate.parse(d).format(DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", TR))
