package com.example.domain

import com.example.model.Flashcard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LeitnerSchedulerTest {

    private val baseTime = 1_700_000_000_000L
    private val hour = LeitnerScheduler.MILLIS_PER_HOUR
    private val day = LeitnerScheduler.MILLIS_PER_DAY

    @Test
    fun `createNewCard starts in Box 1 and is immediately due`() {
        val card = LeitnerScheduler.createNewCard(
            word = "Ephemeral",
            explanation = "گذرا",
            createdAt = baseTime,
        )

        assertEquals(1, card.boxLevel)
        assertEquals(baseTime, card.createdAt)
        assertEquals(baseTime, card.nextReviewAt)
        assertNull(card.lastReviewedAt)
    }

    @Test
    fun `scheduleKnown promotes through boxes 1 to 5 with exact Leitner intervals`() {
        val box1 = sampleCard(boxLevel = 1)
        val promotedToBox2 = LeitnerScheduler.scheduleKnown(box1, now = baseTime)
        assertEquals(2, promotedToBox2.boxLevel)
        assertEquals(baseTime + 1L * day, promotedToBox2.nextReviewAt)
        assertEquals(baseTime, promotedToBox2.lastReviewedAt)

        val promotedToBox3 = LeitnerScheduler.scheduleKnown(promotedToBox2, now = baseTime + 1L * day)
        assertEquals(3, promotedToBox3.boxLevel)
        assertEquals(baseTime + 4L * day, promotedToBox3.nextReviewAt)
        assertEquals(baseTime + 1L * day, promotedToBox3.lastReviewedAt)

        val promotedToBox4 = LeitnerScheduler.scheduleKnown(promotedToBox3, now = baseTime + 4L * day)
        assertEquals(4, promotedToBox4.boxLevel)
        assertEquals(baseTime + 11L * day, promotedToBox4.nextReviewAt)

        val promotedToBox5 = LeitnerScheduler.scheduleKnown(promotedToBox4, now = baseTime + 11L * day)
        assertEquals(5, promotedToBox5.boxLevel)
        assertEquals(baseTime + 25L * day, promotedToBox5.nextReviewAt)
    }

    @Test
    fun `scheduleKnown caps boxLevel at 5 and schedules +14 days`() {
        val box5 = sampleCard(boxLevel = 5)
        val reviewTime = baseTime + 50L * day

        val updated = LeitnerScheduler.scheduleKnown(box5, now = reviewTime)

        assertEquals(5, updated.boxLevel)
        assertEquals(reviewTime + 14L * day, updated.nextReviewAt)
        assertEquals(reviewTime, updated.lastReviewedAt)
    }

    @Test
    fun `scheduleKeepReviewing demotes any box level back to Box 1 and marks immediately due`() {
        for (box in 1..5) {
            val card = sampleCard(boxLevel = box, nextReviewAt = baseTime + 10L * day)
            val reviewTime = baseTime + 2L * day

            val demoted = LeitnerScheduler.scheduleKeepReviewing(card, now = reviewTime)

            assertEquals(1, demoted.boxLevel)
            assertEquals(reviewTime, demoted.nextReviewAt)
            assertEquals(reviewTime, demoted.lastReviewedAt)
        }
    }

    @Test
    fun `intervalForBox clamps out of range box levels safely`() {
        assertEquals(0L, LeitnerScheduler.intervalForBox(0))
        assertEquals(0L, LeitnerScheduler.intervalForBox(-3))
        assertEquals(0L, LeitnerScheduler.intervalForBox(1))
        assertEquals(1L * day, LeitnerScheduler.intervalForBox(2))
        assertEquals(3L * day, LeitnerScheduler.intervalForBox(3))
        assertEquals(7L * day, LeitnerScheduler.intervalForBox(4))
        assertEquals(14L * day, LeitnerScheduler.intervalForBox(5))
        assertEquals(14L * day, LeitnerScheduler.intervalForBox(99))
    }

    @Test
    fun `computeDueStatus formats due now, hours, and standard Leitner day intervals`() {
        assertEquals(DueStatus.DueNow, LeitnerScheduler.computeDueStatus(baseTime, baseTime))
        assertEquals(DueStatus.DueNow, LeitnerScheduler.computeDueStatus(baseTime - 1_000L, baseTime))
        assertEquals(DueStatus.DueInHours(5), LeitnerScheduler.computeDueStatus(baseTime + 5L * hour, baseTime))
        assertEquals(DueStatus.DueInDays(1), LeitnerScheduler.computeDueStatus(baseTime + 23L * hour, baseTime))
        assertEquals(DueStatus.DueInDays(1), LeitnerScheduler.computeDueStatus(baseTime + 1L * day, baseTime))
        assertEquals(DueStatus.DueInDays(3), LeitnerScheduler.computeDueStatus(baseTime + 3L * day, baseTime))
        assertEquals(DueStatus.DueInDays(7), LeitnerScheduler.computeDueStatus(baseTime + 7L * day, baseTime))
        assertEquals(DueStatus.DueInDays(14), LeitnerScheduler.computeDueStatus(baseTime + 14L * day, baseTime))
    }

    private fun sampleCard(
        boxLevel: Int,
        nextReviewAt: Long = baseTime,
    ): Flashcard = Flashcard(
        id = 1L,
        word = "Resilient",
        explanation = "تاب‌آور",
        boxLevel = boxLevel,
        nextReviewAt = nextReviewAt,
        createdAt = baseTime,
        lastReviewedAt = null,
    )
}
