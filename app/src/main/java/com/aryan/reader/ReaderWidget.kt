package com.aryan.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.size
import androidx.glance.layout.width
import com.aryan.reader.data.RecentFileItem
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
import com.aryan.reader.R

private class WidgetData(
    val title: String,
    val author: String,
    val progress: Int,
    val cover: Bitmap?,
    val goalText: String,
    val goalProgress: Float,
)

private fun loadCover(path: String?): Bitmap? {
    if (path.isNullOrBlank()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = (bounds.outWidth / 260).coerceAtLeast(1)
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()
}

private fun loadData(context: Context): WidgetData {
    val book = context.getSharedPreferences("reader_widget", Context.MODE_PRIVATE)
    ReadingStatsStore.init(context)
    val snapshot = ReadingStatsStore.state.value
    val today = snapshot.days[LocalDate.now()]
    val goal = snapshot.goal
    val time = goal.type == ReadingGoalType.TIME
    val done = if (time) ((today?.seconds ?: 0L) / 60).toInt() else today?.pages ?: 0
    return WidgetData(
        title = book.getString("title", null) ?: context.getString(R.string.widget_no_book),
        author = book.getString("author", "").orEmpty(),
        progress = book.getInt("progress", 0),
        cover = loadCover(book.getString("cover", null)),
        goalText = if (goal.isActive) context.getString(if (time) R.string.widget_goal_minutes else R.string.widget_goal_pages, done, goal.target) else context.getString(R.string.widget_no_goal),
        goalProgress = if (goal.isActive) (done / goal.target.toFloat()).coerceIn(0f, 1f) else 0f,
    )
}

/** Home screen widget in Glance: a continue-reading card with cover, like the start screen, plus today's goal. */
class ReaderWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = runCatching { loadData(context) }.getOrDefault(WidgetData(context.getString(R.string.widget_open_book), "", 0, null, "", 0f))
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        provideContent {
            GlanceTheme {
                Row(
                    GlanceModifier.fillMaxSize()
                        .background(GlanceTheme.colors.primaryContainer)
                        .cornerRadius(28.dp)
                        .padding(14.dp)
                        .let { if (launch != null) it.clickable(actionStartActivity(launch)) else it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val coverModifier = GlanceModifier.size(78.dp, 117.dp).cornerRadius(16.dp)
                    if (data.cover != null) {
                        Image(ImageProvider(data.cover), null, coverModifier, ContentScale.Crop)
                    } else {
                        Box(coverModifier.background(GlanceTheme.colors.secondaryContainer), contentAlignment = Alignment.Center) {
                            Text("📖", style = TextStyle(fontSize = 28.sp))
                        }
                    }
                    Spacer(GlanceModifier.width(14.dp))
                    Column(GlanceModifier.fillMaxHeight().defaultWeight()) {
                        Text(context.getString(R.string.widget_continue), style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                        Text(
                            data.title,
                            maxLines = 2,
                            style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        )
                        if (data.author.isNotBlank()) {
                            Text(data.author, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 12.sp))
                        }
                        Spacer(GlanceModifier.defaultWeight())
                        Text(context.getString(R.string.widget_percent_read, data.progress), style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 11.sp))
                        Spacer(GlanceModifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = data.progress / 100f,
                            modifier = GlanceModifier.fillMaxWidth(),
                            color = GlanceTheme.colors.primary,
                            backgroundColor = GlanceTheme.colors.surface,
                        )
                        Spacer(GlanceModifier.height(8.dp))
                        Text(data.goalText, style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer, fontSize = 11.sp))
                        Spacer(GlanceModifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = data.goalProgress,
                            modifier = GlanceModifier.fillMaxWidth(),
                            color = GlanceTheme.colors.tertiary,
                            backgroundColor = GlanceTheme.colors.surface,
                        )
                    }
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

    /** Stores what the start screen shows as "continue reading" and redraws the widget when it changed. */
    fun sync(context: Context, book: RecentFileItem?) {
        if (book == null) return
        val app = context.applicationContext
        app.getSharedPreferences("reader_widget", Context.MODE_PRIVATE).edit()
            .putString("title", book.title ?: book.displayName)
            .putString("author", book.author.orEmpty())
            .putInt("progress", (book.progressPercentage ?: 0f).toInt().coerceIn(0, 100))
            .putString("cover", book.coverImagePath)
            .apply()
        refresh(app)
    }

    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatching { ReaderWidget().updateAll(app) } }
    }
}
