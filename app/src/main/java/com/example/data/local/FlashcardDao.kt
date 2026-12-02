package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FlashcardDao {

    @Query(
        """
        SELECT * FROM flashcards
        WHERE nextReviewAt <= :now
        ORDER BY boxLevel ASC, nextReviewAt ASC, createdAt ASC
        """,
    )
    fun observeDueCards(now: Long): Flow<List<FlashcardEntity>>

    @Query(
        """
        SELECT * FROM flashcards
        WHERE boxLevel = :boxLevel AND nextReviewAt <= :now
        ORDER BY nextReviewAt ASC, createdAt ASC
        """,
    )
    fun observeDueCardsForBox(boxLevel: Int, now: Long): Flow<List<FlashcardEntity>>

    @Query(
        """
        SELECT * FROM flashcards
        WHERE boxLevel = :boxLevel
        ORDER BY nextReviewAt ASC, createdAt ASC
        """,
    )
    fun observeCardsForBox(boxLevel: Int): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards ORDER BY createdAt DESC")
    fun observeAllCards(): Flow<List<FlashcardEntity>>

    @Query("SELECT COUNT(*) FROM flashcards")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM flashcards")
    suspend fun getCardCount(): Int

    @Query("SELECT * FROM flashcards WHERE id = :id LIMIT 1")
    suspend fun getCardById(id: Long): FlashcardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: FlashcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<FlashcardEntity>)

    @Update
    suspend fun updateCard(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteCardById(id: Long)

    @Query("DELETE FROM flashcards")
    suspend fun deleteAllCards()
}
