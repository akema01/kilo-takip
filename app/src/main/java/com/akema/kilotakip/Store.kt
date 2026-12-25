package com.akema.kilotakip

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Bir hareketin kilosunun değiştiği an. Güncel kilo = hareketin son değişikliği. */
data class WeightChange(val id: Long, val exercise: String, val date: String, val kg: Double)

/** Bitirilmiş bir antrenman. */
data class Session(val id: Long, val workout: Int, val date: String)

/** Sık yenen bir şey ve proteini (g). */
data class Food(val name: String, val grams: Int)

/** Yapılan tek bir set. rir: set bittiğinde daha yapılabilecek tekrar (3 = 3 ya da fazlası); girilmediyse null. */
data class SetRec(val kg: Double, val reps: Int, val rir: Int? = null) {
    val text: String get() = "${fmt(kg)}×$reps"
}

/** Bir hareketin bir antrenmanda yapılan setleri. */
data class SetLog(val id: Long, val exercise: String, val workout: Int, val date: String, val sets: List<SetRec>) {
    val text: String get() = sets.joinToString("  ·  ") { it.text }
}

data class Change(val text: String, val sign: Int)

/** Her antrenmanın sonundaki kardiyo; kilo gibi kayıtlı kalır, değişince güncellenir. */
data class Cardio(val speed: Double?, val incline: Double?, val minutes: Int?) {
    val text: String
        get() = listOfNotNull(
            speed?.let { "${fmt(it)} km/s" },
            incline?.let { "%${fmt(it)} eğim" },
            minutes?.let { "$it dk" },
        ).joinToString(" · ")
}

/** Antrenmanda "Yapmadım" denen hareket (ya da [CARDIO]). */
data class Skip(val exercise: String, val workout: Int, val date: String)

/** Vücut ölçüsü kaydı; boş bırakılan alan null kalır, güncel değer her alanın son dolu kaydıdır. */
data class BodyEntry(val id: Long, val date: String, val weight: Double?, val waist: Double?, val height: Double?)

fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

data class AppData(
    val history: List<WeightChange> = emptyList(),
    val sessions: List<Session> = emptyList(),
    val cardio: Cardio? = null,
    val body: List<BodyEntry> = emptyList(),
    /** Uygulamanın ilk açıldığı gün; kaç haftadır kullanıldığı buradan sayılır. */
    val start: String? = null,
    val logs: List<SetLog> = emptyList(),
    /** Gün → yenen protein (g). */
    val protein: Map<String, Int> = emptyMap(),
    /** Elle verilen günlük hedef; null ise kilodan hesaplanır. */
    val proteinGoal: Int? = null,
    /** Kreatin içilen günler. */
    val creatine: Set<String> = emptySet(),
    /** Günlük hatırlatma saati (SS:dd); null = kapalı. */
    val creatineTime: String? = null,
    val skipped: Set<Skip> = emptySet(),
    val foods: List<Food> = emptyList(),
    val streakTime: String? = null,
    val measureTime: String? = null,
    /** 1 = Pazartesi. */
    val measureDay: Int = 1,
    /** Özeti görülüp kapatılan son haftanın Pazartesi'si. */
    val seenWeek: String? = null,
) {
    /** Boya göre ulaşılması gereken kilo ve bel; boy değişince kendiliğinden değişir. */
    fun goalWeight(): Double = ((height() ?: HEIGHT_CM) / 100).let { IDEAL_BMI * it * it }.roundToInt().toDouble()
    fun goalWaist(): Double = ((height() ?: HEIGHT_CM) * IDEAL_WAIST_RATIO).roundToInt().toDouble()

    fun setSkip(exercise: String, workout: Int, date: String, skip: Boolean): AppData =
        Skip(exercise, workout, date).let { copy(skipped = if (skip) skipped + it else skipped - it) }

    fun isSkipped(exercise: String, workout: Int, date: String): Boolean = Skip(exercise, workout, date) in skipped

    /** Hareket en son sırası geldiğinde yapılmadı mı? */
    fun missedLast(exercise: String): Boolean {
        if (exercise == CARDIO) return sessions.maxByOrNull { it.id }?.let { isSkipped(CARDIO, it.workout, it.date) } ?: false
        val last = skipped.filter { it.exercise == exercise }.maxOfOrNull { it.date } ?: return false
        return last > (logsOf(exercise).lastOrNull()?.date ?: "")
    }

    /** Hedefi tutan hafta sayısı. */
    fun fullWeeks(today: LocalDate = LocalDate.now()): Int = weeks(today).count { it.second >= WEEKLY_TARGET }

    /** Hedef girilmediyse vücut ağırlığının kilosu başına 2 g, en yakın 5'e yuvarlanır. */
    fun proteinTarget(): Int = proteinGoal ?: ((bodyWeight() ?: 75.0) * 2 / 5).roundToInt().coerceAtLeast(1) * 5

    fun setProtein(date: String, grams: Int): AppData =
        copy(protein = if (grams > 0) protein + (date to grams) else protein - date)

    fun setCreatine(date: String, taken: Boolean): AppData =
        copy(creatine = if (taken) creatine + date else creatine - date)

    fun logsOf(exercise: String): List<SetLog> =
        logs.filter { it.exercise == exercise }.sortedWith(compareBy({ it.date }, { it.id }))

    fun logFor(exercise: String, workout: Int, date: String): SetLog? =
        logs.firstOrNull { it.exercise == exercise && it.workout == workout && it.date == date }

    /** Aynı antrenmanın aynı günkü kaydını günceller; boş liste kaydı siler. En ağır set hareketin güncel kilosu olur. */
    fun logSets(exercise: String, workout: Int, date: String, sets: List<SetRec>): AppData {
        val old = logFor(exercise, workout, date)
        val rest = if (old == null) logs else logs - old
        if (sets.isEmpty()) return copy(logs = rest)
        val log = SetLog(old?.id ?: System.currentTimeMillis(), exercise, workout, date, sets)
        return copy(logs = rest + log).setSkip(exercise, workout, date, false).setWeight(exercise, sets.maxOf { it.kg })
    }

    /** Verilen kayıttan önceki son kayıt; kayıt yoksa en sonuncu. */
    fun previousLog(exercise: String, current: SetLog?): SetLog? {
        val l = logsOf(exercise)
        return if (current == null) l.lastOrNull() else l.getOrNull(l.indexOfFirst { it.id == current.id } - 1)
    }

    /** En ağır set (eşitse en çok tekrar) ve tarihi. */
    fun bestSet(exercise: String): Pair<SetRec, String>? =
        logsOf(exercise).flatMap { l -> l.sets.map { it to l.date } }
            .maxWithOrNull(compareBy({ it.first.kg }, { it.first.reps }))

    /** Son antrenmanda kiloyu artırmaya hak kazanıldıysa yeni kilo; kilo zaten artırıldıysa null. */
    fun suggestion(exercise: String): Double? {
        val next = logsOf(exercise).lastOrNull()?.let(::nextWeight) ?: return null
        return next.takeIf { (weight(exercise) ?: 0.0) < next - 0.001 }
    }

    /** Rotasyonda sıradaki antrenman; bu hafta yapılanlar atlanır. */
    fun nextWorkout(today: LocalDate = LocalDate.now()): Int {
        val last = sessions.maxByOrNull { it.id }?.workout ?: -1
        val order = PROGRAM.indices.map { (last + 1 + it).mod(PROGRAM.size) }
        val done = thisWeek(today).map { it.workout }.toSet()
        return order.firstOrNull { it !in done } ?: order.first()
    }

    fun bestStreak(today: LocalDate = LocalDate.now()): Int {
        var best = 0
        var n = 0
        weeks(today).asReversed().forEach { (_, count) ->
            n += count
            best = maxOf(best, n)
            if (count < WEEKLY_TARGET) n = 0
        }
        return best
    }

    private fun bodySorted() = body.sortedWith(compareBy({ it.date }, { it.id }))

    fun bodyWeight() = bodySorted().lastOrNull { it.weight != null }?.weight
    fun waist() = bodySorted().lastOrNull { it.waist != null }?.waist
    fun height() = bodySorted().lastOrNull { it.height != null }?.height

    fun bodySeries(pick: (BodyEntry) -> Double?): List<Pair<String, Double>> =
        bodySorted().mapNotNull { e -> pick(e)?.let { e.date to it } }

    /** Aynı gün tekrar girilirse o günün kaydı güncellenir. Boy metre yazıldıysa (1.72) santime çevrilir. */
    fun addBody(weight: Double?, waist: Double?, height: Double?): AppData {
        val today = LocalDate.now().toString()
        val cm = height?.let { if (it < 3) it * 100 else it }
        return copy(body = body.filterNot { it.date == today } + BodyEntry(System.currentTimeMillis(), today, weight, waist, cm))
    }

    fun firstDay(): LocalDate =
        (listOfNotNull(start) + sessions.map { it.date } + history.map { it.date }).minOrNull()
            ?.let { LocalDate.parse(it) } ?: LocalDate.now()

    /** İlk haftadan bu haftaya kadar her hafta (Pazartesi başlangıcı) ve tamamlanan antrenman sayısı, yeniden eskiye. */
    fun weeks(today: LocalDate = LocalDate.now()): List<Pair<LocalDate, Int>> {
        val perWeek = sessions.groupingBy { weekStart(LocalDate.parse(it.date)) }.eachCount()
        val current = weekStart(today)
        return generateSequence(weekStart(firstDay())) { it.plusWeeks(1) }
            .takeWhile { !it.isAfter(current) }
            .map { it to (perWeek[it] ?: 0) }
            .toList()
            .asReversed()
    }

    /** Biten her antrenman seriyi bir artırır. Hedefi tutmadan biten bir hafta seriyi sıfırlar; içinde bulunulan hafta sıfırlamaz. */
    fun streak(today: LocalDate = LocalDate.now()): Int {
        val w = weeks(today).map { it.second }
        return (w.firstOrNull() ?: 0) + w.drop(1).takeWhile { it >= WEEKLY_TARGET }.sum()
    }

    fun historyOf(exercise: String): List<WeightChange> =
        history.filter { it.exercise == exercise }.sortedWith(compareBy({ it.date }, { it.id }))

    fun weight(exercise: String): Double? = historyOf(exercise).lastOrNull()?.kg

    /** Kilo aynıysa hiçbir şey değişmez; aynı gün içinde tekrar değişirse o günün kaydı düzeltilir. */
    fun setWeight(exercise: String, kg: Double): AppData {
        val h = historyOf(exercise)
        val last = h.lastOrNull()
        if (last != null && same(last.kg, kg)) return this
        val today = LocalDate.now().toString()
        var rest = history
        if (last != null && last.date == today) {
            rest = history - last
            val prev = h.getOrNull(h.size - 2)
            if (prev != null && same(prev.kg, kg)) return copy(history = rest)
        }
        return copy(history = rest + WeightChange(System.currentTimeMillis(), exercise, today, kg))
    }

    fun finish(workout: Int, date: String = LocalDate.now().toString()): AppData =
        copy(sessions = sessions + Session(System.currentTimeMillis(), workout, date))

    /** Bu haftanın (Pazartesi'den itibaren) antrenmanları. */
    fun thisWeek(today: LocalDate = LocalDate.now()): List<Session> = sessionsOf(weekStart(today))

    fun sessionsOf(week: LocalDate): List<Session> =
        sessions.filter { weekStart(LocalDate.parse(it.date)) == week }.sortedBy { it.id }
}

private fun same(a: Double, b: Double) = abs(a - b) < 0.001

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("data", Context.MODE_PRIVATE)

    // "logs" ilk sürümün verisi; varsa bir kereliğine yeni yapıya çevrilir.
    fun load(): AppData {
        val d = (prefs.getString("data", null) ?: prefs.getString("logs", null))
            ?.let { runCatching { fromJson(it) }.getOrNull() } ?: AppData()
        if (d.start != null) return d
        return d.copy(start = d.firstDay().toString()).also { save(it) }
    }

    fun save(data: AppData) {
        prefs.edit().putString("data", toJson(data)).apply()
    }

    companion object {
        /** Kayıt ekranın dışından (bildirimden) değişince artar; açık ekran veriyi yeniden okur. */
        val changed = mutableIntStateOf(0)

        fun toJson(d: AppData): String = JSONObject()
            .put("v", 3)
            .put("logs", JSONArray().apply {
                d.logs.forEach { l ->
                    put(
                        JSONObject().put("id", l.id).put("ex", l.exercise).put("w", l.workout).put("date", l.date)
                            .put("sets", JSONArray().apply {
                                l.sets.forEach { put(JSONObject().put("kg", it.kg).put("r", it.reps).putOpt("z", it.rir)) }
                            })
                    )
                }
            })
            .put("history", JSONArray().apply {
                d.history.forEach {
                    put(JSONObject().put("id", it.id).put("ex", it.exercise).put("date", it.date).put("kg", it.kg))
                }
            })
            .put("sessions", JSONArray().apply {
                d.sessions.forEach { put(JSONObject().put("id", it.id).put("w", it.workout).put("date", it.date)) }
            })
            .apply {
                d.cardio?.let { c ->
                    put("cardio", JSONObject().apply {
                        c.speed?.let { put("s", it) }
                        c.incline?.let { put("i", it) }
                        c.minutes?.let { put("m", it) }
                    })
                }
                d.start?.let { put("start", it) }
                put("protein", JSONObject().apply { d.protein.forEach { (day, g) -> put(day, g) } })
                d.proteinGoal?.let { put("pg", it) }
                put("creatine", JSONArray(d.creatine.sorted()))
                d.creatineTime?.let { put("ct", it) }
                put("foods", JSONArray().apply { d.foods.forEach { put(JSONObject().put("n", it.name).put("g", it.grams)) } })
                putOpt("st", d.streakTime)
                putOpt("mt", d.measureTime)
                put("md", d.measureDay)
                putOpt("sw", d.seenWeek)
                put("skip", JSONArray().apply {
                    d.skipped.forEach { put(JSONObject().put("ex", it.exercise).put("w", it.workout).put("date", it.date)) }
                })
                put("body", JSONArray().apply {
                    d.body.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("date", b.date)
                            b.weight?.let { put("w", it) }
                            b.waist?.let { put("bel", it) }
                            b.height?.let { put("boy", it) }
                        })
                    }
                })
            }
            .toString()

        fun fromJson(s: String): AppData {
            if (s.trimStart().startsWith("[")) return fromV1(JSONArray(s))
            val o = JSONObject(s)
            val h = o.getJSONArray("history")
            val ss = o.getJSONArray("sessions")
            return AppData(
                history = (0 until h.length()).map { i ->
                    val e = h.getJSONObject(i)
                    WeightChange(e.getLong("id"), e.getString("ex"), e.getString("date"), e.getDouble("kg"))
                },
                sessions = (0 until ss.length()).map { i ->
                    val e = ss.getJSONObject(i)
                    Session(e.getLong("id"), e.getInt("w"), e.getString("date"))
                },
                cardio = o.optJSONObject("cardio")?.let { c ->
                    Cardio(
                        if (c.has("s")) c.getDouble("s") else null,
                        if (c.has("i")) c.getDouble("i") else null,
                        if (c.has("m")) c.getInt("m") else null,
                    )
                },
                body = o.optJSONArray("body")?.let { b ->
                    (0 until b.length()).map { i ->
                        val e = b.getJSONObject(i)
                        fun d(k: String) = if (e.has(k)) e.getDouble(k) else null
                        BodyEntry(e.getLong("id"), e.getString("date"), d("w"), d("bel"), d("boy"))
                    }
                } ?: emptyList(),
                start = o.optString("start").ifEmpty { null },
                logs = o.optJSONArray("logs")?.let { a ->
                    (0 until a.length()).map { i ->
                        val e = a.getJSONObject(i)
                        val sets = e.getJSONArray("sets")
                        SetLog(
                            e.getLong("id"), e.getString("ex"), e.getInt("w"), e.getString("date"),
                            (0 until sets.length()).map { j ->
                                sets.getJSONObject(j).let { SetRec(it.getDouble("kg"), it.getInt("r"), if (it.has("z")) it.getInt("z") else null) }
                            },
                        )
                    }
                } ?: emptyList(),
                protein = o.optJSONObject("protein")?.let { p -> p.keys().asSequence().associateWith { p.getInt(it) } } ?: emptyMap(),
                proteinGoal = if (o.has("pg")) o.getInt("pg") else null,
                creatine = o.optJSONArray("creatine")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
                creatineTime = o.optString("ct").ifEmpty { null },
                foods = o.optJSONArray("foods")?.let { a ->
                    (0 until a.length()).map { a.getJSONObject(it) }.map { Food(it.getString("n"), it.getInt("g")) }
                } ?: emptyList(),
                streakTime = o.optString("st").ifEmpty { null },
                measureTime = o.optString("mt").ifEmpty { null },
                measureDay = o.optInt("md", 1).coerceIn(1, 7),
                seenWeek = o.optString("sw").ifEmpty { null },
                skipped = o.optJSONArray("skip")?.let { a ->
                    (0 until a.length()).map { a.getJSONObject(it) }.map { Skip(it.getString("ex"), it.getInt("w"), it.getString("date")) }.toSet()
                } ?: emptySet(),
            )
        }

        /** İlk sürüm her sete kilo+tekrar tutuyordu; her kaydın en ağır seti kilo geçmişine dönüşür. */
        private fun fromV1(a: JSONArray): AppData {
            data class Old(val id: Long, val ex: String, val date: String, val kg: Double)
            val olds = (0 until a.length()).mapNotNull { i ->
                val o = a.getJSONObject(i)
                val sets = o.getJSONArray("sets")
                val best = (0 until sets.length()).maxOfOrNull { sets.getJSONObject(it).getDouble("kg") }
                    ?: return@mapNotNull null
                Old(o.getLong("id"), o.getString("ex"), o.getString("date"), best)
            }
            val history = olds.groupBy { it.ex }.flatMap { (_, list) ->
                var prev: Double? = null
                list.sortedWith(compareBy({ it.date }, { it.id })).mapNotNull { e ->
                    if (prev != null && same(prev!!, e.kg)) null
                    else WeightChange(e.id, e.ex, e.date, e.kg).also { prev = e.kg }
                }
            }
            return AppData(history = history)
        }
    }
}

/** Programdaki bütün setler aynı kiloyla ve üst tekrar sınırında yapıldıysa bir sonraki kilo. */
fun nextWeight(log: SetLog): Double? {
    val plan = PROGRAM.getOrNull(log.workout)?.exercises?.firstOrNull { it.name == log.exercise } ?: return null
    val kg = log.sets.maxOf { it.kg }
    val ready = log.sets.size >= plan.sets && log.sets.all { same(it.kg, kg) && it.reps >= plan.repHigh }
    return if (ready) kg + STEP else null
}

/** Tek setin önceki antrenmandaki aynı sete göre farkı: önce kilo, kilo aynıysa tekrar. */
fun setChange(cur: SetRec, prev: SetRec?): Change? = when {
    prev == null -> null
    !same(cur.kg, prev.kg) -> change(cur.kg, prev.kg)
    else -> repChange(cur.reps - prev.reps)
}

/** İki antrenmanın farkı; kilo aynıysa iki kayıtta da olan setlerin toplam tekrarına bakılır. */
fun logChange(cur: SetLog, prev: SetLog?): Change? {
    if (prev == null) return null
    val a = cur.sets.maxOf { it.kg }
    val b = prev.sets.maxOf { it.kg }
    if (!same(a, b)) return change(a, b)
    val n = minOf(cur.sets.size, prev.sets.size)
    return repChange(cur.sets.take(n).sumOf { it.reps } - prev.sets.take(n).sumOf { it.reps })
}

private fun repChange(d: Int): Change =
    if (d == 0) Change("aynı", 0) else Change((if (d > 0) "+" else "−") + "${abs(d)} tekrar", if (d > 0) 1 else -1)

fun fmt(d: Double): String =
    String.format(Locale.US, "%.2f", d).trimEnd('0').trimEnd('.')

fun change(cur: Double, prev: Double?): Change? {
    if (prev == null) return null
    val dk = cur - prev
    if (abs(dk) < 0.001) return Change("aynı", 0)
    return Change((if (dk > 0) "+" else "−") + fmt(abs(dk)) + " kg", if (dk > 0) 1 else -1)
}
