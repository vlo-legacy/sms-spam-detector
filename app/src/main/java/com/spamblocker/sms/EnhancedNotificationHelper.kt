package com.spamblocker.sms

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object EnhancedNotificationHelper {
    
    private const val FINANCIAL_FRAUD_CHANNEL = "financial_fraud_channel"
    private const val PHISHING_CHANNEL = "phishing_channel"
    private const val SPAM_CHANNEL = "spam_channel"
    
    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            // High priority channel for financial fraud
            val fraudChannel = NotificationChannel(
                FINANCIAL_FRAUD_CHANNEL,
                "🚨 Financial Fraud Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical alerts for financial fraud attempts"
                setShowBadge(true)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            
            // Medium priority for phishing
            val phishingChannel = NotificationChannel(
                PHISHING_CHANNEL,
                "🎣 Phishing Alerts", 
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for phishing attempts"
                setShowBadge(true)
                enableVibration(true)
            }
            
            // Low priority for general spam
            val spamChannel = NotificationChannel(
                SPAM_CHANNEL,
                "📢 Spam Blocked",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifications for blocked spam messages"
                setShowBadge(false)
            }
            
            notificationManager.createNotificationChannels(listOf(fraudChannel, phishingChannel, spamChannel))
        }
    }
    
    fun showFinancialFraudAlert(
        context: Context,
        sender: String,
        message: String,
        classification: EnhancedClassification
    ) {
        createNotificationChannels(context)
        
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("SHOW_FRAUD_DETAILS", true)
            putExtra("SENDER", sender)
            putExtra("MESSAGE", message)
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
        
        val notification = NotificationCompat.Builder(context, FINANCIAL_FRAUD_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("🚨 FINANCIAL FRAUD BLOCKED")
            .setContentText("Fake banking message from $sender")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                """
                🚨 CRITICAL: Financial fraud attempt blocked!
                
                Sender: $sender
                Type: ${classification.spamType}
                Confidence: ${(classification.confidence * 100).toInt()}%
                
                ⚠️ NEVER provide banking information to this sender
                📞 Contact your bank directly to verify transactions
                
                Message preview: ${message.take(100)}...
                
                Reasoning: ${classification.reasoning}
                """.trimIndent()
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(pendingIntent)
            .setAutoCancel(false) // Keep notification visible
            .setColor(ContextCompat.getColor(context, android.R.color.holo_red_dark))
            .addAction(
                android.R.drawable.ic_dialog_alert,
                "Block Sender",
                createBlockSenderAction(context, sender)
            )
            .addAction(
                android.R.drawable.ic_dialog_info,
                "Report Fraud",
                createReportFraudAction(context, sender, message)
            )
            .build()
        
        with(NotificationManagerCompat.from(context)) {
            notify(("fraud_" + sender.hashCode()).hashCode(), notification)
        }
    }
    
    fun showPhishingAlert(
        context: Context,
        sender: String,
        message: String,
        classification: EnhancedClassification
    ) {
        createNotificationChannels(context)
        
        val notification = NotificationCompat.Builder(context, PHISHING_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🎣 Phishing Attempt Blocked")
            .setContentText("Suspicious message from $sender")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                """
                🎣 Phishing attempt detected and blocked
                
                Sender: $sender
                Confidence: ${(classification.confidence * 100).toInt()}%
                
                🔗 DO NOT click any links in similar messages
                🔐 Never provide personal information
                
                ${classification.recommendations.take(3).joinToString("\n")}
                """.trimIndent()
            ))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setColor(ContextCompat.getColor(context, android.R.color.holo_orange_dark))
            .setAutoCancel(true)
            .build()
        
        with(NotificationManagerCompat.from(context)) {
            notify(("phishing_" + sender.hashCode()).hashCode(), notification)
        }
    }
    
    fun showSpamNotification(
        context: Context,
        sender: String,
        message: String,
        classification: EnhancedClassification
    ) {
        createNotificationChannels(context)
        
        val notification = NotificationCompat.Builder(context, SPAM_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("📢 Spam Message Blocked")
            .setContentText("From: $sender")
            .setStyle(NotificationCompat.InboxStyle()
                .addLine("Type: ${classification.spamType}")
                .addLine("Confidence: ${(classification.confidence * 100).toInt()}%")
                .addLine("Sender: ${classification.senderInfo.type} (${classification.senderInfo.trustLevel})")
                .addLine("Message: ${message.take(80)}...")
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(ContextCompat.getColor(context, android.R.color.darker_gray))
            .setAutoCancel(true)
            .build()
        
        with(NotificationManagerCompat.from(context)) {
            notify(("spam_" + sender.hashCode()).hashCode(), notification)
        }
    }
    
    private fun createBlockSenderAction(context: Context, sender: String): PendingIntent {
        val intent = Intent(context, QuickActionReceiver::class.java).apply {
            action = "BLOCK_SENDER"
            putExtra("SENDER", sender)
        }
        return PendingIntent.getBroadcast(
            context, sender.hashCode(), intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
    }
    
    private fun createReportFraudAction(context: Context, sender: String, message: String): PendingIntent {
        val intent = Intent(context, QuickActionReceiver::class.java).apply {
            action = "REPORT_FRAUD"
            putExtra("SENDER", sender)
            putExtra("MESSAGE", message)
        }
        return PendingIntent.getBroadcast(
            context, (sender + message).hashCode(), intent,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
    }
}
