package com.example

import android.app.Application
import android.content.Context
import com.example.data.database.JournalDatabase
import com.example.data.repository.JournalRepository

class AppContainer(private val context: Context) {
    val database: JournalDatabase by lazy {
        JournalDatabase.getDatabase(context)
    }

    val repository: JournalRepository by lazy {
        JournalRepository(database.journalDao())
    }
}

class JournalApplication : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
