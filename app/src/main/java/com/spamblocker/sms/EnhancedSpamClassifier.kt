package com.spamblocker.sms

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import kotlin.math.*

class EnhancedSpamClassifier(private val context: Context) {
    
    private val senderVerifier = SenderVerificationService(context)
    private val contextAnalyzer = ContextAnalyzer()
    private val contentClassifier = RoomSpamClassifier(context) // Original content-only classifier
    
    companion object {
        private const val TAG = "EnhancedSpamClassifier"
        
        // Dynamic thresholds based on context
        private const val SPAM_THRESHOLD_OFFICIAL_SENDER = 0.5   // Very conservative for official
        private const val SPAM_THRESHOLD_TRUSTED_SENDER = 1.0    // Conservative for trusted
        private const val SPAM_THRESHOLD_NEUTRAL_SENDER = 1.5    // Standard threshold  
        private const val SPAM_THRESHOLD_SUSPICIOUS_SENDER = 2.0 // Aggressive for suspicious
    }
    
    suspend fun classifyMessage(message: String, senderNumber: String): EnhancedClassification {
        val startTime = System.currentTimeMillis()
        
        return withContext(Dispatchers.IO) {
            try {
                // Step 1: Verify sender
                val senderInfo = senderVerifier.verifySender(senderNumber)
                
                // Step 2: Analyze context
                val contextScore = contextAnalyzer.analyzeContext(message, senderInfo)
                Log.d(TAG, "Context analyzed: ${contextScore.contextType}, confidence: ${contextScore.confidence}")
                
                // Step 3: Content classification
                val contentClassification = contentClassifier.classifyMessage(message)
                Log.d(TAG, "Content classified: spam=${contentClassification.isSpam}, score=${contentClassification.score}")
                
                // Step 4: Calculate component scores
                val senderScore = senderVerifier.getSenderTrustScore(senderInfo)
                val contextScoreValue = mapContextToScore(contextScore)
                val contentScore = contentClassification.score
                
                // Step 5: Combine scores with weights
                val finalScore = calculateFinalScore(
                    contentScore = contentScore,
                    senderScore = senderScore,
                    contextScore = contextScoreValue,
                    contextType = contextScore.contextType,
                    trustLevel = senderInfo.trustLevel
                )
                
                // Step 6: Make final decision
                val decision = makeClassificationDecision(finalScore, contextScore, senderInfo)
                
                val processingTime = System.currentTimeMillis() - startTime
                
                EnhancedClassification(
                    isSpam = decision.isSpam,
                    spamType = decision.spamType,
                    confidence = decision.confidence,
                    contentScore = contentScore,
                    senderScore = senderScore,
                    contextScore = contextScoreValue,
                    finalScore = finalScore,
                    reasoning = decision.reasoning,
                    matchedTerms = contentClassification.matchedTerms.map { it.term },
                    senderInfo = senderInfo,
                    processingTimeMs = processingTime,
                    recommendations = generateRecommendations(decision, senderInfo, contextScore)
                )
                
            } catch (e: Exception) {
                Log.e(TAG, "Error in enhanced classification", e)
                
                // Fallback to basic classification
                val fallbackClassification = contentClassifier.classifyMessage(message)
                val processingTime = System.currentTimeMillis() - startTime
                
                EnhancedClassification(
                    isSpam = fallbackClassification.isSpam,
                    spamType = if (fallbackClassification.isSpam) SpamType.PROMOTIONAL_SPAM else SpamType.NOT_SPAM,
                    confidence = 0.5, // Low confidence due to error
                    contentScore = fallbackClassification.score,
                    senderScore = 2.5, // Neutral
                    contextScore = 2.5, // Neutral
                    finalScore = fallbackClassification.score,
                    reasoning = "Fallback classification due to error: ${e.message}",
                    matchedTerms = fallbackClassification.matchedTerms.map { it.term },
                    senderInfo = SenderInfo(senderNumber, SenderType.UNKNOWN, TrustLevel.NEUTRAL),
                    processingTimeMs = processingTime,
                    recommendations = listOf("Manual review recommended due to classification error")
                )
            }
        }
    }
    
    private fun mapContextToScore(contextScore: ContextScore): Double {
        val baseScore = when (contextScore.contextType) {
            ContextType.BANKING_OFFICIAL -> 4.5          // Very safe
            ContextType.PERSONAL_COMMUNICATION -> 3.5     // Safe
            ContextType.BUSINESS_COMMUNICATION -> 3.0     // Moderately safe
            ContextType.PROMOTIONAL -> 2.0               // Neutral
            ContextType.FAKE_BANKING -> 0.5              // Very dangerous
            ContextType.FINANCIAL_FRAUD -> 0.2           // Extremely dangerous
            ContextType.LIKELY_SPAM -> 1.0               // Dangerous
            ContextType.UNKNOWN -> 2.5                   // Neutral
        }
        
        // Adjust by confidence
        return baseScore * contextScore.confidence + (1 - contextScore.confidence) * 2.5
    }
    
    private fun calculateFinalScore(
        contentScore: Double,
        senderScore: Double,
        contextScore: Double,
        contextType: ContextType,
        trustLevel: TrustLevel
    ): Double {
        // Dynamic weighting based on context and trust level
        val (contentWeight, senderWeight, contextWeight) = when {
            trustLevel == TrustLevel.VERIFIED_OFFICIAL -> Triple(0.2, 0.5, 0.3) // Trust sender most
            contextType == ContextType.FINANCIAL_FRAUD -> Triple(0.3, 0.3, 0.4) // Trust context most
            trustLevel == TrustLevel.BLACKLISTED -> Triple(0.7, 0.2, 0.1)       // Content decides
            else -> Triple(0.4, 0.3, 0.3) // Balanced
        }
        
        val weightedScore = (contentScore * contentWeight) + 
                           (senderScore * senderWeight) + 
                           (contextScore * contextWeight)
        
        return weightedScore.coerceIn(0.1, 5.0)
    }
    
    private fun makeClassificationDecision(
        finalScore: Double,
        contextScore: ContextScore,
        senderInfo: SenderInfo
    ): ClassificationDecision {
        
        // Choose threshold based on sender trust level and context
        val threshold = when {
            senderInfo.trustLevel == TrustLevel.VERIFIED_OFFICIAL -> SPAM_THRESHOLD_OFFICIAL_SENDER
            senderInfo.trustLevel == TrustLevel.TRUSTED -> SPAM_THRESHOLD_TRUSTED_SENDER
            contextScore.contextType == ContextType.PERSONAL_COMMUNICATION -> 0.5 // Much lower threshold for personal messages regardless of sender trust
            senderInfo.trustLevel == TrustLevel.NEUTRAL -> SPAM_THRESHOLD_NEUTRAL_SENDER
            senderInfo.trustLevel == TrustLevel.SUSPICIOUS || senderInfo.trustLevel == TrustLevel.BLACKLISTED -> SPAM_THRESHOLD_SUSPICIOUS_SENDER
            else -> SPAM_THRESHOLD_NEUTRAL_SENDER
        }
        
        val isSpam = finalScore < threshold
        
        // Determine spam type and confidence
        val (spamType, confidence, reasoning) = when {
            !isSpam -> {
                Triple(
                    SpamType.NOT_SPAM,
                    calculateConfidence(finalScore, threshold, above = true),
                    "Message classified as legitimate based on ${
                        when {
                            senderInfo.trustLevel == TrustLevel.VERIFIED_OFFICIAL -> "verified official sender"
                            contextScore.contextType == ContextType.PERSONAL_COMMUNICATION -> "personal conversation patterns"
                            contextScore.contextType == ContextType.BANKING_OFFICIAL -> "official banking context"
                            else -> "combined analysis of content, sender, and context"
                        }
                    }"
                )
            }
            
            contextScore.contextType == ContextType.FINANCIAL_FRAUD -> {
                Triple(
                    SpamType.FINANCIAL_FRAUD,
                    0.95,
                    "Fake banking message detected - suspicious sender with fraudulent banking content"
                )
            }
            
            contextScore.contextType == ContextType.FAKE_BANKING -> {
                Triple(
                    SpamType.FINANCIAL_FRAUD,
                    0.9,
                    "Fraudulent banking notification - content patterns indicate fake transaction"
                )
            }
            
            senderInfo.category == SenderCategory.SPAM_PROMOTIONAL -> {
                Triple(
                    SpamType.PROMOTIONAL_SPAM,
                    calculateConfidence(finalScore, threshold, above = false),
                    "Promotional spam from suspicious sender"
                )
            }
            
            else -> {
                Triple(
                    SpamType.PROMOTIONAL_SPAM,
                    calculateConfidence(finalScore, threshold, above = false),
                    "Message classified as spam based on content analysis and sender reputation"
                )
            }
        }
        
        return ClassificationDecision(isSpam, spamType, confidence, reasoning)
    }
    
    private fun calculateConfidence(score: Double, threshold: Double, above: Boolean): Double {
        val distance = if (above) score - threshold else threshold - score
        val maxDistance = if (above) 5.0 - threshold else threshold
        return (distance / maxDistance).coerceIn(0.1, 0.99)
    }
    
    private fun generateRecommendations(
        decision: ClassificationDecision,
        senderInfo: SenderInfo,
        contextScore: ContextScore
    ): List<String> {
        val recommendations = mutableListOf<String>()
        
        when {
            decision.spamType == SpamType.FINANCIAL_FRAUD -> {
                recommendations.addAll(listOf(
                    "⚠️ NEVER provide banking information to this sender",
                    "📞 Contact your bank directly to verify any transactions", 
                    "🚫 Block this number immediately",
                    "📱 Report to your mobile carrier's spam service"
                ))
            }
            
            decision.spamType == SpamType.PHISHING -> {
                recommendations.addAll(listOf(
                    "🔗 DO NOT click any links in this message",
                    "🔐 Never provide personal information",
                    "📱 Report as phishing to authorities"
                ))
            }
            
            !decision.isSpam && senderInfo.trustLevel == TrustLevel.VERIFIED_OFFICIAL -> {
                recommendations.add("✅ This appears to be a legitimate message from ${senderInfo.verifiedName}")
            }
            
            decision.confidence < 0.7 -> {
                recommendations.addAll(listOf(
                    "🤔 Classification uncertainty detected",
                    "👁️ Manual review recommended",
                    "📞 Verify sender identity if important"
                ))
            }
        }
        
        return recommendations
    }
}
