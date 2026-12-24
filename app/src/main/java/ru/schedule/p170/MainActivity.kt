package ru.schedule.p170

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ScheduleApp() }
    }
}

private enum class Tab { HOME, SCHEDULE, NOTES, PROFILE }

@Composable
private fun ScheduleApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("schedule_settings", 0) }
    var language by rememberSaveable { mutableStateOf(preferences.getString("language", "ru") ?: "ru") }
    var appearance by rememberSaveable { mutableStateOf(preferences.getString("appearance", "system") ?: "system") }
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var gameScreen by rememberSaveable { mutableStateOf<String?>(null) }
    val dark = when (appearance) {
        "dark" -> true
        "light" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    val schedule = remember { mutableStateMapOf<LocalDate, List<Lesson>>() }
    var loading by remember { mutableStateOf(false) }
    var scheduleError by remember { mutableStateOf<String?>(null) }
    var serverNote by remember { mutableStateOf<String?>(null) }
    var maintenance by remember { mutableStateOf<Maintenance?>(null) }
    var availableUpdate by remember { mutableStateOf<AppRelease?>(null) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var weekStart by rememberSaveable { mutableStateOf(LocalDate.now().with(DayOfWeek.MONDAY)) }
    var selectedDate by rememberSaveable { mutableStateOf(LocalDate.now()) }
    val scope = rememberCoroutineScope()
    var scheduleRequestId by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val initialLoadComplete = remember { mutableStateOf(false) }
    val currentTab by rememberUpdatedState(tab)
    val currentWeekStart by rememberUpdatedState(weekStart)

    fun loadSchedule(from: LocalDate, days: Int) {
        scheduleRequestId += 1
        val requestId = scheduleRequestId
        scope.launch {
            loading = true
            scheduleError = null
            try {
                val (lessons, note) = ScheduleApi.schedule(from, days)
                if (requestId != scheduleRequestId) return@launch
                for (offset in 0 until days) schedule[from.plusDays(offset.toLong())] = emptyList()
                lessons.groupBy { runCatching { LocalDate.parse(it.dateKey) }.getOrNull() }
                    .forEach { (date, items) ->
                        if (date != null) schedule[date] = items.distinctBy { "${it.dateKey}|${it.time}|${it.lesson}|${it.teacher}|${it.room}" }
                            .sortedWith(compareBy<Lesson> { it.startMinutes }.thenBy { it.time })
                    }
                serverNote = note
                if (from == LocalDate.now().with(DayOfWeek.MONDAY) && days >= 14) {
                    WidgetScheduleCache.save(context, lessons)
                    try {
                        WidgetScheduleUpdater.updateAll(context)
                    } catch (widgetError: Exception) {
                        Log.w("ScheduleWidgets", "Could not update cached widgets", widgetError)
                    }
                }
            } catch (error: Exception) {
                if (requestId == scheduleRequestId) scheduleError = error.message ?: "Неизвестная ошибка."
            } finally {
                if (requestId == scheduleRequestId) loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val monday = LocalDate.now().with(DayOfWeek.MONDAY)
        loadSchedule(monday, 28)
        initialLoadComplete.value = true
        runCatching { ScheduleApi.maintenance() }.onSuccess { maintenance = it }
        runCatching { AppUpdater.check(context) }.onSuccess { availableUpdate = it }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START && initialLoadComplete.value) {
                if (currentTab == Tab.SCHEDULE) loadSchedule(currentWeekStart, 7)
                else loadSchedule(LocalDate.now().with(DayOfWeek.MONDAY), 28)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(tab, weekStart) {
        if (tab == Tab.SCHEDULE) loadSchedule(weekStart, 7)
    }
    LaunchedEffect(language) { preferences.edit().putString("language", language).apply() }
    LaunchedEffect(appearance) { preferences.edit().putString("appearance", appearance).apply() }

    ScheduleTheme(dark) {
        availableUpdate?.let { release ->
            AlertDialog(
                onDismissRequest = {
                    if (!updateDownloading) availableUpdate = null
                },
                title = { Text(tr(language, "update_available") + " ${release.version}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (updateDownloading) tr(language, "downloading_update")
                            else release.notes.ifBlank { tr(language, "update_message") }
                        )
                        updateError?.let { Text(it) }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !updateDownloading,
                        onClick = {
                            updateError = null
                            if (release.apkUrl == null) {
                                AppUpdater.openRelease(context, release)
                            } else {
                                updateDownloading = true
                                scope.launch {
                                    try {
                                        val apk = AppUpdater.download(context, release)
                                        AppUpdater.install(context, apk)
                                    } catch (error: Exception) {
                                        updateError = tr(language, "update_error")
                                    } finally {
                                        updateDownloading = false
                                    }
                                }
                            }
                        }
                    ) {
                        Text(tr(language, "download_update"))
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !updateDownloading,
                        onClick = { availableUpdate = null }
                    ) {
                        Text(tr(language, "later"))
                    }
                }
            )
        }
        Scaffold(
            bottomBar = {
                if (gameScreen == null) {
                    val navItems = listOf(
                        IosTabItem(tr(language, "home"), Icons.Outlined.Home),
                        IosTabItem(tr(language, "schedule"), Icons.Outlined.CalendarMonth),
                        IosTabItem(tr(language, "notes"), Icons.AutoMirrored.Outlined.MenuBook),
                        IosTabItem(tr(language, "profile"), Icons.Outlined.PersonOutline)
                    )
                    IosTabBar(navItems, tab.ordinal) { tab = Tab.values()[it] }
                }
            }
        ) { padding ->
            Surface(
                modifier = Modifier.fillMaxSize().padding(padding),
                color = MaterialTheme.colorScheme.background
            ) {
                when (gameScreen) {
                    "menu" -> GamesHub(
                        language = language,
                        onBack = { gameScreen = null },
                        onSelect = { gameScreen = it }
                    )
                    "leaderboard" -> LeaderboardScreen(
                        language = language,
                        onBack = { gameScreen = "menu" },
                        preferences = preferences
                    )
                    "2048" -> Game2048Screen(language, { gameScreen = "menu" }, preferences)
                    "snake" -> SnakeGameScreen(language, { gameScreen = "menu" }, preferences)
                    "mahjong" -> MahjongGameScreen(language, { gameScreen = "menu" }, preferences)
                    "tetris" -> TetrisGameScreen(language, { gameScreen = "menu" }, preferences)
                    null -> when (tab) {
                        Tab.HOME -> HomeScreen(
                            language, schedule, loading, scheduleError, maintenance,
                            onRetry = { loadSchedule(LocalDate.now().with(DayOfWeek.MONDAY), 28) }
                        )
                        Tab.SCHEDULE -> ScheduleScreen(
                            language, schedule, loading, scheduleError, serverNote,
                            weekStart, selectedDate,
                            onWeekShift = { amount ->
                                weekStart = weekStart.plusWeeks(amount.toLong())
                                selectedDate = if (LocalDate.now() in weekStart..weekStart.plusDays(6)) {
                                    LocalDate.now()
                                } else weekStart
                            },
                            onDateSelected = { selectedDate = it },
                            onRetry = { loadSchedule(weekStart, 7) }
                        )
                        Tab.NOTES -> NotesScreen(language)
                        Tab.PROFILE -> ProfileScreen(
                            language, appearance,
                            onLanguage = { language = it },
                            onAppearance = { appearance = it },
                            onGame = { gameScreen = "menu" }
                        )
                    }
                    else -> Unit
                }
            }
        }
    }
}

fun locale(language: String) = if (language == "en") Locale.ENGLISH else Locale("ru")
fun formatDate(date: LocalDate, language: String, format: String) =
    date.format(DateTimeFormatter.ofPattern(format, locale(language)))
