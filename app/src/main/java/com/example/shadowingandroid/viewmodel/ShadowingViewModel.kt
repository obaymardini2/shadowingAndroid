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
import com.example.shadowingandroid.data.Vocabulary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.min

data class ShadowingUiState(
    val isLoading: Boolean = false,
    val story: Story? = null,
    val userTranscript: String = "",
    val isRecording: Boolean = false,
    val isPlaying: Boolean = false, // TTS playing
    val diffResult: List<DiffWord> = emptyList(),
    val score: Int = 0,
    val previousPerformances: List<PerformanceRecord> = emptyList(),
    val highlightedWordRange: IntRange? = null, // For TTS highlighting
    val speechRate: Float = 1.0f // Default speed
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
    
    private var accumulatedText = ""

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
                    _uiState.update { it.copy(isPlaying = true, highlightedWordRange = null) }
                }
                override fun onDone(utteranceId: String?) {
                    _uiState.update { it.copy(isPlaying = false, highlightedWordRange = null) }
                }
                override fun onError(utteranceId: String?) {
                    _uiState.update { it.copy(isPlaying = false, highlightedWordRange = null) }
                }
                
                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    super.onRangeStart(utteranceId, start, end, frame)
                    _uiState.update { it.copy(highlightedWordRange = start until end) }
                }
            })
        }
    }

    fun toggleTts() {
        if (_uiState.value.isPlaying) {
            tts?.stop()
            _uiState.update { it.copy(isPlaying = false, highlightedWordRange = null) }
        } else {
            val text = _uiState.value.story?.content ?: return
            tts?.setSpeechRate(_uiState.value.speechRate)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "story_tts")
        }
    }
    
    fun updateSpeechRate(rate: Float) {
        _uiState.update { it.copy(speechRate = rate) }
    }
    
    fun applySpeechRate() {
        // If currently playing, restart playback with new rate
        if (_uiState.value.isPlaying) {
            val text = _uiState.value.story?.content ?: return
            tts?.setSpeechRate(_uiState.value.speechRate)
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
                     // Don't stop recording in state, just restart listening if intent is still active
                     if (_uiState.value.isRecording) {
                         startListeningInternal()
                     }
                }
                override fun onError(error: Int) {
                    // Restart if it's a timeout or no match, but stop on critical errors
                    if (_uiState.value.isRecording) {
                         // Using a small delay or check error type could be better, 
                         // but for continuous speech we often just restart.
                         if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                             startListeningInternal()
                         } else {
                             // For other errors, maybe stop or log
                             // Often we just want to keep trying for a smooth user experience
                             startListeningInternal() 
                         }
                    } else {
                        // Error happened after user stopped (or caused stopping)
                        // Try to calculate diff with what we have
                        calculateDiff(accumulatedText.trim())
                    }
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull() ?: ""
                    
                    if (text.isNotBlank()) {
                        accumulatedText += " $text"
                        _uiState.update { it.copy(userTranscript = accumulatedText.trim()) }
                    }
                    
                    if (_uiState.value.isRecording) {
                        startListeningInternal()
                    } else {
                        // Recording stopped by user, calculate final diff
                        calculateDiff(accumulatedText.trim())
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                     val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                     val text = matches?.firstOrNull() ?: ""
                     if (text.isNotBlank()) {
                         val currentFullText = (accumulatedText + " " + text).trim()
                         _uiState.update { it.copy(userTranscript = currentFullText) }
                     }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        // Clear diff result on start so we see original text
        _uiState.update { it.copy(isRecording = true, userTranscript = "", diffResult = emptyList(), score = 0) }
        accumulatedText = ""
        startListeningInternal()
    }
    
    private fun startListeningInternal() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        viewModelScope.launch { // Ensure main thread
             try {
                 speechRecognizer?.startListening(intent)
             } catch (e: Exception) {
                 e.printStackTrace()
                 _uiState.update { it.copy(isRecording = false) }
             }
        }
    }

    fun stopListening() {
        _uiState.update { it.copy(isRecording = false) }
        speechRecognizer?.stopListening()
        // Calculate diff immediately in case onResults doesn't fire
        calculateDiff(accumulatedText.trim())
    }

    private fun calculateDiff(userText: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val targetText = _uiState.value.story?.content ?: return@launch
            
            val targetWords = targetText.split(Regex("\\s+")).filter { it.isNotBlank() }
            val userWords = userText.split(Regex("\\s+")).filter { it.isNotBlank() }
            
            val n = targetWords.size
            val m = userWords.size
            
            // dp[i][j] stores the cost of aligning target[0..i-1] and user[0..j-1]
            val dp = Array(n + 1) { IntArray(m + 1) }
            
            for (i in 0..n) dp[i][0] = i
            for (j in 0..m) dp[0][j] = j
            
            for (i in 1..n) {
                for (j in 1..m) {
                    val targetWord = targetWords[i - 1]
                    val userWord = userWords[j - 1]
                    val cleanTarget = normalizeToken(targetWord)
                    val cleanUser = normalizeToken(userWord)
                    
                    val cost = if (cleanTarget == cleanUser) 0 else 1
                    
                    dp[i][j] = min(
                        dp[i - 1][j] + 1, // Deletion (Missed)
                        min(
                            dp[i][j - 1] + 1, // Insertion (Extra)
                            dp[i - 1][j - 1] + cost // Match or Substitution
                        )
                    )
                }
            }
            
            val diff = mutableListOf<DiffWord>()
            var i = n
            var j = m
            var matches = 0
            
            while (i > 0 || j > 0) {
                if (i > 0 && j > 0) {
                    val targetWord = targetWords[i - 1]
                    val userWord = userWords[j - 1]
                    val cleanTarget = normalizeToken(targetWord)
                    val cleanUser = normalizeToken(userWord)
                    
                    val cost = if (cleanTarget == cleanUser) 0 else 1
                    
                    // If match, take diagonal
                    if (cost == 0 && dp[i][j] == dp[i - 1][j - 1]) {
                        diff.add(0, DiffWord(targetWord, DiffType.MATCH))
                        matches++
                        i--
                        j--
                        continue
                    }
                    
                    // Check if substitution is the best path
                    val subCost = dp[i - 1][j - 1]
                    if (dp[i][j] == subCost + 1) {
                         // Treat as Extra + Missed
                         diff.add(0, DiffWord(userWord, DiffType.EXTRA))
                         diff.add(0, DiffWord(targetWord, DiffType.MISSED))
                         i--
                         j--
                         continue
                    }
                }
                
                if (j > 0 && (i == 0 || dp[i][j] == dp[i][j - 1] + 1)) {
                    diff.add(0, DiffWord(userWords[j - 1], DiffType.EXTRA))
                    j--
                } else if (i > 0 && (j == 0 || dp[i][j] == dp[i - 1][j] + 1)) {
                    diff.add(0, DiffWord(targetWords[i - 1], DiffType.MISSED))
                    i--
                }
            }

            val score = if (targetWords.isNotEmpty()) (matches.toFloat() / targetWords.size * 100).toInt() else 0
            _uiState.update { it.copy(diffResult = diff, score = score) }
        }
    }

    private fun normalizeToken(token: String): String {
        val cleaned = token.replace(Regex("[^\\p{L}\\p{N}]"), "").lowercase(Locale.getDefault())
        
        val numberMap = mapOf(
            "null" to "0",
            "eins" to "1",
            "ein" to "1", 
            "zwei" to "2",
            "drei" to "3",
            "vier" to "4",
            "fünf" to "5",
            "sechs" to "6",
            "sieben" to "7",
            "acht" to "8",
            "neun" to "9",
            "zehn" to "10",
            "elf" to "11",
            "zwölf" to "12",
            "dreizehn" to "13",
            "vierzehn" to "14",
            "fünfzehn" to "15",
            "sechzehn" to "16",
            "siebzehn" to "17",
            "achtzehn" to "18",
            "neunzehn" to "19",
            "zwanzig" to "20",
            "dreißig" to "30",
            "vierzig" to "40",
            "fünfzig" to "50",
            "sechzig" to "60",
            "siebzig" to "70",
            "achtzig" to "80",
            "neunzig" to "90",
            "hundert" to "100"
        )
        
        return numberMap[cleaned] ?: cleaned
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

    fun addToVocabulary(word: String) {
        val storyContent = _uiState.value.story?.content ?: return
        val sentences = storyContent.split(Regex("(?<=[.!?])\\s+"))
        val contextSentence = sentences.find { it.contains(word, ignoreCase = true) } ?: "Context not found"

        viewModelScope.launch {
            repository.addVocabulary(
                Vocabulary(
                    word = word,
                    contextSentence = contextSentence.trim(),
                    savedDate = System.currentTimeMillis()
                )
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
        speechRecognizer?.destroy()
    }
}
