package com.spamblocker.sms

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SpamTerm::class, EnhancedSmsRecord::class],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun spamTermDao(): SpamTermDao
    abstract fun enhancedSmsDao(): EnhancedSmsDao
    
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        private const val DATABASE_NAME = "spam_terms.db"
        
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                ).fallbackToDestructiveMigration()
                .allowMainThreadQueries() // For debugging
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
