package nl.nachtklok

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object AlarmScheduler {

    private const val REQ_ALARM = 100
    private const val REQ_SHOW = 101

    /** Volgende wektijd volgens de instellingen, of null als de wekker uit staat. */
    fun nextAlarmTime(ctx: Context, from: Calendar = Calendar.getInstance()): Calendar? {
        val prefs = Prefs(ctx)
        if (!prefs.alarmEnabled) return null
        val c = from.clone() as Calendar
        c.set(Calendar.HOUR_OF_DAY, prefs.alarmMinutes / 60)
        c.set(Calendar.MINUTE, prefs.alarmMinutes % 60)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (!c.after(from)) c.add(Calendar.DAY_OF_YEAR, 1)
        if (prefs.alarmWeekdaysOnly) {
            while (c.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                c.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return c
    }

    /** (Her)plant de wekker. Roep aan na elke wijziging en na het afgaan. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val op = alarmIntent(ctx, snooze = false)
        am.cancel(op)
        val next = nextAlarmTime(ctx) ?: return
        setExact(ctx, next.timeInMillis, op)
    }

    fun snooze(ctx: Context) {
        val ms = System.currentTimeMillis() + Prefs(ctx).snoozeMinutes * 60_000L
        setExact(ctx, ms, alarmIntent(ctx, snooze = true))
    }

    fun cancelSnooze(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(alarmIntent(ctx, snooze = true))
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

    private fun alarmIntent(ctx: Context, snooze: Boolean): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).putExtra("snooze", snooze)
        return PendingIntent.getBroadcast(
            ctx, if (snooze) REQ_ALARM + 1 else REQ_ALARM, i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
