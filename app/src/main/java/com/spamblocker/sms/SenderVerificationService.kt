package com.spamblocker.sms

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

class SenderVerificationService(private val context: Context) {
    
    companion object {
        private const val TAG = "SenderVerification"
        
        // Official Vietnamese bank shortcodes
        private val OFFICIAL_BANK_SHORTCODES = mapOf(
            "ACB" to "Asia Commercial Bank",
            "8028" to "Asia Commercial Bank", 
            "8729" to "Asia Commercial Bank",
            "VCB" to "Vietcombank",
            "8029" to "Vietcombank",
            "VIETCOMBANK" to "Vietcombank",
            "TCB" to "Techcombank", 
            "8030" to "Techcombank",
            "TECHCOMBANK" to "Techcombank",
            "VIB" to "Vietnam International Bank",
            "8031" to "Vietnam International Bank",
            "MB" to "Military Bank",
            "8032" to "Military Bank",
            "BIDV" to "Bank for Investment and Development",
            "8033" to "Bank for Investment and Development",
            "AGRIBANK" to "Agribank",
            "8034" to "Agribank",
            "SACOMBANK" to "Sacombank",
            "8035" to "Sacombank",
            "VPBANK" to "VP Bank",
            "8036" to "VP Bank"
        )
        
        // Official telecom shortcodes
        private val OFFICIAL_TELECOM_SHORTCODES = mapOf(
            "VIETTEL" to "Viettel",
            "8x77" to "Viettel",
            "191" to "Viettel",
            "VINAPHONE" to "Vinaphone", 
            "8x68" to "Vinaphone",
            "192" to "Vinaphone",
            "MOBIFONE" to "Mobifone",
            "8x90" to "Mobifone", 
            "193" to "Mobifone",
            "VIETNAMOBILE" to "Vietnamobile",
            "8x92" to "Vietnamobile"
        )
        
        // E-commerce platforms
        private val OFFICIAL_ECOMMERCE_SHORTCODES = mapOf(
            "SHOPEE" to "Shopee",
            "8009" to "Shopee",
            "LAZADA" to "Lazada",
            "8086" to "Lazada", 
            "TIKI" to "Tiki",
            "8058" to "Tiki",
            "SENDO" to "Sendo"
        )
        
        // Common spam sender patterns
        private val SPAM_PATTERNS = listOf(
            Regex("^\\+84[0-9]{9,10}$"),      // International format from Vietnam
            Regex("^84[0-9]{9,10}$"),         // Vietnam country code
            Regex("^[0-9]{10,12}$"),          // Random long numbers
            Regex(".*[Ff][Rr][Ee][Ee].*"),    // Contains "free"
            Regex(".*[Ww][Ii][Nn].*"),        // Contains "win"
        )
    }
    
    // Cache for sender verification results
    private val senderCache = ConcurrentHashMap<String, SenderInfo>()
    
    suspend fun verifySender(senderNumber: String): SenderInfo {
        // Check cache first
        senderCache[senderNumber]?.let { cached ->
            if (System.currentTimeMillis() - cached.lastUpdated < 24 * 60 * 60 * 1000) { // 24h cache
                return cached
            }
        }
        
        return withContext(Dispatchers.IO) {
            val senderInfo = analyzeSender(senderNumber)
            senderCache[senderNumber] = senderInfo
            senderInfo
        }
    }
    
    private fun analyzeSender(sender: String): SenderInfo {
        val cleanSender = sender.trim().uppercase()
        
        // Check official bank shortcodes
        OFFICIAL_BANK_SHORTCODES[cleanSender]?.let { bankName ->
            return SenderInfo(
                number = sender,
                type = SenderType.SHORTCODE,
                trustLevel = TrustLevel.VERIFIED_OFFICIAL,
                verifiedName = bankName,
                category = SenderCategory.BANK_OFFICIAL
            )
        }
        
        // Check official telecom shortcodes
        OFFICIAL_TELECOM_SHORTCODES[cleanSender]?.let { telecomName ->
            return SenderInfo(
                number = sender,
                type = SenderType.SHORTCODE,
                trustLevel = TrustLevel.VERIFIED_OFFICIAL,
                verifiedName = telecomName,
                category = SenderCategory.TELECOM_OFFICIAL
            )
        }
        
        // Check e-commerce shortcodes
        OFFICIAL_ECOMMERCE_SHORTCODES[cleanSender]?.let { ecommerceName ->
            return SenderInfo(
                number = sender,
                type = SenderType.SHORTCODE,
                trustLevel = TrustLevel.TRUSTED,
                verifiedName = ecommerceName,
                category = SenderCategory.ECOMMERCE
            )
        }
        
        // Analyze number patterns
        return when {
            // Short codes (official services)
            cleanSender.matches(Regex("^[0-9]{3,6}$")) -> {
                SenderInfo(
                    number = sender,
                    type = SenderType.SHORTCODE,
                    trustLevel = TrustLevel.NEUTRAL, // Unknown shortcode
                    category = SenderCategory.BUSINESS
                )
            }
            
            // Vietnamese mobile numbers (including 09xx)
            cleanSender.matches(Regex("^(\\+84|84|0)(3|5|7|8|9)[0-9]{8,9}$")) -> {
                val trustLevel = when {
                    isSpamPattern(cleanSender) -> TrustLevel.SUSPICIOUS
                    else -> TrustLevel.NEUTRAL // Always NEUTRAL for mobile numbers unless spam pattern
                }
                
                SenderInfo(
                    number = sender,
                    type = SenderType.MOBILE,
                    trustLevel = trustLevel,
                    category = if (trustLevel == TrustLevel.SUSPICIOUS) SenderCategory.SPAM_FINANCIAL else SenderCategory.PERSONAL
                )
            }
            
            // Landline numbers
            cleanSender.matches(Regex("^(\\+84|84|0)(2[0-9])[0-9]{8}$")) -> {
                SenderInfo(
                    number = sender,
                    type = SenderType.LANDLINE,
                    trustLevel = TrustLevel.NEUTRAL,
                    category = SenderCategory.BUSINESS
                )
            }
            
            // International numbers
            cleanSender.startsWith("+") || cleanSender.matches(Regex("^[0-9]{10,15}$")) -> {
                SenderInfo(
                    number = sender,
                    type = SenderType.INTERNATIONAL,
                    trustLevel = TrustLevel.SUSPICIOUS, // International SMS often spam
                    category = SenderCategory.SPAM_PROMOTIONAL
                )
            }
            
            else -> {
                SenderInfo(
                    number = sender,
                    type = SenderType.UNKNOWN,
                    trustLevel = TrustLevel.SUSPICIOUS,
                    category = SenderCategory.SPAM_PROMOTIONAL
                )
            }
        }
    }
    
    private fun isSpamPattern(sender: String): Boolean {
        return SPAM_PATTERNS.any { pattern -> sender.matches(pattern) }
    }
    
    fun getSenderTrustScore(senderInfo: SenderInfo): Double {
        return when (senderInfo.trustLevel) {
            TrustLevel.VERIFIED_OFFICIAL -> 5.0  // Highest trust
            TrustLevel.TRUSTED -> 4.0           // High trust
            TrustLevel.NEUTRAL -> 2.5           // Neutral
            TrustLevel.SUSPICIOUS -> 1.0        // Low trust
            TrustLevel.BLACKLISTED -> 0.0       // No trust
        }
    }
}
