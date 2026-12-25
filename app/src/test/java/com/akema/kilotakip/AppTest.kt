package com.akema.kilotakip

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.TextView
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.test.espresso.IdlingPolicies
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/** Uygulamayı uçtan uca çalıştırır; ekran görüntüleri app/build/shots altına yazılır. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class AppTest {
    @get:Rule val rule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val today = LocalDate.now()
    private val monday = weekStart(today)
    private val press = PROGRAM[0].exercises[0].name

    private var open: ActivityScenario<MainActivity>? = null

    @Before fun setUp() = IdlingPolicies.setMasterPolicyTimeout(10, TimeUnit.SECONDS)

    /** Açık kalan ekran sonraki sınamayı etkilemesin. */
    @After fun tearDown() { open?.close() }

    private fun shot(name: String) = rule.onRoot().captureRoboImage("build/shots/$name.png")

    /** Beş dolu hafta ve bu hafta biten A, B; sıradaki C. */
    private fun seed(): AppData {
        val sessions = (5L downTo 1L).flatMap { w ->
            List(4) { Session(100 - w * 10 + it, it, monday.minusWeeks(w).plusDays(it.toLong()).toString()) }
        } + List(3) { Session(20L + it, it, monday.minusWeeks(6).toString()) } + List(2) { Session(10L + it, it, monday.minusWeeks(8).toString()) } + Session(200, 0, monday.toString()) + Session(201, 1, monday.toString())
        val last = monday.minusWeeks(1).toString()
        return AppData(sessions = sessions, start = monday.minusWeeks(8).toString(), cardio = Cardio(5.5, 10.0, 20), seenWeek = monday.minusWeeks(1).toString())
            .copy(body = listOf(75.0 to 87.0, 74.6 to 86.0, 74.8 to 85.5, 74.0 to 84.5).mapIndexed { i, (kg, cm) -> BodyEntry(i + 1L, today.minusDays(56L - i * 14).toString(), kg, cm, null) })
            .addBody(73.5, 84.0, 172.0)
            .copy(
                history = listOf(
                    WeightChange(1, press, monday.minusWeeks(4).toString(), 57.5),
                    WeightChange(2, press, last, 60.0),
                    WeightChange(3, "Shoulder Press Machine", last, 40.0),
                    WeightChange(4, "Lateral Raise", last, 10.0),
                ),
                logs = listOf(
                    SetLog(9, press, 0, monday.minusWeeks(2).toString(), listOf(SetRec(60.0, 5), SetRec(60.0, 5))),
                    SetLog(10, press, 0, last, listOf(SetRec(60.0, 6), SetRec(60.0, 5))),
                    SetLog(11, "Shoulder Press Machine", 2, last, listOf(SetRec(40.0, 8), SetRec(40.0, 8))),
                    SetLog(12, "Lateral Raise", 2, last, listOf(SetRec(10.0, 9), SetRec(10.0, 8), SetRec(10.0, 8))),
                ),
            )
    }

    private fun launch(data: AppData, start: Boolean = false): ActivityScenario<MainActivity> {
        Store(context).save(data)
        return ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java).putExtra(EXTRA_START, start)).also { open = it }
    }

    private fun saved() = Store(context).load()

    @Test fun `bos uygulama acilir`() {
        launch(AppData())
        rule.onNodeWithText("0 antrenman").assertIsDisplayed()
        shot("01-bos")
    }

    @Test fun `antrenman set set kaydedilir ve seri artar`() {
        launch(seed())
        shot("02-ana")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Başla"))
        rule.onNodeWithText("Başla").performClick()

        val shoulder = "Shoulder Press Machine"
        rule.onNodeWithText("2 set × 6-8 tekrar").assertIsDisplayed()
        shot("03-oneri")
        rule.onNodeWithText("Kiloyu artır: 42.5 kg").performClick()
        rule.onNodeWithText("Isınma: 22.5×8 · 32.5×4").assertIsDisplayed()
        rule.onNodeWithContentDescription("Yaptığın tekrar azalt").performClick()
        rule.onNodeWithContentDescription("1 tekrar daha").performScrollTo().performClick()
        rule.onNodeWithText("Set 1 tamam").performClick()
        assertEquals(listOf(SetRec(42.5, 7, 1)), saved().logFor(shoulder, 2, today.toString())!!.sets)
        shot("04-set1")
        rule.onNodeWithText("Set 2 tamam").performClick()
        rule.onNodeWithText("Geçen sefere göre +2.5 kg. İlerliyorsun!").assertIsDisplayed()

        // Kaydedilmiş seti düzeltmek.
        rule.onNodeWithText("Set 1 · RIR 1 ✓").performClick()
        rule.onNodeWithContentDescription("Yaptığın tekrar artır").performClick()
        rule.onNodeWithText("Set 1 tamam").performClick()
        assertEquals(listOf(SetRec(42.5, 8, 1), SetRec(42.5, 8)), saved().logFor(shoulder, 2, today.toString())!!.sets)
        rule.onNodeWithText("Bir dahaki sefere 45 kg dene").assertIsDisplayed()
        shot("05-tamam")

        // Aynı kiloda fazladan tekrar görünür.
        rule.onNodeWithText("Sonraki hareket").performClick()
        rule.onNodeWithText("Önerilen").assertIsDisplayed()
        rule.onNodeWithContentDescription("Yaptığın tekrar artır").performClick()
        rule.onNodeWithText("Set 1 tamam").performClick()
        rule.onNodeWithText("▲ +1 tekrar").assertIsDisplayed()
        shot("06-tekrar")

        // Yarıda çıkınca setler durur, antrenman sayılmaz; tekrar başlayınca eksik hareketten sürer.
        rule.onNodeWithContentDescription("Çık").performClick()
        rule.onNodeWithText("Çık").performClick()
        assertEquals(2, saved().thisWeek().size)
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Başla"))
        rule.onNodeWithText("Başla").performClick()
        rule.onNodeWithText("Hareket 2/7").assertIsDisplayed()

        // Bir seti olan hareket "Geç"ilir, hiç yapılmayanlar işaretlenir.
        rule.onNodeWithText("Geç").performClick()
        shot("15-yapmadim")
        repeat(5) { rule.onNodeWithText("Yapmadım").performClick() }
        assertEquals(PROGRAM[2].exercises.drop(2).map { Skip(it.name, 2, today.toString()) }.toSet(), saved().skipped)
        rule.onNodeWithText("Geri").performClick()
        rule.onNodeWithText("Bu hareketi yapmadın. Yaptıysan setini kaydet, işaret kalkar.").assertIsDisplayed()
        shot("16-yapilmadi")
        rule.onNodeWithText("Geç").performClick()
        rule.onNodeWithText("Son adım").assertIsDisplayed()
        shot("07-kardiyo")
        rule.onNodeWithText("Yapmadım").performClick()
        rule.onNodeWithText("Bugün kardiyo yapmadın.").assertIsDisplayed()
        shot("17-kardiyo-yok")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Antrenmanı bitir").performClick()
        rule.mainClock.advanceTimeBy(900)
        shot("08-kutlama")
        assertEquals(3, saved().thisWeek().size)
        assertEquals(23, saved().streak())
        rule.mainClock.autoAdvance = true
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Sıradaki"))
        rule.onNodeWithText("Sıradaki").assertIsDisplayed()
        assertEquals(true, saved().missedLast(CARDIO))
    }

    @Test fun `gecen haftanin ozeti kapatilir ve takilma uyarisi gorunur`() {
        val fly = "Chest Fly Machine"
        val stuck = (4 downTo 1).map { SetLog(50L - it, fly, 2, monday.minusWeeks(it.toLong()).toString(), listOf(SetRec(45.0, 6), SetRec(45.0, 6))) }
        launch(seed().let { it.copy(logs = it.logs + stuck, seenWeek = null) })
        rule.onNodeWithText("Geçen hafta").assertIsDisplayed()
        rule.onNodeWithText("Tamam").performClick()
        rule.onNodeWithText("Geçen hafta").assertDoesNotExist()
        assertEquals(monday.minusWeeks(1).toString(), saved().seenWeek)
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("▼ Takıldın: 40 kg dene"))
        shot("20-takilma")
        rule.onNodeWithText("▼ Takıldın: 40 kg dene").performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText("Kiloyu düşür: 40 kg").assertIsDisplayed()
        shot("21-takilma-detay")
        rule.onNodeWithText("Uygula").performClick()
        assertEquals(40.0, saved().weight(fly)!!, 0.0)
        rule.onNodeWithText("Kiloyu düşür: 40 kg").assertDoesNotExist()
    }

    @Test fun `protein kisayolu kas gruplari ve hatirlatmalar`() {
        launch(seed().copy(foods = listOf(Food("Tavuk", 45)), streakTime = "12:00"))
        rule.onNodeWithText("Takip").performClick()
        rule.onNodeWithText("Tavuk 45 g").performClick()
        assertEquals(45, saved().protein[today.toString()])
        shot("22-kisayol")
        val list = rule.onAllNodes(hasScrollToNodeAction())[0]
        list.performScrollToIndex(4)
        shot("23-kas")
        list.performScrollToNode(hasText("Ölçü"))
        shot("24-hatirlatma")
        rule.onNodeWithText("Ölçü").performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText("Cmt").performClick()
        rule.onNodeWithText("Vazgeç").performClick()
        rule.onNodeWithText("Seri").performSemanticsAction(SemanticsActions.OnClick)
        rule.onNodeWithText("Kapat").performClick()
        assertEquals(null, saved().streakTime)
    }

    /** Yazı kutulu pencereler Robolectric'te durulmuyor; formun kendisi ekrana konup sınanır. */
    @Test fun `protein kisayolu eklenir ve silinir`() {
        val foods = mutableStateOf(listOf(Food("Tavuk", 45)))
        launch(seed()).onActivity { it.setContent { World(castle = true) { FoodEditor(foods.value) { f -> foods.value = f } } } }
        rule.onNodeWithText("Adı").performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("Shake")) }
        rule.onNodeWithText("Protein").performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("25")) }
        rule.onNodeWithText("Ekle").performClick()
        assertEquals(listOf(Food("Tavuk", 45), Food("Shake", 25)), foods.value)
        rule.onNodeWithContentDescription("Tavuk sil").performClick()
        assertEquals(listOf(Food("Shake", 25)), foods.value)
        shot("25-kisayol-form")
    }

    /** Sayfaların tamamı tek görüntüde; ne kadar kaydırıldığı buradan görülür. */
    @Test @Config(qualifiers = "w411dp-h1700dp-xhdpi") fun `tam sayfa goruntuleri`() {
        launch(seed().copy(foods = listOf(Food("Tavuk", 45)), seenWeek = null))
        shot("30-ana-tam")
        rule.onNodeWithText("Takip").performClick()
        shot("31-takip-tam")
    }

    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi") fun `dar telefonda tam sayfa`() {
        launch(seed().copy(foods = listOf(Food("Tavuk", 45)), creatineTime = "10:00"))
        shot("32-ana-dar")
        rule.onNodeWithText("Takip").performClick()
        shot("33-takip-dar")
        rule.onNodeWithContentDescription("Protein seçenekleri").performClick()
        rule.onNodeWithText("Hedefi değiştir").assertExists()
        rule.onNodeWithText("Bugünü düzelt").assertExists()
        rule.onNodeWithText("Kısayollar").assertExists()
    }

    @Test fun `dorduncu antrenman taci kazandirir`() {
        launch(seed().finish(2).finish(3))
        rule.onNodeWithText("Bu hafta 4/4").assertIsDisplayed()
        shot("18-tac")
    }

    @Test fun `hareket sayfasi ve takip`() {
        launch(seed())
        rule.onNode(hasScrollToNodeAction()).performScrollToIndex(1)
        rule.onNodeWithText("Antrenman A").performClick()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(press))
        rule.onAllNodesWithText(press)[0].performClick()
        rule.onNodeWithText("60 kg × 6").assertIsDisplayed()
        shot("09-hareket")
        rule.onNodeWithContentDescription("Geri").performClick()
        rule.onNodeWithText("Takip").performClick()
        rule.onNodeWithText("En uzun seri").assertIsDisplayed()
        shot("10-takip")
        rule.onNodeWithText("Hedef: 172 cm boyunda, spor yapan biri").assertIsDisplayed()
        rule.onNodeWithText("2.5 kg vermelisin").assertIsDisplayed()
        rule.onNodeWithText("3 cm incelmelisin").assertIsDisplayed()
        shot("19-hedef")
        rule.onAllNodes(hasScrollToNodeAction())[0].performScrollToIndex(4)
        rule.onNodeWithText("2/4").assertIsDisplayed()
        shot("11-sehir")
        val old = "${shortDate(monday.minusWeeks(6).toString())} haftası, 3/4 antrenman"
        rule.onAllNodes(hasScrollToNodeAction())[1].performScrollToNode(hasContentDescription(old))
        rule.onNodeWithContentDescription(old).performClick()
        rule.onNodeWithText("3/4").assertIsDisplayed()
    }

    @Test fun `protein ve kreatin gunluk islenir`() {
        launch(seed())
        rule.onNodeWithText("0 / 145 g").assertDoesNotExist()
        rule.onNodeWithText("Takip").performClick()
        rule.onNodeWithText("0 / 145 g").assertIsDisplayed()
        rule.onNodeWithText("+40").performClick()
        rule.onNodeWithText("+25").performClick()
        rule.onNodeWithText("65 / 145 g").assertIsDisplayed()
        rule.onNodeWithText("İçtim").performClick()
        rule.onNodeWithText("✓ İçildi").assertIsDisplayed()
        assertEquals(65, saved().protein[today.toString()])
        assertEquals(setOf(today.toString()), saved().creatine)
        shot("14-bugun")
    }

    @Test fun `kreatin bildirimi gelir ve ictim deyince ekran da guncellenir`() {
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        launch(seed().copy(creatineTime = "10:00"))
        rule.onNodeWithText("Takip").performClick()
        rule.onNodeWithText("Hatırlatma 10:00").assertExists()
        val alarms = shadowOf(context.getSystemService(android.app.AlarmManager::class.java))
        assertEquals(1, alarms.scheduledAlarms.size)
        val shown = shadowOf(context.getSystemService(android.app.NotificationManager::class.java))
        val receiver = ReminderReceiver()
        receiver.onReceive(context, Intent(Remind.CREATINE.fire))
        assertEquals(1, shown.size())
        val action = shown.allNotifications[0].actions[0]
        assertEquals("İçtim", action.title.toString())
        rule.runOnUiThread { receiver.onReceive(context, shadowOf(action.actionIntent).savedIntent) }
        assertEquals(0, shown.size())
        rule.onNodeWithText("✓ İçildi").assertExists()
        // İçildiyse o gün bir daha gelmez, alarm yarın için kurulu kalır.
        receiver.onReceive(context, Intent(Remind.CREATINE.fire))
        assertEquals(0, shown.size())
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun `widgettan baslat siradaki antrenmani acar`() {
        launch(seed(), start = true)
        rule.onNodeWithText("Hareket 1/7").assertIsDisplayed()
        rule.onNodeWithText("Shoulder Press Machine").assertIsDisplayed()
    }

    @Test fun `widget cizilir ve veri degisince guncellenir`() {
        Store(context).save(seed())
        val manager = AppWidgetManager.getInstance(context)
        val shadow = shadowOf(manager)
        val id = shadow.createWidget(StreakWidget::class.java, R.layout.widget_wide)
        StreakWidget().onUpdate(context, manager, intArrayOf(id))
        fun text(v: Int) = shadow.getViewFor(id).findViewById<TextView>(v).text.toString()
        fun label(v: Int) = shadow.getViewFor(id).findViewById<View>(v).contentDescription.toString()
        assertEquals("22", label(R.id.w_streak))
        assertEquals("Bu hafta 2/4", text(R.id.w_week))
        assertEquals("C başlat", label(R.id.w_start))
        save(shadow.getViewFor(id), 340, 150, "12-widget")

        StreakWidget.refresh(context, seed().finish(2).finish(3))
        assertEquals("24", label(R.id.w_streak))
        assertEquals("Bu hafta 4/4", text(R.id.w_week))
        save(shadow.getViewFor(id), 340, 150, "13-widget-dolu")
    }

    private fun save(v: View, wDp: Int, hDp: Int, name: String) {
        val d = context.resources.displayMetrics.density
        val w = (wDp * d).toInt()
        val h = (hDp * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File("build/shots").mkdirs()
        File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
