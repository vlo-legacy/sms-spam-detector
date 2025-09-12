package com.spamblocker.sms

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomSpamClassifier(private val context: Context) {
    
    private val database = AppDatabase.getInstance(context)
    private val spamTermDao = database.spamTermDao()
    private val termCache = mutableMapOf<String, SpamTerm>()
    
    companion object {
        private const val TAG = "RoomSpamClassifier"
    }
    
    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        try {
            Log.i(TAG, "Initializing RoomSpamClassifier...")
            
            // Load terms into cache from Room database
            loadTermsIntoCache()
            
            Log.i(TAG, "RoomSpamClassifier initialized with ${termCache.size} terms")
            return@withContext true
            
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing RoomSpamClassifier", e)
            return@withContext false
        }
    }
    
    private suspend fun loadTermsIntoCache() {
        try {
            Log.i(TAG, "Loading terms from Room database...")
            val terms = spamTermDao.getAllActiveTerms()
            Log.i(TAG, "Retrieved ${terms.size} active terms from Room database")
            
            terms.forEach { term ->
                termCache[term.term.lowercase()] = term
            }
            
            Log.i(TAG, "Loaded ${termCache.size} terms into cache")
        } catch (e: Exception) {
            Log.e(TAG, "Error loading terms into cache", e)
        }
    }
    
    suspend fun classifyMessage(message: String): SpamClassification = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        
        try {
            Log.d(TAG, "Classifying message: $message")
            
            val cleanedMessage = message.lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            
            val tokens = cleanedMessage.split("\\s+".toRegex())
            Log.d(TAG, "Cleaned message: $cleanedMessage")
            Log.d(TAG, "Tokens: $tokens")
            
            val matchedTerms = mutableListOf<MatchedTerm>()
            var totalScore = 0.0
            var matchCount = 0
            
            // Check each token
            tokens.forEach { token ->
                val term = termCache[token]
                if (term != null) {
                    val matchedTerm = MatchedTerm(
                        term = term.term,
                        score = term.score,
                        confidence = term.confidence,
                        type = "exact",
                        spamRatio = term.spamRatio
                    )
                    matchedTerms.add(matchedTerm)
                    totalScore += term.score
                    matchCount++
                    Log.d(TAG, "Matched term: ${term.term} (score: ${term.score})")
                } else {
                    Log.d(TAG, "No match for token: $token")
                }
            }
            
            // Calculate final score - prioritize low scores (spam indicators)
            val finalScore = if (matchCount > 0) {
                val spamTerms = matchedTerms.filter { it.score < 1.0 }
                val hamTerms = matchedTerms.filter { it.score > 2.0 }
                
                if (spamTerms.isNotEmpty()) {
                    // If we have strong spam indicators, heavily weight them
                    val spamAvg = spamTerms.sumOf { it.score } / spamTerms.size
                    val hamAvg = if (hamTerms.isNotEmpty()) hamTerms.sumOf { it.score } / hamTerms.size else 1.5
                    (spamAvg * 0.9 + hamAvg * 0.1)
                } else {
                    totalScore / matchCount
                }
            } else 1.5
            val isSpam = finalScore < 2.0
            val confidence = if (matchCount > 0) matchCount.toDouble() / tokens.size else 0.0
            
            val processingTime = System.currentTimeMillis() - startTime
            
            Log.d(TAG, "Classification result: isSpam=$isSpam, score=$finalScore, matchedTerms=$matchCount")
            
            return@withContext SpamClassification(
                isSpam = isSpam,
                score = finalScore,
                confidence = confidence,
                matchedTerms = matchedTerms,
                evidence = matchedTerms.map { it.term },
                processingTimeMs = processingTime,
                reason = if (isSpam) "Detected spam patterns" else "No spam patterns detected"
            )
            
        } catch (e: Exception) {
            Log.e(TAG, "Error classifying message", e)
            return@withContext SpamClassification(
                isSpam = false,
                score = 1.5,
                confidence = 0.0,
                matchedTerms = emptyList(),
                evidence = emptyList(),
                processingTimeMs = System.currentTimeMillis() - startTime,
                reason = "Classification error: ${e.message}"
            )
        }
    }
    
    suspend fun getStatistics(): ClassifierStatistics = withContext(Dispatchers.IO) {
        try {
            val totalTerms = spamTermDao.getActiveTermsCount()
            val strongSpamTerms = spamTermDao.getStrongSpamTerms(1.5).size
            val strongHamTerms = spamTermDao.getStrongHamTerms(2.5).size
            val highVolumeTerms = spamTermDao.getHighVolumeTerms(1000).size
            
            return@withContext ClassifierStatistics(
                totalTerms = totalTerms,
                strongSpamTerms = strongSpamTerms,
                strongHamTerms = strongHamTerms,
                highVolumeTerms = highVolumeTerms,
                cacheSize = termCache.size,
                lastCacheUpdate = System.currentTimeMillis(),
                totalProcessed = 0,
                totalBlocked = 0,
                averageProcessingTime = 0.0,
                cacheHitRate = 0.0,
                performanceReport = "Room Database Classifier"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error getting statistics", e)
            return@withContext ClassifierStatistics(
                totalTerms = 0,
                strongSpamTerms = 0,
                strongHamTerms = 0,
                highVolumeTerms = 0,
                cacheSize = 0,
                lastCacheUpdate = System.currentTimeMillis(),
                totalProcessed = 0,
                totalBlocked = 0,
                averageProcessingTime = 0.0,
                cacheHitRate = 0.0,
                performanceReport = "Room Database Classifier - Error"
            )
        }
    }
    
    suspend fun refreshCache() {
        loadTermsIntoCache()
    }
    
    fun close() {
        termCache.clear()
    }
}
