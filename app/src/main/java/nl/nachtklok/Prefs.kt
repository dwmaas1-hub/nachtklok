package nl.nachtklok

import android.content.Context
import android.content.SharedPreferences
import java.util.Calendar

/** Alle instellingen op één plek. Tijden worden opgeslagen als minuten na middernacht. */
class Prefs(ctx: Context) {
    private val p: SharedPreferences =
        ctx.applicationContext.getSharedPreferences("nachtklok", Context.MODE_PRIVATE)

    // --- Wekker ---
    var alarmEnabled: Boolean
        get() = p.getBoolean("alarmEnabled", false)
        set(v) = p.edit().putBoolean("alarmEnabled", v).apply()
    var alarmMinutes: Int
        get() = p.getInt("alarmMinutes", 7 * 60)
        set(v) = p.edit().putInt("alarmMinutes", v).apply()
    var alarmWeekdaysOnly: Boolean
        get() = p.getBoolean("alarmWeekdaysOnly", false)
        set(v) = p.edit().putBoolean("alarmWeekdaysOnly", v).apply()
    /** Gekozen wekkergeluid (content-URI), leeg = standaard wekkergeluid van de telefoon */
    var alarmSound: String
        get() = p.getString("alarmSound", "") ?: ""
        set(v) = p.edit().putString("alarmSound", v).apply()
    var snoozeMinutes: Int
        get() = p.getInt("snoozeMinutes", 9)
        set(v) = p.edit().putInt("snoozeMinutes", v).apply()

    // --- Weergave ---
    var showDate: Boolean
        get() = p.getBoolean("showDate", true)
        set(v) = p.edit().putBoolean("showDate", v).apply()
    var showBattery: Boolean
        get() = p.getBoolean("showBattery", false)
        set(v) = p.edit().putBoolean("showBattery", v).apply()
    var showSeconds: Boolean
        get() = p.getBoolean("showSeconds", false)
        set(v) = p.edit().putBoolean("showSeconds", v).apply()
    var dropLeadingZero: Boolean
        get() = p.getBoolean("dropLeadingZero", false)
        set(v) = p.edit().putBoolean("dropLeadingZero", v).apply()
    var blinkColon: Boolean          // knipperen kost extra schermverversingen
        get() = p.getBoolean("blinkColon", false)
        set(v) = p.edit().putBoolean("blinkColon", v).apply()
    var showGhostSegments: Boolean
        get() = p.getBoolean("showGhost", false)
        set(v) = p.edit().putBoolean("showGhost", v).apply()
    var moveClock: Boolean           // schermbeveiliging tegen inbranden
        get() = p.getBoolean("moveClock", true)
        set(v) = p.edit().putBoolean("moveClock", v).apply()
    var brightness: Int              // 1..100 %
        get() = p.getInt("brightness", 5)
        set(v) = p.edit().putInt("brightness", v).apply()

    // --- Automatisch starten ---
    var autoStartOnPower: Boolean
        get() = p.getBoolean("autoStart", true)
        set(v) = p.edit().putBoolean("autoStart", v).apply()
    /** true = eerst vragen via melding, false = direct starten */
    var askBeforeStart: Boolean
        get() = p.getBoolean("askFirst", false)
        set(v) = p.edit().putBoolean("askFirst", v).apply()
    var windowEnabled: Boolean
        get() = p.getBoolean("windowEnabled", true)
        set(v) = p.edit().putBoolean("windowEnabled", v).apply()
    var windowStart: Int
        get() = p.getInt("windowStart", 21 * 60)
        set(v) = p.edit().putInt("windowStart", v).apply()
    var windowEnd: Int
        get() = p.getInt("windowEnd", 2 * 60)
        set(v) = p.edit().putInt("windowEnd", v).apply()
    var closeOnUnplug: Boolean
        get() = p.getBoolean("closeOnUnplug", true)
        set(v) = p.edit().putBoolean("closeOnUnplug", v).apply()

    /** Valt het huidige tijdstip binnen het venster? Werkt ook over middernacht heen (21:00 - 02:00). */
    fun isInWindow(now: Calendar = Calendar.getInstance()): Boolean {
        if (!windowEnabled) return true
        val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val s = windowStart
        val e = windowEnd
        return when {
            s == e -> true
            s < e -> m in s until e
            else -> m >= s || m < e
        }
    }

    companion object {
        fun fmt(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
    }
}
