package com.example.macro.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface WordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWord(word: WordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(words: List<WordEntity>)

    @Query("SELECT * FROM words")
    suspend fun getAllWords(): List<WordEntity>

    @Query("SELECT korean FROM words WHERE TRIM(english) = TRIM(:target) COLLATE NOCASE LIMIT 1")
    suspend fun searchKoreanMeaning(target: String): String?

    @Query("SELECT korean FROM words WHERE TRIM(english) = TRIM(:target) COLLATE NOCASE")
    suspend fun searchKoreanMeanings(target: String): List<String>
}
