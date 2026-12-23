package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.JobRequest
import com.example.data.ServiceProvider
import com.example.data.TradeCategory

/**
 * Launches zero-permission Android Intents for SMS (`smsto:`) and WhatsApp (`https://wa.me/`)
 * so customers and providers can share job request and acceptance notifications directly.
 */
object MessagingHelper {

    /**
     * Strips formatting characters, retaining digits (and leading '+' for SMS).
     */
    fun normalizeForSms(rawPhone: String): String =
        rawPhone.trim().filter { it.isDigit() || it == '+' }

    /**
     * WhatsApp `wa.me` expects digits only (with country code, no '+', spaces, or dashes).
     */
    fun normalizeForWhatsApp(rawPhone: String): String =
        rawPhone.trim().filter { it.isDigit() }

    fun openSms(context: Context, phone: String, message: String) {
        val number = normalizeForSms(phone)
        val uri = if (number.isNotBlank()) Uri.parse("smsto:$number") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No SMS app found on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWhatsApp(context: Context, phone: String, message: String) {
        val digits = normalizeForWhatsApp(phone)
        val encoded = Uri.encode(message)
        val url = if (digits.isNotBlank()) {
            "https://wa.me/$digits?text=$encoded"
        } else {
            "https://api.whatsapp.com/send?text=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "WhatsApp is not installed on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    fun buildRequestReceivedMessage(
        provider: ServiceProvider,
        trade: TradeCategory,
        customerName: String,
        customerPhone: String,
        title: String,
        description: String,
        address: String,
        preferredDate: String,
        preferredTime: String,
    ): String = buildString {
        appendLine("Hi ${provider.businessName}, new job request via FixMate!")
        appendLine("Service: ${trade.label}")
        appendLine("Job: ${title.trim()}")
        appendLine("Details: ${description.trim()}")
        appendLine("Date: $preferredDate ($preferredTime)")
        appendLine("Location: ${address.trim()}")
        append("From: ${customerName.trim()}")
        if (customerPhone.isNotBlank()) append(" (${customerPhone.trim()})")
        appendLine()
        append("Please accept or decline in FixMate.")
    }

    fun buildRequestReceivedMessageFromJob(job: JobRequest): String = buildString {
        appendLine("Hi ${job.providerName}, following up on my FixMate request:")
        appendLine("Service: ${job.tradeCategory.label}")
        appendLine("Job: ${job.title}")
        appendLine("When: ${job.preferredDate} • ${job.preferredTime}")
        appendLine("Location: ${job.address}")
        if (job.customerPhone.isNotBlank()) appendLine("Contact: ${job.customerPhone}")
        append("Please confirm in FixMate.")
    }

    fun buildRequestAcceptedMessage(job: JobRequest, providerNote: String): String = buildString {
        appendLine("Hi ${job.customerName}, your FixMate job request has been ACCEPTED!")
        appendLine("Provider: ${job.providerName} (${job.tradeCategory.label})")
        appendLine("Job: ${job.title}")
        appendLine("Schedule: ${job.preferredDate} • ${job.preferredTime}")
        appendLine("Location: ${job.address}")
        val cleanNote = providerNote.ifBlank { job.providerNote }.trim()
        if (cleanNote.isNotBlank()) {
            appendLine("Note: $cleanNote")
        }
        append("Pricing depends on the nature of work and time required.")
    }

    fun buildRequestDeclinedMessage(job: JobRequest, providerNote: String): String = buildString {
        appendLine("Hi ${job.customerName}, sorry I am unable to take your FixMate request right now.")
        appendLine("Job: ${job.title}")
        val cleanNote = providerNote.ifBlank { job.providerNote }.trim()
        if (cleanNote.isNotBlank()) {
            appendLine("Note: $cleanNote")
        }
        append("You can explore other available pros on FixMate.")
    }
}
