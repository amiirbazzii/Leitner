package com.example.model

import androidx.compose.runtime.Immutable

/**
 * Defines which slice of the Leitner deck is loaded into the active review session.
 */
@Immutable
sealed interface ReviewScope {
    data class Box(val level: Int) : ReviewScope
    data object AllDue : ReviewScope
    data object AllCards : ReviewScope
}
