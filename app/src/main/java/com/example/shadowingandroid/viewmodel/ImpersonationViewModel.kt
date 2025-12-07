package com.example.shadowingandroid.viewmodel

import android.app.Application
import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shadowingandroid.audio.AudioProcessor
import com.example.shadowingandroid.audio.AudioRecorder
import com.example.shadowingandroid.audio.ComparisonResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImpersonationUiState(
    val isPlayingReference: Boolean = false,
    val isRecording: Boolean = false,
    val isProcessing: Boolean = false,
    val comparisonResult: ComparisonResult? = null,
    val referenceFile: File? = null,
    val userFile: File? = null,
    val error: String? = null
)

class ImpersonationViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ImpersonationUiState())
    val uiState: StateFlow<ImpersonationUiState> = _uiState.asStateFlow()

import com.example.shadowingandroid.utils.YouTubeDownloader

// ...

    private val audioProcessor = AudioProcessor(application)
    private val audioRecorder = AudioRecorder(application)
    private val youTubeDownloader = YouTubeDownloader(application)
    private var mediaPlayer: MediaPlayer? = null

    // ...

    fun loadYouTubeVideo(url: String) {
        _uiState.update { it.copy(isProcessing = true, error = null) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                val file = File(context.cacheDir, "youtube_reference.mp4")
                
                val success = youTubeDownloader.downloadVideo(url, file)
                
                if (success && file.exists()) {
                    _uiState.update { 
                        it.copy(
                            isProcessing = false,
                            referenceFile = file, 
                            error = null,
                            comparisonResult = null
                        ) 
                    }
                } else {
                    _uiState.update { 
                        it.copy(isProcessing = false, error = "Failed to download YouTube video") 
                    }
                }
            } catch (e: Exception) {
                _uiState.update { 
                    it.copy(isProcessing = false, error = "YouTube error: ${e.message}") 
                }
            }
        }
    }

    fun loadReferenceAudio(assetName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                val file = File(context.cacheDir, "reference.mp4")
                
                // Copy from assets
                try {
                    context.assets.open(assetName).use { inputStream ->
                        FileOutputStream(file).use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                } catch (e: Exception) {
                    if (!file.exists()) {
                        _uiState.update { it.copy(error = "Reference audio not found") }
                        return@launch
                    }
                }

                _uiState.update { it.copy(referenceFile = file, error = null) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message) }
            }
        }
    }
    
    fun setReferenceVideo(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val contentResolver = context.contentResolver
                val tempFile = File(context.cacheDir, "reference_video_temp.mp4")
                
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                }
                
                _uiState.update { 
                    it.copy(
                        referenceFile = tempFile, 
                        error = null, 
                        comparisonResult = null
                    ) 
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Failed to load video: ${e.message}") }
            }
        }
    }

    fun playReference() {
        // No-op for now if UI handles VideoView
    }

    fun stopReference() {
        // No-op for now if UI handles VideoView
    }

    fun startRecording() {
        // No-op for stopReference since UI handles video
        
        val context = getApplication<Application>()
        val userFile = File(context.cacheDir, "user_recording_${System.currentTimeMillis()}.mp4")
        
        audioRecorder.startRecording(userFile)
        _uiState.update { it.copy(isRecording = true, userFile = userFile, comparisonResult = null) }
    }

    // Debug: Record a new reference (Still useful for audio-only quick test)
    fun startRecordingReference() {
        val context = getApplication<Application>()
        val refFile = File(context.cacheDir, "reference_recording.mp4")
        
        audioRecorder.startRecording(refFile)
        _uiState.update { it.copy(isRecording = true, referenceFile = refFile, comparisonResult = null) }
    }

    fun stopRecording() {
        if (!_uiState.value.isRecording) return

        audioRecorder.stopRecording()
        _uiState.update { it.copy(isRecording = false) }
    }
    
    fun analyze() {
        _uiState.update { it.copy(isProcessing = true) }
        processRecording()
    }

    private fun processRecording() {
        viewModelScope.launch(Dispatchers.Default) {
            val ref = _uiState.value.referenceFile
            val user = _uiState.value.userFile

            if (ref == null || user == null || !ref.exists() || !user.exists()) {
                _uiState.update { it.copy(isProcessing = false, error = "Missing audio files") }
                return@launch
            }

            try {
                // Run heavy processing
                val result = audioProcessor.process(ref, user)
                
                withContext(Dispatchers.Main) {
                    _uiState.update { 
                        it.copy(
                            isProcessing = false, 
                            comparisonResult = result
                        ) 
                    }
                }
            } catch (e: Exception) {
                 withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isProcessing = false, error = "Analysis failed: ${e.message}") }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        mediaPlayer?.release()
        audioRecorder.stopRecording()
    }
}
