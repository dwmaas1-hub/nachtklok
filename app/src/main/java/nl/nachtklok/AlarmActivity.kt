package nl.nachtklok

import android.app.Activity
import android.app.NotificationManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import java.util.Calendar

/** Het scherm dat verschijnt als de wekker afgaat. */
class AlarmActivity : Activity() {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var segments: SegmentView
    private var volume = 0.15f

    private val tick = object : Runnable {
        override fun run() {
            val c = Calendar.getInstance()
            segments.text = "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
            segments.colonVisible = (System.currentTimeMillis() / 500) % 2 == 0L
            // Volume langzaam opbouwen
            if (volume < 1f) { volume = minOf(1f, volume + 0.02f); player?.setVolume(volume, volume) }
            handler.postDelayed(this, 500)
        }
    }
    private val autoSnooze = Runnable { snooze() } // na 10 min zonder reactie

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 1f }

        segments = SegmentView(this).apply { color = ClockActivity.RED }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(segments, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            val buttons = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(bigButton("SNOOZE ${Prefs(context).snoozeMinutes} MIN", 0xFF2A0805.toInt()) { snooze() })
                addView(bigButton("STOP", 0xFFFF2A1A.toInt(), Color.BLACK) { stop() })
            }
            addView(buttons, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(48)
            })
        }
        setContentView(root)
        startSound()
        handler.post(tick)
        handler.postDelayed(autoSnooze, 10 * 60_000L)
    }

    private fun bigButton(label: String, bg: Int, fg: Int = ClockActivity.RED, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 22f
            setTextColor(fg)
            setBackgroundColor(bg)
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                marginStart = dp(8); marginEnd = dp(8)
            }
        }

    private fun startSound() {
        val chosen = Prefs(this).alarmSound
        val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val uri = if (chosen.isNotEmpty()) android.net.Uri.parse(chosen) else fallback
        try {
            player = createPlayer(uri)
        } catch (_: Exception) {
            // Gekozen geluid niet (meer) beschikbaar: val terug op standaard
            try { player = createPlayer(fallback) } catch (_: Exception) { }
        }

        vibrator = getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 600), 0))
    }

    private fun createPlayer(uri: android.net.Uri): MediaPlayer =
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                setVolume(volume, volume)
                prepare()
                start()
            }

    private fun stopSound() {
        handler.removeCallbacksAndMessages(null)
        player?.run { try { stop() } catch (_: Exception) { }; release() }
        player = null
        vibrator?.cancel()
        getSystemService(NotificationManager::class.java).cancel(Notifs.ID_ALARM)
    }

    private fun snooze() {
        stopSound()
        AlarmScheduler.snooze(this)
        finish()
    }

    private fun stop() {
        stopSound()
        AlarmScheduler.cancelSnooze(this)
        AlarmScheduler.schedule(this)
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { /* terug-knop doet niets: kies snooze of stop */ }

    override fun onDestroy() {
        stopSound()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
