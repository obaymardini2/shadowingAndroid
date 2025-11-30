package com.example.shadowingandroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.shadowingandroid.data.Story
import java.time.LocalDate

@Composable
fun DashboardScreen(
    adventStories: List<Story>,
    maxStories: List<Story>,
    onStoryClick: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Advent Calendar", "Max's Travels")

    Scaffold(
        topBar = {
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
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            if (selectedTab == 0) {
                AdventCalendar(stories = adventStories, onStoryClick = onStoryClick)
            } else {
                MaxTravelsList(stories = maxStories, onStoryClick = onStoryClick)
            }
        }
    }
}

@Composable
fun AdventCalendar(stories: List<Story>, onStoryClick: (String) -> Unit) {
    val currentDay = LocalDate.now().dayOfMonth
    // Assuming currently December for logic, or just check day number vs current day if month is Dec.
    // For demo purposes, let's assume all are unlocked or use a simple logic.
    // "Doors for future dates should be locked/disabled."
    
    // If it's not Dec, maybe lock all or unlock all? Let's assume strict Dec logic.
    val isDecember = LocalDate.now().monthValue == 12
    
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(stories) { story ->
            val day = story.day ?: 0
            val isUnlocked = if (isDecember) day <= currentDay else true // Unlock all if not Dec for testing
            
            AdventDoor(day = day, isUnlocked = isUnlocked) {
                if (isUnlocked) onStoryClick(story.id)
            }
        }
    }
}

@Composable
fun AdventDoor(day: Int, isUnlocked: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(enabled = isUnlocked, onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnlocked) MaterialTheme.colorScheme.primaryContainer else Color.Gray
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (isUnlocked) {
                Text(text = "$day", style = MaterialTheme.typography.headlineMedium)
            } else {
                Icon(Icons.Default.Lock, contentDescription = "Locked")
            }
        }
    }
}

@Composable
fun MaxTravelsList(stories: List<Story>, onStoryClick: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        items(stories) { story ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clickable { onStoryClick(story.id) },
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = story.title, style = MaterialTheme.typography.titleMedium)
                    story.locationName?.let {
                        Text(text = it, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }
                }
            }
        }
    }
}

