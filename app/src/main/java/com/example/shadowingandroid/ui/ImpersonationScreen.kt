package com.example.shadowingandroid.ui

import android.Manifest
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.shadowingandroid.ui.components.AudioComparisonGraph
import com.example.shadowingandroid.viewmodel.ImpersonationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImpersonationScreen(
    viewModel: ImpersonationViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    
    var hasPermission by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasPermission = granted }
    )

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? ->
            uri?.let { viewModel.setReferenceVideo(it, context) }
        }
    )

    LaunchedEffect(Unit) {
        launcher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Impersonation Trainer") })
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 1. Reference Section
            ReferenceSection(
                referenceFile = uiState.referenceFile,
                onPickVideo = { videoPickerLauncher.launch("video/*") },
                onLoadYouTube = { url -> viewModel.loadYouTubeVideo(url) },
                isRecording = uiState.isRecording,
                isProcessing = uiState.isProcessing
            )

            // 2. User Recording Section
            if (uiState.referenceFile != null) {
                UserRecordingSection(
                    isRecording = uiState.isRecording,
                    onStartRecording = {
                        if (hasPermission) {
                            viewModel.startRecording()
                        } else {
                            launcher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onStopRecording = {
                        viewModel.stopRecording()
                        viewModel.analyze()
                    }
                )
            }

            // 3. Analysis Section
            if (uiState.isProcessing) {
                CircularProgressIndicator()
                Text("Analyzing audio...")
            }

            uiState.comparisonResult?.let { result ->
                ResultSection(result)
            }

            if (uiState.error != null) {
                Text(
                    text = "Error: ${uiState.error}",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton

// ... inside ReferenceSection ...

@Composable
fun ReferenceSection(
    referenceFile: java.io.File?,
    onPickVideo: () -> Unit,
    onLoadYouTube: (String) -> Unit,
    isRecording: Boolean,
    isProcessing: Boolean
) {
    var youTubeUrl by remember { mutableStateOf("") }
    var isYouTubeInputVisible by remember { mutableStateOf(false) }
    // State to hold the VideoView reference to mute/unmute
    var videoViewRef: VideoView? by remember { mutableStateOf(null) }

import android.media.MediaPlayer

// ...

    // Mute video when recording
    // We need a state to hold the MediaPlayer because VideoView doesn't expose setVolume
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(isRecording, mediaPlayerRef) {
        mediaPlayerRef?.let { mp ->
            if (isRecording) {
                mp.setVolume(0f, 0f)
            } else {
                mp.setVolume(1f, 1f)
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Step 1: Reference Video", style = MaterialTheme.typography.titleMedium)
            
            if (referenceFile != null) {
                // Video Player
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black)
                ) {
                   AndroidView(
                       factory = { context ->
                           VideoView(context).apply {
                               setVideoPath(referenceFile.absolutePath)
                               setOnPreparedListener { mp ->
                                   mp.isLooping = true
                                   mediaPlayerRef = mp // Capture the MediaPlayer
                                   mp.start()
                               }
                           }
                       },
                       update = { view ->
                           // Ensure video path is set if view is recreated? 
                           // Usually AndroidView handles this, but if referenceFile changes we might need logic.
                           // For now simple factory is enough for the file we have.
                       },
                       modifier = Modifier.fillMaxSize()
                   )
                   
                   // Overlay to show "Muted during recording"
                   if (isRecording) {
                       Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha=0.0f)), contentAlignment = Alignment.TopCenter) {
                           Text("Recording... (Audio Muted)", color = Color.White, modifier = Modifier.background(Color.Red).padding(4.dp))
                       }
                   }
                }
                Text("Video loaded.", style = MaterialTheme.typography.bodySmall)
                
                Button(
                    onClick = onPickVideo,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isRecording && !isProcessing
                ) {
                    Text("Change Reference Video")
                }
            } else {
                Text("No reference loaded.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                
                if (isYouTubeInputVisible) {
                    Column {
                         OutlinedTextField(
                            value = youTubeUrl,
                            onValueChange = { youTubeUrl = it },
                            label = { Text("YouTube URL") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { isYouTubeInputVisible = false }) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = { 
                                    if (youTubeUrl.isNotBlank()) {
                                        onLoadYouTube(youTubeUrl)
                                        isYouTubeInputVisible = false 
                                    }
                                },
                                enabled = !isProcessing
                            ) {
                                Text("Download")
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = onPickVideo,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isRecording && !isProcessing
                    ) {
                        Text("Upload/Select Video")
                    }
                    Button(
                        onClick = { isYouTubeInputVisible = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isRecording && !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Use YouTube Link")
                    }
                }
            }
        }
    }
}

@Composable
fun UserRecordingSection(
    isRecording: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Step 2: Your Turn", style = MaterialTheme.typography.titleMedium)
            Text("Mimic the reference exactly!", style = MaterialTheme.typography.bodyMedium)

            Button(
                onClick = {
                    if (isRecording) onStopRecording() else onStartRecording()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) Color.Red else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text(
                    text = if (isRecording) "STOP RECORDING" else "START RECORDING",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ResultSection(result: com.example.shadowingandroid.audio.ComparisonResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Step 3: Analysis", style = MaterialTheme.typography.titleMedium)
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ScoreItem("Total", result.similarityScore)
                ScoreItem("Pitch", result.pitchScore)
                ScoreItem("Rhythm", result.rhythmScore)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text("Ghost Visualization (Grey: Ref, Red: You)", style = MaterialTheme.typography.labelMedium)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(Color.LightGray.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            ) {
                AudioComparisonGraph(
                    referenceData = result.referencePitch,
                    userData = result.userPitch,
                    modifier = Modifier.fillMaxSize().padding(8.dp)
                )
            }
        }
    }
}

@Composable
fun ScoreItem(label: String, score: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(
            text = "%.0f%%".format(score * 100),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (score > 0.8f) Color.Green else if (score > 0.5f) Color.Yellow else Color.Red
        )
    }
}
