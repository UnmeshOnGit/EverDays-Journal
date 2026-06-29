package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.JournalWithDetails
import com.example.ui.viewmodel.JournalViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.Date

enum class DateFilterType {
    ALL_TIME,
    PAST_7_DAYS,
    PAST_30_DAYS,
    CUSTOM
}

private fun showDatePicker(
    context: android.content.Context,
    initialDate: String?,
    onDateSelected: (String) -> Unit
) {
    val cal = Calendar.getInstance()
    if (!initialDate.isNullOrEmpty()) {
        try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = sdf.parse(initialDate)
            if (parsed != null) {
                cal.time = parsed
            }
        } catch (e: Exception) {}
    }
    android.app.DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val selectedCal = Calendar.getInstance()
            selectedCal.set(Calendar.YEAR, year)
            selectedCal.set(Calendar.MONTH, month)
            selectedCal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            onDateSelected(sdf.format(selectedCal.time))
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    viewModel: JournalViewModel,
    onNavigateToEditor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val journals by viewModel.allJournals.collectAsState()
    var isNewestFirst by remember { mutableStateOf(true) }
    var expandedJournalId by remember { mutableStateOf<Long?>(null) }

    // Filter states
    var selectedFilterType by remember { mutableStateOf(DateFilterType.ALL_TIME) }
    var customStartDate by remember { mutableStateOf("") }
    var customEndDate by remember { mutableStateOf("") }

    // Sort journals depending on users preferences
    val sortedJournals = remember(journals, isNewestFirst) {
        if (isNewestFirst) {
            journals.sortedByDescending { it.entry.date }
        } else {
            journals.sortedBy { it.entry.date }
        }
    }

    // Filter journals depending on the selected date filter range
    val filteredJournals = remember(sortedJournals, selectedFilterType, customStartDate, customEndDate) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        
        sortedJournals.filter { journal ->
            val entryDateStr = journal.entry.date
            try {
                val entryDate = sdf.parse(entryDateStr) ?: return@filter false
                val entryMs = entryDate.time

                when (selectedFilterType) {
                    DateFilterType.ALL_TIME -> true
                    DateFilterType.PAST_7_DAYS -> {
                        val limit = Calendar.getInstance()
                        limit.add(Calendar.DAY_OF_YEAR, -7)
                        limit.set(Calendar.HOUR_OF_DAY, 0)
                        limit.set(Calendar.MINUTE, 0)
                        limit.set(Calendar.SECOND, 0)
                        limit.set(Calendar.MILLISECOND, 0)
                        entryMs >= limit.timeInMillis
                    }
                    DateFilterType.PAST_30_DAYS -> {
                        val limit = Calendar.getInstance()
                        limit.add(Calendar.DAY_OF_YEAR, -30)
                        limit.set(Calendar.HOUR_OF_DAY, 0)
                        limit.set(Calendar.MINUTE, 0)
                        limit.set(Calendar.SECOND, 0)
                        limit.set(Calendar.MILLISECOND, 0)
                        entryMs >= limit.timeInMillis
                    }
                    DateFilterType.CUSTOM -> {
                        var match = true
                        if (customStartDate.isNotEmpty()) {
                            val start = sdf.parse(customStartDate)
                            if (start != null) {
                                match = match && (entryMs >= start.time)
                            }
                        }
                        if (customEndDate.isNotEmpty()) {
                            val end = sdf.parse(customEndDate)
                            if (end != null) {
                                val endCal = Calendar.getInstance()
                                endCal.time = end
                                endCal.set(Calendar.HOUR_OF_DAY, 23)
                                endCal.set(Calendar.MINUTE, 59)
                                endCal.set(Calendar.SECOND, 59)
                                match = match && (entryMs <= endCal.timeInMillis)
                            }
                        }
                        match
                    }
                }
            } catch (e: Exception) {
                true
            }
        }
    }

    Scaffold(
        modifier = modifier.testTag("timeline_screen"),
        topBar = {
            TopAppBar(
                title = { Text("My Timeline Memory Journal", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(
                        onClick = { isNewestFirst = !isNewestFirst },
                        modifier = Modifier.testTag("timeline_sort_btn")
                    ) {
                        Icon(
                            imageVector = if (isNewestFirst) Icons.Default.SortByAlpha else Icons.Default.SwapVert,
                            contentDescription = if (isNewestFirst) "Sort Oldest First" else "Sort Newest First",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (journals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoStories,
                        contentDescription = "Empty Book",
                        tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Your digital memory book is empty",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap on 'Calendar' and choose a date to record your very first daily entry!",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Horizontal scrollable Row of Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedFilterType == DateFilterType.ALL_TIME,
                        onClick = { selectedFilterType = DateFilterType.ALL_TIME },
                        label = { Text("All Time") },
                        leadingIcon = if (selectedFilterType == DateFilterType.ALL_TIME) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("filter_chip_all")
                    )

                    FilterChip(
                        selected = selectedFilterType == DateFilterType.PAST_7_DAYS,
                        onClick = { selectedFilterType = DateFilterType.PAST_7_DAYS },
                        label = { Text("Past 7 Days") },
                        leadingIcon = if (selectedFilterType == DateFilterType.PAST_7_DAYS) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("filter_chip_7")
                    )

                    FilterChip(
                        selected = selectedFilterType == DateFilterType.PAST_30_DAYS,
                        onClick = { selectedFilterType = DateFilterType.PAST_30_DAYS },
                        label = { Text("Past 30 Days") },
                        leadingIcon = if (selectedFilterType == DateFilterType.PAST_30_DAYS) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("filter_chip_30")
                    )

                    FilterChip(
                        selected = selectedFilterType == DateFilterType.CUSTOM,
                        onClick = { selectedFilterType = DateFilterType.CUSTOM },
                        label = { Text("Custom Range") },
                        leadingIcon = if (selectedFilterType == DateFilterType.CUSTOM) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("filter_chip_custom")
                    )
                }

                // Custom date range input fields
                if (selectedFilterType == DateFilterType.CUSTOM) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                showDatePicker(context, customStartDate) { date ->
                                    customStartDate = date
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("custom_start_date_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (customStartDate.isEmpty()) "Start Date" else customStartDate,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Text("to", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)

                        OutlinedButton(
                            onClick = {
                                showDatePicker(context, customEndDate) { date ->
                                    customEndDate = date
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("custom_end_date_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (customEndDate.isEmpty()) "End Date" else customEndDate,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (customStartDate.isNotEmpty() || customEndDate.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    customStartDate = ""
                                    customEndDate = ""
                                },
                                modifier = Modifier.testTag("clear_custom_range_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear Range",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (filteredJournals.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = "Empty Filter Match",
                                tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No journals match selection",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Try adjusting your filters or record entries of your choosing!",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("timeline_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredJournals, key = { it.entry.id }) { journal ->
                    val isExpanded = expandedJournalId == journal.entry.id

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedJournalId = if (isExpanded) null else journal.entry.id
                            }
                            .testTag("timeline_card_${journal.entry.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Header Row: Date & Mood Emoji
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = journal.entry.date,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (journal.entry.title.isNotBlank()) {
                                        Text(
                                            text = journal.entry.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier.size(45.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = journal.entry.mood.ifBlank { "😐" },
                                        style = MaterialTheme.typography.headlineMedium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Metadata row: Word count & Images Attached
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Article,
                                        contentDescription = "Words",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${journal.entry.wordCount} words",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                if (journal.images.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.PhotoLibrary,
                                            contentDescription = "Photos Count",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${journal.images.size} ${if (journal.images.size == 1) "photo" else "photos"}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            // Tags chips row
                            if (journal.tags.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    journal.tags.take(4).forEach { tag ->
                                        SuggestionChip(
                                            onClick = {},
                                            label = { Text("#${tag.name}", fontSize = 11.sp) },
                                            modifier = Modifier.height(24.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Expandable content or single-line teaser
                            AnimatedContent(
                                targetState = isExpanded,
                                transitionSpec = {
                                    fadeIn() togetherWith fadeOut()
                                },
                                label = "CardExpansion"
                            ) { targetExpanded ->
                                if (targetExpanded) {
                                    Column {
                                        Text(
                                            text = journal.entry.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )

                                        if (journal.images.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                journal.images.forEach { img ->
                                                    AsyncImage(
                                                        model = img.getResolvedFile(context),
                                                        contentDescription = "Entry Imagery",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(80.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.exportSingleEntryToPdf(journal) { file ->
                                                        if (file != null && file.exists()) {
                                                            Toast.makeText(context, "Saved to Downloads/LifeJournalPDFs folder!", Toast.LENGTH_LONG).show()
                                                        } else {
                                                            Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.testTag("export_pdf_button_${journal.entry.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PictureAsPdf,
                                                    contentDescription = "Export PDF",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("PDF")
                                            }

                                            Button(
                                                onClick = {
                                                    viewModel.selectDate(journal.entry.date)
                                                    onNavigateToEditor(journal.entry.date)
                                                }
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Edit Journal")
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = journal.entry.content.ifBlank { "No content written yet." },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
}
