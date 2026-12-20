package com.aryan.reader

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.aryan.reader.stats.ReadingGoalType
import com.aryan.reader.stats.ReadingStatsStore
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private class WidgetData(val title: String, val goalText: String, val progress: Float)

private fun loadData(context: Context): WidgetData {
    val title = context.getSharedPreferences("reader_widget", Context.MODE_PRIVATE).getString("title", null)
    ReadingStatsStore.init(context)
    val snapshot = ReadingStatsStore.state.value
    val today = snapshot.days[LocalDate.now()]
    val goal = snapshot.goal
    if (!goal.isActive) return WidgetData(title ?: "Buch öffnen", "Kein Tagesziel gesetzt", 0f)
    val time = goal.type == ReadingGoalType.TIME
    val done = if (time) ((today?.seconds ?: 0L) / 60).toInt() else today?.pages ?: 0
    return WidgetData(
        title ?: "Buch öffnen",
        "Tagesziel: $done / ${goal.target} " + if (time) "Min." else "Seiten",
        (done / goal.target.toFloat()).coerceIn(0f, 1f),
    )
}

/** Home screen widget in Glance: last opened book and today's goal, in the phone's Material You colours. */
class ReaderWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = runCatching { loadData(context) }.getOrDefault(WidgetData("Buch öffnen", "", 0f))
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        provideContent {
            GlanceTheme {
                Column(
                    GlanceModifier.fillMaxSize()
                        .background(GlanceTheme.colors.widgetBackground)
                        .cornerRadius(28.dp)
                        .padding(16.dp)
                        .let { if (launch != null) it.clickable(actionStartActivity(launch)) else it },
                ) {
                    Text("Weiterlesen", style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                    Text(
                        data.title,
                        maxLines = 2,
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Text(data.goalText, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
                    Spacer(GlanceModifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = data.progress,
                        modifier = GlanceModifier.fillMaxWidth(),
                        color = GlanceTheme.colors.primary,
                        backgroundColor = GlanceTheme.colors.secondaryContainer,
                    )
                }
            }
        }
    }
}

class ReaderWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ReaderWidget()
}

/** Called by the app when something the widget shows has changed. */
object ReaderWidgetProvider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun rememberBook(context: Context, title: String) {
        context.applicationContext.getSharedPreferences("reader_widget", Context.MODE_PRIVATE).edit().putString("title", title).apply()
        refresh(context)
    }

    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatching { ReaderWidget().updateAll(app) } }
    }
}
