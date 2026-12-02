package com.example.data.backup

import com.example.domain.LeitnerScheduler
import com.example.model.Flashcard
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BackupPayload(
    val version: Int,
    val exportedAt: Long,
    val cards: List<Flashcard>,
)

/**
 * Dependency-free JSON encoder and validator for Leitner flashcard backups.
 */
object DeckBackupCodec {
    const val SCHEMA_VERSION: Int = 1

    fun encode(cards: List<Flashcard>, exportedAt: Long): String {
        val root = JSONObject().apply {
            put("app", "Leitner")
            put("version", SCHEMA_VERSION)
            put("exportedAt", exportedAt)
            val cardsArray = JSONArray()
            cards.forEach { card ->
                val obj = JSONObject().apply {
                    put("word", card.word)
                    put("explanation", card.explanation)
                    put("boxLevel", card.boxLevel.coerceIn(LeitnerScheduler.MIN_BOX, LeitnerScheduler.MAX_BOX))
                    put("nextReviewAt", card.nextReviewAt)
                    put("createdAt", card.createdAt)
                    if (card.lastReviewedAt != null) {
                        put("lastReviewedAt", card.lastReviewedAt)
                    } else {
                        put("lastReviewedAt", JSONObject.NULL)
                    }
                }
                cardsArray.put(obj)
            }
            put("cards", cardsArray)
        }
        return root.toString(2)
    }

    fun decode(rawJson: String, fallbackNow: Long): Result<BackupPayload> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup file is empty"))
        }

        return try {
            val root = JSONObject(trimmed)
            val version = root.optInt("version", SCHEMA_VERSION)
            if (version < 1 || !root.has("cards")) {
                return Result.failure(IllegalArgumentException("Missing cards array in backup"))
            }

            val exportedAt = root.optLong("exportedAt", fallbackNow)
            val cardsArray = root.getJSONArray("cards")
            val parsedCards = buildList {
                for (i in 0 until cardsArray.length()) {
                    val item = cardsArray.optJSONObject(i) ?: continue
                    val word = item.optString("word", "").trim()
                    val explanation = item.optString("explanation", "").trim()
                    if (word.isEmpty() || explanation.isEmpty()) continue

                    val boxLevel = item.optInt("boxLevel", LeitnerScheduler.MIN_BOX)
                        .coerceIn(LeitnerScheduler.MIN_BOX, LeitnerScheduler.MAX_BOX)
                    val createdAt = item.optLong("createdAt", fallbackNow)
                    val nextReviewAt = item.optLong("nextReviewAt", createdAt)
                    val lastReviewedAt = if (item.isNull("lastReviewedAt")) {
                        null
                    } else {
                        item.optLong("lastReviewedAt").takeIf { it > 0L }
                    }

                    add(
                        Flashcard(
                            id = 0L,
                            word = word,
                            explanation = explanation,
                            boxLevel = boxLevel,
                            nextReviewAt = nextReviewAt,
                            createdAt = createdAt,
                            lastReviewedAt = lastReviewedAt,
                        ),
                    )
                }
            }

            if (parsedCards.isEmpty()) {
                Result.failure(IllegalArgumentException("Backup contains no valid flashcards"))
            } else {
                Result.success(
                    BackupPayload(
                        version = version,
                        exportedAt = exportedAt,
                        cards = parsedCards,
                    ),
                )
            }
        } catch (e: JSONException) {
            Result.failure(e)
        }
    }
}
