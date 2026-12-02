package com.example.data.local.dao

import androidx.room.*
import com.example.data.local.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PatientDao {
    @Query("SELECT * FROM patients WHERE tenantId = :tenantId ORDER BY registeredDate DESC")
    fun getPatientsByTenant(tenantId: String): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients WHERE tenantId = :tenantId AND id = :id LIMIT 1")
    suspend fun getPatientById(tenantId: String, id: String): PatientEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPatient(patient: PatientEntity)

    @Update
    suspend fun updatePatient(patient: PatientEntity)

    @Query("DELETE FROM patients WHERE tenantId = :tenantId AND id = :id")
    suspend fun deletePatient(tenantId: String, id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(patients: List<PatientEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(patients: List<PatientEntity>)

    @Query("DELETE FROM patients WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments WHERE tenantId = :tenantId ORDER BY date DESC, timeSlot ASC")
    fun getAppointmentsByTenant(tenantId: String): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments WHERE tenantId = :tenantId AND doctorId = :doctorId AND date = :date AND timeSlot = :timeSlot AND status != 'CANCELLED' LIMIT 1")
    suspend fun checkSlotConflict(tenantId: String, doctorId: String, date: String, timeSlot: String): AppointmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointment(appointment: AppointmentEntity)

    @Query("UPDATE appointments SET status = :newStatus, checkedInTime = CASE WHEN :checkedInTime IS NOT NULL THEN :checkedInTime ELSE checkedInTime END WHERE tenantId = :tenantId AND id = :appointmentId")
    suspend fun updateStatus(tenantId: String, appointmentId: String, newStatus: String, checkedInTime: String?)

    @Query("DELETE FROM appointments WHERE tenantId = :tenantId AND id = :appointmentId")
    suspend fun deleteAppointment(tenantId: String, appointmentId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(appointments: List<AppointmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(appointments: List<AppointmentEntity>)

    @Query("DELETE FROM appointments WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface PrescriptionDao {
    @Query("SELECT * FROM prescriptions WHERE tenantId = :tenantId ORDER BY date DESC")
    fun getPrescriptionsByTenant(tenantId: String): Flow<List<PrescriptionEntity>>

    @Query("SELECT * FROM prescriptions WHERE tenantId = :tenantId AND patientId = :patientId ORDER BY date DESC")
    fun getPrescriptionsForPatient(tenantId: String, patientId: String): Flow<List<PrescriptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrescription(prescription: PrescriptionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(prescriptions: List<PrescriptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(prescriptions: List<PrescriptionEntity>)

    @Query("DELETE FROM prescriptions WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices WHERE tenantId = :tenantId ORDER BY date DESC")
    fun getInvoicesByTenant(tenantId: String): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE tenantId = :tenantId AND id = :invoiceId LIMIT 1")
    suspend fun getInvoiceById(tenantId: String, invoiceId: String): InvoiceEntity?

    @Query("SELECT * FROM invoices WHERE tenantId = :tenantId AND idempotencyKey = :key LIMIT 1")
    suspend fun getInvoiceByIdempotencyKey(tenantId: String, key: String): InvoiceEntity?

    @Query("SELECT * FROM invoices WHERE tenantId = :tenantId AND appointmentId = :appointmentId LIMIT 1")
    suspend fun getInvoiceByAppointmentId(tenantId: String, appointmentId: String): InvoiceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity)

    @Query("UPDATE invoices SET amountPaid = :amountPaid, paymentMode = :mode, paymentReference = :ref, isPaid = :isPaid, receiptNumber = :receiptNumber, secureDocToken = :token, secureDocUrl = :url WHERE tenantId = :tenantId AND id = :invoiceId")
    suspend fun recordPaymentWithReceipt(
        tenantId: String,
        invoiceId: String,
        amountPaid: Double,
        mode: String,
        ref: String,
        isPaid: Boolean,
        receiptNumber: String,
        token: String,
        url: String
    )

    @Query("UPDATE invoices SET amountPaid = :amountPaid, paymentMode = :mode, paymentReference = :ref, isPaid = :isPaid WHERE tenantId = :tenantId AND id = :invoiceId")
    suspend fun recordPayment(tenantId: String, invoiceId: String, amountPaid: Double, mode: String, ref: String, isPaid: Boolean)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(invoices: List<InvoiceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(invoices: List<InvoiceEntity>)

    @Query("DELETE FROM invoices WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface DentalDao {
    @Query("SELECT * FROM dental_teeth WHERE tenantId = :tenantId AND patientId = :patientId")
    fun getDentalTeethForPatient(tenantId: String, patientId: String): Flow<List<DentalToothEntity>>

    @Query("SELECT * FROM dental_teeth WHERE tenantId = :tenantId")
    fun getDentalTeethByTenant(tenantId: String): Flow<List<DentalToothEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateTooth(tooth: DentalToothEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(teeth: List<DentalToothEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(teeth: List<DentalToothEntity>)

    @Query("DELETE FROM dental_teeth WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory_medicines WHERE tenantId = :tenantId ORDER BY name ASC")
    fun getInventoryByTenant(tenantId: String): Flow<List<InventoryMedicineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicine(medicine: InventoryMedicineEntity)

    @Query("UPDATE inventory_medicines SET stockQuantity = :newStock WHERE tenantId = :tenantId AND id = :id")
    suspend fun updateStockQuantity(tenantId: String, id: String, newStock: Int)

    @Query("DELETE FROM inventory_medicines WHERE tenantId = :tenantId AND id = :id")
    suspend fun deleteMedicine(tenantId: String, id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(medicines: List<InventoryMedicineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(medicines: List<InventoryMedicineEntity>)

    @Query("DELETE FROM inventory_medicines WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface DiseaseDao {
    @Query("SELECT * FROM diseases WHERE tenantId = :tenantId ORDER BY nameEn ASC")
    fun getDiseasesByTenant(tenantId: String): Flow<List<DiseaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDisease(disease: DiseaseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(diseases: List<DiseaseEntity>)
}

@Dao
interface WhatsAppDao {
    @Query("SELECT * FROM whatsapp_logs WHERE tenantId = :tenantId ORDER BY sentTime DESC")
    fun getLogsByTenant(tenantId: String): Flow<List<WhatsAppLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: WhatsAppLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(logs: List<WhatsAppLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<WhatsAppLogEntity>)

    @Query("DELETE FROM whatsapp_logs WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs WHERE tenantId = :tenantId ORDER BY timestamp DESC")
    fun getAuditLogsByTenant(tenantId: String): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(logs: List<AuditLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface PaymentRecordDao {
    @Query("SELECT * FROM payment_records WHERE tenantId = :tenantId ORDER BY timestamp DESC")
    fun getPaymentsByTenant(tenantId: String): Flow<List<PaymentRecordEntity>>

    @Query("SELECT * FROM payment_records WHERE tenantId = :tenantId AND invoiceId = :invoiceId ORDER BY timestamp DESC")
    fun getPaymentsForInvoice(tenantId: String, invoiceId: String): Flow<List<PaymentRecordEntity>>

    @Query("SELECT * FROM payment_records WHERE tenantId = :tenantId AND idempotencyKey = :key LIMIT 1")
    suspend fun getPaymentByIdempotencyKey(tenantId: String, key: String): PaymentRecordEntity?

    @Query("SELECT * FROM payment_records WHERE tenantId = :tenantId AND transactionRef = :ref LIMIT 1")
    suspend fun getPaymentByTransactionRef(tenantId: String, ref: String): PaymentRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentRecordEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(payments: List<PaymentRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(payments: List<PaymentRecordEntity>)

    @Query("DELETE FROM payment_records WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface CommunicationJobDao {
    @Query("SELECT * FROM communication_jobs WHERE tenantId = :tenantId ORDER BY createdAt DESC")
    fun getJobsByTenant(tenantId: String): Flow<List<CommunicationJobEntity>>

    @Query("SELECT * FROM communication_jobs WHERE tenantId = :tenantId AND id = :id LIMIT 1")
    suspend fun getJobById(tenantId: String, id: String): CommunicationJobEntity?

    @Query("SELECT * FROM communication_jobs WHERE tenantId = :tenantId AND idempotencyKey = :key LIMIT 1")
    suspend fun getJobByIdempotencyKey(tenantId: String, key: String): CommunicationJobEntity?

    @Query("SELECT * FROM communication_jobs WHERE tenantId = :tenantId AND status = 'FAILED_RETRYABLE' ORDER BY createdAt ASC")
    suspend fun getRetryableJobs(tenantId: String): List<CommunicationJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJob(job: CommunicationJobEntity)

    @Update
    suspend fun updateJob(job: CommunicationJobEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(jobs: List<CommunicationJobEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(jobs: List<CommunicationJobEntity>)

    @Query("DELETE FROM communication_jobs WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface FollowUpTaskDao {
    @Query("SELECT * FROM follow_up_tasks WHERE tenantId = :tenantId ORDER BY dueDate ASC")
    fun getTasksByTenant(tenantId: String): Flow<List<FollowUpTaskEntity>>

    @Query("SELECT * FROM follow_up_tasks WHERE tenantId = :tenantId AND id = :id LIMIT 1")
    suspend fun getTaskById(tenantId: String, id: String): FollowUpTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: FollowUpTaskEntity)

    @Update
    suspend fun updateTask(task: FollowUpTaskEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(tasks: List<FollowUpTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<FollowUpTaskEntity>)

    @Query("DELETE FROM follow_up_tasks WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface ClinicTenantDao {
    @Query("SELECT * FROM clinic_tenants WHERE isActiveTenant = 1 LIMIT 1")
    suspend fun getActiveTenant(): ClinicTenantEntity?

    @Query("SELECT * FROM clinic_tenants WHERE id = :id LIMIT 1")
    suspend fun getTenantById(id: String): ClinicTenantEntity?

    @Query("UPDATE clinic_tenants SET isActiveTenant = 0")
    suspend fun clearActiveFlags()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateTenant(tenant: ClinicTenantEntity)
}

@Dao
interface ClinicDoctorDao {
    @Query("SELECT * FROM clinic_doctors WHERE tenantId = :tenantId ORDER BY name ASC")
    fun getDoctorsByTenant(tenantId: String): Flow<List<ClinicDoctorEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDoctor(doctor: ClinicDoctorEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(doctors: List<ClinicDoctorEntity>)

    @Query("DELETE FROM clinic_doctors WHERE tenantId = :tenantId AND id = :doctorId")
    suspend fun deleteDoctor(tenantId: String, doctorId: String)

    @Query("DELETE FROM clinic_doctors WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface LabReportDao {
    @Query("SELECT * FROM lab_reports WHERE tenantId = :tenantId ORDER BY reportDate DESC")
    fun getReportsByTenant(tenantId: String): Flow<List<LabReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: LabReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reports: List<LabReportEntity>)

    @Query("DELETE FROM lab_reports WHERE tenantId = :tenantId AND id = :reportId")
    suspend fun deleteReport(tenantId: String, reportId: String)

    @Query("DELETE FROM lab_reports WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

@Dao
interface WhatsAppRequestDao {
    @Query("SELECT * FROM whatsapp_requests WHERE tenantId = :tenantId ORDER BY receivedAt DESC")
    fun getRequestsByTenant(tenantId: String): Flow<List<WhatsAppRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRequest(req: WhatsAppRequestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reqs: List<WhatsAppRequestEntity>)

    @Query("DELETE FROM whatsapp_requests WHERE tenantId = :tenantId")
    suspend fun clearTenant(tenantId: String)
}

