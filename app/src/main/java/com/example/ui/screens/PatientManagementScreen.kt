package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.*
import com.example.ui.components.AllergyAlertBanner
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicNavScreen
import com.example.ui.viewmodel.ClinicViewModel
import com.example.util.ClinicPrintService
import com.example.util.WhatsAppAdapter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientManagementScreen(viewModel: ClinicViewModel) {
    val allPatients by viewModel.patients.collectAsState()
    val patients by viewModel.visiblePatients.collectAsState()
    val selectedPatient by viewModel.selectedPatient.collectAsState()
    val prescriptions by viewModel.visiblePrescriptions.collectAsState()
    val appointments by viewModel.visibleAppointments.collectAsState()
    val invoices by viewModel.visibleInvoices.collectAsState()
    val labReports by viewModel.visibleLabReports.collectAsState()
    val followUpTasks by viewModel.followUpTasks.collectAsState()
    val clinicDoctors by viewModel.clinicDoctors.collectAsState()
    val currentUser by viewModel.repository.currentUser.collectAsState()
    val selectedDoctorFilterId by viewModel.selectedDoctorFilterId.collectAsState()
    val tenant by viewModel.repository.currentTenant.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val context = LocalContext.current

    val isDoctorScoped = currentUser.role == UserRole.DOCTOR
    var searchQuery by remember { mutableStateOf("") }
    var showRegisterDialog by remember { mutableStateOf(false) }
    var deskPatient by remember { mutableStateOf<Patient?>(null) }

    val filteredPatients = patients.filter { pat ->
        searchQuery.isEmpty() ||
            pat.name.contains(searchQuery, ignoreCase = true) ||
            pat.uhid.contains(searchQuery, ignoreCase = true) ||
            pat.phone.contains(searchQuery)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == "hi") "रोगी 360° डेस्क एवं यूएचआईडी" else "Patient 360° Desk & UHID Registry",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "Clinic Total: ${allPatients.size} | Showing: ${filteredPatients.size}" +
                            if (isDoctorScoped) " (${currentUser.name.split(",").first()} only)" else "",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MedicalTeal
                    )
                }

                Button(
                    onClick = { showRegisterDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("new_patient_button")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Patient", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (!isDoctorScoped && clinicDoctors.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedDoctorFilterId == null,
                            onClick = { viewModel.setDoctorFilter(null) },
                            label = { Text("All Clinic (${allPatients.size})", fontSize = 11.sp) }
                        )
                    }
                    items(clinicDoctors) { doc ->
                        FilterChip(
                            selected = selectedDoctorFilterId == doc.id,
                            onClick = { viewModel.setDoctorFilter(doc.id) },
                            label = { Text(doc.name.split(",").first(), fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by Patient Name, UHID-2026-..., or Mobile...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MedicalTeal) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("patient_search_input"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MedicalTeal,
                    unfocusedContainerColor = MedicalSurface,
                    focusedContainerColor = MedicalSurface
                ),
                singleLine = true
            )

            if (selectedPatient != null) {
                val active = selectedPatient!!
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MedicalTealContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MedicalTeal.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_patient_next_step_bar")
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (language == "hi") {
                                "चयनित मरीज: ${active.name} (${active.uhid}) — आगे क्या करें:"
                            } else {
                                "Selected: ${active.name} (${active.uhid}) — Next Step:"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.navigateTo(ClinicNavScreen.APPOINTMENTS_QUEUE) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("patient_next_to_queue_button")
                            ) {
                                Text("2. Give Token →", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.navigateTo(ClinicNavScreen.CONSULTATION) },
                                colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("patient_next_to_consult_button")
                            ) {
                                Text("3. Consult →", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredPatients.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAddAlt1,
                            contentDescription = null,
                            tint = MedicalTeal,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (patients.isEmpty()) {
                                if (isDoctorScoped && allPatients.isNotEmpty()) {
                                    "Clinic has ${allPatients.size} total patient(s), none assigned to ${currentUser.name} yet."
                                } else {
                                    "No Patients in ${tenant.name} Yet"
                                }
                            } else "No Matching Patients Found",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (patients.isEmpty()) {
                                "Register a patient directly with mobile & UHID, or accept WhatsApp bookings from patients."
                            } else {
                                "Try clearing your search filter or register this caller as a new patient."
                            },
                            fontSize = 12.sp,
                            color = MedicalOnSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showRegisterDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                            ) {
                                Text("Register Patient", fontSize = 12.sp)
                            }
                            if (allPatients.isEmpty()) {
                                OutlinedButton(onClick = { viewModel.navigateTo(ClinicNavScreen.SETTINGS) }) {
                                    Text("Clinic Setup", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredPatients) { pat ->
                        val isSelected = selectedPatient?.id == pat.id
                        val pendingDue = invoices.filter { it.patientId == pat.id && !it.isPaid }.sumOf { it.balanceDue }
                        val rxCount = prescriptions.count { it.patientId == pat.id }
                        PatientCard(
                            patient = pat,
                            isSelected = isSelected,
                            rxCount = rxCount,
                            pendingDue = pendingDue,
                            onOpenDesk = {
                                viewModel.selectPatient(pat)
                                deskPatient = pat
                            },
                            onStartConsultation = {
                                viewModel.selectPatient(pat)
                                viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
                            }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showRegisterDialog = true },
            containerColor = NavyPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("register_patient_fab")
        ) {
            Icon(imageVector = Icons.Default.PersonAdd, contentDescription = "Register Patient")
        }
    }

    if (showRegisterDialog) {
        RegisterPatientDialog(
            defaultCity = tenant.city,
            doctors = clinicDoctors,
            currentUser = currentUser,
            onDismiss = { showRegisterDialog = false },
            onRegister = { name, age, gender, phone, email, address, bg, allergies, conditions, emName, emPhone, docId, docName ->
                viewModel.registerNewPatient(
                    name = name,
                    age = age,
                    gender = gender,
                    phone = phone,
                    email = email,
                    address = address,
                    bloodGroup = bg,
                    allergies = allergies,
                    chronicConditions = conditions,
                    emergencyName = emName,
                    emergencyPhone = emPhone,
                    primaryDoctorId = docId,
                    primaryDoctorName = docName
                )
                showRegisterDialog = false
            }
        )
    }

    if (deskPatient != null) {
        val activePat = deskPatient!!
        Patient360DeskSheet(
            patient = activePat,
            tenant = tenant,
            prescriptions = prescriptions.filter { it.patientId == activePat.id },
            appointments = appointments.filter { it.patientId == activePat.id },
            invoices = invoices.filter { it.patientId == activePat.id },
            labReports = labReports.filter { it.patientId == activePat.id },
            followUpTasks = followUpTasks.filter { it.patientId == activePat.id },
            context = context,
            onDismiss = { deskPatient = null },
            onOpenEmr = {
                viewModel.selectPatient(activePat)
                deskPatient = null
                viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
            },
            onOpenBilling = {
                viewModel.selectPatient(activePat)
                deskPatient = null
                viewModel.navigateTo(ClinicNavScreen.BILLING)
            },
            onAddLabReport = { title, cat, lab, findings, url ->
                viewModel.addLabReport(activePat, title, cat, lab, findings, url)
            },
            onUserMessage = { msg -> viewModel.setUserMessage(msg) }
        )
    }
}

@Composable
fun PatientCard(
    patient: Patient,
    isSelected: Boolean,
    rxCount: Int,
    pendingDue: Double,
    onOpenDesk: () -> Unit,
    onStartConsultation: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onOpenDesk() }
            .testTag("patient_card_${patient.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) NavyPrimaryContainer.copy(alpha = 0.5f) else MedicalSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, NavyPrimary) else null
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(NavyPrimary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = patient.name.take(2).uppercase(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = patient.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedicalOnSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = MedicalSurfaceVariant,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = patient.bloodGroup,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ClinicalRed,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${patient.uhid} • ${patient.age} Y / ${patient.gender} • ${patient.phone}",
                            fontSize = 12.sp,
                            color = MedicalOnSurfaceVariant
                        )
                        if (patient.primaryDoctorName.isNotBlank()) {
                            Text(
                                text = "Assigned: ${patient.primaryDoctorName}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyPrimary
                            )
                        }
                        Text(
                            text = "Rx: $rxCount • Due: ₹${pendingDue.toInt()} • Tap for 360° Records",
                            fontSize = 10.5.sp,
                            color = if (pendingDue > 0) ClinicalRed else MedicalTeal,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Button(
                        onClick = onStartConsultation,
                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("EMR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenDesk,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("patient_desk_button_${patient.id}")
                    ) {
                        Text("360° Desk", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (patient.allergies.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                AllergyAlertBanner(allergies = patient.allergies)
            }

            if (patient.chronicConditions.isNotEmpty() || patient.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    patient.chronicConditions.take(2).forEach { cond ->
                        Surface(
                            color = ClinicalAmberContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = cond,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = ClinicalAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    patient.tags.take(2).forEach { tag ->
                        Surface(
                            color = NavyPrimaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = tag,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = NavyPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Patient360DeskSheet(
    patient: Patient,
    tenant: ClinicTenant,
    prescriptions: List<Prescription>,
    appointments: List<Appointment>,
    invoices: List<Invoice>,
    labReports: List<LabReport>,
    followUpTasks: List<FollowUpTask>,
    context: Context,
    onDismiss: () -> Unit,
    onOpenEmr: () -> Unit,
    onOpenBilling: () -> Unit,
    onAddLabReport: (String, String, String, String, String) -> Unit,
    onUserMessage: (String) -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = Rx, 1 = Visits, 2 = Bills, 3 = Reports
    var showAddReportForm by remember { mutableStateOf(false) }
    var repTitle by remember { mutableStateOf("") }
    var repCat by remember { mutableStateOf("Pathology / Lab") }
    var repLab by remember { mutableStateOf("") }
    var repFindings by remember { mutableStateOf("") }
    var repUrl by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MedicalSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            // Patient Identity Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = patient.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "${patient.uhid} • ${patient.age}Y / ${patient.gender} • Blood: ${patient.bloodGroup}",
                        fontSize = 11.5.sp,
                        color = MedicalOnSurfaceVariant
                    )
                    Text(
                        text = "Phone: ${patient.phone}" +
                            if (patient.primaryDoctorName.isNotBlank()) " • Dr: ${patient.primaryDoctorName}" else "",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MedicalTeal
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close patient desk")
                }
            }

            if (patient.allergies.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                AllergyAlertBanner(allergies = patient.allergies)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1-Tap Staff Actions for Patient Requests (Call / WhatsApp / Open EMR)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${patient.phone}"))
                        dialIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            context.startActivity(dialIntent)
                        } catch (e: Exception) {
                            onUserMessage("Patient phone: ${patient.phone}")
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("desk_call_patient_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val latestRx = prescriptions.firstOrNull()
                        val latestRep = labReports.firstOrNull()
                        val msg = when {
                            latestRep != null -> WhatsAppAdapter.formatLabReportMessage(latestRep, tenant)
                            latestRx != null -> WhatsAppAdapter.formatPrescriptionMessage(latestRx, tenant)
                            else -> "Namaste ${patient.name} ji, this is ${tenant.name} (${tenant.phone}). Please let us know how we can help you with your appointment, prescription, reports or bills."
                        }
                        try {
                            context.startActivity(WhatsAppAdapter.createClickToChatIntent(patient.phone, msg))
                        } catch (e: Exception) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("WhatsApp Patient Message", msg))
                            onUserMessage("WhatsApp message copied to clipboard for ${patient.name}.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                    modifier = Modifier.weight(1.2f).testTag("desk_whatsapp_patient_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onOpenEmr,
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier.weight(1f).testTag("desk_open_emr_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("EMR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            TabRow(selectedTabIndex = activeTab, containerColor = MedicalSurfaceVariant) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Rx (${prescriptions.size})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Visits (${appointments.size})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Bills (${invoices.size})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("Reports (${labReports.size})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    0 -> {
                        if (prescriptions.isEmpty()) {
                            item {
                                Text(
                                    text = "No prescriptions issued yet for ${patient.name}. Tap EMR above to start a consultation.",
                                    fontSize = 12.sp,
                                    color = MedicalOnSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            items(prescriptions) { rx ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(rx.rxNumber, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                            Text(rx.date, fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                                        }
                                        Text(rx.diagnosis, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${rx.doctorName} • ${rx.items.size} medicines",
                                            fontSize = 11.sp,
                                            color = MedicalOnSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = { ClinicPrintService.sharePrescriptionPdf(context, rx, tenant) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Share PDF", fontSize = 10.5.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { ClinicPrintService.printPrescription(context, rx, tenant) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Print", fontSize = 10.5.sp)
                                            }
                                            Button(
                                                onClick = {
                                                    val msg = WhatsAppAdapter.formatPrescriptionMessage(rx, tenant)
                                                    try {
                                                        context.startActivity(WhatsAppAdapter.createClickToChatIntent(patient.phone, msg))
                                                    } catch (e: Exception) {
                                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("Rx Summary", msg))
                                                        onUserMessage("Copied Rx summary for ${patient.name}.")
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text("Send Rx", fontSize = 10.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (appointments.isEmpty() && followUpTasks.isEmpty()) {
                            item {
                                Text(
                                    text = "No visits or follow-up recalls recorded yet.",
                                    fontSize = 12.sp,
                                    color = MedicalOnSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            items(appointments) { apt ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${apt.tokenNumber} • ${apt.date} ${apt.timeSlot}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                            Text(apt.status.label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MedicalTeal)
                                        }
                                        Text("${apt.doctorName} (${apt.specialty})", fontSize = 11.sp)
                                        if (apt.notes.isNotBlank()) {
                                            Text("Notes: ${apt.notes}", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            items(followUpTasks) { task ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = ClinicalAmberContainer),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Follow-up Recall • Due ${task.dueDate}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                        Text(task.recallReason, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        if (invoices.isEmpty()) {
                            item {
                                Text(
                                    text = "No invoices generated yet for ${patient.name}.",
                                    fontSize = 12.sp,
                                    color = MedicalOnSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            items(invoices) { inv ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(inv.invoiceNumber, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                            Text(
                                                text = if (inv.isPaid) "PAID ₹${inv.amountPaid.toInt()}" else "DUE ₹${inv.balanceDue.toInt()}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (inv.isPaid) EmeraldHealth else ClinicalRed
                                            )
                                        }
                                        Text("${inv.items.size} items • Net Total: ₹${inv.netTotal.toInt()}", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    val msg = WhatsAppAdapter.formatInvoiceMessage(inv, tenant)
                                                    try {
                                                        context.startActivity(WhatsAppAdapter.createClickToChatIntent(patient.phone, msg))
                                                    } catch (e: Exception) {
                                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("Bill Summary", msg))
                                                        onUserMessage("Copied bill summary for ${patient.name}.")
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text("WhatsApp Bill", fontSize = 10.5.sp)
                                            }
                                            Button(
                                                onClick = onOpenBilling,
                                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text("Manage / Collect", fontSize = 10.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Diagnostic & Lab Reports",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                FilledTonalButton(
                                    onClick = { showAddReportForm = !showAddReportForm },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(if (showAddReportForm) "Cancel" else "+ Add Report", fontSize = 10.5.sp)
                                }
                            }
                        }
                        if (showAddReportForm) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MedicalTealContainer.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = repTitle,
                                            onValueChange = { repTitle = it },
                                            label = { Text("Report Title (e.g. CBC + HbA1c)", fontSize = 11.sp) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedTextField(
                                                value = repCat,
                                                onValueChange = { repCat = it },
                                                label = { Text("Category", fontSize = 11.sp) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = repLab,
                                                onValueChange = { repLab = it },
                                                label = { Text("Lab Name", fontSize = 11.sp) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = repFindings,
                                            onValueChange = { repFindings = it },
                                            label = { Text("Key Findings / Summary *", fontSize = 11.sp) },
                                            minLines = 2,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = repUrl,
                                            onValueChange = { repUrl = it },
                                            label = { Text("Report Link (Optional)", fontSize = 11.sp) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = {
                                                if (repTitle.isNotBlank() && repFindings.isNotBlank()) {
                                                    onAddLabReport(repTitle, repCat, repLab, repFindings, repUrl)
                                                    repTitle = ""
                                                    repFindings = ""
                                                    repUrl = ""
                                                    showAddReportForm = false
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Save Diagnostic Report", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        if (labReports.isEmpty()) {
                            item {
                                Text(
                                    text = "No lab reports recorded yet. Add one above — patients requesting REPORT on WhatsApp receive their latest report & Rx automatically.",
                                    fontSize = 11.5.sp,
                                    color = MedicalOnSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            items(labReports) { rep ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(rep.reportTitle, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                            Text(rep.reportDate, fontSize = 10.5.sp, color = MedicalOnSurfaceVariant)
                                        }
                                        Text("${rep.category} • ${rep.labName}", fontSize = 10.5.sp, color = MedicalTeal)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(rep.summaryFindings, fontSize = 11.sp, color = MedicalOnSurface)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = {
                                                val msg = WhatsAppAdapter.formatLabReportMessage(rep, tenant)
                                                try {
                                                    context.startActivity(WhatsAppAdapter.createClickToChatIntent(patient.phone, msg))
                                                } catch (e: Exception) {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("Report Summary", msg))
                                                    onUserMessage("Copied report summary for ${patient.name}.")
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text("WhatsApp Report", fontSize = 10.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterPatientDialog(
    defaultCity: String,
    doctors: List<ClinicUser> = emptyList(),
    currentUser: ClinicUser? = null,
    onDismiss: () -> Unit,
    onRegister: (String, Int, String, String, String, String, String, List<String>, List<String>, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var ageStr by remember { mutableStateOf("30") }
    var gender by remember { mutableStateOf("Male") }
    var phone by remember { mutableStateOf("+91 ") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf(defaultCity) }
    var bloodGroup by remember { mutableStateOf("B+") }
    var allergiesStr by remember { mutableStateOf("") }
    var conditionsStr by remember { mutableStateOf("") }
    var emergencyName by remember { mutableStateOf("") }
    var emergencyPhone by remember { mutableStateOf("") }
    var assignedDoctor by remember(doctors, currentUser?.id) {
        mutableStateOf(
            if (currentUser?.role == UserRole.DOCTOR) currentUser else doctors.firstOrNull()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Register New Patient (UHID)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = ageStr,
                            onValueChange = { ageStr = it },
                            label = { Text("Age *") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = gender,
                            onValueChange = { gender = it },
                            label = { Text("Gender") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = bloodGroup,
                            onValueChange = { bloodGroup = it },
                            label = { Text("Blood") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Phone Number *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                if (doctors.isNotEmpty()) {
                    item {
                        Text(
                            text = "Assign Consulting Doctor (Multi-Doctor Scoping):",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(doctors) { doc ->
                                FilterChip(
                                    selected = assignedDoctor?.id == doc.id,
                                    onClick = { assignedDoctor = doc },
                                    label = { Text(doc.name.split(",").first(), fontSize = 10.5.sp) }
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = allergiesStr,
                        onValueChange = { allergiesStr = it },
                        label = { Text("Known Drug Allergies (e.g. Penicillin, Sulfa)") },
                        placeholder = { Text("Comma separated") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = conditionsStr,
                        onValueChange = { conditionsStr = it },
                        label = { Text("Chronic Conditions (e.g. Diabetes, Hypertension)") },
                        placeholder = { Text("Comma separated") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address / City") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val age = ageStr.toIntOrNull() ?: 30
                        val allergies = allergiesStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        val conditions = conditionsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        onRegister(
                            name,
                            age,
                            gender,
                            phone,
                            email,
                            address,
                            bloodGroup,
                            allergies,
                            conditions,
                            emergencyName,
                            emergencyPhone,
                            assignedDoctor?.id.orEmpty(),
                            assignedDoctor?.name.orEmpty()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.testTag("submit_patient_registration_button")
            ) {
                Text("Register & Generate UHID")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
