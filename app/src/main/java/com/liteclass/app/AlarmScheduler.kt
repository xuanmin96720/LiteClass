package com.liteclass.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object AlarmScheduler {
    const val CHANNEL_ID = "liteclass_reminder"
    const val EXTRA_COURSE_NAME = "course_name"
    const val EXTRA_COURSE_ROOM = "course_room"
    const val EXTRA_REMIND_MIN = "remind_min"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "課前提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "上課前自動跳出下一堂課與教室提醒"
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun rescheduleAll(context: Context) {
        ensureChannel(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val courses = CourseStore.loadCourses(context)
        val leadMin = CourseStore.getRemindMinutes(context)

        for (i in 0 until 100) {
            val intent = Intent(context, AlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context, i, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }

        if (leadMin < 0) return

        val now = Calendar.getInstance()
        courses.forEachIndexed { idx, course ->
            if (idx >= 100) return@forEachIndexed
            val trigger = nextTriggerTime(now, course, leadMin)
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra(EXTRA_COURSE_NAME, course.name)
                putExtra(EXTRA_COURSE_ROOM, course.room)
                putExtra(EXTRA_REMIND_MIN, leadMin)
            }
            val pi = PendingIntent.getBroadcast(
                context, idx, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.timeInMillis, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.timeInMillis, pi)
                }
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.timeInMillis, pi)
            }
        }
    }

    private fun nextTriggerTime(now: Calendar, course: Course, leadMin: Int): Calendar {
        val targetCalDay = if (course.dayOfWeek == 7) Calendar.SUNDAY else course.dayOfWeek + 1
        val parts = course.startTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 9
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 10

        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, targetCalDay)
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, -leadMin)
        }
        if (cal.timeInMillis <= now.timeInMillis) {
            cal.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return cal
    }
}
