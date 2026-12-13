package nl.nachtklok

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object Notifs {
    const val CH_ALARM = "alarm"
    const val CH_WATCH = "watch"
    const val CH_PROMPT = "prompt"

    const val ID_ALARM = 1
    const val ID_WATCH = 2
    const val ID_PROMPT = 3

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "Wekker", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // geluid komt uit het wekkerscherm zelf
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_WATCH, "Lader-detectie (achtergrond)", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Nodig om de klok te starten zodra je de lader aansluit. Je mag deze melding verbergen."
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_PROMPT, "Nachtklok starten?", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
            }
        )
    }
}
