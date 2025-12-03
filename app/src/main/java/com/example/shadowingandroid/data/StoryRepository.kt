package com.example.shadowingandroid.data

import kotlinx.coroutines.flow.Flow

class StoryRepository(private val storyDao: StoryDao) {
    val allStories: Flow<List<Story>> = storyDao.getAllStories()
    val adventStories: Flow<List<Story>> = storyDao.getAdventStories()
    val maxStories: Flow<List<Story>> = storyDao.getMaxStories()
    val practiceStories: Flow<List<Story>> = storyDao.getPracticeStories()
    val customStories: Flow<List<Story>> = storyDao.getCustomStories()

    // Vocabulary
    val allVocabulary: Flow<List<Vocabulary>> = storyDao.getAllVocabulary()

    // Progress
    val completedStoryIds: Flow<List<String>> = storyDao.getCompletedStoryIds()
    val storyScores: Flow<List<StoryScore>> = storyDao.getStoryMaxScores()

    suspend fun getStory(id: String): Story? = storyDao.getStoryById(id)

    suspend fun addStory(story: Story) {
        storyDao.insertStory(story)
    }

    suspend fun savePerformance(record: PerformanceRecord) {
        storyDao.insertPerformance(record)
    }

    fun getPerformances(storyId: String): Flow<List<PerformanceRecord>> = storyDao.getPerformancesForStory(storyId)

    suspend fun addVocabulary(vocabulary: Vocabulary) {
        storyDao.insertVocabulary(vocabulary)
    }
}
