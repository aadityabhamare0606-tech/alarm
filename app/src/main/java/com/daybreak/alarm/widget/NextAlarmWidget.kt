package com.daybreak.alarm.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.daybreak.alarm.Graph
import com.daybreak.alarm.MainActivity
import com.daybreak.alarm.R
import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.data.streakOf
import com.daybreak.alarm.ui.formatClock
import com.daybreak.alarm.ui.formatDuration
import java.time.LocalDate

/** Home-screen widget: next alarm, time until it rings, and your morning streak. */
class NextAlarmWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        render(context, manager, ids)
    }

    companion object {
        fun updateAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(context, NextAlarmWidget::class.java))
                if (ids.isNotEmpty()) render(context, manager, ids)
            }
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val views = RemoteViews(context.packageName, R.layout.widget_next_alarm)
            val now = System.currentTimeMillis()
            val next = AlarmScheduler.nextOverall(Graph.alarms.alarms.value, now)
            val streak = streakOf(Graph.stats.records.value, LocalDate.now().toEpochDay())
            if (next != null) {
                views.setTextViewText(R.id.widget_time, formatClock(context, next.second))
                val sub = "in ${formatDuration(next.second - now)}" + if (streak > 1) "  ·  🔥 $streak" else ""
                views.setTextViewText(R.id.widget_sub, sub)
            } else {
                views.setTextViewText(R.id.widget_time, "--:--")
                views.setTextViewText(R.id.widget_sub, "Tap to set an alarm")
            }
            val open = PendingIntent.getActivity(
                context,
                11,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            manager.updateAppWidget(ids, views)
        }
    }
}
