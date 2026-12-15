package com.holyrosary.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar
import java.util.Date

/** The daily "Time to pray the Holy Rosary" notification, rung in with a church bell. */
object RosaryReminder {
    private const val CHANNEL = "rosary_reminder_bell"
    private const val NOTIFICATION_ID = 1001
    private const val FILE = "rosary_reminder"
    const val DEFAULT_HOUR = 19
    const val DEFAULT_MINUTE = 0

    fun enabled(context: Context) = prefs(context).getBoolean("enabled", true)
    fun hour(context: Context) = prefs(context).getInt("hour", DEFAULT_HOUR)
    fun minute(context: Context) = prefs(context).getInt("minute", DEFAULT_MINUTE)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("enabled", on).apply()
        schedule(context)
    }

    fun setTime(context: Context, hour: Int, minute: Int) {
        prefs(context).edit().putInt("hour", hour).putInt("minute", minute).apply()
        schedule(context)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** The next time the reminder rings: today at [hour]:[minute], or tomorrow if that has passed. */
    fun nextTrigger(now: Date, hour: Int, minute: Int): Date {
        val c = Calendar.getInstance().apply {
            time = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!c.time.after(now)) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.time
    }

    /** Sets (or clears) the alarm for the next reminder. */
    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmIntent(context)
        alarms.cancel(pending)
        if (!enabled(context)) return
        val at = nextTrigger(Date(), hour(context), minute(context)).time
        if (Build.VERSION.SDK_INT >= 23) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.set(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND), immutable(),
    )

    private fun immutable() = PendingIntent.FLAG_UPDATE_CURRENT or
        (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)

    /** The bell, as a sound the notification system can play. */
    fun bellUri(context: Context): Uri = Uri.parse(
        ContentResolver.SCHEME_ANDROID_RESOURCE + "://" + context.packageName + "/" + R.raw.rosary_bell,
    )

    private fun ensureChannel(context: Context, ui: UiText) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(CHANNEL, ui.reminderChannel, NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                bellUri(context),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 200, 300)
        }
        manager.createNotificationChannel(channel)
    }

    /** Posts today's reminder. */
    fun show(context: Context) {
        val lang = Settings.lang(context)
        val ui = Ui.of(lang)
        ensureChannel(context, ui)
        val set = MysterySet.forToday()
        val latin = LiturgicalCalendar.dayFor(context, Date())?.latin.orEmpty()
        val text = listOf(latin.uppercase(), set.displayName(lang)).filter { it.isNotBlank() }.joinToString(" · ")

        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_TAB, R.id.nav_rosary)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            immutable(),
        )
        val perDecade = if (Settings.akhanda(context)) RosarySequence.AKHANDA else RosarySequence.STANDARD
        val begin = PendingIntent.getActivity(
            context, 2,
            PrayerActivity.intent(context, set, lang, perDecade).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            immutable(),
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_rosary_gold)
            .setColor(context.getColor(R.color.rosary_gold))
            .setContentTitle(ui.reminderTitle)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text + "\n" + ui.reminderBody))
            .setSound(bellUri(context)) // for phones older than Android 8
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .addAction(R.drawable.ic_play, ui.begin, begin)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    const val ACTION_REMIND = "com.holyrosary.app.REMIND"
}

/** Rings the reminder, and sets the alarm again after a restart, an update or a time change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == RosaryReminder.ACTION_REMIND && RosaryReminder.enabled(context)) {
            RosaryReminder.show(context)
        }
        RosaryReminder.schedule(context)
    }
}
