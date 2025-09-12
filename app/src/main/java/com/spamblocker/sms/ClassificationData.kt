package com.spamblocker.sms

// Data classes for classification results
data class SpamClassification(
    val isSpam: Boolean,
    val score: Double,
    val confidence: Double,
    val reason: String,
    val matchedTerms: List<MatchedTerm>,
    val evidence: List<String>,
    val processingTimeMs: Long
) {
    companion object {
        fun neutral(reason: String) = SpamClassification(
            isSpam = false, score = 2.5, confidence = 0.3, reason = reason,
            matchedTerms = emptyList(), evidence = emptyList(), processingTimeMs = 0
        )
        
        fun error(reason: String) = SpamClassification(
            isSpam = false, score = 2.5, confidence = 0.1, reason = reason,
            matchedTerms = emptyList(), evidence = emptyList(), processingTimeMs = 0
        )
    }
}

data class MatchedTerm(
    val term: String,
    val score: Double,
    val type: String, // "token", "ngram"
    val confidence: Double,
    val spamRatio: Double
)

data class ClassifierStatistics(
    val totalTerms: Int,
    val strongSpamTerms: Int,
    val strongHamTerms: Int,
    val highVolumeTerms: Int,
    val cacheSize: Int,
    val lastCacheUpdate: Long,
    val totalProcessed: Int,
    val totalBlocked: Int,
    val averageProcessingTime: Double,
    val cacheHitRate: Double,
    val performanceReport: String
) {
    companion object {
        fun empty() = ClassifierStatistics(
            totalTerms = 0,
            strongSpamTerms = 0,
            strongHamTerms = 0,
            highVolumeTerms = 0,
            cacheSize = 0,
            lastCacheUpdate = 0L,
            totalProcessed = 0,
            totalBlocked = 0,
            averageProcessingTime = 0.0,
            cacheHitRate = 0.0,
            performanceReport = "No data available"
        )
    }
}
