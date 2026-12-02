package com.example.util

import android.content.Intent
import android.net.Uri
import com.example.data.models.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WhatsAppBotResult(
    val intent: WhatsAppRequestIntent,
    val matchedPatient: Patient?,
    val replyText: String,
    val recommendedDoctor: ClinicUser? = null,
    val recommendedSlot: String? = null
)

/**
 * WhatsAppAdapter manages per-clinic integration with the official Meta WhatsApp Business Cloud API v20.0
 * and direct Click-to-Chat (wa.me) links for Android devices.
 *
 * Multi-Tenant SaaS Design:
 * - Zero vendor/seller credentials are baked into BuildConfig.
 * - Each clinic/doctor configures their own clinic WhatsApp phone number and optional Meta Cloud API
 *   credentials inside the app (saved per clinic workspace).
 */
object WhatsAppAdapter {

    const val META_GRAPH_API_VERSION = "v20.0"
    const val META_GRAPH_BASE_URL = "https://graph.facebook.com/$META_GRAPH_API_VERSION"

    @Volatile var metaAccessToken: String? = null
    @Volatile var metaPhoneNumberId: String? = null
    @Volatile var metaWabaId: String? = null
    @Volatile var traiDltRegistrationId: String? = null

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun applyClinicConfig(
        phoneNumberId: String,
        wabaId: String = "",
        accessToken: String
    ) {
        metaPhoneNumberId = phoneNumberId.trim().ifBlank { null }
        metaWabaId = wabaId.trim().ifBlank { null }
        metaAccessToken = accessToken.trim().ifBlank { null }
    }

    fun clearRuntimeCredentials() {
        metaPhoneNumberId = null
        metaWabaId = null
        metaAccessToken = null
    }

    fun effectiveAccessToken(): String = metaAccessToken?.trim().orEmpty()
    fun effectivePhoneNumberId(): String = metaPhoneNumberId?.trim().orEmpty()
    fun effectiveWabaId(): String = metaWabaId?.trim().orEmpty()

    fun isMetaApiConfigured(): Boolean {
        return effectiveAccessToken().isNotBlank() && effectivePhoneNumberId().isNotBlank()
    }

    fun getGatewayMode(): GatewayMode {
        return if (isMetaApiConfigured()) GatewayMode.VERIFIED_LIVE else GatewayMode.PENDING_CREDENTIALS
    }

    /**
     * Dispatches a real text message via the active clinic's own Meta WhatsApp Business Cloud API v20.0.
     * Fails cleanly if that clinic hasn't connected Meta credentials yet.
     */
    suspend fun sendMetaCloudTextMessage(
        rawPhone: String,
        messageText: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val token = effectiveAccessToken()
        val phoneNumberId = effectivePhoneNumberId()
        if (token.isBlank() || phoneNumberId.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("This clinic has not connected its Meta WhatsApp Cloud API yet. Use direct wa.me or connect in WhatsApp -> Clinic WA Setup.")
            )
        }
        val toPhone = sanitizeIndianPhone(rawPhone)
        if (toPhone.length < 10) {
            return@withContext Result.failure(
                IllegalArgumentException("Invalid recipient WhatsApp phone number: $rawPhone")
            )
        }
        val payload = JSONObject().apply {
            put("messaging_product", "whatsapp")
            put("recipient_type", "individual")
            put("to", toPhone)
            put("type", "text")
            put("text", JSONObject().apply {
                put("preview_url", false)
                put("body", messageText.take(4096))
            })
        }.toString()

        val request = Request.Builder()
            .url("$META_GRAPH_BASE_URL/$phoneNumberId/messages")
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull() ?: "HTTP ${response.code}"
                    throw IllegalStateException("Meta Graph API Error: $errMsg")
                }
                val msgId = runCatching {
                    JSONObject(rawBody).optJSONArray("messages")?.optJSONObject(0)?.optString("id")
                }.getOrNull().orEmpty()
                msgId.ifBlank { "sent_meta_ok" }
            }
        }
    }

    fun sanitizeIndianPhone(rawPhone: String): String {
        val digitsOnly = rawPhone.replace(Regex("[^0-9]"), "")
        return when {
            digitsOnly.startsWith("91") && digitsOnly.length == 12 -> digitsOnly
            digitsOnly.length == 10 -> "91$digitsOnly"
            digitsOnly.startsWith("0") && digitsOnly.length == 11 -> "91${digitsOnly.substring(1)}"
            else -> digitsOnly
        }
    }

    fun buildClickToChatUri(rawPhone: String, messageText: String): String {
        val sanitizedNumber = sanitizeIndianPhone(rawPhone)
        val encodedText = URLEncoder.encode(messageText, "UTF-8")
        return if (sanitizedNumber.isNotBlank()) {
            "https://wa.me/$sanitizedNumber?text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }
    }

    fun buildClinicSelfServiceLink(clinicPhone: String, commandText: String = "Hi, I want to BOOK appointment / get REPORT or BILL"): String {
        return buildClickToChatUri(clinicPhone, commandText)
    }

    fun createClickToChatIntent(rawPhone: String, messageText: String): Intent {
        val uri = Uri.parse(buildClickToChatUri(rawPhone, messageText))
        val intent = Intent(Intent.ACTION_VIEW, uri)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return intent
    }

    fun formatPrescriptionMessage(
        prescription: Prescription,
        tenant: ClinicTenant
    ): String = buildString {
        appendLine("Namaste ${prescription.patientName} ji,")
        appendLine("*${tenant.name}* (${tenant.phone})")
        appendLine("Rx No: *${prescription.rxNumber}* | Date: ${prescription.date}")
        appendLine("Doctor: ${prescription.doctorName} (${prescription.doctorCouncilRegNo})")
        appendLine("Diagnosis: ${prescription.diagnosis}")
        if (prescription.items.isNotEmpty()) {
            appendLine()
            appendLine("*Medicines:*")
            prescription.items.forEachIndexed { idx, item ->
                appendLine("${idx + 1}. ${item.medicineName} - ${item.dosage} | ${item.frequency} | ${item.timing} (${item.duration})")
            }
        }
        if (prescription.investigationsAdvised.isNotEmpty()) {
            appendLine()
            appendLine("*Tests Advised:* ${prescription.investigationsAdvised.joinToString(", ")}")
        }
        if (prescription.generalAdvice.isNotBlank()) {
            appendLine()
            appendLine("*Advice:* ${prescription.generalAdvice}")
        }
        if (prescription.followUpDate.isNotBlank()) {
            appendLine("*Follow-up:* ${prescription.followUpDate}")
        }
        append("For any help, call or reply on this clinic number: ${tenant.phone}")
    }

    fun formatLabReportMessage(
        report: LabReport,
        tenant: ClinicTenant
    ): String = buildString {
        appendLine("Namaste ${report.patientName} ji,")
        appendLine("*${tenant.name}* — Diagnostic Report Summary")
        appendLine("Report: *${report.reportTitle}* (${report.category})")
        appendLine("Lab: ${report.labName} | Date: ${report.reportDate}")
        if (report.doctorName.isNotBlank()) {
            appendLine("Consulting Doctor: ${report.doctorName}")
        }
        appendLine()
        appendLine("*Findings:* ${report.summaryFindings}")
        if (report.reportUrl.isNotBlank()) {
            appendLine("Report File/Link: ${report.reportUrl}")
        }
        append("Reply APPOINTMENT to book review or call ${tenant.phone}.")
    }

    fun formatInvoiceMessage(
        invoice: Invoice,
        tenant: ClinicTenant
    ): String = buildString {
        appendLine("Namaste ${invoice.patientName} ji,")
        appendLine("*${tenant.name}*")
        appendLine("Bill No: *${invoice.invoiceNumber}* | Date: ${invoice.date}")
        invoice.items.forEach { item ->
            appendLine("• ${item.description}: ₹${(item.unitPrice * item.quantity).toInt()}")
        }
        appendLine("Total Bill: ₹${invoice.netTotal.toInt()} | Paid: ₹${invoice.amountPaid.toInt()}")
        if (invoice.balanceDue > 0) {
            appendLine("*Balance Due: ₹${invoice.balanceDue.toInt()}*")
            if (tenant.upiVpa.isNotBlank()) {
                appendLine("Pay via UPI ID: ${tenant.upiVpa}")
            }
        } else {
            appendLine("Status: *PAID IN FULL* ✓")
        }
        append("Clinic Contact: ${tenant.phone}")
    }

    fun buildUpiPaymentUri(
        payeeVpa: String,
        payeeName: String,
        amount: Double,
        transactionNote: String,
        transactionRef: String
    ): String {
        val encodedName = URLEncoder.encode(payeeName, "UTF-8")
        val encodedNote = URLEncoder.encode(transactionNote, "UTF-8")
        val formattedAmount = String.format(java.util.Locale.US, "%.2f", amount)
        return "upi://pay?pa=$payeeVpa&pn=$encodedName&mc=8011&tr=$transactionRef&tn=$encodedNote&am=$formattedAmount&cu=INR"
    }
}

/**
 * Real database-backed self-service WhatsApp Bot processor.
 * Resolves patient phone numbers against actual clinic patients, doctors, slots,
 * lab reports, signed prescriptions, and billing invoices without fake data.
 */
object WhatsAppBotProcessor {

    private val STANDARD_SLOTS = listOf(
        "09:30 AM", "10:00 AM", "10:30 AM", "11:00 AM", "11:30 AM",
        "12:00 PM", "05:00 PM", "05:30 PM", "06:00 PM", "06:30 PM"
    )

    fun processInboundPatientMessage(
        patientPhone: String,
        callerName: String,
        incomingMessage: String,
        tenant: ClinicTenant,
        patients: List<Patient>,
        doctors: List<ClinicUser>,
        appointments: List<Appointment>,
        prescriptions: List<Prescription>,
        labReports: List<LabReport>,
        invoices: List<Invoice>,
        todayDate: String
    ): WhatsAppBotResult {
        val normalizedInbound = WhatsAppAdapter.sanitizeIndianPhone(patientPhone).takeLast(10)
        val matchedPatient = patients.find {
            val patLast10 = WhatsAppAdapter.sanitizeIndianPhone(it.phone).takeLast(10)
            normalizedInbound.length >= 10 && patLast10 == normalizedInbound
        }
        val lower = incomingMessage.lowercase().trim()

        val intent = when {
            lower.contains("book") || lower.contains("appoint") || lower.contains("slot") ||
                lower.contains("token") || lower.contains("doctor") || lower.contains("dr") ->
                WhatsAppRequestIntent.BOOK_APPOINTMENT
            lower.contains("report") || lower.contains("rx") || lower.contains("prescrip") ||
                lower.contains("lab") || lower.contains("test") || lower.contains("cbc") ->
                WhatsAppRequestIntent.REPORT
            lower.contains("bill") || lower.contains("invoice") || lower.contains("due") ||
                lower.contains("pay") || lower.contains("receipt") || lower.contains("upi") ->
                WhatsAppRequestIntent.BILL
            else -> WhatsAppRequestIntent.GENERAL
        }

        val displayName = matchedPatient?.name ?: callerName.ifBlank { "Patient" }

        when (intent) {
            WhatsAppRequestIntent.BOOK_APPOINTMENT -> {
                val chosenDoc = doctors.firstOrNull { doc ->
                    val tokens = doc.name.lowercase().replace("dr.", "").split(" ").filter { it.length >= 3 }
                    tokens.any { lower.contains(it) } ||
                        (doc.specialization.isNotBlank() && lower.contains(doc.specialization.lowercase().split(" ").first()))
                } ?: doctors.firstOrNull()

                if (chosenDoc == null) {
                    return WhatsAppBotResult(
                        intent = intent,
                        matchedPatient = matchedPatient,
                        replyText = "Namaste $displayName ji, ${tenant.name} has not yet added active doctors to the schedule. Please call ${tenant.phone} for assistance."
                    )
                }

                val takenSlots = appointments
                    .filter { it.doctorId == chosenDoc.id && it.date == todayDate && it.status != AppointmentStatus.CANCELLED }
                    .map { it.timeSlot }
                    .toSet()
                val freeSlot = STANDARD_SLOTS.firstOrNull { it !in takenSlots } ?: "07:00 PM"

                val doctorMenu = doctors.joinToString("\n") { d ->
                    "• ${d.name} (${d.specialization}) — Fee ₹${d.consultationFee.toInt()}"
                }

                val reply = buildString {
                    appendLine("Namaste $displayName ji, welcome to *${tenant.name}*!")
                    appendLine("Next available slot with *${chosenDoc.name}* (${chosenDoc.specialization}): *$todayDate at $freeSlot*.")
                    if (doctors.size > 1) {
                        appendLine()
                        appendLine("*Available Clinic Doctors:*")
                        appendLine(doctorMenu)
                    }
                    append("Your request has been logged for Desk confirmation. Clinic phone: ${tenant.phone}")
                }
                return WhatsAppBotResult(
                    intent = intent,
                    matchedPatient = matchedPatient,
                    replyText = reply,
                    recommendedDoctor = chosenDoc,
                    recommendedSlot = freeSlot
                )
            }

            WhatsAppRequestIntent.REPORT -> {
                if (matchedPatient == null) {
                    return WhatsAppBotResult(
                        intent = intent,
                        matchedPatient = null,
                        replyText = "Namaste $displayName ji (${tenant.name}): No patient record matches mobile $patientPhone. Please message from your registered phone number or call ${tenant.phone}."
                    )
                }
                val patReports = labReports.filter { it.patientId == matchedPatient.id }
                val patRx = prescriptions.filter { it.patientId == matchedPatient.id }
                val latestReport = patReports.firstOrNull()
                val latestRx = patRx.firstOrNull()

                val reply = when {
                    latestReport != null && latestRx != null ->
                        WhatsAppAdapter.formatLabReportMessage(latestReport, tenant) + "\n\n---\n" +
                            WhatsAppAdapter.formatPrescriptionMessage(latestRx, tenant)
                    latestReport != null -> WhatsAppAdapter.formatLabReportMessage(latestReport, tenant)
                    latestRx != null -> WhatsAppAdapter.formatPrescriptionMessage(latestRx, tenant)
                    else -> "Namaste ${matchedPatient.name} ji (${matchedPatient.uhid}), no signed prescriptions or lab reports are uploaded under your record yet at ${tenant.name}. Contact: ${tenant.phone}"
                }
                return WhatsAppBotResult(intent = intent, matchedPatient = matchedPatient, replyText = reply)
            }

            WhatsAppRequestIntent.BILL -> {
                if (matchedPatient == null) {
                    return WhatsAppBotResult(
                        intent = intent,
                        matchedPatient = null,
                        replyText = "Namaste $displayName ji (${tenant.name}): No billing record found for $patientPhone. Please reply with your registered number or call ${tenant.phone}."
                    )
                }
                val latestInv = invoices.filter { it.patientId == matchedPatient.id }.firstOrNull()
                val reply = if (latestInv != null) {
                    WhatsAppAdapter.formatInvoiceMessage(latestInv, tenant)
                } else {
                    "Namaste ${matchedPatient.name} ji (${matchedPatient.uhid}), you have no pending or generated bills on file at ${tenant.name}. Contact: ${tenant.phone}"
                }
                return WhatsAppBotResult(intent = intent, matchedPatient = matchedPatient, replyText = reply)
            }

            WhatsAppRequestIntent.GENERAL -> {
                val reply = buildString {
                    appendLine("Namaste $displayName ji, welcome to *${tenant.name}*!")
                    appendLine("Reply with any keyword:")
                    appendLine("• *BOOK* — Check doctor slots & request appointment")
                    appendLine("• *REPORT* — Get your latest Lab Report & Digital Rx")
                    appendLine("• *BILL* — Get your invoice & UPI payment details")
                    append("Or call our front desk directly: ${tenant.phone}")
                }
                return WhatsAppBotResult(intent = intent, matchedPatient = matchedPatient, replyText = reply)
            }
        }
    }
}
