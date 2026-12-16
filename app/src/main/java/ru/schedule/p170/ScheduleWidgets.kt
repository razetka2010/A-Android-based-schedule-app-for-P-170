package ru.schedule.p170

import android.content.Context
import android.content.res.Configuration
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

private const val WIDGET_TAG = "ScheduleWidgets"
private const val WIDGET_PREFS = "schedule_widget_cache"
private const val WIDGET_LESSONS = "lessons"
private const val WIDGET_FAILED = "failed"
private const val WIDGET_REFRESH_WORK = "schedule-widget-periodic-refresh"
private const val WIDGET_INITIAL_WORK = "schedule-widget-initial-refresh"

internal data class WidgetSnapshot(
    val lessons: List<Lesson>,
    val failed: Boolean,
    val hasCache: Boolean
) {
    fun upcomingForDay(now: LocalDateTime): List<Lesson> {
        val upcoming = lessons
            .filter { (it.endDateTime() ?: LocalDateTime.MIN) > now }
            .sortedWith(compareBy<Lesson> { it.startDateTime() ?: LocalDateTime.MAX }.thenBy { it.time })
        val nearestDate = upcoming.firstOrNull()?.dateKey ?: return emptyList()
        return upcoming.filter { it.dateKey == nearestDate }
    }
}

internal object WidgetScheduleCache {
    fun load(context: Context): WidgetSnapshot {
        val preferences = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val raw = preferences.getString(WIDGET_LESSONS, null)
        val lessons = raw?.let { decode(it) }.orEmpty()
        return WidgetSnapshot(
            lessons = lessons,
            failed = preferences.getBoolean(WIDGET_FAILED, raw == null),
            hasCache = raw != null
        )
    }

    fun save(context: Context, lessons: List<Lesson>, failed: Boolean = false) {
        val array = JSONArray()
        lessons.forEach { lesson ->
            array.put(
                JSONObject()
                    .put("dateKey", lesson.dateKey)
                    .put("time", lesson.time)
                    .put("lesson", lesson.lesson)
                    .put("teacher", lesson.teacher)
                    .put("room", lesson.room)
            )
        }
        context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(WIDGET_LESSONS, array.toString())
            .putBoolean(WIDGET_FAILED, failed)
            .apply()
    }

    fun markFailed(context: Context) {
        context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(WIDGET_FAILED, true)
            .apply()
    }

    private fun decode(raw: String): List<Lesson> {
        val array = JSONArray(raw)
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { Lesson.fromJson(it) }
        }
    }
}

private data class WidgetPalette(
    val background: ColorProvider,
    val card: ColorProvider,
    val primary: ColorProvider,
    val text: ColorProvider,
    val secondary: ColorProvider,
    val divider: ColorProvider
)

private fun widgetPalette(context: Context): WidgetPalette {
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    return if (night) {
        WidgetPalette(
            background = ColorProvider(Color(0xFF000000)),
            card = ColorProvider(Color(0xFF1C1C1E)),
            primary = ColorProvider(Color(0xFF0A84FF)),
            text = ColorProvider(Color.White),
            secondary = ColorProvider(Color(0xFF98989D)),
            divider = ColorProvider(Color(0xFF38383A))
        )
    } else {
        WidgetPalette(
            background = ColorProvider(Color(0xFFF2F2F7)),
            card = ColorProvider(Color.White),
            primary = ColorProvider(Color(0xFF007AFF)),
            text = ColorProvider(Color(0xFF000000)),
            secondary = ColorProvider(Color(0xFF6C6C70)),
            divider = ColorProvider(Color(0xFFD1D1D6))
        )
    }
}

private fun widgetLanguage(context: Context): String =
    context.getSharedPreferences("schedule_settings", Context.MODE_PRIVATE)
        .getString("language", "ru")
        ?.takeIf { it == "en" } ?: "ru"

private fun widgetDateLabel(lesson: Lesson, language: String): String {
    val date = runCatching { LocalDate.parse(lesson.dateKey) }.getOrNull() ?: return tr(language, "schedule")
    return formatDate(date, language, "EEE, d MMM")
        .replaceFirstChar { it.titlecase(locale(language)) }
}

private fun widgetClock(target: LocalDateTime, now: LocalDateTime): String {
    val seconds = Duration.between(now, target).seconds.coerceAtLeast(0)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainingSeconds = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, remainingSeconds)
    } else {
        "%02d:%02d".format(minutes, remainingSeconds)
    }
}

private data class LessonPhase(
    val lesson: Lesson?,
    val caption: String,
    val intervalStart: LocalDateTime? = null,
    val intervalEnd: LocalDateTime? = null,
    val ongoing: Boolean = false
)

private fun lessonPhase(lessons: List<Lesson>, now: LocalDateTime, language: String): LessonPhase {
    val lesson = lessons.firstOrNull() ?: return LessonPhase(null, tr(language, "no_upcoming"))
    val start = lesson.startDateTime()
    val end = lesson.endDateTime()
    if (start == null || end == null || start > end) {
        return LessonPhase(lesson, tr(language, "upcoming"))
    }
    return when {
        start <= now && now < end ->
            LessonPhase(lesson, tr(language, "ends_in"), start, end, ongoing = true)
        start > now && Duration.between(now, start).toHours() < 3 ->
            LessonPhase(lesson, tr(language, "starts_in"), now, start)
        else ->
            LessonPhase(lesson, tr(language, "upcoming"))
    }
}

private fun widgetCardModifier(palette: WidgetPalette): GlanceModifier =
    GlanceModifier.fillMaxSize()
        .background(palette.card)
        .cornerRadius(22.dp)
        .padding(14.dp)

private fun labelStyle(palette: WidgetPalette) = TextStyle(
    color = palette.primary,
    fontSize = 12.sp,
    fontWeight = FontWeight.Bold
)

private fun titleStyle(palette: WidgetPalette) = TextStyle(
    color = palette.text,
    fontSize = 16.sp,
    fontWeight = FontWeight.Bold
)

private fun secondaryStyle(palette: WidgetPalette) = TextStyle(
    color = palette.secondary,
    fontSize = 12.sp
)

class LessonsGlanceWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(150.dp, 150.dp),
            DpSize(250.dp, 150.dp),
            DpSize(250.dp, 250.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetScheduleCache.load(context)
        val palette = widgetPalette(context)
        val language = widgetLanguage(context)
        val lessons = snapshot.upcomingForDay(LocalDateTime.now())
        val now = LocalDateTime.now()
        provideContent {
            LessonsWidgetContent(
                lessons = lessons,
                failed = snapshot.failed && !snapshot.hasCache,
                now = now,
                language = language,
                palette = palette
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun LessonsWidgetContent(
    lessons: List<Lesson>,
    failed: Boolean,
    now: LocalDateTime,
    language: String,
    palette: WidgetPalette
) {
    val size = LocalSize.current
    val limit = when {
        size.height >= 230.dp -> 6
        size.width < 190.dp -> 1
        else -> 3
    }
    Column(widgetCardModifier(palette)) {
        if (lessons.isEmpty()) {
            Text(
                tr(language, if (failed) "widget_error" else "no_upcoming"),
                style = secondaryStyle(palette)
            )
        } else {
            Text(widgetDateLabel(lessons.first(), language), style = labelStyle(palette))
            Spacer(GlanceModifier.height(8.dp))
            lessons.take(limit).forEachIndexed { index, lesson ->
                if (index > 0) Spacer(GlanceModifier.height(6.dp))
                if (limit == 1) {
                    Text(lesson.title, style = titleStyle(palette), maxLines = 3)
                    Spacer(GlanceModifier.height(4.dp))
                    Text(lesson.time, style = secondaryStyle(palette))
                    lesson.room.takeIf(String::isNotBlank)?.let {
                        Text("${tr(language, "room")} $it", style = secondaryStyle(palette))
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            lesson.startText,
                            modifier = GlanceModifier.width(48.dp),
                            style = TextStyle(
                                color = palette.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            lesson.title,
                            modifier = GlanceModifier.defaultWeight(),
                            style = secondaryStyle(palette),
                            maxLines = 1
                        )
                        if (lesson.room.isNotBlank()) {
                            Text(
                                "${tr(language, "room")} ${lesson.room}",
                                style = secondaryStyle(palette),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

class CountdownGlanceWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(150.dp, 150.dp), DpSize(250.dp, 150.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetScheduleCache.load(context)
        val now = LocalDateTime.now()
        val language = widgetLanguage(context)
        val palette = widgetPalette(context)
        val lessons = snapshot.upcomingForDay(now)
        provideContent {
            CountdownWidgetContent(
                phase = lessonPhase(lessons, now, language),
                failed = snapshot.failed && !snapshot.hasCache,
                now = now,
                language = language,
                palette = palette,
                compact = LocalSize.current.width < 190.dp
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun CountdownWidgetContent(
    phase: LessonPhase,
    failed: Boolean,
    now: LocalDateTime,
    language: String,
    palette: WidgetPalette,
    compact: Boolean
) {
    Column(widgetCardModifier(palette)) {
        Text(
            if (phase.lesson == null && failed) tr(language, "widget_error") else phase.caption,
            style = labelStyle(palette),
            maxLines = 1
        )
        phase.lesson?.let { lesson ->
            val target = if (phase.ongoing) lesson.endDateTime() else lesson.startDateTime()
            if (target != null && phase.intervalStart != null) {
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    widgetClock(target, now),
                    style = TextStyle(
                        color = palette.text,
                        fontSize = if (compact) 24.sp else 32.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(lesson.title, style = secondaryStyle(palette), maxLines = if (compact) 2 else 1)
                val intervalEnd = phase.intervalEnd
                if (intervalEnd != null) {
                    val total = Duration.between(phase.intervalStart, intervalEnd).seconds.coerceAtLeast(1)
                    val elapsed = Duration.between(phase.intervalStart, now).seconds.coerceAtLeast(0)
                    LinearProgressIndicator(
                        progress = (elapsed.toFloat() / total).coerceIn(0f, 1f),
                        modifier = GlanceModifier.fillMaxWidth().height(4.dp),
                        color = palette.primary,
                        backgroundColor = palette.divider
                    )
                }
            } else {
                Spacer(GlanceModifier.height(6.dp))
                Text(lesson.startText, style = titleStyle(palette))
                Text(lesson.title, style = secondaryStyle(palette), maxLines = 2)
            }
        } ?: Text(tr(language, "no_upcoming"), style = secondaryStyle(palette))
    }
}

class RingGlanceWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetScheduleCache.load(context)
        val now = LocalDateTime.now()
        val language = widgetLanguage(context)
        val palette = widgetPalette(context)
        val lessons = snapshot.upcomingForDay(now)
        provideContent {
            RingWidgetContent(
                phase = lessonPhase(lessons, now, language),
                failed = snapshot.failed && !snapshot.hasCache,
                language = language,
                palette = palette
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun RingWidgetContent(
    phase: LessonPhase,
    failed: Boolean,
    language: String,
    palette: WidgetPalette
) {
    Box(
        modifier = widgetCardModifier(palette),
        contentAlignment = Alignment.Center
    ) {
        phase.intervalEnd?.let {
            Box(
                modifier = GlanceModifier.size(92.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = GlanceModifier.size(76.dp),
                    color = palette.primary
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        phase.caption,
                        style = TextStyle(
                            color = palette.secondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        widgetClock(it, LocalDateTime.now()),
                        style = TextStyle(
                            color = palette.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        } ?: Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (phase.lesson == null && failed) tr(language, "widget_error") else phase.caption,
                style = labelStyle(palette),
                maxLines = 2
            )
            phase.lesson?.let {
                Text(it.startText, style = titleStyle(palette))
            } ?: Text(tr(language, "no_upcoming"), style = secondaryStyle(palette))
        }
    }
}

class DayEndGlanceWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(180.dp, 150.dp), DpSize(250.dp, 150.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetScheduleCache.load(context)
        val now = LocalDateTime.now()
        val language = widgetLanguage(context)
        val palette = widgetPalette(context)
        val lessons = snapshot.upcomingForDay(now)
        provideContent {
            DayEndWidgetContent(
                lessons = lessons,
                failed = snapshot.failed && !snapshot.hasCache,
                now = now,
                language = language,
                palette = palette
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun DayEndWidgetContent(
    lessons: List<Lesson>,
    failed: Boolean,
    now: LocalDateTime,
    language: String,
    palette: WidgetPalette
) {
    Column(widgetCardModifier(palette)) {
        Text(tr(language, "day_end_title"), style = labelStyle(palette))
        val first = lessons.firstOrNull()
        val last = lessons.lastOrNull()
        val firstStart = first?.startDateTime()
        val finalEnd = lessons.mapNotNull(Lesson::endDateTime).maxOrNull()
        if (first != null && firstStart != null && finalEnd != null) {
            Spacer(GlanceModifier.height(4.dp))
            if (Duration.between(now, firstStart).toHours() < 3 && finalEnd > now) {
                Text(
                    widgetClock(finalEnd, now),
                    style = TextStyle(
                        color = palette.text,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            } else {
                Text("${tr(language, "start_at")} ${first.startText}", style = titleStyle(palette))
            }
            Text("${tr(language, "pairs_left")}: ${lessons.size}", style = secondaryStyle(palette))
            last?.let {
                Text(
                    "${tr(language, "last_pair")}: ${it.title}",
                    style = secondaryStyle(palette),
                    maxLines = 2
                )
            }
        } else {
            Text(
                if (failed) tr(language, "widget_error") else tr(language, "no_upcoming"),
                style = secondaryStyle(palette)
            )
        }
    }
}

class LessonsWidgetReceiver : ScheduleWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LessonsGlanceWidget()
}

class CountdownWidgetReceiver : ScheduleWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownGlanceWidget()
}

class RingWidgetReceiver : ScheduleWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RingGlanceWidget()
}

class DayEndWidgetReceiver : ScheduleWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayEndGlanceWidget()
}

abstract class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshScheduler.schedule(context)
    }
}

private object WidgetRefreshScheduler {
    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(
            WIDGET_INITIAL_WORK,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<ScheduleWidgetRefreshWorker>()
                .setConstraints(constraints)
                .build()
        )
        workManager.enqueueUniquePeriodicWork(
            WIDGET_REFRESH_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ScheduleWidgetRefreshWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
        )
    }
}

class ScheduleWidgetRefreshWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        return try {
            val (lessons, _) = ScheduleApi.schedule(LocalDate.now(), 14)
            WidgetScheduleCache.save(applicationContext, lessons)
            WidgetScheduleUpdater.updateAll(applicationContext)
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(WIDGET_TAG, "Could not refresh schedule widgets", error)
            WidgetScheduleCache.markFailed(applicationContext)
            WidgetScheduleUpdater.updateAll(applicationContext)
            Result.retry()
        }
    }
}

internal object WidgetScheduleUpdater {
    suspend fun updateAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val lessons = LessonsGlanceWidget()
        manager.getGlanceIds(LessonsGlanceWidget::class.java).forEach { lessons.update(context, it) }
        val countdown = CountdownGlanceWidget()
        manager.getGlanceIds(CountdownGlanceWidget::class.java).forEach { countdown.update(context, it) }
        val ring = RingGlanceWidget()
        manager.getGlanceIds(RingGlanceWidget::class.java).forEach { ring.update(context, it) }
        val dayEnd = DayEndGlanceWidget()
        manager.getGlanceIds(DayEndGlanceWidget::class.java).forEach { dayEnd.update(context, it) }
    }
}
