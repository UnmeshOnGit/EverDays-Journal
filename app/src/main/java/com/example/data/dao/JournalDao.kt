package com.example.data.dao

import androidx.room.*
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalDao {

    // --- Journal Entry Queries ---
    
    @Query("SELECT * FROM journal_entries WHERE date = :date LIMIT 1")
    suspend fun getEntryByDate(date: String): JournalEntry?

    @Query("SELECT * FROM journal_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: Long): JournalEntry?

    @Query("SELECT * FROM journal_entries ORDER BY date DESC")
    fun getAllEntriesFlow(): Flow<List<JournalEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: JournalEntry): Long

    @Delete
    suspend fun deleteEntry(entry: JournalEntry)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteEntryById(id: Long)

    // --- Journal Image Queries ---

    @Query("SELECT * FROM journal_images WHERE journalId = :journalId")
    fun getImagesForEntryFlow(journalId: Long): Flow<List<JournalImage>>

    @Query("SELECT * FROM journal_images WHERE journalId = :journalId")
    suspend fun getImagesForEntry(journalId: Long): List<JournalImage>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImage(image: JournalImage): Long

    @Delete
    suspend fun deleteImage(image: JournalImage)

    @Query("DELETE FROM journal_images WHERE journalId = :journalId")
    suspend fun deleteImagesForEntry(journalId: Long)

    @Query("DELETE FROM journal_images WHERE id = :imageId")
    suspend fun deleteImageById(imageId: Long)

    // --- Tag Queries ---

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun getAllTagsFlow(): Flow<List<Tag>>

    @Query("SELECT * FROM tags WHERE id = :tagId LIMIT 1")
    suspend fun getTagById(tagId: Long): Tag?

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun getTagByName(name: String): Tag?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: Tag): Long

    @Delete
    suspend fun deleteTag(tag: Tag)

    // --- Cross Reference Queries (Tags assigned to Entries) ---

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(ref: JournalTagCrossRef)

    @Query("DELETE FROM journal_tag_cross_ref WHERE journalId = :journalId")
    suspend fun deleteCrossRefsForEntry(journalId: Long)

    @Query("""
        SELECT tags.* FROM tags 
        INNER JOIN journal_tag_cross_ref ON tags.id = journal_tag_cross_ref.tagId 
        WHERE journal_tag_cross_ref.journalId = :journalId
    """)
    suspend fun getTagsForEntry(journalId: Long): List<Tag>

    @Query("""
        SELECT tags.* FROM tags 
        INNER JOIN journal_tag_cross_ref ON tags.id = journal_tag_cross_ref.tagId 
        WHERE journal_tag_cross_ref.journalId = :journalId
    """)
    fun getTagsForEntryFlow(journalId: Long): Flow<List<Tag>>

    // --- Settings Queries ---

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun getSettingsFlow(): Flow<Settings?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsDirect(): Settings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: Settings)

    // --- JSON Backup and Restore Helpers ---

    @Query("SELECT * FROM journal_entries")
    suspend fun getAllEntriesDirect(): List<JournalEntry>

    @Query("SELECT * FROM journal_images")
    suspend fun getAllImagesDirect(): List<JournalImage>

    @Query("SELECT * FROM tags")
    suspend fun getAllTagsDirect(): List<Tag>

    @Query("SELECT * FROM journal_tag_cross_ref")
    suspend fun getAllCrossRefsDirect(): List<JournalTagCrossRef>

    @Query("DELETE FROM journal_entries")
    suspend fun clearAllEntries()

    @Query("DELETE FROM journal_images")
    suspend fun clearAllImages()

    @Query("DELETE FROM tags")
    suspend fun clearAllTags()

    @Query("DELETE FROM journal_tag_cross_ref")
    suspend fun clearAllCrossRefs()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntriesBulk(entries: List<JournalEntry>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImagesBulk(images: List<JournalImage>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTagsBulk(tags: List<Tag>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefsBulk(crossRefs: List<JournalTagCrossRef>)

    // --- Journal Template Queries ---

    @Query("SELECT * FROM journal_templates ORDER BY createdAt DESC")
    fun getAllTemplatesFlow(): Flow<List<JournalTemplate>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: JournalTemplate): Long

    @Update
    suspend fun updateTemplate(template: JournalTemplate)

    @Delete
    suspend fun deleteTemplate(template: JournalTemplate)

    @Query("DELETE FROM journal_templates WHERE id = :id")
    suspend fun deleteTemplateById(id: Long)
}
