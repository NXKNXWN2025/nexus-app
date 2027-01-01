package com.example.clinical

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DailyHabit(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String = "bienestar",
    val reminderEnabled: Boolean = false,
    val completedDates: List<String> = emptyList()
)

object HabitsStore {
    const val PREFS_KEY = "habits_tracker_json"
    private val dateFmtThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private fun formatDate(date: Date): String = dateFmtThreadLocal.get()!!.format(date)

    fun todayKey(): String = formatDate(Date())

    fun last7DayKeys(): List<String> {
        val cal = Calendar.getInstance()
        return (6 downTo 0).map { offset ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -offset)
            formatDate(c.time)
        }
    }

    fun load(context: Context): List<DailyHabit> {
        val prefs = context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
        val raw = prefs.getString(PREFS_KEY, null)
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                val list = mutableListOf<DailyHabit>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val datesArr = o.optJSONArray("completedDates")
                    val dates = mutableListOf<String>()
                    if (datesArr != null) {
                        for (j in 0 until datesArr.length()) {
                            val d = datesArr.optString(j, "").trim()
                            if (d.isNotBlank()) dates.add(d)
                        }
                    }
                    val title = o.optString("title", "").trim()
                    if (title.isNotBlank()) {
                        list.add(
                            DailyHabit(
                                id = o.optString("id", UUID.randomUUID().toString()),
                                title = title,
                                category = o.optString("category", "bienestar"),
                                reminderEnabled = o.optBoolean("reminderEnabled", false),
                                completedDates = dates
                            )
                        )
                    }
                }
                if (list.isNotEmpty()) return list
            } catch (_: Exception) {}
        }

        val defaults = listOf(
            DailyHabit(title = "Sueño reparador (7–8 h)", category = "sueño"),
            DailyHabit(title = "Hidratación suficiente", category = "bienestar"),
            DailyHabit(title = "Movimiento / ejercicio (20 min)", category = "actividad"),
            DailyHabit(title = "Medicación recetada", category = "salud"),
            DailyHabit(title = "Respiración o pausa consciente", category = "mente")
        )
        save(context, defaults)
        return defaults
    }

    fun save(context: Context, habits: List<DailyHabit>) {
        val arr = JSONArray()
        habits.forEach { h ->
            val datesArr = JSONArray()
            h.completedDates.takeLast(60).forEach { datesArr.put(it) }
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("title", h.title)
                put("category", h.category)
                put("reminderEnabled", h.reminderEnabled)
                put("completedDates", datesArr)
            })
        }
        context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE)
            .edit()
            .putString(PREFS_KEY, arr.toString())
            .apply()
    }

    fun toggleToday(context: Context, habitId: String): List<DailyHabit> {
        val today = todayKey()
        val updated = load(context).map { h ->
            if (h.id != habitId) h
            else {
                val next = h.completedDates.toMutableList()
                if (next.contains(today)) next.remove(today) else next.add(today)
                h.copy(completedDates = next)
            }
        }
        save(context, updated)
        return updated
    }

    fun addHabit(context: Context, title: String, reminderEnabled: Boolean = false): List<DailyHabit> {
        val clean = title.trim().take(64)
        if (clean.isBlank()) return load(context)
        val updated = load(context) + DailyHabit(title = clean, reminderEnabled = reminderEnabled)
        save(context, updated)
        return updated
    }

    fun toggleReminder(context: Context, habitId: String): List<DailyHabit> {
        val updated = load(context).map { h ->
            if (h.id == habitId) h.copy(reminderEnabled = !h.reminderEnabled) else h
        }
        save(context, updated)
        return updated
    }

    fun deleteHabit(context: Context, habitId: String): List<DailyHabit> {
        val updated = load(context).filterNot { it.id == habitId }
        save(context, updated)
        return updated
    }

    fun streakDays(habit: DailyHabit): Int {
        val set = habit.completedDates.toSet()
        val cal = Calendar.getInstance()
        var streak = 0
        for (offset in 0 until 60) {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -offset)
            val key = formatDate(c.time)
            if (set.contains(key)) {
                streak++
            } else if (offset == 0) {
                continue
            } else {
                break
            }
        }
        return streak
    }

    fun buildContextSummary(context: Context): String {
        val habits = load(context)
        if (habits.isEmpty()) return ""
        val today = todayKey()
        val done = habits.filter { it.completedDates.contains(today) }.map { it.title }
        val pending = habits.filterNot { it.completedDates.contains(today) }.map { it.title }
        return buildString {
            append("Hábitos hoy (${done.size}/${habits.size})")
            if (done.isNotEmpty()) append("; completados: ${done.take(5).joinToString(", ")}")
            if (pending.isNotEmpty()) append("; pendientes: ${pending.take(4).joinToString(", ")}")
        }
    }
}
