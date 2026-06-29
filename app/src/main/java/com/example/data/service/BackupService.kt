package com.example.data.service

import android.content.Context
import android.os.Environment
import android.util.Base64
import android.util.Log
import com.example.data.database.JournalDatabase
import com.example.data.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object BackupService {

    private const val TAG = "BackupService"

    /**
     * Resolves the persistent local backups directory (Download/EverDays_LocalStorage_Backup).
     */
    fun getBackupDirectory(context: Context): File {
        val candidates = listOf(
            File("/sdcard/Download/EverDays_LocalStorage_Backup"),
            File("/storage/emulated/0/Download/EverDays_LocalStorage_Backup"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "EverDays_LocalStorage_Backup"),
            context.getExternalFilesDir(null)?.let { File(it.parentFile?.parentFile?.parentFile?.parentFile, "Download/EverDays_LocalStorage_Backup") }
        )

        for (candidate in candidates) {
            if (candidate != null) {
                try {
                    if (!candidate.exists()) {
                        candidate.mkdirs()
                    }
                    if (candidate.exists() && candidate.canWrite()) {
                        return candidate
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Candidate directory write failed: ${candidate.absolutePath}")
                }
            }
        }
        
        // Final ultimate fallback inside sandboxed files just to guarantee safety
        val backupFolder = File(context.getExternalFilesDir(null), "EverDays_LocalStorage_Backup")
        if (!backupFolder.exists()) {
            backupFolder.mkdirs()
        }
        return backupFolder
    }

    /**
     * Exports all settings, entries, tags, crossrefs, and embedded photo base64 strings into a single self-contained JSON file.
     */
    suspend fun exportJsonBackup(context: Context, database: JournalDatabase): File? {
        try {
            val dao = database.journalDao()
            val backupFolder = getBackupDirectory(context)
            if (!backupFolder.exists()) {
                backupFolder.mkdirs()
            }

            val timestamp = System.currentTimeMillis()
            val backupFile = File(backupFolder, "everdays_backup_$timestamp.json")

            val rootJson = JSONObject()
            rootJson.put("version", 1)
            rootJson.put("timestamp", timestamp)

            // 1. Pack Settings
            val settings = dao.getSettingsDirect() ?: Settings()
            val settingsJson = JSONObject().apply {
                put("theme", settings.theme)
                put("notificationEnabled", settings.notificationEnabled)
                put("reminderHour", settings.reminderHour)
                put("reminderMinute", settings.reminderMinute)
                put("securityEnabled", settings.securityEnabled)
                put("backupEnabled", settings.backupEnabled)
            }
            rootJson.put("settings", settingsJson)

            // 2. Pack Tags
            val tags = dao.getAllTagsDirect()
            val tagsArray = JSONArray()
            tags.forEach { tag ->
                val tagJson = JSONObject().apply {
                    put("id", tag.id)
                    put("name", tag.name)
                }
                tagsArray.put(tagJson)
            }
            rootJson.put("tags", tagsArray)

            // 3. Pack Journal Entries
            val entries = dao.getAllEntriesDirect()
            val entriesArray = JSONArray()
            entries.forEach { entry ->
                val entryJson = JSONObject().apply {
                    put("id", entry.id)
                    put("date", entry.date)
                    put("title", entry.title)
                    put("content", entry.content)
                    put("mood", entry.mood)
                    put("wordCount", entry.wordCount)
                    put("createdAt", entry.createdAt)
                    put("updatedAt", entry.updatedAt)
                }
                entriesArray.put(entryJson)
            }
            rootJson.put("entries", entriesArray)

            // 4. Pack Journal Cross References
            val crossRefs = dao.getAllCrossRefsDirect()
            val crossRefsArray = JSONArray()
            crossRefs.forEach { ref ->
                val refJson = JSONObject().apply {
                    put("journalId", ref.journalId)
                    put("tagId", ref.tagId)
                }
                crossRefsArray.put(refJson)
            }
            rootJson.put("crossrefs", crossRefsArray)

            // 5. Pack Images with Base64 content
            val images = dao.getAllImagesDirect()
            val imagesArray = JSONArray()
            images.forEach { image ->
                val imageFile = image.getResolvedFile(context)
                if (imageFile.exists()) {
                    try {
                        val bytes = imageFile.readBytes()
                        val base64Str = Base64.encodeToString(bytes, Base64.DEFAULT)
                        val imageJson = JSONObject().apply {
                            put("id", image.id)
                            put("journalId", image.journalId)
                            put("fileName", imageFile.name)
                            put("base64", base64Str)
                        }
                        imagesArray.put(imageJson)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed base64 packing for photo: ${imageFile.name}", e)
                    }
                }
            }
            rootJson.put("images", imagesArray)

            // Write to file
            FileOutputStream(backupFile).use { fos ->
                fos.write(rootJson.toString(2).toByteArray())
            }

            Log.i(TAG, "JSON Backup created successfully: ${backupFile.absolutePath}")
            return backupFile
        } catch (e: Exception) {
            Log.e(TAG, "Error generating local JSON backup: ${e.message}", e)
            return null
        }
    }

    /**
     * Reads a self-contained JSON backup file, extracts settings, tags, entries, and base64 images, restores them to disk & db.
     */
    suspend fun importJsonBackup(context: Context, database: JournalDatabase, backupFile: File): Boolean {
        if (!backupFile.exists()) return false
        try {
            val jsonStr = backupFile.readText()
            val rootJson = JSONObject(jsonStr)

            val dao = database.journalDao()

            // 1. Unpack Settings
            val settingsJson = rootJson.optJSONObject("settings")
            val settings = if (settingsJson != null) {
                Settings(
                    id = 1,
                    theme = settingsJson.optString("theme", "light"),
                    notificationEnabled = settingsJson.optBoolean("notificationEnabled", false),
                    reminderHour = settingsJson.optInt("reminderHour", 20),
                    reminderMinute = settingsJson.optInt("reminderMinute", 0),
                    securityEnabled = settingsJson.optBoolean("securityEnabled", false),
                    backupEnabled = settingsJson.optBoolean("backupEnabled", false)
                )
            } else {
                Settings(id = 1)
            }

            // 2. Unpack Tags
            val tagsArray = rootJson.optJSONArray("tags") ?: JSONArray()
            val tagsList = mutableListOf<Tag>()
            for (i in 0 until tagsArray.length()) {
                val tagJson = tagsArray.getJSONObject(i)
                tagsList.add(
                    Tag(
                        id = tagJson.getLong("id"),
                        name = tagJson.getString("name")
                    )
                )
            }

            // 3. Unpack Journal Entries
            val entriesArray = rootJson.optJSONArray("entries") ?: JSONArray()
            val entriesList = mutableListOf<JournalEntry>()
            for (i in 0 until entriesArray.length()) {
                val entryJson = entriesArray.getJSONObject(i)
                entriesList.add(
                    JournalEntry(
                        id = entryJson.getLong("id"),
                        date = entryJson.getString("date"),
                        title = entryJson.getString("title"),
                        content = entryJson.getString("content"),
                        mood = entryJson.getString("mood"),
                        wordCount = entryJson.optInt("wordCount", 0),
                        createdAt = entryJson.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = entryJson.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            // 4. Unpack Cross References
            val crossRefsArray = rootJson.optJSONArray("crossrefs") ?: JSONArray()
            val crossRefsList = mutableListOf<JournalTagCrossRef>()
            for (i in 0 until crossRefsArray.length()) {
                val refJson = crossRefsArray.getJSONObject(i)
                crossRefsList.add(
                    JournalTagCrossRef(
                        journalId = refJson.getLong("journalId"),
                        tagId = refJson.getLong("tagId")
                    )
                )
            }

            // 5. Unpack Images & Photos
            val imagesFolder = File(context.filesDir, "journal_photos")
            if (!imagesFolder.exists()) {
                imagesFolder.mkdirs()
            }

            val imagesArray = rootJson.optJSONArray("images") ?: JSONArray()
            val imagesList = mutableListOf<JournalImage>()
            for (i in 0 until imagesArray.length()) {
                val imgJson = imagesArray.getJSONObject(i)
                val fileName = imgJson.getString("fileName")
                val base64Str = imgJson.getString("base64")

                try {
                    val bytes = Base64.decode(base64Str, Base64.DEFAULT)
                    val targetFile = File(imagesFolder, fileName)
                    FileOutputStream(targetFile).use { fos ->
                        fos.write(bytes)
                    }

                    imagesList.add(
                        JournalImage(
                            id = imgJson.getLong("id"),
                            journalId = imgJson.getLong("journalId"),
                            imagePath = targetFile.absolutePath,
                            thumbnailPath = targetFile.absolutePath
                        )
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Failed base64 decoding for photo restoration: $fileName", e)
                }
            }

            // --- Database transactional restoration (Replace completely) ---
            database.runInTransaction {
                kotlinx.coroutines.runBlocking {
                    // Delete existing entries cleanly
                    dao.clearAllEntries()
                    dao.clearAllImages()
                    dao.clearAllTags()
                    dao.clearAllCrossRefs()

                    // Insert the restored tables
                    dao.insertSettings(settings)
                    if (tagsList.isNotEmpty()) {
                        dao.insertTagsBulk(tagsList)
                    }
                    if (entriesList.isNotEmpty()) {
                        dao.insertEntriesBulk(entriesList)
                    }
                    if (imagesList.isNotEmpty()) {
                        dao.insertImagesBulk(imagesList)
                    }
                    if (crossRefsList.isNotEmpty()) {
                        dao.insertCrossRefsBulk(crossRefsList)
                    }
                }
            }

            Log.i(TAG, "Imported JSON backup successfully!")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error importing JSON backup: ${e.message}", e)
            return false
        }
    }

    /**
     * Finds list of all exported JSON backup files inside directory.
     */
    fun getAvailableJsonBackups(context: Context): List<File> {
        val backupFolder = getBackupDirectory(context)
        if (!backupFolder.exists()) return emptyList()
        val files = backupFolder.listFiles() ?: return emptyList()
        return files.filter {
            it.isFile && it.name.startsWith("everdays_backup_") && it.extension == "json"
        }.sortedByDescending { it.lastModified() }
    }
}
