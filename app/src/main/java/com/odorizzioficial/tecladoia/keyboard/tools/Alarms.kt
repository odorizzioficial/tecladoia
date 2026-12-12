package com.odorizzioficial.tecladoia.keyboard.tools

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.keyboard.KeyboardPrefs
import com.odorizzioficial.tecladoia.ui.MainActivity
import java.time.LocalDateTime
import java.time.ZoneId

/** Um alarme do relogio mundial. Disparo unico: apos tocar, fica desligado. */
data class AlarmItem(val id: Int, val hour: Int, val minute: Int, val enabled: Boolean)

/** Um lembrete: nota com data e hora. Disparo unico. */
data class ReminderItem(val id: Int, val at: Long, val text: String)

/** Alarmes e temporizador. Usa AlarmManager.setAlarmClock, que nao exige permissao especial. */
object Alarms {
    private const val KEY_ALARMS = "alarms"
    private const val KEY_TIMER_END = "timer_end"
    const val ACTION_ALARM = "com.odorizzioficial.tecladoia.ALARM"
    const val ACTION_TIMER = "com.odorizzioficial.tecladoia.TIMER"
    const val EXTRA_ID = "id"
    private const val TIMER_REQUEST = 9001
    private const val ALARM_REQUEST_BASE = 9100
    private const val CHANNEL = "kb_alarms"
    private const val CHANNEL_QUIET = "kb_timer_quiet"
    private const val KEY_REMINDERS = "reminders"
    const val ACTION_REMINDER = "com.odorizzioficial.tecladoia.REMINDER"
    private const val REMINDER_REQUEST_BASE = 20000
    const val PREF_TIMER_SOUND_ON = "timer_sound_on"
    const val PREF_TIMER_VIBRATE_ON = "timer_vibrate_on"
    const val PREF_TIMER_SOUND_URI = "timer_sound_uri"
    const val PREF_ALARM_SOUND_URI = "alarm_sound_uri"
    const val PREF_REM_SOUND_URI = "reminder_sound_uri"
    const val PREF_ALARM_SOUND = "alarm_sound_on"
    const val PREF_ALARM_VIBRATE = "alarm_vibrate_on"
    const val PREF_REM_SOUND = "reminder_sound_on"
    const val PREF_REM_VIBRATE = "reminder_vibrate_on"

    fun load(context: Context): List<AlarmItem> =
        KeyboardPrefs.getString(context, KEY_ALARMS).split(';').mapNotNull { part ->
            val f = part.split('|')
            if (f.size < 4) return@mapNotNull null
            val id = f[0].toIntOrNull() ?: return@mapNotNull null
            AlarmItem(id, f[1].toIntOrNull() ?: 0, f[2].toIntOrNull() ?: 0, f[3] == "1")
        }.sortedWith(compareBy({ it.hour }, { it.minute }))

    private fun save(context: Context, list: List<AlarmItem>) {
        KeyboardPrefs.putString(
            context, KEY_ALARMS,
            list.joinToString(";") { "${it.id}|${it.hour}|${it.minute}|${if (it.enabled) 1 else 0}" }
        )
    }

    fun add(context: Context, hour: Int, minute: Int): List<AlarmItem> {
        val list = load(context)
        val id = (list.maxOfOrNull { it.id } ?: 0) + 1
        val item = AlarmItem(id, hour, minute, true)
        val next = list + item
        save(context, next)
        schedule(context, item)
        return load(context)
    }

    fun setEnabled(context: Context, id: Int, enabled: Boolean): List<AlarmItem> {
        val list = load(context).map { if (it.id == id) it.copy(enabled = enabled) else it }
        save(context, list)
        list.firstOrNull { it.id == id }?.let { if (enabled) schedule(context, it) else cancel(context, id) }
        return load(context)
    }

    fun remove(context: Context, id: Int): List<AlarmItem> {
        cancel(context, id)
        save(context, load(context).filterNot { it.id == id })
        return load(context)
    }

    fun triggerMillis(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var at = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun pending(context: Context, action: String, request: Int, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, request,
            Intent(context, AlarmReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun manager(context: Context) = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun schedule(context: Context, item: AlarmItem) {
        val at = triggerMillis(item.hour, item.minute)
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            manager(context).setAlarmClock(
                AlarmManager.AlarmClockInfo(at, show),
                pending(context, ACTION_ALARM, ALARM_REQUEST_BASE + item.id, item.id)
            )
        }
    }

    private fun cancel(context: Context, id: Int) {
        manager(context).cancel(pending(context, ACTION_ALARM, ALARM_REQUEST_BASE + id, id))
    }

    // --- Temporizador ---

    fun timerEnd(context: Context): Long = KeyboardPrefs.getLong(context, KEY_TIMER_END, 0L)

    fun startTimer(context: Context, seconds: Long) {
        val end = System.currentTimeMillis() + seconds * 1000
        KeyboardPrefs.putLong(context, KEY_TIMER_END, end)
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            manager(context).setAlarmClock(
                AlarmManager.AlarmClockInfo(end, show),
                pending(context, ACTION_TIMER, TIMER_REQUEST, 0)
            )
        }
    }

    fun cancelTimer(context: Context) {
        KeyboardPrefs.putLong(context, KEY_TIMER_END, 0L)
        manager(context).cancel(pending(context, ACTION_TIMER, TIMER_REQUEST, 0))
    }

    // --- Lembretes ---

    fun loadReminders(context: Context): List<ReminderItem> =
        KeyboardPrefs.getString(context, KEY_REMINDERS).split('\n').mapNotNull { line ->
            val f = line.split('|', limit = 3)
            if (f.size < 3) return@mapNotNull null
            ReminderItem(f[0].toIntOrNull() ?: return@mapNotNull null, f[1].toLongOrNull() ?: return@mapNotNull null, f[2])
        }.sortedBy { it.at }

    private fun saveReminders(context: Context, list: List<ReminderItem>) {
        KeyboardPrefs.putString(context, KEY_REMINDERS, list.joinToString("\n") { "${it.id}|${it.at}|${it.text}" })
    }

    fun addReminder(context: Context, at: Long, text: String): List<ReminderItem> {
        val list = loadReminders(context)
        val clean = text.replace('|', ' ').replace('\n', ' ').trim()
        val item = ReminderItem((list.maxOfOrNull { it.id } ?: 0) + 1, at, clean)
        saveReminders(context, list + item)
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            manager(context).setAlarmClock(
                AlarmManager.AlarmClockInfo(at, show),
                pending(context, ACTION_REMINDER, REMINDER_REQUEST_BASE + item.id, item.id)
            )
        }
        return loadReminders(context)
    }

    fun removeReminder(context: Context, id: Int): List<ReminderItem> {
        manager(context).cancel(pending(context, ACTION_REMINDER, REMINDER_REQUEST_BASE + id, id))
        saveReminders(context, loadReminders(context).filterNot { it.id == id })
        return loadReminders(context)
    }

    // --- Som e vibracao do temporizador ---

    fun timerSoundOn(context: Context) = KeyboardPrefs.getBool(context, PREF_TIMER_SOUND_ON, false)
    fun timerVibrateOn(context: Context) = KeyboardPrefs.getBool(context, PREF_TIMER_VIBRATE_ON, false)
    fun timerSoundUri(context: Context): String = KeyboardPrefs.getString(context, PREF_TIMER_SOUND_URI)

    /** Nome legivel do som escolhido (ou do padrao). */
    fun soundTitle(context: Context, uri: String): String {
        val u = if (uri.isBlank()) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) else Uri.parse(uri)
        return runCatching { RingtoneManager.getRingtone(context, u)?.getTitle(context) }.getOrNull().orEmpty()
    }

    /** Toca o som escolhido e/ou vibra. O som para sozinho depois de 30 segundos. */
    fun ring(context: Context, sound: Boolean, vibrate: Boolean, soundUri: String) {
        if (sound) {
            runCatching {
                val uri = if (soundUri.isBlank()) {
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                } else {
                    Uri.parse(soundUri)
                }
                val tone = RingtoneManager.getRingtone(context.applicationContext, uri)
                if (tone != null) {
                    tone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    tone.play()
                    Handler(Looper.getMainLooper()).postDelayed({ runCatching { tone.stop() } }, 30_000)
                }
            }
        }
        if (vibrate) {
            runCatching {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                val pattern = longArrayOf(0, 600, 300, 600, 300, 600)
                v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        }
    }

    // --- Aviso ---

    /**
     * Mostra a notificacao. [quiet] = true: sem som nem vibracao no canal
     * (o temporizador toca o som e vibra por conta propria, conforme as chaves).
     */
    fun notifyRing(context: Context, id: Int, title: String, text: String, quiet: Boolean = false) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val channelId = if (quiet) CHANNEL_QUIET else CHANNEL
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, context.getString(R.string.kb_notif_channel), NotificationManager.IMPORTANCE_HIGH
            )
            if (quiet) {
                channel.setSound(null, null)
                channel.enableVibration(false)
            } else {
                channel.setSound(
                    sound,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                channel.enableVibration(true)
                channel.vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
            }
            nm.createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(open)
            .setAutoCancel(true)
        if (!quiet) {
            b.setSound(sound, android.media.AudioManager.STREAM_ALARM)
            b.setVibrate(longArrayOf(0, 600, 300, 600, 300, 600))
        }
        runCatching { nm.notify(7000 + id, b.build()) }
    }
}

/** Recebe o disparo do AlarmManager e mostra o aviso com som e vibracao. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(Alarms.EXTRA_ID, 0)
        when (intent.action) {
            Alarms.ACTION_ALARM -> {
                // Disparo unico: depois de tocar, o alarme fica desligado.
                Alarms.setEnabled(context, id, false)
                // Som e vibracao seguem as chaves do painel de alarmes (ligadas por padrao).
                Alarms.ring(
                    context, KeyboardPrefs.getBool(context, Alarms.PREF_ALARM_SOUND, true),
                    KeyboardPrefs.getBool(context, Alarms.PREF_ALARM_VIBRATE, true),
                    KeyboardPrefs.getString(context, Alarms.PREF_ALARM_SOUND_URI)
                )
                Alarms.notifyRing(
                    context, id,
                    context.getString(R.string.kb_alarm_title),
                    context.getString(R.string.kb_alarm_ring),
                    quiet = true
                )
            }

            Alarms.ACTION_TIMER -> {
                KeyboardPrefs.putLong(context, "timer_end", 0L)
                // Som e vibracao seguem as duas chaves do painel do temporizador (desligadas por padrao).
                Alarms.ring(
                    context, Alarms.timerSoundOn(context), Alarms.timerVibrateOn(context),
                    Alarms.timerSoundUri(context)
                )
                Alarms.notifyRing(
                    context, 9000,
                    context.getString(R.string.kb_timer_notif_title),
                    context.getString(R.string.kb_timer_notif_text),
                    quiet = true
                )
            }

            Alarms.ACTION_REMINDER -> {
                val item = Alarms.loadReminders(context).firstOrNull { it.id == id }
                Alarms.removeReminder(context, id)
                Alarms.ring(
                    context, KeyboardPrefs.getBool(context, Alarms.PREF_REM_SOUND, true),
                    KeyboardPrefs.getBool(context, Alarms.PREF_REM_VIBRATE, true),
                    KeyboardPrefs.getString(context, Alarms.PREF_REM_SOUND_URI)
                )
                Alarms.notifyRing(
                    context, 9500 + id,
                    context.getString(R.string.kb_reminder_notif_title),
                    item?.text.orEmpty(),
                    quiet = true
                )
            }
        }
    }
}
