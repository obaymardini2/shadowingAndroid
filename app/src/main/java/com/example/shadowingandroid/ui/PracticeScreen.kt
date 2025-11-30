package com.example.shadowingandroid.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.shadowingandroid.viewmodel.DiffType
import com.example.shadowingandroid.viewmodel.DiffWord
import com.example.shadowingandroid.viewmodel.ShadowingViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    viewModel: ShadowingViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                viewModel.startListening()
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.story?.title ?: "Practice") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            BottomAppBar {
                // TTS Button
                IconButton(onClick = { viewModel.toggleTts() }) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Default.Stop else Icons.Default.VolumeUp,
                        contentDescription = "TTS"
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                
                // Record Button
                FloatingActionButton(
                    onClick = {
                        if (uiState.isRecording) {
                            viewModel.stopListening()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    containerColor = if (uiState.isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = if (uiState.isRecording) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Record"
                    )
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                // Save Button
                IconButton(
                    onClick = { viewModel.savePerformance() },
                    enabled = uiState.score > 0
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save")
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (uiState.diffResult.isNotEmpty()) {
                Text(
                    text = "Score: ${uiState.score}%",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Text(text = buildDiffString(uiState.diffResult), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(
                    text = uiState.story?.content ?: "",
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            if (uiState.userTranscript.isNotEmpty() && uiState.isRecording) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = "Listening...", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                Text(text = uiState.userTranscript, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

fun buildDiffString(diff: List<DiffWord>) = buildAnnotatedString {
    diff.forEach { word ->
        val color = when (word.type) {
            DiffType.MATCH -> Color(0xFF4CAF50) // Green
            DiffType.MISSED -> Color(0xFFF44336) // Red
            DiffType.EXTRA -> Color(0xFF9E9E9E) // Grey
            DiffType.NONE -> Color.Black
        }
        withStyle(style = SpanStyle(color = color)) {
            append(word.word + " ")
        }
    }
}

