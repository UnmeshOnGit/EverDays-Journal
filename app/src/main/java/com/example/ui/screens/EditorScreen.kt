package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.JournalImage
import com.example.data.model.Tag
import com.example.ui.viewmodel.JournalViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    dateString: String,
    viewModel: JournalViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val editorTitle by viewModel.editorTitle.collectAsState()
    val editorContent by viewModel.editorContent.collectAsState()
    val editorMood by viewModel.editorMood.collectAsState()
    val editorTags by viewModel.editorTags.collectAsState()
    val editorPhotos by viewModel.editorPhotos.collectAsState()
    val wordCount by viewModel.editorWordCount.collectAsState()
    val isDraftSaved by viewModel.isDraftSaved.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val templates by viewModel.allTemplates.collectAsState()

    var showTemplatesSheet by remember { mutableStateOf(false) }
    var selectedTemplateForPrompt by remember { mutableStateOf<com.example.data.model.JournalTemplate?>(null) }
    var activeTemplate by remember { mutableStateOf<com.example.data.model.JournalTemplate?>(null) }
    var templateAnswers by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }

    var customTagText by remember { mutableStateOf("") }
    var showFullscreenPhoto by remember { mutableStateOf<JournalImage?>(null) }

    // Result launcher to grab multiple images from standard Android Gallery
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.attachPhotosToEditor(uris)
        }
    }

    // Standard list of moods
    val moods = listOf(
        Pair("😀", "Excellent"),
        Pair("🙂", "Good"),
        Pair("😐", "Neutral"),
        Pair("☹️", "Bad"),
        Pair("😭", "Terrible")
    )

    Scaffold(
        modifier = modifier.testTag("editor_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = dateString,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        AnimatedVisibility(
                            visible = isDraftSaved,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Journal Securely Auto-Saved",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.saveCurrentEditorContentImmediately()
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("editor_back_btn")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Done")
                    }
                },
                actions = {
                    // Undo Button
                    IconButton(
                        onClick = { viewModel.triggerUndo() },
                        modifier = Modifier.testTag("undo_btn")
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = "Undo")
                    }

                    // Redo Button
                    IconButton(
                        onClick = { viewModel.triggerRedo() },
                        modifier = Modifier.testTag("redo_btn")
                    ) {
                        Icon(Icons.Default.Redo, contentDescription = "Redo")
                    }

                    // Done/Save Check
                    IconButton(
                        onClick = {
                            viewModel.saveCurrentEditorContentImmediately()
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("save_btn")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Complete Writing")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            
            // --- MOOD PICKER INTERFACE ---
            Text(
                text = "Select Today's Energy",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                moods.forEach { (emoji, label) ->
                    val isSelected = editorMood == emoji
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            )
                            .clickable { viewModel.updateEditorMood(emoji) }
                            .padding(vertical = 8.dp)
                            .testTag("mood_option_$emoji")
                    ) {
                        Text(text = emoji, fontSize = 28.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            // --- PHOTO GALLERY ROLL ---
            Text(
                text = "Photo Memories",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("editor_photo_row"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Add photo card trigger
                item {
                    Box(
                        modifier = Modifier
                            .size(75.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { galleryLauncher.launch("image/*") }
                            .testTag("add_photo_card"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.AddPhotoAlternate, "Add Image", tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("Import", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Photopairs list
                items(editorPhotos) { img ->
                    Box(modifier = Modifier.size(75.dp)) {
                        AsyncImage(
                            model = img.getResolvedFile(context),
                            contentDescription = "Memory Capture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showFullscreenPhoto = img }
                        )

                        // Deletion button overlay
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                                .clickable { viewModel.removePhotoFromEditor(img) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Delete",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // --- TEMPLATE CHIP TRIGGER ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = { showTemplatesSheet = true },
                    label = { Text("Apply Writing Template", fontWeight = FontWeight.Bold) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "Templates",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("apply_template_chip")
                )
            }

            // --- TITLE WRITING AREA ---
            TextField(
                value = editorTitle,
                onValueChange = { viewModel.updateEditorTitle(it) },
                placeholder = { Text("Give this memory a title...", fontWeight = FontWeight.Bold) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("editor_title_input"),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            // --- CONTENT WRITING AREA ---
            if (activeTemplate != null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Control Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Template: ${activeTemplate!!.title}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { activeTemplate = null },
                            ) {
                                Text("Free-Form Edit", fontSize = 12.sp)
                            }
                            IconButton(
                                onClick = {
                                    activeTemplate = null
                                    templateAnswers = emptyMap()
                                    viewModel.updateEditorContent("")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear Template answers",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Question fields
                    val questions = activeTemplate!!.getQuestionsList()
                    questions.forEachIndexed { qIdx, question ->
                        val ans = templateAnswers[qIdx].orEmpty()
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = question,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = ans,
                                    onValueChange = { newVal ->
                                        val updated = templateAnswers.toMutableMap()
                                        updated[qIdx] = newVal
                                        templateAnswers = updated
                                        
                                        // Build formatted text dynamically
                                        val formatted = buildString {
                                            questions.forEachIndexed { index, q ->
                                                val a = updated[index].orEmpty().trim()
                                                append("❓ **$q**\n")
                                                if (a.isNotEmpty()) {
                                                    append("$a\n\n")
                                                } else {
                                                    append("*(No answer provided)*\n\n")
                                                }
                                            }
                                        }.trim()
                                        viewModel.updateEditorContent(formatted)
                                    },
                                    placeholder = { Text("Write your response here...", fontSize = 14.sp) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("template_answer_field_$qIdx"),
                                    minLines = 2,
                                    maxLines = 8
                                )
                            }
                        }
                    }
                }
            } else {
                TextField(
                    value = editorContent,
                    onValueChange = { viewModel.updateEditorContent(it) },
                    placeholder = { Text("What did you experience today? Your thoughts are private and safe.", fontSize = 15.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp)
                        .testTag("editor_content_input"),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge
                )
            }

            // Telemeters character & word count
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${editorContent.length} chars",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )

                Text(
                    text = "$wordCount words written",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Divider(modifier = Modifier.padding(vertical = 12.dp))

            // --- TAGS SYSTEM SELECTION ---
            Text(
                text = "Memory Categories (#Tags)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Horizontal scrolling of selected tags / existing tags
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                spacing = 6.dp
            ) {
                // Highlight assigned tags
                allTags.forEach { tag ->
                    val isAssigned = editorTags.any { it.name.lowercase() == tag.name.lowercase() }
                    FilterChip(
                        selected = isAssigned,
                        onClick = { viewModel.toggleTagForEditor(tag) },
                        label = { Text("#" + tag.name) }
                    )
                }
            }

            // Quick add custom tag text box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customTagText,
                    onValueChange = { customTagText = it },
                    placeholder = { Text("Add custom tag (e.g. Travel)", fontSize = 12.sp) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .testTag("custom_tag_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (customTagText.isNotBlank()) {
                            viewModel.addCustomTagToEditor(customTagText)
                            customTagText = ""
                        }
                    },
                    modifier = Modifier.testTag("add_tag_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add tag")
                }
            }
        }
    }

    // Full-screen image viewer on thumbnail tapping with zoom
    showFullscreenPhoto?.let { photo ->
        var scale by remember { mutableFloatStateOf(1f) }
        val state = rememberTransformableState { zoomChange, _, _ ->
            scale *= zoomChange
        }

        Dialog(
            onDismissRequest = { showFullscreenPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = photo.getResolvedFile(context),
                    contentDescription = "Zoomable Capture Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale.coerceIn(0.5f, 5f),
                            scaleY = scale.coerceIn(0.5f, 5f)
                        )
                        .transformable(state = state)
                )

                // Top Close buttons
                IconButton(
                    onClick = { showFullscreenPhoto = null },
                    modifier = Modifier
                        .padding(top = 40.dp, start = 16.dp)
                        .align(Alignment.TopStart)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(Icons.Default.ArrowBack, "Close", tint = Color.White)
                }
            }
        }
    }

    // Modal: Choose Writing Template
    if (showTemplatesSheet) {
        Dialog(onDismissRequest = { showTemplatesSheet = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Choose Template",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { showTemplatesSheet = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (templates.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No templates found. Go to Settings to configure templates!",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 280.dp)
                        ) {
                            items(templates) { template ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showTemplatesSheet = false
                                            if (editorContent.isBlank()) {
                                                activeTemplate = template
                                                templateAnswers = emptyMap()
                                                val questions = template.getQuestionsList()
                                                val formatted = buildString {
                                                    questions.forEach { q ->
                                                        append("❓ **$q**\n")
                                                        append("*(No answer provided)*\n\n")
                                                    }
                                                }.trim()
                                                viewModel.updateEditorContent(formatted)
                                            } else {
                                                selectedTemplateForPrompt = template
                                            }
                                        }
                                        .testTag("editor_apply_template_${template.id}"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = template.title,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = template.getQuestionsList().joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTemplatesSheet = false }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
    }

    // Overwrite vs Append Dialog Picker
    if (selectedTemplateForPrompt != null) {
        val template = selectedTemplateForPrompt!!
        AlertDialog(
            onDismissRequest = { selectedTemplateForPrompt = null },
            title = { Text("Apply Writing Template", fontWeight = FontWeight.Bold) },
            text = { Text("Do you want to discard your current entry and replace it with the '${template.title}' template, or append its questions to the bottom?") },
            confirmButton = {
                Button(
                    onClick = {
                        activeTemplate = template
                        templateAnswers = emptyMap()
                        val questions = template.getQuestionsList()
                        val formatted = buildString {
                            questions.forEach { q ->
                                append("❓ **$q**\n")
                                append("*(No answer provided)*\n\n")
                            }
                        }.trim()
                        viewModel.updateEditorContent(formatted)
                        selectedTemplateForPrompt = null
                    },
                    modifier = Modifier.testTag("overwrite_with_template_btn")
                ) {
                    Text("Overwrite")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        activeTemplate = null
                        val questions = template.getQuestionsList()
                        val appendedText = buildString {
                            questions.forEach { q ->
                                append("\n\n❓ **$q**\n*(Write response here)*\n")
                            }
                        }
                        viewModel.updateEditorContent(editorContent + appendedText)
                        selectedTemplateForPrompt = null
                    },
                    modifier = Modifier.testTag("append_template_btn")
                ) {
                    Text("Append")
                }
            }
        )
    }
}

// FlowRow layout helper directly written for clean layouts
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    spacing: androidx.compose.ui.unit.Dp = 8.dp,
    content: @Composable () -> Unit
) {
    androidx.compose.ui.layout.Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints) }
        val layoutWidth = constraints.maxWidth
        
        var yPosition = 0
        var xPosition = 0
        var rowHeight = 0
        
        val recordPositions = mutableListOf<Triple<androidx.compose.ui.layout.Placeable, Int, Int>>()
        
        placeables.forEach { placeable ->
            if (xPosition + placeable.width > layoutWidth) {
                xPosition = 0
                yPosition += rowHeight + spacing.roundToPx()
                rowHeight = 0
            }
            recordPositions.add(Triple(placeable, xPosition, yPosition))
            rowHeight = maxOf(rowHeight, placeable.height)
            xPosition += placeable.width + spacing.roundToPx()
        }
        
        layout(layoutWidth, yPosition + rowHeight) {
            recordPositions.forEach { (placeable, x, y) ->
                placeable.placeRelative(x, y)
            }
        }
    }
}
