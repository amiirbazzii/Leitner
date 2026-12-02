package com.example.di

import android.content.Context
import com.example.audio.WordSpeaker
import com.example.data.local.AppDatabase
import com.example.data.repository.FlashcardRepository
import com.example.data.repository.RoomFlashcardRepository

/**
 * Lightweight manual dependency injection container.
 */
class AppContainer(context: Context) {

    private val database: AppDatabase by lazy {
        AppDatabase.getInstance(context)
    }

    val flashcardRepository: FlashcardRepository by lazy {
        RoomFlashcardRepository(
            flashcardDao = database.flashcardDao(),
            reviewLogDao = database.reviewLogDao(),
        )
    }

    val wordSpeaker: WordSpeaker by lazy {
        WordSpeaker(context)
    }
}
