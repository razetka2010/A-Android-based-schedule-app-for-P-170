package ru.schedule.p170

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val BASE_URL = "https://schedule-for-programmers.vercel.app"
const val STUDENT_GROUP = "П-170"

data class Lesson(
    val dateKey: String,
    val time: String,
    val lesson: String,
    val teacher: String,
    val room: String
) {
    val title: String get() = lesson.substringBefore(" · ")
    val kind: String get() = lesson.substringAfter(" · ", "")
    val startText: String get() = time.split(Regex("[–—−-]")).firstOrNull()?.trim().orEmpty().ifEmpty { time }
    val endText: String? get() = time.split(Regex("[–—−-]")).map(String::trim).getOrNull(1)
    val startMinutes: Int
        get() = startText.split(":").let { p ->
            if (p.size < 2) Int.MAX_VALUE
            else (p[0].toIntOrNull() ?: 99) * 60 + (p[1].toIntOrNull() ?: 99)
        }
    fun startDateTime(): LocalDateTime? = runCatching {
        LocalDate.parse(dateKey).atTime(
            startText.substringBefore(":").toInt(),
            startText.substringAfter(":", "").take(2).toInt()
        )
    }.getOrNull()

    fun endDateTime(): LocalDateTime? = endText?.let { clock ->
        runCatching {
            LocalDate.parse(dateKey).atTime(
                clock.substringBefore(":").toInt(),
                clock.substringAfter(":", "").take(2).toInt()
            )
        }.getOrNull()
    }

    companion object {
        fun fromJson(json: JSONObject) = Lesson(
            dateKey = json.optString("dateKey"),
            time = json.optString("time"),
            lesson = json.optString("lesson"),
            teacher = json.optString("teacher"),
            room = json.optString("room")
        )
    }
}

data class StudyNote(
    val id: String,
    val subject: String,
    val author: String,
    val content: String,
    val createdAt: String
) {
    fun dateTime(): LocalDateTime? = runCatching {
        OffsetDateTime.parse(createdAt).toLocalDateTime()
    }.getOrNull() ?: runCatching {
        LocalDateTime.parse(createdAt, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    }.getOrNull()

    companion object {
        fun fromJson(json: JSONObject) = StudyNote(
            id = json.opt("id")?.toString() ?: "",
            subject = json.optString("subject"),
            author = json.optString("author", "Без имени"),
            content = json.optString("content"),
            createdAt = json.optString("createdAt")
        )
    }
}

data class NotesPage(
    val notes: List<StudyNote>,
    val hasMore: Boolean,
    val nextOffset: Int
)

data class Maintenance(val enabled: Boolean, val message: String)

object ScheduleApi {
    suspend fun schedule(from: LocalDate, days: Int): Pair<List<Lesson>, String?> =
        withContext(Dispatchers.IO) {
            val to = from.plusDays((days.coerceIn(1, 31) - 1).toLong())
            val json = request(
                "/api/schedule?group=${enc(STUDENT_GROUP)}&datebegin=${apiDate(from)}&dateend=${apiDate(to)}"
            )
            val array = json.optJSONArray("schedule") ?: JSONArray()
            val lessons = (0 until array.length()).mapNotNull { i ->
                array.optJSONObject(i)?.let { Lesson.fromJson(it) }
            }
            lessons to json.optString("note").takeIf(String::isNotBlank)
        }

    suspend fun maintenance(): Maintenance = withContext(Dispatchers.IO) {
        val json = request("/api/admin-settings")
        Maintenance(
            json.optBoolean("maintenanceEnabled"),
            json.optString("maintenanceMessage", "Идут технические работы.")
        )
    }

    suspend fun subjects(): List<String> = withContext(Dispatchers.IO) {
        val array = request("/api/notes/subjects").optJSONArray("subjects") ?: JSONArray()
        (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
    }

    suspend fun notes(subject: String, search: String, offset: Int, limit: Int = 20): NotesPage =
        withContext(Dispatchers.IO) {
            val query = buildString {
                append("?subject=${enc(subject)}&offset=$offset&limit=$limit")
                if (search.isNotBlank()) append("&search=${enc(search.trim())}")
            }
            val json = request("/api/notes$query")
            val array = json.optJSONArray("notes") ?: JSONArray()
            NotesPage(
                notes = (0 until array.length()).mapNotNull { i ->
                    array.optJSONObject(i)?.let { StudyNote.fromJson(it) }
                },
                hasMore = json.optBoolean("hasMore"),
                nextOffset = json.optInt("nextOffset", array.length())
            )
        }

    suspend fun publishNote(subject: String, author: String, content: String) =
        withContext(Dispatchers.IO) {
            request(
                path = "/api/notes",
                method = "POST",
                body = JSONObject()
                    .put("subject", subject)
                    .put("author", author)
                    .put("content", content)
            )
        }

    private fun request(
        path: String,
        method: String = "GET",
        body: JSONObject? = null
    ): JSONObject {
        val connection = (URL("$BASE_URL$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 25_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            body?.let { payload ->
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching {
                    val error = JSONObject(response)
                    error.optString("error").ifBlank { error.optString("note") }
                }.getOrNull().orEmpty()
                throw IllegalStateException(
                    message.ifBlank { "Ошибка сервера (HTTP $status)." }
                )
            }
            return runCatching { JSONObject(response) }
                .getOrElse { throw IllegalStateException("Не удалось разобрать ответ сервера.") }
        } catch (e: java.net.SocketTimeoutException) {
            throw IllegalStateException("Сервер долго не отвечает. Попробуй ещё раз.", e)
        } catch (e: java.io.IOException) {
            throw IllegalStateException("Нет связи с сервером. Проверь интернет.", e)
        } finally {
            connection.disconnect()
        }
    }

    private fun apiDate(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
    private fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
}

fun htmlToText(html: String): String {
    val text = html
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace(Regex("(?i)</(p|div|li|tr|pre|h[1-6]|table)>"), "\n")
        .replace(Regex("(?i)</t[dh]>"), " | ")
        .replace(Regex("(?i)<li[^>]*>"), "• ")
        .replace(Regex("<[^>]+>"), "")
    return text
        .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
        .replace(Regex("\\n{3,}"), "\n\n").trim()
}
