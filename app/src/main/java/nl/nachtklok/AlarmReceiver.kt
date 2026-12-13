package nl.nachtklok

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Gaat af op de wektijd en opent het wekkerscherm (ook over het vergrendelscherm). */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Notifs.createChannels(ctx)

        // Plan meteen de volgende keer (morgen / volgende werkdag)
        if (!intent.getBooleanExtra("snooze", false)) {
            // Eenmalige wekker (geen dagen aangevinkt) zet zichzelf uit
            val id = intent.getIntExtra("alarmId", -1)
            val list = AlarmStore.load(ctx)
            list.find { it.id == id && it.days == 0 }?.let {
                it.enabled = false
                AlarmStore.save(ctx, list)
            }
            AlarmScheduler.schedule(ctx)
        }

        val full = PendingIntent.getActivity(
            ctx, 200,
            Intent(ctx, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(ctx, Notifs.CH_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Wekker")
            .setContentText("Tik om te stoppen of te snoozen")
            .setCategory(Notification.CATEGORY_ALARM)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setOngoing(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(Notifs.ID_ALARM, n)

        // Als het mag (overlay-toestemming), direct openen
        if (android.provider.Settings.canDrawOverlays(ctx)) {
            try {
                ctx.startActivity(Intent(ctx, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) { }
        }
    }
}
