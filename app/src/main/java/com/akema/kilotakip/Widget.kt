package com.akema.kilotakip

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb

const val EXTRA_START = "start"
const val EXTRA_TRACK = "track"

/** Ana ekran widget'ı: seri alevi, haftanın kristalleri ve sıradaki antrenmanı başlatma düğmesi. */
class StreakWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val data = Store(context).load()
        ids.forEach { manager.updateAppWidget(it, views(context, data, manager.getAppWidgetOptions(it))) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        manager.updateAppWidget(id, views(context, Store(context).load(), options))

    companion object {
        fun refresh(context: Context, data: AppData) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, StreakWidget::class.java)).forEach {
                manager.updateAppWidget(it, views(context, data, manager.getAppWidgetOptions(it)))
            }
        }

        private fun open(context: Context, start: Boolean): PendingIntent = PendingIntent.getActivity(
            context,
            if (start) 1 else 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_START, start),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun bitmap(w: Int, h: Int, draw: (Canvas) -> Unit): Bitmap =
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

        private fun sprite(context: Context, c: Canvas, id: Int, x: Int, y: Int, s: Int) {
            val b = BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
            c.drawBitmap(b, null, Rect(x * s, y * s, (x + b.width) * s, (y + b.height) * s), Paint())
        }

        /** Launcher'lar widget'ta uygulamanın yazı tipini yüklemez; piksel yazı resim olarak gönderilir. */
        private fun label(context: Context, text: String, color: Int): Bitmap {
            val p = Paint().apply {
                typeface = context.resources.getFont(R.font.piksel)
                textSize = 60f
                this.color = color
            }
            return bitmap(p.measureText(text).toInt().coerceAtLeast(1), 66) { it.drawText(text, 0f, 54f, p) }
        }

        /** Haftanın kristalleri; geniş widget'ta bir yanında Alaz, öbür yanında Zümrüt Han durur. */
        private fun trail(context: Context, week: List<Int>, small: Boolean): Bitmap =
            if (small) bitmap(480, 120) { drawTrail(it, 480f, 120f, week) }
            else bitmap(750, 150) {
                sprite(context, it, if (week.size < WEEKLY_TARGET) R.drawable.hero else R.drawable.hero_crown, 0, 2, 5)
                sprite(context, it, if (week.size < WEEKLY_TARGET) R.drawable.boss else R.drawable.boss_down, 124, 2, 5)
                it.translate(160f, 15f)
                drawTrail(it, 450f, 120f, week)
            }

        private fun views(context: Context, data: AppData, options: Bundle): RemoteViews {
            val small = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300) < 220
            val v = RemoteViews(context.packageName, if (small) R.layout.widget_small else R.layout.widget_wide)
            val week = data.thisWeek()
            val streak = data.streak()
            val next = data.nextWorkout()
            v.setImageViewBitmap(R.id.w_flame, bitmap(144, 180) { sprite(context, it, flameOf(streak).frames[0], 0, 0, 12) })
            v.setImageViewBitmap(R.id.w_streak, label(context, "$streak", Chalk.toArgb()))
            v.setContentDescription(R.id.w_streak, "$streak")
            v.setImageViewBitmap(R.id.w_bar, trail(context, week.map { s -> s.workout }, small))
            v.setContentDescription(R.id.w_bar, "Bu hafta ${week.size}/$WEEKLY_TARGET antrenman")
            v.setOnClickPendingIntent(R.id.w_root, open(context, false))
            if (!small) {
                v.setTextViewText(R.id.w_week, "Bu hafta ${week.size}/$WEEKLY_TARGET")
                v.setTextViewText(R.id.w_next, PROGRAM[next].focus)
                val start = "${PROGRAM[next].letter} başlat"
                v.setImageViewBitmap(R.id.w_start, label(context, start, onGem(next).toArgb()))
                v.setContentDescription(R.id.w_start, start)
                v.setInt(R.id.w_start, "setBackgroundResource", START_BG[next])
                v.setOnClickPendingIntent(R.id.w_start, open(context, true))
            }
            return v
        }

        private val START_BG = listOf(R.drawable.w_btn_a, R.drawable.w_btn_b, R.drawable.w_btn_c, R.drawable.w_btn_d)
    }
}

/** Launcher destekliyorsa "ana ekrana ekle" penceresini açar. */
fun pinWidget(context: Context): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    return manager.isRequestPinAppWidgetSupported &&
        manager.requestPinAppWidget(ComponentName(context, StreakWidget::class.java), null, null)
}
