package com.spamblocker.sms

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sms_records")
data class SmsRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sender: String,
    val message: String,
    val isSpam: Boolean,
    val score: Double,
    val confidence: Double,
    val reason: String,
    val matchedTerms: String, // JSON array of matched terms
    val processingTimeMs: Long,
    val timestamp: Long = System.currentTimeMillis()
)
