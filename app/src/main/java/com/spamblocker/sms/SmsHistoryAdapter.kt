package com.spamblocker.sms

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*

class SmsHistoryAdapter(
    private var smsRecords: List<EnhancedSmsRecord> = emptyList(),
    private val onItemClick: (EnhancedSmsRecord) -> Unit = {}
) : RecyclerView.Adapter<SmsHistoryAdapter.SmsViewHolder>() {

    private val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    class SmsViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val senderText: TextView = itemView.findViewById(R.id.senderText)
        val statusText: TextView = itemView.findViewById(R.id.statusText)
        val timeText: TextView = itemView.findViewById(R.id.timeText)
        val messageText: TextView = itemView.findViewById(R.id.messageText)
        val scoreText: TextView = itemView.findViewById(R.id.scoreText)
        val confidenceText: TextView = itemView.findViewById(R.id.confidenceText)
        val processingTimeText: TextView = itemView.findViewById(R.id.processingTimeText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SmsViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sms_history, parent, false)
        return SmsViewHolder(view)
    }

    override fun onBindViewHolder(holder: SmsViewHolder, position: Int) {
        val smsRecord = smsRecords[position]
        android.util.Log.d("SmsHistoryAdapter", "Binding item $position: ${smsRecord.sender} - ${smsRecord.message}")
        
        // Set basic info
        holder.senderText.text = smsRecord.sender
        holder.messageText.text = smsRecord.message
        holder.timeText.text = dateFormat.format(Date(smsRecord.timestamp))
        
        // Set status with color coding
        if (smsRecord.isSpam) {
            holder.statusText.text = "SPAM"
            holder.statusText.setTextColor(holder.itemView.context.getColor(R.color.spam_text))
            holder.itemView.setBackgroundColor(holder.itemView.context.getColor(R.color.spam_background))
        } else {
            holder.statusText.text = "HAM"
            holder.statusText.setTextColor(holder.itemView.context.getColor(R.color.ham_text))
            holder.itemView.setBackgroundColor(holder.itemView.context.getColor(R.color.ham_background))
        }
        
        // Set metrics
            holder.scoreText.text = "Score: ${String.format("%.2f", smsRecord.finalScore)}"
        holder.confidenceText.text = "${(smsRecord.confidence * 100).toInt()}%"
        holder.processingTimeText.text = "${smsRecord.processingTimeMs}ms"
        
        // Set click listener
        holder.itemView.setOnClickListener {
            onItemClick(smsRecord)
        }
    }

    override fun getItemCount(): Int = smsRecords.size

    fun updateData(newSmsRecords: List<EnhancedSmsRecord>) {
        android.util.Log.d("SmsHistoryAdapter", "Updating data with ${newSmsRecords.size} records")
        smsRecords = newSmsRecords
        notifyDataSetChanged()
        android.util.Log.d("SmsHistoryAdapter", "Data updated, itemCount: ${itemCount}")
    }
}
