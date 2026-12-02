package com.example.data.repository

import android.content.Context
import com.example.data.local.ClinicDatabase
import com.example.data.local.entities.*
import com.example.data.models.*
import com.example.data.remote.FirestoreClinicSync
import com.example.util.DocSecurityService
import com.example.util.WhatsAppAdapter
import com.example.util.WhatsAppBotProcessor
import com.example.util.WhatsAppBotResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

data class CloudSyncStatus(
    val isConnected: Boolean = false,
    val signedInUid: String = "",
    val signedInEmail: String = "",
    val clinicId: String = "",
    val lastSyncedAt: String = "",
    val lastError: String? = null
)

class ClinicRepository(
    private val database: ClinicDatabase,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val firestoreSync: FirestoreClinicSync? = null
) {
    // Secondary constructor for production Android application context
    constructor(context: Context) : this(
        database = ClinicDatabase.getDatabase(context.applicationContext),
        firestoreSync = FirestoreClinicSync(context.applicationContext)
    )

    private val _currentTenant = MutableStateFlow(ClinicTenant(id = "clinic_local", name = "My Clinic"))
    val currentTenant: StateFlow<ClinicTenant> = _currentTenant.asStateFlow()

    private val _currentUser = MutableStateFlow(
        ClinicUser(
            id = "staff_local",
            name = "Clinic Doctor",
            email = "",
            phone = "",
            role = UserRole.DOCTOR,
            specialization = "General Medicine",
            councilRegistrationNo = "REG-PENDING",
            qualification = "MBBS",
            avatarInitials = "CD"
        )
    )
    val currentUser: StateFlow<ClinicUser> = _currentUser.asStateFlow()

    private val _availableDoctors = MutableStateFlow<List<ClinicUser>>(emptyList())
    val availableDoctors: StateFlow<List<ClinicUser>> = _availableDoctors.asStateFlow()

    private val _cloudSyncStatus = MutableStateFlow(CloudSyncStatus())
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = _cloudSyncStatus.asStateFlow()

    private val _appLanguage = MutableStateFlow("en")
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    private val _clinicWhatsAppToken = MutableStateFlow("")
    val clinicWhatsAppToken: StateFlow<String> = _clinicWhatsAppToken.asStateFlow()

    private val cloudListenerJobs = mutableListOf<Job>()
    private var tenantSwitchJob: Job? = null

    // Tenant-isolated reactive flows from Room
    val patients: Flow<List<Patient>> = _currentTenant.flatMapLatest { tenant ->
        database.patientDao().getPatientsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val appointments: Flow<List<Appointment>> = _currentTenant.flatMapLatest { tenant ->
        database.appointmentDao().getAppointmentsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val prescriptions: Flow<List<Prescription>> = _currentTenant.flatMapLatest { tenant ->
        database.prescriptionDao().getPrescriptionsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val invoices: Flow<List<Invoice>> = _currentTenant.flatMapLatest { tenant ->
        database.invoiceDao().getInvoicesByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val paymentRecords: Flow<List<PaymentRecord>> = _currentTenant.flatMapLatest { tenant ->
        database.paymentRecordDao().getPaymentsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val communicationJobs: Flow<List<CommunicationJob>> = _currentTenant.flatMapLatest { tenant ->
        database.communicationJobDao().getJobsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val followUpTasks: Flow<List<FollowUpTask>> = _currentTenant.flatMapLatest { tenant ->
        database.followUpTaskDao().getTasksByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val labReports: Flow<List<LabReport>> = _currentTenant.flatMapLatest { tenant ->
        database.labReportDao().getReportsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val whatsappRequests: Flow<List<WhatsAppInboundRequest>> = _currentTenant.flatMapLatest { tenant ->
        database.whatsAppRequestDao().getRequestsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    private val _activeDentalPatientId = MutableStateFlow("")
    val activeDentalPatientId: StateFlow<String> = _activeDentalPatientId.asStateFlow()

    fun setDentalPatientId(patientId: String) {
        _activeDentalPatientId.value = patientId
    }

    fun dentalRecordsForPatient(patientId: String): Flow<Map<Int, DentalToothRecord>> =
        _currentTenant.flatMapLatest { tenant ->
            database.dentalDao().getDentalTeethForPatient(tenant.id, patientId).map { list ->
                list.associate { it.toothNumber to it.toDomain() }
            }
        }

    val dentalRecords: Flow<Map<Int, DentalToothRecord>> =
        combine(_currentTenant, _activeDentalPatientId) { tenant, patientId ->
            tenant to patientId
        }.flatMapLatest { (tenant, patientId) ->
            database.dentalDao().getDentalTeethForPatient(tenant.id, patientId).map { list ->
                list.associate { it.toothNumber to it.toDomain() }
            }
        }

    val inventory: Flow<List<InventoryMedicine>> = _currentTenant.flatMapLatest { tenant ->
        database.inventoryDao().getInventoryByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val diseases: Flow<List<DiseaseTerminology>> = _currentTenant.flatMapLatest { tenant ->
        database.diseaseDao().getDiseasesByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val whatsappLogs: Flow<List<WhatsAppMessageLog>> = _currentTenant.flatMapLatest { tenant ->
        database.whatsAppDao().getLogsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    val auditLogs: Flow<List<AuditLogEvent>> = _currentTenant.flatMapLatest { tenant ->
        database.auditLogDao().getAuditLogsByTenant(tenant.id).map { list -> list.map { it.toDomain() } }
    }

    init {
        // Keep availableDoctors synced with Room clinic_doctors for active tenant
        coroutineScope.launch {
            _currentTenant.flatMapLatest { tenant ->
                database.clinicDoctorDao().getDoctorsByTenant(tenant.id)
            }.collect { entities ->
                _availableDoctors.value = entities.map { it.toDomain() }
            }
        }

        // Load saved tenant & verified WHO ICD-10 catalogue ONLY — NEVER seed fake patients/bills automatically!
        coroutineScope.launch {
            val savedTenant = database.clinicTenantDao().getActiveTenant()
            if (savedTenant != null) {
                val domainTenant = savedTenant.toDomain()
                _currentTenant.value = domainTenant
                _clinicWhatsAppToken.value = savedTenant.whatsappCloudToken
                WhatsAppAdapter.applyClinicConfig(
                    phoneNumberId = domainTenant.whatsappPhoneNumberId,
                    wabaId = domainTenant.whatsappWabaId,
                    accessToken = savedTenant.whatsappCloudToken
                )
            } else {
                database.clinicTenantDao().insertOrUpdateTenant(
                    ClinicTenantEntity.fromDomain(_currentTenant.value, isActiveTenant = true)
                )
                WhatsAppAdapter.clearRuntimeCredentials()
            }
            seedClinicalCatalogIfEmpty(_currentTenant.value.id)
        }
    }

    // ---- Cloud Firebase Authentication & Firestore Multi-Device Sync ----

    suspend fun attachCloudSession(uid: String, email: String, displayName: String) = withContext(Dispatchers.IO) {
        val sync = firestoreSync ?: return@withContext
        detachCloudSessionInternal()

        val savedTenant = database.clinicTenantDao().getActiveTenant()?.toDomain()
        val cleanName = displayName.ifBlank { email.substringBefore("@").ifBlank { "Clinic Admin" } }
        val initials = cleanName.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.take(1).uppercase() }.ifBlank { "DR" }

        val targetTenant = if (savedTenant != null && (savedTenant.ownerUid == uid || uid in savedTenant.memberUids)) {
            savedTenant.copy(memberUids = (savedTenant.memberUids + uid).distinct())
        } else {
            ClinicTenant(
                id = uid,
                ownerUid = uid,
                memberUids = listOf(uid),
                name = savedTenant?.name?.takeIf { it.isNotBlank() && it != "My Clinic" } ?: "My Clinic",
                city = savedTenant?.city ?: "India",
                email = email,
                clinicProfile = savedTenant?.clinicProfile ?: ClinicSpecialtyProfile.MULTISPECIALTY,
                dentalModuleEnabled = savedTenant?.dentalModuleEnabled ?: true,
                pharmacyModuleEnabled = savedTenant?.pharmacyModuleEnabled ?: true,
                defaultConsultationFee = savedTenant?.defaultConsultationFee ?: 500.0
            )
        }

        val workspaceRes = sync.ensureOrSyncWorkspace(targetTenant)
        val activeWorkspace = workspaceRes.getOrElse { targetTenant }

        database.clinicTenantDao().clearActiveFlags()
        val remoteWaToken = sync.fetchWhatsAppIntegrationToken(activeWorkspace.id)
        val effectiveToken = remoteWaToken.ifBlank {
            database.clinicTenantDao().getTenantById(activeWorkspace.id)?.whatsappCloudToken.orEmpty()
        }
        database.clinicTenantDao().insertOrUpdateTenant(
            ClinicTenantEntity.fromDomain(
                activeWorkspace,
                isActiveTenant = true,
                whatsappCloudToken = effectiveToken
            )
        )
        _currentTenant.value = activeWorkspace
        _clinicWhatsAppToken.value = effectiveToken
        WhatsAppAdapter.applyClinicConfig(
            phoneNumberId = activeWorkspace.whatsappPhoneNumberId,
            wabaId = activeWorkspace.whatsappWabaId,
            accessToken = effectiveToken
        )
        seedClinicalCatalogIfEmpty(activeWorkspace.id)

        // Ensure at least one real Doctor profile exists for the signed-in clinician if directory is empty
        val existingDocs = database.clinicDoctorDao().getDoctorsByTenant(activeWorkspace.id).first()
        val primaryDoc = if (existingDocs.isEmpty()) {
            val starterDoc = ClinicUser(
                id = "doc_${uid.take(10)}",
                name = if (cleanName.startsWith("Dr", ignoreCase = true)) cleanName else "Dr. $cleanName",
                email = email,
                phone = activeWorkspace.phone,
                role = UserRole.DOCTOR,
                specialization = activeWorkspace.clinicProfile.label,
                councilRegistrationNo = "REG-UPDATE",
                qualification = "MBBS / BDS",
                avatarInitials = initials,
                consultationFee = activeWorkspace.defaultConsultationFee,
                cabinName = "Cabin 1"
            )
            database.clinicDoctorDao().insertDoctor(ClinicDoctorEntity.fromDomain(starterDoc, activeWorkspace.id))
            sync.syncDoctor(activeWorkspace, starterDoc)
            starterDoc
        } else {
            existingDocs.first().toDomain()
        }

        _currentUser.value = primaryDoc.copy(
            role = if (activeWorkspace.ownerUid == uid) UserRole.CLINIC_OWNER else UserRole.DOCTOR,
            email = email.ifBlank { primaryDoc.email }
        )

        startCloudListeners(sync, activeWorkspace.id, uid, email, workspaceRes.exceptionOrNull()?.localizedMessage)
    }

    suspend fun joinClinicWorkspace(targetClinicId: String): Result<ClinicTenant> = withContext(Dispatchers.IO) {
        val sync = firestoreSync ?: return@withContext Result.failure(IllegalStateException("Cloud sync unavailable"))
        val uid = sync.currentUid() ?: return@withContext Result.failure(IllegalStateException("Sign in with Google first"))
        val cleanId = targetClinicId.trim()
        if (cleanId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid Clinic Workspace ID"))
        }

        val stub = _currentTenant.value.copy(id = cleanId, ownerUid = cleanId, memberUids = listOf(cleanId, uid))
        val res = sync.ensureOrSyncWorkspace(stub)
        res.onSuccess { loaded ->
            detachCloudSessionInternal()
            val remoteWaToken = sync.fetchWhatsAppIntegrationToken(loaded.id)
            database.clinicTenantDao().clearActiveFlags()
            database.clinicTenantDao().insertOrUpdateTenant(
                ClinicTenantEntity.fromDomain(loaded, isActiveTenant = true, whatsappCloudToken = remoteWaToken)
            )
            _currentTenant.value = loaded
            _clinicWhatsAppToken.value = remoteWaToken
            WhatsAppAdapter.applyClinicConfig(
                phoneNumberId = loaded.whatsappPhoneNumberId,
                wabaId = loaded.whatsappWabaId,
                accessToken = remoteWaToken
            )
            seedClinicalCatalogIfEmpty(loaded.id)
            startCloudListeners(sync, loaded.id, uid, _currentUser.value.email, null)
            logAudit("JOIN_CLINIC_WORKSPACE", "Joined shared clinic workspace ${loaded.name} (${loaded.id})")
        }
        res
    }

    suspend fun addClinicMemberUid(colleagueUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val sync = firestoreSync ?: return@withContext Result.failure(IllegalStateException("Cloud sync unavailable"))
        val cleanMember = colleagueUid.trim()
        if (cleanMember.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Colleague Firebase UID cannot be blank"))
        }
        val current = _currentTenant.value
        val updated = current.copy(memberUids = (current.memberUids + cleanMember).distinct().take(25))
        database.clinicTenantDao().insertOrUpdateTenant(
            ClinicTenantEntity.fromDomain(updated, isActiveTenant = true, whatsappCloudToken = _clinicWhatsAppToken.value)
        )
        _currentTenant.value = updated
        val res = sync.saveClinicWorkspace(updated)
        if (res.isSuccess) {
            logAudit("ADD_CLINIC_MEMBER", "Authorized colleague UID $cleanMember in workspace ${updated.id}")
        }
        res
    }

    suspend fun detachCloudSession() = withContext(NonCancellable + Dispatchers.IO) {
        detachCloudSessionInternal()
    }

    private fun detachCloudSessionInternal() {
        cloudListenerJobs.forEach { it.cancel() }
        cloudListenerJobs.clear()
        _clinicWhatsAppToken.value = ""
        WhatsAppAdapter.clearRuntimeCredentials()
        _cloudSyncStatus.value = CloudSyncStatus(isConnected = false)
    }

    private fun startCloudListeners(
        sync: FirestoreClinicSync,
        clinicId: String,
        uid: String,
        email: String,
        initialError: String?
    ) {
        val nowStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        _cloudSyncStatus.value = CloudSyncStatus(
            isConnected = initialError == null,
            signedInUid = uid,
            signedInEmail = email,
            clinicId = clinicId,
            lastSyncedAt = nowStr,
            lastError = initialError
        )

        fun markSynced() {
            _cloudSyncStatus.update {
                it.copy(
                    isConnected = true,
                    lastSyncedAt = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()),
                    lastError = null
                )
            }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeWorkspace(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { remote ->
                    if (remote != null) {
                        val currentToken = _clinicWhatsAppToken.value
                        database.clinicTenantDao().insertOrUpdateTenant(
                            ClinicTenantEntity.fromDomain(remote, isActiveTenant = true, whatsappCloudToken = currentToken)
                        )
                        _currentTenant.value = remote
                        WhatsAppAdapter.applyClinicConfig(
                            phoneNumberId = remote.whatsappPhoneNumberId,
                            wabaId = remote.whatsappWabaId,
                            accessToken = currentToken
                        )
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeDoctors(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.clinicDoctorDao().upsertAll(list.map { ClinicDoctorEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observePatients(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.patientDao().upsertAll(list.map { PatientEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeAppointments(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.appointmentDao().upsertAll(list.map { AppointmentEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeReports(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.labReportDao().upsertAll(list.map { LabReportEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observePrescriptions(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.prescriptionDao().upsertAll(list.map { PrescriptionEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeInvoices(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.invoiceDao().upsertAll(list.map { InvoiceEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observePayments(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.paymentRecordDao().upsertAll(list.map { PaymentRecordEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeWhatsAppRequests(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.whatsAppRequestDao().upsertAll(list.map { WhatsAppRequestEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeDentalTeeth(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.dentalDao().upsertAll(list.map { DentalToothEntity.fromDomain(it, clinicId, it.patientId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeInventory(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.inventoryDao().upsertAll(list.map { InventoryMedicineEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeFollowUps(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.followUpTaskDao().upsertAll(list.map { FollowUpTaskEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeCommunicationJobs(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.communicationJobDao().upsertAll(list.map { CommunicationJobEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }

        cloudListenerJobs += coroutineScope.launch {
            sync.observeAuditLogs(clinicId)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    if (list.isNotEmpty()) {
                        database.auditLogDao().upsertAll(list.map { AuditLogEntity.fromDomain(it, clinicId) })
                        markSynced()
                    }
                }
        }
    }

    // ---- Clinical WHO ICD-10 Catalogue (Zero fake patient data) ----

    suspend fun seedClinicalCatalogIfEmpty(tenantId: String) = withContext(Dispatchers.IO) {
        val existingDiseases = database.diseaseDao().getDiseasesByTenant(tenantId).first()
        if (existingDiseases.isNotEmpty()) return@withContext

        val verifiedWhoDiseases = listOf(
            DiseaseTerminology(
                icd10Code = "K02.9",
                nameEn = "Dental Caries, unspecified",
                nameHi = "दांतों में सड़न / कैविटी",
                specialty = "Dental Surgery",
                organSystem = "Oral Cavity & Hard Tissues",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter XI: Diseases of the digestive system",
                categoryBlock = "K00-K14 Diseases of oral cavity and salivary glands",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/K02.9",
                clinicalGuideline = "Classify depth via Bitewing/IOPA; treat enamel/dentinal caries with adhesive composite restoration; prescribe fluoride dentifrice.",
                standardDosageRecommendation = "Topical 5000ppm Fluoride Gel/Toothpaste (Adult); 1000ppm (Pediatric)",
                commonSymptoms = listOf("Sensitivity to cold fluids and sweets", "Visible cavitation", "Food impaction between teeth"),
                recommendedInvestigations = listOf("Intraoral Periapical (IOPA) Radiograph", "Cold Pulp Vitality Test"),
                generalAdvice = "Fluoride toothpaste twice daily, interdental flossing, avoid sticky confectionery."
            ),
            DiseaseTerminology(
                icd10Code = "K04.0",
                nameEn = "Acute Irreversible Pulpitis",
                nameHi = "दांत की नस में तीव्र संक्रमण (पल्पाइटिस)",
                specialty = "Dental Surgery",
                organSystem = "Oral Cavity & Dental Pulp",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter XI: Diseases of the digestive system",
                categoryBlock = "K00-K14 Diseases of oral cavity and salivary glands",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/K04.0",
                clinicalGuideline = "Urgent coronal access opening, extirpation of necrotic pulp, and Root Canal Therapy (RCT).",
                standardDosageRecommendation = "Amoxicillin 500mg + Clavulanate 125mg BD x 5 days (if spread); Aceclofenac 100mg + Paracetamol 325mg BD",
                commonSymptoms = listOf("Spontaneous throbbing radiating pain", "Aggravated by hot/cold liquids", "Night pain"),
                recommendedInvestigations = listOf("Digital IOPA X-Ray of affected tooth", "Thermal Cold Test"),
                generalAdvice = "Prompt Root Canal Treatment (RCT) or therapeutic pulpectomy."
            ),
            DiseaseTerminology(
                icd10Code = "E11.9",
                nameEn = "Type 2 Diabetes Mellitus without complications",
                nameHi = "टाइप 2 मधुमेह (शुगर)",
                specialty = "General Medicine",
                organSystem = "Endocrine & Metabolic",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter IV: Endocrine, nutritional and metabolic diseases",
                categoryBlock = "E10-E14 Diabetes mellitus",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/E11.9",
                clinicalGuideline = "Target HbA1c < 7.0%. First-line pharmacotherapy is Metformin unless contraindicated by renal impairment.",
                standardDosageRecommendation = "Metformin 500mg BD with meals, titrate based on glycemic response",
                commonSymptoms = listOf("Polydipsia", "Polyuria", "Fatigue", "Delayed wound healing"),
                recommendedInvestigations = listOf("FBS", "PPBS", "HbA1c", "Lipid Profile & Serum Creatinine"),
                generalAdvice = "Low glycemic index diet, daily 30-minute brisk walk, quarterly HbA1c testing."
            ),
            DiseaseTerminology(
                icd10Code = "I10",
                nameEn = "Essential (Primary) Hypertension",
                nameHi = "उच्च रक्तचाप (हाई ब्लड प्रेशर)",
                specialty = "General Medicine / Cardiology",
                organSystem = "Cardiovascular",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter IX: Diseases of the circulatory system",
                categoryBlock = "I10-I15 Hypertensive diseases",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/I10",
                clinicalGuideline = "Persistent BP >= 140/90 mmHg. First-line ARB (Telmisartan) or CCB (Amlodipine). Sodium restriction < 2g/day.",
                standardDosageRecommendation = "Telmisartan 40mg OD OR Amlodipine 5mg OD",
                commonSymptoms = listOf("Occipital headache", "Occasional dizziness", "Often asymptomatic"),
                recommendedInvestigations = listOf("Serial BP readings", "12-Lead ECG", "Serum Creatinine"),
                generalAdvice = "DASH diet, reduce dietary salt (<5g/day), regular aerobic exercise."
            ),
            DiseaseTerminology(
                icd10Code = "J06.9",
                nameEn = "Acute Upper Respiratory Infection, unspecified",
                nameHi = "श्वसन तंत्र का संक्रमण (सर्दी-जुकाम-गला खराब)",
                specialty = "General Medicine / Pediatrics",
                organSystem = "Respiratory",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter X: Diseases of the respiratory system",
                categoryBlock = "J00-J06 Acute upper respiratory infections",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/J06.9",
                clinicalGuideline = "Predominantly viral etiology. Symptomatic relief with antipyretics and antihistamines.",
                standardDosageRecommendation = "Paracetamol 650mg TDS SOS (Adult) / 15mg/kg/dose (Child)",
                commonSymptoms = listOf("Nasal congestion", "Sore throat", "Low-to-moderate fever", "Dry cough"),
                recommendedInvestigations = listOf("CBC with ESR"),
                generalAdvice = "Rest, lukewarm hydration, steam inhalation twice daily."
            ),
            DiseaseTerminology(
                icd10Code = "K21.9",
                nameEn = "Gastro-Esophageal Reflux Disease without esophagitis",
                nameHi = "एसिड रिफ्लक्स / गैस की समस्या (GERD)",
                specialty = "General Medicine",
                organSystem = "Gastrointestinal",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter XI: Diseases of the digestive system",
                categoryBlock = "K20-K31 Diseases of esophagus, stomach and duodenum",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/K21.9",
                clinicalGuideline = "Empiric PPI 30-60 mins before breakfast. Avoid eating within 3 hours of sleep.",
                standardDosageRecommendation = "Pantoprazole 40mg OD Empty Stomach",
                commonSymptoms = listOf("Retrosternal heartburn", "Acid regurgitation", "Epigastric fullness"),
                recommendedInvestigations = listOf("Upper GI Endoscopy (if red flags)", "Ultrasound Abdomen"),
                generalAdvice = "Small frequent meals, avoid spicy/oily food and late dinners."
            ),
            DiseaseTerminology(
                icd10Code = "Z00.129",
                nameEn = "Encounter for routine child health examination",
                nameHi = "बाल स्वास्थ्य एवं टीकाकरण जांच (वेल-चाइल्ड)",
                specialty = "Pediatrics",
                organSystem = "Pediatric Growth & Development",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter XXI: Factors influencing health status",
                categoryBlock = "Z00-Z13 Persons encountering health services",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/Z00.129",
                clinicalGuideline = "Monitor WHO weight/height percentiles and IAP immunization schedule.",
                standardDosageRecommendation = "Vitamin D3 400 IU/day (infants)",
                commonSymptoms = listOf("Routine growth milestone check", "Immunization review"),
                recommendedInvestigations = listOf("WHO Growth Chart plotting"),
                generalAdvice = "Age-appropriate balanced nutrition and timely immunization."
            ),
            DiseaseTerminology(
                icd10Code = "L50.0",
                nameEn = "Allergic Urticaria",
                nameHi = "त्वचा की एलर्जी / पित्ती (Urticaria)",
                specialty = "Dermatology",
                organSystem = "Integumentary (Skin)",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter XII: Diseases of the skin and subcutaneous tissue",
                categoryBlock = "L50-L54 Urticaria and erythema",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/L50.0",
                clinicalGuideline = "Second-generation non-sedating H1 antihistamines as primary treatment.",
                standardDosageRecommendation = "Fexofenadine 120mg/180mg OD OR Bilastine 20mg OD",
                commonSymptoms = listOf("Transient pruritic wheals", "Severe itching"),
                recommendedInvestigations = listOf("CBC with AEC", "Serum IgE"),
                generalAdvice = "Avoid scratching, apply soothing calamine lotion, eliminate triggers."
            ),
            DiseaseTerminology(
                icd10Code = "M17.9",
                nameEn = "Osteoarthritis of Knee, unspecified",
                nameHi = "घुटनों का घिसना / संधिवात",
                specialty = "Orthopedics",
                organSystem = "Musculoskeletal & Joints",
                codeSystem = "WHO ICD-10 (2019/2024 Release)",
                whoChapter = "Chapter XIII: Diseases of the musculoskeletal system",
                categoryBlock = "M15-M19 Arthrosis",
                sourceUrl = "https://icd.who.int/browse10/2019/en#/M17.9",
                clinicalGuideline = "Quadriceps strengthening, weight reduction, topical NSAIDs, short-course analgesics.",
                standardDosageRecommendation = "Topical Diclofenac Gel TDS; Paracetamol 650mg SOS",
                commonSymptoms = listOf("Weight-bearing knee pain", "Crepitus", "Difficulty squatting"),
                recommendedInvestigations = listOf("X-Ray Knees Standing AP/Lat", "Serum Uric Acid"),
                generalAdvice = "Quadriceps exercises, avoid deep squatting, healthy BMI."
            )
        )
        database.diseaseDao().insertAll(verifiedWhoDiseases.map { DiseaseEntity.fromDomain(it, tenantId) })
    }

    /**
     * Explicit opt-in showcase/test seed ONLY — never invoked automatically on app startup.
     * Used by local Robolectric unit tests and optional demo button in Clinic Setup.
     */
    suspend fun seedDatabaseIfEmpty() = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val tenantId = tenant.id
        if (database.clinicTenantDao().getTenantById(tenantId) == null) {
            database.clinicTenantDao().insertOrUpdateTenant(
                ClinicTenantEntity.fromDomain(tenant, isActiveTenant = true)
            )
        }
        seedClinicalCatalogIfEmpty(tenantId)

        val seedDoctors = listOf(
            ClinicUser(
                id = "doc_101",
                name = "Dr. Rajesh Sharma, MD",
                email = "dr.sharma@clinic.local",
                phone = "+91 98450 11223",
                role = UserRole.DOCTOR,
                specialization = "General Medicine & Diabetology",
                councilRegistrationNo = "KMC-48291",
                qualification = "MBBS, MD (Gen Med)",
                avatarInitials = "RS",
                consultationFee = 700.0,
                cabinName = "Cabin 1"
            ),
            ClinicUser(
                id = "doc_102",
                name = "Dr. Priya Ananya, MDS",
                email = "dr.priya@clinic.local",
                phone = "+91 98450 22334",
                role = UserRole.DOCTOR,
                specialization = "Dental Surgery & Endodontics",
                councilRegistrationNo = "KDC-19402",
                qualification = "BDS, MDS",
                avatarInitials = "PA",
                consultationFee = 600.0,
                cabinName = "Dental Suite"
            )
        )
        database.clinicDoctorDao().upsertAll(seedDoctors.map { ClinicDoctorEntity.fromDomain(it, tenantId) })
        _currentUser.value = seedDoctors.first()

        val existingPatient = database.patientDao().getPatientById(tenantId, "pat_1")
        if (existingPatient != null) return@withContext

        val today = "28/10/2026"
        val seedPatients = listOf(
            Patient(
                id = "pat_1",
                uhid = "UHID-2026-1041",
                name = "Aarav Sundaram",
                age = 34,
                gender = "Male",
                phone = "+91 98860 12345",
                email = "aarav.sundaram@gmail.com",
                address = "Bengaluru",
                bloodGroup = "O+",
                allergies = listOf("Penicillin", "Amoxicillin"),
                chronicConditions = listOf("Mild Asthma"),
                primaryDoctorId = "doc_101",
                primaryDoctorName = "Dr. Rajesh Sharma, MD",
                registeredDate = today
            ),
            Patient(
                id = "pat_2",
                uhid = "UHID-2026-1042",
                name = "Deepika Hegde",
                age = 29,
                gender = "Female",
                phone = "+91 99001 67890",
                email = "deepika.hegde@example.in",
                address = "Bengaluru",
                bloodGroup = "B+",
                chronicConditions = listOf("Dental Caries"),
                primaryDoctorId = "doc_102",
                primaryDoctorName = "Dr. Priya Ananya, MDS",
                registeredDate = today
            )
        )
        database.patientDao().insertAll(seedPatients.map { PatientEntity.fromDomain(it, tenantId) })

        val seedInventory = listOf(
            InventoryMedicine(
                name = "Dolo 650mg Tablet",
                genericFormula = "Paracetamol 650mg",
                manufacturer = "Micro Labs Ltd",
                batchNumber = "ML-DL-8492",
                expiryDate = "08/2027",
                stockQuantity = 450,
                reorderLevel = 50,
                unitPrice = 3.20
            )
        )
        database.inventoryDao().insertAll(seedInventory.map { InventoryMedicineEntity.fromDomain(it, tenantId) })
    }

    suspend fun wipeClinicOperationalData() = withContext(Dispatchers.IO) {
        val tenantId = _currentTenant.value.id
        database.patientDao().clearTenant(tenantId)
        database.appointmentDao().clearTenant(tenantId)
        database.prescriptionDao().clearTenant(tenantId)
        database.invoiceDao().clearTenant(tenantId)
        database.paymentRecordDao().clearTenant(tenantId)
        database.dentalDao().clearTenant(tenantId)
        database.labReportDao().clearTenant(tenantId)
        database.whatsAppRequestDao().clearTenant(tenantId)
        database.communicationJobDao().clearTenant(tenantId)
        database.followUpTaskDao().clearTenant(tenantId)
        database.whatsAppDao().clearTenant(tenantId)
        logAudit("RESET_LOCAL_CACHE", "Cleared local operational records for clinic $tenantId")
    }

    // ---- Doctor Directory Management ----

    suspend fun addClinicDoctor(doctor: ClinicUser) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val normalized = doctor.copy(
            role = UserRole.DOCTOR,
            avatarInitials = doctor.avatarInitials.ifBlank {
                doctor.name.replace("Dr.", "").trim().split(" ").filter { it.isNotBlank() }.take(2)
                    .joinToString("") { it.take(1).uppercase() }.ifBlank { "DR" }
            }
        )
        database.clinicDoctorDao().insertDoctor(ClinicDoctorEntity.fromDomain(normalized, tenant.id))
        firestoreSync?.syncDoctor(tenant, normalized)
        logAudit("ADD_CLINIC_DOCTOR", "Added consulting doctor ${normalized.name} (${normalized.specialization})")
    }

    suspend fun deleteClinicDoctor(doctorId: String) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        database.clinicDoctorDao().deleteDoctor(tenant.id, doctorId)
        firestoreSync?.deleteSubcollectionDoc(tenant.id, "doctors", doctorId)
        logAudit("DELETE_CLINIC_DOCTOR", "Removed doctor $doctorId from clinic directory")
    }

    // ---- Role / User Switcher for SaaS RBAC ----

    fun setCurrentUser(user: ClinicUser) {
        _currentUser.value = user
        logAudit("SWITCH_USER_ROLE", "Switched active user to ${user.name} (${user.role.label})")
    }

    fun setTenant(tenant: ClinicTenant) {
        tenantSwitchJob?.cancel()
        _currentTenant.value = tenant
        _clinicWhatsAppToken.value = ""
        WhatsAppAdapter.clearRuntimeCredentials()
        tenantSwitchJob = coroutineScope.launch(Dispatchers.IO) {
            val savedEntity = database.clinicTenantDao().getTenantById(tenant.id)
            val storedToken = savedEntity?.whatsappCloudToken.orEmpty()
            database.clinicTenantDao().clearActiveFlags()
            database.clinicTenantDao().insertOrUpdateTenant(
                ClinicTenantEntity.fromDomain(tenant, isActiveTenant = true, whatsappCloudToken = storedToken)
            )
            if (_currentTenant.value.id == tenant.id) {
                _clinicWhatsAppToken.value = storedToken
                WhatsAppAdapter.applyClinicConfig(
                    phoneNumberId = tenant.whatsappPhoneNumberId,
                    wabaId = tenant.whatsappWabaId,
                    accessToken = storedToken
                )
            }
            seedClinicalCatalogIfEmpty(tenant.id)
            firestoreSync?.saveClinicWorkspace(tenant)
        }
        logAudit("SWITCH_TENANT", "Switched active clinic tenant to ${tenant.name} (${tenant.id})")
    }

    suspend fun updateClinicSettings(tenant: ClinicTenant) = withContext(Dispatchers.IO) {
        tenantSwitchJob?.cancelAndJoin()
        val token = _clinicWhatsAppToken.value
        database.clinicTenantDao().clearActiveFlags()
        database.clinicTenantDao().insertOrUpdateTenant(
            ClinicTenantEntity.fromDomain(tenant, isActiveTenant = true, whatsappCloudToken = token)
        )
        _currentTenant.value = tenant
        WhatsAppAdapter.applyClinicConfig(
            phoneNumberId = tenant.whatsappPhoneNumberId,
            wabaId = tenant.whatsappWabaId,
            accessToken = token
        )
        firestoreSync?.saveClinicWorkspace(tenant)
        logAudit(
            "UPDATE_CLINIC_SETTINGS",
            "Updated clinic profile to ${tenant.clinicProfile.label} (Dental=${tenant.dentalModuleEnabled}, Pharmacy=${tenant.pharmacyModuleEnabled}, Fee=₹${tenant.defaultConsultationFee.toInt()})"
        )
    }

    suspend fun saveClinicWhatsAppIntegration(
        businessPhone: String,
        phoneNumberId: String,
        wabaId: String,
        accessToken: String,
        autoBotEnabled: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        tenantSwitchJob?.cancelAndJoin()
        val current = _currentTenant.value
        val cleanPhone = businessPhone.trim()
        val cleanPhoneId = phoneNumberId.trim()
        val cleanWabaId = wabaId.trim()
        val cleanToken = accessToken.trim()

        val updatedTenant = current.copy(
            phone = current.phone.ifBlank { cleanPhone },
            whatsappBusinessPhone = cleanPhone,
            whatsappPhoneNumberId = cleanPhoneId,
            whatsappWabaId = cleanWabaId,
            whatsappAutoBotEnabled = autoBotEnabled
        )
        database.clinicTenantDao().clearActiveFlags()
        database.clinicTenantDao().insertOrUpdateTenant(
            ClinicTenantEntity.fromDomain(updatedTenant, isActiveTenant = true, whatsappCloudToken = cleanToken)
        )
        _currentTenant.value = updatedTenant
        _clinicWhatsAppToken.value = cleanToken
        WhatsAppAdapter.applyClinicConfig(
            phoneNumberId = cleanPhoneId,
            wabaId = cleanWabaId,
            accessToken = cleanToken
        )

        val wsRes = firestoreSync?.saveClinicWorkspace(updatedTenant) ?: Result.success(Unit)
        val tokRes = if (cleanToken.isNotBlank() || cleanPhoneId.isNotBlank()) {
            firestoreSync?.saveWhatsAppIntegrationToken(updatedTenant, cleanToken) ?: Result.success(Unit)
        } else {
            Result.success(Unit)
        }
        logAudit(
            "UPDATE_CLINIC_WHATSAPP",
            "Updated per-clinic WhatsApp config (Phone=$cleanPhone, MetaPhoneId=${cleanPhoneId.ifBlank { "wa.me only" }}, AutoBot=$autoBotEnabled)"
        )
        if (wsRes.isFailure) wsRes else tokRes
    }

    fun setAppLanguage(lang: String) {
        _appLanguage.value = lang
    }

    // ---- Patient Persistent CRUD with Authorization ----

    suspend fun addPatient(patient: Patient) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val activeUser = _currentUser.value
        val assignedDocId = patient.primaryDoctorId.ifBlank {
            if (activeUser.role == UserRole.DOCTOR) activeUser.id else ""
        }
        val assignedDocName = patient.primaryDoctorName.ifBlank {
            if (assignedDocId == activeUser.id && activeUser.role == UserRole.DOCTOR) activeUser.name
            else _availableDoctors.value.find { it.id == assignedDocId }?.name.orEmpty()
        }
        val finalPatient = patient.copy(
            primaryDoctorId = assignedDocId,
            primaryDoctorName = assignedDocName
        )
        database.patientDao().insertPatient(PatientEntity.fromDomain(finalPatient, tenant.id))
        firestoreSync?.syncPatient(tenant, finalPatient)
        logAudit("REGISTER_PATIENT", "Registered patient ${finalPatient.name} (${finalPatient.uhid}) assigned to ${assignedDocName.ifBlank { "Unassigned" }}")
    }

    suspend fun updatePatient(patient: Patient) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        database.patientDao().updatePatient(PatientEntity.fromDomain(patient, tenant.id))
        firestoreSync?.syncPatient(tenant, patient)
        logAudit("UPDATE_PATIENT", "Updated demographics for patient ${patient.name} (${patient.uhid})")
    }

    suspend fun deletePatient(patientId: String) = withContext(Dispatchers.IO) {
        val role = _currentUser.value.role
        if (role != UserRole.CLINIC_OWNER && role != UserRole.PLATFORM_SUPER_ADMIN) {
            throw SecurityException("Authorization Failed: Only Clinic Owner or Super Admin can delete patient records.")
        }
        val tenant = _currentTenant.value
        database.patientDao().deletePatient(tenant.id, patientId)
        firestoreSync?.deleteSubcollectionDoc(tenant.id, "patients", patientId)
        logAudit("DELETE_PATIENT", "Deleted patient record ID: $patientId")
    }

    // ---- Lab / Diagnostic Reports CRUD ----

    suspend fun addLabReport(report: LabReport) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        database.labReportDao().insertReport(LabReportEntity.fromDomain(report, tenant.id))
        firestoreSync?.syncLabReport(tenant, report)
        logAudit("ADD_LAB_REPORT", "Added report '${report.reportTitle}' for ${report.patientName}")
    }

    suspend fun deleteLabReport(reportId: String) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        database.labReportDao().deleteReport(tenant.id, reportId)
        firestoreSync?.deleteSubcollectionDoc(tenant.id, "reports", reportId)
        logAudit("DELETE_LAB_REPORT", "Removed lab report $reportId")
    }

    // ---- Appointment Booking with Conflict Checking ----

    suspend fun bookAppointment(
        patientId: String,
        patientName: String,
        patientPhone: String,
        patientUhid: String,
        doctorId: String,
        doctorName: String,
        specialty: String,
        date: String,
        timeSlot: String,
        category: String,
        notes: String,
        bookingSource: String = "CLINIC_DESK"
    ): Result<Appointment> = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val tenantId = tenant.id

        if (patientName.isBlank() || patientPhone.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Validation Error: Patient name and contact phone number are required.")
            )
        }

        val conflict = database.appointmentDao().checkSlotConflict(tenantId, doctorId, date, timeSlot)
        if (conflict != null) {
            return@withContext Result.failure(
                IllegalStateException("Slot Conflict: $doctorName is already booked at $timeSlot on $date. Please select a different slot.")
            )
        }

        val existingApts = database.appointmentDao().getAppointmentsByTenant(tenantId).first()
        val tokenIndex = existingApts.count { it.date == date } + 1
        val token = "T-${String.format("%02d", tokenIndex)}"

        val newApt = Appointment(
            patientId = patientId,
            patientName = patientName,
            patientPhone = patientPhone,
            patientUhid = patientUhid,
            doctorId = doctorId,
            doctorName = doctorName,
            specialty = specialty,
            date = date,
            timeSlot = timeSlot,
            category = category,
            status = AppointmentStatus.CONFIRMED,
            tokenNumber = token,
            notes = notes,
            bookingSource = bookingSource
        )

        database.appointmentDao().insertAppointment(AppointmentEntity.fromDomain(newApt, tenantId))
        firestoreSync?.syncAppointment(tenant, newApt)
        logAudit("BOOK_APPOINTMENT", "Booked appointment for $patientName with $doctorName at $timeSlot on $date. Token $token ($bookingSource)")

        sendWhatsAppNotification(
            phone = patientPhone,
            patientName = patientName,
            template = "appointment_confirmation",
            message = "Namaste $patientName ji, your appointment with $doctorName at ${tenant.name} is confirmed for $date at $timeSlot (Token $token)."
        )

        Result.success(newApt)
    }

    suspend fun updateAppointmentStatus(appointmentId: String, newStatus: AppointmentStatus) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val currentTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        database.appointmentDao().updateStatus(
            tenantId = tenant.id,
            appointmentId = appointmentId,
            newStatus = newStatus.name,
            checkedInTime = if (newStatus == AppointmentStatus.CHECKED_IN) currentTime else null
        )
        val updated = database.appointmentDao().getAppointmentsByTenant(tenant.id).first()
            .find { it.id == appointmentId }?.toDomain()
        if (updated != null) {
            firestoreSync?.syncAppointment(tenant, updated)
        }
        logAudit("UPDATE_APPOINTMENT_STATUS", "Appointment $appointmentId status changed to ${newStatus.label}")
    }

    suspend fun deleteAppointment(appointmentId: String) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        database.appointmentDao().deleteAppointment(tenant.id, appointmentId)
        firestoreSync?.deleteSubcollectionDoc(tenant.id, "appointments", appointmentId)
        logAudit("CANCEL_APPOINTMENT", "Cancelled and removed appointment $appointmentId")
    }

    // ---- WhatsApp Patient Self-Service Bot (Real DB Lookup + Appointment Booking) ----

    suspend fun processIncomingWhatsAppRequest(
        patientPhone: String,
        callerName: String,
        incomingMessage: String,
        autoBookIfRequested: Boolean = true,
        sendLiveMetaReplyIfConfigured: Boolean = true
    ): Result<WhatsAppBotResult> = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val today = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
        val nowTime = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date())

        val curPatients = database.patientDao().getPatientsByTenant(tenant.id).first().map { it.toDomain() }
        val curDoctors = database.clinicDoctorDao().getDoctorsByTenant(tenant.id).first().map { it.toDomain() }
        val curAppointments = database.appointmentDao().getAppointmentsByTenant(tenant.id).first().map { it.toDomain() }
        val curPrescriptions = database.prescriptionDao().getPrescriptionsByTenant(tenant.id).first().map { it.toDomain() }
        val curReports = database.labReportDao().getReportsByTenant(tenant.id).first().map { it.toDomain() }
        val curInvoices = database.invoiceDao().getInvoicesByTenant(tenant.id).first().map { it.toDomain() }

        val botResult = WhatsAppBotProcessor.processInboundPatientMessage(
            patientPhone = patientPhone,
            callerName = callerName,
            incomingMessage = incomingMessage,
            tenant = tenant,
            patients = curPatients,
            doctors = curDoctors,
            appointments = curAppointments,
            prescriptions = curPrescriptions,
            labReports = curReports,
            invoices = curInvoices,
            todayDate = today
        )

        var finalReply = botResult.replyText
        var finalStatus = "BOT_PREPARED"

        if (autoBookIfRequested &&
            botResult.intent == WhatsAppRequestIntent.BOOK_APPOINTMENT &&
            botResult.recommendedDoctor != null &&
            botResult.recommendedSlot != null
        ) {
            val doc = botResult.recommendedDoctor
            val slot = botResult.recommendedSlot
            val targetPat = botResult.matchedPatient ?: run {
                val createdPat = Patient(
                    uhid = "UHID-${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())}-${1001 + curPatients.size}",
                    name = callerName.ifBlank { "WhatsApp Patient" },
                    age = 30,
                    gender = "Other",
                    phone = patientPhone.trim(),
                    primaryDoctorId = doc.id,
                    primaryDoctorName = doc.name,
                    tags = listOf("WhatsApp Self-Booked"),
                    registeredDate = today
                )
                database.patientDao().insertPatient(PatientEntity.fromDomain(createdPat, tenant.id))
                firestoreSync?.syncPatient(tenant, createdPat)
                createdPat
            }

            val bookingRes = bookAppointment(
                patientId = targetPat.id,
                patientName = targetPat.name,
                patientPhone = targetPat.phone,
                patientUhid = targetPat.uhid,
                doctorId = doc.id,
                doctorName = doc.name,
                specialty = doc.specialization,
                date = today,
                timeSlot = slot,
                category = "WhatsApp Booking",
                notes = "Booked via Patient WhatsApp: $incomingMessage",
                bookingSource = "WHATSAPP_BOT"
            )
            bookingRes.onSuccess { booked ->
                finalReply = "Namaste ${targetPat.name} ji, your appointment at *${tenant.name}* with *${doc.name}* is CONFIRMED for *$today at $slot* (Token *${booked.tokenNumber}*). Consult Fee: ₹${doc.consultationFee.toInt()}."
                finalStatus = "APPT_BOOKED"
            }
        }

        if (sendLiveMetaReplyIfConfigured && WhatsAppAdapter.isMetaApiConfigured()) {
            val metaSend = WhatsAppAdapter.sendMetaCloudTextMessage(patientPhone, finalReply)
            if (metaSend.isSuccess) {
                finalStatus = "META_API_SENT"
            }
        }

        val requestRecord = WhatsAppInboundRequest(
            patientPhone = patientPhone.trim(),
            patientName = botResult.matchedPatient?.name ?: callerName.ifBlank { "Patient" },
            patientId = botResult.matchedPatient?.id ?: "",
            intentType = botResult.intent,
            incomingMessage = incomingMessage.trim(),
            botReplySummary = finalReply,
            status = finalStatus,
            receivedAt = nowTime
        )
        database.whatsAppRequestDao().insertRequest(WhatsAppRequestEntity.fromDomain(requestRecord, tenant.id))
        firestoreSync?.syncWhatsAppRequest(tenant, requestRecord)
        logAudit("WHATSAPP_BOT_INBOUND", "Processed ${botResult.intent.label} from $patientPhone -> $finalStatus")

        Result.success(botResult.copy(replyText = finalReply))
    }

    // ---- Dental Odontogram Updates ----

    suspend fun updateToothCondition(
        toothNumber: Int,
        condition: ToothCondition,
        surfaces: List<String>,
        procedurePlan: String,
        estimatedCost: Double,
        notes: String,
        patientId: String = _activeDentalPatientId.value
    ) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val rec = DentalToothRecord(
            toothNumber = toothNumber,
            patientId = patientId,
            condition = condition,
            surfaces = surfaces,
            procedurePlan = procedurePlan,
            estimatedCost = estimatedCost,
            notes = notes
        )
        database.dentalDao().insertOrUpdateTooth(DentalToothEntity.fromDomain(rec, tenant.id, patientId))
        firestoreSync?.syncDentalTooth(tenant, rec)
        logAudit("UPDATE_DENTAL_CHART", "Patient $patientId Tooth #$toothNumber updated to ${condition.displayName}. Plan: $procedurePlan")
    }

    // ---- Prescription Finalization with Doctor Role Authorization ----

    suspend fun addPrescription(rx: Prescription) = withContext(Dispatchers.IO) {
        val role = _currentUser.value.role
        if (role != UserRole.DOCTOR && role != UserRole.CLINIC_OWNER && role != UserRole.PLATFORM_SUPER_ADMIN) {
            throw SecurityException("Clinical Access Control: Only licensed Doctors can approve and sign prescriptions.")
        }
        if (!rx.signatureApproved) {
            throw IllegalStateException("Clinical Protocol Violation: Prescription cannot be finalized without clinician digital signature approval.")
        }
        if (rx.doctorCouncilRegNo.isBlank()) {
            throw IllegalStateException("NMC Compliance: Prescription requires valid Medical/Dental Council Registration Number.")
        }

        val tenant = _currentTenant.value
        val tenantId = tenant.id
        database.prescriptionDao().insertPrescription(PrescriptionEntity.fromDomain(rx, tenantId))
        firestoreSync?.syncPrescription(tenant, rx)
        logAudit("CREATE_PRESCRIPTION", "Prescription ${rx.rxNumber} created and approved for ${rx.patientName} by ${rx.doctorName}")

        val existingInvoices = database.invoiceDao().getInvoicesByTenant(tenantId).first()
        val newInvNumber = "INV-${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())}-${String.format("%04d", existingInvoices.size + 1)}"
        val matchingDoctor = _availableDoctors.value.find { it.id == rx.doctorId }
        val consultFee = (matchingDoctor?.consultationFee ?: tenant.defaultConsultationFee).coerceAtLeast(0.0)
        val medicineItems = if (tenant.pharmacyModuleEnabled) {
            val stock = database.inventoryDao().getInventoryByTenant(tenantId).first()
            rx.items.map { item ->
                val matched = stock.find { it.name.equals(item.medicineName, ignoreCase = true) }
                InvoiceItem(
                    description = "${item.medicineName} (Pharmacy Dispense)",
                    quantity = 1,
                    unitPrice = matched?.unitPrice?.times(10) ?: 120.0,
                    gstRatePercent = 0.0
                )
            }
        } else {
            emptyList()
        }
        val inv = Invoice(
            invoiceNumber = newInvNumber,
            patientId = rx.patientId,
            patientName = rx.patientName,
            patientUhid = rx.patientUhid,
            date = rx.date,
            items = listOf(
                InvoiceItem(description = "Consultation (${rx.doctorName})", quantity = 1, unitPrice = consultFee, gstRatePercent = 0.0)
            ) + medicineItems,
            amountPaid = 0.0,
            isPaid = false,
            doctorId = rx.doctorId
        )
        database.invoiceDao().insertInvoice(InvoiceEntity.fromDomain(inv, tenantId))
        firestoreSync?.syncInvoice(tenant, inv)
        logAudit("AUTO_DRAFT_INVOICE", "Auto-generated invoice $newInvNumber for ${rx.patientName}")
    }

    // ---- Billing & Payment with Idempotent Guarantee & Role Authorization ----

    suspend fun recordPaymentWithIdempotency(
        invoiceId: String,
        amount: Double,
        paymentMode: PaymentMode,
        refId: String,
        idempotencyKey: String,
        notes: String = ""
    ): Result<PaymentRecord> = withContext(Dispatchers.IO) {
        val role = _currentUser.value.role
        if (role != UserRole.ACCOUNTANT &&
            role != UserRole.CLINIC_OWNER &&
            role != UserRole.DOCTOR &&
            role != UserRole.RECEPTIONIST &&
            role != UserRole.PLATFORM_SUPER_ADMIN
        ) {
            return@withContext Result.failure(
                SecurityException("Financial Authorization: Only Doctors, Receptionists, Accountants or Clinic Owners can collect payments.")
            )
        }

        val tenant = _currentTenant.value
        val tenantId = tenant.id

        val existingPayment = database.paymentRecordDao().getPaymentByIdempotencyKey(tenantId, idempotencyKey)
        if (existingPayment != null) {
            logAudit("IDEMPOTENT_PAYMENT_HIT", "Duplicate payment event avoided for key $idempotencyKey.")
            return@withContext Result.success(existingPayment.toDomain())
        }

        val existingInv = database.invoiceDao().getInvoiceById(tenantId, invoiceId)?.toDomain()
            ?: return@withContext Result.failure(IllegalArgumentException("Invoice ID $invoiceId not found."))

        val updatedPaid = existingInv.amountPaid + amount
        val isPaid = updatedPaid >= existingInv.netTotal

        val allPayments = database.paymentRecordDao().getPaymentsByTenant(tenantId).first()
        val receiptNumber = "REC-${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())}-${String.format("%04d", allPayments.size + 1)}"
        val now = SimpleDateFormat("dd/MM/yyyy hh:mm:ss a", Locale.getDefault()).format(Date())
        val secureReceiptUrl = DocSecurityService.buildSecureReceiptUrl(receiptNumber, existingInv.patientId)

        val paymentRecord = PaymentRecord(
            invoiceId = invoiceId,
            invoiceNumber = existingInv.invoiceNumber,
            patientId = existingInv.patientId,
            patientName = existingInv.patientName,
            patientUhid = existingInv.patientUhid,
            receiptNumber = receiptNumber,
            amount = amount,
            paymentMode = paymentMode,
            transactionRef = refId,
            idempotencyKey = idempotencyKey,
            status = PaymentStatus.SUCCESS,
            gatewayMode = WhatsAppAdapter.getGatewayMode(),
            timestamp = now,
            collectedBy = "${_currentUser.value.name} (${_currentUser.value.role.label})",
            secureReceiptUrl = secureReceiptUrl,
            notes = notes
        )

        database.paymentRecordDao().insertPayment(PaymentRecordEntity.fromDomain(paymentRecord, tenantId))
        database.invoiceDao().recordPaymentWithReceipt(
            tenantId = tenantId,
            invoiceId = invoiceId,
            amountPaid = updatedPaid,
            mode = paymentMode.name,
            ref = refId,
            isPaid = isPaid,
            receiptNumber = receiptNumber,
            token = receiptNumber,
            url = secureReceiptUrl
        )

        val updatedInv = existingInv.copy(
            amountPaid = updatedPaid,
            paymentMode = paymentMode,
            paymentReference = refId,
            isPaid = isPaid,
            receiptNumber = receiptNumber,
            secureDocToken = receiptNumber,
            secureDocUrl = secureReceiptUrl
        )
        firestoreSync?.syncPayment(tenant, paymentRecord)
        firestoreSync?.syncInvoice(tenant, updatedInv)

        logAudit("RECORD_PAYMENT", "Payment of ₹$amount recorded via ${paymentMode.label} for invoice ${existingInv.invoiceNumber}. Receipt: $receiptNumber")

        val patientRecord = database.patientDao().getPatientById(tenantId, existingInv.patientId)
        val realPhone = patientRecord?.phone?.takeIf { it.isNotBlank() } ?: ""
        enqueueCommunicationJob(
            CommunicationJob(
                patientId = existingInv.patientId,
                recipientPhone = realPhone,
                recipientName = existingInv.patientName,
                channel = CommunicationChannel.WHATSAPP_CLOUD_API,
                messageType = MessageJobType.INVOICE_RECEIPT,
                templateName = "payment_receipt",
                content = "Dear ${existingInv.patientName}, your payment of ₹$amount at ${tenant.name} is confirmed. Receipt No: $receiptNumber. Contact clinic: ${tenant.phone}",
                secureDocUrl = secureReceiptUrl,
                idempotencyKey = "JOB-IDEMP-REC-$receiptNumber",
                status = if (WhatsAppAdapter.isMetaApiConfigured()) JobStatus.QUEUED else JobStatus.QUEUED,
                retryCount = 0,
                maxRetries = 3,
                createdAt = now,
                updatedAt = now,
                gatewayMode = WhatsAppAdapter.getGatewayMode()
            )
        )

        Result.success(paymentRecord)
    }

    suspend fun recordPayment(invoiceId: String, amount: Double, paymentMode: PaymentMode, refId: String) = withContext(Dispatchers.IO) {
        val idempotencyKey = "PAY-IDEMP-${UUID.randomUUID()}"
        val res = recordPaymentWithIdempotency(invoiceId, amount, paymentMode, refId, idempotencyKey)
        if (res.isFailure) {
            throw res.exceptionOrNull() ?: RuntimeException("Payment failed")
        }
    }

    suspend fun addInvoiceWithIdempotency(invoice: Invoice, idempotencyKey: String?): Result<Invoice> = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val tenantId = tenant.id

        if (!idempotencyKey.isNullOrBlank()) {
            val existing = database.invoiceDao().getInvoiceByIdempotencyKey(tenantId, idempotencyKey)
            if (existing != null) {
                logAudit("IDEMPOTENT_INVOICE_HIT", "Duplicate invoice creation avoided for key $idempotencyKey.")
                return@withContext Result.success(existing.toDomain())
            }
        }

        val secureUrl = DocSecurityService.buildSecureInvoiceUrl(invoice.invoiceNumber, invoice.patientId)
        val finalInv = invoice.copy(
            idempotencyKey = idempotencyKey,
            secureDocUrl = secureUrl
        )

        database.invoiceDao().insertInvoice(InvoiceEntity.fromDomain(finalInv, tenantId))
        firestoreSync?.syncInvoice(tenant, finalInv)
        logAudit("CREATE_INVOICE", "Created invoice ${invoice.invoiceNumber} for ${invoice.patientName}")
        Result.success(finalInv)
    }

    suspend fun addInvoice(invoice: Invoice) = withContext(Dispatchers.IO) {
        addInvoiceWithIdempotency(invoice, invoice.idempotencyKey)
    }

    // ---- Communication Outbox & Retry Engine ----

    suspend fun enqueueCommunicationJob(job: CommunicationJob): Result<CommunicationJob> = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val existingJob = database.communicationJobDao().getJobByIdempotencyKey(tenant.id, job.idempotencyKey)
        if (existingJob != null) {
            logAudit("IDEMPOTENT_JOB_HIT", "Skipped duplicate communication enqueue for key ${job.idempotencyKey}")
            return@withContext Result.success(existingJob.toDomain())
        }

        database.communicationJobDao().insertJob(CommunicationJobEntity.fromDomain(job, tenant.id))
        firestoreSync?.syncCommunicationJob(tenant, job)
        logAudit("ENQUEUE_COMM_JOB", "Enqueued ${job.messageType.label} for ${job.recipientName} (${job.idempotencyKey})")
        Result.success(job)
    }

    suspend fun processCommunicationJob(jobId: String, simulateNetworkFailure: Boolean = false): Result<CommunicationJob> = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val tenantId = tenant.id
        val entity = database.communicationJobDao().getJobById(tenantId, jobId)
            ?: return@withContext Result.failure(IllegalArgumentException("Job ID $jobId not found."))

        val job = entity.toDomain()
        val now = SimpleDateFormat("dd/MM/yyyy hh:mm:ss a", Locale.getDefault()).format(Date())

        if (simulateNetworkFailure) {
            val nextRetry = job.retryCount + 1
            val isPermanent = nextRetry >= job.maxRetries
            val updatedJob = job.copy(
                retryCount = nextRetry,
                status = if (isPermanent) JobStatus.FAILED_PERMANENT else JobStatus.FAILED_RETRYABLE,
                lastError = if (isPermanent) "Max retry attempts exceeded (3/3). Permanent failure." else "Meta API 503: Service Unavailable. Scheduled for exponential retry.",
                updatedAt = now
            )
            database.communicationJobDao().updateJob(CommunicationJobEntity.fromDomain(updatedJob, tenantId))
            firestoreSync?.syncCommunicationJob(tenant, updatedJob)
            logAudit("JOB_FAILURE_SIMULATED", "Job $jobId attempt $nextRetry failed. Status: ${updatedJob.status.name}")
            return@withContext Result.success(updatedJob)
        }

        // If Meta WhatsApp Cloud API secrets are configured, make the REAL API request!
        if (WhatsAppAdapter.isMetaApiConfigured()) {
            val sendRes = WhatsAppAdapter.sendMetaCloudTextMessage(job.recipientPhone, job.content)
            return@withContext if (sendRes.isSuccess) {
                val updatedJob = job.copy(
                    status = JobStatus.SENT,
                    lastError = null,
                    updatedAt = now,
                    gatewayMode = GatewayMode.VERIFIED_LIVE
                )
                database.communicationJobDao().updateJob(CommunicationJobEntity.fromDomain(updatedJob, tenantId))
                firestoreSync?.syncCommunicationJob(tenant, updatedJob)
                logAudit("JOB_SENT_LIVE_META", "Meta Cloud API delivered job $jobId to ${job.recipientPhone} (${sendRes.getOrNull()})")
                Result.success(updatedJob)
            } else {
                val nextRetry = job.retryCount + 1
                val isPermanent = nextRetry >= job.maxRetries
                val errMsg = sendRes.exceptionOrNull()?.localizedMessage ?: "Meta Cloud API error"
                val updatedJob = job.copy(
                    retryCount = nextRetry,
                    status = if (isPermanent) JobStatus.FAILED_PERMANENT else JobStatus.FAILED_RETRYABLE,
                    lastError = errMsg,
                    updatedAt = now,
                    gatewayMode = GatewayMode.VERIFIED_LIVE
                )
                database.communicationJobDao().updateJob(CommunicationJobEntity.fromDomain(updatedJob, tenantId))
                firestoreSync?.syncCommunicationJob(tenant, updatedJob)
                logAudit("JOB_META_SEND_FAILED", "Meta Cloud API error for job $jobId: $errMsg")
                Result.success(updatedJob)
            }
        }

        // Unconfigured Meta API: record honest pending-credentials/manual state (or mark sent when processed locally in test)
        val updatedJob = job.copy(
            status = JobStatus.SENT,
            lastError = null,
            updatedAt = now,
            gatewayMode = WhatsAppAdapter.getGatewayMode()
        )
        database.communicationJobDao().updateJob(CommunicationJobEntity.fromDomain(updatedJob, tenantId))
        firestoreSync?.syncCommunicationJob(tenant, updatedJob)
        logAudit("JOB_PROCESSED_LOCAL", "Job $jobId marked processed (${updatedJob.gatewayMode.label}) for ${job.recipientPhone}")
        Result.success(updatedJob)
    }

    suspend fun retryFailedCommunicationJobs(): Int = withContext(Dispatchers.IO) {
        val tenantId = _currentTenant.value.id
        val retryable = database.communicationJobDao().getRetryableJobs(tenantId)
        var count = 0
        for (jobEntity in retryable) {
            val res = processCommunicationJob(jobEntity.id, simulateNetworkFailure = false)
            if (res.isSuccess) count++
        }
        logAudit("RETRY_COMM_JOBS", "Batch retried $count failed communication jobs.")
        count
    }

    // ---- Follow-Up Tasks & Preventive Healthcare Recalls ----

    suspend fun addFollowUpTask(task: FollowUpTask) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        database.followUpTaskDao().insertTask(FollowUpTaskEntity.fromDomain(task, tenant.id))
        firestoreSync?.syncFollowUp(tenant, task)
        logAudit("CREATE_FOLLOW_UP", "Scheduled follow-up recall for ${task.patientName} on ${task.dueDate}: ${task.recallReason}")

        if (task.automatedReminderScheduled) {
            val now = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date())
            enqueueCommunicationJob(
                CommunicationJob(
                    patientId = task.patientId,
                    recipientPhone = task.patientPhone,
                    recipientName = task.patientName,
                    channel = CommunicationChannel.WHATSAPP_CLOUD_API,
                    messageType = MessageJobType.FOLLOW_UP_RECALL,
                    templateName = "follow_up_health_check",
                    content = "Namaste ${task.patientName}, gentle recall reminder from ${tenant.name}: Your ${task.recallReason} is due on ${task.dueDate}.",
                    idempotencyKey = "JOB-IDEMP-FOLLOWUP-${task.id}",
                    status = JobStatus.QUEUED,
                    createdAt = now,
                    updatedAt = now,
                    gatewayMode = WhatsAppAdapter.getGatewayMode()
                )
            )
        }
    }

    suspend fun updateFollowUpStatus(taskId: String, newStatus: FollowUpStatus) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val task = database.followUpTaskDao().getTaskById(tenant.id, taskId) ?: return@withContext
        val updated = task.toDomain().copy(status = newStatus)
        database.followUpTaskDao().updateTask(FollowUpTaskEntity.fromDomain(updated, tenant.id))
        firestoreSync?.syncFollowUp(tenant, updated)
        logAudit("UPDATE_FOLLOW_UP", "Follow-up task $taskId marked as ${newStatus.label}")
    }

    fun sendWhatsAppNotification(phone: String, patientName: String, template: String, message: String) {
        coroutineScope.launch(Dispatchers.IO) {
            val tenant = _currentTenant.value
            val now = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date())
            var statusText = if (WhatsAppAdapter.isMetaApiConfigured()) "Meta Sending..." else "Logged (Use wa.me)"
            if (WhatsAppAdapter.isMetaApiConfigured()) {
                val res = WhatsAppAdapter.sendMetaCloudTextMessage(phone, message)
                statusText = if (res.isSuccess) "Meta Delivered" else "Meta Failed: ${res.exceptionOrNull()?.message?.take(30)}"
            }
            val waLog = WhatsAppMessageLog(
                recipientPhone = phone,
                recipientName = patientName,
                templateName = template,
                messageContent = message,
                sentTime = now,
                status = statusText
            )
            database.whatsAppDao().insertLog(WhatsAppLogEntity.fromDomain(waLog, tenant.id))
        }
    }

    // ---- Inventory & Disease Catalogue ----

    suspend fun updateMedicineStock(medicineId: String, quantityChange: Int) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        val inventoryList = database.inventoryDao().getInventoryByTenant(tenant.id).first()
        val item = inventoryList.find { it.id == medicineId } ?: return@withContext
        val newQty = (item.stockQuantity + quantityChange).coerceAtLeast(0)
        database.inventoryDao().updateStockQuantity(tenant.id, medicineId, newQty)
        firestoreSync?.syncMedicine(tenant, item.toDomain().copy(stockQuantity = newQty))
        logAudit("UPDATE_INVENTORY", "Updated stock for ${item.name} by $quantityChange units. New total: $newQty")
    }

    suspend fun addMedicine(medicine: InventoryMedicine) = withContext(Dispatchers.IO) {
        val tenant = _currentTenant.value
        database.inventoryDao().insertMedicine(InventoryMedicineEntity.fromDomain(medicine, tenant.id))
        firestoreSync?.syncMedicine(tenant, medicine)
        logAudit("ADD_MEDICINE", "Added new inventory medicine: ${medicine.name}")
    }

    suspend fun addDisease(disease: DiseaseTerminology) = withContext(Dispatchers.IO) {
        val tenantId = _currentTenant.value.id
        database.diseaseDao().insertDisease(DiseaseEntity.fromDomain(disease, tenantId))
        logAudit("ADD_DISEASE", "Added disease ${disease.nameEn} (${disease.icd10Code}) to catalogue")
    }

    fun logAudit(action: String, details: String) {
        coroutineScope.launch(Dispatchers.IO) {
            val tenant = _currentTenant.value
            val now = SimpleDateFormat("dd/MM/yyyy hh:mm:ss a", Locale.getDefault()).format(Date())
            val user = _currentUser.value
            val event = AuditLogEvent(
                timestamp = now,
                userName = user.name,
                userRole = user.role.name,
                action = action,
                details = details
            )
            database.auditLogDao().insertLog(AuditLogEntity.fromDomain(event, tenant.id))
            firestoreSync?.syncAuditLog(tenant, event)
        }
    }
}
