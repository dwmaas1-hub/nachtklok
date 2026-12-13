package nl.nachtklok

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Eén wekker. [days] is een bitmasker: bit 0 = maandag ... bit 6 = zondag.
 * days == 0 betekent "eenmalig": gaat één keer af en zet zichzelf daarna uit.
 */
data class Alarm(
    val id: Int,
    var minutes: Int,
    var days: Int,
    var enabled: Boolean = true
) {
    fun hasDay(dayIndex: Int) = days and (1 shl dayIndex) != 0

    fun toJson() = JSONObject()
        .put("id", id).put("minutes", minutes).put("days", days).put("enabled", enabled)

    companion object {
        const val WORKDAYS = 0b0011111   // ma t/m vr
        const val WEEKEND = 0b1100000    // za + zo
        const val EVERY_DAY = 0b1111111

        val DAY_LETTERS = listOf("ma", "di", "wo", "do", "vr", "za", "zo")

        /** Calendar.DAY_OF_WEEK (zondag = 1) → onze index (maandag = 0). */
        fun dayIndex(c: Calendar) = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7

        fun fromJson(o: JSONObject) = Alarm(
            o.getInt("id"), o.getInt("minutes"), o.getInt("days"), o.optBoolean("enabled", true)
        )
    }
}

/** Opslag van alle wekkers. */
object AlarmStore {
    private const val KEY = "alarms"

    fun load(ctx: Context): MutableList<Alarm> {
        val sp = ctx.getSharedPreferences("nachtklok", Context.MODE_PRIVATE)
        val raw = sp.getString(KEY, null)
        if (raw == null) {
            // Eerste keer: neem de oude enkele wekker over
            val p = Prefs(ctx)
            val old = Alarm(
                id = 1,
                minutes = p.alarmMinutes,
                days = if (p.alarmWeekdaysOnly) Alarm.WORKDAYS else Alarm.EVERY_DAY,
                enabled = p.alarmEnabled
            )
            val list = mutableListOf(old)
            save(ctx, list)
            return list
        }
        val arr = JSONArray(raw)
        return MutableList(arr.length()) { Alarm.fromJson(arr.getJSONObject(it)) }
    }

    fun save(ctx: Context, list: List<Alarm>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        ctx.getSharedPreferences("nachtklok", Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    fun newId(list: List<Alarm>) = (list.maxOfOrNull { it.id } ?: 0) + 1
}
