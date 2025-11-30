package com.example.shadowingandroid.viewmodel

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shadowingandroid.data.PerformanceRecord
import com.example.shadowingandroid.data.Story
import com.example.shadowingandroid.data.StoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class ShadowingUiState(
    val isLoading: Boolean = false,
    val story: Story? = null,
    val userTranscript: String = "",
    val isRecording: Boolean = false,
    val isPlaying: Boolean = false, // TTS playing
    val diffResult: List<DiffWord> = emptyList(),
    val score: Int = 0,
    val previousPerformances: List<PerformanceRecord> = emptyList()
)

data class DiffWord(
    val word: String,
    val type: DiffType
)

enum class DiffType {
    MATCH, MISSED, EXTRA, NONE
}

class ShadowingViewModel(
    application: Application,
    private val repository: StoryRepository
) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val _uiState = MutableStateFlow(ShadowingUiState())
    val uiState: StateFlow<ShadowingUiState> = _uiState.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val context = application.applicationContext

    init {
        tts = TextToSpeech(context, this)
        // SpeechRecognizer should be created on the main thread, which this is.
    }

    fun loadStory(storyId: String) {
        viewModelScope.launch {
            val story = repository.getStory(storyId)
            _uiState.update { it.copy(story = story) }
            if (story != null) {
                repository.getPerformances(storyId).collect { records ->
                    _uiState.update { it.copy(previousPerformances = records) }
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.GERMAN
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _uiState.update { it.copy(isPlaying = true) }
                }
                override fun onDone(utteranceId: String?) {
                    _uiState.update { it.copy(isPlaying = false) }
                }
                override fun onError(utteranceId: String?) {
                    _uiState.update { it.copy(isPlaying = false) }
                }
            })
        }
    }

    fun toggleTts() {
        if (_uiState.value.isPlaying) {
            tts?.stop()
            _uiState.update { it.copy(isPlaying = false) }
        } else {
            val text = _uiState.value.story?.content ?: return
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "story_tts")
        }
    }

    fun startListening() {
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                     _uiState.update { it.copy(isRecording = false) }
                }
                override fun onError(error: Int) {
                    _uiState.update { it.copy(isRecording = false) }
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull() ?: ""
                    _uiState.update { it.copy(userTranscript = text, isRecording = false) }
                    calculateDiff(text)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                     val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                     val text = matches?.firstOrNull() ?: ""
                     _uiState.update { it.copy(userTranscript = text) }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        viewModelScope.launch { // Ensure main thread
             try {
                 speechRecognizer?.startListening(intent)
                 _uiState.update { it.copy(isRecording = true, userTranscript = "") }
             } catch (e: Exception) {
                 e.printStackTrace()
             }
        }
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _uiState.update { it.copy(isRecording = false) }
    }

    private fun calculateDiff(userText: String) {
        val targetText = _uiState.value.story?.content ?: return
        
        val targetWords = targetText.split(Regex("\\s+")).filter { it.isNotBlank() }
        val userWords = userText.split(Regex("\\s+")).filter { it.isNotBlank() }
        
        // Simple diff logic (LCS based or just sequential match)
        // For shadowing, sequential match is often enough, or a simple alignment.
        // Let's do a very basic alignment for now.
        
        val diff = mutableListOf<DiffWord>()
        var userIndex = 0
        var targetIndex = 0
        var matches = 0

        // This is a naive comparison. For better results, use Levenshtein or DiffMatchPatch.
        // Here we just mark words.
        
        // Optimization: use a simplified diff strategy
        // We will try to match user words to target words.
        
        while (targetIndex < targetWords.size) {
            val targetWord = targetWords[targetIndex]
            // Clean punctuation for comparison
            val cleanTarget = targetWord.replace(Regex("[^\\w]"), "")
            
            if (userIndex < userWords.size) {
                val userWord = userWords[userIndex]
                val cleanUser = userWord.replace(Regex("[^\\w]"), "")
                
                if (cleanTarget.equals(cleanUser, ignoreCase = true)) {
                    diff.add(DiffWord(targetWord, DiffType.MATCH))
                    matches++
                    userIndex++
                } else {
                    // Look ahead slightly to see if it was just a missed word
                    var found = false
                    for (k in 1..3) {
                        if (userIndex + k < userWords.size) {
                             val nextUser = userWords[userIndex + k].replace(Regex("[^\\w]"), "")
                             if (cleanTarget.equals(nextUser, ignoreCase = true)) {
                                 // The words in between were extra
                                 for (j in 0 until k) {
                                     diff.add(DiffWord(userWords[userIndex + j], DiffType.EXTRA))
                                 }
                                 diff.add(DiffWord(targetWord, DiffType.MATCH))
                                 matches++
                                 userIndex += k + 1
                                 found = true
                                 break
                             }
                        }
                    }
                    
                    if (!found) {
                         diff.add(DiffWord(targetWord, DiffType.MISSED))
                    }
                }
            } else {
                diff.add(DiffWord(targetWord, DiffType.MISSED))
            }
            targetIndex++
        }
        
        // Add remaining user words as extra
        while (userIndex < userWords.size) {
            diff.add(DiffWord(userWords[userIndex], DiffType.EXTRA))
            userIndex++
        }

        val score = if (targetWords.isNotEmpty()) (matches.toFloat() / targetWords.size * 100).toInt() else 0
        _uiState.update { it.copy(diffResult = diff, score = score) }
    }

    fun savePerformance() {
        val state = _uiState.value
        val storyId = state.story?.id ?: return
        
        viewModelScope.launch {
            val record = PerformanceRecord(
                storyId = storyId,
                score = state.score,
                userTranscript = state.userTranscript,
                datePracticed = System.currentTimeMillis()
            )
            repository.savePerformance(record)
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
        speechRecognizer?.destroy()
    }
}

