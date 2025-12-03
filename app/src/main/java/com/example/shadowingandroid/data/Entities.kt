package com.example.shadowingandroid.data

import androidx.room.Entity
import androidx.room.PrimaryKey

data class VocabItem(
    val word: String,
    val translation: String
)

@Entity(tableName = "stories")
data class Story(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val category: String, // "MAX" or "ADVENT"
    val day: Int? = null, // For Advent
    val locationName: String? = null, // For Max
    val lat: Double? = null, // For Max
    val lng: Double? = null, // For Max
    val vocab: List<VocabItem>? = null
)

@Entity(tableName = "performance_records")
data class PerformanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val storyId: String,
    val score: Int,
    val userTranscript: String,
    val datePracticed: Long
)

data class StoryScore(
    val storyId: String,
    val maxScore: Int
)

@Entity(tableName = "vocabulary")
data class Vocabulary(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val contextSentence: String,
    val savedDate: Long
)
