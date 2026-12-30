package com.liteclass.app

import android.content.Context
import java.util.Calendar

object CourseStore {
    private const val PREF = "liteclass_prefs"
    private const val KEY_COURSES = "courses_json"
    private const val KEY_REMIND_MIN = "remind_minutes"

    fun loadCourses(context: Context): MutableList<Course> {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_COURSES, null)
        if (raw.isNullOrBlank()) {
            val defaults = defaultSampleCourses()
            saveCourses(context, defaults)
            return defaults.toMutableList()
        }
        return try {
            Course.listFromJson(raw).sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes() })).toMutableList()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveCourses(context: Context, courses: List<Course>) {
        val sorted = courses.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes() }))
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COURSES, Course.listToJson(sorted))
            .apply()
    }

    fun getRemindMinutes(context: Context): Int {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getInt(KEY_REMIND_MIN, 20)
    }

    fun setRemindMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_REMIND_MIN, minutes)
            .apply()
    }

    fun todayDayOfWeek(): Int {
        val cal = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return if (cal == Calendar.SUNDAY) 7 else cal - 1
    }

    fun nowMinutes(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    data class NextCourseInfo(
        val course: Course,
        val badgeText: String,
        val isOngoing: Boolean
    )

    fun findNextCourse(context: Context): NextCourseInfo? {
        val courses = loadCourses(context)
        if (courses.isEmpty()) return null

        val today = todayDayOfWeek()
        val now = nowMinutes()

        val todayCourses = courses.filter { it.dayOfWeek == today }
            .sortedBy { it.startMinutes() }

        for (c in todayCourses) {
            if (now >= c.startMinutes() && now < c.endMinutes()) {
                val left = c.endMinutes() - now
                return NextCourseInfo(c, "剩 ${left}分", true)
            }
            if (now < c.startMinutes()) {
                val diff = c.startMinutes() - now
                val badge = if (diff >= 60) "${diff / 60}時${diff % 60}分" else "${diff}分後"
                return NextCourseInfo(c, badge, false)
            }
        }

        for (offset in 1..7) {
            val d = ((today - 1 + offset) % 7) + 1
            val next = courses.filter { it.dayOfWeek == d }.minByOrNull { it.startMinutes() }
            if (next != null) {
                val label = if (offset == 1) "明天" else next.dayLabel()
                return NextCourseInfo(next, label, false)
            }
        }
        return null
    }

    private fun defaultSampleCourses(): List<Course> = listOf(
        Course(name = "經濟學", room = "15-0606", dayOfWeek = 1, startTime = "10:10", endTime = "12:00", colorHex = "#F472B6"),
        Course(name = "管理學", room = "15-0606", dayOfWeek = 1, startTime = "14:10", endTime = "16:00", colorHex = "#F472B6"),
        Course(name = "管理英語溝通", room = "15-0509", dayOfWeek = 2, startTime = "13:10", endTime = "15:00", colorHex = "#34D399"),
        Course(name = "計算機概論", room = "11-0505", dayOfWeek = 3, startTime = "09:10", endTime = "11:00", colorHex = "#E879F9"),
        Course(name = "商用微積分", room = "15-0607", dayOfWeek = 3, startTime = "13:10", endTime = "15:00", colorHex = "#A78BFA"),
        Course(name = "程式設計", room = "15-0806", dayOfWeek = 4, startTime = "09:10", endTime = "11:00", colorHex = "#60A5FA"),
        Course(name = "文學欣賞與創作", room = "11-0206", dayOfWeek = 4, startTime = "13:10", endTime = "15:00", colorHex = "#38BDF8"),
        Course(name = "桌球", room = "04-0201-1", dayOfWeek = 5, startTime = "08:10", endTime = "10:00", colorHex = "#22D3EE"),
        Course(name = "通識-邏輯", room = "15-0302", dayOfWeek = 5, startTime = "15:10", endTime = "17:00", colorHex = "#2DD4BF"),
        Course(name = "服務學習", room = "", dayOfWeek = 6, startTime = "11:10", endTime = "12:00", colorHex = "#38BDF8")
    )
}
