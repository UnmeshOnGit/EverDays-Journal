package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "journal_entries",
    indices = [Index(value = ["date"], unique = true)]
)
data class JournalEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // format "yyyy-MM-dd"
    val title: String,
    val content: String,
    val mood: String, // E.g., "😀", "🙂", "😐", "☹️", "😭"
    val wordCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "journal_images",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntry::class,
            parentColumns = ["id"],
            childColumns = ["journalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["journalId"])]
)
data class JournalImage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val journalId: Long,
    val imagePath: String,
    val thumbnailPath: String
) {
    fun getResolvedFile(context: android.content.Context): java.io.File {
        val file = java.io.File(imagePath)
        if (file.exists()) {
            return file
        }
        val resolved = java.io.File(java.io.File(context.filesDir, "journal_photos"), file.name)
        if (resolved.exists()) {
            return resolved
        }
        return file
    }
}

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class Tag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(
    tableName = "journal_tag_cross_ref",
    primaryKeys = ["journalId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = JournalEntry::class,
            parentColumns = ["id"],
            childColumns = ["journalId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Tag::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["tagId"]), Index(value = ["journalId"])]
)
data class JournalTagCrossRef(
    val journalId: Long,
    val tagId: Long
)

@Entity(tableName = "app_settings")
data class Settings(
    @PrimaryKey val id: Int = 1,
    val theme: String = "light", // "light", "dark", "system"
    val notificationEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val securityEnabled: Boolean = false,
    val backupEnabled: Boolean = false
)

@Entity(tableName = "journal_templates")
data class JournalTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun getQuestionsList(): List<String> {
        if (content.isBlank()) return emptyList()
        return try {
            val array = org.json.JSONArray(content)
            val list = mutableListOf<String>()
            for (i in 0 until array.length()) {
                list.add(array.getString(i))
            }
            list
        } catch (e: Exception) {
            // Fallback for legacy plain text templates: split by double newlines or single newlines
            content.split("\n\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
    }

    companion object {
        fun createWithQuestions(title: String, questions: List<String>): JournalTemplate {
            val array = org.json.JSONArray()
            questions.forEach { array.put(it) }
            return JournalTemplate(
                title = title,
                content = array.toString()
            )
        }
    }
}

// Wrapper UI model to easily display full journal entries with their associated tags and pictures
data class JournalWithDetails(
    val entry: JournalEntry,
    val images: List<JournalImage> = emptyList(),
    val tags: List<Tag> = emptyList()
)
