package com.akema.kilotakip

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Hatırlatmanın bir sonraki çalma anı. */
fun nextReminder(now: LocalDateTime, time: LocalTime): LocalDateTime {
    val today = now.toLocalDate().atTime(time)
    return if (today.isAfter(now)) today else today.plusDays(1)
}

/** Seri için kalan her gün antrenman gerekiyorsa kalan antrenman sayısı; değilse null. Bugün yapıldıysa sıra yarında. */
fun streakRisk(data: AppData, today: LocalDate): Int? {
    val week = data.thisWeek(today)
    val left = WEEKLY_TARGET - week.size
    val days = 8 - today.dayOfWeek.value
    return left.takeIf { it > 0 && it == days && data.streak(today) > 0 && week.none { s -> s.date == today.toString() } }
}

enum class Remind(val title: String) {
    CREATINE("Kreatin hatırlatması"),
    STREAK("Seri hatırlatması"),
    MEASURE("Ölçü hatırlatması");

    val fire get() = "com.akema.kilotakip.FIRE_$name"

    fun time(d: AppData): String? = when (this) {
        CREATINE -> d.creatineTime
        STREAK -> d.streakTime
        MEASURE -> d.measureTime
    }

    /** Bugün hatırlatmaya gerek varsa bildirimin başlığı ve metni. */
    fun message(d: AppData, today: LocalDate): Pair<String, String>? = when (this) {
        CREATINE -> if (today.toString() in d.creatine) null else "Kreatin zamanı" to "Bugünkü kreatinini içtin mi?"
        STREAK -> streakRisk(d, today)?.let { "$it antrenman kaldı, $it gün var" to "${d.streak(today)} antrenmanlık serin için bugün antrenman yap." }
        MEASURE -> if (today.dayOfWeek.value != d.measureDay || d.body.any { it.date == today.toString() }) null
        else "Ölçü günü" to "Kilonu ve bel çevreni gir."
    }
}

/** Günlük alarmlar. Kesin alarm izni istemez; telefon uykudaysa birkaç dakika gecikebilir. */
object Reminder {
    const val TAKEN = "com.akema.kilotakip.CREATINE_TAKEN"

    private fun broadcast(context: Context, action: String, day: String? = null): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java).setAction(action).putExtra("day", day),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Saati olmayan hatırlatmanın alarmını kaldırır. */
    fun schedule(context: Context, data: AppData) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        Remind.entries.forEach { kind ->
            val pending = broadcast(context, kind.fire)
            val at = kind.time(data)?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            if (at == null) {
                alarms.cancel(pending)
            } else {
                val millis = nextReminder(LocalDateTime.now(), at).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
            }
        }
        tidy(context, data)
    }

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /** Gereği kalmayan (yapılan ya da kapatılan) hatırlatmaların bildirimlerini kaldırır. */
    fun tidy(context: Context, data: AppData) {
        val manager = context.getSystemService(NotificationManager::class.java)
        Remind.entries.forEach { if (it.time(data) == null || it.message(data, LocalDate.now()) == null) manager.cancel(it.ordinal + 1) }
    }

    fun show(context: Context, kind: Remind, data: AppData) {
        val today = LocalDate.now()
        if (kind.time(data) == null || !allowed(context)) return
        val (title, text) = kind.message(data, today) ?: return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(kind.name, kind.title, NotificationManager.IMPORTANCE_DEFAULT))
        // Seri hatırlatması antrenman ekranını, diğerleri Takip'i açar.
        val open = PendingIntent.getActivity(
            context,
            2 + kind.ordinal,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_TRACK, kind != Remind.STREAK).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(context, kind.name)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFF2FBF7A.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
        if (kind == Remind.CREATINE) n.addAction(Notification.Action.Builder(null, "İçtim", broadcast(context, TAKEN, today.toString())).build())
        manager.notify(kind.ordinal + 1, n.build())
    }
}

/** Alarmları ve bildirimdeki "İçtim"i karşılar; yeniden başlatma, güncelleme ve saat değişikliğinden sonra alarmları yeniden kurar. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        var data = store.load()
        if (intent.action == Reminder.TAKEN) {
            data = data.setCreatine(intent.getStringExtra("day") ?: LocalDate.now().toString(), true)
            store.save(data)
            Store.changed.intValue++
        }
        Remind.entries.firstOrNull { it.fire == intent.action }?.let { Reminder.show(context, it, data) }
        Reminder.schedule(context, data)
    }
}

/** Gerekirse bildirim izni isteyip saat seçtiren işlevi verir. */
@Composable
fun reminderPicker(current: String?, default: LocalTime, onTime: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    fun pick() {
        val at = current?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: default
        TimePickerDialog(context, { _, h, m -> onTime(LocalTime.of(h, m).toString()) }, at.hour, at.minute, true).show()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) pick() else Toast.makeText(context, "Hatırlatma için telefon ayarlarından bildirim izni ver", Toast.LENGTH_LONG).show()
    }
    return { if (Build.VERSION.SDK_INT >= 33 && !Reminder.allowed(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else pick() }
}
