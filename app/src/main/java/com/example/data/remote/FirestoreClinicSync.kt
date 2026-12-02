package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.models.*
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cloud Firestore synchronization adapter for ClinicOS AI.
 *
 * Strictly enforces:
 * - Named Firestore database binding (`R.string.firestore_database_id`)
 * - Firebase Auth UID gating on all reads & writes
 * - `.whereArrayContains("memberUids", uid)` on all collection listeners
 * - Server timestamps (`FieldValue.serverTimestamp()`) and strict schema field parity with firestore.rules
 */
class FirestoreClinicSync(
    private val context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val db: FirebaseFirestore by lazy {
        val dbId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    fun currentUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun safeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "id_${System.currentTimeMillis()}" }

    private fun clinicDocRef(clinicId: String) =
        db.collection("clinics").document(safeId(clinicId))

    private suspend fun upsertDoc(
        path: String,
        docRef: com.google.firebase.firestore.DocumentReference,
        createFields: Map<String, Any>,
        updateFields: Map<String, Any>
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = createFields.toMutableMap().apply {
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val payload = updateFields.toMutableMap().apply {
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$path (uid=$uid)")
            Result.failure(e)
        }
    }

    private suspend fun createImmutableDoc(
        path: String,
        docRef: com.google.firebase.firestore.DocumentReference,
        createFields: Map<String, Any>
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = createFields.toMutableMap().apply {
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$path (uid=$uid)")
            Result.failure(e)
        }
    }

    suspend fun deleteSubcollectionDoc(clinicId: String, subcollection: String, docId: String): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeDoc = safeId(docId)
        val path = "clinics/${safeId(clinicId)}/$subcollection/$safeDoc"
        return try {
            clinicDocRef(clinicId).collection(subcollection).document(safeDoc).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$path (uid=$uid)")
            Result.failure(e)
        }
    }

    suspend fun ensureOrSyncWorkspace(tenant: ClinicTenant): Result<ClinicTenant> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { uid }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docRef = clinicDocRef(clinicId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val loaded = snapshotToTenant(existing) ?: tenant.copy(id = clinicId, ownerUid = ownerUid, memberUids = members)
                Result.success(loaded)
            } else if (clinicId == uid) {
                val createFields = mapOf<String, Any>(
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to tenant.name.ifBlank { "My Clinic" }.take(160),
                    "tagline" to tenant.tagline.take(200),
                    "city" to tenant.city.take(100),
                    "address" to tenant.address.take(300),
                    "phone" to tenant.phone.take(40),
                    "email" to tenant.email.take(120),
                    "gstin" to tenant.gstin.take(40),
                    "registrationNo" to tenant.registrationNo.take(80),
                    "clinicProfile" to tenant.clinicProfile.name,
                    "dentalModuleEnabled" to tenant.dentalModuleEnabled,
                    "pharmacyModuleEnabled" to tenant.pharmacyModuleEnabled,
                    "queueModuleEnabled" to tenant.queueModuleEnabled,
                    "aiEmrModuleEnabled" to tenant.aiEmrModuleEnabled,
                    "billingModuleEnabled" to tenant.billingModuleEnabled,
                    "whatsappModuleEnabled" to tenant.whatsappModuleEnabled,
                    "onboardingCompleted" to tenant.onboardingCompleted,
                    "soloPractice" to tenant.soloPractice,
                    "defaultConsultationFee" to tenant.defaultConsultationFee.coerceIn(0.0, 100000.0),
                    "upiVpa" to tenant.upiVpa.take(120),
                    "whatsappBusinessPhone" to tenant.whatsappBusinessPhone.take(40),
                    "whatsappPhoneNumberId" to tenant.whatsappPhoneNumberId.take(80),
                    "whatsappWabaId" to tenant.whatsappWabaId.take(80),
                    "whatsappAutoBotEnabled" to tenant.whatsappAutoBotEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createFields).await()
                Result.success(tenant.copy(id = clinicId, ownerUid = uid, memberUids = members))
            } else {
                Result.success(tenant)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "clinics/$clinicId")
            Result.failure(e)
        }
    }

    suspend fun saveClinicWorkspace(tenant: ClinicTenant): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { uid }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docRef = clinicDocRef(clinicId)
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "name" to tenant.name.ifBlank { "My Clinic" }.take(160),
            "tagline" to tenant.tagline.take(200),
            "city" to tenant.city.take(100),
            "address" to tenant.address.take(300),
            "phone" to tenant.phone.take(40),
            "email" to tenant.email.take(120),
            "gstin" to tenant.gstin.take(40),
            "registrationNo" to tenant.registrationNo.take(80),
            "clinicProfile" to tenant.clinicProfile.name,
            "dentalModuleEnabled" to tenant.dentalModuleEnabled,
            "pharmacyModuleEnabled" to tenant.pharmacyModuleEnabled,
            "queueModuleEnabled" to tenant.queueModuleEnabled,
            "aiEmrModuleEnabled" to tenant.aiEmrModuleEnabled,
            "billingModuleEnabled" to tenant.billingModuleEnabled,
            "whatsappModuleEnabled" to tenant.whatsappModuleEnabled,
            "onboardingCompleted" to tenant.onboardingCompleted,
            "soloPractice" to tenant.soloPractice,
            "defaultConsultationFee" to tenant.defaultConsultationFee.coerceIn(0.0, 100000.0),
            "upiVpa" to tenant.upiVpa.take(120),
            "whatsappBusinessPhone" to tenant.whatsappBusinessPhone.take(40),
            "whatsappPhoneNumberId" to tenant.whatsappPhoneNumberId.take(80),
            "whatsappWabaId" to tenant.whatsappWabaId.take(80),
            "whatsappAutoBotEnabled" to tenant.whatsappAutoBotEnabled
        )
        val createFields = updateFields + mapOf("ownerUid" to ownerUid)
        return upsertDoc("clinics/$clinicId", docRef, createFields, updateFields)
    }

    suspend fun saveWhatsAppIntegrationToken(
        tenant: ClinicTenant,
        accessToken: String
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docRef = clinicDocRef(clinicId).collection("integrations").document("whatsapp")
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "phoneNumberId" to tenant.whatsappPhoneNumberId.take(80),
            "wabaId" to tenant.whatsappWabaId.take(80),
            "accessToken" to accessToken.trim().take(1024)
        )
        val createFields = updateFields + mapOf(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid
        )
        return upsertDoc("clinics/$clinicId/integrations/whatsapp", docRef, createFields, updateFields)
    }

    suspend fun fetchWhatsAppIntegrationToken(clinicId: String): String {
        val uid = currentUid() ?: return ""
        val safeClinic = safeId(clinicId)
        return try {
            val snap = clinicDocRef(safeClinic).collection("integrations").document("whatsapp").get().await()
            if (snap.exists()) snap.getString("accessToken").orEmpty() else ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "clinics/$safeClinic/integrations/whatsapp (uid=$uid)")
            ""
        }
    }

    suspend fun syncDoctor(tenant: ClinicTenant, doctor: ClinicUser): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(doctor.id)
        val docRef = clinicDocRef(clinicId).collection("doctors").document(docId)
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "name" to doctor.name.ifBlank { "Doctor" }.take(120),
            "specialization" to doctor.specialization.ifBlank { "General Medicine" }.take(120),
            "qualification" to doctor.qualification.take(120),
            "councilRegistrationNo" to doctor.councilRegistrationNo.take(80),
            "phone" to doctor.phone.take(40),
            "email" to doctor.email.take(120),
            "consultationFee" to doctor.consultationFee.coerceIn(0.0, 100000.0),
            "cabinName" to doctor.cabinName.take(60),
            "active" to doctor.active
        )
        val createFields = updateFields + mapOf("clinicId" to clinicId, "ownerUid" to ownerUid)
        return upsertDoc("clinics/$clinicId/doctors/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncPatient(tenant: ClinicTenant, patient: Patient): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(patient.id)
        val docRef = clinicDocRef(clinicId).collection("patients").document(docId)
        val validPhone = patient.phone.trim().ifBlank { "00000" }.take(40)
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "name" to patient.name.ifBlank { "Patient" }.take(120),
            "age" to patient.age.coerceIn(0, 140),
            "gender" to patient.gender.take(20),
            "phone" to validPhone,
            "email" to patient.email.take(120),
            "address" to patient.address.take(300),
            "bloodGroup" to patient.bloodGroup.take(12),
            "allergies" to patient.allergies.take(20),
            "chronicConditions" to patient.chronicConditions.take(20),
            "primaryDoctorId" to patient.primaryDoctorId.take(128),
            "primaryDoctorName" to patient.primaryDoctorName.take(120)
        )
        val createFields = updateFields + mapOf(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "uhid" to patient.uhid.ifBlank { "UHID-${System.currentTimeMillis()}" }.take(60),
            "registeredDate" to patient.registeredDate.take(40)
        )
        return upsertDoc("clinics/$clinicId/patients/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncAppointment(tenant: ClinicTenant, apt: Appointment): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(apt.id)
        val docRef = clinicDocRef(clinicId).collection("appointments").document(docId)
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "status" to apt.status.name.take(40),
            "notes" to apt.notes.take(500),
            "timeSlot" to apt.timeSlot.ifBlank { "10:00 AM" }.take(40),
            "date" to apt.date.ifBlank { "Today" }.take(40),
            "doctorId" to apt.doctorId.ifBlank { "doc_primary" }.take(128),
            "doctorName" to apt.doctorName.take(120)
        )
        val createFields = updateFields + mapOf(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "patientId" to apt.patientId.ifBlank { "pat_unknown" }.take(128),
            "patientName" to apt.patientName.ifBlank { "Patient" }.take(120),
            "patientPhone" to apt.patientPhone.ifBlank { "00000" }.take(40),
            "patientUhid" to apt.patientUhid.take(60),
            "specialty" to apt.specialty.take(120),
            "category" to apt.category.take(60),
            "tokenNumber" to apt.tokenNumber.take(20),
            "bookingSource" to apt.bookingSource.take(40)
        )
        return upsertDoc("clinics/$clinicId/appointments/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncLabReport(tenant: ClinicTenant, report: LabReport): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(report.id)
        val docRef = clinicDocRef(clinicId).collection("reports").document(docId)
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "reportTitle" to report.reportTitle.ifBlank { "Lab Report" }.take(160),
            "category" to report.category.take(80),
            "labName" to report.labName.take(160),
            "summaryFindings" to report.summaryFindings.ifBlank { "Reviewed" }.take(2000),
            "reportDate" to report.reportDate.take(40),
            "reportUrl" to report.reportUrl.take(500)
        )
        val createFields = updateFields + mapOf(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "patientId" to report.patientId.ifBlank { "pat_unknown" }.take(128),
            "patientName" to report.patientName.take(120),
            "patientPhone" to report.patientPhone.take(40),
            "doctorId" to report.doctorId.take(128),
            "doctorName" to report.doctorName.take(120)
        )
        return upsertDoc("clinics/$clinicId/reports/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncPrescription(tenant: ClinicTenant, rx: Prescription): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(rx.id)
        val docRef = clinicDocRef(clinicId).collection("prescriptions").document(docId)
        val payloadJson = serializePrescription(rx).take(50000)
        val createFields = mapOf<String, Any>(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "memberUids" to members,
            "rxNumber" to rx.rxNumber.ifBlank { "RX-${System.currentTimeMillis()}" }.take(60),
            "patientId" to rx.patientId.ifBlank { "pat_unknown" }.take(128),
            "patientName" to rx.patientName.take(120),
            "patientUhid" to rx.patientUhid.take(60),
            "doctorId" to rx.doctorId.ifBlank { "doc_primary" }.take(128),
            "doctorName" to rx.doctorName.take(120),
            "doctorCouncilRegNo" to rx.doctorCouncilRegNo.ifBlank { "REG" }.take(80),
            "diagnosis" to rx.diagnosis.take(500),
            "signatureApproved" to rx.signatureApproved,
            "payloadJson" to payloadJson
        )
        return createImmutableDoc("clinics/$clinicId/prescriptions/$docId", docRef, createFields)
    }

    suspend fun syncInvoice(tenant: ClinicTenant, inv: Invoice): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(inv.id)
        val docRef = clinicDocRef(clinicId).collection("invoices").document(docId)
        val payloadJson = serializeInvoice(inv).take(50000)
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "amountPaid" to inv.amountPaid.coerceAtLeast(0.0),
            "paid" to inv.isPaid,
            "payloadJson" to payloadJson
        )
        val createFields = updateFields + mapOf(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "invoiceNumber" to inv.invoiceNumber.ifBlank { "INV-${System.currentTimeMillis()}" }.take(60),
            "patientId" to inv.patientId.ifBlank { "pat_unknown" }.take(128),
            "patientName" to inv.patientName.take(120),
            "patientUhid" to inv.patientUhid.take(60),
            "doctorId" to inv.doctorId.take(128),
            "netTotal" to inv.netTotal.coerceAtLeast(0.0)
        )
        return upsertDoc("clinics/$clinicId/invoices/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncPayment(tenant: ClinicTenant, pay: PaymentRecord): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(pay.id)
        val docRef = clinicDocRef(clinicId).collection("payments").document(docId)
        val payloadJson = JSONObject().apply {
            put("invoiceNumber", pay.invoiceNumber)
            put("patientId", pay.patientId)
            put("patientName", pay.patientName)
            put("patientUhid", pay.patientUhid)
            put("paymentMode", pay.paymentMode.name)
            put("transactionRef", pay.transactionRef)
            put("status", pay.status.name)
            put("gatewayMode", pay.gatewayMode.name)
            put("timestamp", pay.timestamp)
            put("collectedBy", pay.collectedBy)
            put("secureReceiptUrl", pay.secureReceiptUrl)
            put("notes", pay.notes)
        }.toString().take(20000)

        val createFields = mapOf<String, Any>(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "memberUids" to members,
            "invoiceId" to pay.invoiceId.ifBlank { "inv_unknown" }.take(128),
            "receiptNumber" to pay.receiptNumber.ifBlank { "REC-${System.currentTimeMillis()}" }.take(60),
            "amount" to pay.amount.coerceAtLeast(0.01),
            "idempotencyKey" to pay.idempotencyKey.ifBlank { "PAY-${System.currentTimeMillis()}" }.take(128),
            "payloadJson" to payloadJson
        )
        return createImmutableDoc("clinics/$clinicId/payments/$docId", docRef, createFields)
    }

    suspend fun syncWhatsAppRequest(tenant: ClinicTenant, req: WhatsAppInboundRequest): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(req.id)
        val docRef = clinicDocRef(clinicId).collection("whatsapp_requests").document(docId)
        val updateFields = mapOf<String, Any>(
            "memberUids" to members,
            "patientId" to req.patientId.take(128),
            "patientName" to req.patientName.take(120),
            "botReplySummary" to req.botReplySummary.take(4000),
            "status" to req.status.ifBlank { "REPLIED" }.take(40)
        )
        val createFields = updateFields + mapOf(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "patientPhone" to req.patientPhone.ifBlank { "00000" }.take(40),
            "intentType" to req.intentType.name.take(40),
            "incomingMessage" to req.incomingMessage.ifBlank { "Inquiry" }.take(2000),
            "receivedAt" to req.receivedAt.take(60)
        )
        return upsertDoc("clinics/$clinicId/whatsapp_requests/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncDentalTooth(tenant: ClinicTenant, tooth: DentalToothRecord): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId("${tooth.patientId}_t${tooth.toothNumber}")
        val docRef = clinicDocRef(clinicId).collection("dental").document(docId)
        val payloadJson = JSONObject().apply {
            put("toothNumber", tooth.toothNumber)
            put("patientId", tooth.patientId)
            put("condition", tooth.condition.name)
            put("surfaces", JSONArray(tooth.surfaces))
            put("procedurePlan", tooth.procedurePlan)
            put("estimatedCost", tooth.estimatedCost)
            put("notes", tooth.notes)
        }.toString().take(50000)
        val updateFields = mapOf<String, Any>("memberUids" to members, "payloadJson" to payloadJson)
        val createFields = updateFields + mapOf("clinicId" to clinicId, "ownerUid" to ownerUid)
        return upsertDoc("clinics/$clinicId/dental/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncMedicine(tenant: ClinicTenant, med: InventoryMedicine): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(med.id)
        val docRef = clinicDocRef(clinicId).collection("inventory").document(docId)
        val payloadJson = JSONObject().apply {
            put("name", med.name)
            put("genericFormula", med.genericFormula)
            put("manufacturer", med.manufacturer)
            put("batchNumber", med.batchNumber)
            put("expiryDate", med.expiryDate)
            put("stockQuantity", med.stockQuantity)
            put("reorderLevel", med.reorderLevel)
            put("unitPrice", med.unitPrice)
        }.toString().take(50000)
        val updateFields = mapOf<String, Any>("memberUids" to members, "payloadJson" to payloadJson)
        val createFields = updateFields + mapOf("clinicId" to clinicId, "ownerUid" to ownerUid)
        return upsertDoc("clinics/$clinicId/inventory/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncFollowUp(tenant: ClinicTenant, task: FollowUpTask): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(task.id)
        val docRef = clinicDocRef(clinicId).collection("followups").document(docId)
        val payloadJson = JSONObject().apply {
            put("patientId", task.patientId)
            put("patientName", task.patientName)
            put("patientPhone", task.patientPhone)
            put("patientUhid", task.patientUhid)
            put("appointmentId", task.appointmentId ?: "")
            put("prescriptionId", task.prescriptionId ?: "")
            put("dueDate", task.dueDate)
            put("recallReason", task.recallReason)
            put("specialty", task.specialty)
            put("status", task.status.name)
            put("automatedReminderScheduled", task.automatedReminderScheduled)
            put("lastCommunicationJobId", task.lastCommunicationJobId ?: "")
            put("notes", task.notes)
        }.toString().take(50000)
        val updateFields = mapOf<String, Any>("memberUids" to members, "payloadJson" to payloadJson)
        val createFields = updateFields + mapOf("clinicId" to clinicId, "ownerUid" to ownerUid)
        return upsertDoc("clinics/$clinicId/followups/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncCommunicationJob(tenant: ClinicTenant, job: CommunicationJob): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(job.id)
        val docRef = clinicDocRef(clinicId).collection("comm_jobs").document(docId)
        val payloadJson = JSONObject().apply {
            put("patientId", job.patientId)
            put("recipientPhone", job.recipientPhone)
            put("recipientName", job.recipientName)
            put("channel", job.channel.name)
            put("messageType", job.messageType.name)
            put("templateName", job.templateName)
            put("content", job.content)
            put("secureDocUrl", job.secureDocUrl ?: "")
            put("idempotencyKey", job.idempotencyKey)
            put("status", job.status.name)
            put("retryCount", job.retryCount)
            put("maxRetries", job.maxRetries)
            put("lastError", job.lastError ?: "")
            put("createdAt", job.createdAt)
            put("updatedAt", job.updatedAt)
            put("gatewayMode", job.gatewayMode.name)
        }.toString().take(50000)
        val updateFields = mapOf<String, Any>("memberUids" to members, "payloadJson" to payloadJson)
        val createFields = updateFields + mapOf("clinicId" to clinicId, "ownerUid" to ownerUid)
        return upsertDoc("clinics/$clinicId/comm_jobs/$docId", docRef, createFields, updateFields)
    }

    suspend fun syncAuditLog(tenant: ClinicTenant, log: AuditLogEvent): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not authenticated"))
        val clinicId = safeId(tenant.id.ifBlank { uid })
        val ownerUid = tenant.ownerUid.ifBlank { clinicId }
        val members = (tenant.memberUids + uid + ownerUid).distinct().take(25)
        val docId = safeId(log.id)
        val docRef = clinicDocRef(clinicId).collection("audit_logs").document(docId)
        val createFields = mapOf<String, Any>(
            "clinicId" to clinicId,
            "ownerUid" to ownerUid,
            "memberUids" to members,
            "timestamp" to log.timestamp.take(60),
            "userName" to log.userName.take(120),
            "userRole" to log.userRole.take(60),
            "action" to log.action.ifBlank { "ACTION" }.take(80),
            "details" to log.details.ifBlank { "-" }.take(2000)
        )
        return createImmutableDoc("clinics/$clinicId/audit_logs/$docId", docRef, createFields)
    }

    // ---- Real-time collection listeners (always gated on UID & memberUids query!) ----

    fun observeWorkspace(clinicId: String): Flow<ClinicTenant?> = callbackFlow {
        val uid = currentUid()
        if (uid == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val safeClinic = safeId(clinicId)
        val reg: ListenerRegistration = clinicDocRef(safeClinic)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, "clinics/$safeClinic")
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    trySend(snapshotToTenant(snap))
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeDoctors(clinicId: String): Flow<List<ClinicUser>> =
        observeMemberCollection(clinicId, "doctors") { doc ->
            ClinicUser(
                id = doc.id,
                name = doc.getString("name") ?: return@observeMemberCollection null,
                email = doc.getString("email") ?: "",
                phone = doc.getString("phone") ?: "",
                role = UserRole.DOCTOR,
                specialization = doc.getString("specialization") ?: "General Medicine",
                councilRegistrationNo = doc.getString("councilRegistrationNo") ?: "",
                qualification = doc.getString("qualification") ?: "",
                avatarInitials = (doc.getString("name") ?: "DR").take(2).uppercase(),
                consultationFee = doc.getDouble("consultationFee") ?: 500.0,
                cabinName = doc.getString("cabinName") ?: "Cabin 1",
                active = doc.getBoolean("active") ?: true
            )
        }

    fun observePatients(clinicId: String): Flow<List<Patient>> =
        observeMemberCollection(clinicId, "patients") { doc ->
            @Suppress("UNCHECKED_CAST")
            val allergies = (doc.get("allergies") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val conditions = (doc.get("chronicConditions") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            Patient(
                id = doc.id,
                uhid = doc.getString("uhid") ?: doc.id,
                name = doc.getString("name") ?: return@observeMemberCollection null,
                age = (doc.getLong("age") ?: 30L).toInt(),
                gender = doc.getString("gender") ?: "Male",
                phone = doc.getString("phone") ?: "",
                email = doc.getString("email") ?: "",
                address = doc.getString("address") ?: "",
                bloodGroup = doc.getString("bloodGroup") ?: "O+",
                allergies = allergies,
                chronicConditions = conditions,
                primaryDoctorId = doc.getString("primaryDoctorId") ?: "",
                primaryDoctorName = doc.getString("primaryDoctorName") ?: "",
                registeredDate = doc.getString("registeredDate") ?: ""
            )
        }

    fun observeAppointments(clinicId: String): Flow<List<Appointment>> =
        observeMemberCollection(clinicId, "appointments") { doc ->
            Appointment(
                id = doc.id,
                patientId = doc.getString("patientId") ?: "",
                patientName = doc.getString("patientName") ?: return@observeMemberCollection null,
                patientPhone = doc.getString("patientPhone") ?: "",
                patientUhid = doc.getString("patientUhid") ?: "",
                doctorId = doc.getString("doctorId") ?: "",
                doctorName = doc.getString("doctorName") ?: "",
                specialty = doc.getString("specialty") ?: "",
                date = doc.getString("date") ?: "",
                timeSlot = doc.getString("timeSlot") ?: "",
                category = doc.getString("category") ?: "Consultation",
                status = runCatching { AppointmentStatus.valueOf(doc.getString("status") ?: "CONFIRMED") }
                    .getOrDefault(AppointmentStatus.CONFIRMED),
                tokenNumber = doc.getString("tokenNumber") ?: "",
                notes = doc.getString("notes") ?: "",
                bookingSource = doc.getString("bookingSource") ?: "CLINIC_DESK"
            )
        }

    fun observeReports(clinicId: String): Flow<List<LabReport>> =
        observeMemberCollection(clinicId, "reports") { doc ->
            LabReport(
                id = doc.id,
                patientId = doc.getString("patientId") ?: "",
                patientName = doc.getString("patientName") ?: "",
                patientPhone = doc.getString("patientPhone") ?: "",
                doctorId = doc.getString("doctorId") ?: "",
                doctorName = doc.getString("doctorName") ?: "",
                reportTitle = doc.getString("reportTitle") ?: return@observeMemberCollection null,
                category = doc.getString("category") ?: "Pathology / Lab",
                labName = doc.getString("labName") ?: "Partner Lab",
                summaryFindings = doc.getString("summaryFindings") ?: "",
                reportDate = doc.getString("reportDate") ?: "",
                reportUrl = doc.getString("reportUrl") ?: ""
            )
        }

    fun observePrescriptions(clinicId: String): Flow<List<Prescription>> =
        observeMemberCollection(clinicId, "prescriptions") { doc ->
            val rawJson = doc.getString("payloadJson").orEmpty()
            deserializePrescription(doc.id, rawJson)
        }

    fun observeInvoices(clinicId: String): Flow<List<Invoice>> =
        observeMemberCollection(clinicId, "invoices") { doc ->
            val rawJson = doc.getString("payloadJson").orEmpty()
            deserializeInvoice(doc.id, doc, rawJson)
        }

    fun observePayments(clinicId: String): Flow<List<PaymentRecord>> =
        observeMemberCollection(clinicId, "payments") { doc ->
            val rawJson = doc.getString("payloadJson").orEmpty()
            deserializePayment(doc.id, doc, rawJson)
        }

    fun observeWhatsAppRequests(clinicId: String): Flow<List<WhatsAppInboundRequest>> =
        observeMemberCollection(clinicId, "whatsapp_requests") { doc ->
            WhatsAppInboundRequest(
                id = doc.id,
                patientPhone = doc.getString("patientPhone") ?: "",
                patientName = doc.getString("patientName") ?: "Caller",
                patientId = doc.getString("patientId") ?: "",
                intentType = runCatching {
                    WhatsAppRequestIntent.valueOf(doc.getString("intentType") ?: "GENERAL")
                }.getOrDefault(WhatsAppRequestIntent.GENERAL),
                incomingMessage = doc.getString("incomingMessage") ?: "",
                botReplySummary = doc.getString("botReplySummary") ?: "",
                status = doc.getString("status") ?: "PENDING",
                receivedAt = doc.getString("receivedAt") ?: ""
            )
        }

    fun observeDentalTeeth(clinicId: String): Flow<List<DentalToothRecord>> =
        observeMemberCollection(clinicId, "dental") { doc ->
            val obj = runCatching { JSONObject(doc.getString("payloadJson") ?: "{}") }.getOrNull() ?: return@observeMemberCollection null
            val arr = obj.optJSONArray("surfaces") ?: JSONArray()
            val surfaces = (0 until arr.length()).map { arr.optString(it) }
            DentalToothRecord(
                toothNumber = obj.optInt("toothNumber", 11),
                patientId = obj.optString("patientId", ""),
                condition = runCatching { ToothCondition.valueOf(obj.optString("condition", "SOUND")) }
                    .getOrDefault(ToothCondition.SOUND),
                surfaces = surfaces,
                procedurePlan = obj.optString("procedurePlan", ""),
                estimatedCost = obj.optDouble("estimatedCost", 0.0),
                notes = obj.optString("notes", "")
            )
        }

    fun observeInventory(clinicId: String): Flow<List<InventoryMedicine>> =
        observeMemberCollection(clinicId, "inventory") { doc ->
            val obj = runCatching { JSONObject(doc.getString("payloadJson") ?: "{}") }.getOrNull() ?: return@observeMemberCollection null
            InventoryMedicine(
                id = doc.id,
                name = obj.optString("name", return@observeMemberCollection null),
                genericFormula = obj.optString("genericFormula", ""),
                manufacturer = obj.optString("manufacturer", ""),
                batchNumber = obj.optString("batchNumber", ""),
                expiryDate = obj.optString("expiryDate", ""),
                stockQuantity = obj.optInt("stockQuantity", 0),
                reorderLevel = obj.optInt("reorderLevel", 20),
                unitPrice = obj.optDouble("unitPrice", 0.0)
            )
        }

    fun observeFollowUps(clinicId: String): Flow<List<FollowUpTask>> =
        observeMemberCollection(clinicId, "followups") { doc ->
            val obj = runCatching { JSONObject(doc.getString("payloadJson") ?: "{}") }.getOrNull() ?: return@observeMemberCollection null
            FollowUpTask(
                id = doc.id,
                patientId = obj.optString("patientId", ""),
                patientName = obj.optString("patientName", ""),
                patientPhone = obj.optString("patientPhone", ""),
                patientUhid = obj.optString("patientUhid", ""),
                appointmentId = obj.optString("appointmentId").ifBlank { null },
                prescriptionId = obj.optString("prescriptionId").ifBlank { null },
                dueDate = obj.optString("dueDate", ""),
                recallReason = obj.optString("recallReason", ""),
                specialty = obj.optString("specialty", ""),
                status = runCatching { FollowUpStatus.valueOf(obj.optString("status", "PENDING")) }
                    .getOrDefault(FollowUpStatus.PENDING),
                automatedReminderScheduled = obj.optBoolean("automatedReminderScheduled", true),
                lastCommunicationJobId = obj.optString("lastCommunicationJobId").ifBlank { null },
                notes = obj.optString("notes", "")
            )
        }

    fun observeCommunicationJobs(clinicId: String): Flow<List<CommunicationJob>> =
        observeMemberCollection(clinicId, "comm_jobs") { doc ->
            val obj = runCatching { JSONObject(doc.getString("payloadJson") ?: "{}") }.getOrNull() ?: return@observeMemberCollection null
            CommunicationJob(
                id = doc.id,
                patientId = obj.optString("patientId", ""),
                recipientPhone = obj.optString("recipientPhone", ""),
                recipientName = obj.optString("recipientName", ""),
                channel = runCatching { CommunicationChannel.valueOf(obj.optString("channel", "WHATSAPP_CLOUD_API")) }
                    .getOrDefault(CommunicationChannel.WHATSAPP_CLOUD_API),
                messageType = runCatching { MessageJobType.valueOf(obj.optString("messageType", "APPOINTMENT_REMINDER")) }
                    .getOrDefault(MessageJobType.APPOINTMENT_REMINDER),
                templateName = obj.optString("templateName", ""),
                content = obj.optString("content", ""),
                secureDocUrl = obj.optString("secureDocUrl").ifBlank { null },
                idempotencyKey = obj.optString("idempotencyKey", doc.id),
                status = runCatching { JobStatus.valueOf(obj.optString("status", "QUEUED")) }
                    .getOrDefault(JobStatus.QUEUED),
                retryCount = obj.optInt("retryCount", 0),
                maxRetries = obj.optInt("maxRetries", 3),
                lastError = obj.optString("lastError").ifBlank { null },
                createdAt = obj.optString("createdAt", ""),
                updatedAt = obj.optString("updatedAt", ""),
                gatewayMode = runCatching { GatewayMode.valueOf(obj.optString("gatewayMode", "DEMO_FALLBACK")) }
                    .getOrDefault(GatewayMode.DEMO_FALLBACK)
            )
        }

    fun observeAuditLogs(clinicId: String): Flow<List<AuditLogEvent>> =
        observeMemberCollection(clinicId, "audit_logs") { doc ->
            AuditLogEvent(
                id = doc.id,
                timestamp = doc.getString("timestamp") ?: "",
                userName = doc.getString("userName") ?: "",
                userRole = doc.getString("userRole") ?: "",
                action = doc.getString("action") ?: return@observeMemberCollection null,
                details = doc.getString("details") ?: ""
            )
        }

    private fun <T> observeMemberCollection(
        clinicId: String,
        subcollection: String,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = callbackFlow {
        val uid = currentUid()
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val safeClinic = safeId(clinicId)
        val path = "clinics/$safeClinic/$subcollection"
        val reg: ListenerRegistration = clinicDocRef(safeClinic)
            .collection(subcollection)
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val mapped = snapshot.documents.mapNotNull { doc ->
                        runCatching { mapper(doc) }.getOrNull()
                    }
                    trySend(mapped)
                }
            }
        awaitClose { reg.remove() }
    }

    private fun snapshotToTenant(doc: DocumentSnapshot): ClinicTenant? {
        val name = doc.getString("name") ?: return null
        @Suppress("UNCHECKED_CAST")
        val memberUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
        val profile = runCatching {
            ClinicSpecialtyProfile.valueOf(doc.getString("clinicProfile") ?: "MULTISPECIALTY")
        }.getOrDefault(ClinicSpecialtyProfile.MULTISPECIALTY)
        return ClinicTenant(
            id = doc.id,
            ownerUid = doc.getString("ownerUid") ?: doc.id,
            memberUids = memberUids,
            name = name,
            tagline = doc.getString("tagline") ?: "",
            city = doc.getString("city") ?: "",
            address = doc.getString("address") ?: "",
            phone = doc.getString("phone") ?: "",
            email = doc.getString("email") ?: "",
            gstin = doc.getString("gstin") ?: "",
            registrationNo = doc.getString("registrationNo") ?: "",
            clinicProfile = profile,
            dentalModuleEnabled = doc.getBoolean("dentalModuleEnabled") ?: true,
            pharmacyModuleEnabled = doc.getBoolean("pharmacyModuleEnabled") ?: true,
            queueModuleEnabled = doc.getBoolean("queueModuleEnabled") ?: true,
            aiEmrModuleEnabled = doc.getBoolean("aiEmrModuleEnabled") ?: true,
            billingModuleEnabled = doc.getBoolean("billingModuleEnabled") ?: true,
            whatsappModuleEnabled = doc.getBoolean("whatsappModuleEnabled") ?: true,
            onboardingCompleted = doc.getBoolean("onboardingCompleted") ?: true,
            soloPractice = doc.getBoolean("soloPractice") ?: false,
            defaultConsultationFee = doc.getDouble("defaultConsultationFee") ?: 500.0,
            upiVpa = doc.getString("upiVpa") ?: "",
            whatsappBusinessPhone = doc.getString("whatsappBusinessPhone") ?: "",
            whatsappPhoneNumberId = doc.getString("whatsappPhoneNumberId") ?: "",
            whatsappWabaId = doc.getString("whatsappWabaId") ?: "",
            whatsappAutoBotEnabled = doc.getBoolean("whatsappAutoBotEnabled") ?: false
        )
    }

    private fun serializePrescription(rx: Prescription): String = JSONObject().apply {
        put("rxNumber", rx.rxNumber)
        put("patientId", rx.patientId)
        put("patientName", rx.patientName)
        put("patientUhid", rx.patientUhid)
        put("patientAgeGender", rx.patientAgeGender)
        put("doctorId", rx.doctorId)
        put("doctorName", rx.doctorName)
        put("doctorQualifications", rx.doctorQualifications)
        put("doctorCouncilRegNo", rx.doctorCouncilRegNo)
        put("date", rx.date)
        put("diagnosis", rx.diagnosis)
        put("vitalsSummary", rx.vitalsSummary)
        put("generalAdvice", rx.generalAdvice)
        put("followUpDate", rx.followUpDate)
        put("isFinalized", rx.isFinalized)
        put("signatureApproved", rx.signatureApproved)
        put("signedAtTime", rx.signedAtTime)
        put("investigationsAdvised", JSONArray(rx.investigationsAdvised))
        val itemsArr = JSONArray()
        rx.items.forEach { item ->
            itemsArr.put(JSONObject().apply {
                put("id", item.id)
                put("medicineName", item.medicineName)
                put("genericName", item.genericName)
                put("dosage", item.dosage)
                put("frequency", item.frequency)
                put("timing", item.timing)
                put("duration", item.duration)
                put("instructions", item.instructions)
                put("warningNote", item.warningNote ?: "")
            })
        }
        put("items", itemsArr)
    }.toString()

    private fun deserializePrescription(id: String, rawJson: String): Prescription? {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val invArr = obj.optJSONArray("investigationsAdvised") ?: JSONArray()
        val invList = (0 until invArr.length()).map { invArr.optString(it) }
        val itemsArr = obj.optJSONArray("items") ?: JSONArray()
        val items = (0 until itemsArr.length()).mapNotNull { idx ->
            val itObj = itemsArr.optJSONObject(idx) ?: return@mapNotNull null
            PrescriptionItem(
                id = itObj.optString("id"),
                medicineName = itObj.optString("medicineName"),
                genericName = itObj.optString("genericName"),
                dosage = itObj.optString("dosage"),
                frequency = itObj.optString("frequency"),
                timing = itObj.optString("timing"),
                duration = itObj.optString("duration"),
                instructions = itObj.optString("instructions"),
                warningNote = itObj.optString("warningNote").ifBlank { null }
            )
        }
        return Prescription(
            id = id,
            rxNumber = obj.optString("rxNumber", id),
            patientId = obj.optString("patientId"),
            patientName = obj.optString("patientName"),
            patientUhid = obj.optString("patientUhid"),
            patientAgeGender = obj.optString("patientAgeGender"),
            doctorId = obj.optString("doctorId"),
            doctorName = obj.optString("doctorName"),
            doctorQualifications = obj.optString("doctorQualifications"),
            doctorCouncilRegNo = obj.optString("doctorCouncilRegNo"),
            date = obj.optString("date"),
            diagnosis = obj.optString("diagnosis"),
            vitalsSummary = obj.optString("vitalsSummary"),
            items = items,
            investigationsAdvised = invList,
            generalAdvice = obj.optString("generalAdvice"),
            followUpDate = obj.optString("followUpDate"),
            isFinalized = obj.optBoolean("isFinalized", true),
            signatureApproved = obj.optBoolean("signatureApproved", true),
            signedAtTime = obj.optString("signedAtTime")
        )
    }

    private fun serializeInvoice(inv: Invoice): String = JSONObject().apply {
        put("invoiceNumber", inv.invoiceNumber)
        put("patientId", inv.patientId)
        put("patientName", inv.patientName)
        put("patientUhid", inv.patientUhid)
        put("date", inv.date)
        put("discountAmount", inv.discountAmount)
        put("amountPaid", inv.amountPaid)
        put("paymentMode", inv.paymentMode.name)
        put("paymentReference", inv.paymentReference)
        put("isPaid", inv.isPaid)
        put("appointmentId", inv.appointmentId ?: "")
        put("doctorId", inv.doctorId)
        put("receiptNumber", inv.receiptNumber ?: "")
        put("idempotencyKey", inv.idempotencyKey ?: "")
        put("secureDocToken", inv.secureDocToken)
        put("secureDocUrl", inv.secureDocUrl)
        val arr = JSONArray()
        inv.items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("description", item.description)
                put("quantity", item.quantity)
                put("unitPrice", item.unitPrice)
                put("gstRatePercent", item.gstRatePercent)
            })
        }
        put("items", arr)
    }.toString()

    private fun deserializeInvoice(id: String, doc: DocumentSnapshot, rawJson: String): Invoice? {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val arr = obj.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).mapNotNull { idx ->
            val itObj = arr.optJSONObject(idx) ?: return@mapNotNull null
            InvoiceItem(
                id = itObj.optString("id"),
                description = itObj.optString("description"),
                quantity = itObj.optInt("quantity", 1),
                unitPrice = itObj.optDouble("unitPrice", 0.0),
                gstRatePercent = itObj.optDouble("gstRatePercent", 0.0)
            )
        }
        return Invoice(
            id = id,
            invoiceNumber = obj.optString("invoiceNumber", doc.getString("invoiceNumber") ?: id),
            patientId = obj.optString("patientId", doc.getString("patientId") ?: ""),
            patientName = obj.optString("patientName", doc.getString("patientName") ?: ""),
            patientUhid = obj.optString("patientUhid", doc.getString("patientUhid") ?: ""),
            date = obj.optString("date"),
            items = items,
            discountAmount = obj.optDouble("discountAmount", 0.0),
            amountPaid = doc.getDouble("amountPaid") ?: obj.optDouble("amountPaid", 0.0),
            paymentMode = runCatching { PaymentMode.valueOf(obj.optString("paymentMode", "UPI")) }
                .getOrDefault(PaymentMode.UPI),
            paymentReference = obj.optString("paymentReference"),
            isPaid = doc.getBoolean("paid") ?: obj.optBoolean("isPaid", false),
            appointmentId = obj.optString("appointmentId").ifBlank { null },
            doctorId = obj.optString("doctorId", doc.getString("doctorId") ?: ""),
            receiptNumber = obj.optString("receiptNumber").ifBlank { null },
            idempotencyKey = obj.optString("idempotencyKey").ifBlank { null },
            secureDocToken = obj.optString("secureDocToken"),
            secureDocUrl = obj.optString("secureDocUrl")
        )
    }

    private fun deserializePayment(id: String, doc: DocumentSnapshot, rawJson: String): PaymentRecord? {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        return PaymentRecord(
            id = id,
            invoiceId = doc.getString("invoiceId") ?: "",
            invoiceNumber = obj.optString("invoiceNumber"),
            patientId = obj.optString("patientId"),
            patientName = obj.optString("patientName"),
            patientUhid = obj.optString("patientUhid"),
            receiptNumber = doc.getString("receiptNumber") ?: "",
            amount = doc.getDouble("amount") ?: 0.0,
            paymentMode = runCatching { PaymentMode.valueOf(obj.optString("paymentMode", "UPI")) }
                .getOrDefault(PaymentMode.UPI),
            transactionRef = obj.optString("transactionRef"),
            idempotencyKey = doc.getString("idempotencyKey") ?: "",
            status = runCatching { PaymentStatus.valueOf(obj.optString("status", "SUCCESS")) }
                .getOrDefault(PaymentStatus.SUCCESS),
            gatewayMode = runCatching { GatewayMode.valueOf(obj.optString("gatewayMode", "DEMO_FALLBACK")) }
                .getOrDefault(GatewayMode.DEMO_FALLBACK),
            timestamp = obj.optString("timestamp"),
            collectedBy = obj.optString("collectedBy"),
            secureReceiptUrl = obj.optString("secureReceiptUrl"),
            notes = obj.optString("notes")
        )
    }
}
