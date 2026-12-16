package ru.schedule.p170

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@Composable
fun NotesScreen(language: String) {
    var subject by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedNote by remember { mutableStateOf<StudyNote?>(null) }
    var subjects by remember { mutableStateOf<List<String>>(emptyList()) }
    var notes by remember { mutableStateOf<List<StudyNote>>(emptyList()) }
    var subjectsLoading by remember { mutableStateOf(false) }
    var notesLoading by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    var showCompose by rememberSaveable { mutableStateOf(false) }
    var draftSubject by rememberSaveable { mutableStateOf("") }
    var draftAuthor by rememberSaveable { mutableStateOf("") }
    var draftContent by rememberSaveable { mutableStateOf("") }
    var publishError by remember { mutableStateOf<String?>(null) }
    var publishSuccess by remember { mutableStateOf(false) }
    var requestGeneration by remember { mutableStateOf(0) }
    var notesJob by remember { mutableStateOf<Job?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun loadSubjects() {
        if (subjectsLoading) return
        subjectsLoading = true
        error = null
        scope.launch {
            try {
                subjects = ScheduleApi.subjects()
            } catch (e: Exception) {
                error = e.message ?: tr(language, "load_error")
            } finally {
                subjectsLoading = false
            }
        }
    }

    fun loadNotes(query: String, append: Boolean = false) {
        val currentSubject = subject ?: return
        if (append && notesLoading) return
        if (!append) notesJob?.cancel()
        val generation = ++requestGeneration
        notesLoading = true
        error = null
        notesJob = scope.launch {
            try {
                val page = ScheduleApi.notes(currentSubject, query, if (append) offset else 0)
                notes = if (append) (notes + page.notes).distinctBy { it.id } else page.notes
                hasMore = page.hasMore
                offset = page.nextOffset
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: tr(language, "load_error")
            } finally {
                if (generation == requestGeneration) notesLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadSubjects() }
    LaunchedEffect(subject, search) {
        if (subject != null && !showCompose && selectedNote == null) {
            if (search.isNotEmpty()) delay(350)
            loadNotes(search)
        }
    }
    LaunchedEffect(listState, subject, search, hasMore, notesLoading, notes.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { lastVisible ->
                if (
                    subject != null && hasMore && !notesLoading && notes.isNotEmpty() &&
                    lastVisible >= notes.size - 3
                ) {
                    loadNotes(search, append = true)
                }
            }
    }
    BackHandler(enabled = selectedNote != null || showCompose || subject != null) {
        when {
            selectedNote != null -> selectedNote = null
            showCompose -> {
                showCompose = false
                publishError = null
            }
            else -> {
                subject = null
                notes = emptyList()
                search = ""
            }
        }
    }

    Box(
        Modifier.fillMaxSize().pointerInput(subject, selectedNote, showCompose) {
            var beganAtEdge = false
            var horizontalDistance = 0f
            detectHorizontalDragGestures(
                onDragStart = { point ->
                    beganAtEdge =
                        (selectedNote != null || showCompose || subject != null) && point.x <= 36.dp.toPx()
                    horizontalDistance = 0f
                },
                onHorizontalDrag = { change, amount ->
                    if (beganAtEdge && amount > 0) {
                        horizontalDistance += amount
                        change.consume()
                    }
                },
                onDragEnd = {
                    if (beganAtEdge && horizontalDistance > 80.dp.toPx()) {
                        when {
                            selectedNote != null -> selectedNote = null
                            showCompose -> showCompose = false
                            else -> {
                                subject = null
                                notes = emptyList()
                                search = ""
                            }
                        }
                    }
                }
            )
        }
    ) {
        when {
            selectedNote != null -> {
                val note = selectedNote!!
                val dark = MaterialTheme.colorScheme.background == Color.Black
                val htmlDocument = remember(note.content, dark) { noteHtmlDocument(note.content, dark) }
                val googleDocument = googleDocumentUrl(note.content)
                Column(
                    Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NotesBackButton(language) { selectedNote = null }
                        Text(
                            note.subject,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "${note.author.ifBlank { tr(language, "no_name") }}  ·  ${
                            note.dateTime()?.toLocalDate()
                                ?.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale(language))).orEmpty()
                        }",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (googleDocument != null) {
                        Button(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(googleDocument)))
                        }) {
                            Text(tr(language, "open_google_doc"))
                        }
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        factory = { viewContext ->
                            WebView(viewContext).apply {
                                settings.javaScriptEnabled = false
                                settings.domStorageEnabled = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.blockNetworkLoads = true
                                setBackgroundColor(if (dark) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                                tag = htmlDocument
                                loadDataWithBaseURL(null, htmlDocument, "text/html", "UTF-8", null)
                            }
                        },
                        update = { webView ->
                            if (webView.tag != htmlDocument) {
                                webView.tag = htmlDocument
                                webView.loadDataWithBaseURL(null, htmlDocument, "text/html", "UTF-8", null)
                            }
                        }
                    )
                }
            }
            showCompose -> {
                Column(
                    Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NotesBackButton(language) {
                            showCompose = false
                            publishError = null
                        }
                        Text(tr(language, "publish_note"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    TextField(
                        value = draftSubject,
                        onValueChange = { draftSubject = it },
                        label = { Text(tr(language, "subject")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    TextField(
                        value = draftAuthor,
                        onValueChange = { draftAuthor = it },
                        label = { Text(tr(language, "author")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    TextField(
                        value = draftContent,
                        onValueChange = { draftContent = it },
                        label = { Text(tr(language, "note_content")) },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    publishError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(
                        onClick = {
                            if (draftSubject.isBlank() || draftContent.isBlank()) {
                                publishError = tr(language, "note_required")
                            } else if (!isPublishing) {
                                scope.launch {
                                    isPublishing = true
                                    publishError = null
                                    try {
                                        ScheduleApi.publishNote(
                                            draftSubject.trim(),
                                            draftAuthor.trim().ifBlank { tr(language, "no_name") },
                                            draftContent.trim()
                                        )
                                        subject = draftSubject.trim()
                                        notes = emptyList()
                                        offset = 0
                                        hasMore = false
                                        search = ""
                                        showCompose = false
                                        publishSuccess = true
                                        draftSubject = ""
                                        draftAuthor = ""
                                        draftContent = ""
                                        loadSubjects()
                                    } catch (e: Exception) {
                                        publishError = e.message ?: tr(language, "publish_error")
                                    } finally {
                                        isPublishing = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isPublishing
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(tr(language, "publish"))
                        }
                    }
                }
            }
            subject == null -> {
                Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr(language, "notes"),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Button(onClick = {
                            draftSubject = ""
                            draftAuthor = ""
                            draftContent = ""
                            publishError = null
                            showCompose = true
                        }) {
                            Text(tr(language, "create_note"))
                        }
                    }
                    if (publishSuccess) InfoCard(tr(language, "published"))
                    if (subjectsLoading && subjects.isEmpty()) LoadingContent()
                    if (error != null && subjects.isEmpty()) ErrorContent(language, error!!, ::loadSubjects)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subjects) { item ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().iosClickable {
                                    subject = item
                                    notes = emptyList()
                                    search = ""
                                    publishSuccess = false
                                }
                            ) {
                                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IosIconTile(subjectIcon(item), modifier = Modifier.size(42.dp))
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
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        androidx.compose.material3.TextButton(onClick = {
                            draftSubject = subject.orEmpty()
                            draftAuthor = ""
                            draftContent = ""
                            publishError = null
                            showCompose = true
                        }) {
                            Text(tr(language, "create_note"))
                        }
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
                    if (notesLoading && notes.isEmpty()) LoadingContent()
                    if (error != null && notes.isEmpty()) ErrorContent(language, error!!, { loadNotes(search) })
                    if (notes.isEmpty() && !notesLoading && error == null) {
                        InfoCard(tr(language, if (search.isBlank()) "notes_empty" else "not_found"))
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                    ) {
                        items(notes, key = { it.id }) { note ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().iosClickable { selectedNote = note }
                            ) {
                                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(note.author.ifBlank { tr(language, "no_name") }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Text(
                                            note.dateTime()?.toLocalDate()
                                                ?.format(DateTimeFormatter.ofPattern("d MMM", locale(language))).orEmpty(),
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        htmlToText(note.content),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (error != null && notes.isNotEmpty()) item { InfoCard(error!!) }
                        if (notesLoading && notes.isNotEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(24.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun noteHtmlDocument(html: String, dark: Boolean): String {
    val background = if (dark) "#1C1C1E" else "#FFFFFF"
    val foreground = if (dark) "#FFFFFF" else "#000000"
    val border = if (dark) "#48484A" else "#C6C6C8"
    return """
        <!doctype html>
        <html><head><meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
        body { margin: 0; padding: 8px; background: $background; color: $foreground; font: 16px sans-serif; overflow-wrap: anywhere; }
        img { max-width: 100%; height: auto; }
        table { display: block; max-width: 100%; overflow-x: auto; border-collapse: collapse; }
        th, td { border: 1px solid $border; padding: 6px; }
        pre { white-space: pre-wrap; overflow-wrap: anywhere; }
        </style></head><body>$html</body></html>
    """.trimIndent()
}

private fun googleDocumentUrl(html: String): String? =
    Regex("""https?://docs\.google\.com/document/d/[A-Za-z0-9_-]+[^"' <]*""")
        .find(html)
        ?.value
        ?.trimEnd('.', ',', ')', ']', ';')

@Composable
fun NotesBackButton(language: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .padding(end = 10.dp)
            .size(42.dp)
            .clip(CircleShape)
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = if (language == "ru") "Назад" else "Back",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
