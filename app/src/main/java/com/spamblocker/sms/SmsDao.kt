package com.spamblocker.sms

import androidx.room.*

@Dao
interface SmsDao {
    @Query("SELECT * FROM sms_records ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentSms(limit: Int = 100): List<SmsRecord>
    
    @Query("SELECT * FROM sms_records WHERE isSpam = 1 ORDER BY timestamp DESC")
    suspend fun getSpamSms(): List<SmsRecord>
    
    @Query("SELECT COUNT(*) FROM sms_records WHERE isSpam = 1")
    suspend fun getSpamCount(): Int
    
    @Query("SELECT COUNT(*) FROM sms_records WHERE isSpam = 1 AND timestamp >= :since")
    suspend fun getSpamCountSince(since: Long): Int
    
    @Query("SELECT AVG(processingTimeMs) FROM sms_records WHERE timestamp >= :since")
    suspend fun getAverageProcessingTime(since: Long): Double
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSms(sms: SmsRecord)
    
    @Query("DELETE FROM sms_records WHERE timestamp < :timestamp")
    suspend fun deleteOldRecords(timestamp: Long)
    
    // Statistics
    @Query("SELECT sender, COUNT(*) as count FROM sms_records WHERE isSpam = 1 GROUP BY sender ORDER BY count DESC LIMIT :limit")
    suspend fun getTopSpamSenders(limit: Int = 10): List<SenderCount>
    
    @Query("SELECT COUNT(*) FROM sms_records WHERE isSpam = 0 AND score < :threshold")
    suspend fun getFalsePositiveCount(threshold: Double = 1.5): Int
}

data class SenderCount(val sender: String, val count: Int)
