package com.example.data.repository

import com.example.data.dao.JournalDao
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class JournalRepository(private val journalDao: JournalDao) {

    // Cache or flow of all entries
    val allEntries: Flow<List<JournalEntry>> = journalDao.getAllEntriesFlow()

    // Get a stream of entries with full details (images, tags)
    val allEntriesWithDetails: Flow<List<JournalWithDetails>> = journalDao.getAllEntriesFlow()
        .map { entries ->
            entries.map { entry ->
                getJournalWithDetailsDirect(entry)
            }
        }.flowOn(Dispatchers.IO)

    // Stream of custom app settings
    val appSettings: Flow<Settings> = journalDao.getSettingsFlow()
        .map { it ?: Settings() }
        .flowOn(Dispatchers.IO)

    // Stream of tags
    val allTags: Flow<List<Tag>> = journalDao.getAllTagsFlow()

    private suspend fun getJournalWithDetailsDirect(entry: JournalEntry): JournalWithDetails {
        val images = journalDao.getImagesForEntry(entry.id)
        val tags = journalDao.getTagsForEntry(entry.id)
        return JournalWithDetails(entry, images, tags)
    }

    suspend fun getEntryByDate(date: String): JournalWithDetails? = withContext(Dispatchers.IO) {
        val entry = journalDao.getEntryByDate(date) ?: return@withContext null
        return@withContext getJournalWithDetailsDirect(entry)
    }

    suspend fun getEntryById(id: Long): JournalWithDetails? = withContext(Dispatchers.IO) {
        val entry = journalDao.getEntryById(id) ?: return@withContext null
        return@withContext getJournalWithDetailsDirect(entry)
    }

    suspend fun saveJournalWithDetails(
        entry: JournalEntry,
        selectedTags: List<Tag>,
        imagesToInsert: List<JournalImage>
    ): Long = withContext(Dispatchers.IO) {
        // Save/Update the entry
        val finalEntry = entry.copy(
            wordCount = calculateWordCount(entry.content),
            updatedAt = System.currentTimeMillis()
        )
        val entryId = journalDao.insertEntry(finalEntry)
        val targetId = if (entry.id == 0L) entryId else entry.id

        // Update Tags Connection
        journalDao.deleteCrossRefsForEntry(targetId)
        selectedTags.forEach { tag ->
            var tagId = tag.id
            if (tagId == 0L) {
                // If tag name is new, check if tag already exists in DB
                val existing = journalDao.getTagByName(tag.name)
                tagId = existing?.id ?: journalDao.insertTag(tag)
            }
            if (tagId > 0) {
                journalDao.insertCrossRef(JournalTagCrossRef(targetId, tagId))
            }
        }

        // Update Images
        // Insert new images that are passed
        imagesToInsert.forEach { img ->
            if (img.journalId == 0L || img.journalId != targetId) {
                journalDao.insertImage(img.copy(journalId = targetId))
            } else {
                journalDao.insertImage(img)
            }
        }

        return@withContext targetId
    }

    suspend fun deleteJournalEntry(entryId: Long) = withContext(Dispatchers.IO) {
        journalDao.deleteEntryById(entryId)
    }

    // --- Image Ops ---
    suspend fun deleteImage(imageId: Long) = withContext(Dispatchers.IO) {
        journalDao.deleteImageById(imageId)
    }

    // --- Tag Ops ---
    suspend fun getOrCreateTag(name: String): Tag = withContext(Dispatchers.IO) {
        val cleanedName = name.trim()
        val existing = journalDao.getTagByName(cleanedName)
        if (existing != null) {
            return@withContext existing
        }
        val newTag = Tag(name = cleanedName)
        val id = journalDao.insertTag(newTag)
        return@withContext newTag.copy(id = id)
    }

    suspend fun deleteTag(tag: Tag) = withContext(Dispatchers.IO) {
        journalDao.deleteTag(tag)
    }

    // --- Settings Ops ---
    suspend fun saveSettings(settings: Settings) = withContext(Dispatchers.IO) {
        journalDao.insertSettings(settings)
    }

    suspend fun getSettingsDirect(): Settings = withContext(Dispatchers.IO) {
        journalDao.getSettingsDirect() ?: Settings()
    }

    // --- Template Ops ---
    val allTemplates: Flow<List<JournalTemplate>> = journalDao.getAllTemplatesFlow()
        .flowOn(Dispatchers.IO)

    suspend fun saveTemplate(template: JournalTemplate) = withContext(Dispatchers.IO) {
        journalDao.insertTemplate(template)
    }

    suspend fun updateTemplate(template: JournalTemplate) = withContext(Dispatchers.IO) {
        journalDao.updateTemplate(template)
    }

    suspend fun deleteTemplate(template: JournalTemplate) = withContext(Dispatchers.IO) {
        journalDao.deleteTemplate(template)
    }

    suspend fun deleteTemplateById(id: Long) = withContext(Dispatchers.IO) {
        journalDao.deleteTemplateById(id)
    }

    // --- Helpers ---
    private fun calculateWordCount(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split("\\s+".toRegex()).size
    }

    // --- Streak & Stats Calculations ---

    suspend fun calculateStreaks(entriesList: List<JournalEntry>): StreakInfo = withContext(Dispatchers.Default) {
        if (entriesList.isEmpty()) return@withContext StreakInfo(0, 0, emptySet())

        // Collect all written journal dates in ascending order
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val entryDates = entriesList
            .map { it.date }
            .distinct()
            .mapNotNull {
                try { format.parse(it) } catch (e: Exception) { null }
            }
            .sorted()

        if (entryDates.isEmpty()) return@withContext StreakInfo(0, 0, emptySet())

        val calendar = Calendar.getInstance()
        val streakDates = mutableSetOf<String>()

        var longestStreak = 1
        var currentStreak = 1
        var tempStreak = 1

        val dateStrings = entryDates.map { format.format(it) }
        streakDates.add(dateStrings[0])

        for (i in 1 until entryDates.size) {
            calendar.time = entryDates[i - 1]
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            val expectedNextDay = calendar.time

            val actualNextDayString = format.format(entryDates[i])
            val expectedNextDayString = format.format(expectedNextDay)

            if (actualNextDayString == expectedNextDayString) {
                tempStreak++
                streakDates.add(actualNextDayString)
            } else if (actualNextDayString != format.format(entryDates[i - 1])) {
                // Gap occurred, break streak
                if (tempStreak > longestStreak) {
                    longestStreak = tempStreak
                }
                tempStreak = 1
                streakDates.add(actualNextDayString)
            }
        }
        if (tempStreak > longestStreak) {
            longestStreak = tempStreak
        }

        // Calculate current streak backward from today/yesterday
        calendar.time = Date()
        val todayStr = format.format(calendar.time)
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayStr = format.format(calendar.time)

        if (dateStrings.contains(todayStr) || dateStrings.contains(yesterdayStr)) {
            var activeDays = 0
            calendar.time = Date()
            var checkDateStr = format.format(calendar.time)
            
            // if today is not written, check from yesterday
            if (!dateStrings.contains(checkDateStr)) {
                calendar.add(Calendar.DAY_OF_YEAR, -1)
                checkDateStr = format.format(calendar.time)
            }

            while (dateStrings.contains(checkDateStr)) {
                activeDays++
                calendar.add(Calendar.DAY_OF_YEAR, -1)
                checkDateStr = format.format(calendar.time)
            }
            currentStreak = activeDays
        } else {
            currentStreak = 0
        }

        return@withContext StreakInfo(currentStreak, maxOf(longestStreak, currentStreak), streakDates)
    }
}

data class StreakInfo(
    val currentStreak: Int,
    val longestStreak: Int,
    val streakDates: Set<String> // set of date strings E.g., "yyyy-MM-dd"
)
