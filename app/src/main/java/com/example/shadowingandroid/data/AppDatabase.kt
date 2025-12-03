package com.example.shadowingandroid.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [Story::class, PerformanceRecord::class, Vocabulary::class], version = 3, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun storyDao(): StoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shadowing_database"
                )
                .fallbackToDestructiveMigration() // Force clear on version change to reload fresh data
                .addCallback(AppDatabaseCallback(scope))
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class AppDatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    populateDatabase(database.storyDao())
                }
            }
        }
        
        // Also repopulate on destructive migration if needed, but onCreate is usually called then too.
        override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
             super.onDestructiveMigration(db)
             INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    populateDatabase(database.storyDao())
                }
            }
        }
    }
}

suspend fun populateDatabase(storyDao: StoryDao) {
    // Always try to insert/update stories to ensure we have the full list
    storyDao.insertStories(InitialData.stories)
}
