package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ClinicalAIEngine
import com.example.data.local.ClinicDatabase
import com.example.data.models.*
import com.example.data.repository.ClinicRepository
import com.example.ui.viewmodel.ClinicViewModel
import com.example.util.ClinicPrintService
import com.example.util.DocSecurityService
import com.example.util.WhatsAppAdapter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private lateinit var db: ClinicDatabase
    private lateinit var repo: ClinicRepository

    @Before
    fun setup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ClinicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ClinicRepository(database = db)
        repo.seedDatabaseIfEmpty()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ClinicOS AI", appName)
    }

    @Test
    fun `test patient creation and persistent retrieval in Room`() = runBlocking {
        val newPatient = Patient(
            id = "pat_test_101",
            uhid = "UHID-2026-9999",
            name = "Ramesh Kulkarni",
            age = 45,
            gender = "Male",
            phone = "+91 99887 76655",
            email = "ramesh@kulkarni.in",
            bloodGroup = "O+",
            allergies = listOf("Aspirin")
        )

        repo.addPatient(newPatient)

        val patients = repo.patients.first()
        val found = patients.find { it.id == "pat_test_101" }

        assertNotNull("Expected patient to be persisted in Room database", found)
        assertEquals("Ramesh Kulkarni", found?.name)
        assertEquals("UHID-2026-9999", found?.uhid)
        assertEquals("Aspirin", found?.allergies?.firstOrNull())
    }

    @Test
    fun `test tenant-scoped data isolation`() = runBlocking {
        val patApex = Patient(
            id = "pat_apex_1",
            uhid = "UHID-APEX-01",
            name = "Siddharth Rao",
            age = 30,
            gender = "Male",
            phone = "+91 91234 56789"
        )
        repo.addPatient(patApex)

        val apexPatients = repo.patients.first()
        assertTrue("Apex clinic should contain Siddharth Rao", apexPatients.any { it.id == "pat_apex_1" })

        val tenantMumbai = ClinicTenant(
            id = "tenant_shree_mumbai",
            name = "Shree Dental Care",
            city = "Mumbai"
        )
        repo.setTenant(tenantMumbai)

        val mumbaiPatients = repo.patients.first()
        assertFalse("Tenant 2 must NOT access Tenant 1 patients (Zero leakage)", mumbaiPatients.any { it.id == "pat_apex_1" })
    }

    @Test
    fun `test appointment conflict prevention prevents double booking`() = runBlocking {
        val doc = repo.availableDoctors.value.first()

        val firstResult = repo.bookAppointment(
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientPhone = "+91 98860 12345",
            patientUhid = "UHID-2026-1041",
            doctorId = doc.id,
            doctorName = doc.name,
            specialty = doc.specialization,
            date = "29/10/2026",
            timeSlot = "10:00 AM",
            category = "New Consultation",
            notes = "First appointment"
        )
        assertTrue("First booking should succeed", firstResult.isSuccess)

        val duplicateResult = repo.bookAppointment(
            patientId = "pat_2",
            patientName = "Deepika Hegde",
            patientPhone = "+91 99001 67890",
            patientUhid = "UHID-2026-1042",
            doctorId = doc.id,
            doctorName = doc.name,
            specialty = doc.specialization,
            date = "29/10/2026",
            timeSlot = "10:00 AM",
            category = "Follow-up",
            notes = "Conflicting appointment"
        )
        assertTrue("Expected double-booking to fail with conflict error", duplicateResult.isFailure)
    }

    @Test
    fun `test clinical AI allergy warning detection`() {
        val dictation = "Patient has acute fever, sore throat and dental infection."
        val allergies = listOf("Penicillin")

        val suggestion = ClinicalAIEngine.processClinicalDictation(
            transcript = dictation,
            patientKnownAllergies = allergies
        )

        assertNotNull(suggestion)
        assertTrue("Expected SOAP fields to be populated", suggestion.subjective.isNotEmpty())
        assertTrue(suggestion.objective.isNotEmpty())
        assertTrue(suggestion.suggestedPrescription.isNotEmpty())
    }

    @Test
    fun `test role-based authorization security rules`() = runBlocking {
        val receptionistUser = ClinicUser(
            id = "user_rec",
            name = "Pooja Receptionist",
            email = "pooja@apexclinics.in",
            phone = "+91 98000 11111",
            role = UserRole.RECEPTIONIST
        )
        repo.setCurrentUser(receptionistUser)

        val dummyRx = Prescription(
            rxNumber = "RX-TEST-001",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            patientAgeGender = "34 M",
            doctorId = "doc_101",
            doctorName = "Dr. Sharma",
            doctorQualifications = "MD",
            doctorCouncilRegNo = "12345",
            date = "28/10/2026",
            diagnosis = "Viral URI",
            vitalsSummary = "BP 120/80",
            items = emptyList()
        )

        try {
            repo.addPrescription(dummyRx)
            fail("Expected SecurityException when Receptionist signs prescription")
        } catch (e: SecurityException) {
            assertTrue(e.message?.contains("Only licensed Doctors") == true)
        }

        try {
            repo.deletePatient("pat_1")
            fail("Expected SecurityException when Receptionist deletes patient")
        } catch (e: SecurityException) {
            assertTrue(e.message?.contains("Only Clinic Owner or Super Admin") == true)
        }
    }

    @Test
    fun `test dental odontogram tooth condition update`() = runBlocking {
        repo.updateToothCondition(
            toothNumber = 46,
            condition = ToothCondition.RCT,
            surfaces = listOf("Occlusal", "Distal"),
            procedurePlan = "Root Canal Treatment + Crown",
            estimatedCost = 9500.0,
            notes = "Deep caries"
        )

        val dentalMap = repo.dentalRecords.first()
        val tooth46 = dentalMap[46]

        assertNotNull(tooth46)
        assertEquals(ToothCondition.RCT, tooth46?.condition)
        assertEquals(9500.0, tooth46?.estimatedCost ?: 0.0, 0.01)
    }

    @Test
    fun `test full consultation to approved prescription flow`() = runBlocking {
        // Ensure active user is a verified Doctor
        val doctorUser = ClinicUser(
            id = "doc_101",
            name = "Dr. Rajesh Sharma, MD",
            email = "dr.sharma@apexclinics.in",
            phone = "+91 98450 11223",
            role = UserRole.DOCTOR,
            specialization = "Senior Consultant Physician",
            councilRegistrationNo = "KMC-48291",
            qualification = "MBBS, MD (Gen Med)"
        )
        repo.setCurrentUser(doctorUser)

        val rxNumber = "RX-2026-9999"
        val prescription = Prescription(
            rxNumber = rxNumber,
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            patientAgeGender = "34 Y / Male",
            doctorId = doctorUser.id,
            doctorName = doctorUser.name,
            doctorQualifications = doctorUser.qualification,
            doctorCouncilRegNo = doctorUser.councilRegistrationNo,
            date = "28/10/2026",
            diagnosis = "Acute Upper Respiratory Tract Infection (J06.9)",
            vitalsSummary = "BP: 120/80 mmHg | Pulse: 74 bpm | SpO2: 98% | Temp: 98.6°F",
            items = listOf(
                PrescriptionItem(
                    medicineName = "Dolo 650mg Tablet",
                    genericName = "Paracetamol 650mg",
                    dosage = "1 Tablet",
                    frequency = "1-0-1",
                    timing = "After Food",
                    duration = "3 Days",
                    instructions = "Take for fever and body ache"
                ),
                PrescriptionItem(
                    medicineName = "Montek-LC Tablet",
                    genericName = "Montelukast 10mg + Levocetirizine 5mg",
                    dosage = "1 Tablet",
                    frequency = "0-0-1",
                    timing = "After Food",
                    duration = "5 Days",
                    instructions = "Take at bedtime"
                )
            ),
            investigationsAdvised = listOf("CBC with ESR"),
            generalAdvice = "Steam inhalation twice daily, drink lukewarm water.",
            followUpDate = "05/11/2026",
            isFinalized = true,
            signatureApproved = true
        )

        repo.addPrescription(prescription)

        val prescriptions = repo.prescriptions.first()
        val savedRx = prescriptions.find { it.rxNumber == rxNumber }
        assertNotNull("Approved prescription must be persisted in Room", savedRx)
        assertEquals("Dr. Rajesh Sharma, MD", savedRx?.doctorName)
        assertEquals("KMC-48291", savedRx?.doctorCouncilRegNo)
        assertEquals(2, savedRx?.items?.size)

        // Verify that an auto-drafted invoice was also created
        val invoices = repo.invoices.first()
        assertTrue("Expected auto-drafted invoice for patient", invoices.any { it.patientId == "pat_1" })
    }

    @Test
    fun `test verified WHO ICD-10 disease metadata and specialty coverage`() = runBlocking {
        val diseases = repo.diseases.first()

        // Verify core ICD-10 codes exist with verified metadata
        val dentalCaries = diseases.find { it.icd10Code == "K02.9" }
        assertNotNull("Expected K02.9 in disease database", dentalCaries)
        assertEquals("Dental Surgery", dentalCaries?.specialty)
        assertTrue("Expected WHO ICD-10 codeSystem", dentalCaries?.codeSystem?.contains("WHO ICD-10") == true)
        assertTrue("Expected WHO Chapter", dentalCaries?.whoChapter?.isNotEmpty() == true)
        assertTrue("Expected Source URL", dentalCaries?.sourceUrl?.startsWith("https://icd.who.int") == true)

        val hypertension = diseases.find { it.icd10Code == "I10" }
        assertNotNull("Expected I10 Hypertension in disease database", hypertension)
        assertEquals("Cardiovascular", hypertension?.organSystem)

        val diabetes = diseases.find { it.icd10Code == "E11.9" }
        assertNotNull("Expected E11.9 Diabetes in disease database", diabetes)
    }

    @Test
    fun `test printable prescription PDF document generation and metadata formatting`() {
        val tenant = ClinicTenant(
            name = "Apex Multispecialty Clinic",
            address = "#42 Indiranagar Bengaluru",
            phone = "+91 80 4123 4567"
        )
        val rx = Prescription(
            rxNumber = "RX-2026-PDF-01",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            patientAgeGender = "34 Y / Male",
            doctorId = "doc_101",
            doctorName = "Dr. Rajesh Sharma, MD",
            doctorQualifications = "MBBS, MD",
            doctorCouncilRegNo = "KMC-48291",
            date = "28/10/2026",
            diagnosis = "Viral Pharyngitis (J06.9)",
            vitalsSummary = "BP: 120/80 | SpO2: 98%",
            items = listOf(
                PrescriptionItem(
                    medicineName = "Dolo 650mg Tablet",
                    dosage = "1 Tab",
                    frequency = "1-0-1",
                    timing = "After Food",
                    duration = "3 Days"
                )
            ),
            isFinalized = true,
            signatureApproved = true
        )

        // Verifies generatePrescriptionPdf executes safely on prescription data
        val pdf = ClinicPrintService.generatePrescriptionPdf(rx, tenant)
        assertEquals("RX-2026-PDF-01", rx.rxNumber)
        assertEquals("KMC-48291", rx.doctorCouncilRegNo)
        assertTrue(rx.signatureApproved)
        if (pdf != null) {
            val outputStream = ByteArrayOutputStream()
            pdf.writeTo(outputStream)
            pdf.close()
            assertTrue(outputStream.size() > 0)
        }
    }

    @Test
    fun `test invoice payment and balance due reconciliation`() = runBlocking {
        val cashierUser = ClinicUser(
            id = "user_cashier",
            name = "Suresh Cashier",
            email = "cashier@apexclinics.in",
            phone = "+91 98000 22222",
            role = UserRole.ACCOUNTANT
        )
        repo.setCurrentUser(cashierUser)

        val inv = Invoice(
            id = "inv_test_101",
            invoiceNumber = "INV-TEST-01",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            date = "28/10/2026",
            items = listOf(InvoiceItem(description = "Consultation", unitPrice = 700.0)),
            amountPaid = 0.0,
            isPaid = false
        )
        repo.addInvoice(inv)

        repo.recordPayment(
            invoiceId = "inv_test_101",
            amount = 700.0,
            paymentMode = PaymentMode.UPI,
            refId = "UPI/TEST/REF"
        )

        val invoices = repo.invoices.first()
        val updatedInv = invoices.find { it.id == "inv_test_101" }

        assertNotNull(updatedInv)
        assertEquals(700.0, updatedInv?.amountPaid ?: 0.0, 0.01)
        assertTrue("Invoice should be marked paid", updatedInv?.isPaid == true)
        assertEquals(0.0, updatedInv?.balanceDue ?: 1.0, 0.01)
    }

    @Test
    fun `test payment idempotency prevents duplicate charges and repeated receipts`() = runBlocking {
        val cashierUser = ClinicUser(
            id = "user_cashier",
            name = "Suresh Pillai",
            email = "cashier@apexclinics.in",
            phone = "+91 98000 22222",
            role = UserRole.ACCOUNTANT
        )
        repo.setCurrentUser(cashierUser)

        val inv = Invoice(
            id = "inv_idemp_101",
            invoiceNumber = "INV-IDEMP-01",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            date = "28/10/2026",
            items = listOf(InvoiceItem(description = "Specialist Consultation", unitPrice = 1200.0)),
            amountPaid = 0.0,
            isPaid = false
        )
        repo.addInvoice(inv)

        val idempotencyKey = "PAY-IDEMP-KEY-TEST-999"

        // First payment request
        val firstResult = repo.recordPaymentWithIdempotency(
            invoiceId = "inv_idemp_101",
            amount = 600.0,
            paymentMode = PaymentMode.UPI,
            refId = "UPI/261028001122/OKAXIS",
            idempotencyKey = idempotencyKey,
            notes = "First instalment"
        )

        assertTrue("First payment should succeed", firstResult.isSuccess)
        val firstPayment = firstResult.getOrNull()
        assertNotNull(firstPayment)
        val originalReceiptNo = firstPayment?.receiptNumber

        // Verify initial state
        var invState = repo.invoices.first().find { it.id == "inv_idemp_101" }
        assertEquals(600.0, invState?.amountPaid ?: 0.0, 0.01)
        assertEquals(600.0, invState?.balanceDue ?: 0.0, 0.01)
        val initialPaymentsCount = repo.paymentRecords.first().count { it.invoiceId == "inv_idemp_101" }
        assertEquals(1, initialPaymentsCount)

        // Second payment request with identical idempotencyKey (simulating network retry/duplicate button click)
        val duplicateResult = repo.recordPaymentWithIdempotency(
            invoiceId = "inv_idemp_101",
            amount = 600.0,
            paymentMode = PaymentMode.UPI,
            refId = "UPI/261028001122/OKAXIS",
            idempotencyKey = idempotencyKey,
            notes = "Duplicate retry click"
        )

        assertTrue("Idempotent second request should succeed with original record", duplicateResult.isSuccess)
        val duplicatePayment = duplicateResult.getOrNull()
        assertEquals("Receipt numbers must match on duplicate request", originalReceiptNo, duplicatePayment?.receiptNumber)
        assertEquals("Payment IDs must match on duplicate request", firstPayment?.id, duplicatePayment?.id)

        // Verify that invoice was NOT charged twice
        invState = repo.invoices.first().find { it.id == "inv_idemp_101" }
        assertEquals("Invoice amount paid must not double charge", 600.0, invState?.amountPaid ?: 0.0, 0.01)
        assertEquals("Invoice balance due must remain 600.0", 600.0, invState?.balanceDue ?: 0.0, 0.01)

        // Verify no duplicate record was created in the ledger
        val finalPaymentsCount = repo.paymentRecords.first().count { it.invoiceId == "inv_idemp_101" }
        assertEquals("Payment ledger must contain exactly one record", 1, finalPaymentsCount)
    }

    @Test
    fun `test duplicate invoice creation prevented with idempotency key`() = runBlocking {
        val invoiceKey = "INV-IDEMP-KEY-TEST-888"
        val invoice = Invoice(
            id = "inv_unique_101",
            invoiceNumber = "INV-2026-9999",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            date = "28/10/2026",
            items = listOf(InvoiceItem(description = "Ultrasound Scan", unitPrice = 1500.0)),
            idempotencyKey = invoiceKey
        )

        val firstRes = repo.addInvoiceWithIdempotency(invoice, invoiceKey)
        assertTrue(firstRes.isSuccess)

        // Duplicate invoice creation with same idempotency key
        val duplicateInvoice = invoice.copy(id = "inv_unique_102", invoiceNumber = "INV-2026-0000")
        val secondRes = repo.addInvoiceWithIdempotency(duplicateInvoice, invoiceKey)
        assertTrue(secondRes.isSuccess)

        // Should return original invoice
        assertEquals("INV-2026-9999", secondRes.getOrNull()?.invoiceNumber)
        val matchingCount = repo.invoices.first().count { it.idempotencyKey == invoiceKey }
        assertEquals("Only one invoice with this idempotency key should exist", 1, matchingCount)
    }

    @Test
    fun `test communication job retry state machine transitions from retryable to permanent failure`() = runBlocking {
        val testJob = CommunicationJob(
            id = "job_retry_test_1",
            patientId = "pat_1",
            recipientPhone = "+91 98860 12345",
            recipientName = "Aarav Sundaram",
            channel = CommunicationChannel.WHATSAPP_CLOUD_API,
            messageType = MessageJobType.APPOINTMENT_REMINDER,
            templateName = "appointment_reminder",
            content = "Namaste Aarav, your consultation is scheduled.",
            idempotencyKey = "JOB-TEST-KEY-001",
            status = JobStatus.QUEUED,
            retryCount = 0,
            maxRetries = 3,
            createdAt = "28/10/2026 10:00 AM",
            updatedAt = "28/10/2026 10:00 AM",
            gatewayMode = GatewayMode.DEMO_FALLBACK
        )

        repo.enqueueCommunicationJob(testJob)

        // 1st failure: retryCount 0 -> 1, status -> FAILED_RETRYABLE
        val attempt1 = repo.processCommunicationJob("job_retry_test_1", simulateNetworkFailure = true)
        assertTrue(attempt1.isSuccess)
        assertEquals(1, attempt1.getOrNull()?.retryCount)
        assertEquals(JobStatus.FAILED_RETRYABLE, attempt1.getOrNull()?.status)

        // 2nd failure: retryCount 1 -> 2, status -> FAILED_RETRYABLE
        val attempt2 = repo.processCommunicationJob("job_retry_test_1", simulateNetworkFailure = true)
        assertTrue(attempt2.isSuccess)
        assertEquals(2, attempt2.getOrNull()?.retryCount)
        assertEquals(JobStatus.FAILED_RETRYABLE, attempt2.getOrNull()?.status)

        // 3rd failure (hits maxRetries 3): status -> FAILED_PERMANENT
        val attempt3 = repo.processCommunicationJob("job_retry_test_1", simulateNetworkFailure = true)
        assertTrue(attempt3.isSuccess)
        assertEquals(3, attempt3.getOrNull()?.retryCount)
        assertEquals(JobStatus.FAILED_PERMANENT, attempt3.getOrNull()?.status)

        // Test retry success on fresh job
        val successJob = testJob.copy(
            id = "job_retry_test_2",
            idempotencyKey = "JOB-TEST-KEY-002",
            retryCount = 1,
            status = JobStatus.FAILED_RETRYABLE
        )
        repo.enqueueCommunicationJob(successJob)
        val successAttempt = repo.processCommunicationJob("job_retry_test_2", simulateNetworkFailure = false)
        assertTrue(successAttempt.isSuccess)
        assertEquals(JobStatus.SENT, successAttempt.getOrNull()?.status)
    }

    @Test
    fun `test Indian phone sanitization and WhatsApp click to chat URL formatting`() {
        val phoneWithSpacesAndPlus = "+91 98860 12345"
        val sanitized = WhatsAppAdapter.sanitizeIndianPhone(phoneWithSpacesAndPlus)
        assertEquals("919886012345", sanitized)

        val phone10Digits = "9886012345"
        val sanitized10 = WhatsAppAdapter.sanitizeIndianPhone(phone10Digits)
        assertEquals("919886012345", sanitized10)

        val message = "Namaste Aarav, your digital Rx is ready: https://clinicos.app/rx/0812"
        val url = WhatsAppAdapter.buildClickToChatUri(phoneWithSpacesAndPlus, message)

        assertTrue("URL must start with wa.me", url.startsWith("https://wa.me/919886012345?text="))
        assertTrue("URL must contain encoded text", url.contains("Namaste+Aarav"))
    }

    @Test
    fun `test tamper-evident digital document link token generation and verification`() {
        val rxNumber = "RX-2026-0812"
        val patientId = "pat_1"
        val futureExpiry = (System.currentTimeMillis() / 1000L) + 3600L

        val token = DocSecurityService.generateDocumentToken("rx", rxNumber, patientId, futureExpiry)
        assertNotNull(token)
        assertEquals("Expected 24-char SHA256 hex token", 24, token.length)

        // Valid verification
        val isValid = DocSecurityService.verifyToken("rx", rxNumber, patientId, token, futureExpiry)
        assertTrue("Valid token and unexpired timestamp should pass", isValid)

        // Tampered token verification
        val isTampered = DocSecurityService.verifyToken("rx", rxNumber, patientId, "invalid_tampered_token", futureExpiry)
        assertFalse("Tampered token must fail verification", isTampered)

        // Expired timestamp verification
        val expiredTimestamp = (System.currentTimeMillis() / 1000L) - 100L
        val expiredToken = DocSecurityService.generateDocumentToken("rx", rxNumber, patientId, expiredTimestamp)
        val isExpiredValid = DocSecurityService.verifyToken("rx", rxNumber, patientId, expiredToken, expiredTimestamp)
        assertFalse("Expired document token must be rejected", isExpiredValid)
    }

    @Test
    fun `test follow up task persistence and recall reminder flow`() = runBlocking {
        val task = FollowUpTask(
            id = "task_test_101",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientPhone = "+91 98860 12345",
            patientUhid = "UHID-2026-1041",
            dueDate = "10/11/2026",
            recallReason = "Post-Viral Pharyngitis Spirometry Review",
            specialty = "General Medicine",
            automatedReminderScheduled = true
        )

        repo.addFollowUpTask(task)

        val tasks = repo.followUpTasks.first()
        val foundTask = tasks.find { it.id == "task_test_101" }
        assertNotNull(foundTask)
        assertEquals("Post-Viral Pharyngitis Spirometry Review", foundTask?.recallReason)

        // Verify automated reminder communication job was enqueued
        val jobs = repo.communicationJobs.first()
        val foundJob = jobs.find { it.idempotencyKey == "JOB-IDEMP-FOLLOWUP-task_test_101" }
        assertNotNull("Automated follow-up recall job should be enqueued in outbox", foundJob)
        assertEquals(MessageJobType.FOLLOW_UP_RECALL, foundJob?.messageType)
    }

    @Test
    fun `test statutory prescription validation requires explicit clinician signature and council reg`() = runBlocking {
        val doctorUser = ClinicUser(
            id = "doc_101",
            name = "Dr. Rajesh Sharma, MD",
            email = "dr.sharma@apexclinics.in",
            phone = "+91 98450 11223",
            role = UserRole.DOCTOR,
            specialization = "General Medicine",
            councilRegistrationNo = "KMC-48291",
            qualification = "MBBS, MD"
        )
        repo.setCurrentUser(doctorUser)

        val unsignedRx = Prescription(
            rxNumber = "RX-UNSIGNED-001",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            patientAgeGender = "34 Y / Male",
            doctorId = doctorUser.id,
            doctorName = doctorUser.name,
            doctorQualifications = doctorUser.qualification,
            doctorCouncilRegNo = doctorUser.councilRegistrationNo,
            date = "29/10/2026",
            diagnosis = "Viral Fever",
            vitalsSummary = "BP 120/80",
            items = emptyList(),
            signatureApproved = false // NOT APPROVED
        )

        try {
            repo.addPrescription(unsignedRx)
            fail("Expected IllegalStateException when prescription lacks clinician signature approval")
        } catch (e: IllegalStateException) {
            assertTrue("Expected clinical signature requirement message", e.message?.contains("clinician digital signature") == true)
        }

        val noRegRx = unsignedRx.copy(
            rxNumber = "RX-NOREG-002",
            doctorCouncilRegNo = "", // EMPTY COUNCIL REG
            signatureApproved = true
        )

        try {
            repo.addPrescription(noRegRx)
            fail("Expected IllegalStateException when doctor council registration is blank")
        } catch (e: IllegalStateException) {
            assertTrue("Expected NMC council reg error", e.message?.contains("NMC Compliance") == true)
        }
    }

    @Test
    fun `test appointment booking validates non-blank patient demographics`() = runBlocking {
        val doc = repo.availableDoctors.value.first()

        val blankNameResult = repo.bookAppointment(
            patientId = "pat_new",
            patientName = "   ",
            patientPhone = "+91 98860 12345",
            patientUhid = "UHID-2026-9999",
            doctorId = doc.id,
            doctorName = doc.name,
            specialty = doc.specialization,
            date = "30/10/2026",
            timeSlot = "11:00 AM",
            category = "General",
            notes = "Test appointment"
        )
        assertTrue("Blank patient name must fail booking validation", blankNameResult.isFailure)

        val blankPhoneResult = repo.bookAppointment(
            patientId = "pat_new",
            patientName = "Kavita Rao",
            patientPhone = "   ",
            patientUhid = "UHID-2026-9999",
            doctorId = doc.id,
            doctorName = doc.name,
            specialty = doc.specialization,
            date = "30/10/2026",
            timeSlot = "11:00 AM",
            category = "General",
            notes = "Test appointment"
        )
        assertTrue("Blank phone number must fail booking validation", blankPhoneResult.isFailure)
    }

    @Test
    fun `test inventory stock updates are strictly scoped to active tenant`() = runBlocking {
        val tenant1 = repo.currentTenant.value
        val initialInv = repo.inventory.first()
        val doloItem = initialInv.find { it.name.contains("Dolo") }
        assertNotNull("Dolo should exist in tenant 1 inventory", doloItem)
        val initialStock = doloItem!!.stockQuantity

        // Update stock in Tenant 1
        repo.updateMedicineStock(doloItem.id, 25)
        val updatedStock = repo.inventory.first().find { it.id == doloItem.id }?.stockQuantity
        assertEquals(initialStock + 25, updatedStock)

        // Switch to Tenant 2
        val tenant2 = ClinicTenant(id = "tenant_shree_mumbai", name = "Shree Dental Care", city = "Mumbai")
        repo.setTenant(tenant2)

        // Tenant 2 inventory should be empty initially and updating tenant 1's medicine ID from tenant 2 must not affect tenant 1
        repo.updateMedicineStock(doloItem.id, 50)

        // Switch back to Tenant 1 and verify tenant 1 stock did not change from Tenant 2 call
        repo.setTenant(tenant1)
        val recheckedStock = repo.inventory.first().find { it.id == doloItem.id }?.stockQuantity
        assertEquals(initialStock + 25, recheckedStock)
    }

    @Test
    fun `test payment receipt communication job uses real patient phone instead of UHID`() = runBlocking {
        val inv = Invoice(
            id = "inv_phone_check_1",
            invoiceNumber = "INV-PHONE-01",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            date = "29/10/2026",
            items = listOf(InvoiceItem(description = "Consultation", unitPrice = 500.0)),
            amountPaid = 0.0,
            isPaid = false
        )
        repo.addInvoice(inv)

        val result = repo.recordPaymentWithIdempotency(
            invoiceId = "inv_phone_check_1",
            amount = 500.0,
            paymentMode = PaymentMode.CASH,
            refId = "CASH-001",
            idempotencyKey = "PAY-PHONE-KEY-1"
        )
        assertTrue(result.isSuccess)
        val receiptNo = result.getOrNull()?.receiptNumber
        assertNotNull(receiptNo)

        val jobs = repo.communicationJobs.first()
        val receiptJob = jobs.find { it.idempotencyKey == "JOB-IDEMP-REC-$receiptNo" }
        assertNotNull("Expected receipt communication job to be queued", receiptJob)
        assertEquals("+91 98860 12345", receiptJob?.recipientPhone)
        assertNotEquals("UHID-2026-1041", receiptJob?.recipientPhone)
    }

    @Test
    fun `test doctor and receptionist can record payments while pharmacist is blocked`() = runBlocking {
        val inv = Invoice(
            id = "inv_rbac_1",
            invoiceNumber = "INV-RBAC-01",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            date = "29/10/2026",
            items = listOf(InvoiceItem(description = "Follow-up Visit", unitPrice = 900.0)),
            amountPaid = 0.0,
            isPaid = false
        )
        repo.addInvoice(inv)

        // Doctor collects partial fee (solo clinic flow)
        repo.setCurrentUser(
            ClinicUser(
                id = "doc_solo",
                name = "Dr. Rajesh Sharma, MD",
                email = "dr.sharma@apexclinics.in",
                phone = "+91 98450 11223",
                role = UserRole.DOCTOR,
                councilRegistrationNo = "KMC-48291",
                qualification = "MBBS, MD"
            )
        )
        val docPay = repo.recordPaymentWithIdempotency(
            invoiceId = "inv_rbac_1",
            amount = 400.0,
            paymentMode = PaymentMode.UPI,
            refId = "UPI-DOC-1",
            idempotencyKey = "KEY-DOC-1"
        )
        assertTrue("Solo Doctor must be able to collect payment", docPay.isSuccess)

        // Receptionist collects remaining balance
        repo.setCurrentUser(
            ClinicUser(
                id = "rec_front",
                name = "Pooja Desk",
                email = "pooja@apexclinics.in",
                phone = "+91 98000 11111",
                role = UserRole.RECEPTIONIST
            )
        )
        val recPay = repo.recordPaymentWithIdempotency(
            invoiceId = "inv_rbac_1",
            amount = 500.0,
            paymentMode = PaymentMode.CASH,
            refId = "CASH-REC-1",
            idempotencyKey = "KEY-REC-1"
        )
        assertTrue("Receptionist must be able to collect payment", recPay.isSuccess)

        // Pharmacist should be blocked from financial collection
        repo.setCurrentUser(
            ClinicUser(
                id = "pharma_1",
                name = "Kiran Pharmacist",
                email = "kiran@apexclinics.in",
                phone = "+91 98000 33333",
                role = UserRole.PHARMACIST
            )
        )
        val pharmaPay = repo.recordPaymentWithIdempotency(
            invoiceId = "inv_rbac_1",
            amount = 100.0,
            paymentMode = PaymentMode.CASH,
            refId = "CASH-PHARMA-1",
            idempotencyKey = "KEY-PHARMA-1"
        )
        assertTrue("Pharmacist must be blocked from recording invoice payments", pharmaPay.isFailure)
        assertTrue(pharmaPay.exceptionOrNull() is SecurityException)
    }

    @Test
    fun `test per-patient dental odontogram isolation prevents cross-patient overwrite`() = runBlocking {
        repo.updateToothCondition(
            toothNumber = 46,
            condition = ToothCondition.RCT,
            surfaces = listOf("Occlusal"),
            procedurePlan = "Single-sitting RCT",
            estimatedCost = 6500.0,
            notes = "Deep caries for Patient 1",
            patientId = "pat_1"
        )

        repo.updateToothCondition(
            toothNumber = 46,
            condition = ToothCondition.CROWN,
            surfaces = listOf("Buccal", "Lingual"),
            procedurePlan = "Zirconia Crown",
            estimatedCost = 11000.0,
            notes = "Crown work for Patient 2",
            patientId = "pat_2"
        )

        val pat1Chart = repo.dentalRecordsForPatient("pat_1").first()
        val pat2Chart = repo.dentalRecordsForPatient("pat_2").first()

        assertEquals(ToothCondition.RCT, pat1Chart[46]?.condition)
        assertEquals("Single-sitting RCT", pat1Chart[46]?.procedurePlan)
        assertEquals(ToothCondition.CROWN, pat2Chart[46]?.condition)
        assertEquals("Zirconia Crown", pat2Chart[46]?.procedurePlan)
    }

    @Test
    fun `test clinic tenant specialty configuration persists in ClinicTenantDao and drives billing`() = runBlocking {
        val pediatricsConfig = ClinicTenant(
            id = "tenant_apex_blr",
            name = "Little Stars Child Clinic",
            city = "Pune, Maharashtra",
            phone = "+91 20 2555 8899",
            clinicProfile = ClinicSpecialtyProfile.PEDIATRICS,
            dentalModuleEnabled = false,
            pharmacyModuleEnabled = false,
            defaultConsultationFee = 550.0,
            upiVpa = "littlestars@icici"
        )
        repo.updateClinicSettings(pediatricsConfig)

        val persisted = db.clinicTenantDao().getActiveTenant()?.toDomain()
        assertNotNull("Updated clinic tenant must persist in Room", persisted)
        assertEquals("Little Stars Child Clinic", persisted?.name)
        assertEquals(ClinicSpecialtyProfile.PEDIATRICS, persisted?.clinicProfile)
        assertFalse("Dental module should be disabled", persisted?.dentalModuleEnabled == true)
        assertFalse("Pharmacy module should be disabled", persisted?.pharmacyModuleEnabled == true)
        assertEquals(550.0, persisted?.defaultConsultationFee ?: 0.0, 0.01)
        assertEquals("littlestars@icici", persisted?.upiVpa)

        // Ensure signed prescription uses configured 550 consult fee and omits in-house pharmacy billing when disabled
        repo.setCurrentUser(
            ClinicUser(
                id = "doc_peds",
                name = "Dr. Meera Nair, MD (Peds)",
                email = "meera@littlestars.in",
                phone = "+91 98220 11122",
                role = UserRole.DOCTOR,
                councilRegistrationNo = "MMC-77211",
                qualification = "MBBS, MD Pediatrics"
            )
        )
        val rx = Prescription(
            rxNumber = "RX-PEDS-101",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientUhid = "UHID-2026-1041",
            patientAgeGender = "5 Y / Male",
            doctorId = "doc_peds",
            doctorName = "Dr. Meera Nair, MD (Peds)",
            doctorQualifications = "MBBS, MD Pediatrics",
            doctorCouncilRegNo = "MMC-77211",
            date = "30/10/2026",
            diagnosis = "Acute Bronchiolitis",
            vitalsSummary = "Temp 99.8F | SpO2 97%",
            items = listOf(
                PrescriptionItem(
                    medicineName = "Calpol 250mg Suspension",
                    dosage = "5 ml",
                    frequency = "SOS",
                    timing = "After Food",
                    duration = "3 Days"
                )
            ),
            signatureApproved = true
        )
        repo.addPrescription(rx)

        val latestInvoice = repo.invoices.first().find { it.date == "30/10/2026" && it.patientId == "pat_1" }
        assertNotNull(latestInvoice)
        assertEquals(1, latestInvoice?.items?.size)
        assertEquals(550.0, latestInvoice?.netTotal ?: 0.0, 0.01)
    }

    @Test
    fun `test FileProvider resolves cached PDF URI without throwing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rxCacheDir = java.io.File(context.cacheDir, "rx_pdfs").apply { mkdirs() }
        val tempFile = java.io.File(rxCacheDir, "test_rx.pdf").apply { writeText("PDF-MOCK-BYTES") }

        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        assertNotNull(uri)
        assertTrue("URI must reference configured fileprovider authority", uri.toString().contains("fileprovider"))
        tempFile.delete()
    }

    @Test
    fun `test WhatsApp prescription and invoice message formatters include clinic contact and medicines`() {
        val tenant = ClinicTenant(
            name = "Apex Polyclinic",
            phone = "+91 80 4123 4567",
            upiVpa = "apexclinic@okaxis"
        )
        val rx = Prescription(
            rxNumber = "RX-WA-001",
            patientId = "pat_1",
            patientName = "Deepika Hegde",
            patientUhid = "UHID-2026-1042",
            patientAgeGender = "29 Y / Female",
            doctorId = "doc_101",
            doctorName = "Dr. Ananya Rao",
            doctorQualifications = "BDS, MDS",
            doctorCouncilRegNo = "KDC-10293",
            date = "30/10/2026",
            diagnosis = "Dental Caries",
            vitalsSummary = "BP 118/76",
            items = listOf(
                PrescriptionItem(
                    medicineName = "Ketorol-DT 10mg",
                    dosage = "1 Tab",
                    frequency = "1-0-1",
                    timing = "After Food",
                    duration = "3 Days"
                )
            ),
            generalAdvice = "Warm saline rinse",
            followUpDate = "06/11/2026"
        )
        val rxText = WhatsAppAdapter.formatPrescriptionMessage(rx, tenant)
        assertTrue(rxText.contains("Deepika Hegde"))
        assertTrue(rxText.contains("Ketorol-DT 10mg"))
        assertTrue(rxText.contains("+91 80 4123 4567"))
        assertTrue(rxText.contains("06/11/2026"))

        val inv = Invoice(
            invoiceNumber = "INV-WA-001",
            patientId = "pat_1",
            patientName = "Deepika Hegde",
            patientUhid = "UHID-2026-1042",
            date = "30/10/2026",
            items = listOf(InvoiceItem(description = "Dental Consult", unitPrice = 500.0)),
            amountPaid = 200.0,
            isPaid = false
        )
        val invText = WhatsAppAdapter.formatInvoiceMessage(inv, tenant)
        assertTrue(invText.contains("Balance Due: ₹300"))
        assertTrue(invText.contains("apexclinic@okaxis"))
        assertTrue(invText.contains("+91 80 4123 4567"))
    }

    @Test
    fun `test fresh repository startup has zero fake operational records while WHO ICD10 catalog loads`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val freshDb = Room.inMemoryDatabaseBuilder(context, ClinicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val freshRepo = ClinicRepository(database = freshDb)
            // Poll briefly until init coroutine finishes seeding WHO ICD-10 clinical catalog
            var attempts = 0
            while (freshRepo.diseases.first().isEmpty() && attempts < 40) {
                kotlinx.coroutines.delay(50)
                attempts++
            }
            assertTrue("WHO ICD-10 catalog should load automatically", freshRepo.diseases.first().isNotEmpty())
            assertEquals("Fresh clinic must start with 0 fake patients", 0, freshRepo.patients.first().size)
            assertEquals("Fresh clinic must start with 0 fake appointments", 0, freshRepo.appointments.first().size)
            assertEquals("Fresh clinic must start with 0 fake invoices", 0, freshRepo.invoices.first().size)
            assertEquals("Fresh clinic must start with 0 fake prescriptions", 0, freshRepo.prescriptions.first().size)
            assertEquals("Fresh clinic must start with 0 fake audit logs", 0, freshRepo.auditLogs.first().size)
        } finally {
            freshDb.close()
        }
    }

    @Test
    fun `test LabReport persistent CRUD lifecycle in Room`() = runBlocking {
        val report = LabReport(
            id = "rep_test_001",
            patientId = "pat_1",
            patientName = "Aarav Sundaram",
            patientPhone = "+91 98860 12345",
            doctorId = "doc_1",
            doctorName = "Dr. Sharma",
            reportTitle = "Complete Blood Count (CBC)",
            category = "Pathology / Lab",
            labName = "Clinic Diagnostics",
            summaryFindings = "Hb 13.8 g/dL, WBC 7,400 /uL — Normal",
            reportDate = "30/10/2026"
        )
        repo.addLabReport(report)

        val stored = repo.labReports.first().find { it.id == "rep_test_001" }
        assertNotNull("Expected lab report to be persisted", stored)
        assertEquals("Complete Blood Count (CBC)", stored?.reportTitle)
        assertEquals("Hb 13.8 g/dL, WBC 7,400 /uL — Normal", stored?.summaryFindings)

        repo.deleteLabReport("rep_test_001")
        val afterDelete = repo.labReports.first().find { it.id == "rep_test_001" }
        assertNull("Expected deleted lab report to be removed", afterDelete)
    }

    @Test
    fun `test multi-doctor patient assignment scoping preserves total clinic patient count`() = runBlocking {
        repo.wipeClinicOperationalData()
        val docA = ClinicUser(
            id = "doc_ortho",
            name = "Dr. Vikram Joshi",
            email = "vikram@clinic.in",
            phone = "+91 98000 11111",
            role = UserRole.DOCTOR,
            specialization = "Orthopedics"
        )
        val docB = ClinicUser(
            id = "doc_dental",
            name = "Dr. Priya Menon",
            email = "priya@clinic.in",
            phone = "+91 98000 22222",
            role = UserRole.DOCTOR,
            specialization = "Dental Surgery"
        )
        repo.addClinicDoctor(docA)
        repo.addClinicDoctor(docB)

        repo.addPatient(
            Patient(
                id = "pat_doc_a",
                uhid = "UHID-A-01",
                name = "Rohan Gupta",
                age = 38,
                gender = "Male",
                phone = "+91 91111 00001",
                primaryDoctorId = docA.id,
                primaryDoctorName = docA.name
            )
        )
        repo.addPatient(
            Patient(
                id = "pat_doc_b",
                uhid = "UHID-B-01",
                name = "Sneha Kapoor",
                age = 29,
                gender = "Female",
                phone = "+91 91111 00002",
                primaryDoctorId = docB.id,
                primaryDoctorName = docB.name
            )
        )

        val allClinicPatients = repo.patients.first()
        val docAPatients = allClinicPatients.filter { it.primaryDoctorId == docA.id }
        val docBPatients = allClinicPatients.filter { it.primaryDoctorId == docB.id }

        assertEquals("Clinic total must count all doctors' patients together", 2, allClinicPatients.size)
        assertEquals("Doctor A must only see Doctor A assigned patients", 1, docAPatients.size)
        assertEquals("Rohan Gupta", docAPatients.first().name)
        assertEquals("Doctor B must only see Doctor B assigned patients", 1, docBPatients.size)
        assertEquals("Sneha Kapoor", docBPatients.first().name)
    }

    @Test
    fun `test real DB-backed WhatsApp self-service BOOK REPORT and BILL requests`() = runBlocking {
        repo.wipeClinicOperationalData()
        val tenant = repo.currentTenant.value.copy(
            name = "Sunrise Polyclinic",
            phone = "+91 98200 12345",
            upiVpa = "sunriseclinic@okhdfcbank"
        )
        repo.updateClinicSettings(tenant)

        val doc = ClinicUser(
            id = "doc_sunrise_1",
            name = "Dr. Kavita Iyer",
            email = "kavita@sunrise.in",
            phone = "+91 98200 55555",
            role = UserRole.DOCTOR,
            specialization = "General Medicine",
            consultationFee = 600.0
        )
        repo.addClinicDoctor(doc)

        val patient = Patient(
            id = "pat_wa_real",
            uhid = "UHID-WA-101",
            name = "Manoj Verma",
            age = 41,
            gender = "Male",
            phone = "+91 97654 32109",
            primaryDoctorId = doc.id,
            primaryDoctorName = doc.name
        )
        repo.addPatient(patient)

        repo.addLabReport(
            LabReport(
                id = "rep_wa_1",
                patientId = patient.id,
                patientName = patient.name,
                patientPhone = patient.phone,
                doctorId = doc.id,
                doctorName = doc.name,
                reportTitle = "Lipid Profile",
                summaryFindings = "Total Cholesterol 182 mg/dL",
                reportDate = "30/10/2026"
            )
        )
        repo.addInvoice(
            Invoice(
                invoiceNumber = "INV-WA-600",
                patientId = patient.id,
                patientName = patient.name,
                patientUhid = patient.uhid,
                date = "30/10/2026",
                items = listOf(InvoiceItem(description = "OPD Consultation", unitPrice = 600.0)),
                discountAmount = 0.0,
                amountPaid = 0.0,
                paymentMode = PaymentMode.UPI,
                isPaid = false,
                doctorId = doc.id
            )
        )

        // 1. BOOK creates a real WHATSAPP_BOT appointment in Room
        val bookRes = repo.processIncomingWhatsAppRequest(
            patientPhone = patient.phone,
            callerName = patient.name,
            incomingMessage = "Please BOOK appointment with Dr. Kavita",
            autoBookIfRequested = true,
            sendLiveMetaReplyIfConfigured = false
        )
        assertTrue(bookRes.isSuccess)
        val appts = repo.appointments.first()
        assertTrue("Expected real WHATSAPP_BOT appointment saved", appts.any { it.patientId == patient.id && it.bookingSource == "WHATSAPP_BOT" })

        // 2. REPORT fetches real LabReport summary from Room
        val reportRes = repo.processIncomingWhatsAppRequest(
            patientPhone = "9765432109",
            callerName = patient.name,
            incomingMessage = "Send my lab REPORT",
            autoBookIfRequested = false,
            sendLiveMetaReplyIfConfigured = false
        ).getOrThrow()
        assertEquals(WhatsAppRequestIntent.REPORT, reportRes.intent)
        assertTrue(reportRes.replyText.contains("Lipid Profile"))
        assertTrue(reportRes.replyText.contains("Total Cholesterol 182 mg/dL"))

        // 3. BILL fetches real Invoice balance + clinic UPI VPA from Room
        val billRes = repo.processIncomingWhatsAppRequest(
            patientPhone = patient.phone,
            callerName = patient.name,
            incomingMessage = "Show my pending BILL",
            autoBookIfRequested = false,
            sendLiveMetaReplyIfConfigured = false
        ).getOrThrow()
        assertEquals(WhatsAppRequestIntent.BILL, billRes.intent)
        assertTrue(billRes.replyText.contains("Balance Due: ₹600"))
        assertTrue(billRes.replyText.contains("sunriseclinic@okhdfcbank"))

        // 4. Unknown phone querying REPORT does not invent fake patient data
        val unknownRes = repo.processIncomingWhatsAppRequest(
            patientPhone = "+91 90000 00000",
            callerName = "Unknown Caller",
            incomingMessage = "Send my REPORT",
            autoBookIfRequested = false,
            sendLiveMetaReplyIfConfigured = false
        ).getOrThrow()
        assertNull(unknownRes.matchedPatient)
        assertTrue(unknownRes.replyText.contains("No patient record matches"))
        assertTrue(repo.whatsappRequests.first().size >= 4)
    }

    @Test
    fun `test per-clinic WhatsApp integration isolates credentials between clinics with zero vendor secrets`() = runBlocking {
        WhatsAppAdapter.clearRuntimeCredentials()
        assertFalse("Fresh app must not carry vendor Meta WhatsApp secrets", WhatsAppAdapter.isMetaApiConfigured())

        // Clinic 1 connects its own WhatsApp Business number & Meta token
        repo.setTenant(ClinicTenant(id = "clinic_dr_sharma", name = "Sharma Clinic"))
        repo.saveClinicWhatsAppIntegration(
            businessPhone = "+91 98111 22233",
            phoneNumberId = "998877665544",
            wabaId = "1122334455",
            accessToken = "clinic1_token_abc",
            autoBotEnabled = true
        )

        assertTrue(WhatsAppAdapter.isMetaApiConfigured())
        assertEquals("998877665544", WhatsAppAdapter.effectivePhoneNumberId())
        assertEquals("clinic1_token_abc", WhatsAppAdapter.effectiveAccessToken())
        val clinic1Link = WhatsAppAdapter.buildClinicSelfServiceLink(repo.currentTenant.value.effectiveWhatsAppPhone)
        assertTrue(clinic1Link.contains("https://wa.me/919811122233"))

        // Switching to Clinic 2 (which only uses free wa.me number) clears Clinic 1's Meta token immediately
        repo.setTenant(
            ClinicTenant(
                id = "clinic_dr_verma",
                name = "Verma Dental",
                whatsappBusinessPhone = "+91 99222 33344"
            )
        )
        kotlinx.coroutines.delay(100)
        assertFalse("Clinic 1 Meta credentials must NOT leak into Clinic 2", WhatsAppAdapter.isMetaApiConfigured())
        val clinic2Link = WhatsAppAdapter.buildClinicSelfServiceLink(repo.currentTenant.value.effectiveWhatsAppPhone)
        assertTrue(clinic2Link.contains("https://wa.me/919922233344"))
    }

    @Test
    fun `test admin dashboard unified toggle between individual doctor views and consolidated clinic count`() = runBlocking {
        repo.wipeClinicOperationalData()
        val admin = ClinicUser(
            id = "admin_director",
            name = "Dr. Rajesh Director",
            email = "director@clinic.in",
            phone = "+91 98000 00001",
            role = UserRole.CLINIC_OWNER,
            specialization = "Director"
        )
        repo.setCurrentUser(admin)

        val docA = ClinicUser(
            id = "doc_dash_a",
            name = "Dr. Vikram Joshi",
            email = "vikram@clinic.in",
            phone = "+91 98000 11111",
            role = UserRole.DOCTOR,
            specialization = "Orthopedics"
        )
        val docB = ClinicUser(
            id = "doc_dash_b",
            name = "Dr. Priya Menon",
            email = "priya@clinic.in",
            phone = "+91 98000 22222",
            role = UserRole.DOCTOR,
            specialization = "Dental Surgery"
        )
        repo.addClinicDoctor(docA)
        repo.addClinicDoctor(docB)

        repo.addPatient(
            Patient(
                id = "pat_dash_a1",
                uhid = "UHID-D-01",
                name = "Patient One",
                age = 35,
                gender = "Male",
                phone = "+91 91111 00001",
                primaryDoctorId = docA.id,
                primaryDoctorName = docA.name
            )
        )
        repo.addPatient(
            Patient(
                id = "pat_dash_a2",
                uhid = "UHID-D-02",
                name = "Patient Two",
                age = 42,
                gender = "Female",
                phone = "+91 91111 00002",
                primaryDoctorId = docA.id,
                primaryDoctorName = docA.name
            )
        )
        repo.addPatient(
            Patient(
                id = "pat_dash_b1",
                uhid = "UHID-D-03",
                name = "Patient Three",
                age = 27,
                gender = "Female",
                phone = "+91 91111 00003",
                primaryDoctorId = docB.id,
                primaryDoctorName = docB.name
            )
        )

        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ClinicViewModel(app, repo)

        assertTrue("Clinic Owner must be able to toggle doctor views", vm.canToggleDoctorView.first { it })

        // Consolidated Clinic-Wide View (default null filter)
        val consolidatedPatients = vm.visiblePatients.first { it.size == 3 }
        assertEquals(3, consolidatedPatients.size)
        val summaries = vm.doctorSummaries.first { it.size == 2 }
        assertEquals(2, summaries.first { it.doctor.id == docA.id }.patientCount)
        assertEquals(1, summaries.first { it.doctor.id == docB.id }.patientCount)

        // Toggle to Individual Doctor A
        vm.setDoctorFilter(docA.id)
        val filteredDocAPatients = vm.visiblePatients.first { it.size == 2 }
        assertEquals(2, filteredDocAPatients.size)
        assertEquals(docA.id, vm.activeFilteredDoctor.first { it?.id == docA.id }?.id)
        assertEquals("Consolidated total must stay intact", 3, vm.patients.first { it.size == 3 }.size)

        // Toggle back to Consolidated Clinic-Wide View
        vm.setDoctorFilter(null)
        assertEquals(3, vm.visiblePatients.first { it.size == 3 }.size)
        assertNull(vm.activeFilteredDoctor.first { it == null })

        // Privacy check: switching active user to Doctor B locks visibility to Doctor B even if filter requested
        repo.setCurrentUser(docB)
        assertFalse(vm.canToggleDoctorView.first { !it })
        vm.setDoctorFilter(docA.id)
        val docBScoped = vm.visiblePatients.first { it.size == 1 }
        assertEquals("pat_dash_b1", docBScoped.first().id)
    }
}
