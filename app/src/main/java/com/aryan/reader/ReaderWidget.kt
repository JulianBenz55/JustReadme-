package com.aryan.reader

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.RemoteViews
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.stats.ReadingGoalType
import com.aryan.reader.stats.ReadingStatsStore
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/*
 * Two home screen widgets. The art is drawn into a bitmap (see WidgetArt.kt) so they can have any
 * shape; the movement comes from animated vectors in indeterminate progress bars, which is one of the
 * few ways to animate inside RemoteViews.
 */

private const val BOOK_PREFS = "reader_widget"

private fun loadCover(path: String?): Bitmap? {
    if (path.isNullOrBlank()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = (bounds.outWidth / 260).coerceAtLeast(1)
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()
}

private fun loadGoal(context: Context): WidgetGoal {
    ReadingStatsStore.init(context)
    val snapshot = ReadingStatsStore.state.value
    val goal = snapshot.goal
    val inPages = goal.type == ReadingGoalType.PAGES
    val today = LocalDate.now()
    val stat = snapshot.days[today]
    val done = if (inPages) stat?.pages ?: 0 else ((stat?.seconds ?: 0L) / 60).toInt()

    // Consecutive days with reading. A day that has not been read yet does not break the streak.
    fun readOn(day: LocalDate) = snapshot.days[day]?.let { it.seconds > 0L || it.pages > 0 } == true
    var day = if (readOn(today)) today else today.minusDays(1)
    var streak = 0
    while (readOn(day)) {
        streak++
        day = day.minusDays(1)
    }
    return WidgetGoal(done, if (goal.isActive) goal.target else 0, inPages, streak)
}

private fun loadBook(context: Context): WidgetBook {
    val prefs = context.getSharedPreferences(BOOK_PREFS, Context.MODE_PRIVATE)
    return WidgetBook(
        title = prefs.getString("title", null) ?: context.getString(R.string.widget_no_book),
        author = prefs.getString("author", "").orEmpty(),
        progress = prefs.getInt("progress", 0),
        cover = loadCover(prefs.getString("cover", null)),
    )
}

/** Widget width in pixels, limited so the bitmap stays well below the RemoteViews memory limit. */
private fun widgetWidthPx(context: Context, options: Bundle, fallbackDp: Int): Int {
    val dp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, fallbackDp).takeIf { it > 0 } ?: fallbackDp
    return (dp * context.resources.displayMetrics.density).toInt().coerceIn(200, 900)
}

private fun RemoteViews.openAppOnClick(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    setOnClickPendingIntent(
        R.id.widget_root,
        PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
    )
}

private fun updateBookWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
    if (ids.isEmpty()) return
    val book = loadBook(context)
    val goal = loadGoal(context)
    ids.forEach { id ->
        val views = RemoteViews(context.packageName, R.layout.widget_book)
        val width = widgetWidthPx(context, manager.getAppWidgetOptions(id), 320)
        views.setImageViewBitmap(R.id.widget_art, drawBookWidget(context, width, book, goal))
        views.setContentDescription(
            R.id.widget_art,
            "${book.title}. ${context.getString(R.string.widget_percent_read, book.progress)}",
        )
        views.openAppOnClick(context)
        manager.updateAppWidget(id, views)
    }
}

private fun updateBloomWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
    if (ids.isEmpty()) return
    val goal = loadGoal(context)
    ids.forEach { id ->
        val views = RemoteViews(context.packageName, R.layout.widget_bloom)
        val width = widgetWidthPx(context, manager.getAppWidgetOptions(id), 180).coerceAtMost(600)
        views.setImageViewBitmap(R.id.widget_art, drawBloomWidget(context, width, goal))
        views.setContentDescription(R.id.widget_art, bloomDescription(context, goal))
        views.openAppOnClick(context)
        manager.updateAppWidget(id, views)
    }
}

abstract class ArtWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        ReaderWidgetProvider.refresh(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        ReaderWidgetProvider.refresh(context)
    }
}

/** "Open book": keeps the class name of the previous widget, so widgets already placed stay. */
class ReaderWidgetReceiver : ArtWidgetReceiver()

/** "Reading bloom": daily goal and streak. */
class BloomWidgetReceiver : ArtWidgetReceiver()

/** Called by the app when something the widgets show has changed. */
object ReaderWidgetProvider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Stores what the start screen shows as "continue reading" and redraws the widgets. */
    fun sync(context: Context, book: RecentFileItem?) {
        if (book == null) return
        val app = context.applicationContext
        app.getSharedPreferences(BOOK_PREFS, Context.MODE_PRIVATE).edit()
            .putString("title", book.title ?: book.displayName)
            .putString("author", book.author.orEmpty())
            .putInt("progress", (book.progressPercentage ?: 0f).toInt().coerceIn(0, 100))
            .putString("cover", book.coverImagePath)
            .apply()
        refresh(app)
    }

    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(app)
                updateBookWidgets(app, manager, manager.getAppWidgetIds(ComponentName(app, ReaderWidgetReceiver::class.java)))
                updateBloomWidgets(app, manager, manager.getAppWidgetIds(ComponentName(app, BloomWidgetReceiver::class.java)))
            }
        }
    }
}
