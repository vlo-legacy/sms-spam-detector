package com.spamblocker.sms

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "spam_terms",
    indices = [
        Index(value = ["score"]),
        Index(value = ["isActive"]),
        Index(value = ["term"])
    ]
)
data class SpamTerm(
    @PrimaryKey
    val term: String,
    val probSpam: Double,
    val probHam: Double,
    val countSpam: Int,
    val countHam: Int,
    val score: Double,
    val isActive: Boolean = true
) {
    val totalCount: Int get() = countSpam + countHam
    val spamRatio: Double get() = if (totalCount > 0) countSpam.toDouble() / totalCount else 0.0
    val confidence: Double get() = when {
        totalCount < 10 -> 0.2
        totalCount < 50 -> 0.4
        totalCount < 200 -> 0.6
        totalCount < 1000 -> 0.8
        else -> 0.9
    }
}
