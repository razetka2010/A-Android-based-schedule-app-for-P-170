package ru.schedule.p170

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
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
    val colors = if (dark) darkColorScheme(primary = Color(0xFF80B4FF)) else lightColorScheme(primary = Color(0xFF1769E0))
    val schedule = remember { mutableStateMapOf<LocalDate, List<Lesson>>() }
    var loading by remember { mutableStateOf(false) }
    var scheduleError by remember { mutableStateOf<String?>(null) }
    var serverNote by remember { mutableStateOf<String?>(null) }
    var maintenance by remember { mutableStateOf<Maintenance?>(null) }
    var weekStart by rememberSaveable { mutableStateOf(LocalDate.now().with(DayOfWeek.MONDAY)) }
    var selectedDate by rememberSaveable { mutableStateOf(LocalDate.now()) }
    val scope = rememberCoroutineScope()

    fun loadSchedule(from: LocalDate, days: Int) {
        scope.launch {
            loading = true
            scheduleError = null
            try {
                val (lessons, note) = ScheduleApi.schedule(from, days)
                for (offset in 0 until days) schedule[from.plusDays(offset.toLong())] = emptyList()
                lessons.groupBy { runCatching { LocalDate.parse(it.dateKey) }.getOrNull() }
                    .forEach { (date, items) ->
                        if (date != null) schedule[date] = items.distinctBy { "${it.dateKey}|${it.time}|${it.lesson}|${it.teacher}|${it.room}" }
                            .sortedWith(compareBy<Lesson> { it.startMinutes }.thenBy { it.time })
                    }
                serverNote = note
            } catch (error: Exception) {
                scheduleError = error.message ?: "Неизвестная ошибка."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val monday = LocalDate.now().with(DayOfWeek.MONDAY)
        loadSchedule(monday, 28)
        runCatching { ScheduleApi.maintenance() }.onSuccess { maintenance = it }
    }
    LaunchedEffect(tab, weekStart) {
        if (tab == Tab.SCHEDULE) loadSchedule(weekStart, 7)
    }
    LaunchedEffect(language) { preferences.edit().putString("language", language).apply() }
    LaunchedEffect(appearance) { preferences.edit().putString("appearance", appearance).apply() }

    MaterialTheme(colorScheme = colors) {
        Scaffold(
            bottomBar = {
                if (gameScreen == null) NavigationBar {
                    val navItems: List<Triple<Tab, String, ImageVector>> = listOf(
                        Triple(Tab.HOME, "home", Icons.Outlined.Home),
                        Triple(Tab.SCHEDULE, "schedule", Icons.Outlined.CalendarMonth),
                        Triple(Tab.NOTES, "notes", Icons.AutoMirrored.Outlined.MenuBook),
                        Triple(Tab.PROFILE, "profile", Icons.Outlined.PersonOutline)
                    )
                    navItems.forEach { (destination, key, icon) ->
                        NavigationBarItem(
                            selected = tab == destination,
                            onClick = { tab = destination },
                            icon = { Icon(icon, contentDescription = tr(language, key)) },
                            label = { Text(tr(language, key)) }
                        )
                    }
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
                    "2048" -> Game2048Screen(language, { gameScreen = "menu" }, preferences)
                    "snake" -> SnakeGameScreen(language, { gameScreen = "menu" }, preferences)
                    "mahjong" -> MahjongGameScreen(language, { gameScreen = "menu" })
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

@Composable
private fun HomeScreen(
    language: String,
    lessonsByDate: Map<LocalDate, List<Lesson>>,
    loading: Boolean,
    error: String?,
    maintenance: Maintenance?,
    onRetry: () -> Unit
) {
    val today = LocalDate.now()
    val lessons = lessonsByDate[today].orEmpty()
    val now = LocalDateTime.now()
    val upcoming = lessonsByDate.toSortedMap().values.flatten()
        .firstOrNull { (it.endDateTime() ?: LocalDateTime.MIN) > now }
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
                    val ongoing = start != null && start <= now && (upcoming.endDateTime() ?: now) > now
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(BrushColors)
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
}

@Composable
private fun ScheduleScreen(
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
    val lessons = lessonsByDate[selectedDate].orEmpty()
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
                    Column(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onDateSelected(date) }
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
        item { Text(formatDate(selectedDate, language, "EEEE, d MMMM").replaceFirstChar { it.titlecase(locale(language)) }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item {
            when {
                !error.isNullOrBlank() && lessons.isEmpty() -> ErrorContent(language, error, onRetry)
                loading && lessons.isEmpty() -> LoadingContent()
                lessons.isEmpty() -> InfoCard(serverNote ?: tr(language, "no_day"))
                else -> LessonList(lessons, language)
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
                    Text(subjectEmoji(lesson.title), modifier = Modifier.padding(horizontal = 12.dp), fontSize = 22.sp)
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
private fun ErrorContent(language: String, message: String, onRetry: () -> Unit) {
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
private fun LoadingContent() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun InfoCard(message: String) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Text(message, Modifier.fillMaxWidth().padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileScreen(
    language: String,
    appearance: String,
    onLanguage: (String) -> Unit,
    onAppearance: (String) -> Unit,
    onGame: () -> Unit
) {
    var section by rememberSaveable { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(tr(language, "profile"), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold) }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("👤", fontSize = 42.sp)
                    Spacer(Modifier.width(14.dp))
                    Text(tr(language, "student"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item { Text(tr(language, "settings"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column {
                    ProfileRow("🎮", tr(language, "games"), onGame)
                    HorizontalDivider()
                    ProfileRow("🌐", tr(language, "language"), { section = "language" })
                    HorizontalDivider()
                    ProfileRow("🎨", tr(language, "appearance"), { section = "appearance" })
                    HorizontalDivider()
                    ProfileRow("ⓘ", tr(language, "about"), { section = "about" })
                }
            }
        }
        if (section == "language") item {
            SettingsCard(tr(language, "app_language")) {
                SettingChoice(tr(language, "russian"), language == "ru") { onLanguage("ru") }
                SettingChoice("English", language == "en") { onLanguage("en") }
            }
        }
        if (section == "appearance") item {
            SettingsCard(tr(language, "theme")) {
                listOf("system" to "system", "light" to "light", "dark" to "dark").forEach { (value, key) ->
                    SettingChoice(tr(language, key), appearance == value) { onAppearance(value) }
                }
                Text(tr(language, "theme_saved"), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        if (section == "about") item {
            SettingsCard(tr(language, "about")) {
                Text("Schedule", Modifier.padding(12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${tr(language, "version")}: 1.0", Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                Text("${tr(language, "build")}: 1", Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                Text(tr(language, "about_text"), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProfileRow(icon: String, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 21.sp)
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
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun NotesScreen(language: String) {
    var subject by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedNote by remember { mutableStateOf<StudyNote?>(null) }
    var subjects by remember { mutableStateOf<List<String>>(emptyList()) }
    var notes by remember { mutableStateOf<List<StudyNote>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun loadSubjects() {
        scope.launch {
            isLoading = true
            error = null
            try { subjects = ScheduleApi.subjects() }
            catch (e: Exception) { error = e.message ?: "Ошибка загрузки." }
            finally { isLoading = false }
        }
    }
    fun loadNotes(query: String, append: Boolean = false) {
        val currentSubject = subject ?: return
        scope.launch {
            isLoading = true
            error = null
            try {
                val page = ScheduleApi.notes(currentSubject, query, if (append) offset else 0)
                notes = if (append) notes + page.notes else page.notes
                hasMore = page.hasMore
                offset = page.nextOffset
            } catch (e: Exception) { error = e.message ?: "Ошибка загрузки." }
            finally { isLoading = false }
        }
    }

    LaunchedEffect(Unit) { loadSubjects() }
    LaunchedEffect(subject, search) {
        if (subject != null && selectedNote == null) {
            if (search.isNotEmpty()) delay(350)
            loadNotes(search)
        }
    }
    BackHandler(enabled = selectedNote != null || subject != null) {
        if (selectedNote != null) selectedNote = null
        else {
            subject = null
            notes = emptyList()
            search = ""
        }
    }

    when {
        selectedNote != null -> {
            val note = selectedNote!!
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NotesBackButton(language) { selectedNote = null }
                    Text(note.subject, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text(
                    "${note.author.ifBlank { tr(language, "no_name") }}  ·  ${note.dateTime()?.toLocalDate()?.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale(language))).orEmpty()}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text(htmlToText(note.content), fontSize = 16.sp, lineHeight = 24.sp)
                }
            }
        }
        subject == null -> {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(tr(language, "notes"), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                if (isLoading && subjects.isEmpty()) LoadingContent()
                if (error != null && subjects.isEmpty()) ErrorContent(language, error!!, ::loadSubjects)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subjects) { item ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable {
                            subject = item
                            search = ""
                        }) {
                            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(subjectEmoji(item), fontSize = 25.sp)
                                Spacer(Modifier.width(14.dp))
                                Text(item, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        else -> {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotesBackButton(language) {
                        subject = null
                        notes = emptyList()
                        search = ""
                    }
                    Text(
                        subject!!,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(tr(language, "search")) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = TextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent
                    )
                )
                Spacer(Modifier.height(8.dp))
                if (isLoading && notes.isEmpty()) LoadingContent()
                if (error != null && notes.isEmpty()) ErrorContent(language, error!!, { loadNotes(search) })
                if (notes.isEmpty() && !isLoading && error == null) {
                    InfoCard(tr(language, if (search.isBlank()) "notes_empty" else "not_found"))
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().clickable { selectedNote = note }
                        ) {
                            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(note.author.ifBlank { tr(language, "no_name") }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text(note.dateTime()?.toLocalDate()?.format(DateTimeFormatter.ofPattern("d MMM", locale(language))).orEmpty(), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(htmlToText(note.content), maxLines = 3, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (error != null && notes.isNotEmpty()) item { InfoCard(error!!) }
                }
                if (hasMore && !isLoading) {
                    OutlinedButton(onClick = { loadNotes(search, append = true) }, Modifier.fillMaxWidth()) {
                        Text(if (language == "ru") "Загрузить ещё" else "Load more")
                    }
                } else if (isLoading && notes.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) }
                }
            }
        }
    }

}

@Composable
private fun NotesBackButton(language: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .padding(end = 10.dp)
            .size(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = if (language == "ru") "Назад" else "Back",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun Game2048Screen(
    language: String,
    onBack: () -> Unit,
    preferences: android.content.SharedPreferences
) {
    var board by remember { mutableStateOf(newBoard()) }
    var score by remember { mutableStateOf(0) }
    val best = preferences.getInt("best2048", 0)

    fun reset() {
        board = newBoard()
        score = 0
    }

    fun move(direction: Int) {
        val result = move2048(board, direction)
        if (result.first != board) {
            board = spawnTile(result.first)
            score += result.second
            if (score > best) preferences.edit().putInt("best2048", score).apply()
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹  ${tr(language, "games")}") }
        }
        Text("2048", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
        Text("${if (language == "ru") "Счёт" else "Score"}: $score     ${if (language == "ru") "Рекорд" else "Best"}: $best")
        Column(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                .pointerInput(Unit) {
                    var dragX = 0f
                    var dragY = 0f
                    detectDragGestures(
                        onDragStart = { dragX = 0f; dragY = 0f },
                        onDragEnd = {
                            if (kotlin.math.abs(dragX) + kotlin.math.abs(dragY) >= 20f) {
                                move(
                                    when {
                                        kotlin.math.abs(dragX) > kotlin.math.abs(dragY) ->
                                            if (dragX > 0) 3 else 0
                                        dragY > 0 -> 2
                                        else -> 1
                                    }
                                )
                            }
                        },
                        onDrag = { change, amount ->
                            dragX += amount.x
                            dragY += amount.y
                            change.consume()
                        }
                    )
                }
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { reset() }) },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (row in 0..3) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    for (col in 0..3) {
                        val value = board[row][col]
                        val tileBackground by animateColorAsState(
                            targetValue = if (value == 0) MaterialTheme.colorScheme.surfaceVariant else tileColor(value),
                            animationSpec = androidx.compose.animation.core.tween(160),
                            label = "2048-color-$row-$col"
                        )
                        Box(
                            Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp))
                                .background(tileBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = value,
                                transitionSpec = {
                                    (androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = .7f))
                                        .togetherWith(
                                            androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = .7f)
                                        )
                                },
                                label = "2048-$row-$col"
                            ) { shown ->
                                if (shown > 0) {
                                    Text(
                                        "$shown",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (shown <= 4) Color.DarkGray else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(tr(language, "swipe_2048"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun newBoard(): List<List<Int>> {
    var board = List(4) { List(4) { 0 } }
    board = spawnTile(spawnTile(board))
    return board
}

private fun spawnTile(board: List<List<Int>>): List<List<Int>> {
    val empty = board.indices.flatMap { r -> board[r].indices.filter { c -> board[r][c] == 0 }.map { c -> r to c } }
    if (empty.isEmpty()) return board
    val (r, c) = empty.random()
    return board.mapIndexed { row, values ->
        if (row != r) values else values.mapIndexed { col, value -> if (col == c) if ((0..9).random() == 0) 4 else 2 else value }
    }
}

private fun move2048(board: List<List<Int>>, direction: Int): Pair<List<List<Int>>, Int> {
    var gained = 0
    val result = Array(4) { IntArray(4) }
    for (line in 0..3) {
        val coords = (0..3).map { step ->
            when (direction) {
                0 -> line to step
                1 -> step to line
                2 -> 3 - step to line
                else -> line to 3 - step
            }
        }
        val values = coords.map { (r, c) -> board[r][c] }.filter { it != 0 }
        val merged = mutableListOf<Int>()
        var index = 0
        while (index < values.size) {
            if (index + 1 < values.size && values[index] == values[index + 1]) {
                val value = values[index] * 2
                merged += value
                gained += value
                index += 2
            } else {
                merged += values[index]
                index++
            }
        }
        coords.forEachIndexed { i, (r, c) -> result[r][c] = merged.getOrElse(i) { 0 } }
    }
    return result.map { it.toList() } to gained
}

private fun tileColor(value: Int): Color = when (value) {
    2 -> Color(0xFFEDE4DA)
    4 -> Color(0xFFE7D8C4)
    8 -> Color(0xFFF2A66B)
    16 -> Color(0xFFF2835C)
    32 -> Color(0xFFEF684F)
    64 -> Color(0xFFE94A32)
    128 -> Color(0xFFE7CC5B)
    256 -> Color(0xFFE6BF3E)
    512 -> Color(0xFFE5AD2D)
    1024 -> Color(0xFFE59B21)
    else -> Color(0xFF4A443D)
}

private val BrushColors = Color(0xFF3478F6)
private fun locale(language: String) = if (language == "en") Locale.ENGLISH else Locale("ru")
private fun formatDate(date: LocalDate, language: String, format: String) =
    date.format(DateTimeFormatter.ofPattern(format, locale(language)))

