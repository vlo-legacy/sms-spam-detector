package com.spamblocker.sms

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface EnhancedSmsDao {
    @Query("SELECT * FROM enhanced_sms_records ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentEnhancedSms(limit: Int = 100): List<EnhancedSmsRecord>
    
    @Query("SELECT * FROM enhanced_sms_records WHERE isSpam = 1 ORDER BY timestamp DESC")
    suspend fun getSpamSms(): List<EnhancedSmsRecord>
    
    @Query("SELECT COUNT(*) FROM enhanced_sms_records WHERE isSpam = 1")
    suspend fun getSpamCount(): Int
    
    @Query("SELECT COUNT(*) FROM enhanced_sms_records WHERE isSpam = 1 AND spamType = :spamType")
    suspend fun getSpamCountByType(spamType: String): Int
    
    @Query("SELECT COUNT(*) FROM enhanced_sms_records WHERE isSpam = 1 AND timestamp >= :since")
    suspend fun getSpamCountSince(since: Long): Int
    
    @Query("SELECT AVG(processingTimeMs) FROM enhanced_sms_records WHERE timestamp >= :since")
    suspend fun getAverageProcessingTime(since: Long): Double
    
    @Query("SELECT AVG(confidence) FROM enhanced_sms_records WHERE isSpam = :isSpam")
    suspend fun getAverageConfidence(isSpam: Boolean): Double
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEnhancedSms(sms: EnhancedSmsRecord)
    
    @Query("DELETE FROM enhanced_sms_records WHERE timestamp < :timestamp")
    suspend fun deleteOldRecords(timestamp: Long)
    
    // Analytics queries
    @Query("""
        SELECT spamType, COUNT(*) as count 
        FROM enhanced_sms_records 
        WHERE isSpam = 1 AND timestamp >= :since
        GROUP BY spamType 
        ORDER BY count DESC
    """)
    suspend fun getSpamTypeDistribution(since: Long): List<SpamTypeCount>
    
    @Query("""
        SELECT senderTrustLevel, COUNT(*) as count
        FROM enhanced_sms_records  
        WHERE timestamp >= :since
        GROUP BY senderTrustLevel
        ORDER BY count DESC
    """)
    suspend fun getSenderTrustDistribution(since: Long): List<TrustLevelCount>
    
    // Flow queries for real-time updates
    @Query("SELECT * FROM enhanced_sms_records ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentEnhancedSmsFlow(limit: Int = 100): Flow<List<EnhancedSmsRecord>>
    
    @Query("SELECT COUNT(*) FROM enhanced_sms_records")
    fun getTotalSmsCountFlow(): Flow<Int>
    
    @Query("SELECT COUNT(*) FROM enhanced_sms_records WHERE isSpam = 1")
    fun getSpamCountFlow(): Flow<Int>
}
