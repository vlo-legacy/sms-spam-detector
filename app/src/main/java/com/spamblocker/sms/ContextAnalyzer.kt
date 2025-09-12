package com.spamblocker.sms

class ContextAnalyzer {
    
    companion object {
        // Banking message patterns
        private val LEGITIMATE_BANKING_PATTERNS = listOf(
            Regex(".*GD\\s*[+-]\\s*[0-9,]+\\s*(d|dong|VND).*", RegexOption.IGNORE_CASE),
            Regex(".*SO\\s*DU.*[0-9,]+\\s*(d|dong|VND).*", RegexOption.IGNORE_CASE),
            Regex(".*tai\\s*ATM.*", RegexOption.IGNORE_CASE),
            Regex(".*CHUYEN\\s*TIEN.*thanh\\s*cong.*", RegexOption.IGNORE_CASE)
        )
        
        private val FAKE_BANKING_PATTERNS = listOf(
            Regex(".*TK\\s*[0-9]+\\s*nhan\\s*[0-9,]+\\s*VND\\s*luc.*", RegexOption.IGNORE_CASE),
            Regex(".*ACB.*TK.*NUM.*nhan.*VND.*", RegexOption.IGNORE_CASE),
            Regex(".*nhan\\s*tien\\s*tu\\s*TK.*", RegexOption.IGNORE_CASE)
        )
        
        // Social conversation patterns
        private val SOCIAL_PATTERNS = listOf(
            Regex(".*(xin\\s*chao|hello|hi).*", RegexOption.IGNORE_CASE),
            Regex(".*(cam\\s*on|thank\\s*you).*", RegexOption.IGNORE_CASE),
            Regex(".*(anh|em|chi|ban)\\s+(dang|da|se).*", RegexOption.IGNORE_CASE),
            Regex(".*(cuoc\\s*hop|meeting|hen\\s*gap).*", RegexOption.IGNORE_CASE),
            Regex(".*(dung\\s*quen|don't\\s*forget).*", RegexOption.IGNORE_CASE),
            Regex(".*(cuoc\\s*hop|meeting|hen\\s*gap|2pm|3pm|4pm).*", RegexOption.IGNORE_CASE),
            Regex(".*(anh|em|chi|ban|minh|toi).*", RegexOption.IGNORE_CASE)
        )
        
        // Promotional spam patterns
        private val PROMOTIONAL_PATTERNS = listOf(
            Regex(".*(khuyen\\s*mai|giam\\s*gia|sale|discount).*", RegexOption.IGNORE_CASE),
            Regex(".*(mien\\s*phi|free|0\\s*dong).*", RegexOption.IGNORE_CASE),
            Regex(".*(trung\\s*thuong|win|prize).*", RegexOption.IGNORE_CASE)
        )
    }
    
    fun analyzeContext(message: String, senderInfo: SenderInfo): ContextScore {
        val cleanMessage = message.trim()
        
        // Context based on sender type
        val senderContext = when (senderInfo.category) {
            SenderCategory.BANK_OFFICIAL -> ContextType.BANKING_OFFICIAL
            SenderCategory.BUSINESS, SenderCategory.ECOMMERCE -> ContextType.BUSINESS_COMMUNICATION
            SenderCategory.PERSONAL -> ContextType.PERSONAL_COMMUNICATION
            SenderCategory.SPAM_FINANCIAL, SenderCategory.SPAM_PROMOTIONAL -> ContextType.LIKELY_SPAM
            else -> ContextType.UNKNOWN
        }
        
        // Content pattern analysis
        val contentContext = when {
            LEGITIMATE_BANKING_PATTERNS.any { it.matches(cleanMessage) } -> ContextType.BANKING_OFFICIAL
            FAKE_BANKING_PATTERNS.any { it.matches(cleanMessage) } -> ContextType.FAKE_BANKING
            SOCIAL_PATTERNS.any { it.matches(cleanMessage) } -> {
                ContextType.PERSONAL_COMMUNICATION
            }
            PROMOTIONAL_PATTERNS.any { it.matches(cleanMessage) } -> ContextType.PROMOTIONAL
            // Additional personal message patterns
            cleanMessage.contains("anh") || cleanMessage.contains("em") || cleanMessage.contains("chi") || 
            cleanMessage.contains("ban") || cleanMessage.contains("minh") || cleanMessage.contains("toi") -> {
                ContextType.PERSONAL_COMMUNICATION
            }
            else -> ContextType.UNKNOWN
        }
        
        // Combine contexts
        val finalContext = reconcileContexts(senderContext, contentContext)
        val confidence = calculateContextConfidence(senderContext, contentContext, senderInfo.trustLevel)
        
        return ContextScore(
            contextType = finalContext,
            confidence = confidence,
            senderContext = senderContext,
            contentContext = contentContext,
            reasoning = generateContextReasoning(senderContext, contentContext, finalContext)
        )
    }
    
    private fun reconcileContexts(senderContext: ContextType, contentContext: ContextType): ContextType {
        return when {
            // Official sender + legitimate content = trusted
            senderContext == ContextType.BANKING_OFFICIAL && contentContext == ContextType.BANKING_OFFICIAL -> {
                ContextType.BANKING_OFFICIAL
            }
            
            // Suspicious sender + fake banking content = fraud
            senderContext == ContextType.LIKELY_SPAM && contentContext == ContextType.FAKE_BANKING -> {
                ContextType.FINANCIAL_FRAUD
            }
            
            // Unknown sender + fake banking = likely fraud
            (senderContext == ContextType.UNKNOWN || senderContext == ContextType.PERSONAL_COMMUNICATION) 
                    && contentContext == ContextType.FAKE_BANKING -> {
                ContextType.FINANCIAL_FRAUD
            }
            
            // Personal sender + social content = legitimate
            senderContext == ContextType.PERSONAL_COMMUNICATION && contentContext == ContextType.PERSONAL_COMMUNICATION -> {
                ContextType.PERSONAL_COMMUNICATION
            }
            
            // Unknown sender + personal content = likely personal
            senderContext == ContextType.UNKNOWN && contentContext == ContextType.PERSONAL_COMMUNICATION -> {
                ContextType.PERSONAL_COMMUNICATION
            }
            
            // LIKELY_SPAM sender + personal content = personal (override sender context) - MUST BE BEFORE GENERAL LIKELY_SPAM RULE
            senderContext == ContextType.LIKELY_SPAM && contentContext == ContextType.PERSONAL_COMMUNICATION -> {
                ContextType.PERSONAL_COMMUNICATION
            }
            
            // Business + promotional = likely legitimate
            senderContext == ContextType.BUSINESS_COMMUNICATION && contentContext == ContextType.PROMOTIONAL -> {
                ContextType.BUSINESS_COMMUNICATION
            }
            
            // Spam sender + any other content = spam (but not personal)
            senderContext == ContextType.LIKELY_SPAM -> ContextType.LIKELY_SPAM
            
            // Default to content context
            else -> contentContext
        }
    }
    
    private fun calculateContextConfidence(
        senderContext: ContextType,
        contentContext: ContextType,
        trustLevel: TrustLevel
    ): Double {
        val baseConfidence = when {
            senderContext == contentContext -> 0.9  // Perfect match
            senderContext == ContextType.BANKING_OFFICIAL -> 0.95  // Official sender always high
            contentContext == ContextType.FINANCIAL_FRAUD -> 0.85  // Strong fraud indicators
            contentContext == ContextType.PERSONAL_COMMUNICATION -> 0.8  // High confidence for personal messages
            else -> 0.6  // Moderate confidence
        }
        
        // Adjust by trust level
        val trustAdjustment = when (trustLevel) {
            TrustLevel.VERIFIED_OFFICIAL -> 1.1
            TrustLevel.TRUSTED -> 1.05
            TrustLevel.NEUTRAL -> 1.0
            TrustLevel.SUSPICIOUS -> 0.8
            TrustLevel.BLACKLISTED -> 0.5
        }
        
        return (baseConfidence * trustAdjustment).coerceIn(0.1, 1.0)
    }
    
    private fun generateContextReasoning(
        senderContext: ContextType,
        contentContext: ContextType,
        finalContext: ContextType
    ): String {
        return when (finalContext) {
            ContextType.BANKING_OFFICIAL -> "Official bank sender với legitimate banking content"
            ContextType.FINANCIAL_FRAUD -> "Suspicious sender với fake banking patterns"
            ContextType.PERSONAL_COMMUNICATION -> "Personal conversation patterns detected"
            ContextType.BUSINESS_COMMUNICATION -> "Business/promotional communication"
            ContextType.LIKELY_SPAM -> "Spam patterns detected in sender or content"
            else -> "Mixed or unclear context signals"
        }
    }
}
