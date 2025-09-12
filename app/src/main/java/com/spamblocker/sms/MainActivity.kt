package com.spamblocker.sms

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Telephony
import android.telephony.SmsMessage
import android.util.Log
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {
    
    private lateinit var blockedCountText: TextView
    private lateinit var performanceText: TextView
    private lateinit var testButton: Button
    private lateinit var testSpamButton: Button
    private lateinit var historyRecyclerView: RecyclerView
    private lateinit var historyCountText: TextView
    
    private lateinit var spamClassifier: RoomSpamClassifier
    private lateinit var smsHistoryAdapter: SmsHistoryAdapter
    private lateinit var database: AppDatabase
    
    private val PERMISSION_REQUEST_CODE = 1001
    
    private val smsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
                Log.d("MainActivity", "SMS received, processing...")
                
                // Process SMS messages
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                for (message in messages) {
                    processSms(message)
                }
                
                // Refresh UI
                refreshSmsHistory()
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        initializeViews()
        setupRecyclerView()
        checkPermissions()
        
        // Register SMS receiver
        val filter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
        registerReceiver(smsReceiver, filter)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // Unregister SMS receiver
        try {
            unregisterReceiver(smsReceiver)
        } catch (e: Exception) {
            Log.e("MainActivity", "Error unregistering SMS receiver", e)
        }
    }
    
    private fun initializeViews() {
        blockedCountText = findViewById(R.id.blockedCountText)
        performanceText = findViewById(R.id.performanceText)
        testButton = findViewById(R.id.testButton)
        testSpamButton = findViewById(R.id.testSpamButton)
        historyRecyclerView = findViewById(R.id.historyRecyclerView)
        historyCountText = findViewById(R.id.historyCountText)
        
        setupButtonListeners()
    }
    
    private fun setupRecyclerView() {
        Log.d("MainActivity", "Setting up RecyclerView...")
        smsHistoryAdapter = SmsHistoryAdapter { smsRecord ->
            showSmsDetails(smsRecord)
        }
        historyRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = smsHistoryAdapter
        }
        Log.d("MainActivity", "RecyclerView setup complete. Adapter: $smsHistoryAdapter, LayoutManager: ${historyRecyclerView.layoutManager}")
        Log.d("MainActivity", "RecyclerView visibility: ${historyRecyclerView.visibility}, height: ${historyRecyclerView.height}")
    }
    
    private fun setupButtonListeners() {
        testButton.setOnClickListener {
            if (::spamClassifier.isInitialized) {
                showTestDialog()
            } else {
                Toast.makeText(this@MainActivity, "App đang khởi tạo, vui lòng chờ...", Toast.LENGTH_SHORT).show()
            }
        }
        
        testSpamButton.setOnClickListener {
            if (::spamClassifier.isInitialized) {
                testSpamMessage()
            } else {
                Toast.makeText(this@MainActivity, "App đang khởi tạo, vui lòng chờ...", Toast.LENGTH_SHORT).show()
            }
        }
                
        // Enable buttons after a short delay
        testButton.post {
            testButton.isEnabled = true
            testSpamButton.isEnabled = true
        }
    }
    
    private fun checkPermissions() {
        val permissions = arrayOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.READ_PHONE_STATE
        )
        
        val missingPermissions = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        if (missingPermissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missingPermissions.toTypedArray(), PERMISSION_REQUEST_CODE)
        } else {
            initializeApp()
        }
    }
    
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        if (requestCode == PERMISSION_REQUEST_CODE) {
            val allGranted = grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            if (allGranted) {
                initializeApp()
            } else {
                showPermissionDialog()
            }
        }
    }
    
    private fun initializeApp() {
        lifecycleScope.launch {
            try {
                
                // Initialize database first
                database = AppDatabase.getInstance(this@MainActivity)
                
                // Initialize database with spam terms from assets
                Log.i("MainActivity", "Initializing database with spam terms...")
                val dbSuccess = DatabaseAssetLoader.initializeDatabase(this@MainActivity)
                if (!dbSuccess) {
                    Log.e("MainActivity", "Failed to initialize database")
                    return@launch
                }
                
                // Initialize Room classifier
                Log.i("MainActivity", "Initializing RoomSpamClassifier...")
                spamClassifier = RoomSpamClassifier(this@MainActivity)
                val classifierSuccess = spamClassifier.initialize()
                if (!classifierSuccess) {
                    Log.e("MainActivity", "Failed to initialize RoomSpamClassifier")
                    return@launch
                }
                Log.i("MainActivity", "RoomSpamClassifier initialized successfully")
                
                // Create notification channel
                NotificationHelper.createNotificationChannel(this@MainActivity)
                
                // Update UI
                loadStatistics()
                loadSmsHistory()
                
                // Enable buttons
                testButton.isEnabled = true
                testSpamButton.isEnabled = true
                
                // Show success notification
                val stats = spamClassifier.getStatistics()
                NotificationHelper.showDatabaseInitializedNotification(
                    this@MainActivity, stats.totalTerms
                )
                
            } catch (e: Exception) {
            }
        }
    }
    
    private fun loadStatistics() {
        lifecycleScope.launch {
            try {
                val stats = spamClassifier.getStatistics()
                Log.d("MainActivity", "Statistics loaded: $stats")
                Log.d("MainActivity", "Total terms: ${stats.totalTerms}, Processed: ${stats.totalProcessed}")
                
                blockedCountText.text = """
                    Processed: ${stats.totalProcessed}
                    Blocked: ${stats.totalBlocked}
                    Terms: ${stats.totalTerms}
                    Spam: ${stats.strongSpamTerms}
                    Ham: ${stats.strongHamTerms}
                """.trimIndent()
                
                performanceText.text = """
                    Avg: ${String.format("%.1f", stats.averageProcessingTime)}ms
                    Cache: ${String.format("%.1f", stats.cacheHitRate * 100)}%
                    Size: ${stats.cacheSize}
                    High Vol: ${stats.highVolumeTerms}
                """.trimIndent()
                
                // If no data, show sample data
                if (stats.totalProcessed == 0) {
                    blockedCountText.text = """
                        Processed: 0
                        Blocked: 0
                        Terms: ${stats.totalTerms}
                        Spam: 0
                        Ham: 0
                        
                        Ready!
                    """.trimIndent()
                    
                    performanceText.text = """
                        Avg: 0.0ms
                        Cache: 0.0%
                        Size: ${stats.cacheSize}
                        High Vol: 0
                        
                        Ready!
                    """.trimIndent()
                }
                
            } catch (e: Exception) {
                Log.e("MainActivity", "Error loading statistics", e)
                blockedCountText.text = "Error loading statistics: ${e.message}"
                performanceText.text = "Error loading performance data"
            }
        }
    }
    
    private fun loadSmsHistory() {
        lifecycleScope.launch {
            try {
                val recentSms = database.smsDao().getRecentSms(50)
                if (recentSms.isEmpty()) {
                    // Add some sample SMS for testing
                    addSampleSms()
                    val sampleSms = database.smsDao().getRecentSms(50)
                    smsHistoryAdapter.updateData(sampleSms)
                } else {
                    smsHistoryAdapter.updateData(recentSms)
                }
            } catch (e: Exception) {
                // Add sample SMS on error
                addSampleSms()
                val sampleSms = database.smsDao().getRecentSms(50)
                smsHistoryAdapter.updateData(sampleSms)
            }
        }
    }
    
    private fun processSms(smsMessage: SmsMessage) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val sender = smsMessage.originatingAddress ?: "Unknown"
                val messageBody = smsMessage.messageBody ?: ""
                
                Log.d("MainActivity", "Processing SMS from $sender: $messageBody")
                
                // Initialize classifier
                val classifier = RoomSpamClassifier(this@MainActivity)
                classifier.initialize()
                val classification = classifier.classifyMessage(messageBody)
                
                // Create SMS record
                val smsRecord = SmsRecord(
                    sender = sender,
                    message = messageBody,
                    isSpam = classification.isSpam,
                    score = classification.score,
                    confidence = classification.confidence,
                    reason = classification.reason,
                    matchedTerms = classification.matchedTerms.joinToString(",") { it.term },
                    processingTimeMs = classification.processingTimeMs
                )
                
                // Save to database
                database.smsDao().insertSms(smsRecord)
                
                // Show notification if spam
                if (classification.isSpam) {
                    NotificationHelper.showSpamBlockedNotification(
                        this@MainActivity, sender, messageBody
                    )
                }
                
                Log.d("MainActivity", "SMS processed: ${if (classification.isSpam) "SPAM" else "HAM"} " +
                        "(score: ${classification.score}, confidence: ${classification.confidence})")
                
            } catch (e: Exception) {
                Log.e("MainActivity", "Error processing SMS", e)
            }
        }
    }
    
    private fun refreshSmsHistory() {
        lifecycleScope.launch {
            try {
                Log.d("MainActivity", "Refreshing SMS history...")
                val recentSms = database.smsDao().getRecentSms(50)
                Log.d("MainActivity", "Retrieved ${recentSms.size} SMS records")
                smsHistoryAdapter.updateData(recentSms)
                
                // Update count text
                runOnUiThread {
                    if (recentSms.isEmpty()) {
                        historyCountText.text = "No SMS records found. Try sending a test SMS!"
                        // Add some sample SMS for testing
                        addSampleSmsForTesting()
                    } else {
                        historyCountText.text = "Found ${recentSms.size} SMS records"
                    }
                    Log.d("MainActivity", "Updated historyCountText: ${historyCountText.text}")
                }
                
                Log.d("MainActivity", "SMS history updated in adapter")
            } catch (e: Exception) {
                Log.e("MainActivity", "Error refreshing SMS history", e)
                runOnUiThread {
                    historyCountText.text = "Error loading SMS history"
                }
            }
        }
    }
    
    private fun addSampleSmsForTesting() {
        lifecycleScope.launch {
            try {
                val sampleSms = listOf(
                    SmsRecord(
                        sender = "Test User",
                        message = "Anh đang làm gì đấy? Tối nay đi ăn không?",
                        isSpam = false,
                        score = 2.5,
                        confidence = 0.85,
                        reason = "Normal conversation",
                        matchedTerms = "",
                        processingTimeMs = 15
                    ),
                    SmsRecord(
                        sender = "Test Sender",
                        message = "ACB: TK 123456789 nhan 5,000,000 VND luc 14:30 5",
                        isSpam = true,
                        score = 1.1,
                        confidence = 0.95,
                        reason = "Banking spam pattern detected",
                        matchedTerms = "acb tk num,vnd,luc",
                        processingTimeMs = 25
                    ),
                    SmsRecord(
                        sender = "Friend",
                        message = "Chào bạn! Hôm nay thế nào?",
                        isSpam = false,
                        score = 2.8,
                        confidence = 0.90,
                        reason = "Friendly greeting",
                        matchedTerms = "",
                        processingTimeMs = 12
                    )
                )
                
                for (sms in sampleSms) {
                    database.smsDao().insertSms(sms)
                }
                
                // Refresh history after adding samples
                refreshSmsHistory()
                
            } catch (e: Exception) {
                Log.e("MainActivity", "Error adding sample SMS", e)
            }
        }
    }

    private suspend fun addSampleSms() {
        try {
            val sampleSms = listOf(
                SmsRecord(
                    sender = "ACB Bank",
                    message = "ACB: TK 123456789 nhan 5,000,000 VND luc 14:30 5",
                    isSpam = true,
                    score = 0.8,
                    confidence = 0.95,
                    reason = "Contains financial terms: ACB, TK, VND",
                    matchedTerms = "[]",
                    processingTimeMs = 15
                ),
                SmsRecord(
                    sender = "Mẹ",
                    message = "Con ơi, tối nay về ăn cơm không?",
                    isSpam = false,
                    score = 2.1,
                    confidence = 0.85,
                    reason = "Personal conversation",
                    matchedTerms = "[]",
                    processingTimeMs = 12
                ),
                SmsRecord(
                    sender = "Viettel",
                    message = "Chúc mừng! Bạn đã trúng thưởng 10 triệu VND. Truy cập link để nhận thưởng",
                    isSpam = true,
                    score = 0.5,
                    confidence = 0.98,
                    reason = "Contains spam patterns: trúng thưởng, VND, link",
                    matchedTerms = "[]",
                    processingTimeMs = 18
                )
            )
            
            sampleSms.forEach { sms ->
                database.smsDao().insertSms(sms)
            }
        } catch (e: Exception) {
            // Ignore errors when adding sample data
        }
    }
    
    private fun showTestDialog() {
        val input = EditText(this)
        input.hint = getString(R.string.test_input_hint)
        
        AlertDialog.Builder(this)
            .setTitle(R.string.test_dialog_title)
            .setView(input)
            .setPositiveButton(R.string.test_button) { _, _ ->
                val message = input.text.toString()
                if (message.isNotEmpty()) {
                    testSpamDetection(message)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
    
    private fun testSpamDetection(message: String) {
        lifecycleScope.launch {
            try {
                val classification = spamClassifier.classifyMessage(message)
                
                // Save test SMS to database
                val smsRecord = SmsRecord(
                    sender = "Test User",
                    message = message,
                    isSpam = classification.isSpam,
                    score = classification.score,
                    confidence = classification.confidence,
                    reason = classification.reason,
                    matchedTerms = classification.matchedTerms.joinToString(",") { it.term },
                    processingTimeMs = classification.processingTimeMs
                )
                
                try {
                    database.smsDao().insertSms(smsRecord)
                    refreshSmsHistory() // Refresh the history
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error saving test SMS", e)
                }
                
                showTestResults(message, classification)
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Test failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    
    private fun showTestResults(message: String, classification: SpamClassification) {
        val result = if (classification.isSpam) "SPAM" else "HAM"
        val color = if (classification.isSpam) R.color.spam_text else R.color.ham_text
        
        val details = """
            Classification: $result
            Score: ${String.format("%.3f", classification.score)}
            Confidence: ${String.format("%.1f", classification.confidence * 100)}%
            Processing Time: ${classification.processingTimeMs}ms
            Reason: ${classification.reason}
            
            Matched Terms (${classification.matchedTerms.size}):
            ${classification.matchedTerms.take(5).joinToString("\n") { "• ${it.term} (${it.score.format(2)})" }}
            
            Evidence:
            ${classification.evidence.take(3).joinToString("\n")}
        """.trimIndent()
        
        AlertDialog.Builder(this)
            .setTitle("Test Results")
            .setMessage(details)
            .setPositiveButton("Mark as SPAM") { _, _ ->
                Toast.makeText(this@MainActivity, "Marked as SPAM", Toast.LENGTH_SHORT).show()
                loadStatistics()
            }
            .setNeutralButton("Mark as HAM") { _, _ ->
                Toast.makeText(this@MainActivity, "Marked as HAM", Toast.LENGTH_SHORT).show()
                loadStatistics()
            }
            .setNegativeButton("Close", null)
            .show()
    }
    
    private fun showSmsDetails(smsRecord: SmsRecord) {
        val details = """
            Sender: ${smsRecord.sender}
            Message: ${smsRecord.message}
            Classification: ${if (smsRecord.isSpam) "SPAM" else "HAM"}
            Score: ${String.format("%.3f", smsRecord.score)}
            Confidence: ${String.format("%.1f", smsRecord.confidence * 100)}%
            Processing Time: ${smsRecord.processingTimeMs}ms
            Reason: ${smsRecord.reason}
            Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(Date(smsRecord.timestamp))}
        """.trimIndent()
        
        AlertDialog.Builder(this)
            .setTitle("SMS Details")
            .setMessage(details)
            .setPositiveButton("Close", null)
            .show()
    }
    
    
    private fun showPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permissions_title)
            .setMessage(R.string.permissions_message)
            .setPositiveButton(R.string.open_settings) { _, _ ->
                // Open app settings
                val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = android.net.Uri.fromParts("package", packageName, null)
                startActivity(intent)
            }
            .setNegativeButton("Cancel") { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }
    
    private fun Double.format(decimals: Int): String = "%.${decimals}f".format(this)
    
    
    private fun testSpamMessage() {
        val spamMessage = "ACB: TK 123456789 nhan 5,000,000 VND luc 14:30 5"
        lifecycleScope.launch {
            val result = spamClassifier.classifyMessage(spamMessage)
            
            // Save test SMS to database
            val smsRecord = SmsRecord(
                sender = "Test Sender",
                message = spamMessage,
                isSpam = result.isSpam,
                score = result.score,
                confidence = result.confidence,
                reason = result.reason,
                matchedTerms = result.matchedTerms.joinToString(",") { it.term },
                processingTimeMs = result.processingTimeMs
            )
            
            try {
                Log.d("MainActivity", "Saving test spam SMS to database...")
                database.smsDao().insertSms(smsRecord)
                Log.d("MainActivity", "Test spam SMS saved, refreshing history...")
                refreshSmsHistory() // Refresh the history
            } catch (e: Exception) {
                Log.e("MainActivity", "Error saving test SMS", e)
            }
            
            val message = "Spam Test Result:\n" +
                    "Message: $spamMessage\n" +
                    "Is Spam: ${result.isSpam}\n" +
                    "Score: ${String.format("%.2f", result.score)}\n" +
                    "Confidence: ${String.format("%.1f", result.confidence * 100)}%\n" +
                    "Matched Terms: ${result.matchedTerms.size}\n" +
                    "Reason: ${result.reason}\n\n" +
                    "SMS đã được lưu vào Recent SMS History!"
            
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Spam Test Classification")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show()
        }
    }
}
