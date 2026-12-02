package com.example.data.models

import java.util.UUID

enum class UserRole(val label: String, val description: String) {
    PLATFORM_SUPER_ADMIN("Super Admin", "Full multi-tenant platform control"),
    CLINIC_OWNER("Clinic Owner / Director", "Full clinic administration, billing and doctors"),
    DOCTOR("Doctor / Consultant", "Clinical EMR, consultations, prescriptions, dental charts"),
    RECEPTIONIST("Receptionist", "Appointments, registration, queue check-in & front-desk billing"),
    ACCOUNTANT("Accountant / Cashier", "Invoices, payments, GST and daily cash reports"),
    PHARMACIST("Pharmacist", "Medicine dispensing and inventory management")
}

enum class ClinicSpecialtyProfile(
    val label: String,
    val defaultTemplateId: String,
    val defaultDentalEnabled: Boolean,
    val defaultPharmacyEnabled: Boolean
) {
    MULTISPECIALTY("Multi-Specialty Polyclinic", "tpl_general", true, true),
    GENERAL("General / Family Physician", "tpl_general", false, true),
    DENTAL("Dental & Implant Clinic", "tpl_dental", true, false),
    PEDIATRICS("Pediatrics & Child Care", "tpl_pediatrics", false, true),
    GYNAE("OB-GYN & Maternity", "tpl_gynae", false, true),
    DERMA("Dermatology & Skin", "tpl_dermatology", false, true),
    ORTHO("Orthopedics & Joint Care", "tpl_orthopedics", false, true)
}

data class ClinicTenant(
    val id: String = "tenant_apex_blr",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "My Clinic",
    val tagline: String = "Compassionate, Modern & Patient-First Healthcare",
    val city: String = "Bengaluru, Karnataka",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val gstin: String = "",
    val registrationNo: String = "",
    val currencySymbol: String = "₹",
    val defaultTaxPercent: Double = 0.0, // 0% on basic health services, 18% on cosmetic/dental
    val clinicProfile: ClinicSpecialtyProfile = ClinicSpecialtyProfile.MULTISPECIALTY,
    val dentalModuleEnabled: Boolean = true,
    val pharmacyModuleEnabled: Boolean = true,
    val queueModuleEnabled: Boolean = true,
    val aiEmrModuleEnabled: Boolean = true,
    val billingModuleEnabled: Boolean = true,
    val whatsappModuleEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val soloPractice: Boolean = false,
    val defaultConsultationFee: Double = 500.0,
    val upiVpa: String = "",
    val whatsappBusinessPhone: String = "",
    val whatsappPhoneNumberId: String = "",
    val whatsappWabaId: String = "",
    val whatsappAutoBotEnabled: Boolean = false,
    val activeSpecialties: List<String> = listOf(
        "General Medicine", "Dental Surgery", "Pediatrics", "Dermatology", "Orthopedics", "Gynecology", "Cardiology"
    )
) {
    val effectiveWhatsAppPhone: String
        get() = whatsappBusinessPhone.ifBlank { phone }
}

data class ClinicUser(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val role: UserRole,
    val specialization: String = "",
    val councilRegistrationNo: String = "",
    val qualification: String = "",
    val avatarInitials: String = "",
    val consultationFee: Double = 500.0,
    val cabinName: String = "Cabin 1",
    val active: Boolean = true
)

data class Patient(
    val id: String = UUID.randomUUID().toString(),
    val uhid: String, // Unique Health ID e.g. UHID-2026-1042
    val name: String,
    val age: Int,
    val gender: String, // Male, Female, Other
    val phone: String,
    val email: String = "",
    val address: String = "",
    val bloodGroup: String = "B+",
    val allergies: List<String> = emptyList(), // e.g. "Penicillin", "Sulfa drugs"
    val chronicConditions: List<String> = emptyList(), // e.g. "Hypertension", "Type 2 Diabetes"
    val ongoingMedications: List<String> = emptyList(),
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val tags: List<String> = emptyList(), // e.g. "VIP", "Dental Follow-up"
    val primaryDoctorId: String = "", // Multi-doctor clinic scoping: each doctor sees their own assigned patients
    val primaryDoctorName: String = "",
    val registeredDate: String = "28/10/2026"
)

enum class AppointmentStatus(val label: String) {
    SCHEDULED("Scheduled"),
    CONFIRMED("Confirmed"),
    CHECKED_IN("Waiting in Queue"),
    IN_CONSULTATION("With Doctor"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    NO_SHOW("No Show")
}

data class Appointment(
    val id: String = UUID.randomUUID().toString(),
    val patientId: String,
    val patientName: String,
    val patientPhone: String,
    val patientUhid: String,
    val doctorId: String,
    val doctorName: String,
    val specialty: String,
    val date: String, // DD/MM/YYYY
    val timeSlot: String, // e.g. "10:30 AM"
    val durationMinutes: Int = 20,
    val category: String = "New Consultation", // Follow-up, Procedure, Emergency, Walk-in
    val status: AppointmentStatus = AppointmentStatus.SCHEDULED,
    val tokenNumber: String = "", // e.g. "T-01"
    val notes: String = "",
    val checkedInTime: String? = null,
    val bookingSource: String = "CLINIC_DESK" // CLINIC_DESK or WHATSAPP_BOT
)

data class PatientVitals(
    val bpSystolic: Int = 120,
    val bpDiastolic: Int = 80,
    val pulseRate: Int = 74,
    val spO2: Int = 98,
    val temperatureFahrenheit: Double = 98.4,
    val weightKg: Double = 68.0,
    val heightCm: Double = 172.0,
    val bloodSugarRandom: Int? = 110
) {
    val bmi: Double
        get() = if (heightCm > 0) weightKg / ((heightCm / 100.0) * (heightCm / 100.0)) else 0.0
}

data class PrescriptionItem(
    val id: String = UUID.randomUUID().toString(),
    val medicineName: String, // e.g. "Augmentin 625mg (Amoxicillin + Potassium Clavulanate)"
    val genericName: String = "",
    val dosage: String = "1 Tablet",
    val frequency: String = "1-0-1 (Twice Daily)",
    val timing: String = "After Food", // Before Food, After Food, Empty Stomach
    val duration: String = "5 Days",
    val instructions: String = "Complete the entire course",
    val warningNote: String? = null
)

data class Prescription(
    val id: String = UUID.randomUUID().toString(),
    val rxNumber: String, // RX-2026-0812
    val patientId: String,
    val patientName: String,
    val patientUhid: String,
    val patientAgeGender: String,
    val doctorId: String,
    val doctorName: String,
    val doctorQualifications: String,
    val doctorCouncilRegNo: String,
    val date: String,
    val diagnosis: String,
    val vitalsSummary: String,
    val items: List<PrescriptionItem>,
    val investigationsAdvised: List<String> = emptyList(),
    val generalAdvice: String = "Drink plenty of warm water. Avoid oily and spicy foods.",
    val followUpDate: String = "",
    val isFinalized: Boolean = true,
    val signatureApproved: Boolean = true,
    val signedAtTime: String = ""
)

enum class ConsultationStatus(val label: String) {
    DRAFT("Draft / Editing"),
    UNDER_REVIEW("Under Clinician Review"),
    APPROVED_SIGNED("Clinician Approved & Signed"),
    AMENDED("Amended Record")
}

data class ConsultationVersionSnapshot(
    val version: Int,
    val timestamp: String,
    val doctorName: String,
    val doctorCouncilRegNo: String,
    val changeSummary: String
)

data class TemplateSection(
    val title: String,
    val defaultPrompt: String,
    val helperNotes: String = ""
)

data class SpecialtyTemplate(
    val id: String,
    val name: String,
    val specialty: String,
    val iconName: String,
    val chiefComplaintsDefault: String,
    val hpiDefault: String,
    val examGuide: String,
    val customSections: List<TemplateSection> = emptyList(),
    val defaultInvestigations: List<String> = emptyList(),
    val defaultAdvice: String = ""
)

data class ConsultationRecord(
    val id: String = UUID.randomUUID().toString(),
    val appointmentId: String,
    val patientId: String,
    val doctorId: String,
    val doctorName: String,
    val doctorCouncilRegNo: String = "KMC-48291",
    val specialty: String,
    val date: String,
    val chiefComplaints: String,
    val historyOfPresentIllness: String,
    val vitals: PatientVitals,
    val clinicalExamination: String,
    val assessmentDiagnosis: String,
    val icd10Code: String = "",
    val investigationsOrdered: String = "",
    val planAndAdvice: String = "",
    val isAiAssisted: Boolean = false,
    val aiDraftTranscript: String = "",
    val isFinalized: Boolean = true,
    val version: Int = 1,
    val status: ConsultationStatus = ConsultationStatus.APPROVED_SIGNED,
    val clinicianAttestation: String = "I confirm that I have personally evaluated the patient, verified clinical findings and approved this diagnostic record and therapeutic plan.",
    val approvedTimestamp: String? = null,
    val versionHistory: List<ConsultationVersionSnapshot> = emptyList()
)

enum class ToothCondition(val displayName: String, val colorHex: Long) {
    SOUND("Healthy / Sound", 0xFF4CAF50),
    CARIES("Caries / Cavity", 0xFFE53935),
    FILLING("Restoration / Filled", 0xFF1E88E5),
    RCT("Root Canal (RCT)", 0xFF8E24AA),
    CROWN("Crown / Cap", 0xFFFB8C00),
    MISSING("Missing / Extracted", 0xFF757575),
    IMPLANT("Dental Implant", 0xFF00897B),
    TREATMENT_PLANNED("Needs Treatment", 0xFFD81B60)
}

data class DentalToothRecord(
    val toothNumber: Int, // 11 to 48 (FDI two-digit notation)
    val patientId: String = "pat_2",
    val condition: ToothCondition = ToothCondition.SOUND,
    val surfaces: List<String> = emptyList(), // Mesial, Distal, Occlusal, Buccal, Lingual
    val procedurePlan: String = "",
    val estimatedCost: Double = 0.0,
    val notes: String = ""
)

data class InvoiceItem(
    val id: String = UUID.randomUUID().toString(),
    val description: String,
    val quantity: Int = 1,
    val unitPrice: Double,
    val gstRatePercent: Double = 0.0 // 0% on medical consultations, 18% on aesthetic/specialized
) {
    val totalAmount: Double
        get() = quantity * unitPrice * (1 + (gstRatePercent / 100.0))
}

enum class PaymentMode(val label: String) {
    UPI("UPI (GPay / PhonePe / Paytm)"),
    CASH("Cash"),
    CARD("Debit / Credit Card"),
    NET_BANKING("Net Banking")
}

data class Invoice(
    val id: String = UUID.randomUUID().toString(),
    val invoiceNumber: String, // INV-2026-0921
    val patientId: String,
    val patientName: String,
    val patientUhid: String,
    val date: String,
    val items: List<InvoiceItem>,
    val discountAmount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val paymentMode: PaymentMode = PaymentMode.CASH,
    val paymentReference: String = "",
    val isPaid: Boolean = true,
    val appointmentId: String? = null,
    val doctorId: String = "",
    val receiptNumber: String? = null,
    val idempotencyKey: String? = null,
    val secureDocToken: String = "",
    val secureDocUrl: String = ""
) {
    val subtotal: Double
        get() = items.sumOf { it.quantity * it.unitPrice }

    val gstAmount: Double
        get() = items.sumOf { (it.quantity * it.unitPrice) * (it.gstRatePercent / 100.0) }

    val netTotal: Double
        get() = (subtotal + gstAmount - discountAmount).coerceAtLeast(0.0)

    val balanceDue: Double
        get() = (netTotal - amountPaid).coerceAtLeast(0.0)
}

enum class PaymentStatus(val label: String) {
    SUCCESS("Success / Verified"),
    PENDING("Pending Confirmation"),
    FAILED("Payment Failed"),
    REFUNDED("Refunded")
}

enum class GatewayMode(val label: String) {
    DEMO_FALLBACK("Demo / Simulated Fallback"),
    PENDING_CREDENTIALS("Live Gateway (Pending API Keys)"),
    VERIFIED_LIVE("Verified Live Gateway")
}

data class PaymentRecord(
    val id: String = UUID.randomUUID().toString(),
    val invoiceId: String,
    val invoiceNumber: String,
    val patientId: String,
    val patientName: String,
    val patientUhid: String,
    val receiptNumber: String, // REC-2026-1049
    val amount: Double,
    val paymentMode: PaymentMode,
    val transactionRef: String,
    val idempotencyKey: String, // Prevents duplicate payment processing
    val status: PaymentStatus = PaymentStatus.SUCCESS,
    val gatewayMode: GatewayMode = GatewayMode.DEMO_FALLBACK,
    val timestamp: String,
    val collectedBy: String = "Suresh Pillai (Cashier)",
    val secureReceiptUrl: String = "",
    val notes: String = ""
)

enum class CommunicationChannel(val label: String) {
    WHATSAPP_CLOUD_API("WhatsApp Cloud API (Meta Graph v20.0)"),
    WHATSAPP_CLICK_TO_CHAT("WhatsApp Click-to-Chat (wa.me)"),
    SMS_TRAI_DLT("SMS (TRAI DLT Verified)")
}

enum class MessageJobType(val label: String) {
    APPOINTMENT_REMINDER("Appointment Reminder"),
    INVOICE_RECEIPT("Payment Receipt & Invoice"),
    PRESCRIPTION_LINK("Digital Rx Link"),
    FOLLOW_UP_RECALL("Follow-up & Recall Notice")
}

enum class JobStatus(val label: String) {
    QUEUED("Queued in Outbox"),
    PROCESSING("Processing Dispatch"),
    SENT("Sent & Delivered"),
    FAILED_RETRYABLE("Failed (Retryable)"),
    FAILED_PERMANENT("Failed (Max Retries Exceeded)")
}

data class CommunicationJob(
    val id: String = UUID.randomUUID().toString(),
    val patientId: String,
    val recipientPhone: String,
    val recipientName: String,
    val channel: CommunicationChannel = CommunicationChannel.WHATSAPP_CLOUD_API,
    val messageType: MessageJobType,
    val templateName: String,
    val content: String,
    val secureDocUrl: String? = null,
    val idempotencyKey: String, // Unique idempotency key to prevent duplicate reminder blasts
    val status: JobStatus = JobStatus.QUEUED,
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val lastError: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val gatewayMode: GatewayMode = GatewayMode.DEMO_FALLBACK
)

enum class FollowUpStatus(val label: String) {
    PENDING("Pending Due Date"),
    REMINDER_QUEUED("Reminder Queued"),
    REMINDER_SENT("Reminder Sent"),
    BOOKED("Appointment Booked"),
    DISMISSED("Completed / Dismissed")
}

data class FollowUpTask(
    val id: String = UUID.randomUUID().toString(),
    val patientId: String,
    val patientName: String,
    val patientPhone: String,
    val patientUhid: String,
    val appointmentId: String? = null,
    val prescriptionId: String? = null,
    val dueDate: String, // DD/MM/YYYY
    val recallReason: String,
    val specialty: String,
    val status: FollowUpStatus = FollowUpStatus.PENDING,
    val automatedReminderScheduled: Boolean = true,
    val lastCommunicationJobId: String? = null,
    val notes: String = ""
)

data class DiseaseTerminology(
    val icd10Code: String,
    val nameEn: String,
    val nameHi: String,
    val specialty: String,
    val organSystem: String,
    val codeSystem: String = "WHO ICD-10 (2019/2024 Release)",
    val whoChapter: String = "",
    val categoryBlock: String = "",
    val sourceUrl: String = "https://icd.who.int/browse10/",
    val clinicalGuideline: String = "",
    val standardDosageRecommendation: String = "",
    val disclaimer: String = "Verified WHO ICD-10 clinical coding reference. Requires clinician diagnostic confirmation.",
    val commonSymptoms: List<String>,
    val recommendedInvestigations: List<String>,
    val generalAdvice: String
)

data class InventoryMedicine(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val genericFormula: String,
    val manufacturer: String,
    val batchNumber: String,
    val expiryDate: String,
    val stockQuantity: Int,
    val reorderLevel: Int = 20,
    val unitPrice: Double
) {
    val isLowStock: Boolean
        get() = stockQuantity <= reorderLevel
}

data class WhatsAppMessageLog(
    val id: String = UUID.randomUUID().toString(),
    val recipientPhone: String,
    val recipientName: String,
    val templateName: String,
    val messageContent: String,
    val sentTime: String,
    val status: String = "Delivered" // Delivered, Sent, Queued
)

data class AuditLogEvent(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String,
    val userName: String,
    val userRole: String,
    val action: String, // e.g. "FINALIZED_PRESCRIPTION", "RECORDED_PAYMENT", "MERGED_PATIENT"
    val details: String,
    val ipOrDevice: String = "Android Device / Applet"
)

data class LabReport(
    val id: String = UUID.randomUUID().toString(),
    val patientId: String,
    val patientName: String,
    val patientPhone: String = "",
    val doctorId: String = "",
    val doctorName: String = "",
    val reportTitle: String,
    val category: String = "Pathology / Lab",
    val labName: String = "In-Clinic / Partner Diagnostics",
    val summaryFindings: String,
    val reportDate: String,
    val reportUrl: String = ""
)

enum class WhatsAppRequestIntent(val label: String) {
    BOOK_APPOINTMENT("Book Appointment"),
    REPORT("Lab Report / Rx"),
    BILL("Invoice / Bill"),
    GENERAL("General Inquiry")
}

data class WhatsAppInboundRequest(
    val id: String = UUID.randomUUID().toString(),
    val patientPhone: String,
    val patientName: String,
    val patientId: String = "",
    val intentType: WhatsAppRequestIntent = WhatsAppRequestIntent.GENERAL,
    val incomingMessage: String,
    val botReplySummary: String = "",
    val status: String = "PENDING", // PENDING, BOT_REPLIED, STAFF_SENT
    val receivedAt: String = ""
)
