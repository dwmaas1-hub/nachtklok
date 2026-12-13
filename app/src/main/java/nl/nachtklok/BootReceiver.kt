package nl.nachtklok

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Na herstart of update: wekker opnieuw plannen en lader-detectie weer aanzetten. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        AlarmScheduler.schedule(ctx)
        ChargeWatchService.sync(ctx)
    }
}
