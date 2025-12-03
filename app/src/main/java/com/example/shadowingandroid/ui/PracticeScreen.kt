package com.example.shadowingandroid.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
    
    var selectedWord by remember { mutableStateOf<String?>(null) }
    var showVocabDialog by remember { mutableStateOf(false) }

    if (showVocabDialog && selectedWord != null) {
        AlertDialog(
            onDismissRequest = { showVocabDialog = false },
            title = { Text("Add to Vocabulary?") },
            text = { Text("Do you want to save '$selectedWord' to your vocabulary bank?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addToVocabulary(selectedWord!!)
                        showVocabDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVocabDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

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
                
                // Speed Control Slider
                // We use a Box with fixed width to ensure layout consistency
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Slider(
                            value = uiState.speechRate,
                            onValueChange = { viewModel.updateSpeechRate(it) },
                            onValueChangeFinished = { viewModel.applySpeechRate() },
                            valueRange = 0.5f..2.0f,
                            steps = 0
                        )
                        Text(
                            text = "${String.format("%.1f", uiState.speechRate)}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                // Interactive Text for Vocabulary Selection & TTS Highlighting
                val content = uiState.story?.content ?: ""
                val annotatedString = buildAnnotatedString { 
                    append(content)
                    
                    // Apply highlighting if playing
                    if (uiState.isPlaying && uiState.highlightedWordRange != null) {
                        val range = uiState.highlightedWordRange!!
                        // Ensure range is valid
                        if (range.first >= 0 && range.last < content.length) {
                            addStyle(
                                style = SpanStyle(background = Color.Yellow.copy(alpha = 0.4f)),
                                start = range.first,
                                end = range.last
                            )
                        }
                    }
                }
                
                var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                
                Text(
                    text = annotatedString,
                    style = MaterialTheme.typography.bodyLarge,
                    onTextLayout = { layoutResult = it },
                    modifier = Modifier.pointerInput(content) {
                        detectTapGestures { pos ->
                            layoutResult?.let { layoutResult ->
                                val offset = layoutResult.getOffsetForPosition(pos)
                                val wordRange = getWordRangeAtOffset(content, offset)
                                if (wordRange != null) {
                                    selectedWord = content.substring(wordRange)
                                    showVocabDialog = true
                                }
                            }
                        }
                    }
                )
                
                Text(
                    text = "(Tap a word to add to vocabulary)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 8.dp)
                )

                // Vocabulary Section
                uiState.story?.vocab?.let { vocabList ->
                    Spacer(modifier = Modifier.height(16.dp))
                    var isVocabExpanded by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { isVocabExpanded = !isVocabExpanded }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Difficult Vocabulary",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isVocabExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle Vocabulary"
                                )
                            }
                            
                            if (isVocabExpanded) {
                                Spacer(modifier = Modifier.height(8.dp))
                                vocabList.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = item.word,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = item.translation,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.userTranscript.isNotEmpty() && uiState.isRecording) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = "Listening...", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                Text(text = uiState.userTranscript, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

fun getWordRangeAtOffset(text: String, offset: Int): IntRange? {
    if (offset < 0 || offset >= text.length) return null
    
    // Don't select if clicking whitespace
    if (text[offset].isWhitespace()) return null

    var start = offset
    var end = offset

    while (start > 0 && !text[start - 1].isWhitespace() && !text[start - 1].isPunctuation()) {
        start--
    }
    while (end < text.length && !text[end].isWhitespace() && !text[end].isPunctuation()) {
        end++
    }
    
    return if (start < end) start until end else null
}

fun Char.isPunctuation(): Boolean {
    return !this.isLetterOrDigit()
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
