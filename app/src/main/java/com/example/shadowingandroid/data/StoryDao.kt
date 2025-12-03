package com.example.shadowingandroid.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StoryDao {
    @Query("SELECT * FROM stories")
    fun getAllStories(): Flow<List<Story>>

    @Query("SELECT * FROM stories WHERE category = 'ADVENT' ORDER BY day ASC")
    fun getAdventStories(): Flow<List<Story>>

    @Query("SELECT * FROM stories WHERE category = 'MAX'")
    fun getMaxStories(): Flow<List<Story>>

    @Query("SELECT * FROM stories WHERE category = 'PRACTICE'")
    fun getPracticeStories(): Flow<List<Story>>

    @Query("SELECT * FROM stories WHERE category = 'CUSTOM' ORDER BY id DESC")
    fun getCustomStories(): Flow<List<Story>>

    @Query("SELECT * FROM stories WHERE id = :id")
    suspend fun getStoryById(id: String): Story?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStories(stories: List<Story>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStory(story: Story)

    // Performance
    @Insert
    suspend fun insertPerformance(record: PerformanceRecord)

    @Query("SELECT * FROM performance_records WHERE storyId = :storyId ORDER BY datePracticed DESC")
    fun getPerformancesForStory(storyId: String): Flow<List<PerformanceRecord>>

    @Query("SELECT DISTINCT storyId FROM performance_records")
    fun getCompletedStoryIds(): Flow<List<String>>

    @Query("SELECT storyId, MAX(score) as maxScore FROM performance_records GROUP BY storyId")
    fun getStoryMaxScores(): Flow<List<StoryScore>>

    // Vocabulary
    @Insert
    suspend fun insertVocabulary(vocab: Vocabulary)

    @Query("SELECT * FROM vocabulary ORDER BY savedDate DESC")
    fun getAllVocabulary(): Flow<List<Vocabulary>>
}
