package ru.schedule.p170

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun LeaderboardScreen(
    language: String,
    onBack: () -> Unit,
    preferences: android.content.SharedPreferences
) {
    val context = LocalContext.current
    var game by rememberSaveable { mutableStateOf("2048") }
    var nickname by remember {
        mutableStateOf(preferences.getString("leaderboardNickname", "").orEmpty())
    }
    var nicknameInput by rememberSaveable { mutableStateOf(nickname) }
    var showNicknameDialog by remember {
        mutableStateOf(nickname.isBlank())
    }
    var entries by remember { mutableStateOf(emptyList<LeaderboardEntry>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var nicknameError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(game, nickname) {
        loading = true
        error = null
        try {
            if (!OnlineLeaderboard.isConfigured(context)) {
                error = tr(language, "leaderboard_load_error")
            } else {
                if (nickname.isNotBlank()) {
                    val localScore = when (game) {
                        "snake" -> preferences.getInt("bestSnake", 0)
                        "tetris" -> preferences.getInt("bestTetris", 0)
                        "mahjong" -> preferences.getInt("mahjongWins", 0)
                        else -> preferences.getInt("best2048", 0)
                    }
                    if (localScore > 0) {
                        OnlineLeaderboard.submitRecord(context, game, nickname, localScore.toLong())
                    }
                }
                entries = OnlineLeaderboard.topScores(context, game)
            }
        } catch (exception: Exception) {
            Log.e("Leaderboard", "Could not load scores for $game", exception)
            error = tr(language, "leaderboard_load_error")
        } finally {
            loading = false
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) { Text("‹  ${tr(language, "games")}") }
            Text(tr(language, "leaderboard"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        TextButton(
            onClick = {
                nicknameInput = nickname
                nicknameError = null
                showNicknameDialog = true
            }
        ) {
            Text("${tr(language, "nickname")}: ${nickname.ifBlank { "—" }} · ${tr(language, "edit")}")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("2048", "snake", "tetris", "mahjong").forEach { option ->
                TextButton(onClick = { game = option }) {
                    Text(
                        text = when (option) {
                            "snake" -> tr(language, "snake")
                            "tetris" -> tr(language, "tetris")
                            "mahjong" -> tr(language, "mahjong")
                            else -> "2048"
                        },
                        color = if (game == option) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (game == option) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
        if (game == "mahjong") {
            Text(tr(language, "mahjong_wins"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(tr(language, "best"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
            entries.isEmpty() -> Text(tr(language, "no_leaderboard_entries"))
            else -> LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(entries) { index, entry ->
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${index + 1}.",
                                Modifier.width(40.dp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(entry.nickname, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Text(entry.score.toString(), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showNicknameDialog) {
        AlertDialog(
            onDismissRequest = {
                showNicknameDialog = false
                nicknameError = null
            },
            title = { Text(tr(language, "enter_nickname")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { nicknameInput = it.take(20) },
                        singleLine = true,
                        label = { Text(tr(language, "nickname")) },
                        isError = nicknameError != null
                    )
                    nicknameError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = nicknameInput.trim()
                        if (value.length !in 2..20) {
                            nicknameError = tr(language, "nickname_length_error")
                        } else {
                            preferences.edit().putString("leaderboardNickname", value).apply()
                            nickname = value
                            showNicknameDialog = false
                            nicknameError = null
                        }
                    }
                ) {
                    Text(tr(language, "save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) {
                    Text(tr(language, "later"))
                }
            }
        )
    }
}
