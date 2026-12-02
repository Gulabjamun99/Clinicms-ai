package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.models.*

@Entity(tableName = "patients")
data class PatientEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val uhid: String,
    val name: String,
    val age: Int,
    val gender: String,
    val phone: String,
    val email: String,
    val address: String,
    val bloodGroup: String,
    val allergies: List<String>,
    val chronicConditions: List<String>,
    val ongoingMedications: List<String>,
    val emergencyContactName: String,
    val emergencyContactPhone: String,
    val tags: List<String>,
    val primaryDoctorId: String = "",
    val primaryDoctorName: String = "",
    val registeredDate: String
) {
    fun toDomain() = Patient(
        id = id,
        uhid = uhid,
        name = name,
        age = age,
        gender = gender,
        phone = phone,
        email = email,
        address = address,
        bloodGroup = bloodGroup,
        allergies = allergies,
        chronicConditions = chronicConditions,
        ongoingMedications = ongoingMedications,
        emergencyContactName = emergencyContactName,
        emergencyContactPhone = emergencyContactPhone,
        tags = tags,
        primaryDoctorId = primaryDoctorId,
        primaryDoctorName = primaryDoctorName,
        registeredDate = registeredDate
    )

    companion object {
        fun fromDomain(p: Patient, tenantId: String) = PatientEntity(
            id = p.id,
            tenantId = tenantId,
            uhid = p.uhid,
            name = p.name,
            age = p.age,
            gender = p.gender,
            phone = p.phone,
            email = p.email,
            address = p.address,
            bloodGroup = p.bloodGroup,
            allergies = p.allergies,
            chronicConditions = p.chronicConditions,
            ongoingMedications = p.ongoingMedications,
            emergencyContactName = p.emergencyContactName,
            emergencyContactPhone = p.emergencyContactPhone,
            tags = p.tags,
            primaryDoctorId = p.primaryDoctorId,
            primaryDoctorName = p.primaryDoctorName,
            registeredDate = p.registeredDate
        )
    }
}

@Entity(tableName = "appointments")
data class AppointmentEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val patientId: String,
    val patientName: String,
    val patientPhone: String,
    val patientUhid: String,
    val doctorId: String,
    val doctorName: String,
    val specialty: String,
    val date: String,
    val timeSlot: String,
    val durationMinutes: Int,
    val category: String,
    val status: String,
    val tokenNumber: String,
    val notes: String,
    val checkedInTime: String?,
    val bookingSource: String = "CLINIC_DESK"
) {
    fun toDomain() = Appointment(
        id = id,
        patientId = patientId,
        patientName = patientName,
        patientPhone = patientPhone,
        patientUhid = patientUhid,
        doctorId = doctorId,
        doctorName = doctorName,
        specialty = specialty,
        date = date,
        timeSlot = timeSlot,
        durationMinutes = durationMinutes,
        category = category,
        status = AppointmentStatus.valueOf(status),
        tokenNumber = tokenNumber,
        notes = notes,
        checkedInTime = checkedInTime,
        bookingSource = bookingSource
    )

    companion object {
        fun fromDomain(a: Appointment, tenantId: String) = AppointmentEntity(
            id = a.id,
            tenantId = tenantId,
            patientId = a.patientId,
            patientName = a.patientName,
            patientPhone = a.patientPhone,
            patientUhid = a.patientUhid,
            doctorId = a.doctorId,
            doctorName = a.doctorName,
            specialty = a.specialty,
            date = a.date,
            timeSlot = a.timeSlot,
            durationMinutes = a.durationMinutes,
            category = a.category,
            status = a.status.name,
            tokenNumber = a.tokenNumber,
            notes = a.notes,
            checkedInTime = a.checkedInTime,
            bookingSource = a.bookingSource
        )
    }
}

@Entity(tableName = "prescriptions")
data class PrescriptionEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val rxNumber: String,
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
    val investigationsAdvised: List<String>,
    val generalAdvice: String,
    val followUpDate: String,
    val isFinalized: Boolean,
    val signatureApproved: Boolean
) {
    fun toDomain() = Prescription(
        id = id,
        rxNumber = rxNumber,
        patientId = patientId,
        patientName = patientName,
        patientUhid = patientUhid,
        patientAgeGender = patientAgeGender,
        doctorId = doctorId,
        doctorName = doctorName,
        doctorQualifications = doctorQualifications,
        doctorCouncilRegNo = doctorCouncilRegNo,
        date = date,
        diagnosis = diagnosis,
        vitalsSummary = vitalsSummary,
        items = items,
        investigationsAdvised = investigationsAdvised,
        generalAdvice = generalAdvice,
        followUpDate = followUpDate,
        isFinalized = isFinalized,
        signatureApproved = signatureApproved
    )

    companion object {
        fun fromDomain(rx: Prescription, tenantId: String) = PrescriptionEntity(
            id = rx.id,
            tenantId = tenantId,
            rxNumber = rx.rxNumber,
            patientId = rx.patientId,
            patientName = rx.patientName,
            patientUhid = rx.patientUhid,
            patientAgeGender = rx.patientAgeGender,
            doctorId = rx.doctorId,
            doctorName = rx.doctorName,
            doctorQualifications = rx.doctorQualifications,
            doctorCouncilRegNo = rx.doctorCouncilRegNo,
            date = rx.date,
            diagnosis = rx.diagnosis,
            vitalsSummary = rx.vitalsSummary,
            items = rx.items,
            investigationsAdvised = rx.investigationsAdvised,
            generalAdvice = rx.generalAdvice,
            followUpDate = rx.followUpDate,
            isFinalized = rx.isFinalized,
            signatureApproved = rx.signatureApproved
        )
    }
}

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val invoiceNumber: String,
    val patientId: String,
    val patientName: String,
    val patientUhid: String,
    val date: String,
    val items: List<InvoiceItem>,
    val discountAmount: Double,
    val amountPaid: Double,
    val paymentMode: String,
    val paymentReference: String,
    val isPaid: Boolean,
    val appointmentId: String? = null,
    val doctorId: String = "",
    val receiptNumber: String? = null,
    val idempotencyKey: String? = null,
    val secureDocToken: String = "",
    val secureDocUrl: String = ""
) {
    fun toDomain() = Invoice(
        id = id,
        invoiceNumber = invoiceNumber,
        patientId = patientId,
        patientName = patientName,
        patientUhid = patientUhid,
        date = date,
        items = items,
        discountAmount = discountAmount,
        amountPaid = amountPaid,
        paymentMode = PaymentMode.valueOf(paymentMode),
        paymentReference = paymentReference,
        isPaid = isPaid,
        appointmentId = appointmentId,
        doctorId = doctorId,
        receiptNumber = receiptNumber,
        idempotencyKey = idempotencyKey,
        secureDocToken = secureDocToken,
        secureDocUrl = secureDocUrl
    )

    companion object {
        fun fromDomain(inv: Invoice, tenantId: String) = InvoiceEntity(
            id = inv.id,
            tenantId = tenantId,
            invoiceNumber = inv.invoiceNumber,
            patientId = inv.patientId,
            patientName = inv.patientName,
            patientUhid = inv.patientUhid,
            date = inv.date,
            items = inv.items,
            discountAmount = inv.discountAmount,
            amountPaid = inv.amountPaid,
            paymentMode = inv.paymentMode.name,
            paymentReference = inv.paymentReference,
            isPaid = inv.isPaid,
            appointmentId = inv.appointmentId,
            doctorId = inv.doctorId,
            receiptNumber = inv.receiptNumber,
            idempotencyKey = inv.idempotencyKey,
            secureDocToken = inv.secureDocToken,
            secureDocUrl = inv.secureDocUrl
        )
    }
}

@Entity(tableName = "dental_teeth", primaryKeys = ["tenantId", "patientId", "toothNumber"])
data class DentalToothEntity(
    val tenantId: String,
    val patientId: String,
    val toothNumber: Int,
    val condition: String,
    val surfaces: List<String>,
    val procedurePlan: String,
    val estimatedCost: Double,
    val notes: String
) {
    fun toDomain() = DentalToothRecord(
        toothNumber = toothNumber,
        patientId = patientId,
        condition = ToothCondition.valueOf(condition),
        surfaces = surfaces,
        procedurePlan = procedurePlan,
        estimatedCost = estimatedCost,
        notes = notes
    )

    companion object {
        fun fromDomain(d: DentalToothRecord, tenantId: String, patientId: String = d.patientId) = DentalToothEntity(
            tenantId = tenantId,
            patientId = patientId,
            toothNumber = d.toothNumber,
            condition = d.condition.name,
            surfaces = d.surfaces,
            procedurePlan = d.procedurePlan,
            estimatedCost = d.estimatedCost,
            notes = d.notes
        )
    }
}

@Entity(tableName = "clinic_tenants")
data class ClinicTenantEntity(
    @PrimaryKey val id: String,
    val name: String,
    val tagline: String,
    val city: String,
    val address: String,
    val phone: String,
    val email: String,
    val gstin: String,
    val registrationNo: String,
    val currencySymbol: String,
    val defaultTaxPercent: Double,
    val clinicProfile: String,
    val dentalModuleEnabled: Boolean,
    val pharmacyModuleEnabled: Boolean,
    val queueModuleEnabled: Boolean = true,
    val aiEmrModuleEnabled: Boolean = true,
    val billingModuleEnabled: Boolean = true,
    val whatsappModuleEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val soloPractice: Boolean = false,
    val defaultConsultationFee: Double,
    val upiVpa: String,
    val whatsappBusinessPhone: String = "",
    val whatsappPhoneNumberId: String = "",
    val whatsappWabaId: String = "",
    val whatsappAutoBotEnabled: Boolean = false,
    val whatsappCloudToken: String = "",
    val activeSpecialties: List<String>,
    val isActiveTenant: Boolean = true
) {
    fun toDomain() = ClinicTenant(
        id = id,
        name = name,
        tagline = tagline,
        city = city,
        address = address,
        phone = phone,
        email = email,
        gstin = gstin,
        registrationNo = registrationNo,
        currencySymbol = currencySymbol,
        defaultTaxPercent = defaultTaxPercent,
        clinicProfile = runCatching { ClinicSpecialtyProfile.valueOf(clinicProfile) }
            .getOrDefault(ClinicSpecialtyProfile.MULTISPECIALTY),
        dentalModuleEnabled = dentalModuleEnabled,
        pharmacyModuleEnabled = pharmacyModuleEnabled,
        queueModuleEnabled = queueModuleEnabled,
        aiEmrModuleEnabled = aiEmrModuleEnabled,
        billingModuleEnabled = billingModuleEnabled,
        whatsappModuleEnabled = whatsappModuleEnabled,
        onboardingCompleted = onboardingCompleted,
        soloPractice = soloPractice,
        defaultConsultationFee = defaultConsultationFee,
        upiVpa = upiVpa,
        whatsappBusinessPhone = whatsappBusinessPhone,
        whatsappPhoneNumberId = whatsappPhoneNumberId,
        whatsappWabaId = whatsappWabaId,
        whatsappAutoBotEnabled = whatsappAutoBotEnabled,
        activeSpecialties = activeSpecialties
    )

    companion object {
        fun fromDomain(
            t: ClinicTenant,
            isActiveTenant: Boolean = true,
            whatsappCloudToken: String = ""
        ) = ClinicTenantEntity(
            id = t.id,
            name = t.name,
            tagline = t.tagline,
            city = t.city,
            address = t.address,
            phone = t.phone,
            email = t.email,
            gstin = t.gstin,
            registrationNo = t.registrationNo,
            currencySymbol = t.currencySymbol,
            defaultTaxPercent = t.defaultTaxPercent,
            clinicProfile = t.clinicProfile.name,
            dentalModuleEnabled = t.dentalModuleEnabled,
            pharmacyModuleEnabled = t.pharmacyModuleEnabled,
            queueModuleEnabled = t.queueModuleEnabled,
            aiEmrModuleEnabled = t.aiEmrModuleEnabled,
            billingModuleEnabled = t.billingModuleEnabled,
            whatsappModuleEnabled = t.whatsappModuleEnabled,
            onboardingCompleted = t.onboardingCompleted,
            soloPractice = t.soloPractice,
            defaultConsultationFee = t.defaultConsultationFee,
            upiVpa = t.upiVpa,
            whatsappBusinessPhone = t.whatsappBusinessPhone,
            whatsappPhoneNumberId = t.whatsappPhoneNumberId,
            whatsappWabaId = t.whatsappWabaId,
            whatsappAutoBotEnabled = t.whatsappAutoBotEnabled,
            whatsappCloudToken = whatsappCloudToken,
            activeSpecialties = t.activeSpecialties,
            isActiveTenant = isActiveTenant
        )
    }
}

@Entity(tableName = "inventory_medicines")
data class InventoryMedicineEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val name: String,
    val genericFormula: String,
    val manufacturer: String,
    val batchNumber: String,
    val expiryDate: String,
    val stockQuantity: Int,
    val reorderLevel: Int,
    val unitPrice: Double
) {
    fun toDomain() = InventoryMedicine(
        id = id,
        name = name,
        genericFormula = genericFormula,
        manufacturer = manufacturer,
        batchNumber = batchNumber,
        expiryDate = expiryDate,
        stockQuantity = stockQuantity,
        reorderLevel = reorderLevel,
        unitPrice = unitPrice
    )

    companion object {
        fun fromDomain(m: InventoryMedicine, tenantId: String) = InventoryMedicineEntity(
            id = m.id,
            tenantId = tenantId,
            name = m.name,
            genericFormula = m.genericFormula,
            manufacturer = m.manufacturer,
            batchNumber = m.batchNumber,
            expiryDate = m.expiryDate,
            stockQuantity = m.stockQuantity,
            reorderLevel = m.reorderLevel,
            unitPrice = m.unitPrice
        )
    }
}

@Entity(tableName = "diseases")
data class DiseaseEntity(
    @PrimaryKey val icd10Code: String,
    val tenantId: String,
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
) {
    fun toDomain() = DiseaseTerminology(
        icd10Code = icd10Code,
        nameEn = nameEn,
        nameHi = nameHi,
        specialty = specialty,
        organSystem = organSystem,
        codeSystem = codeSystem,
        whoChapter = whoChapter,
        categoryBlock = categoryBlock,
        sourceUrl = sourceUrl,
        clinicalGuideline = clinicalGuideline,
        standardDosageRecommendation = standardDosageRecommendation,
        disclaimer = disclaimer,
        commonSymptoms = commonSymptoms,
        recommendedInvestigations = recommendedInvestigations,
        generalAdvice = generalAdvice
    )

    companion object {
        fun fromDomain(d: DiseaseTerminology, tenantId: String) = DiseaseEntity(
            icd10Code = d.icd10Code,
            tenantId = tenantId,
            nameEn = d.nameEn,
            nameHi = d.nameHi,
            specialty = d.specialty,
            organSystem = d.organSystem,
            codeSystem = d.codeSystem,
            whoChapter = d.whoChapter,
            categoryBlock = d.categoryBlock,
            sourceUrl = d.sourceUrl,
            clinicalGuideline = d.clinicalGuideline,
            standardDosageRecommendation = d.standardDosageRecommendation,
            disclaimer = d.disclaimer,
            commonSymptoms = d.commonSymptoms,
            recommendedInvestigations = d.recommendedInvestigations,
            generalAdvice = d.generalAdvice
        )
    }
}

@Entity(tableName = "whatsapp_logs")
data class WhatsAppLogEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val recipientPhone: String,
    val recipientName: String,
    val templateName: String,
    val messageContent: String,
    val sentTime: String,
    val status: String
) {
    fun toDomain() = WhatsAppMessageLog(
        id = id,
        recipientPhone = recipientPhone,
        recipientName = recipientName,
        templateName = templateName,
        messageContent = messageContent,
        sentTime = sentTime,
        status = status
    )

    companion object {
        fun fromDomain(w: WhatsAppMessageLog, tenantId: String) = WhatsAppLogEntity(
            id = w.id,
            tenantId = tenantId,
            recipientPhone = w.recipientPhone,
            recipientName = w.recipientName,
            templateName = w.templateName,
            messageContent = w.messageContent,
            sentTime = w.sentTime,
            status = w.status
        )
    }
}

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val timestamp: String,
    val userName: String,
    val userRole: String,
    val action: String,
    val details: String,
    val ipOrDevice: String
) {
    fun toDomain() = AuditLogEvent(
        id = id,
        timestamp = timestamp,
        userName = userName,
        userRole = userRole,
        action = action,
        details = details,
        ipOrDevice = ipOrDevice
    )

    companion object {
        fun fromDomain(a: AuditLogEvent, tenantId: String) = AuditLogEntity(
            id = a.id,
            tenantId = tenantId,
            timestamp = a.timestamp,
            userName = a.userName,
            userRole = a.userRole,
            action = a.action,
            details = a.details,
            ipOrDevice = a.ipOrDevice
        )
    }
}

@Entity(tableName = "payment_records")
data class PaymentRecordEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val invoiceId: String,
    val invoiceNumber: String,
    val patientId: String,
    val patientName: String,
    val patientUhid: String,
    val receiptNumber: String,
    val amount: Double,
    val paymentMode: String,
    val transactionRef: String,
    val idempotencyKey: String,
    val status: String,
    val gatewayMode: String,
    val timestamp: String,
    val collectedBy: String,
    val secureReceiptUrl: String,
    val notes: String
) {
    fun toDomain() = PaymentRecord(
        id = id,
        invoiceId = invoiceId,
        invoiceNumber = invoiceNumber,
        patientId = patientId,
        patientName = patientName,
        patientUhid = patientUhid,
        receiptNumber = receiptNumber,
        amount = amount,
        paymentMode = PaymentMode.valueOf(paymentMode),
        transactionRef = transactionRef,
        idempotencyKey = idempotencyKey,
        status = PaymentStatus.valueOf(status),
        gatewayMode = GatewayMode.valueOf(gatewayMode),
        timestamp = timestamp,
        collectedBy = collectedBy,
        secureReceiptUrl = secureReceiptUrl,
        notes = notes
    )

    companion object {
        fun fromDomain(p: PaymentRecord, tenantId: String) = PaymentRecordEntity(
            id = p.id,
            tenantId = tenantId,
            invoiceId = p.invoiceId,
            invoiceNumber = p.invoiceNumber,
            patientId = p.patientId,
            patientName = p.patientName,
            patientUhid = p.patientUhid,
            receiptNumber = p.receiptNumber,
            amount = p.amount,
            paymentMode = p.paymentMode.name,
            transactionRef = p.transactionRef,
            idempotencyKey = p.idempotencyKey,
            status = p.status.name,
            gatewayMode = p.gatewayMode.name,
            timestamp = p.timestamp,
            collectedBy = p.collectedBy,
            secureReceiptUrl = p.secureReceiptUrl,
            notes = p.notes
        )
    }
}

@Entity(tableName = "communication_jobs")
data class CommunicationJobEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val patientId: String,
    val recipientPhone: String,
    val recipientName: String,
    val channel: String,
    val messageType: String,
    val templateName: String,
    val content: String,
    val secureDocUrl: String?,
    val idempotencyKey: String,
    val status: String,
    val retryCount: Int,
    val maxRetries: Int,
    val lastError: String?,
    val createdAt: String,
    val updatedAt: String,
    val gatewayMode: String
) {
    fun toDomain() = CommunicationJob(
        id = id,
        patientId = patientId,
        recipientPhone = recipientPhone,
        recipientName = recipientName,
        channel = CommunicationChannel.valueOf(channel),
        messageType = MessageJobType.valueOf(messageType),
        templateName = templateName,
        content = content,
        secureDocUrl = secureDocUrl,
        idempotencyKey = idempotencyKey,
        status = JobStatus.valueOf(status),
        retryCount = retryCount,
        maxRetries = maxRetries,
        lastError = lastError,
        createdAt = createdAt,
        updatedAt = updatedAt,
        gatewayMode = GatewayMode.valueOf(gatewayMode)
    )

    companion object {
        fun fromDomain(j: CommunicationJob, tenantId: String) = CommunicationJobEntity(
            id = j.id,
            tenantId = tenantId,
            patientId = j.patientId,
            recipientPhone = j.recipientPhone,
            recipientName = j.recipientName,
            channel = j.channel.name,
            messageType = j.messageType.name,
            templateName = j.templateName,
            content = j.content,
            secureDocUrl = j.secureDocUrl,
            idempotencyKey = j.idempotencyKey,
            status = j.status.name,
            retryCount = j.retryCount,
            maxRetries = j.maxRetries,
            lastError = j.lastError,
            createdAt = j.createdAt,
            updatedAt = j.updatedAt,
            gatewayMode = j.gatewayMode.name
        )
    }
}

@Entity(tableName = "follow_up_tasks")
data class FollowUpTaskEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val patientId: String,
    val patientName: String,
    val patientPhone: String,
    val patientUhid: String,
    val appointmentId: String?,
    val prescriptionId: String?,
    val dueDate: String,
    val recallReason: String,
    val specialty: String,
    val status: String,
    val automatedReminderScheduled: Boolean,
    val lastCommunicationJobId: String?,
    val notes: String
) {
    fun toDomain() = FollowUpTask(
        id = id,
        patientId = patientId,
        patientName = patientName,
        patientPhone = patientPhone,
        patientUhid = patientUhid,
        appointmentId = appointmentId,
        prescriptionId = prescriptionId,
        dueDate = dueDate,
        recallReason = recallReason,
        specialty = specialty,
        status = FollowUpStatus.valueOf(status),
        automatedReminderScheduled = automatedReminderScheduled,
        lastCommunicationJobId = lastCommunicationJobId,
        notes = notes
    )

    companion object {
        fun fromDomain(f: FollowUpTask, tenantId: String) = FollowUpTaskEntity(
            id = f.id,
            tenantId = tenantId,
            patientId = f.patientId,
            patientName = f.patientName,
            patientPhone = f.patientPhone,
            patientUhid = f.patientUhid,
            appointmentId = f.appointmentId,
            prescriptionId = f.prescriptionId,
            dueDate = f.dueDate,
            recallReason = f.recallReason,
            specialty = f.specialty,
            status = f.status.name,
            automatedReminderScheduled = f.automatedReminderScheduled,
            lastCommunicationJobId = f.lastCommunicationJobId,
            notes = f.notes
        )
    }
}

@Entity(tableName = "clinic_doctors")
data class ClinicDoctorEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val name: String,
    val email: String,
    val phone: String,
    val specialization: String,
    val councilRegistrationNo: String,
    val qualification: String,
    val avatarInitials: String,
    val consultationFee: Double = 500.0,
    val cabinName: String = "Cabin 1",
    val active: Boolean = true
) {
    fun toDomain() = ClinicUser(
        id = id,
        name = name,
        email = email,
        phone = phone,
        role = UserRole.DOCTOR,
        specialization = specialization,
        councilRegistrationNo = councilRegistrationNo,
        qualification = qualification,
        avatarInitials = avatarInitials,
        consultationFee = consultationFee,
        cabinName = cabinName,
        active = active
    )

    companion object {
        fun fromDomain(u: ClinicUser, tenantId: String) = ClinicDoctorEntity(
            id = u.id,
            tenantId = tenantId,
            name = u.name,
            email = u.email,
            phone = u.phone,
            specialization = u.specialization,
            councilRegistrationNo = u.councilRegistrationNo,
            qualification = u.qualification,
            avatarInitials = u.avatarInitials.ifBlank { u.name.take(2).uppercase() },
            consultationFee = u.consultationFee,
            cabinName = u.cabinName,
            active = u.active
        )
    }
}

@Entity(tableName = "lab_reports")
data class LabReportEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val patientId: String,
    val patientName: String,
    val patientPhone: String,
    val doctorId: String,
    val doctorName: String,
    val reportTitle: String,
    val category: String,
    val labName: String,
    val summaryFindings: String,
    val reportDate: String,
    val reportUrl: String
) {
    fun toDomain() = LabReport(
        id = id,
        patientId = patientId,
        patientName = patientName,
        patientPhone = patientPhone,
        doctorId = doctorId,
        doctorName = doctorName,
        reportTitle = reportTitle,
        category = category,
        labName = labName,
        summaryFindings = summaryFindings,
        reportDate = reportDate,
        reportUrl = reportUrl
    )

    companion object {
        fun fromDomain(r: LabReport, tenantId: String) = LabReportEntity(
            id = r.id,
            tenantId = tenantId,
            patientId = r.patientId,
            patientName = r.patientName,
            patientPhone = r.patientPhone,
            doctorId = r.doctorId,
            doctorName = r.doctorName,
            reportTitle = r.reportTitle,
            category = r.category,
            labName = r.labName,
            summaryFindings = r.summaryFindings,
            reportDate = r.reportDate,
            reportUrl = r.reportUrl
        )
    }
}

@Entity(tableName = "whatsapp_requests")
data class WhatsAppRequestEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val patientPhone: String,
    val patientName: String,
    val patientId: String,
    val intentType: String,
    val incomingMessage: String,
    val botReplySummary: String,
    val status: String,
    val receivedAt: String
) {
    fun toDomain() = WhatsAppInboundRequest(
        id = id,
        patientPhone = patientPhone,
        patientName = patientName,
        patientId = patientId,
        intentType = runCatching { WhatsAppRequestIntent.valueOf(intentType) }.getOrDefault(WhatsAppRequestIntent.GENERAL),
        incomingMessage = incomingMessage,
        botReplySummary = botReplySummary,
        status = status,
        receivedAt = receivedAt
    )

    companion object {
        fun fromDomain(w: WhatsAppInboundRequest, tenantId: String) = WhatsAppRequestEntity(
            id = w.id,
            tenantId = tenantId,
            patientPhone = w.patientPhone,
            patientName = w.patientName,
            patientId = w.patientId,
            intentType = w.intentType.name,
            incomingMessage = w.incomingMessage,
            botReplySummary = w.botReplySummary,
            status = w.status,
            receivedAt = w.receivedAt
        )
    }
}

