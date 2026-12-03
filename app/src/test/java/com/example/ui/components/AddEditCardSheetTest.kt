package com.example.ui.components

import com.example.model.Flashcard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddEditCardSheetTest {

    private val existingCard = Flashcard(
        id = 10L,
        word = "Ephemeral",
        explanation = "گذرا و موقتی",
        boxLevel = 2,
        nextReviewAt = 1_700_000_000_000L,
        createdAt = 1_699_000_000_000L,
    )

    @Test
    fun `add mode disables submit when word or explanation is blank`() {
        assertFalse(canSubmitCardForm(word = "", explanation = "", initialCard = null, resetToBox1 = false))
        assertFalse(canSubmitCardForm(word = "Lucid", explanation = "   ", initialCard = null, resetToBox1 = false))
        assertFalse(canSubmitCardForm(word = "  ", explanation = "روشن", initialCard = null, resetToBox1 = false))
    }

    @Test
    fun `add mode enables submit when both inputs are non-blank`() {
        assertTrue(canSubmitCardForm(word = "Lucid", explanation = "روشن", initialCard = null, resetToBox1 = false))
    }

    @Test
    fun `edit mode disables submit when no changes were made`() {
        assertFalse(
            canSubmitCardForm(
                word = "Ephemeral",
                explanation = "گذرا و موقتی",
                initialCard = existingCard,
                resetToBox1 = false,
            ),
        )
        assertFalse(
            canSubmitCardForm(
                word = "  Ephemeral  ",
                explanation = " گذرا و موقتی ",
                initialCard = existingCard,
                resetToBox1 = false,
            ),
        )
    }

    @Test
    fun `edit mode enables submit when word, explanation, or resetToBox1 changes and inputs are valid`() {
        assertTrue(
            canSubmitCardForm(
                word = "Ephemeral (adj)",
                explanation = "گذرا و موقتی",
                initialCard = existingCard,
                resetToBox1 = false,
            ),
        )
        assertTrue(
            canSubmitCardForm(
                word = "Ephemeral",
                explanation = "زودگذر",
                initialCard = existingCard,
                resetToBox1 = false,
            ),
        )
        assertTrue(
            canSubmitCardForm(
                word = "Ephemeral",
                explanation = "گذرا و موقتی",
                initialCard = existingCard,
                resetToBox1 = true,
            ),
        )
        // Even with resetToBox1 checked, blank fields must still disable submission
        assertFalse(
            canSubmitCardForm(
                word = "",
                explanation = "گذرا و موقتی",
                initialCard = existingCard,
                resetToBox1 = true,
            ),
        )
    }
}
