package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ClinicalAIEngine
import com.example.ai.ClinicalAiSuggestion
import com.example.data.models.*
import com.example.data.repository.ClinicRepository
import com.example.data.repository.CloudSyncStatus
import com.example.util.WhatsAppBotResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

enum class ClinicNavScreen(val titleEn: String, val titleHi: String) {
    DASHBOARD("Dashboard", "डैशबोर्ड"),
    APPOINTMENTS_QUEUE("Appointments & Queue", "अपॉइंटमेंट्स और कतार"),
    PATIENTS("Patients & Records", "रोगी और रिकॉर्ड"),
    CONSULTATION("EMR Consultation & AI", "परामर्श और एआई"),
    DENTAL("Dental Odontogram", "दंत ओडोंटोग्राम"),
    PRESCRIPTION("Prescriptions (Rx)", "दवा पर्ची (Rx)"),
    BILLING("Billing & GST", "बिलिंग और जीएसटी"),
    DISEASE_LIBRARY("Disease Library (ICD-10)", "रोग पुस्तकालय"),
    INVENTORY("Pharmacy & Stock", "फार्मेसी और स्टॉक"),
    WHATSAPP("WhatsApp Communications", "व्हाट्सएप संदेश"),
    SETTINGS("Clinic Settings & Setup", "क्लिनिक सेटिंग्स")
}

data class EmrDraftState(
    val dictationText: String = "",
    val aiSuggestion: ClinicalAiSuggestion? = null,
    val diagnosis: String = "",
    val icd10: String = "",
    val chiefComplaints: String = "",
    val hpi: String = "",
    val examNotes: String = "",
    val investigations: List<String> = emptyList(),
    val advice: String = "",
    val prescriptionItems: List<PrescriptionItem> = emptyList(),
    val vitals: PatientVitals = PatientVitals(),
    val followUpDays: Int = 7,
    val status: ConsultationStatus = ConsultationStatus.DRAFT,
    val historyReuseMessage: String? = null
)

data class DoctorDashboardSummary(
    val doctor: ClinicUser,
    val patientCount: Int,
    val appointmentCount: Int,
    val waitingCount: Int,
    val inCabinCount: Int,
    val collectedAmount: Double
)

sealed class AsyncUiState {
    object Idle : AsyncUiState()
    object Loading : AsyncUiState()
    data class Success(val message: String) : AsyncUiState()
    data class Error(val errorMessage: String) : AsyncUiState()
}

class ClinicViewModel(
    application: Application,
    val repository: ClinicRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        repository = ClinicRepository(application.applicationContext)
    )

    private val _currentScreen = MutableStateFlow(ClinicNavScreen.DASHBOARD)
    val currentScreen: StateFlow<ClinicNavScreen> = _currentScreen.asStateFlow()

    private val _selectedPatient = MutableStateFlow<Patient?>(null)
    val selectedPatient: StateFlow<Patient?> = _selectedPatient.asStateFlow()

    private val _selectedAppointment = MutableStateFlow<Appointment?>(null)
    val selectedAppointment: StateFlow<Appointment?> = _selectedAppointment.asStateFlow()

    private val _selectedDoctorFilterId = MutableStateFlow<String?>(null)
    val selectedDoctorFilterId: StateFlow<String?> = _selectedDoctorFilterId.asStateFlow()

    // Consultation & Specialty Template State (Clean initial drafts - zero fake data)
    private val _selectedTemplate = MutableStateFlow(SpecialtyTemplates.allTemplates.first())
    val selectedTemplate: StateFlow<SpecialtyTemplate> = _selectedTemplate.asStateFlow()

    private val _dictationText = MutableStateFlow("")
    val dictationText: StateFlow<String> = _dictationText.asStateFlow()

    private val _isRecordingAudio = MutableStateFlow(false)
    val isRecordingAudio: StateFlow<Boolean> = _isRecordingAudio.asStateFlow()

    private val _aiSuggestion = MutableStateFlow<ClinicalAiSuggestion?>(null)
    val aiSuggestion: StateFlow<ClinicalAiSuggestion?> = _aiSuggestion.asStateFlow()

    private val _aiUiState = MutableStateFlow<AsyncUiState>(AsyncUiState.Idle)
    val aiUiState: StateFlow<AsyncUiState> = _aiUiState.asStateFlow()

    private val _consultationDiagnosis = MutableStateFlow("")
    val consultationDiagnosis: StateFlow<String> = _consultationDiagnosis.asStateFlow()

    private val _draftIcd10 = MutableStateFlow("")
    val draftIcd10: StateFlow<String> = _draftIcd10.asStateFlow()

    private val _draftChiefComplaints = MutableStateFlow("")
    val draftChiefComplaints: StateFlow<String> = _draftChiefComplaints.asStateFlow()

    private val _draftHpi = MutableStateFlow("")
    val draftHpi: StateFlow<String> = _draftHpi.asStateFlow()

    private val _draftExamNotes = MutableStateFlow("")
    val draftExamNotes: StateFlow<String> = _draftExamNotes.asStateFlow()

    private val _draftInvestigations = MutableStateFlow<List<String>>(emptyList())
    val draftInvestigations: StateFlow<List<String>> = _draftInvestigations.asStateFlow()

    private val _draftAdvice = MutableStateFlow("")
    val draftAdvice: StateFlow<String> = _draftAdvice.asStateFlow()

    private val _draftPrescriptionItems = MutableStateFlow<List<PrescriptionItem>>(emptyList())
    val draftPrescriptionItems: StateFlow<List<PrescriptionItem>> = _draftPrescriptionItems.asStateFlow()

    private val _draftVitals = MutableStateFlow(PatientVitals())
    val draftVitals: StateFlow<PatientVitals> = _draftVitals.asStateFlow()

    private val _draftFollowUpDays = MutableStateFlow(7)
    val draftFollowUpDays: StateFlow<Int> = _draftFollowUpDays.asStateFlow()

    private val _consultationVersion = MutableStateFlow(1)
    val consultationVersion: StateFlow<Int> = _consultationVersion.asStateFlow()

    private val _consultationStatus = MutableStateFlow(ConsultationStatus.DRAFT)
    val consultationStatus: StateFlow<ConsultationStatus> = _consultationStatus.asStateFlow()

    private val _versionHistory = MutableStateFlow<List<ConsultationVersionSnapshot>>(emptyList())
    val versionHistory: StateFlow<List<ConsultationVersionSnapshot>> = _versionHistory.asStateFlow()

    private val _historyReuseMessage = MutableStateFlow<String?>(null)
    val historyReuseMessage: StateFlow<String?> = _historyReuseMessage.asStateFlow()

    private val patientDraftStore = mutableMapOf<String, EmrDraftState>()

    // Async action state & User notification messages
    private val _asyncState = MutableStateFlow<AsyncUiState>(AsyncUiState.Idle)
    val asyncState: StateFlow<AsyncUiState> = _asyncState.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    private val _lastBotResult = MutableStateFlow<WhatsAppBotResult?>(null)
    val lastBotResult: StateFlow<WhatsAppBotResult?> = _lastBotResult.asStateFlow()

    // Reactive StateFlows from Room & Firestore Sync
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = repository.cloudSyncStatus
    val clinicWhatsAppToken: StateFlow<String> = repository.clinicWhatsAppToken

    val clinicDoctors: StateFlow<List<ClinicUser>> = repository.availableDoctors

    val patients: StateFlow<List<Patient>> = repository.patients.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val appointments: StateFlow<List<Appointment>> = repository.appointments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val prescriptions: StateFlow<List<Prescription>> = repository.prescriptions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val invoices: StateFlow<List<Invoice>> = repository.invoices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val paymentRecords: StateFlow<List<PaymentRecord>> = repository.paymentRecords.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val communicationJobs: StateFlow<List<CommunicationJob>> = repository.communicationJobs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val followUpTasks: StateFlow<List<FollowUpTask>> = repository.followUpTasks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val labReports: StateFlow<List<LabReport>> = repository.labReports.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val whatsappRequests: StateFlow<List<WhatsAppInboundRequest>> = repository.whatsappRequests.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val dentalRecords: StateFlow<Map<Int, DentalToothRecord>> = repository.dentalRecords.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val inventory: StateFlow<List<InventoryMedicine>> = repository.inventory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val diseases: StateFlow<List<DiseaseTerminology>> = repository.diseases.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val whatsappLogs: StateFlow<List<WhatsAppMessageLog>> = repository.whatsappLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val auditLogs: StateFlow<List<AuditLogEvent>> = repository.auditLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // ---- Multi-Doctor Privacy & Clinic-Wide Total Scoping ----

    private fun resolveActiveScopeDoctorId(user: ClinicUser, filterId: String?): String? {
        return if (user.role == UserRole.DOCTOR) user.id else filterId
    }

    val visiblePatients: StateFlow<List<Patient>> = combine(
        patients,
        appointments,
        repository.currentUser,
        _selectedDoctorFilterId
    ) { allPats, allApts, user, filterId ->
        val scopeDocId = resolveActiveScopeDoctorId(user, filterId)
        if (scopeDocId.isNullOrBlank()) {
            allPats
        } else {
            val bookedPatIds = allApts.filter { it.doctorId == scopeDocId }.map { it.patientId }.toSet()
            allPats.filter { pat ->
                pat.primaryDoctorId == scopeDocId || pat.id in bookedPatIds
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleAppointments: StateFlow<List<Appointment>> = combine(
        appointments,
        repository.currentUser,
        _selectedDoctorFilterId
    ) { allApts, user, filterId ->
        val scopeDocId = resolveActiveScopeDoctorId(user, filterId)
        if (scopeDocId.isNullOrBlank()) allApts else allApts.filter { it.doctorId == scopeDocId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visiblePrescriptions: StateFlow<List<Prescription>> = combine(
        prescriptions,
        repository.currentUser,
        _selectedDoctorFilterId
    ) { allRx, user, filterId ->
        val scopeDocId = resolveActiveScopeDoctorId(user, filterId)
        if (scopeDocId.isNullOrBlank()) allRx else allRx.filter { it.doctorId == scopeDocId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleLabReports: StateFlow<List<LabReport>> = combine(
        labReports,
        visiblePatients,
        repository.currentUser,
        _selectedDoctorFilterId
    ) { allReps, visPats, user, filterId ->
        val scopeDocId = resolveActiveScopeDoctorId(user, filterId)
        if (scopeDocId.isNullOrBlank()) {
            allReps
        } else {
            val visPatIds = visPats.map { it.id }.toSet()
            allReps.filter { it.doctorId == scopeDocId || it.patientId in visPatIds }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val visibleInvoices: StateFlow<List<Invoice>> = combine(
        invoices,
        visiblePatients,
        repository.currentUser,
        _selectedDoctorFilterId
    ) { allInv, visPats, user, filterId ->
        val scopeDocId = resolveActiveScopeDoctorId(user, filterId)
        if (scopeDocId.isNullOrBlank()) {
            allInv
        } else {
            val visPatIds = visPats.map { it.id }.toSet()
            allInv.filter { it.doctorId == scopeDocId || it.patientId in visPatIds }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val canToggleDoctorView: StateFlow<Boolean> = repository.currentUser
        .map { it.role != UserRole.DOCTOR }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val activeFilteredDoctor: StateFlow<ClinicUser?> = combine(
        clinicDoctors,
        repository.currentUser,
        _selectedDoctorFilterId
    ) { docs, user, filterId ->
        val scopeDocId = resolveActiveScopeDoctorId(user, filterId)
        if (scopeDocId.isNullOrBlank()) null else docs.find { it.id == scopeDocId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val doctorSummaries: StateFlow<List<DoctorDashboardSummary>> = combine(
        clinicDoctors,
        patients,
        appointments,
        invoices
    ) { docs, allPats, allApts, allInv ->
        docs.map { doc ->
            val bookedPatIds = allApts.filter { it.doctorId == doc.id }.map { it.patientId }.toSet()
            val docPats = allPats.filter { it.primaryDoctorId == doc.id || it.id in bookedPatIds }
            val docPatIds = docPats.map { it.id }.toSet()
            val docApts = allApts.filter { it.doctorId == doc.id }
            val waiting = docApts.count { it.status == AppointmentStatus.CHECKED_IN }
            val inCabin = docApts.count { it.status == AppointmentStatus.IN_CONSULTATION }
            val collected = allInv
                .filter { (it.doctorId == doc.id || it.patientId in docPatIds) && it.isPaid }
                .sumOf { it.amountPaid }
            DoctorDashboardSummary(
                doctor = doc,
                patientCount = docPats.size,
                appointmentCount = docApts.size,
                waitingCount = waiting,
                inCabinCount = inCabin,
                collectedAmount = collected
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Keep selected patient synchronized with visible (doctor-scoped) patients
        viewModelScope.launch {
            visiblePatients.collectLatest { list ->
                val current = _selectedPatient.value
                if (list.isEmpty()) {
                    _selectedPatient.value = null
                } else if (current == null || list.none { it.id == current.id }) {
                    val first = list.first()
                    _selectedPatient.value = first
                    repository.setDentalPatientId(first.id)
                    loadDraftForPatient(first, _selectedAppointment.value)
                }
            }
        }
        viewModelScope.launch {
            repository.currentTenant.map { it.id }.distinctUntilChanged().collectLatest {
                _selectedDoctorFilterId.value = null
            }
        }
        viewModelScope.launch {
            repository.currentTenant.collectLatest { tenant ->
                val targetTpl = SpecialtyTemplates.getTemplateById(tenant.clinicProfile.defaultTemplateId)
                if (_selectedTemplate.value.id != targetTpl.id && _consultationStatus.value == ConsultationStatus.DRAFT) {
                    _selectedTemplate.value = targetTpl
                }
            }
        }
    }

    // ---- Cloud Auth Session Lifecycle ----

    fun attachAuthenticatedSession(uid: String, email: String, displayName: String) {
        viewModelScope.launch {
            repository.attachCloudSession(uid = uid, email = email, displayName = displayName)
        }
    }

    fun detachAuthenticatedSession() {
        viewModelScope.launch {
            repository.detachCloudSession()
        }
    }

    fun joinClinicWorkspace(clinicId: String) {
        viewModelScope.launch {
            _asyncState.value = AsyncUiState.Loading
            val res = repository.joinClinicWorkspace(clinicId)
            res.onSuccess { joined ->
                _asyncState.value = AsyncUiState.Success("Joined clinic workspace: ${joined.name}")
                _userMessage.value = "Connected to shared clinic workspace '${joined.name}'."
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to join clinic workspace"
                _asyncState.value = AsyncUiState.Error(msg)
                _userMessage.value = msg
            }
        }
    }

    fun addClinicMemberUid(colleagueUid: String) {
        viewModelScope.launch {
            _asyncState.value = AsyncUiState.Loading
            val res = repository.addClinicMemberUid(colleagueUid)
            res.onSuccess {
                _asyncState.value = AsyncUiState.Success("Colleague UID authorized")
                _userMessage.value = "Colleague authorized! Share your Clinic ID (${repository.currentTenant.value.id}) so they can join."
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to add colleague UID"
                _asyncState.value = AsyncUiState.Error(msg)
                _userMessage.value = msg
            }
        }
    }

    fun setDoctorFilter(doctorId: String?) {
        if (repository.currentUser.value.role == UserRole.DOCTOR) {
            _selectedDoctorFilterId.value = null
            return
        }
        _selectedDoctorFilterId.value = doctorId
    }

    private fun saveCurrentPatientDraft() {
        val currentId = _selectedPatient.value?.id ?: return
        patientDraftStore[currentId] = EmrDraftState(
            dictationText = _dictationText.value,
            aiSuggestion = _aiSuggestion.value,
            diagnosis = _consultationDiagnosis.value,
            icd10 = _draftIcd10.value,
            chiefComplaints = _draftChiefComplaints.value,
            hpi = _draftHpi.value,
            examNotes = _draftExamNotes.value,
            investigations = _draftInvestigations.value,
            advice = _draftAdvice.value,
            prescriptionItems = _draftPrescriptionItems.value,
            vitals = _draftVitals.value,
            followUpDays = _draftFollowUpDays.value,
            status = _consultationStatus.value,
            historyReuseMessage = _historyReuseMessage.value
        )
    }

    private fun loadDraftForPatient(patient: Patient, appointment: Appointment?) {
        val saved = patientDraftStore[patient.id]
        if (saved != null) {
            _dictationText.value = saved.dictationText
            _aiSuggestion.value = saved.aiSuggestion
            _consultationDiagnosis.value = saved.diagnosis
            _draftIcd10.value = saved.icd10
            _draftChiefComplaints.value = saved.chiefComplaints
            _draftHpi.value = saved.hpi
            _draftExamNotes.value = saved.examNotes
            _draftInvestigations.value = saved.investigations
            _draftAdvice.value = saved.advice
            _draftPrescriptionItems.value = saved.prescriptionItems
            _draftVitals.value = saved.vitals
            _draftFollowUpDays.value = saved.followUpDays
            _consultationStatus.value = saved.status
            _historyReuseMessage.value = saved.historyReuseMessage
        } else {
            val tpl = _selectedTemplate.value
            val matchingApt = appointment?.takeIf { it.patientId == patient.id }
                ?: appointments.value.find { it.patientId == patient.id }
            _dictationText.value = ""
            _aiSuggestion.value = null
            _aiUiState.value = AsyncUiState.Idle
            _consultationDiagnosis.value = matchingApt?.notes?.takeIf { it.isNotBlank() } ?: ""
            _draftIcd10.value = ""
            _draftChiefComplaints.value = matchingApt?.notes?.takeIf { it.isNotBlank() } ?: ""
            _draftHpi.value = if (patient.chronicConditions.isNotEmpty()) {
                "Known history: ${patient.chronicConditions.joinToString(", ")}."
            } else {
                ""
            }
            _draftExamNotes.value = ""
            _draftInvestigations.value = emptyList()
            _draftAdvice.value = tpl.defaultAdvice
            _draftPrescriptionItems.value = emptyList()
            _draftVitals.value = PatientVitals(weightKg = if (patient.age < 12) 20.0 else 65.0)
            _draftFollowUpDays.value = 7
            _consultationStatus.value = ConsultationStatus.DRAFT
            _historyReuseMessage.value = null
        }
    }

    fun navigateTo(screen: ClinicNavScreen) {
        _currentScreen.value = screen
    }

    fun selectPatient(patient: Patient) {
        if (_selectedPatient.value?.id == patient.id) return
        saveCurrentPatientDraft()
        _selectedPatient.value = patient
        repository.setDentalPatientId(patient.id)
        val apt = appointments.value.find { it.patientId == patient.id }
        _selectedAppointment.value = apt
        loadDraftForPatient(patient, apt)
    }

    fun selectAppointment(apt: Appointment) {
        _selectedAppointment.value = apt
        val pat = patients.value.find { it.id == apt.patientId }
        if (pat != null) {
            if (_selectedPatient.value?.id != pat.id) {
                saveCurrentPatientDraft()
            }
            _selectedPatient.value = pat
            repository.setDentalPatientId(pat.id)
            loadDraftForPatient(pat, apt)
        }
    }

    fun clearUserMessage() {
        _userMessage.value = null
        _asyncState.value = AsyncUiState.Idle
    }

    fun clearAiState() {
        _aiUiState.value = AsyncUiState.Idle
    }

    fun setUserMessage(msg: String) {
        _userMessage.value = msg
    }

    // ---- Doctor Directory CRUD ----

    fun addClinicDoctor(
        name: String,
        specialization: String,
        qualification: String,
        councilRegNo: String,
        fee: Double,
        cabinName: String,
        phone: String = ""
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val formattedName = if (name.trim().startsWith("Dr", ignoreCase = true)) name.trim() else "Dr. ${name.trim()}"
            val initials = formattedName.replace("Dr.", "").trim()
                .split(" ").filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.take(1).uppercase() }.ifBlank { "DR" }
            val newDoc = ClinicUser(
                id = "doc_${UUID.randomUUID().toString().take(8)}",
                name = formattedName,
                email = "",
                phone = phone.trim(),
                role = UserRole.DOCTOR,
                specialization = specialization.ifBlank { "General Medicine" },
                councilRegistrationNo = councilRegNo.ifBlank { "REG-PENDING" },
                qualification = qualification.ifBlank { "MBBS" },
                avatarInitials = initials,
                consultationFee = fee.coerceAtLeast(0.0),
                cabinName = cabinName.ifBlank { "Cabin 1" }
            )
            repository.addClinicDoctor(newDoc)
            _userMessage.value = "Added $formattedName to clinic doctor directory."
        }
    }

    fun deleteClinicDoctor(doctorId: String) {
        viewModelScope.launch {
            repository.deleteClinicDoctor(doctorId)
            _userMessage.value = "Doctor removed from directory."
        }
    }

    // ---- Appointment Booking Action ----

    fun createAppointment(
        patient: Patient,
        doctor: ClinicUser,
        date: String,
        timeSlot: String,
        category: String,
        notes: String
    ) {
        viewModelScope.launch {
            _asyncState.value = AsyncUiState.Loading
            val result = repository.bookAppointment(
                patientId = patient.id,
                patientName = patient.name,
                patientPhone = patient.phone,
                patientUhid = patient.uhid,
                doctorId = doctor.id,
                doctorName = doctor.name,
                specialty = doctor.specialization,
                date = date,
                timeSlot = timeSlot,
                category = category,
                notes = notes
            )

            result.onSuccess {
                _asyncState.value = AsyncUiState.Success("Appointment confirmed for ${patient.name}")
                _userMessage.value = "Appointment confirmed for ${patient.name} with ${doctor.name} at $timeSlot (Token ${it.tokenNumber})"
            }.onFailure { ex ->
                _asyncState.value = AsyncUiState.Error(ex.message ?: "Booking conflict")
                _userMessage.value = ex.message ?: "Booking failed due to slot conflict"
            }
        }
    }

    // ---- Patient Registration Action (with Doctor Assignment) ----

    fun registerNewPatient(
        name: String,
        age: Int,
        gender: String,
        phone: String,
        email: String,
        address: String,
        bloodGroup: String,
        allergies: List<String>,
        chronicConditions: List<String>,
        emergencyName: String,
        emergencyPhone: String,
        primaryDoctorId: String = "",
        primaryDoctorName: String = ""
    ) {
        viewModelScope.launch {
            _asyncState.value = AsyncUiState.Loading
            val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
            val count = patients.value.size + 1001
            val newUhid = "UHID-$year-$count"
            val activeUser = repository.currentUser.value
            val resolvedDocId = primaryDoctorId.ifBlank {
                if (activeUser.role == UserRole.DOCTOR) activeUser.id else ""
            }
            val resolvedDocName = primaryDoctorName.ifBlank {
                if (resolvedDocId == activeUser.id && activeUser.role == UserRole.DOCTOR) activeUser.name
                else clinicDoctors.value.find { it.id == resolvedDocId }?.name.orEmpty()
            }

            val newPatient = Patient(
                uhid = newUhid,
                name = name.trim(),
                age = age,
                gender = gender,
                phone = phone.trim(),
                email = email.trim(),
                address = address.trim(),
                bloodGroup = bloodGroup,
                allergies = allergies,
                chronicConditions = chronicConditions,
                emergencyContactName = emergencyName.trim(),
                emergencyContactPhone = emergencyPhone.trim(),
                primaryDoctorId = resolvedDocId,
                primaryDoctorName = resolvedDocName,
                registeredDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            )
            repository.addPatient(newPatient)
            saveCurrentPatientDraft()
            _selectedPatient.value = newPatient
            repository.setDentalPatientId(newPatient.id)
            loadDraftForPatient(newPatient, null)
            _asyncState.value = AsyncUiState.Success("Patient registered")
            _userMessage.value = "Patient registered successfully! UHID assigned: $newUhid"
        }
    }

    // ---- Lab / Diagnostic Reports ----

    fun addLabReport(
        patient: Patient,
        title: String,
        category: String,
        labName: String,
        findings: String,
        reportUrl: String = ""
    ) {
        if (title.isBlank() || findings.isBlank()) return
        viewModelScope.launch {
            val activeDoc = repository.currentUser.value
            val today = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val report = LabReport(
                patientId = patient.id,
                patientName = patient.name,
                patientPhone = patient.phone,
                doctorId = patient.primaryDoctorId.ifBlank { activeDoc.id },
                doctorName = patient.primaryDoctorName.ifBlank { activeDoc.name },
                reportTitle = title.trim(),
                category = category.ifBlank { "Pathology / Lab" },
                labName = labName.ifBlank { repository.currentTenant.value.name },
                summaryFindings = findings.trim(),
                reportDate = today,
                reportUrl = reportUrl.trim()
            )
            repository.addLabReport(report)
            _userMessage.value = "Saved diagnostic report '$title' for ${patient.name}."
        }
    }

    fun deleteLabReport(reportId: String) {
        viewModelScope.launch {
            repository.deleteLabReport(reportId)
            _userMessage.value = "Diagnostic report removed."
        }
    }

    // ---- WhatsApp Patient Self-Service Bot Desk ----

    fun processWhatsAppInboundCommand(
        phone: String,
        callerName: String,
        message: String,
        autoBook: Boolean = true
    ) {
        if (phone.isBlank() || message.isBlank()) {
            _userMessage.value = "Enter patient WhatsApp number and command (BOOK / REPORT / BILL)."
            return
        }
        viewModelScope.launch {
            _asyncState.value = AsyncUiState.Loading
            val res = repository.processIncomingWhatsAppRequest(
                patientPhone = phone,
                callerName = callerName,
                incomingMessage = message,
                autoBookIfRequested = autoBook
            )
            res.onSuccess { bot ->
                _lastBotResult.value = bot
                _asyncState.value = AsyncUiState.Success("Prepared ${bot.intent.label} reply")
                _userMessage.value = "Processed patient WhatsApp request (${bot.intent.label})."
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to process WhatsApp command"
                _asyncState.value = AsyncUiState.Error(msg)
                _userMessage.value = msg
            }
        }
    }

    // Queue Progression
    fun checkInPatient(appointmentId: String) {
        viewModelScope.launch {
            repository.updateAppointmentStatus(appointmentId, AppointmentStatus.CHECKED_IN)
            _userMessage.value = "Patient checked in to waiting queue. Token activated."
        }
    }

    fun startConsultation(appointmentId: String) {
        viewModelScope.launch {
            repository.updateAppointmentStatus(appointmentId, AppointmentStatus.IN_CONSULTATION)
            _userMessage.value = "Patient moved to Doctor's Cabin (In Consultation)."
        }
    }

    fun completeConsultation(appointmentId: String) {
        viewModelScope.launch {
            repository.updateAppointmentStatus(appointmentId, AppointmentStatus.COMPLETED)
            _userMessage.value = "Consultation completed. Auto-drafted bill sent to accounts."
        }
    }

    // ---- AI Voice & Cloud Gemini Clinical Assistant ----

    fun setRecordingAudio(active: Boolean) {
        _isRecordingAudio.value = active
    }

    fun toggleAudioRecording() {
        _isRecordingAudio.value = !_isRecordingAudio.value
    }

    fun updateDictationText(text: String) {
        _dictationText.value = text
    }

    /**
     * Live Gemini 3.8 Flash structured SOAP & Rx draft generation via Firebase AI Logic.
     * Shows honest error state on failure instead of silent fake substitution.
     */
    fun analyzeDictationWithAi(transcript: String) {
        if (transcript.isBlank()) {
            _aiUiState.value = AsyncUiState.Error("Speak or type clinical dictation notes first.")
            return
        }
        val patient = _selectedPatient.value
        val specialty = _selectedTemplate.value.specialty
        viewModelScope.launch {
            _aiUiState.value = AsyncUiState.Loading
            try {
                val res = ClinicalAIEngine.analyzeClinicalDictationWithGemini(
                    transcript = transcript,
                    patientKnownAllergies = patient?.allergies ?: emptyList(),
                    patientChronicConditions = patient?.chronicConditions ?: emptyList(),
                    clinicSpecialty = specialty
                )
                res.onSuccess { suggestion ->
                    applySuggestionToDraft(suggestion)
                    _aiUiState.value = AsyncUiState.Success("Gemini 3.8 Flash structured SOAP & Rx ready")
                    _userMessage.value = "Gemini AI structured clinical SOAP & draft Rx ready for doctor review."
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "Gemini AI failed. Check internet/App Check or use Offline Parser."
                    _aiUiState.value = AsyncUiState.Error(errMsg)
                    _userMessage.value = errMsg
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun applySampleDictation(sampleText: String) {
        _isRecordingAudio.value = false
        _dictationText.value = sampleText
        processDictation(sampleText)
    }

    /**
     * Offline / deterministic clinical note parser (works without internet).
     */
    fun processDictation(text: String) {
        if (text.isBlank()) return
        val patient = _selectedPatient.value
        val suggestion = ClinicalAIEngine.processClinicalDictation(
            transcript = text,
            patientKnownAllergies = patient?.allergies ?: emptyList(),
            patientChronicConditions = patient?.chronicConditions ?: emptyList()
        )
        applySuggestionToDraft(suggestion)
        _aiUiState.value = AsyncUiState.Success("Offline clinical parser structured SOAP draft")
    }

    private fun applySuggestionToDraft(suggestion: ClinicalAiSuggestion) {
        _aiSuggestion.value = suggestion
        _consultationDiagnosis.value = suggestion.assessmentDiagnosis
        _draftIcd10.value = suggestion.icd10Code
        _draftChiefComplaints.value = suggestion.subjective
        _draftExamNotes.value = suggestion.objective
        _draftAdvice.value = suggestion.followUpAdvice
        _draftInvestigations.value = suggestion.recommendedInvestigations
        _draftPrescriptionItems.value = suggestion.suggestedPrescription
        _consultationStatus.value = ConsultationStatus.UNDER_REVIEW
    }

    // Configurable Specialty Template Selection
    fun selectSpecialtyTemplate(template: SpecialtyTemplate) {
        _selectedTemplate.value = template
        _draftChiefComplaints.value = template.chiefComplaintsDefault
        _draftHpi.value = template.hpiDefault
        _draftExamNotes.value = template.examGuide
        _draftInvestigations.value = template.defaultInvestigations
        _draftAdvice.value = template.defaultAdvice
        _userMessage.value = "Switched to ${template.name} clinical template."
    }

    // Patient History Reuse
    fun reusePatientHistory() {
        val patient = _selectedPatient.value ?: return
        val allergiesCount = patient.allergies.size
        val chronicCount = patient.chronicConditions.size
        val ongoingMedsCount = patient.ongoingMedications.size

        val historyNotes = buildString {
            if (patient.chronicConditions.isNotEmpty()) {
                append("Past Medical History: ${patient.chronicConditions.joinToString(", ")}. ")
            }
            if (patient.ongoingMedications.isNotEmpty()) {
                append("Active Ongoing Medications: ${patient.ongoingMedications.joinToString(", ")}. ")
            }
            if (patient.allergies.isNotEmpty()) {
                append("KNOWN ALLERGIES: ${patient.allergies.joinToString(", ")}.")
            }
        }

        _draftHpi.value = if (_draftHpi.value.isNotEmpty()) {
            "${_draftHpi.value}\n\n[Reused Patient History]: $historyNotes"
        } else {
            "[Reused Patient History]: $historyNotes"
        }

        _historyReuseMessage.value = "Imported $chronicCount chronic conditions, $allergiesCount allergies, and $ongoingMedsCount active medications into current consultation."
        _userMessage.value = "Patient history successfully linked to active consultation draft!"
    }

    // Doctor Direct Edits for Consultation Record
    fun updateChiefComplaints(text: String) { _draftChiefComplaints.value = text }
    fun updateHpi(text: String) { _draftHpi.value = text }
    fun updateExamNotes(text: String) { _draftExamNotes.value = text }
    fun updateDiagnosis(diagnosis: String, icd10: String) {
        _consultationDiagnosis.value = diagnosis
        _draftIcd10.value = icd10
    }
    fun updateAdvice(text: String) { _draftAdvice.value = text }
    fun updateVitals(vitals: PatientVitals) { _draftVitals.value = vitals }
    fun updateFollowUpDays(days: Int) { _draftFollowUpDays.value = days.coerceAtLeast(0) }
    fun addInvestigation(inv: String) {
        val trimmed = inv.trim()
        if (trimmed.isNotEmpty() && !_draftInvestigations.value.contains(trimmed)) {
            _draftInvestigations.value = _draftInvestigations.value + trimmed
        }
    }
    fun removeInvestigation(inv: String) {
        _draftInvestigations.value = _draftInvestigations.value.filter { it != inv }
    }

    // Prescription Item Builder Actions
    fun addDraftPrescriptionItem(item: PrescriptionItem) {
        val currentList = _draftPrescriptionItems.value.toMutableList()
        currentList.add(item)
        _draftPrescriptionItems.value = currentList
    }

    fun removeDraftPrescriptionItem(itemId: String) {
        _draftPrescriptionItems.value = _draftPrescriptionItems.value.filter { it.id != itemId }
    }

    fun updateDraftPrescriptionItem(updatedItem: PrescriptionItem) {
        _draftPrescriptionItems.value = _draftPrescriptionItems.value.map {
            if (it.id == updatedItem.id) updatedItem else it
        }
    }

    fun checkItemAllergy(item: PrescriptionItem): String? {
        val patient = _selectedPatient.value ?: return null
        patient.allergies.forEach { allergy ->
            val allergyLower = allergy.lowercase()
            if (allergyLower.contains("penicillin") || allergyLower.contains("amoxicillin")) {
                if (item.medicineName.lowercase().contains("amoxicillin") ||
                    item.medicineName.lowercase().contains("augmentin") ||
                    item.genericName.lowercase().contains("amoxicillin")) {
                    return "CONTRAINDICATION: Patient allergic to '$allergy'! Augmentin/Amoxicillin unsafe."
                }
            }
            if ((allergyLower.contains("aspirin") || allergyLower.contains("nsaid")) &&
                (item.medicineName.lowercase().contains("aceclofenac") ||
                 item.medicineName.lowercase().contains("diclofenac") ||
                 item.medicineName.lowercase().contains("ibuprofen"))) {
                return "CONTRAINDICATION: Patient allergic to NSAIDs/Aspirin! Consider alternate pain relief."
            }
        }
        return null
    }

    // Explicit Clinician Review, Digital Sign-off & Finalization
    fun approveAndSignConsultation(attestationConfirmed: Boolean) {
        if (!attestationConfirmed) {
            _userMessage.value = "Mandatory: Doctor must confirm clinical attestation checkbox prior to sign-off."
            return
        }

        val patient = _selectedPatient.value ?: return
        val doctor = repository.currentUser.value

        viewModelScope.launch {
            try {
                val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
                val rxNumber = "RX-$year-${String.format("%04d", prescriptions.value.size + 1)}"
                val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                val today = dateFormatter.format(Date())
                val nowTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                val followUpDays = _draftFollowUpDays.value
                val computedFollowUpDate = if (followUpDays > 0) {
                    val cal = Calendar.getInstance()
                    cal.add(Calendar.DAY_OF_YEAR, followUpDays)
                    dateFormatter.format(cal.time)
                } else ""

                val v = _draftVitals.value
                val realVitalsSummary = "BP: ${v.bpSystolic}/${v.bpDiastolic} mmHg | Pulse: ${v.pulseRate} bpm | SpO2: ${v.spO2}% | Temp: ${v.temperatureFahrenheit}°F | Wt: ${v.weightKg}kg"
                val diagDisplay = if (_draftIcd10.value.isNotBlank()) {
                    "${_consultationDiagnosis.value} (${_draftIcd10.value})"
                } else {
                    _consultationDiagnosis.value.ifBlank { "Clinical Consultation" }
                }

                val currentVersion = _consultationVersion.value
                val newSnapshot = ConsultationVersionSnapshot(
                    version = currentVersion,
                    timestamp = "$today $nowTime",
                    doctorName = doctor.name,
                    doctorCouncilRegNo = doctor.councilRegistrationNo,
                    changeSummary = "Doctor approved diagnosis (${_draftIcd10.value.ifBlank { "Clinical" }}) and ${draftPrescriptionItems.value.size} prescription items."
                )

                _versionHistory.value = _versionHistory.value + newSnapshot
                _consultationStatus.value = ConsultationStatus.APPROVED_SIGNED

                val rx = Prescription(
                    rxNumber = rxNumber,
                    patientId = patient.id,
                    patientName = patient.name,
                    patientUhid = patient.uhid,
                    patientAgeGender = "${patient.age} Y / ${patient.gender}",
                    doctorId = doctor.id,
                    doctorName = doctor.name,
                    doctorQualifications = doctor.qualification,
                    doctorCouncilRegNo = doctor.councilRegistrationNo,
                    date = today,
                    diagnosis = diagDisplay,
                    vitalsSummary = realVitalsSummary,
                    items = _draftPrescriptionItems.value,
                    investigationsAdvised = _draftInvestigations.value,
                    generalAdvice = _draftAdvice.value,
                    followUpDate = computedFollowUpDate,
                    isFinalized = true,
                    signatureApproved = true,
                    signedAtTime = nowTime
                )

                repository.addPrescription(rx)
                if (computedFollowUpDate.isNotBlank()) {
                    repository.addFollowUpTask(
                        FollowUpTask(
                            patientId = patient.id,
                            patientName = patient.name,
                            patientPhone = patient.phone,
                            patientUhid = patient.uhid,
                            dueDate = computedFollowUpDate,
                            recallReason = "Follow-up review: ${diagDisplay}",
                            specialty = _selectedTemplate.value.specialty,
                            notes = _draftAdvice.value,
                            automatedReminderScheduled = true
                        )
                    )
                }
                _consultationVersion.value = currentVersion + 1
                saveCurrentPatientDraft()
                _userMessage.value = "Consultation finalized & signed by ${doctor.name} (Reg: ${doctor.councilRegistrationNo})! Official Rx $rxNumber generated."
                _currentScreen.value = ClinicNavScreen.PRESCRIPTION
            } catch (e: SecurityException) {
                _userMessage.value = e.message ?: "Authorization failed: only registered doctors can sign clinical records."
            } catch (e: IllegalStateException) {
                _userMessage.value = e.message ?: "Council registration missing in Doctor profile."
            }
        }
    }

    fun approveAiPrescription() {
        approveAndSignConsultation(attestationConfirmed = true)
    }

    // Import Disease from Terminology Library into Consultation
    fun importDiseaseToConsultation(disease: DiseaseTerminology) {
        _consultationDiagnosis.value = disease.nameEn
        _draftIcd10.value = disease.icd10Code
        _draftChiefComplaints.value = disease.commonSymptoms.joinToString(", ")
        _draftInvestigations.value = disease.recommendedInvestigations
        _draftAdvice.value = disease.generalAdvice
        _userMessage.value = "Imported ICD-10 ${disease.icd10Code} (${disease.nameEn}) into Consultation draft."
        _currentScreen.value = ClinicNavScreen.CONSULTATION
    }

    // Dental Odontogram to Consultation Integration
    fun addDentalFindingsToConsultation(toothNumber: Int, condition: String, plan: String) {
        val dentalNote = "Dental Charting: Tooth #$toothNumber diagnosed with $condition. Planned procedure: $plan."
        _draftExamNotes.value = "${_draftExamNotes.value}\n$dentalNote"
        _userMessage.value = "Added Tooth #$toothNumber findings to Consultation examination notes."
    }

    // Convert Dental Treatment Plan to Itemized Invoice
    fun convertDentalPlanToInvoice() {
        val patient = _selectedPatient.value ?: return
        val plannedTeeth = dentalRecords.value.values.filter { it.condition != ToothCondition.SOUND && it.estimatedCost > 0 }
        if (plannedTeeth.isEmpty()) {
            _userMessage.value = "No active dental treatment procedures found in odontogram to bill."
            return
        }

        viewModelScope.launch {
            val invoiceItems = plannedTeeth.map { tooth ->
                InvoiceItem(
                    description = "Dental Procedure - Tooth #${tooth.toothNumber}: ${tooth.procedurePlan.ifEmpty { tooth.condition.displayName }}",
                    quantity = 1,
                    unitPrice = tooth.estimatedCost,
                    gstRatePercent = 0.0
                )
            }
            val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
            val existingInvoices = invoices.value
            val newInvNumber = "INV-$year-${String.format("%04d", existingInvoices.size + 1)}"
            val today = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())

            val inv = Invoice(
                invoiceNumber = newInvNumber,
                patientId = patient.id,
                patientName = patient.name,
                patientUhid = patient.uhid,
                date = today,
                items = invoiceItems,
                discountAmount = 0.0,
                amountPaid = 0.0,
                paymentMode = PaymentMode.CASH,
                isPaid = false,
                doctorId = repository.currentUser.value.id
            )
            repository.addInvoice(inv)
            _userMessage.value = "Converted ${plannedTeeth.size} dental procedures to Invoice $newInvNumber (Total: ₹${inv.netTotal.toInt()})!"
            _currentScreen.value = ClinicNavScreen.BILLING
        }
    }

    fun proceedFromRxToBilling(rx: Prescription) {
        viewModelScope.launch {
            val today = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val existingUnpaid = invoices.value.find {
                it.patientId == rx.patientId && !it.isPaid && it.date == today
            }
            if (existingUnpaid != null) {
                _currentScreen.value = ClinicNavScreen.BILLING
                return@launch
            }
            val doctor = clinicDoctors.value.find { it.id == rx.doctorId }
            val fee = (doctor?.consultationFee ?: 0.0).takeIf { it > 0.0 }
                ?: repository.currentTenant.value.defaultConsultationFee.takeIf { it > 0.0 }
                ?: 500.0
            val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
            val newInvNumber = "INV-$year-${String.format("%04d", invoices.value.size + 1)}"
            val inv = Invoice(
                invoiceNumber = newInvNumber,
                patientId = rx.patientId,
                patientName = rx.patientName,
                patientUhid = rx.patientUhid,
                date = today,
                items = listOf(
                    InvoiceItem(
                        description = "OPD Consultation (${rx.doctorName.ifBlank { "Clinic" }})",
                        quantity = 1,
                        unitPrice = fee,
                        gstRatePercent = 0.0
                    )
                ),
                discountAmount = 0.0,
                amountPaid = 0.0,
                paymentMode = PaymentMode.CASH,
                isPaid = false,
                doctorId = rx.doctorId
            )
            repository.addInvoice(inv)
            _userMessage.value = "OPD Cash Bill $newInvNumber (₹${fee.toInt()}) ready for ${rx.patientName}."
            _currentScreen.value = ClinicNavScreen.BILLING
        }
    }

    fun draftCashBillForPatient(patient: Patient) {
        viewModelScope.launch {
            val today = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
            val existingUnpaid = invoices.value.find {
                it.patientId == patient.id && !it.isPaid && it.date == today
            }
            if (existingUnpaid != null) {
                _userMessage.value = "Pending bill ${existingUnpaid.invoiceNumber} is ready to collect."
                return@launch
            }
            val docId = patient.primaryDoctorId.ifBlank { repository.currentUser.value.id }
            val doctor = clinicDoctors.value.find { it.id == docId }
            val fee = (doctor?.consultationFee ?: 0.0).takeIf { it > 0.0 }
                ?: repository.currentTenant.value.defaultConsultationFee.takeIf { it > 0.0 }
                ?: 500.0
            val year = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())
            val newInvNumber = "INV-$year-${String.format("%04d", invoices.value.size + 1)}"
            val inv = Invoice(
                invoiceNumber = newInvNumber,
                patientId = patient.id,
                patientName = patient.name,
                patientUhid = patient.uhid,
                date = today,
                items = listOf(
                    InvoiceItem(
                        description = "OPD Consultation (${doctor?.name ?: "Clinic"})",
                        quantity = 1,
                        unitPrice = fee,
                        gstRatePercent = 0.0
                    )
                ),
                discountAmount = 0.0,
                amountPaid = 0.0,
                paymentMode = PaymentMode.CASH,
                isPaid = false,
                doctorId = docId
            )
            repository.addInvoice(inv)
            _userMessage.value = "Drafted Cash Bill $newInvNumber (₹${fee.toInt()}) for ${patient.name}."
        }
    }

    fun recordPayment(invoiceId: String, amount: Double, mode: PaymentMode, ref: String) {
        val idempotencyKey = "PAY-KEY-${System.currentTimeMillis()}-${(1000..9999).random()}"
        recordPaymentWithIdempotency(invoiceId, amount, mode, ref, idempotencyKey)
    }

    fun recordPaymentWithIdempotency(
        invoiceId: String,
        amount: Double,
        mode: PaymentMode,
        ref: String,
        idempotencyKey: String,
        notes: String = ""
    ) {
        viewModelScope.launch {
            _asyncState.value = AsyncUiState.Loading
            val res = repository.recordPaymentWithIdempotency(
                invoiceId = invoiceId,
                amount = amount,
                paymentMode = mode,
                refId = ref,
                idempotencyKey = idempotencyKey,
                notes = notes
            )
            res.onSuccess { rec ->
                _asyncState.value = AsyncUiState.Success("Receipt ${rec.receiptNumber} generated")
                _userMessage.value = "Payment of ₹${rec.amount.toInt()} recorded via ${rec.paymentMode.label}! Official Receipt: ${rec.receiptNumber}"
            }.onFailure { ex ->
                _asyncState.value = AsyncUiState.Error(ex.message ?: "Payment failure")
                _userMessage.value = ex.message ?: "Failed to process payment."
            }
        }
    }

    // Communication Queue & Background Retries
    fun retryFailedCommunicationJobs() {
        viewModelScope.launch {
            _asyncState.value = AsyncUiState.Loading
            val retriedCount = repository.retryFailedCommunicationJobs()
            _asyncState.value = AsyncUiState.Success("Retried $retriedCount messages")
            _userMessage.value = "Successfully retried and reprocessed $retriedCount failed communication jobs."
        }
    }

    fun processCommunicationJob(jobId: String, simulateNetworkFailure: Boolean = false) {
        viewModelScope.launch {
            val res = repository.processCommunicationJob(jobId, simulateNetworkFailure)
            res.onSuccess { job ->
                if (job.status == JobStatus.SENT) {
                    _userMessage.value = "Message successfully sent to ${job.recipientName} (${job.gatewayMode.label})."
                } else {
                    _userMessage.value = "Message dispatch failed: ${job.lastError} (Attempt ${job.retryCount}/${job.maxRetries})."
                }
            }
        }
    }

    fun queueCustomCommunicationJob(
        patient: Patient,
        messageType: MessageJobType,
        templateName: String,
        content: String,
        docUrl: String? = null
    ) {
        viewModelScope.launch {
            val idempotencyKey = "JOB-${messageType.name}-${patient.id}-${System.currentTimeMillis()}"
            val now = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date())
            val job = CommunicationJob(
                patientId = patient.id,
                recipientPhone = patient.phone,
                recipientName = patient.name,
                channel = CommunicationChannel.WHATSAPP_CLOUD_API,
                messageType = messageType,
                templateName = templateName,
                content = content,
                secureDocUrl = docUrl,
                idempotencyKey = idempotencyKey,
                status = JobStatus.QUEUED,
                createdAt = now,
                updatedAt = now,
                gatewayMode = com.example.util.WhatsAppAdapter.getGatewayMode()
            )
            val res = repository.enqueueCommunicationJob(job)
            res.onSuccess {
                _userMessage.value = "Queued message job for ${patient.name} in outbox queue."
            }
        }
    }

    // Follow-up recall scheduling
    fun scheduleFollowUpRecall(
        patient: Patient,
        dueDate: String,
        recallReason: String,
        specialty: String,
        notes: String = ""
    ) {
        viewModelScope.launch {
            val task = FollowUpTask(
                patientId = patient.id,
                patientName = patient.name,
                patientPhone = patient.phone,
                patientUhid = patient.uhid,
                dueDate = dueDate,
                recallReason = recallReason,
                specialty = specialty,
                notes = notes,
                automatedReminderScheduled = true
            )
            repository.addFollowUpTask(task)
            _userMessage.value = "Scheduled recall for ${patient.name} on $dueDate: $recallReason"
        }
    }

    fun updateFollowUpStatus(taskId: String, newStatus: FollowUpStatus) {
        viewModelScope.launch {
            repository.updateFollowUpStatus(taskId, newStatus)
            _userMessage.value = "Follow-up task updated to ${newStatus.label}."
        }
    }

    fun updateAppointmentStatus(appointmentId: String, status: AppointmentStatus) {
        viewModelScope.launch {
            repository.updateAppointmentStatus(appointmentId, status)
        }
    }

    fun deleteAppointment(appointmentId: String) {
        viewModelScope.launch {
            repository.deleteAppointment(appointmentId)
            _userMessage.value = "Appointment cancelled."
        }
    }

    fun updateToothCondition(
        toothNumber: Int,
        condition: ToothCondition,
        surfaces: List<String>,
        procedurePlan: String,
        estimatedCost: Double,
        notes: String
    ) {
        val patId = _selectedPatient.value?.id ?: repository.activeDentalPatientId.value
        viewModelScope.launch {
            repository.updateToothCondition(toothNumber, condition, surfaces, procedurePlan, estimatedCost, notes, patId)
        }
    }

    fun updateClinicConfiguration(updatedTenant: ClinicTenant) {
        viewModelScope.launch {
            repository.updateClinicSettings(updatedTenant)
            val tpl = SpecialtyTemplates.getTemplateById(updatedTenant.clinicProfile.defaultTemplateId)
            _selectedTemplate.value = tpl
            if ((_currentScreen.value == ClinicNavScreen.DENTAL && !updatedTenant.dentalModuleEnabled) ||
                (_currentScreen.value == ClinicNavScreen.INVENTORY && !updatedTenant.pharmacyModuleEnabled)
            ) {
                _currentScreen.value = ClinicNavScreen.DASHBOARD
            }
            _userMessage.value = "Saved settings for ${updatedTenant.name} (${updatedTenant.clinicProfile.label})"
        }
    }

    fun saveClinicWhatsAppIntegration(
        businessPhone: String,
        phoneNumberId: String,
        wabaId: String,
        accessToken: String,
        autoBotEnabled: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.saveClinicWhatsAppIntegration(
                businessPhone = businessPhone,
                phoneNumberId = phoneNumberId,
                wabaId = wabaId,
                accessToken = accessToken,
                autoBotEnabled = autoBotEnabled
            )
            _userMessage.value = res.fold(
                onSuccess = {
                    if (phoneNumberId.isNotBlank() && accessToken.isNotBlank()) {
                        "Connected this clinic's WhatsApp Business Cloud API!"
                    } else {
                        "Saved clinic WhatsApp number for wa.me & Self-Service booking."
                    }
                },
                onFailure = { err -> "Saved locally; cloud sync warning: ${err.localizedMessage}" }
            )
        }
    }

    fun loadDemoShowcaseData() {
        viewModelScope.launch {
            repository.seedDatabaseIfEmpty()
            _userMessage.value = "Optional demo dataset loaded into active workspace."
        }
    }

    fun wipeClinicOperationalData() {
        viewModelScope.launch {
            repository.wipeClinicOperationalData()
            patientDraftStore.clear()
            _selectedPatient.value = null
            _userMessage.value = "Cleared local clinic operational records."
        }
    }

    fun updateMedicineStock(medicineId: String, change: Int) {
        viewModelScope.launch {
            repository.updateMedicineStock(medicineId, change)
        }
    }

    fun deletePatient(patientId: String) {
        viewModelScope.launch {
            try {
                repository.deletePatient(patientId)
                _userMessage.value = "Patient record deleted."
            } catch (e: SecurityException) {
                _userMessage.value = e.message ?: "Authorization failed"
            }
        }
    }

    fun addNewMedicine(name: String, formula: String, mfg: String, batch: String, expiry: String, qty: Int, mrp: Double) {
        viewModelScope.launch {
            val med = InventoryMedicine(
                name = name,
                genericFormula = formula,
                manufacturer = mfg,
                batchNumber = batch,
                expiryDate = expiry,
                stockQuantity = qty,
                reorderLevel = 25,
                unitPrice = mrp
            )
            repository.addMedicine(med)
            _userMessage.value = "Added $name ($qty units) to pharmacy stock."
        }
    }

    fun addNewDisease(code: String, nameEn: String, nameHi: String, specialty: String, symptoms: List<String>, tests: List<String>, advice: String) {
        viewModelScope.launch {
            val dis = DiseaseTerminology(
                icd10Code = code,
                nameEn = nameEn,
                nameHi = nameHi,
                specialty = specialty,
                organSystem = specialty,
                commonSymptoms = symptoms,
                recommendedInvestigations = tests,
                generalAdvice = advice
            )
            repository.addDisease(dis)
            _userMessage.value = "Added ICD-10 $code ($nameEn) to disease catalogue."
        }
    }
}
