package com.spamblocker.sms

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DatabaseAssetLoader private constructor() {
    
    companion object {
        private const val TAG = "DatabaseAssetLoader"
        
        suspend fun initializeDatabase(context: Context): Boolean = withContext(Dispatchers.IO) {
            try {
                Log.i(TAG, "Starting database initialization...")
                val database = AppDatabase.getInstance(context)
                val spamTermDao = database.spamTermDao()
                
                // Check if database has data
                val existingTerms = spamTermDao.getAllActiveTerms()
                Log.i(TAG, "Found ${existingTerms.size} existing terms in database")
                
                if (existingTerms.isNotEmpty()) {
                    Log.i(TAG, "Database initialized with ${existingTerms.size} terms")
                    return@withContext true
                }
                
                // Import from JSON file in assets
                Log.i(TAG, "No existing terms found, importing from JSON assets...")
                val success = importFromJsonAssets(context)
                if (success) {
                    Log.i(TAG, "Database initialized from JSON assets")
                    return@withContext true
                }
                
                // Fallback to sample terms if import fails
                Log.i(TAG, "Import failed, creating sample spam terms...")
                val fallbackSuccess = createSampleSpamTerms(spamTermDao)
                if (fallbackSuccess) {
                    Log.i(TAG, "Database initialized with sample spam terms")
                    return@withContext true
                }
                
                Log.e(TAG, "Failed to initialize database with sample terms")
                return@withContext false
                
            } catch (e: Exception) {
                Log.e(TAG, "Error initializing database", e)
                return@withContext false
            }
        }
        
        private suspend fun createSampleSpamTerms(spamTermDao: SpamTermDao): Boolean = withContext(Dispatchers.IO) {
            try {
                val sampleTerms = listOf(
                    SpamTerm("acb", 0.001, 0.1, 1000, 100, 0.1, true),
                    SpamTerm("tk", 0.002, 0.2, 800, 200, 0.2, true),
                    SpamTerm("nhan", 0.003, 0.15, 900, 150, 0.15, true),
                    SpamTerm("vnd", 0.004, 0.3, 700, 300, 0.3, true),
                    SpamTerm("luc", 0.005, 0.25, 600, 250, 0.25, true),
                    SpamTerm("tien", 0.006, 0.4, 500, 400, 0.4, true),
                    SpamTerm("giao", 0.007, 0.35, 400, 350, 0.35, true),
                    SpamTerm("dich", 0.008, 0.45, 300, 450, 0.45, true),
                    SpamTerm("chuyen", 0.009, 0.5, 200, 500, 0.5, true),
                    SpamTerm("rut", 0.01, 0.6, 100, 600, 0.6, true),
                    SpamTerm("cam", 0.02, 0.7, 50, 700, 0.7, true),
                    SpamTerm("on", 0.03, 0.8, 30, 800, 0.8, true),
                    SpamTerm("tai", 0.04, 0.9, 20, 900, 0.9, true),
                    SpamTerm("khoan", 0.05, 1.0, 10, 1000, 1.0, true),
                    SpamTerm("vay", 0.06, 1.1, 5, 1100, 1.1, true)
                )
                
                spamTermDao.insertAllTerms(sampleTerms)
                Log.i(TAG, "Created ${sampleTerms.size} sample spam terms")
                
                // Verify
                val count = spamTermDao.getActiveTermsCount()
                Log.i(TAG, "Verified: ${count} terms in database")
                
                return@withContext count > 0
                
            } catch (e: Exception) {
                Log.e(TAG, "Error creating sample spam terms", e)
                return@withContext false
            }
        }
        
        private suspend fun importFromJsonAssets(context: Context): Boolean = withContext(Dispatchers.IO) {
            try {
                Log.i(TAG, "Importing from JSON file in assets...")
                
                // Read JSON file from assets
                val jsonString = context.assets.open("databases/spam_terms_export.json").bufferedReader().use { it.readText() }
                Log.i(TAG, "Read JSON file, length: ${jsonString.length}")
                
                // Parse JSON
                val jsonArray = org.json.JSONArray(jsonString)
                Log.i(TAG, "Parsed JSON array with ${jsonArray.length()} items")
                
                val terms = mutableListOf<SpamTerm>()
                for (i in 0 until jsonArray.length()) {
                    val jsonObject = jsonArray.getJSONObject(i)
                    val term = SpamTerm(
                        term = jsonObject.getString("term"),
                        probSpam = jsonObject.getDouble("probSpam"),
                        probHam = jsonObject.getDouble("probHam"),
                        countSpam = jsonObject.getInt("countSpam"),
                        countHam = jsonObject.getInt("countHam"),
                        score = jsonObject.getDouble("score"),
                        isActive = true  // Force all terms to be active
                    )
                    terms.add(term)
                }
                
                Log.i(TAG, "Parsed ${terms.size} terms from JSON")
                
                if (terms.isEmpty()) {
                    Log.e(TAG, "No terms found in JSON file")
                    return@withContext false
                }
                
                // Insert terms into Room database
                val database = AppDatabase.getInstance(context)
                val spamTermDao = database.spamTermDao()
                
                spamTermDao.insertAllTerms(terms)
                Log.i(TAG, "Inserted ${terms.size} terms into Room database")
                
                // Verify insertion
                val allTerms = spamTermDao.getAllActiveTerms()
                val count = allTerms.size
                Log.i(TAG, "Verified: ${count} active terms in Room database")
                if (count > 0) {
                    Log.i(TAG, "First active term: ${allTerms.first()}")
                }
                
                return@withContext count > 0
                
            } catch (e: Exception) {
                Log.e(TAG, "Error importing from JSON assets", e)
                return@withContext false
            }
        }
        
        private suspend fun importFromSqliteAssets(context: Context): Boolean = withContext(Dispatchers.IO) {
            try {
                Log.i(TAG, "Importing from SQLite database in assets...")
                
                // Create a temporary file to copy the database
                val tempDbFile = java.io.File(context.cacheDir, "temp_spam_terms.db")
                if (tempDbFile.exists()) {
                    tempDbFile.delete()
                }
                
                // Copy from assets to temporary file
                context.assets.open("databases/spam_terms.db").use { input ->
                    java.io.FileOutputStream(tempDbFile).use { output ->
                        input.copyTo(output)
                    }
                }
                
                // Import data from temporary database
                val success = importFromTempDatabase(context, tempDbFile)
                
                // Clean up temp file
                tempDbFile.delete()
                
                return@withContext success
                
            } catch (e: Exception) {
                Log.e(TAG, "Error importing from SQLite assets", e)
                return@withContext false
            }
        }
        
        private suspend fun importFromTempDatabase(context: Context, dbFile: java.io.File): Boolean = withContext(Dispatchers.IO) {
            try {
                val database = AppDatabase.getInstance(context)
                val spamTermDao = database.spamTermDao()
                
                // Read data from temporary SQLite database
                val terms = mutableListOf<SpamTerm>()
                android.database.sqlite.SQLiteDatabase.openDatabase(
                    dbFile.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
                ).use { db ->
                    // Try spam_terms table first
                    try {
                        val cursor = db.rawQuery("SELECT * FROM spam_terms", null)
                        Log.i(TAG, "Found spam_terms table with ${cursor.count} rows")
                        cursor.use {
                            while (it.moveToNext()) {
                                val term = SpamTerm(
                                    term = it.getString(it.getColumnIndex("term")),
                                    probSpam = it.getDouble(it.getColumnIndex("probSpam")),
                                    probHam = it.getDouble(it.getColumnIndex("probHam")),
                                    countSpam = it.getInt(it.getColumnIndex("countSpam")),
                                    countHam = it.getInt(it.getColumnIndex("countHam")),
                                    score = it.getDouble(it.getColumnIndex("score")),
                                    isActive = it.getInt(it.getColumnIndex("isActive")) == 1
                                )
                                terms.add(term)
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "spam_terms table not found, trying categorizer_probability table", e)
                        
                        // Try categorizer_probability table
                        try {
                            val cursor = db.rawQuery("SELECT * FROM categorizer_probability", null)
                            Log.i(TAG, "Found categorizer_probability table with ${cursor.count} rows")
                            cursor.use {
                                while (it.moveToNext()) {
                                    val term = SpamTerm(
                                        term = it.getString(it.getColumnIndex("term")),
                                        probSpam = it.getDouble(it.getColumnIndex("probSpam")),
                                        probHam = it.getDouble(it.getColumnIndex("probHam")),
                                        countSpam = it.getInt(it.getColumnIndex("countSpam")),
                                        countHam = it.getInt(it.getColumnIndex("countHam")),
                                        score = it.getDouble(it.getColumnIndex("score")),
                                        isActive = true
                                    )
                                    terms.add(term)
                                }
                            }
                        } catch (e2: Exception) {
                            Log.e(TAG, "Neither table found", e2)
                            return@withContext false
                        }
                    }
                }
                
                if (terms.isNotEmpty()) {
                    // Check if table exists first
                    try {
                        val tableExists = spamTermDao.getActiveTermsCount()
                        Log.i(TAG, "Table exists, current count: $tableExists")
                    } catch (e: Exception) {
                        Log.e(TAG, "Table does not exist or error accessing it", e)
                        return@withContext false
                    }
                    
                    // Insert terms into Room database
                    try {
                        Log.i(TAG, "About to insert ${terms.size} terms, first term: ${terms.firstOrNull()}")
                        spamTermDao.insertAllTerms(terms)
                        Log.i(TAG, "Inserted ${terms.size} terms into Room database")
                        
                        // Force database to commit by accessing it
                        kotlinx.coroutines.delay(100)
                        
                    } catch (e: Exception) {
                        Log.e(TAG, "Error inserting terms", e)
                        Log.e(TAG, "First term details: ${terms.firstOrNull()}")
                        return@withContext false
                    }
                    
                    // Wait a bit for database to commit
                    kotlinx.coroutines.delay(100)
                    
                    // Verify insertion by checking count
                    val insertedCount = spamTermDao.getAllActiveTerms().size
                    val totalCount = spamTermDao.getActiveTermsCount()
                    Log.i(TAG, "Imported ${terms.size} terms from SQLite database, verified ${insertedCount} terms in Room database, total count: $totalCount")
                    
                    if (insertedCount > 0) {
                        return@withContext true
                    } else {
                        Log.e(TAG, "Failed to insert terms into Room database")
                        return@withContext false
                    }
                } else {
                    Log.w(TAG, "No terms found in SQLite database")
                    return@withContext false
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error importing from temp database", e)
                return@withContext false
            }
        }
        
    }
}