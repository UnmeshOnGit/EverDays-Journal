package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.JournalWithDetails
import com.example.ui.theme.*
import com.example.ui.viewmodel.JournalViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(
    viewModel: JournalViewModel,
    onNavigateToEditor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val allJournals by viewModel.allJournals.collectAsState()
    val streakInfo by viewModel.streakInfo.collectAsState()

    var activeCalendar by remember { mutableStateOf(Calendar.getInstance()) }
    var year by remember { mutableStateOf(activeCalendar.get(Calendar.YEAR)) }
    var month by remember { mutableStateOf(activeCalendar.get(Calendar.MONTH)) } // 0-indexed

    // Long press preview dialog state
    var selectedPreviewJournal by remember { mutableStateOf<JournalWithDetails?>(null) }

    val monthName = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
        }
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    // Prepare calendar cells
    val daysInMonth = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 (Sun) to 6 (Sat)
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        
        val list = mutableListOf<CalendarCell>()
        // Spacers for offset
        for (i in 0 until firstDayOfWeek) {
            list.add(CalendarCell.Spacer)
        }
        // Living dates
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = sdf.format(Date())
        
        for (day in 1..maxDays) {
            val dateCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            val dateStr = sdf.format(dateCal.time)
            
            val entryDetails = allJournals.find { it.entry.date == dateStr }
            val isCurrentDay = dateStr == todayStr
            val isStreakHighlight = streakInfo.streakDates.contains(dateStr)

            list.add(
                CalendarCell.Day(
                    day = day,
                    dateString = dateStr,
                    journal = entryDetails,
                    isToday = isCurrentDay,
                    isStreak = isStreakHighlight
                )
            )
        }
        list
    }

    Scaffold(
        modifier = modifier.testTag("calendar_screen"),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // App Logo and Name
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MenuBook,
                            contentDescription = "EverDays Logo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "EverDays",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 0.5.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = monthName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("month_name_title")
                    )

                    Row {
                        IconButton(
                            onClick = {
                                activeCalendar.apply {
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    add(Calendar.MONTH, -1)
                                }
                                year = activeCalendar.get(Calendar.YEAR)
                                month = activeCalendar.get(Calendar.MONTH)
                            },
                            modifier = Modifier.testTag("prev_month_btn")
                        ) {
                            Icon(Icons.Default.ChevronLeft, "Previous Month")
                        }

                        IconButton(
                            onClick = {
                                activeCalendar.apply {
                                    set(Calendar.YEAR, year)
                                    set(Calendar.MONTH, month)
                                    add(Calendar.MONTH, 1)
                                }
                                year = activeCalendar.get(Calendar.YEAR)
                                month = activeCalendar.get(Calendar.MONTH)
                            },
                            modifier = Modifier.testTag("next_month_btn")
                        ) {
                            Icon(Icons.Default.ChevronRight, "Next Month")
                        }
                    }
                }

                // Streaks banner card if streaks > 0
                if (streakInfo.currentStreak > 0) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = "Streak Fire",
                                tint = Color(0xFFFF5722),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Weekly Burning Fire! You maintain a dynamic streak of ${streakInfo.currentStreak} days! (Longest: ${streakInfo.longestStreak} days)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    viewModel.selectDate(todayStr)
                    onNavigateToEditor(todayStr)
                },
                icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                text = { Text("Write Today") },
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("fab_write_today")
            )
        }
    ) { innerPadding ->
        // Get past 3 days (Today, Yesterday, 2 Days Ago)
        val pastThreeDaysList = remember(allJournals) {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val displaySdf = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
            val list = mutableListOf<Triple<String, String, JournalWithDetails?>>()
            val cal = Calendar.getInstance()
            
            for (i in 0..2) {
                val dateStr = sdf.format(cal.time)
                val label = when (i) {
                    0 -> "Today"
                    1 -> "Yesterday"
                    else -> SimpleDateFormat("EEEE", Locale.getDefault()).format(cal.time)
                }
                val formattedDateLabel = "$label (${displaySdf.format(cal.time)})"
                
                val entryVal = allJournals.find { it.entry.date == dateStr }
                list.add(Triple(dateStr, formattedDateLabel, entryVal))
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
            list
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Day headers
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val weekDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                weekDays.forEach { dayHeader ->
                    Text(
                        text = dayHeader,
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 8.dp),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                    )
                }
            }

            // Custom non-nested Grid for Month Calendar layout
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calendar_grid"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chunkedDays = remember(daysInMonth) { daysInMonth.chunked(7) }
                chunkedDays.forEach { rowDays ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowDays.forEach { cell ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.1f)
                            ) {
                                when (cell) {
                                    is CalendarCell.Spacer -> {
                                        // Empty spacer box
                                    }
                                    is CalendarCell.Day -> {
                                        val moodRingColor = remember(cell.journal) {
                                            when (cell.journal?.entry?.mood) {
                                                "😀" -> MoodExcellent
                                                "🙂" -> MoodGood
                                                "😐" -> MoodNeutral
                                                "☹️" -> MoodBad
                                                "😭" -> MoodTerrible
                                                else -> Color.Transparent
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    when {
                                                        cell.isToday -> MaterialTheme.colorScheme.secondaryContainer
                                                        cell.isStreak -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                                    }
                                                )
                                                .border(
                                                    width = if (cell.isToday) 2.dp else if (moodRingColor != Color.Transparent) 2.dp else 0.dp,
                                                    color = if (cell.isToday) MaterialTheme.colorScheme.primary else moodRingColor,
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        viewModel.selectDate(cell.dateString)
                                                        onNavigateToEditor(cell.dateString)
                                                    },
                                                    onLongClick = {
                                                        if (cell.journal != null) {
                                                            selectedPreviewJournal = cell.journal
                                                        }
                                                    }
                                                )
                                                .padding(4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (cell.isStreak) {
                                                        Icon(
                                                            imageVector = Icons.Default.LocalFireDepartment,
                                                            contentDescription = "Streak Flame",
                                                            tint = Color(0xFFFF5722),
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                    } else {
                                                        Spacer(modifier = Modifier.size(11.dp))
                                                    }

                                                    if (cell.journal?.images?.isNotEmpty() == true) {
                                                        Icon(
                                                            imageVector = Icons.Default.PhotoCamera,
                                                            contentDescription = "Contains Photos",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                    } else {
                                                        Spacer(modifier = Modifier.size(11.dp))
                                                    }
                                                }

                                                Text(
                                                    text = cell.day.toString(),
                                                    fontWeight = if (cell.isToday || cell.dateString == viewModel.selectedDateString.value) FontWeight.Bold else FontWeight.Normal,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (cell.dateString == viewModel.selectedDateString.value) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else if (cell.isToday) {
                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )

                                                if (cell.journal != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.size(6.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        // Pad incomplete last row with empty space
                        if (rowDays.size < 7) {
                            for (i in 0 until (7 - rowDays.size)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // --- RECENT JOURNALS (PAST 3 DAYS LIST) ---
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "MY JOURNAL (PAST 3 DAYS)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            pastThreeDaysList.forEach { (dateStr, label, journal) ->
                val hasBgImage = journal?.images?.firstOrNull() != null
                
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable {
                            viewModel.selectDate(dateStr)
                            onNavigateToEditor(dateStr)
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasBgImage) Color.Black else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    ) {
                        // Background image if uploaded
                        if (hasBgImage) {
                            val imgFile = journal!!.images.first().getResolvedFile(context)
                            AsyncImage(
                                model = imgFile,
                                contentDescription = "Journal Background",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            // Elegant semi-transparent dark tint overlay for readability
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color.Black.copy(alpha = 0.45f))
                            )
                        }

                        // Overlay content
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Top Row: Date label & Mood emoji
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasBgImage) Color.White else MaterialTheme.colorScheme.primary
                                )
                                if (journal != null) {
                                    Text(
                                        text = journal.entry.mood,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.EditCalendar,
                                        contentDescription = null,
                                        tint = if (hasBgImage) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Middle/Bottom space: Title & Content
                            Column {
                                if (journal != null) {
                                    Text(
                                        text = journal.entry.title.ifBlank { "Untitled Journal Entry" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (hasBgImage) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = journal.entry.content.ifBlank { "No content written..." },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (hasBgImage) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                } else {
                                    Text(
                                        text = "No journal entry recorded.",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (hasBgImage) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    )
                                    Text(
                                        text = "Tap here to express yourself, reflect, and keep your memories alive!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (hasBgImage) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- ON THIS DAY MEMORIES (PREVIOUS YEARS) ---
            val selectedDateString by viewModel.selectedDateString.collectAsState()
            val onThisDayJournals = remember(selectedDateString, allJournals) {
                val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val selDate = try { format.parse(selectedDateString) } catch (e: Exception) { null }
                if (selDate != null) {
                    val selCal = Calendar.getInstance().apply { time = selDate }
                    val selYear = selCal.get(Calendar.YEAR)
                    val selMonth = selCal.get(Calendar.MONTH)
                    val selDay = selCal.get(Calendar.DAY_OF_MONTH)

                    allJournals.filter { journal ->
                        val jDate = try { format.parse(journal.entry.date) } catch (e: Exception) { null }
                        if (jDate != null) {
                            val jCal = Calendar.getInstance().apply { time = jDate }
                            jCal.get(Calendar.MONTH) == selMonth &&
                                    jCal.get(Calendar.DAY_OF_MONTH) == selDay &&
                                    jCal.get(Calendar.YEAR) < selYear
                        } else false
                    }
                } else emptyList()
            }

            if (onThisDayJournals.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("on_this_day_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ON THIS DAY IN HISTORY",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        val displayedMemory = onThisDayJournals.first()
                        val memoryYear = remember(displayedMemory.entry.date) {
                            try {
                                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                                val d = sdf.parse(displayedMemory.entry.date)
                                val c = Calendar.getInstance()
                                if (d != null) {
                                    c.time = d
                                    val currentYr = Calendar.getInstance().apply { time = sdf.parse(selectedDateString)!! }.get(Calendar.YEAR)
                                    "${currentYr - c.get(Calendar.YEAR)} Year(s) Ago"
                                } else "Memory Past"
                            } catch (e: Exception) { "Memory Past" }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$memoryYear (${displayedMemory.entry.date})",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = displayedMemory.entry.title.ifBlank { "Untitled Journal" },
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = displayedMemory.entry.content,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = {
                                    viewModel.selectDate(displayedMemory.entry.date)
                                    onNavigateToEditor(displayedMemory.entry.date)
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Relive", fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Render Quick Preview Dialog on long-press
    selectedPreviewJournal?.let { journal ->
        Dialog(onDismissRequest = { selectedPreviewJournal = null }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = journal.entry.date,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Mood: " + journal.entry.mood,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = journal.entry.title.ifBlank { "Untitled Journal" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = journal.entry.content.ifBlank { "No content written..." },
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )

                    if (journal.images.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            journal.images.take(3).forEach { img ->
                                AsyncImage(
                                    model = img.getResolvedFile(context),
                                    contentDescription = "Attachment Thumbnail",
                                    modifier = Modifier
                                        .size(65.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { selectedPreviewJournal = null }) {
                            Text("Close")
                        }
                        Button(
                            onClick = {
                                selectedPreviewJournal = null
                                viewModel.selectDate(journal.entry.date)
                                onNavigateToEditor(journal.entry.date)
                            }
                        ) {
                            Text("Open Editor")
                        }
                    }
                }
            }
        }
    }
}

sealed interface CalendarCell {
    object Spacer : CalendarCell
    data class Day(
        val day: Int,
        val dateString: String,
        val journal: JournalWithDetails?,
        val isToday: Boolean,
        val isStreak: Boolean
    ) : CalendarCell
}
