package nl.nachtklok

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import java.util.Calendar

/**
 * Sinds Android 8 krijgen apps het "lader aangesloten"-signaal alleen als ze draaien.
 * Deze kleine voorgrondservice luistert daarom continu (kost vrijwel geen batterij).
 *
 * Start de klok:
 *  - zodra de lader wordt aangesloten binnen het tijdvenster, of
 *  - op het begin van het tijdvenster als de telefoon dan al aan de lader ligt.
 */
class ChargeWatchService : Service() {

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val prefs = Prefs(ctx)
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    if (prefs.isInWindow()) trigger()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    cancelPrompt()
                }
                Intent.ACTION_TIME_TICK -> {
                    if (!prefs.windowEnabled) return
                    val now = Calendar.getInstance()
                    val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                    if (m == prefs.windowStart && isCharging(ctx)) trigger()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Notifs.createChannels(this)
        val open = PendingIntent.getActivity(
            this, 300, Intent(this, SettingsActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, Notifs.CH_WATCH)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("NachtKlok wacht op de lader")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifs.ID_WATCH, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifs.ID_WATCH, n)
        }
        registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_TIME_TICK)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISMISS_PROMPT) cancelPrompt()
        return START_STICKY
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) { }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun trigger() {
        if (ClockActivity.isVisible) return
        val prefs = Prefs(this)
        val clockIntent = Intent(this, ClockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(ClockActivity.EXTRA_FROM_CHARGER, true)

        if (prefs.askBeforeStart) {
            showPrompt(clockIntent)
            return
        }
        // Direct starten: lukt vanuit de achtergrond alleen met "over andere apps tonen"
        if (Settings.canDrawOverlays(this)) {
            try { startActivity(clockIntent); return } catch (_: Exception) { }
        }
        // Anders: melding met full-screen intent (opent direct als het scherm uit/vergrendeld is)
        showFullScreen(clockIntent)
    }

    private fun showPrompt(clockIntent: Intent) {
        val yes = PendingIntent.getActivity(this, 310, clockIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val no = PendingIntent.getService(this, 311,
            Intent(this, ChargeWatchService::class.java).setAction(ACTION_DISMISS_PROMPT),
            PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, Notifs.CH_PROMPT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Nachtklok starten?")
            .setContentText("De lader is aangesloten.")
            .setContentIntent(yes)
            .setAutoCancel(true)
            .setTimeoutAfter(2 * 60_000L)
            .addAction(Notification.Action.Builder(null, "Ja, start", yes).build())
            .addAction(Notification.Action.Builder(null, "Nee", no).build())
            .build()
        getSystemService(NotificationManager::class.java).notify(Notifs.ID_PROMPT, n)
    }

    private fun showFullScreen(clockIntent: Intent) {
        val pi = PendingIntent.getActivity(this, 312, clockIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(this, Notifs.CH_PROMPT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Nachtklok")
            .setContentText("Tik om de klok te openen")
            .setCategory(Notification.CATEGORY_ALARM)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000L)
            .build()
        getSystemService(NotificationManager::class.java).notify(Notifs.ID_PROMPT, n)
    }

    private fun cancelPrompt() {
        getSystemService(NotificationManager::class.java).cancel(Notifs.ID_PROMPT)
    }

    companion object {
        const val ACTION_DISMISS_PROMPT = "nl.nachtklok.DISMISS_PROMPT"

        /** Start of stop de service afhankelijk van de instelling. */
        fun sync(ctx: Context) {
            val i = Intent(ctx, ChargeWatchService::class.java)
            if (Prefs(ctx).autoStartOnPower) {
                try { ctx.startForegroundService(i) } catch (_: Exception) { }
            } else {
                ctx.stopService(i)
            }
        }

        fun isCharging(ctx: Context): Boolean {
            val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            return (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        }
    }
}
