package ru.schedule.p170

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppRelease(
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val releaseUrl: String
)

object AppUpdater {
    private const val OWNER = "razetka2010"
    private const val REPOSITORY = "A-Android-based-schedule-app-for-P-170"

    suspend fun check(context: Context): AppRelease? = withContext(Dispatchers.IO) {
        val url = URL("https://api.github.com/repos/$OWNER/$REPOSITORY/releases/latest")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "ScheduleP170-Android")
        }

        try {
            if (connection.responseCode != 200) return@withContext null
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name").trim()
            val remoteVersion = tag.removePrefix("v").removePrefix("V")
            val localVersion = context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                .orEmpty()

            if (!isRemoteNewer(remoteVersion, localVersion)) return@withContext null

            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (index in 0 until assets.length()) {
                    val asset = assets.optJSONObject(index) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }

            AppRelease(
                version = remoteVersion,
                notes = json.optString("body").trim(),
                apkUrl = apkUrl,
                releaseUrl = json.optString("html_url")
            )
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(context: Context, release: AppRelease): File = withContext(Dispatchers.IO) {
        val apkUrl = release.apkUrl ?: throw IllegalStateException("В релизе нет файла APK.")
        val updateDirectory = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(updateDirectory, "schedule-p170-${release.version}.apk")
        apk.delete()

        val connection = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "ScheduleP170-Android")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Не удалось скачать обновление.")
            }
            connection.inputStream.use { input ->
                apk.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            connection.disconnect()
        }

        val packageInfo = context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)
        if (packageInfo?.packageName != context.packageName ||
            packageInfo.versionName != release.version
        ) {
            apk.delete()
            throw IllegalStateException("Файл APK не соответствует версии ${release.version}.")
        }

        apk
    }

    fun install(context: Context, apk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val install = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(install, "Установить обновление")
        )
    }

    fun openRelease(context: Context, release: AppRelease) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(release.releaseUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun isRemoteNewer(remote: String, local: String): Boolean {
        val remoteParts = versionParts(remote)
        val localParts = versionParts(local)
        if (remoteParts.isEmpty()) return false

        val length = maxOf(remoteParts.size, localParts.size)
        for (index in 0 until length) {
            val remotePart = remoteParts.getOrElse(index) { 0 }
            val localPart = localParts.getOrElse(index) { 0 }
            if (remotePart != localPart) return remotePart > localPart
        }
        return false
    }

    private fun versionParts(version: String): List<Int> =
        version.trim()
            .substringBefore('-')
            .split('.')
            .mapNotNull { it.toIntOrNull() }
}
