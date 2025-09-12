package com.spamblocker.sms

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "enhanced_sms_records")
data class EnhancedSmsRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sender: String,
    val message: String,
    val isSpam: Boolean,
    val spamType: String,
    val confidence: Double,
    val contentScore: Double,
    val senderScore: Double,
    val contextScore: Double,
    val finalScore: Double,
    val reasoning: String,
    val senderType: String,
    val senderTrustLevel: String,
    val senderCategory: String? = null,
    val verifiedName: String? = null,
    val matchedTerms: String,
    val processingTimeMs: Long,
    val recommendations: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class SpamTypeCount(val spamType: String, val count: Int)
data class TrustLevelCount(val senderTrustLevel: String, val count: Int)
