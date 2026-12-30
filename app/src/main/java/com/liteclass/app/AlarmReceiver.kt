package com.liteclass.app

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra(AlarmScheduler.EXTRA_COURSE_NAME) ?: "課程提醒"
        val room = intent.getStringExtra(AlarmScheduler.EXTRA_COURSE_ROOM).orEmpty()
        val leadMin = intent.getIntExtra(AlarmScheduler.EXTRA_REMIND_MIN, 20)

        AlarmScheduler.ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (leadMin > 0) "下一堂課 · ${leadMin}分鐘後開始" else "上課囉！"
        val body = if (room.isNotBlank()) "$name\n$room" else name

        val notification = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(name)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify((System.currentTimeMillis() and 0xFFFF).toInt(), notification)

        AlarmScheduler.rescheduleAll(context)
        ClassWidgetProvider.refreshAll(context)
    }
}
