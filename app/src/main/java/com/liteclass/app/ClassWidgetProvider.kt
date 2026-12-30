package com.liteclass.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews

class ClassWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            refreshAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.liteclass.app.ACTION_WIDGET_REFRESH"

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ClassWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, mgr, id)
            }
        }

        private fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_class)
            val next = CourseStore.findNextCourse(context)

            if (next != null) {
                val c = next.course
                val sub = buildString {
                    append("${c.startTime} - ${c.endTime}")
                    if (c.room.isNotBlank()) append("  ·  ${c.room}")
                }
                views.setTextViewText(R.id.widget_title, c.name)
                views.setTextViewText(R.id.widget_subtitle, sub)
                views.setTextViewText(R.id.widget_badge, next.badgeText)
                try {
                    views.setInt(R.id.widget_accent, "setBackgroundColor", Color.parseColor(c.colorHex))
                } catch (_: Exception) {
                    views.setInt(R.id.widget_accent, "setBackgroundColor", Color.parseColor("#5B9DFF"))
                }
            } else {
                views.setTextViewText(R.id.widget_title, "目前沒有課程")
                views.setTextViewText(R.id.widget_subtitle, "點此新增或匯入課表圖片")
                views.setTextViewText(R.id.widget_badge, "空閒")
            }

            val intent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)

            mgr.updateAppWidget(appWidgetId, views)
        }
    }
}
