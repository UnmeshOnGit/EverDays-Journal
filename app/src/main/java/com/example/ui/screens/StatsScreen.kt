package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.JournalViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: JournalViewModel,
    modifier: Modifier = Modifier
) {
    val journals by viewModel.allJournals.collectAsState()
    val streakInfo by viewModel.streakInfo.collectAsState()

    // Calculations based on actual loaded items
    val totalEntries = journals.size
    val totalWords = journals.sumOf { it.entry.wordCount }
    val averageWordsPerDay = if (totalEntries == 0) 0 else totalWords / totalEntries
    val totalPhotos = journals.sumOf { it.images.size }

    // Mood counts map
    val moodCounts = remember(journals) {
        val map = mutableMapOf("😀" to 0, "🙂" to 0, "😐" to 0, "☹️" to 0, "😭" to 0)
        journals.forEach { journal ->
            val mood = journal.entry.mood
            if (map.containsKey(mood)) {
                map[mood] = map.getValue(mood) + 1
            } else if (mood.isNotBlank()) {
                map[mood] = 1
            }
        }
        map
    }

    val mostCommonMood = remember(moodCounts) {
        val maxEntry = moodCounts.maxByOrNull { it.value }
        if (maxEntry != null && maxEntry.value > 0) {
            Pair(maxEntry.key, maxEntry.value)
        } else {
            Pair("😐", 0)
        }
    }

    // Monthly volume chart coordinates
    val monthlyEntryCounts = remember(journals) {
        // Collect last 6 calendar months
        val format = SimpleDateFormat("MMM", Locale.getDefault())
        val cal = Calendar.getInstance()
        val monthsRange = mutableListOf<String>()
        val countsMap = mutableMapOf<String, Int>()

        // Initialize last 6 months
        for (i in 0 until 6) {
            val monthStr = format.format(cal.time)
            monthsRange.add(0, monthStr)
            countsMap[monthStr] = 0
            cal.add(Calendar.MONTH, -1)
        }

        // Aggregate
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        journals.forEach { journal ->
            try {
                val date = sdf.parse(journal.entry.date)
                if (date != null) {
                    val mCal = Calendar.getInstance().apply { time = date }
                    val mStr = format.format(mCal.time)
                    if (countsMap.containsKey(mStr)) {
                        countsMap[mStr] = countsMap.getValue(mStr) + 1
                    }
                }
            } catch (e: Exception) {
                // Ignore formatting errors
            }
        }
        monthsRange.map { Pair(it, countsMap.getValue(it)) }
    }

    Scaffold(
        modifier = modifier.testTag("stats_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Dashboard & Writing Analytics", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            
            // --- ROW 1: QUICK METADATA GRID ---
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Book, "Total entries", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Total Entries", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("$totalEntries", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Article, "Total words", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Total Words", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("$totalWords", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.HistoryEdu, "Word depth", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Avg Word/Day", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("$averageWordsPerDay", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Collections, "Images cached", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Photos Stored", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text("$totalPhotos", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // --- STREAK CARD DECORATION ---
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1.5f)) {
                        Text(
                            text = "WRITING CONSISTENCY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Day Streaks Tracker",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "A daily dose of journaling forms healthy reflection loops. Write daily to expand your streak!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            // Circular streak indicator
                            val primaryColor = MaterialTheme.colorScheme.primary
                            Canvas(modifier = Modifier.size(80.dp)) {
                                drawArc(
                                    color = primaryColor.copy(alpha = 0.2f),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(6.dp.toPx())
                                )
                                drawArc(
                                    color = Color(0xFFFF5722),
                                    startAngle = -90f,
                                    sweepAngle = (minOf(streakInfo.currentStreak, 30).toFloat() / 30f) * 360f,
                                    useCenter = false,
                                    style = Stroke(6.dp.toPx())
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color(0xFFFF5722),
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "${streakInfo.currentStreak}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Days", fontSize = 9.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Longest: ${streakInfo.longestStreak} days",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // --- MOOD DISTRIBUTION BAR CHART ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Mood Distributions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Most Common: ${mostCommonMood.first} (${mostCommonMood.second} days)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    moodCounts.forEach { (emoji, count) ->
                        val ratio = if (totalEntries == 0) 0f else count.toFloat() / totalEntries.toFloat()
                        val moodColor = when (emoji) {
                            "😀" -> MoodExcellent
                            "🙂" -> MoodGood
                            "😐" -> MoodNeutral
                            "☹️" -> MoodBad
                            else -> MoodTerrible
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(text = emoji, fontSize = 24.sp, modifier = Modifier.width(36.dp))
                            
                            // Bar layout
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fraction = maxOf(ratio, 0.04f)) // minimum visible colored bar
                                        .background(moodColor)
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            Text(
                                text = "$count d",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(30.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }

            // --- MONTHLY VOLUME CHART ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Writing Volume (Last 6 Months)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    // Simple robust vertical columns chart
                    val maxMonthCount = (monthlyEntryCounts.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        monthlyEntryCounts.forEach { (monthName, count) ->
                            val heightRatio = count.toFloat() / maxMonthCount.toFloat()
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.fillMaxHeight().weight(1f)
                            ) {
                                if (count > 0) {
                                    Text(
                                        text = "$count",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(vertical = 4.dp)
                                        .width(22.dp)
                                        .fillMaxHeight(fraction = maxOf(heightRatio, 0.04f))
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = monthName,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
