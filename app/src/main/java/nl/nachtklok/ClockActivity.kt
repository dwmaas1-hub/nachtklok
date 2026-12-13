package nl.nachtklok

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar
import java.util.Locale

/** Het nachtklok-scherm: rode 7-segment cijfers op zwart. */
class ClockActivity : Activity() {

    companion object {
        const val EXTRA_FROM_CHARGER = "fromCharger"
        const val RED = 0xFFFF2A1A.toInt()
        @Volatile var isVisible = false
    }

    private lateinit var prefs: Prefs
    private lateinit var root: FrameLayout
    private lateinit var block: LinearLayout
    private lateinit var segments: SegmentView
    private lateinit var info: TextView
    private lateinit var menu: LinearLayout

    private val handler = Handler(Looper.getMainLooper())
    private var lastMinute = -1

    /**
     * Zuinig: zonder seconden/knipperen tekenen we het scherm maar één keer per minuut opnieuw.
     * Met seconden of knipperende dubbele punt één keer per seconde.
     */
    private val ticker = object : Runnable {
        override fun run() {
            updateClock()
            val now = System.currentTimeMillis()
            val step = if (prefs.showSeconds || prefs.blinkColon) 1_000L else 60_000L
            handler.postDelayed(this, step - now % step + 20)
        }
    }
    private lateinit var hint: TextView
    private val hideHint = Runnable { hint.visibility = View.GONE }
    private val hideMenu = Runnable { menu.visibility = View.GONE }

    private val unplugReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (prefs.closeOnUnplug) finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        Notifs.createChannels(this)
        AlarmScheduler.schedule(this)
        ChargeWatchService.sync(this)

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        buildUi()
        setContentView(root)
    }

    private fun buildUi() {
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        segments = SegmentView(this)
        info = TextView(this).apply {
            setTextColor(RED)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            letterSpacing = 0.1f
        }
        block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(segments, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(info, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            })
        }
        root.addView(block, FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        // Menu dat verschijnt na een tik
        menu = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(12), dp(12), dp(12), dp(24))
            addView(menuButton("Instellingen") {
                startActivity(Intent(this@ClockActivity, SettingsActivity::class.java))
            })
            addView(menuButton("Sluiten") { finish() })
        }
        root.addView(menu, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

        // Melding in het midden bij aanpassen helderheid
        hint = TextView(this).apply {
            setTextColor(RED); typeface = Typeface.MONOSPACE; textSize = 22f
            setBackgroundColor(0xCC000000.toInt()); setPadding(dp(16), dp(8), dp(16), dp(8))
            visibility = View.GONE
        }
        root.addView(hint, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        // Tik = menu, verticaal vegen = helderheid
        val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            private var startBrightness = 0f
            override fun onDown(e: MotionEvent): Boolean {
                startBrightness = prefs.brightness.toFloat(); return true
            }
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                menu.visibility = if (menu.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                handler.removeCallbacks(hideMenu)
                handler.postDelayed(hideMenu, 6000)
                return true
            }
            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                val start = e1 ?: return false
                val delta = (start.y - e2.y) / root.height * 120f // hele scherm omhoog ≈ +120%
                val v = (startBrightness + delta).toInt().coerceIn(1, 100)
                if (v != prefs.brightness) { prefs.brightness = v; applyBrightness() }
                hint.text = "☀ $v%"
                hint.visibility = View.VISIBLE
                handler.removeCallbacks(hideHint)
                handler.postDelayed(hideHint, 1200)
                return true
            }
        })
        root.setOnTouchListener { _, ev -> gestures.onTouchEvent(ev) }
        root.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, oRight, ob ->
            if (r - l != oRight - ol || b - t != ob - ot) root.post { sizeBlock() }
        }
    }

    private fun menuButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setTextColor(RED)
        setBackgroundColor(0xFF1A0503.toInt())
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(8); marginEnd = dp(8)
        }
    }

    /** Klok zo groot mogelijk, met wat marge zodat hij kan bewegen tegen inbranden. */
    private fun sizeBlock() {
        val w = root.width
        val h = root.height
        if (w == 0 || h == 0) return
        val drift = 2 * driftRadius()
        // Breedte: bijna het hele scherm, met ruimte voor de kleine verschuiving
        val maxW = w * 0.92f - drift
        // Hoogte: cijfers + regel met datum/wekker moeten samen ruim op het scherm passen
        val maxH = h * 0.80f - drift - dp(16)
        val target = minOf(maxW, maxH / (1f / segments.aspectRatio() + 0.08f)).toInt()
        val lp = block.layoutParams as FrameLayout.LayoutParams
        if (lp.width != target) {
            lp.width = target
            block.layoutParams = lp
        }
        info.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, target * 0.055f)
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
        hideSystemBars()
        applyPrefs()
        lastMinute = -1
        handler.post(ticker)
        registerReceiver(unplugReceiver, IntentFilter(Intent.ACTION_POWER_DISCONNECTED))
    }

    override fun onPause() {
        super.onPause()
        isVisible = false
        handler.removeCallbacks(ticker)
        try { unregisterReceiver(unplugReceiver) } catch (_: Exception) { }
    }

    private fun applyPrefs() {
        segments.showGhost = prefs.showGhostSegments
        segments.color = RED
        info.visibility = if (prefs.showDate || prefs.showBattery || AlarmStore.load(this).any { it.enabled }) View.VISIBLE else View.GONE
        applyBrightness()
        root.post { sizeBlock() }
    }

    /**
     * Schermhelderheid + extra dimmen van de cijfers onder 10%,
     * zodat de klok 's nachts donkerder kan dan het minimum van de telefoon.
     */
    private fun applyBrightness() {
        val b = prefs.brightness.coerceIn(1, 100)
        val lp = window.attributes
        lp.screenBrightness = maxOf(0.01f, b / 100f)
        window.attributes = lp
        block.alpha = 0.35f + 0.65f * minOf(1f, b / 10f)
    }

    private fun updateClock() {
        val now = Calendar.getInstance()
        val is24 = DateFormat.is24HourFormat(this)
        var h = now.get(if (is24) Calendar.HOUR_OF_DAY else Calendar.HOUR)
        if (!is24 && h == 0) h = 12
        val m = now.get(Calendar.MINUTE)
        val s = now.get(Calendar.SECOND)

        var hh = "%02d".format(h)
        if (prefs.dropLeadingZero && hh[0] == '0') hh = " " + hh[1]
        segments.text = if (prefs.showSeconds) "$hh:%02d:%02d".format(m, s) else "$hh:%02d".format(m)
        segments.colonVisible = !prefs.blinkColon || s % 2 == 0

        if (m != lastMinute) {
            lastMinute = m
            updateInfo(now)
            if (prefs.moveClock) moveBlock()
            else { block.translationX = 0f; block.translationY = 0f }
        }
    }

    private fun updateInfo(now: Calendar) {
        val parts = mutableListOf<String>()
        if (prefs.showDate) {
            parts += android.text.format.DateFormat.format("EEE d MMM", now).toString()
                .lowercase(Locale.getDefault())
        }
        AlarmScheduler.nextAlarmTime(this, now)?.let {
            parts += "⏰ " + Prefs.fmt(it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE))
        }
        if (prefs.showBattery) {
            val bm = getSystemService(BatteryManager::class.java)
            parts += "${bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%"
        }
        info.text = parts.joinToString("   ")
    }

    /** Verschuif de klok elke minuut een stukje (schermbeveiliging). */
    /**
     * Tegen inbranden: de klok beweegt heel langzaam in een kleine cirkel van een paar pixels
     * rond het midden. Per minuut verschuift hij hooguit 1-2 pixels, dus je ziet het niet.
     * De positie hangt alleen af van de tijd, dus na draaien of in-/uitklappen springt hij niet.
     */
    private fun moveBlock() {
        val r = driftRadius()
        val minutes = System.currentTimeMillis() / 60_000.0
        block.translationX = (r * Math.sin(2 * Math.PI * minutes / 47.0)).toFloat()
        block.translationY = (r * Math.sin(2 * Math.PI * minutes / 61.0)).toFloat()
    }

    private fun driftRadius() = 6 * resources.displayMetrics.density

    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
