package com.example.data.backup

import com.example.model.Flashcard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeckBackupCodecTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `encode and decode round-trips bilingual English and Persian cards accurately`() {
        val original = listOf(
            Flashcard(
                id = 1L,
                word = "Ephemeral",
                explanation = "گذرا و زودگذر\n\nExample: Brief sunset.",
                boxLevel = 3,
                nextReviewAt = now + 86_400_000L,
                createdAt = now - 10_000L,
                lastReviewedAt = now - 5_000L,
            ),
            Flashcard(
                id = 2L,
                word = "Lucid",
                explanation = "شفاف و روشن",
                boxLevel = 1,
                nextReviewAt = now,
                createdAt = now,
                lastReviewedAt = null,
            ),
        )

        val json = DeckBackupCodec.encode(cards = original, exportedAt = now)
        val decodedResult = DeckBackupCodec.decode(rawJson = json, fallbackNow = now)

        assertTrue(decodedResult.isSuccess)
        val payload = decodedResult.getOrThrow()
        assertEquals(DeckBackupCodec.SCHEMA_VERSION, payload.version)
        assertEquals(2, payload.cards.size)

        val first = payload.cards[0]
        assertEquals("Ephemeral", first.word)
        assertEquals("گذرا و زودگذر\n\nExample: Brief sunset.", first.explanation)
        assertEquals(3, first.boxLevel)
        assertEquals(now + 86_400_000L, first.nextReviewAt)
        assertEquals(now - 5_000L, first.lastReviewedAt)

        val second = payload.cards[1]
        assertEquals("Lucid", second.word)
        assertEquals(1, second.boxLevel)
        assertNull(second.lastReviewedAt)
    }

    @Test
    fun `decode rejects empty or malformed JSON gracefully`() {
        assertTrue(DeckBackupCodec.decode("", now).isFailure)
        assertTrue(DeckBackupCodec.decode("{not-json}", now).isFailure)
        assertTrue(DeckBackupCodec.decode("""{"version":1,"cards":[]}""", now).isFailure)
        assertTrue(DeckBackupCodec.decode("""{"version":1}""", now).isFailure)
    }
}
