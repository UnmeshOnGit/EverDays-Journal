package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.JournalDao
import com.example.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        JournalEntry::class,
        JournalImage::class,
        Tag::class,
        JournalTagCrossRef::class,
        Settings::class,
        JournalTemplate::class
    ],
    version = 2,
    exportSchema = false
)
abstract class JournalDatabase : RoomDatabase() {

    abstract fun journalDao(): JournalDao

    companion object {
        @Volatile
        private var INSTANCE: JournalDatabase? = null

        fun getDatabase(context: Context): JournalDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    JournalDatabase::class.java,
                    "life_journal_database"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Initialize default settings on background thread
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.journalDao()?.insertSettings(Settings(id = 1))
                                // Insert a few default tags for the user
                                val defaultTags = listOf("Work", "Family", "Travel", "Health", "Learning", "Finance")
                                defaultTags.forEach { tagName ->
                                    INSTANCE?.journalDao()?.insertTag(Tag(name = tagName))
                                }
                                // Insert default templates
                                val defaultTemplates = listOf(
                                    JournalTemplate.createWithQuestions(
                                        title = "🌅 Morning Reflection",
                                        questions = listOf(
                                            "Three things I am grateful for today?",
                                            "What is my main goal for today?",
                                            "How do I want to show up today?"
                                        )
                                    ),
                                    JournalTemplate.createWithQuestions(
                                        title = "🌃 Evening Review",
                                        questions = listOf(
                                            "What went well today?",
                                            "What could have been better?",
                                            "One thing I learned today:",
                                            "Am I step closer to my goals?"
                                        )
                                    ),
                                    JournalTemplate.createWithQuestions(
                                        title = "📊 Weekly Reflection",
                                        questions = listOf(
                                            "Highlights of this week:",
                                            "Biggest challenges overcome:",
                                            "What I'm looking forward to next week:",
                                            "Weekly score (1-10):"
                                        )
                                    ),
                                    JournalTemplate.createWithQuestions(
                                        title = "💡 Creative Inspiration",
                                        questions = listOf(
                                            "Write about a memory from childhood that makes you smile:",
                                            "Why does this memory stand out so vividly?"
                                        )
                                    )
                                )
                                defaultTemplates.forEach { template ->
                                    INSTANCE?.journalDao()?.insertTemplate(template)
                                }
                            }
                        }
                    })
                    // Fallback to destructive migration for ease of prototyping
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
