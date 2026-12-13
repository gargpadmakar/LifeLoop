package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.WidgetStateStore

class LifeLoopSummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = WidgetStateStore(context).loadSummary()
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.lifeloop_widget).apply {
                setTextViewText(R.id.widget_promises_count, snapshot.openPromisesCount.toString())
                setTextViewText(R.id.widget_overdue_count, snapshot.overdueCount.toString())
                setTextViewText(R.id.widget_waiting_count, snapshot.waitingCount.toString())
                setTextViewText(R.id.widget_next_focus, snapshot.nextFocusHeadline)

                setOnClickPendingIntent(R.id.widget_root, createDeepLinkIntent(context, "home", 10))
                setOnClickPendingIntent(R.id.widget_capture_btn, createDeepLinkIntent(context, "capture", 11))
                setOnClickPendingIntent(R.id.widget_promises_tile, createDeepLinkIntent(context, "promises", 12))
                setOnClickPendingIntent(R.id.widget_overdue_tile, createDeepLinkIntent(context, "promises", 13))
                setOnClickPendingIntent(R.id.widget_waiting_tile, createDeepLinkIntent(context, "waiting", 14))
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun createDeepLinkIntent(context: Context, route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("lifeloop://$route")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        fun refreshAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, LifeLoopSummaryWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val updateIntent = Intent(appContext, LifeLoopSummaryWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(updateIntent)
            }
        }
    }
}
