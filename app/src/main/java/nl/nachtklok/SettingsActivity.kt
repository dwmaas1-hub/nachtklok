package nl.nachtklok

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var list: LinearLayout
    private lateinit var permStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        Notifs.createChannels(this)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(40))
        }
        setContentView(ScrollView(this).apply { addView(list) })
        build()
    }

    override fun onResume() {
        super.onResume()
        if (::permStatus.isInitialized) updatePermStatus()
    }

    private fun build() {
        // ---------- WEKKER ----------
        header("Wekkers")
        alarmsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        list.addView(alarmsBox)
        renderAlarms()
        button("+ Wekker toevoegen") {
            val alarms = AlarmStore.load(this)
            // Handig startpunt voor een tweede wekker: weekend, 08:00
            alarms += Alarm(AlarmStore.newId(alarms), 8 * 60, Alarm.WEEKEND, true)
            AlarmStore.save(this, alarms)
            AlarmScheduler.schedule(this)
            renderAlarms()
        }
        nextAlarmText = TextView(this).apply { textSize = 13f; alpha = 0.8f; setPadding(dp(4), dp(4), 0, dp(8)) }
        list.addView(nextAlarmText)
        updateNextAlarmText()

        soundButton = Button(this).apply {
            isAllCaps = false
            setOnClickListener { pickSound() }
        }
        list.addView(soundButton)
        updateSoundLabel()
        slider("Snooze-duur", 1, 30, prefs.snoozeMinutes, { "$it min" }) { prefs.snoozeMinutes = it }

        // ---------- WEERGAVE ----------
        header("Weergave")
        check("Toon datum", prefs.showDate) { prefs.showDate = it }
        check("Toon batterij %", prefs.showBattery) { prefs.showBattery = it }
        check("Toon seconden", prefs.showSeconds) { prefs.showSeconds = it }
        check("Verwijder eerste nul van het uur (02:00 → 2:00)", prefs.dropLeadingZero) { prefs.dropLeadingZero = it }
        check("Dubbele punt laten knipperen (kost iets meer stroom)", prefs.blinkColon) { prefs.blinkColon = it }
        check("Toon uitgeschakelde segmenten (echte LED-look)", prefs.showGhostSegments) { prefs.showGhostSegments = it }
        check("Klok langzaam verschuiven (tegen inbranden)", prefs.moveClock) { prefs.moveClock = it }
        slider("Helderheid", 1, 100, prefs.brightness, { "$it%" }) { prefs.brightness = it }
        note("Tip: veeg op de klok omhoog/omlaag om de helderheid direct aan te passen.")

        // ---------- AUTOMATISCH STARTEN ----------
        header("Automatisch starten bij opladen")
        check("Start de klok als de lader wordt aangesloten", prefs.autoStartOnPower) {
            prefs.autoStartOnPower = it; ChargeWatchService.sync(this)
        }
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val rbAuto = RadioButton(this).apply { text = "Direct starten"; id = View.generateViewId() }
        val rbAsk = RadioButton(this).apply { text = "Eerst vragen (melding met Ja / Nee)"; id = View.generateViewId() }
        group.addView(rbAuto); group.addView(rbAsk)
        group.check(if (prefs.askBeforeStart) rbAsk.id else rbAuto.id)
        group.setOnCheckedChangeListener { _, id -> prefs.askBeforeStart = (id == rbAsk.id) }
        list.addView(group)

        check("Alleen tussen:", prefs.windowEnabled) { prefs.windowEnabled = it }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        list.addView(row)
        row.addView(timeButton("van", { prefs.windowStart }, parent = row) { prefs.windowStart = it; recreate() })
        row.addView(TextView(this).apply { text = "  –  " })
        row.addView(timeButton("tot", { prefs.windowEnd }, parent = row) { prefs.windowEnd = it; recreate() })
        note("Ligt je telefoon al aan de lader als het venster begint, dan start de klok ook.")

        check("Sluit de klok als de lader wordt losgekoppeld", prefs.closeOnUnplug) { prefs.closeOnUnplug = it }

        // ---------- TOESTEMMINGEN ----------
        header("Toestemmingen")
        permStatus = TextView(this).apply { setPadding(0, dp(4), 0, dp(8)) }
        list.addView(permStatus)
        button("‘Over andere apps tonen’ toestaan") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        if (Build.VERSION.SDK_INT >= 34) {
            button("‘Volledig scherm meldingen’ toestaan") {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            }
        }
        button("Batterijoptimalisatie uitzetten") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        updatePermStatus()

        header("")
        button("Klok nu tonen") { startActivity(Intent(this, ClockActivity::class.java)); finish() }
        button("Test wekker") { sendBroadcast(Intent(this, AlarmReceiver::class.java).putExtra("snooze", true)) }
    }

    // ---------- wekkers ----------

    private lateinit var alarmsBox: LinearLayout
    private lateinit var nextAlarmText: TextView

    private fun saveAlarms(alarms: List<Alarm>) {
        AlarmStore.save(this, alarms)
        AlarmScheduler.schedule(this)
        updateNextAlarmText()
    }

    private fun updateNextAlarmText() {
        val next = AlarmScheduler.nextAlarmTime(this)
        nextAlarmText.text = if (next == null) "Geen wekker gepland" else
            "Volgende wekker: " + android.text.format.DateFormat.format("EEEE d MMM, HH:mm", next)
    }

    /** Tekent alle wekkers opnieuw: per wekker aan/uit, tijd, verwijderen, en de 7 dagen. */
    private fun renderAlarms() {
        alarmsBox.removeAllViews()
        val alarms = AlarmStore.load(this)
        alarms.forEach { alarm ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(0xFF161616.toInt())
                setPadding(dp(12), dp(8), dp(12), dp(12))
            }
            alarmsBox.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            })

            // Bovenste regel: [aan/uit] [tijd] [verwijder]
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            card.addView(top)
            top.addView(android.widget.Switch(this).apply {
                isChecked = alarm.enabled
                setOnCheckedChangeListener { _, b -> alarm.enabled = b; saveAlarms(alarms) }
            })
            top.addView(Button(this).apply {
                text = Prefs.fmt(alarm.minutes)
                typeface = Typeface.MONOSPACE
                textSize = 28f
                setTextColor(ClockActivity.RED)
                setBackgroundColor(0)
                setOnClickListener {
                    TimePickerDialog(this@SettingsActivity, { _, h, m ->
                        alarm.minutes = h * 60 + m
                        alarm.enabled = true
                        saveAlarms(alarms)
                        renderAlarms()
                    }, alarm.minutes / 60, alarm.minutes % 60, true).show()
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            if (alarms.size > 1) {
                top.addView(Button(this).apply {
                    text = "✕"
                    textSize = 18f
                    setBackgroundColor(0)
                    setOnClickListener {
                        alarms.remove(alarm)
                        saveAlarms(alarms)
                        renderAlarms()
                    }
                })
            }

            // Dagen: ma di wo do vr za zo, elk los aan te tikken
            val daysRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            card.addView(daysRow)
            val dayViews = mutableListOf<TextView>()
            fun paint() {
                dayViews.forEachIndexed { i, v ->
                    val on = alarm.hasDay(i)
                    v.setBackgroundColor(if (on) ClockActivity.RED else 0xFF2A2A2A.toInt())
                    v.setTextColor(if (on) android.graphics.Color.BLACK else 0xFFBBBBBB.toInt())
                }
            }
            Alarm.DAY_LETTERS.forEachIndexed { i, label ->
                val v = TextView(this).apply {
                    text = label
                    gravity = android.view.Gravity.CENTER
                    textSize = 15f
                    setPadding(0, dp(10), 0, dp(10))
                    setOnClickListener {
                        alarm.days = alarm.days xor (1 shl i)
                        paint(); saveAlarms(alarms)
                    }
                }
                dayViews += v
                daysRow.addView(v, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(2); marginEnd = dp(2); topMargin = dp(6)
                })
            }
            paint()

            // Snelkeuzes
            val presets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            card.addView(presets)
            listOf("Werkdagen" to Alarm.WORKDAYS, "Weekend" to Alarm.WEEKEND, "Elke dag" to Alarm.EVERY_DAY)
                .forEach { (label, mask) ->
                    presets.addView(TextView(this).apply {
                        text = label
                        textSize = 13f
                        setTextColor(ClockActivity.RED)
                        setPadding(dp(4), dp(10), dp(16), dp(2))
                        setOnClickListener { alarm.days = mask; paint(); saveAlarms(alarms) }
                    })
                }
            card.addView(TextView(this).apply {
                text = "Geen dag aangevinkt = eenmalig"
                textSize = 11f; alpha = 0.5f; setPadding(dp(4), dp(4), 0, 0)
            })
        }
    }

    // ---------- wekkergeluid ----------

    private lateinit var soundButton: Button

    private fun pickSound() {
        val current = prefs.alarmSound.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Kies wekkergeluid")
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current)
        @Suppress("DEPRECATION")
        startActivityForResult(i, REQ_SOUND)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SOUND && resultCode == RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            prefs.alarmSound = uri?.toString() ?: ""
            updateSoundLabel()
        }
    }

    private fun updateSoundLabel() {
        val s = prefs.alarmSound
        val name = if (s.isEmpty()) "Standaard" else
            try { RingtoneManager.getRingtone(this, Uri.parse(s))?.getTitle(this) ?: "Onbekend" }
            catch (_: Exception) { "Onbekend" }
        soundButton.text = "Wekkergeluid:  $name"
    }

    private fun updatePermStatus() {
        val overlay = Settings.canDrawOverlays(this)
        val fsi = if (Build.VERSION.SDK_INT >= 34)
            getSystemService(NotificationManager::class.java).canUseFullScreenIntent() else true
        permStatus.text = buildString {
            append(if (overlay) "✓ " else "✗ ").append("Over andere apps tonen (nodig voor ‘Direct starten’)\n")
            append(if (fsi) "✓ " else "✗ ").append("Volledig scherm meldingen (wekker op vergrendelscherm)")
        }
    }

    // ---------- kleine UI-helpers ----------

    private fun header(t: String) = list.addView(TextView(this).apply {
        text = t.uppercase()
        setTextColor(ClockActivity.RED)
        typeface = Typeface.DEFAULT_BOLD
        textSize = 14f
        setPadding(0, dp(24), 0, dp(6))
    })

    private fun note(t: String) = list.addView(TextView(this).apply {
        text = t; textSize = 12f; alpha = 0.7f; setPadding(0, dp(2), 0, dp(8))
    })

    private fun check(label: String, value: Boolean, onChange: (Boolean) -> Unit) =
        list.addView(CheckBox(this).apply {
            text = label; isChecked = value; textSize = 16f
            setPadding(dp(4), dp(8), 0, dp(8))
            setOnCheckedChangeListener { _, b -> onChange(b) }
        })

    private fun button(label: String, action: () -> Unit) = list.addView(Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    })

    private fun timeButton(label: String, get: () -> Int, parent: LinearLayout? = null, set: (Int) -> Unit): Button {
        val b = Button(this).apply {
            text = "$label  ${Prefs.fmt(get())}"
            isAllCaps = false
            typeface = Typeface.MONOSPACE
            textSize = 18f
            setOnClickListener {
                val m = get()
                TimePickerDialog(this@SettingsActivity, { _, h, min -> set(h * 60 + min) },
                    m / 60, m % 60, true).show()
            }
        }
        if (parent == null) list.addView(b)
        return b
    }

    private fun slider(label: String, min: Int, max: Int, value: Int, fmt: (Int) -> String, onChange: (Int) -> Unit) {
        val title = TextView(this).apply { text = "$label: ${fmt(value)}"; textSize = 16f; setPadding(dp(4), dp(8), 0, 0) }
        list.addView(title)
        list.addView(SeekBar(this).apply {
            this.max = max - min
            progress = value - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    title.text = "$label: ${fmt(p + min)}"
                    if (fromUser) onChange(p + min)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object { private const val REQ_SOUND = 7 }
}
