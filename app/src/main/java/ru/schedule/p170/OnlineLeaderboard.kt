package ru.schedule.p170

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

data class LeaderboardEntry(
    val nickname: String,
    val score: Long
)

object OnlineLeaderboard {
    private val supportedGames = setOf("2048", "snake", "mahjong", "tetris")

    fun isConfigured(context: Context): Boolean =
        FirebaseApp.getApps(context).any { it.name == FirebaseApp.DEFAULT_APP_NAME }

    suspend fun submitRecord(
        context: Context,
        game: String,
        nickname: String,
        score: Long,
        isNewRecord: Boolean = false
    ) {
        require(game in supportedGames) { "Неизвестная игра." }
        require(nickname.length in 2..20) { "Никнейм должен содержать от 2 до 20 символов." }
        require(score >= 0) { "Результат не может быть отрицательным." }

        val app = firebaseApp(context)
        val user = FirebaseAuth.getInstance(app).let { auth ->
            auth.currentUser ?: auth.signInAnonymously().await().user
        } ?: error("Firebase не вернул анонимный профиль.")

        val firestore = FirebaseFirestore.getInstance(app)
        val deletedDocument = firestore
            .collection("leaderboards")
            .document(game)
            .collection("deletedScores")
            .document(user.uid)
        if (deletedDocument.get().await().exists()) {
            if (!isNewRecord) return
            deletedDocument.delete().await()
        }

        val scoreDocument = firestore
            .collection("leaderboards")
            .document(game)
            .collection("scores")
            .document(user.uid)

        firestore.runTransaction { transaction ->
            val existing = transaction.get(scoreDocument)
            val bestScore = maxOf(existing.getLong("score") ?: 0L, score)
            transaction.set(
                scoreDocument,
                mapOf(
                    "uid" to user.uid,
                    "nickname" to nickname,
                    "score" to bestScore,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
    }

    suspend fun topScores(context: Context, game: String): List<LeaderboardEntry> {
        require(game in supportedGames) { "Неизвестная игра." }
        val app = firebaseApp(context)
        val auth = FirebaseAuth.getInstance(app)
        if (auth.currentUser == null) auth.signInAnonymously().await()

        val firestore = FirebaseFirestore.getInstance(app)
        val deletedUidSnapshot = firestore
            .collection("leaderboards")
            .document(game)
            .collection("deletedScores")
            .get()
            .await()
        val deletedUid = deletedUidSnapshot.documents
            .mapNotNull { it.id }
            .toSet()

        return firestore
            .collection("leaderboards")
            .document(game)
            .collection("scores")
            .orderBy("score", Query.Direction.DESCENDING)
            .limit(20)
            .get()
            .await()
            .documents
            .mapNotNull { document ->
                if (document.id in deletedUid) return@mapNotNull null
                val nickname = document.getString("nickname") ?: return@mapNotNull null
                val score = document.getLong("score") ?: return@mapNotNull null
                LeaderboardEntry(nickname, score)
            }
    }

    private fun firebaseApp(context: Context): FirebaseApp {
        return FirebaseApp.getApps(context)
            .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            ?: FirebaseApp.initializeApp(context)
            ?: error("Не удалось инициализировать Firebase.")
    }
}
