package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.JournalDatabase
import com.example.data.model.*
import com.example.data.repository.JournalRepository
import com.example.data.repository.StreakInfo
import com.example.data.service.BackupService
import com.example.data.service.PdfExportService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class JournalViewModel(
    private val application: Application,
    private val repository: JournalRepository
) : AndroidViewModel(application) {

    private val TAG = "JournalViewModel"

    // --- State: Calendar Selected Date ---
    private val _selectedDateString = MutableStateFlow(getTodayDateString())
    val selectedDateString: StateFlow<String> = _selectedDateString.asStateFlow()

    // --- State: Full Journals List ---
    val allJournals: StateFlow<List<JournalWithDetails>> = repository.allEntriesWithDetails
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- State: Active Settings ---
    val settings: StateFlow<Settings> = repository.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    // --- State: All Existing Tags ---
    val allTags: StateFlow<List<Tag>> = repository.allTags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- State: All Existing Templates ---
    val allTemplates: StateFlow<List<JournalTemplate>> = repository.allTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- State: Streak Stats & Highlights ---
    private val _streakInfo = MutableStateFlow(StreakInfo(0, 0, emptySet()))
    val streakInfo: StateFlow<StreakInfo> = _streakInfo.asStateFlow()

    // --- State: Current Editor State ---
    private val _editorTitle = MutableStateFlow("")
    val editorTitle: StateFlow<String> = _editorTitle.asStateFlow()

    private val _editorContent = MutableStateFlow("")
    val editorContent: StateFlow<String> = _editorContent.asStateFlow()

    private val _editorMood = MutableStateFlow("😐") // Default to Neutral
    val editorMood: StateFlow<String> = _editorMood.asStateFlow()

    private val _editorTags = MutableStateFlow<List<Tag>>(emptyList())
    val editorTags: StateFlow<List<Tag>> = _editorTags.asStateFlow()

    private val _editorPhotos = MutableStateFlow<List<JournalImage>>(emptyList())
    val editorPhotos: StateFlow<List<JournalImage>> = _editorPhotos.asStateFlow()

    private val _editorWordCount = MutableStateFlow(0)
    val editorWordCount: StateFlow<Int> = _editorWordCount.asStateFlow()

    private val _isDraftSaved = MutableStateFlow(false)
    val isDraftSaved: StateFlow<Boolean> = _isDraftSaved.asStateFlow()

    // Undo / Redo buffers for Editor contents
    private val undoStack = Stack<String>()
    private val redoStack = Stack<String>()
    private var isUndoActionInProgress = false

    // --- State: Global Search Queries ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchSelectedMood = MutableStateFlow<String?>(null)
    val searchSelectedMood: StateFlow<String?> = _searchSelectedMood.asStateFlow()

    private val _searchSelectedTag = MutableStateFlow<Tag?>(null)
    val searchSelectedTag: StateFlow<Tag?> = _searchSelectedTag.asStateFlow()

    // --- State: Backup & Restoration States ---
    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    private val _backupProgressDialogVisible = MutableStateFlow(false)
    val backupProgressDialogVisible: StateFlow<Boolean> = _backupProgressDialogVisible.asStateFlow()

    private var autoSaveJob: Job? = null

    init {
        // Compute streaks reactively from list of entries
        viewModelScope.launch {
            allJournals.collect { journalList ->
                val streaks = repository.calculateStreaks(journalList.map { it.entry })
                _streakInfo.value = streaks
            }
        }
    }

    // --- Actions: Calendar Selection ---
    fun selectDate(dateString: String) {
        _selectedDateString.value = dateString
        loadJournalForEditor(dateString)
    }

    private fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    // --- Actions: Editor Functions ---
    fun loadJournalForEditor(dateString: String) {
        // Cancel any pending auto save jobs
        autoSaveJob?.cancel()
        
        viewModelScope.launch {
            undoStack.clear()
            redoStack.clear()
            
            val details = repository.getEntryByDate(dateString)
            if (details != null) {
                _editorTitle.value = details.entry.title
                _editorContent.value = details.entry.content
                _editorMood.value = details.entry.mood
                _editorTags.value = details.tags
                _editorPhotos.value = details.images
                _editorWordCount.value = details.entry.wordCount
            } else {
                // Initialize default empty editor for a brand new day
                _editorTitle.value = ""
                _editorContent.value = ""
                _editorMood.value = "😐"
                _editorTags.value = emptyList()
                _editorPhotos.value = emptyList()
                _editorWordCount.value = 0
            }
            _isDraftSaved.value = false
            startAutoSaveTimer()
        }
    }

    fun updateEditorTitle(title: String) {
        _editorTitle.value = title
        triggerContentChange()
    }

    fun updateEditorContent(content: String) {
        if (!isUndoActionInProgress) {
            // Push previous state onto undo stack if it isn't identical
            if (undoStack.isEmpty() || undoStack.peek() != _editorContent.value) {
                undoStack.push(_editorContent.value)
                redoStack.clear() // Clear redo queue when new typing occurs
            }
        }
        _editorContent.value = content
        _editorWordCount.value = calculateWordCount(content)
        triggerContentChange()
    }

    fun triggerUndo() {
        if (undoStack.isNotEmpty()) {
            isUndoActionInProgress = true
            redoStack.push(_editorContent.value)
            val prevText = undoStack.pop()
            _editorContent.value = prevText
            _editorWordCount.value = calculateWordCount(prevText)
            isUndoActionInProgress = false
        }
    }

    fun triggerRedo() {
        if (redoStack.isNotEmpty()) {
            isUndoActionInProgress = true
            undoStack.push(_editorContent.value)
            val nextText = redoStack.pop()
            _editorContent.value = nextText
            _editorWordCount.value = calculateWordCount(nextText)
            isUndoActionInProgress = false
        }
    }

    fun updateEditorMood(mood: String) {
        _editorMood.value = mood
        saveCurrentEditorContentImmediately()
    }

    fun toggleTagForEditor(tag: Tag) {
        val current = _editorTags.value.toMutableList()
        val index = current.indexOfFirst { it.name.lowercase() == tag.name.lowercase() }
        if (index >= 0) {
            current.removeAt(index)
        } else {
            current.add(tag)
        }
        _editorTags.value = current
        saveCurrentEditorContentImmediately()
    }

    fun addCustomTagToEditor(tagName: String) {
        val trimmed = tagName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val tag = repository.getOrCreateTag(trimmed)
            val current = _editorTags.value.toMutableList()
            if (!current.any { it.name.lowercase() == tag.name.lowercase() }) {
                current.add(tag)
                _editorTags.value = current
                saveCurrentEditorContentImmediately()
            }
        }
    }

    // --- Photo Attachment Storage Process ---
    fun attachPhotosToEditor(uris: List<Uri>) {
        viewModelScope.launch {
            val newlyCreatedPhotos = mutableListOf<JournalImage>()
            uris.forEach { uri ->
                val localFile = saveImageFileToInternalStorage(uri)
                if (localFile != null && localFile.exists()) {
                    newlyCreatedPhotos.add(
                        JournalImage(
                            id = 0L,
                            journalId = 0L, // will link upon database save
                            imagePath = localFile.absolutePath,
                            thumbnailPath = localFile.absolutePath // Keep paths consistent
                        )
                    )
                }
            }
            if (newlyCreatedPhotos.isNotEmpty()) {
                val current = _editorPhotos.value.toMutableList()
                current.addAll(newlyCreatedPhotos)
                _editorPhotos.value = current
                saveCurrentEditorContentImmediately()
            }
        }
    }

    fun removePhotoFromEditor(photo: JournalImage) {
        viewModelScope.launch {
            if (photo.id > 0L) {
                repository.deleteImage(photo.id)
            }
            // delete the physical file safely
            try {
                val file = File(photo.imagePath)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed file deletion: ${e.message}")
            }

            val current = _editorPhotos.value.toMutableList()
            current.remove(photo)
            _editorPhotos.value = current
            saveCurrentEditorContentImmediately()
        }
    }

    private suspend fun saveImageFileToInternalStorage(uri: Uri): File? = withContext(Dispatchers.IO) {
        try {
            val imagesFolder = File(application.filesDir, "journal_photos")
            if (!imagesFolder.exists()) {
                imagesFolder.mkdirs()
            }

            // Uniquely name imported photo
            val file = File(imagesFolder, "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
            application.contentResolver.openInputStream(uri)?.use { inputStream ->
                // Compress & thumbnail generation
                val rawBitmap = BitmapFactory.decodeStream(inputStream) ?: return@withContext null
                
                // Downscale photo if it is over 1200px width/height for fast loading & scaling
                val maxDim = 1200
                val scaledBitmap = if (rawBitmap.width > maxDim || rawBitmap.height > maxDim) {
                    val ratio = rawBitmap.width.toFloat() / rawBitmap.height.toFloat()
                    val (newW, newH) = if (rawBitmap.width > rawBitmap.height) {
                        Pair(maxDim, (maxDim / ratio).toInt())
                    } else {
                        Pair((maxDim * ratio).toInt(), maxDim)
                    }
                    val scaled = Bitmap.createScaledBitmap(rawBitmap, newW, newH, true)
                    if (scaled != rawBitmap) {
                        rawBitmap.recycle()
                    }
                    scaled
                } else {
                    rawBitmap
                }

                FileOutputStream(file).use { fos ->
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                }
                return@withContext file
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error writing photo locally: ${e.message}", e)
        }
        return@withContext null
    }

    private fun triggerContentChange() {
        _isDraftSaved.value = false
        startAutoSaveTimer()
    }

    private fun startAutoSaveTimer() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(3500) // Debounce and auto-save every 3.5 seconds of writing inactivity
            saveCurrentEditorContentImmediately()
        }
    }

    fun saveCurrentEditorContentImmediately() {
        // Avoid saving completely blank layouts to avoid noise
        if (_editorTitle.value.isBlank() && _editorContent.value.isBlank() && _editorPhotos.value.isEmpty()) {
            return
        }

        viewModelScope.launch {
            val existingEntry = repository.getEntryByDate(_selectedDateString.value)
            val entryToSave = JournalEntry(
                id = existingEntry?.entry?.id ?: 0L,
                date = _selectedDateString.value,
                title = _editorTitle.value,
                content = _editorContent.value,
                mood = _editorMood.value,
                wordCount = calculateWordCount(_editorContent.value),
                createdAt = existingEntry?.entry?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            val entryId = repository.saveJournalWithDetails(
                entry = entryToSave,
                selectedTags = _editorTags.value,
                imagesToInsert = _editorPhotos.value
            )

            // Reload files with correct IDs
            val reloadedDetails = repository.getEntryById(entryId)
            if (reloadedDetails != null) {
                _editorPhotos.value = reloadedDetails.images
            }

            _isDraftSaved.value = true
        }
    }

    private fun calculateWordCount(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split("\\s+".toRegex()).size
    }

    // --- Search Triggers ---
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSearchMood(mood: String?) {
        _searchSelectedMood.value = mood
    }

    fun updateSearchTag(tag: Tag?) {
        _searchSelectedTag.value = tag
    }

    // Derived search results flow using StateFlow combinations
    val searchResults: StateFlow<List<JournalWithDetails>> = combine(
        allJournals,
        _searchQuery,
        _searchSelectedMood,
        _searchSelectedTag
    ) { list, query, mood, selectedTag ->
        list.filter { journal ->
            val matchQuery = if (query.isBlank()) {
                true
            } else {
                journal.entry.title.contains(query, ignoreCase = true) ||
                        journal.entry.content.contains(query, ignoreCase = true) ||
                        journal.entry.date.contains(query)
            }
            val matchMood = if (mood == null) true else journal.entry.mood == mood
            val matchTag = if (selectedTag == null) {
                true
            } else {
                journal.tags.any { it.name.lowercase() == selectedTag.name.lowercase() }
            }
            matchQuery && matchMood && matchTag
        }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Theme Config ---
    fun updateTheme(themeStr: String) {
        viewModelScope.launch {
            val s = settings.value.copy(theme = themeStr)
            repository.saveSettings(s)
        }
    }

    // --- Notifications Setting ---
    fun updateNotificationsEnabled(enabled: Boolean, hour: Int = 20, minute: Int = 0) {
        viewModelScope.launch {
            val s = settings.value.copy(
                notificationEnabled = enabled,
                reminderHour = hour,
                reminderMinute = minute
            )
            repository.saveSettings(s)
        }
    }

    // --- Template Ops ---
    fun saveTemplate(template: JournalTemplate) {
        viewModelScope.launch {
            repository.saveTemplate(template)
        }
    }

    fun updateTemplate(template: JournalTemplate) {
        viewModelScope.launch {
            repository.updateTemplate(template)
        }
    }

    fun deleteTemplate(template: JournalTemplate) {
        viewModelScope.launch {
            repository.deleteTemplate(template)
        }
    }

    // --- Backup & Restore execution ---
    fun triggerLocalBackup(onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _backupProgressDialogVisible.value = true
            _backupStatusMessage.value = "Preparing journaling elements..."
            delay(500)

            val database = JournalDatabase.getDatabase(application)
            _backupStatusMessage.value = "Serializing database records & encoding photos..."
            delay(500)

            val backupFile = BackupService.exportJsonBackup(application, database)

            if (backupFile != null && backupFile.exists()) {
                _backupStatusMessage.value = "Backup JSON successfully exported!"
                delay(1200)
                _backupProgressDialogVisible.value = false
                onSuccess(backupFile.name)
            } else {
                _backupStatusMessage.value = "Error generating JSON backups file."
                delay(2000)
                _backupProgressDialogVisible.value = false
            }
        }
    }

    fun triggerBackupRestoration(file: File, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _backupProgressDialogVisible.value = true
            _backupStatusMessage.value = "Reading and validating backup file..."
            delay(800)

            val database = JournalDatabase.getDatabase(application)
            _backupStatusMessage.value = "Importing records and reconstructing photos..."
            delay(800)

            val success = BackupService.importJsonBackup(application, database, file)

            if (success) {
                _backupStatusMessage.value = "Restoration complete! Syncing settings..."
                delay(1000)
                // Reload settings & records reactively
                val restoredSettings = repository.getSettingsDirect()
                updateTheme(restoredSettings.theme)
                _backupProgressDialogVisible.value = false
                onComplete(true)
            } else {
                _backupStatusMessage.value = "Backup import failed."
                delay(2000)
                _backupProgressDialogVisible.value = false
                onComplete(false)
            }
        }
    }

    // --- Native PDF Exports triggers ---
    fun exportSingleEntryToPdf(entryWithDetails: JournalWithDetails, onComplete: (File?) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val formattedName = "Entry_" + entryWithDetails.entry.date
                PdfExportService.exportJournalsToPdf(
                    context = application,
                    journals = listOf(entryWithDetails),
                    exportName = formattedName
                )
            }
            onComplete(file)
        }
    }

    fun exportJournalsRangeToPdf(journalsList: List<JournalWithDetails>, rangeName: String, onComplete: (File?) -> Unit) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                PdfExportService.exportJournalsToPdf(
                    context = application,
                    journals = journalsList,
                    exportName = rangeName
                )
            }
            onComplete(file)
        }
    }

    class Factory(
        private val application: Application,
        private val repository: JournalRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(JournalViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return JournalViewModel(application, repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
