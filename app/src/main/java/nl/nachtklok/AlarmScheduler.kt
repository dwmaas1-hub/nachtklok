package nl.nachtklok

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object AlarmScheduler {

    private const val REQ_ALARM = 100
    private const val REQ_SHOW = 101

    /** Eerstvolgende keer dat één bepaalde wekker afgaat, of null als hij uit staat. */
    fun nextFor(alarm: Alarm, from: Calendar): Calendar? {
        if (!alarm.enabled) return null
        for (d in 0..7) {
            val c = from.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, d)
            c.set(Calendar.HOUR_OF_DAY, alarm.minutes / 60)
            c.set(Calendar.MINUTE, alarm.minutes % 60)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            if (!c.after(from)) continue
            if (alarm.days == 0 || alarm.hasDay(Alarm.dayIndex(c))) return c
        }
        return null
    }

    /** De eerstvolgende wekker over alle wekkers heen. */
    fun nextAlarm(ctx: Context, from: Calendar = Calendar.getInstance()): Pair<Alarm, Calendar>? =
        AlarmStore.load(ctx)
            .mapNotNull { a -> nextFor(a, from)?.let { a to it } }
            .minByOrNull { it.second.timeInMillis }

    fun nextAlarmTime(ctx: Context, from: Calendar = Calendar.getInstance()): Calendar? =
        nextAlarm(ctx, from)?.second

    /** (Her)plant de eerstvolgende wekker. Roep aan na elke wijziging en na het afgaan. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(alarmIntent(ctx, snooze = false, alarmId = -1))
        val (alarm, time) = nextAlarm(ctx) ?: return
        setExact(ctx, time.timeInMillis, alarmIntent(ctx, snooze = false, alarmId = alarm.id))
    }

    fun snooze(ctx: Context) {
        val ms = System.currentTimeMillis() + Prefs(ctx).snoozeMinutes * 60_000L
        setExact(ctx, ms, alarmIntent(ctx, snooze = true, alarmId = -1))
    }

    fun cancelSnooze(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java)
            .cancel(alarmIntent(ctx, snooze = true, alarmId = -1))
    }

    private fun setExact(ctx: Context, atMillis: Long, op: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(
            ctx, REQ_SHOW, Intent(ctx, SettingsActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // setAlarmClock = exact, werkt ook in Doze, en toont het wekker-icoon in de statusbalk
        am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), op)
    }

    private fun alarmIntent(ctx: Context, snooze: Boolean, alarmId: Int): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
            .putExtra("snooze", snooze)
            .putExtra("alarmId", alarmId)
        return PendingIntent.getBroadcast(
            ctx, if (snooze) REQ_ALARM + 1 else REQ_ALARM, i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
