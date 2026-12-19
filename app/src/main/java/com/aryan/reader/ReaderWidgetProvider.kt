package com.aryan.reader

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.aryan.reader.stats.ReadingGoalType
import com.aryan.reader.stats.ReadingStatsStore
import java.time.LocalDate

/** Home screen widget: the book last opened plus the progress of today's reading goal. */
class ReaderWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, build(context)) }
    }

    companion object {
        private const val PREFS = "reader_widget"

        fun rememberBook(context: Context, title: String) {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("title", title).apply()
            refresh(context)
        }

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ReaderWidgetProvider::class.java))
            ids.forEach { manager.updateAppWidget(it, build(context)) }
        }

        private fun build(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.reader_widget)
            val title = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("title", null)
            views.setTextViewText(R.id.widget_title, title ?: "Buch öffnen")
            ReadingStatsStore.init(context)
            val snapshot = ReadingStatsStore.state.value
            val today = snapshot.days[LocalDate.now()]
            val goal = snapshot.goal
            if (goal.isActive && today != null || goal.isActive) {
                val done = if (goal.type == ReadingGoalType.TIME) ((today?.seconds ?: 0L) / 60).toInt() else today?.pages ?: 0
                val unit = if (goal.type == ReadingGoalType.TIME) "Min." else "Seiten"
                views.setTextViewText(R.id.widget_goal, "Tagesziel: $done / ${goal.target} $unit")
                views.setProgressBar(R.id.widget_progress, 100, (done * 100 / goal.target).coerceIn(0, 100), false)
            } else {
                views.setTextViewText(R.id.widget_goal, "Kein Tagesziel gesetzt")
                views.setProgressBar(R.id.widget_progress, 100, 0, false)
            }
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            if (launch != null) {
                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
                )
            }
            return views
        }
    }
}
