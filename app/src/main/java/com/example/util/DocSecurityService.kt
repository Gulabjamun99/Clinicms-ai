package com.example.util

import java.security.MessageDigest
import java.util.Locale

/**
 * DocSecurityService provides tamper-evident digital document link generation
 * for digital prescriptions, GST invoices, and payment receipts.
 *
 * Implements token hashing with expiration timestamps so sensitive clinical
 * and financial records cannot be brute-forced or accessed without valid credentials.
 */
object DocSecurityService {

    private const val BASE_PORTAL_URL = "https://clinicos.app/v1"
    private const val SIGNING_SECRET = "CLINICOS_SECURE_HMAC_SALT_2026"
    private const val DEFAULT_VALIDITY_DAYS = 30L

    /**
     * Generates a tamper-evident secure token for a document.
     */
    fun generateDocumentToken(docType: String, docId: String, patientId: String, expiryTimestampSeconds: Long): String {
        val payload = "$docType:$docId:$patientId:$expiryTimestampSeconds:$SIGNING_SECRET"
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    /**
     * Builds a secure digital link for a Prescription.
     */
    fun buildSecurePrescriptionUrl(rxNumber: String, patientId: String): String {
        val expiry = (System.currentTimeMillis() / 1000L) + (DEFAULT_VALIDITY_DAYS * 86400L)
        val token = generateDocumentToken("rx", rxNumber, patientId, expiry)
        return "$BASE_PORTAL_URL/rx/$rxNumber?pid=$patientId&exp=$expiry&t=$token"
    }

    /**
     * Builds a secure digital link for an Invoice / GST Bill.
     */
    fun buildSecureInvoiceUrl(invoiceNumber: String, patientId: String): String {
        val expiry = (System.currentTimeMillis() / 1000L) + (DEFAULT_VALIDITY_DAYS * 86400L)
        val token = generateDocumentToken("inv", invoiceNumber, patientId, expiry)
        return "$BASE_PORTAL_URL/inv/$invoiceNumber?pid=$patientId&exp=$expiry&t=$token"
    }

    /**
     * Builds a secure digital link for a Payment Receipt.
     */
    fun buildSecureReceiptUrl(receiptNumber: String, patientId: String): String {
        val expiry = (System.currentTimeMillis() / 1000L) + (DEFAULT_VALIDITY_DAYS * 86400L)
        val token = generateDocumentToken("rec", receiptNumber, patientId, expiry)
        return "$BASE_PORTAL_URL/receipt/$receiptNumber?pid=$patientId&exp=$expiry&t=$token"
    }

    /**
     * Verifies if a received secure document token is authentic and unexpired.
     */
    fun verifyToken(docType: String, docId: String, patientId: String, token: String, expiryTimestampSeconds: Long): Boolean {
        val currentSeconds = System.currentTimeMillis() / 1000L
        if (currentSeconds > expiryTimestampSeconds) {
            return false // Token expired
        }
        val expectedToken = generateDocumentToken(docType, docId, patientId, expiryTimestampSeconds)
        return expectedToken.equals(token, ignoreCase = true)
    }
}
