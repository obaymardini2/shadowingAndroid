package com.example.shadowingandroid.data

import kotlinx.coroutines.flow.Flow

class StoryRepository(private val storyDao: StoryDao) {
    val allStories: Flow<List<Story>> = storyDao.getAllStories()
    val adventStories: Flow<List<Story>> = storyDao.getAdventStories()
    val maxStories: Flow<List<Story>> = storyDao.getMaxStories()

    suspend fun getStory(id: String): Story? = storyDao.getStoryById(id)

    suspend fun savePerformance(record: PerformanceRecord) {
        storyDao.insertPerformance(record)
    }

    fun getPerformances(storyId: String): Flow<List<PerformanceRecord>> = storyDao.getPerformancesForStory(storyId)
}

