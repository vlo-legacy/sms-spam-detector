package com.spamblocker.sms

// ====================================================================
// ENHANCED DATA CLASSES cho Enhanced Classification
// ====================================================================

data class SenderInfo(
    val number: String,
    val type: SenderType,
    val trustLevel: TrustLevel,
    val verifiedName: String? = null,
    val category: SenderCategory? = null,
    val lastUpdated: Long = System.currentTimeMillis()
)

enum class SenderType {
    SHORTCODE,          // 4-6 digit official codes (8028, 8729)
    MOBILE,             // Regular mobile numbers (09xx, 08xx)
    LANDLINE,           // Landline numbers (024xxx)
    INTERNATIONAL,      // +84, +1, etc.
    UNKNOWN             // Cannot determine
}

enum class TrustLevel {
    VERIFIED_OFFICIAL,  // Verified bank/service shortcodes
    TRUSTED,            // Known legitimate senders
    NEUTRAL,            // Unknown but not suspicious
    SUSPICIOUS,         // Patterns suggest spam
    BLACKLISTED         // Confirmed spam senders
}

enum class SenderCategory {
    BANK_OFFICIAL,      // ACB, VCB, TCB official
    TELECOM_OFFICIAL,   // Viettel, VNPT, Mobifone
    ECOMMERCE,          // Shopee, Lazada, Tiki
    DELIVERY,           // Grab, Gojek, shipping
    GOVERNMENT,         // Tax, social services
    BUSINESS,           // Companies, services
    PERSONAL,           // Individual contacts
    SPAM_FINANCIAL,     // Fake banking
    SPAM_PROMOTIONAL,   // Unwanted ads
    SPAM_PHISHING       // Malicious content
}

data class EnhancedClassification(
    val isSpam: Boolean,
    val spamType: SpamType?,
    val confidence: Double,
    val contentScore: Double,
    val senderScore: Double,
    val contextScore: Double,
    val finalScore: Double,
    val reasoning: String,
    val matchedTerms: List<String>,
    val senderInfo: SenderInfo,
    val processingTimeMs: Long,
    val recommendations: List<String> = emptyList()
)

enum class SpamType {
    FINANCIAL_FRAUD,    // Fake banking messages
    PROMOTIONAL_SPAM,   // Unwanted advertisements
    PHISHING,           // Malicious links/data theft
    SCAM,              // General scam attempts
    HARASSMENT,        // Repeated unwanted messages
    NOT_SPAM           // Legitimate message
}

enum class ContextType {
    BANKING_OFFICIAL,
    FAKE_BANKING,
    FINANCIAL_FRAUD,
    PERSONAL_COMMUNICATION,
    BUSINESS_COMMUNICATION,
    PROMOTIONAL,
    LIKELY_SPAM,
    UNKNOWN
}

data class ContextScore(
    val contextType: ContextType,
    val confidence: Double,
    val senderContext: ContextType,
    val contentContext: ContextType,
    val reasoning: String
)

data class ClassificationDecision(
    val isSpam: Boolean,
    val spamType: SpamType,
    val confidence: Double,
    val reasoning: String
)
