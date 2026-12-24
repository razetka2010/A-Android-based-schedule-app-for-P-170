package ru.schedule.p170

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun HomeScreen(
    language: String,
    lessonsByDate: Map<LocalDate, List<Lesson>>,
    loading: Boolean,
    error: String?,
    maintenance: Maintenance?,
    onRetry: () -> Unit
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = LocalDateTime.now()
            val untilNextMinute = 60_000L - (current.second * 1_000L + current.nano / 1_000_000L)
            delay(untilNextMinute)
            now = LocalDateTime.now()
        }
    }
    val today = now.toLocalDate()
    val lessons = lessonsByDate[today].orEmpty()
    val upcoming = lessonsByDate.toSortedMap().values.flatten()
        .firstOrNull { (it.endDateTime() ?: LocalDateTime.MIN) > now }
    val refreshState = rememberPullRefreshState(refreshing = loading, onRefresh = onRetry)
    Box(Modifier.fillMaxSize().pullRefresh(refreshState)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(formatDate(today, language, "EEEE, d MMMM"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr(language, "hello"), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("${tr(language, "group")} $STUDENT_GROUP", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (maintenance?.enabled == true) {
                item { InfoCard("⚠  ${maintenance.message}") }
            }
            if (!error.isNullOrBlank() && lessonsByDate.isEmpty()) {
                item { ErrorContent(language, error, onRetry) }
            } else if (loading && lessonsByDate.isEmpty()) {
                item { LoadingContent() }
            } else {
                if (!error.isNullOrBlank()) item { InfoCard(error) }
                item {
                    if (upcoming == null) {
                        InfoCard(tr(language, "no_upcoming"))
                    } else {
                        val start = upcoming.startDateTime()
                        val end = upcoming.endDateTime()
                        val ongoing = start != null && start <= now && (end ?: now) > now
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            if (MaterialTheme.colorScheme.background == Color.Black) Color(0xFF005BC4)
                                            else Color(0xFF5AA0FF)
                                        )
                                    )
                                )
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Text(tr(language, if (ongoing) "ongoing" else "upcoming"), color = Color.White.copy(alpha = .8f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(upcoming.title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (runCatching { LocalDate.parse(upcoming.dateKey) }.getOrNull() != today) {
                                Text(formatDate(runCatching { LocalDate.parse(upcoming.dateKey) }.getOrDefault(today), language, "EEEE, d MMMM"), color = Color.White.copy(alpha = .9f))
                            }
                            Text("${upcoming.time}${if (upcoming.room.isBlank()) "" else "  ·  ${tr(language, "room")} ${upcoming.room}"}", color = Color.White)
                            if (upcoming.teacher.isNotBlank()) Text(upcoming.teacher, color = Color.White.copy(alpha = .9f))
                            val countdownTarget = if (ongoing) end else start
                            if (countdownTarget != null) {
                                val minutes = java.time.Duration.between(now, countdownTarget).toMinutes().coerceAtLeast(0)
                                val hours = minutes / 60
                                val remainingMinutes = minutes % 60
                                val timeLeft = if (language == "ru") {
                                    if (hours > 0) "${hours}ч ${remainingMinutes}м" else "${minutes}м"
                                } else {
                                    if (hours > 0) "${hours}h ${remainingMinutes}m" else "${minutes}m"
                                }
                                Text(
                                    "${tr(language, if (ongoing) "ends_in" else "starts_in")} $timeLeft",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(language, "today"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("${lessons.size} ${tr(language, "lessons")}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (lessons.isEmpty()) InfoCard(tr(language, "no_today"))
                        else LessonList(lessons, language)
                    }
                }
            }
        }
        PullRefreshIndicator(
            refreshing = loading,
            state = refreshState,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun ScheduleScreen(
    language: String,
    lessonsByDate: Map<LocalDate, List<Lesson>>,
    loading: Boolean,
    error: String?,
    serverNote: String?,
    weekStart: LocalDate,
    selectedDate: LocalDate,
    onWeekShift: (Int) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onRetry: () -> Unit
) {
    val days = (0..6).map { weekStart.plusDays(it.toLong()) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item { Text(tr(language, "schedule"), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onWeekShift(-1) }) { Text("‹") }
                Spacer(Modifier.weight(1f))
                Text(
                    "${formatDate(weekStart, language, "d MMM")} – ${formatDate(weekStart.plusDays(6), language, "d MMM")}",
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onWeekShift(1) }) { Text("›") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                days.forEach { date ->
                    val selected = date == selectedDate
                    val chipBackground by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        label = "schedule-day-background-${date}"
                    )
                    Column(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(chipBackground)
                            .iosClickable { onDateSelected(date) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(formatDate(date, language, "EE").uppercase(locale(language)), fontSize = 10.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${date.dayOfMonth}", fontWeight = FontWeight.Bold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                        Box(Modifier.size(5.dp).clip(CircleShape).background(
                            if (lessonsByDate[date].orEmpty().isNotEmpty()) {
                                if (selected) Color.White else MaterialTheme.colorScheme.primary
                            } else Color.Transparent
                        ))
                    }
                }
            }
        }
        item {
            AnimatedContent(
                targetState = selectedDate,
                transitionSpec = {
                    (slideInHorizontally { it / 5 } + fadeIn())
                        .togetherWith(slideOutHorizontally { -it / 5 } + fadeOut())
                },
                label = "schedule-selected-date"
            ) { date ->
                Text(
                    formatDate(date, language, "EEEE, d MMMM").replaceFirstChar { it.titlecase(locale(language)) },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        item {
            AnimatedContent(
                targetState = selectedDate,
                transitionSpec = {
                    (slideInHorizontally { it / 6 } + fadeIn())
                        .togetherWith(slideOutHorizontally { -it / 6 } + fadeOut())
                },
                label = "schedule-selected-lessons"
            ) { date ->
                val selectedLessons = lessonsByDate[date].orEmpty()
                when {
                    !error.isNullOrBlank() && selectedLessons.isEmpty() -> ErrorContent(language, error, onRetry)
                    loading && selectedLessons.isEmpty() -> LoadingContent()
                    selectedLessons.isEmpty() -> InfoCard(serverNote ?: tr(language, "no_day"))
                    else -> LessonList(selectedLessons, language)
                }
            }
        }
    }
}

@Composable
private fun LessonList(lessons: List<Lesson>, language: String) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column {
            lessons.forEachIndexed { index, lesson ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.width(50.dp)) {
                        Text(lesson.startText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        lesson.endText?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                    }
                    IosIconTile(
                        subjectIcon(lesson.title),
                        modifier = Modifier.padding(horizontal = 12.dp).size(40.dp)
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(lesson.title, fontWeight = FontWeight.SemiBold)
                        val details = listOfNotNull(
                            lesson.kind.takeIf(String::isNotBlank),
                            lesson.room.takeIf(String::isNotBlank)?.let { "${tr(language, "room")} $it" },
                            lesson.teacher.takeIf(String::isNotBlank)
                        ).joinToString(" · ")
                        if (details.isNotBlank()) Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (index != lessons.lastIndex) HorizontalDivider(Modifier.padding(start = 78.dp))
            }
        }
    }
}

@Composable
fun ErrorContent(language: String, message: String, onRetry: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("⚠", fontSize = 30.sp)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onRetry) { Text(tr(language, "retry")) }
        }
    }
}

@Composable
fun LoadingContent() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
fun InfoCard(message: String) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Text(message, Modifier.fillMaxWidth().padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ProfileScreen(
    language: String,
    appearance: String,
    onLanguage: (String) -> Unit,
    onAppearance: (String) -> Unit,
    onGame: () -> Unit
) {
    var section by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = section.isNotEmpty()) { section = "" }
    Box(
        Modifier.fillMaxSize().pointerInput(section) {
            var beganAtEdge = false
            var horizontalDistance = 0f
            detectHorizontalDragGestures(
                onDragStart = { point ->
                    beganAtEdge = section.isNotEmpty() && point.x <= 36.dp.toPx()
                    horizontalDistance = 0f
                },
                onHorizontalDrag = { change, amount ->
                    if (beganAtEdge && amount > 0) {
                        horizontalDistance += amount
                        change.consume()
                    }
                },
                onDragEnd = {
                    if (beganAtEdge && horizontalDistance > 80.dp.toPx()) section = ""
                }
            )
        }
    ) {
        AnimatedContent(
            targetState = section,
            transitionSpec = {
                if (targetState.isNotEmpty()) {
                    (slideInHorizontally { it } + fadeIn())
                        .togetherWith(slideOutHorizontally { -it } + fadeOut())
                } else {
                    (slideInHorizontally { -it } + fadeIn())
                        .togetherWith(slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "profile-settings-navigation"
        ) { destination ->
            if (destination.isEmpty()) {
                ProfileHomeContent(language, onGame) { section = it }
            } else {
                SettingsDetailScreen(
                    language = language,
                    section = destination,
                    appearance = appearance,
                    onBack = { section = "" },
                    onLanguage = onLanguage,
                    onAppearance = onAppearance
                )
            }
        }
    }
}

@Composable
private fun ProfileHomeContent(language: String, onGame: () -> Unit, onSection: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(tr(language, "profile"), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold) }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surface)))
                    .padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    IosIconTile(Icons.Outlined.PersonOutline, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(tr(language, "student"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF3159C9), Color(0xFF6748B8))))
                    .iosClickable(onGame).padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = .17f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.SportsEsports, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(tr(language, "games"), Modifier.weight(1f), color = Color.White,
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("›", color = Color.White, fontSize = 26.sp)
                }
            }
        }
        item { Text(tr(language, "settings"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column {
                    ProfileRow(Icons.Outlined.Language, tr(language, "language")) { onSection("language") }
                    HorizontalDivider()
                    ProfileRow(Icons.Outlined.Palette, tr(language, "appearance")) { onSection("appearance") }
                    HorizontalDivider()
                    ProfileRow(Icons.Outlined.Info, tr(language, "about")) { onSection("about") }
                }
            }
        }
    }
}

@Composable
private fun SettingsDetailScreen(
    language: String,
    section: String,
    appearance: String,
    onBack: () -> Unit,
    onLanguage: (String) -> Unit,
    onAppearance: (String) -> Unit
) {
    val context = LocalContext.current
    val packageInfo = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageInfo.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        packageInfo.versionCode.toLong()
    }
    val title = when (section) {
        "language" -> tr(language, "language")
        "appearance" -> tr(language, "appearance")
        else -> tr(language, "about")
    }
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NotesBackButton(language, onBack)
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        when (section) {
            "language" -> SettingsCard(tr(language, "app_language")) {
                SettingChoice(tr(language, "russian"), language == "ru") { onLanguage("ru") }
                SettingChoice("English", language == "en") { onLanguage("en") }
            }
            "appearance" -> SettingsCard(tr(language, "theme")) {
                listOf("system" to "system", "light" to "light", "dark" to "dark").forEach { (value, key) ->
                    SettingChoice(tr(language, key), appearance == value) { onAppearance(value) }
                }
                Text(
                    tr(language, "theme_saved"),
                    Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            else -> SettingsCard(tr(language, "about")) {
                Text("Schedule", Modifier.padding(12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${tr(language, "version")}: ${packageInfo.versionName ?: "—"}",
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
                Text(
                    "${tr(language, "build")}: $versionCode",
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
                Text(tr(language, "about_text"), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().iosClickable(onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIconTile(icon, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 22.sp)
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(title, Modifier.padding(8.dp), fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun SettingChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().iosClickable(onClick).padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f))
        if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
