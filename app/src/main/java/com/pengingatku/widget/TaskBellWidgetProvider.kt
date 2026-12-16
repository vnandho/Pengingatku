package com.pengingatku.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews

class TaskBellWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateOne(context, manager, id) }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, TaskBellWidgetProvider::class.java)
            manager.getAppWidgetIds(component).forEach { updateOne(context, manager, it) }
        }

        private fun editPendingIntent(context: Context, id: Long?, mode: String): PendingIntent {
            val intent = Intent(context, AlarmEditActivity::class.java).apply {
                action = "com.pengingatku.widget.EDIT.$mode.${id ?: "new"}"
                data = Uri.parse("taskbell://edit/${id ?: "new"}/$mode")
                if (id != null) putExtra(AlarmEditActivity.EXTRA_ITEM_ID, id)
                putExtra(AlarmEditActivity.EXTRA_MODE, mode)
            }
            val requestCode = ((id ?: 0L).toInt() * 31) + mode.hashCode()
            return PendingIntent.getActivity(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun togglePendingIntent(context: Context, id: Long): PendingIntent {
            val intent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_TOGGLE
                data = Uri.parse("taskbell://toggle/$id")
                putExtra(WidgetActionReceiver.EXTRA_ITEM_ID, id)
            }
            return PendingIntent.getBroadcast(
                context, (id xor 0x13579BDFL).toInt(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_taskbell)
            val options = manager.getAppWidgetOptions(widgetId)
            val portrait = context.resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
            val primary = options.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val height = primary.takeIf { it > 0 } ?: 180
            val capacity = ((height - 102) / 64).coerceIn(1, 10)
            val all = TaskStore.load(context).sortedWith(compareBy<AlarmItem> { !it.enabled }.thenBy { AlarmScheduler.nextTriggerAt(it) })
            val items = all.take(capacity)
            val more = all.size - items.size
            views.setTextViewText(R.id.widget_header, "Eling · ${all.count { it.enabled }} aktif" + if (more > 0) " · +$more" else "")
            val launch = PendingIntent.getActivity(context, 9000, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_header, launch)
            views.removeAllViews(R.id.widget_rows)
            views.setViewVisibility(R.id.empty_state, if (items.isEmpty()) View.VISIBLE else View.GONE)
            for (item in items) {
                val row = RemoteViews(context.packageName, R.layout.widget_reminder_row)
                row.setTextViewText(R.id.row_time, item.timeLabel())
                row.setTextColor(R.id.row_time, android.graphics.Color.parseColor(if (item.enabled) "#B5EEA2" else "#AAC0AE"))
                row.setTextViewText(R.id.row_note, item.note)
                row.setTextViewText(R.id.row_detail, item.detail.ifBlank { item.repeatLabel() })
                row.setImageViewResource(R.id.row_bell, if (item.enabled) R.drawable.ic_bell_on else R.drawable.ic_bell_off)
                row.setContentDescription(R.id.row_bell, if (item.enabled) "Matikan alarm ${item.note}" else "Aktifkan alarm ${item.note}")
                row.setOnClickPendingIntent(R.id.row_time, editPendingIntent(context, item.id, AlarmEditActivity.MODE_TIME))
                row.setOnClickPendingIntent(R.id.row_note_area, editPendingIntent(context, item.id, AlarmEditActivity.MODE_EDIT))
                row.setOnClickPendingIntent(R.id.row_bell, togglePendingIntent(context, item.id))
                views.addView(R.id.widget_rows, row)
            }
            views.setOnClickPendingIntent(R.id.add_button, editPendingIntent(context, null, AlarmEditActivity.MODE_NEW))
            manager.updateAppWidget(widgetId, views)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateOne(context, appWidgetManager, appWidgetId)
    }
}
