package com.spamblocker.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast

class QuickActionReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "QuickActionReceiver"
    }
    
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            "BLOCK_SENDER" -> {
                val sender = intent.getStringExtra("SENDER")
                sender?.let { blockSender(context, it) }
            }
            
            "REPORT_FRAUD" -> {
                val sender = intent.getStringExtra("SENDER")
                val message = intent.getStringExtra("MESSAGE")
                if (sender != null && message != null) {
                    reportFraud(context, sender, message)
                }
            }
        }
    }
    
    private fun blockSender(context: Context, sender: String) {
        try {
            val prefs = context.getSharedPreferences("enhanced_spam_blocker", Context.MODE_PRIVATE)
            val blacklist = prefs.getStringSet("blacklisted_senders", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
            blacklist.add(sender)
            prefs.edit().putStringSet("blacklisted_senders", blacklist).apply()
            
            Log.i(TAG, "🚫 Blocked sender: $sender")
            Toast.makeText(context, "🚫 Blocked sender: $sender", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(TAG, "Error blocking sender", e)
            Toast.makeText(context, "Error blocking sender", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun reportFraud(context: Context, sender: String, message: String) {
        try {
            // In a real app, this would report to authorities or fraud database
            Log.i(TAG, "Fraud reported: $sender -> ${message.take(50)}...")
            
            // Save fraud report locally
            val prefs = context.getSharedPreferences("enhanced_spam_blocker", Context.MODE_PRIVATE)
            val fraudReports = prefs.getStringSet("fraud_reports", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
            fraudReports.add("$sender|${System.currentTimeMillis()}|${message.take(100)}")
            prefs.edit().putStringSet("fraud_reports", fraudReports).apply()
            
            Toast.makeText(context, "✅ Fraud reported. Thank you for helping improve security!", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.e(TAG, "Error reporting fraud", e)
            Toast.makeText(context, "Error reporting fraud", Toast.LENGTH_SHORT).show()
        }
    }
}
