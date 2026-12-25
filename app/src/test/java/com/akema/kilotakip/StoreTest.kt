package com.akema.kilotakip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class StoreTest {
    private val press = "Plate Loaded Chest Press" // A: 2 set × 5-6
    private val monday = LocalDate.of(2026, 12, 21)

    private fun log(vararg sets: Pair<Double, Int>, workout: Int = 0, ex: String = press, id: Long = 1, date: String = "2026-12-21") =
        SetLog(id, ex, workout, date, sets.map { SetRec(it.first, it.second) })

    private fun sessions(weekStart: LocalDate, n: Int, idBase: Long) =
        List(n) { Session(idBase + it, it % 4, weekStart.plusDays(it.toLong()).toString()) }

    @Test fun `ust sinirda tum setler kiloyu artirir`() {
        assertEquals(62.5, nextWeight(log(60.0 to 6, 60.0 to 6))!!, 0.0)
        assertEquals(62.5, nextWeight(log(60.0 to 7, 60.0 to 6))!!, 0.0)
    }

    @Test fun `eksik tekrar eksik set ya da farkli kilo artirmaz`() {
        assertNull(nextWeight(log(60.0 to 6, 60.0 to 5)))
        assertNull(nextWeight(log(60.0 to 6)))
        assertNull(nextWeight(log(60.0 to 6, 55.0 to 6)))
    }

    @Test fun `set sayisi hareketin yapildigi antrenmandan alinir`() {
        val fly = "Chest Fly Machine" // A'da 1, C'de 2 set
        assertEquals(42.5, nextWeight(log(40.0 to 8, ex = fly, workout = 0))!!, 0.0)
        assertNull(nextWeight(log(40.0 to 8, ex = fly, workout = 2)))
    }

    @Test fun `kilo artirilinca oneri kalkar`() {
        val d = AppData().logSets(press, 0, "2026-12-21", listOf(SetRec(60.0, 6), SetRec(60.0, 6)))
        assertEquals(62.5, d.suggestion(press)!!, 0.0)
        assertNull(d.setWeight(press, 62.5).suggestion(press))
    }

    @Test fun `ayni gun ayni antrenman tek kayit olur ve kiloyu gunceller`() {
        val d = AppData()
            .logSets(press, 0, "2026-12-21", listOf(SetRec(60.0, 5)))
            .logSets(press, 0, "2026-12-21", listOf(SetRec(60.0, 5), SetRec(55.0, 6)))
        assertEquals(1, d.logs.size)
        assertEquals(2, d.logs.first().sets.size)
        assertEquals(60.0, d.weight(press)!!, 0.0)
    }

    @Test fun `ayni kiloda fazla tekrar ilerleme sayilir`() {
        assertEquals(Change("+1 tekrar", 1), logChange(log(60.0 to 6, 60.0 to 5), log(60.0 to 5, 60.0 to 5)))
        assertEquals(Change("−1 tekrar", -1), setChange(SetRec(60.0, 5), SetRec(60.0, 6)))
        assertEquals(Change("+2.5 kg", 1), setChange(SetRec(62.5, 4), SetRec(60.0, 6)))
        assertEquals(Change("aynı", 0), logChange(log(60.0 to 5), log(60.0 to 5, 60.0 to 5)))
    }

    @Test fun `onceki kayit ve en iyi set`() {
        val a = log(60.0 to 6, id = 1, date = "2026-12-14")
        val b = log(62.5 to 4, 62.5 to 5, id = 2)
        val d = AppData(logs = listOf(b, a))
        assertEquals(a, d.previousLog(press, b))
        assertNull(d.previousLog(press, a))
        assertEquals(b, d.previousLog(press, null))
        assertEquals(SetRec(62.5, 5) to "2026-12-21", d.bestSet(press))
    }

    @Test fun `seri 90 gunu asar bu hafta bozmaz eksik hafta bozar`() {
        val start = monday.minusWeeks(30)
        val full = (0 until 30).flatMap { sessions(start.plusWeeks(it.toLong()), 4, it * 10L) }
        val d = AppData(sessions = full, start = start.toString())
        assertEquals(120, d.streak(monday))
        assertEquals(124, d.copy(sessions = full + sessions(monday, 4, 900)).streak(monday.plusDays(4)))
        // Seri haftanın bitmesini beklemez; her antrenmanda artar.
        assertEquals(1, AppData().finish(0, monday.toString()).streak(monday))
        assertEquals(121, d.finish(0, monday.toString()).streak(monday))
        val gap = d.copy(sessions = full.filterNot { it.id == 200L })
        assertEquals(36, gap.streak(monday))
        assertEquals(83, gap.bestStreak(monday))
    }

    @Test fun `siradaki antrenman`() {
        assertEquals(0, AppData().nextWorkout(monday))
        val d = AppData(sessions = listOf(Session(1, 0, monday.toString()), Session(2, 2, monday.toString())))
        assertEquals(3, d.nextWorkout(monday))
        assertEquals(1, d.copy(sessions = d.sessions + Session(3, 3, monday.toString())).nextWorkout(monday))
        assertEquals(3, d.nextWorkout(monday.plusWeeks(1)))
    }

    @Test fun `eski surum verisi kaybolmadan acilir`() {
        val v2 = """{"v":2,"history":[{"id":5,"ex":"$press","date":"2026-10-20","kg":57.5}],
            "sessions":[{"id":6,"w":1,"date":"2026-10-21"}],"cardio":{"s":5.5,"m":20},"start":"2026-10-19",
            "gw":70,"gb":79,"body":[{"id":7,"date":"2026-10-20","w":69,"bel":84.5}]}"""
        val d = Store.fromJson(v2)
        assertEquals(57.5, d.weight(press)!!, 0.0)
        assertEquals(1, d.sessions.size)
        assertEquals(69.0, d.bodyWeight()!!, 0.0)
        assertEquals(20, d.cardio!!.minutes)
        assertEquals(emptyList<SetLog>(), d.logs)
        // Eski elle girilmiş hedeflerin yerini boya göre hesap alır.
        assertEquals(71.0, d.goalWeight(), 0.0)
        val full = d.logSets(press, 0, "2026-12-21", listOf(SetRec(57.5, 6), SetRec(57.5, 5)))
        assertEquals(full, Store.fromJson(Store.toJson(full)))
    }

    @Test fun `protein ve kreatin`() {
        val d = AppData()
        assertEquals(150, d.proteinTarget())
        assertEquals(145, d.addBody(73.5, null, null).proteinTarget())
        val day = monday.toString()
        val e = d.setProtein(day, 40).setProtein("2026-01-01", 10).setProtein("2026-01-01", 0).setCreatine(day, true)
            .copy(proteinGoal = 160, creatineTime = "09:30")
        assertEquals(mapOf(day to 40), e.protein)
        assertEquals(160, e.proteinTarget())
        assertEquals(e, Store.fromJson(Store.toJson(e)))
        assertEquals(emptySet<String>(), e.setCreatine(day, false).creatine)
    }

    @Test fun `hedefler boydan hesaplanir`() {
        val d = AppData().addBody(65.0, 84.0, 1.70)
        assertEquals(170.0, d.height()!!, 0.001)
        assertEquals(69.0, d.goalWeight(), 0.0)
        assertEquals(80.0, d.goalWaist(), 0.0)
        assertEquals(78.0, d.addBody(65.0, 84.0, 180.0).goalWeight(), 0.0)
        assertEquals("4 kg almalısın", goalNote(65.0, 69.0, "kg", false))
        assertEquals("Hedefe ulaştın", goalNote(68.0, 69.0, "kg", false))
        // Hedefi aşmak kiloda ulaşmak sayılmaz, belde sayılır.
        assertEquals("4 kg vermelisin", goalNote(73.0, 69.0, "kg", false))
        assertEquals("Hedefe ulaştın", goalNote(78.0, 80.0, "cm", true))
        assertEquals("4 cm incelmelisin", goalNote(84.0, 80.0, "cm", true))
    }

    @Test fun `yapilmayan hareket kaydedilir set girilince kalkar`() {
        val day = monday.toString()
        val d = AppData(logs = listOf(log(60.0 to 6, date = "2026-12-14"))).setSkip(press, 0, day, true).setSkip(CARDIO, 0, day, true)
        assertEquals(d, Store.fromJson(Store.toJson(d)))
        assertEquals(true, d.missedLast(press))
        assertEquals(false, d.missedLast(CARDIO))
        assertEquals(true, d.finish(0, day).missedLast(CARDIO))
        val done = d.logSets(press, 0, day, listOf(SetRec(60.0, 6)))
        assertEquals(false, done.missedLast(press))
        assertEquals(setOf(Skip(CARDIO, 0, day)), done.skipped)
    }

    @Test fun `hedefi tutan haftalar sayilir`() {
        val d = AppData(sessions = sessions(monday.minusWeeks(2), 4, 0) + sessions(monday.minusWeeks(1), 3, 10) + sessions(monday, 4, 20))
        assertEquals(2, d.fullWeeks(monday.plusDays(4)))
    }

    @Test fun `isinma ve zorluk hedefi`() {
        assertEquals(listOf(SetRec(30.0, 8), SetRec(45.0, 4)), warmup(60.0))
        assertEquals(emptyList<SetRec>(), warmup(10.0))
        assertEquals(listOf(1..1, 0..0, 0..1), listOf("RIR1", "Failure", "RIR1-Failure").map { Exercise("x", 1, "5-6", it).rir })
        val d = AppData().logSets(press, 0, "2026-12-21", listOf(SetRec(60.0, 6, 1), SetRec(60.0, 5)))
        assertEquals(d, Store.fromJson(Store.toJson(d)))
    }

    @Test fun `uc antrenman ilerleme yoksa kilo dusurulur`() {
        fun data(vararg s: Pair<Double, Int>) = AppData(logs = s.mapIndexed { i, (kg, r) -> log(kg to r, kg to r, id = i + 1L, date = monday.plusDays(i * 7L).toString()) })
        assertEquals(55.0, data(60.0 to 5, 60.0 to 5, 60.0 to 4, 60.0 to 5).stall(press)!!, 0.0)
        assertEquals(7.5, data(10.0 to 5, 10.0 to 5, 10.0 to 5, 10.0 to 5).stall(press)!!, 0.0)
        assertNull(data(60.0 to 5, 60.0 to 5, 60.0 to 5).stall(press))
        assertNull(data(60.0 to 4, 60.0 to 5, 60.0 to 5, 60.0 to 5).stall(press))
        assertNull(data(57.5 to 6, 60.0 to 5, 60.0 to 5, 60.0 to 5).stall(press))
        // Düşürünce uyarı kalkar; hepsi üst sınırdaysa artırma önerisi geçerlidir.
        assertNull(data(60.0 to 5, 60.0 to 5, 60.0 to 5, 60.0 to 5).setWeight(press, 55.0).stall(press))
        assertNull(data(60.0 to 6, 60.0 to 6, 60.0 to 6, 60.0 to 6).stall(press))
    }

    @Test fun `haftalik ozet ve kas gruplari`() {
        val prev = monday.minusWeeks(1)
        val d = AppData(
            sessions = sessions(monday, 3, 1),
            body = listOf(BodyEntry(1, prev.toString(), 74.0, 85.0, null), BodyEntry(2, monday.plusDays(2).toString(), 73.5, null, null)),
            logs = listOf(log(60.0 to 5, id = 1, date = prev.toString()), log(60.0 to 6, 60.0 to 5, id = 2)),
            proteinGoal = 100,
            protein = mapOf(monday.toString() to 100, monday.plusDays(1).toString() to 99, prev.toString() to 150),
        )
        assertEquals(WeekSummary(3, 1, 1, -0.5, null), d.summary(monday))
        assertEquals(WeekSummary(0, 0, 1, null, null), d.summary(prev))
        assertEquals(MuscleSets("Göğüs", 2, 9), d.muscles(monday)[0])
        val all = PROGRAM.flatMap { it.exercises }.map { it.name }.distinct()
        assertEquals(all.sorted(), MUSCLES.flatMap { it.second }.sorted())
    }

    @Test fun `seri ve olcu hatirlatmasi yalniz gerekince`() {
        val full = sessions(monday.minusWeeks(1), 4, 1)
        val d = AppData(sessions = full + sessions(monday, 2, 10), streakTime = "12:00", measureTime = "09:00", measureDay = 6)
        assertNull(streakRisk(d, monday.plusDays(4)))
        assertEquals(2, streakRisk(d, monday.plusDays(5)))
        assertNull(streakRisk(d, monday.plusDays(6)))
        // Bugün yapıldıysa bugün değil yarın hatırlatır.
        val done = d.finish(2, monday.plusDays(5).toString())
        assertNull(streakRisk(done, monday.plusDays(5)))
        assertEquals(1, streakRisk(done, monday.plusDays(6)))
        assertNull(streakRisk(AppData(), monday.plusDays(3)))
        val sat = monday.plusDays(5)
        assertEquals("Ölçü günü", Remind.MEASURE.message(d, sat)!!.first)
        assertNull(Remind.MEASURE.message(d, sat.plusDays(1)))
        assertNull(Remind.MEASURE.message(d.copy(body = listOf(BodyEntry(1, sat.toString(), 70.0, null, null))), sat))
        val e = d.copy(foods = listOf(Food("Tavuk", 45)), seenWeek = "2026-12-14")
        assertEquals(e, Store.fromJson(Store.toJson(e)))
    }

    @Test fun `hatirlatma saati gectiyse yarina kurulur`() {
        val at = LocalTime.of(10, 0)
        assertEquals(monday.atTime(10, 0), nextReminder(monday.atTime(9, 59), at))
        assertEquals(monday.plusDays(1).atTime(10, 0), nextReminder(monday.atTime(10, 0), at))
    }
}
