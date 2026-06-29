package com.example.ui.screens

import android.app.TimePickerDialog
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Settings
import com.example.ui.viewmodel.JournalViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: JournalViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val journals by viewModel.allJournals.collectAsState()
    val templates by viewModel.allTemplates.collectAsState()

    val backupProgressVisible by viewModel.backupProgressDialogVisible.collectAsState()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsState()

    var showThemeDialog by remember { mutableStateOf(false) }
    var showRestorePicker by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showTemplateEditorDialog by remember { mutableStateOf(false) }
    var templateToEdit by remember { mutableStateOf<com.example.data.model.JournalTemplate?>(null) }
    var backupsList by remember { mutableStateOf<List<File>>(emptyList()) }

    val formattedTime = remember(settings.reminderHour, settings.reminderMinute) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.reminderHour)
            set(Calendar.MINUTE, settings.reminderMinute)
        }
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
    }

    // Refresh local backups list
    val refreshBackups = {
        backupsList = com.example.data.service.BackupService.getAvailableJsonBackups(context)
    }

    // Load available local configuration backups on entry
    LaunchedEffect(Unit) {
        refreshBackups()
    }

    Scaffold(
        modifier = modifier.testTag("settings_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Application Settings", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // --- SECTION 1: APPEARANCE ---
                item {
                    Text(
                        text = "APPEARANCE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )
                    
                    ListItem(
                        headlineContent = { Text("Visual Color Theme", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("Selected: " + settings.theme.replaceFirstChar { it.uppercase() }) },
                        leadingContent = { Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showThemeDialog = true }
                            .testTag("settings_theme_item")
                    )
                }

                // --- SECTION: JOURNALING TEMPLATES ---
                item {
                    Text(
                        text = "JOURNALING TEMPLATES",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )

                    ListItem(
                        headlineContent = { Text("Diary Writing Templates", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("Manage, customize, and build Q&A templates of your choice to speed up and structure daily entries.") },
                        leadingContent = { Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showTemplatesDialog = true }
                            .testTag("settings_templates_item")
                    )
                }

                // --- SECTION 3: NOTIFICATIONS ---
                item {
                    Text(
                        text = "DAILY JOURNAL REMINDERS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )

                    // Enable reminders toggle
                    ListItem(
                        headlineContent = { Text("Daily Writing Reminder", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("App alerts you to self-reflect daily") },
                        leadingContent = { Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = {
                            Switch(
                                checked = settings.notificationEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateNotificationsEnabled(enabled, settings.reminderHour, settings.reminderMinute)
                                    if (enabled) {
                                        Toast.makeText(context, "Reminders registered at $formattedTime!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("reminder_switch")
                            )
                        }
                    )

                    // Time Picker Trigger
                    if (settings.notificationEnabled) {
                        ListItem(
                            headlineContent = { Text("Daily Reminder Time", fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text("Configured check-in: $formattedTime") },
                            leadingContent = { Icon(Icons.Default.AccessTime, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    TimePickerDialog(
                                        context,
                                        { _, selectedHour, selectedMinute ->
                                            viewModel.updateNotificationsEnabled(true, selectedHour, selectedMinute)
                                        },
                                        settings.reminderHour,
                                        settings.reminderMinute,
                                        false
                                    ).show()
                                }
                                .testTag("time_picker_item")
                        )
                    }
                }

                // --- SECTION 3: LOCAL STORAGE JSON BACKUP ---
                item {
                    Text(
                        text = "LOCAL STORAGE JSON BACKUP",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )

                    // 1. Export JSON local backup
                    ListItem(
                        headlineContent = { Text("Export JSON Backup File", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("Save settings, tags, entries, and embedded photos into a clean offline Jpeg+Json backup in your public Downloads folder.") },
                        leadingContent = { 
                            Icon(
                                imageVector = Icons.Default.SaveAlt, 
                                contentDescription = null, 
                                tint = MaterialTheme.colorScheme.primary
                            ) 
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.triggerLocalBackup { fileName ->
                                    Toast.makeText(context, "Backup JSON saved successfully: $fileName", Toast.LENGTH_LONG).show()
                                    refreshBackups()
                                }
                            }
                            .testTag("export_json_backup_item")
                    )

                    // 2. Restore JSON local backup
                    ListItem(
                        headlineContent = { Text("Restore JSON Backup File", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("Reconstruct settings database and reload photos using a previously exported local JSON file.") },
                        leadingContent = { 
                            Icon(
                                imageVector = Icons.Default.SettingsBackupRestore, 
                                contentDescription = null, 
                                tint = MaterialTheme.colorScheme.primary
                            ) 
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                refreshBackups()
                                showRestorePicker = true
                            }
                            .testTag("restore_json_backup_item")
                    )
                }

                // --- SECTION 4: PDF DOCUMENT EXPORTS ---
                item {
                    Text(
                        text = "PDF DOCUMENT EXPORTS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )

                    // Export all to PDF
                    ListItem(
                        headlineContent = { Text("Export All Journals to PDF", fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("Compile and export all your journal entries (with images) into a beautifully formatted multi-page PDF document saved in your Downloads folder.") },
                        leadingContent = { 
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf, 
                                contentDescription = null, 
                                tint = MaterialTheme.colorScheme.primary
                            ) 
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (journals.isEmpty()) {
                                    Toast.makeText(context, "No journals found to export!", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.exportJournalsRangeToPdf(journals, "Life_Journal_Full") { file ->
                                        if (file != null && file.exists()) {
                                            Toast.makeText(context, "Saved successfully to Downloads/LifeJournalPDFs!", Toast.LENGTH_LONG).show()
                                        } else {
                                            Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                            .testTag("export_all_pdf_item")
                    )
                }
            }
        }
    }

    // Modal: Theme select list dialogue
    if (showThemeDialog) {
        Dialog(onDismissRequest = { showThemeDialog = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Select Application Theme", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))

                    val themesList = listOf("light" to "Cozy Cozy Cream Warm", "dark" to "Modern Midnight Dark", "system" to "Follow System Settings")
                    themesList.forEach { (option, description) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateTheme(option)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.theme == option,
                                onClick = {
                                    viewModel.updateTheme(option)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(option.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.SemiBold)
                                Text(description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { showThemeDialog = false }, modifier = Modifier.align(Alignment.End)) {
                        Text("Cancel")
                    }
                }
            }
        }
    }

    // Dialog: Local JSON Restore File list picker
    if (showRestorePicker) {
        Dialog(onDismissRequest = { showRestorePicker = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Choose JSON Backup to Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))

                    if (backupsList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.FolderOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No backup JSON files found in Downloads folder.",
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                        ) {
                            items(backupsList) { f ->
                                val dateF = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(f.lastModified()))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showRestorePicker = false
                                            viewModel.triggerBackupRestoration(f) { success ->
                                                if (success) {
                                                    Toast.makeText(context, "All journals and media restored successfully!", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "Restoration of JSON backup failed.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                        .padding(vertical = 10.dp)
                                ) {
                                    Text(f.name, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("Created on: $dateF  |  Size: ${f.length() / 1024} KB", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                }
                                Divider()
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showRestorePicker = false }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
    }

    // Modal: Shared backups progress and operations dialogue
    if (backupProgressVisible && backupStatusMessage != null) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = backupStatusMessage ?: "Please wait...",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }

    // Modal: List all templates and offer addition/deletion
    if (showTemplatesDialog) {
        Dialog(
            onDismissRequest = { showTemplatesDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Journaling Templates",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showTemplatesDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            templateToEdit = null
                            showTemplatesDialog = false
                            showTemplateEditorDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_template_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Custom Template")
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (templates.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No templates created yet.",
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(templates) { template ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("template_card_${template.id}"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                    onClick = {
                                        templateToEdit = template
                                        showTemplatesDialog = false
                                        showTemplateEditorDialog = true
                                    }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = template.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            IconButton(
                                                onClick = { viewModel.deleteTemplate(template) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete Template",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = template.content,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 3,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    // Modal: Template Editor
    if (showTemplateEditorDialog) {
        var titleInput by remember { mutableStateOf(templateToEdit?.title ?: "") }
        var questionsList by remember {
            mutableStateOf(
                templateToEdit?.getQuestionsList() ?: listOf("")
            )
        }

        Dialog(
            onDismissRequest = {
                showTemplateEditorDialog = false
                showTemplatesDialog = true
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (templateToEdit == null) "New Custom Template" else "Edit Template",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = {
                            showTemplateEditorDialog = false
                            showTemplatesDialog = true
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Template Title",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            placeholder = { Text("E.g. Work Reflection, Weekly Gratitude") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("template_title_input"),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Questions List",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        questionsList.forEachIndexed { index, question ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = question,
                                    onValueChange = { newValue ->
                                        val newList = questionsList.toMutableList()
                                        newList[index] = newValue
                                        questionsList = newList
                                    },
                                    placeholder = { Text("Question ${index + 1} (e.g. What is one win today?)") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("template_question_input_$index"),
                                    singleLine = true
                                )

                                if (questionsList.size > 1) {
                                    IconButton(
                                        onClick = {
                                            val newList = questionsList.toMutableList()
                                            newList.removeAt(index)
                                            questionsList = newList
                                        },
                                        modifier = Modifier.testTag("delete_question_btn_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Remove Question",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                questionsList = questionsList + ""
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .testTag("add_question_btn"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Question")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            showTemplateEditorDialog = false
                            showTemplatesDialog = true
                        }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val filteredQuestions = questionsList.map { it.trim() }.filter { it.isNotEmpty() }
                                if (titleInput.isBlank() || filteredQuestions.isEmpty()) {
                                    Toast.makeText(context, "Please enter a title and add at least one question.", Toast.LENGTH_SHORT).show()
                                } else {
                                    val finalTemplate = templateToEdit?.copy(
                                        title = titleInput,
                                        content = org.json.JSONArray().apply {
                                            filteredQuestions.forEach { put(it) }
                                        }.toString()
                                    ) ?: com.example.data.model.JournalTemplate.createWithQuestions(
                                        title = titleInput,
                                        questions = filteredQuestions
                                    )
                                    if (templateToEdit == null) {
                                        viewModel.saveTemplate(finalTemplate)
                                        Toast.makeText(context, "Template created successfully!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.updateTemplate(finalTemplate)
                                        Toast.makeText(context, "Template updated successfully!", Toast.LENGTH_SHORT).show()
                                    }
                                    showTemplateEditorDialog = false
                                    showTemplatesDialog = true
                                }
                            },
                            modifier = Modifier.testTag("save_template_btn")
                        ) {
                            Text("Save Template")
                        }
                    }
                }
            }
        }
    }
}
