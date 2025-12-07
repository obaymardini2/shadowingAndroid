package com.example.shadowingandroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.shadowingandroid.data.Story
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    adventStories: List<Story>,
    maxStories: List<Story>,
    practiceStories: List<Story>,
    completedStoryIds: Set<String>,
    storyScores: Map<String, Int>,
    onStoryClick: (String) -> Unit,
    onVocabularyClick: () -> Unit,
    onImpersonationClick: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Advent Calendar", "Max's Travels", "Practice Scripts")

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Shadowing") },
                    actions = {
                        IconButton(onClick = onImpersonationClick) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = "Impersonation")
                        }
                        IconButton(onClick = onVocabularyClick) {
                            Icon(Icons.Default.MenuBook, contentDescription = "Vocabulary")
                        }
                    }
                )
                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title) }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            when (selectedTab) {
                0 -> AdventCalendar(stories = adventStories, completedStoryIds = completedStoryIds, storyScores = storyScores, onStoryClick = onStoryClick)
                1 -> MaxTravelsGamifiedList(stories = maxStories, completedStoryIds = completedStoryIds, storyScores = storyScores, onStoryClick = onStoryClick)
                2 -> PracticeScriptsList(stories = practiceStories, completedStoryIds = completedStoryIds, storyScores = storyScores, onStoryClick = onStoryClick)
            }
        }
    }
}

@Composable
fun PracticeScriptsList(stories: List<Story>, completedStoryIds: Set<String>, storyScores: Map<String, Int>, onStoryClick: (String) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(stories) { story ->
            val isCompleted = completedStoryIds.contains(story.id)
            val score = storyScores[story.id]
            
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onStoryClick(story.id) },
                elevation = CardDefaults.cardElevation(2.dp),
                colors = CardDefaults.cardColors(containerColor = if (isCompleted) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = story.content.take(50) + "...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (isCompleted && score != null) {
                        Text(
                            text = "$score%",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Bold
                        )
                    } else if (isCompleted) {
                         Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Completed",
                            tint = Color(0xFF4CAF50)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdventCalendar(stories: List<Story>, completedStoryIds: Set<String>, storyScores: Map<String, Int>, onStoryClick: (String) -> Unit) {
    val currentDay = LocalDate.now().dayOfMonth
    val isDecember = LocalDate.now().monthValue == 12
    
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(stories) { story ->
            val day = story.day ?: 0
            val isUnlocked = if (isDecember) day <= currentDay else true 
            val isCompleted = completedStoryIds.contains(story.id)
            val score = storyScores[story.id]
            
            AdventDoor(day = day, isUnlocked = isUnlocked, isCompleted = isCompleted, score = score) {
                if (isUnlocked) onStoryClick(story.id)
            }
        }
    }
}

@Composable
fun AdventDoor(day: Int, isUnlocked: Boolean, isCompleted: Boolean, score: Int?, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(enabled = isUnlocked, onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) Color(0xFF4CAF50) else if (isUnlocked) MaterialTheme.colorScheme.primaryContainer else Color.LightGray
        ),
        elevation = CardDefaults.cardElevation(if (isUnlocked) 4.dp else 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (isUnlocked) {
                if (isCompleted && score != null) {
                    Text(text = "$score%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                } else if (isCompleted) {
                    Icon(Icons.Default.Check, contentDescription = "Completed", tint = Color.White)
                } else {
                    Text(text = "$day", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            } else {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color.Gray)
            }
        }
    }
}

@Composable
fun MaxTravelsGamifiedList(stories: List<Story>, completedStoryIds: Set<String>, storyScores: Map<String, Int>, onStoryClick: (String) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp) // Spacing handled by items for line continuity
    ) {
        itemsIndexed(stories) { index, story ->
            val isCompleted = completedStoryIds.contains(story.id)
            val score = storyScores[story.id]
            TravelLevelItem(
                story = story,
                index = index + 1,
                isLast = index == stories.lastIndex,
                isCompleted = isCompleted,
                score = score,
                onClick = { onStoryClick(story.id) }
            )
        }
    }
}

@Composable
fun TravelLevelItem(story: Story, index: Int, isLast: Boolean, isCompleted: Boolean, score: Int?, onClick: () -> Unit) {
    IntrinsicHeightRow(modifier = Modifier.fillMaxWidth()) {
        // Timeline Column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(40.dp)
        ) {
            // Top Line
            if (index > 1) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Node Circle
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isCompleted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onClick) // Make node clickable too
            ) {
                if (isCompleted) {
                     Icon(Icons.Default.Check, contentDescription = "Completed", tint = Color.White, modifier = Modifier.size(20.dp))
                } else {
                    Text(
                        text = "$index",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Bottom Line
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Content Card
        Box(modifier = Modifier.padding(vertical = 16.dp)) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick),
                elevation = CardDefaults.cardElevation(4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.title.replace("Max's Reisen: ", ""), // Cleaner title
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = story.locationName ?: "Unknown",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (isCompleted && score != null) {
                         Text(
                            text = "$score%",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF4CAF50),
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = if (isCompleted) Icons.Default.Check else Icons.Default.Flight,
                            contentDescription = "Go",
                            tint = if (isCompleted) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IntrinsicHeightRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier = modifier.height(IntrinsicSize.Min), content = content)
}
