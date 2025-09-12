package com.spamblocker.sms

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SpamTermDao {
    
    // Basic queries
    @Query("SELECT * FROM spam_terms WHERE isActive = 1")
    suspend fun getAllActiveTerms(): List<SpamTerm>
    
    @Query("SELECT * FROM spam_terms WHERE term = :term AND isActive = 1 LIMIT 1")
    suspend fun getTermByName(term: String): SpamTerm?
    
    @Query("SELECT * FROM spam_terms WHERE term LIKE :pattern AND isActive = 1 ORDER BY score")
    suspend fun searchTerms(pattern: String): List<SpamTerm>
    
    @Query("SELECT COUNT(*) FROM spam_terms WHERE isActive = 1")
    suspend fun getActiveTermsCount(): Int
    
    // Classification queries
    @Query("SELECT * FROM spam_terms WHERE score < :threshold AND isActive = 1 ORDER BY score ASC")
    suspend fun getStrongSpamTerms(threshold: Double = 1.5): List<SpamTerm>
    
    @Query("SELECT * FROM spam_terms WHERE score > :threshold AND isActive = 1 ORDER BY score DESC") 
    suspend fun getStrongHamTerms(threshold: Double = 2.5): List<SpamTerm>
    
    @Query("SELECT * FROM spam_terms WHERE (countSpam + countHam) > :minCount AND isActive = 1 ORDER BY (countSpam + countHam) DESC")
    suspend fun getHighVolumeTerms(minCount: Int = 1000): List<SpamTerm>
    
    // Bulk operations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTerm(term: SpamTerm)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTerms(terms: List<SpamTerm>)
    
    @Transaction
    suspend fun insertAllTermsWithTransaction(terms: List<SpamTerm>) {
        insertAllTerms(terms)
    }
    
    @Update
    suspend fun updateTerm(term: SpamTerm)
    
    @Query("UPDATE spam_terms SET isActive = :isActive WHERE term = :term")
    suspend fun toggleTermActive(term: String, isActive: Boolean)
    
    @Query("DELETE FROM spam_terms WHERE term = :term")
    suspend fun deleteTerm(term: String)
    
    // Analytics queries
    @Query("SELECT AVG(score) FROM spam_terms WHERE countSpam > countHam AND isActive = 1")
    suspend fun getAverageSpamScore(): Double
    
    @Query("SELECT AVG(score) FROM spam_terms WHERE countHam > countSpam AND isActive = 1") 
    suspend fun getAverageHamScore(): Double
}
