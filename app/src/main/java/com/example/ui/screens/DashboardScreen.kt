package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.Appointment
import com.example.data.models.AppointmentStatus
import com.example.data.models.ClinicUser
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicNavScreen
import com.example.ui.viewmodel.ClinicViewModel
import com.example.ui.viewmodel.DoctorDashboardSummary

@Composable
fun DashboardScreen(viewModel: ClinicViewModel) {
    val allAppointments by viewModel.appointments.collectAsState()
    val appointments by viewModel.visibleAppointments.collectAsState()
    val allPatients by viewModel.patients.collectAsState()
    val visiblePatients by viewModel.visiblePatients.collectAsState()
    val invoices by viewModel.visibleInvoices.collectAsState()
    val prescriptions by viewModel.visiblePrescriptions.collectAsState()
    val inventory by viewModel.inventory.collectAsState()
    val whatsappRequests by viewModel.whatsappRequests.collectAsState()
    val cloudSync by viewModel.cloudSyncStatus.collectAsState()
    val currentUser by viewModel.repository.currentUser.collectAsState()
    val tenant by viewModel.repository.currentTenant.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val canToggleDoctorView by viewModel.canToggleDoctorView.collectAsState()
    val selectedDoctorFilterId by viewModel.selectedDoctorFilterId.collectAsState()
    val activeFilteredDoctor by viewModel.activeFilteredDoctor.collectAsState()
    val doctorSummaries by viewModel.doctorSummaries.collectAsState()

    val isDoctorScoped = currentUser.role == com.example.data.models.UserRole.DOCTOR
    val isSingleDoctorActive = isDoctorScoped || activeFilteredDoctor != null
    val waitingCount = appointments.count { it.status == AppointmentStatus.CHECKED_IN }
    val inConsultationCount = appointments.count { it.status == AppointmentStatus.IN_CONSULTATION }
    val unpaidBillsCount = invoices.count { !it.isPaid && it.balanceDue > 0.0 }
    val unpaidAmount = invoices.filter { !it.isPaid }.sumOf { it.balanceDue }
    val todayCollection = invoices.filter { it.isPaid }.sumOf { it.amountPaid }
    val lowStockCount = inventory.count { it.isLowStock }

    // Find patient currently in cabin or next up
    val activeCabinApt = appointments.find { it.status == AppointmentStatus.IN_CONSULTATION }
        ?: appointments.find { it.status == AppointmentStatus.CHECKED_IN }
        ?: appointments.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // --- 1. Hero OPD Live Command Center ---
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    NavyPrimary,
                                    Color(0xFF1E293B),
                                    Color(0xFF0F3A5D)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        // Top Greeting Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == "hi") "नमस्ते, ${currentUser.name.split(",").first()}" else "Welcome, ${currentUser.name.split(",").first()}",
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${tenant.name} • ${tenant.clinicProfile.label}",
                                    fontSize = 12.sp,
                                    color = MedicalTealLight,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            // Cloud Sync & Live Pulse Chip
                            Surface(
                                color = if (cloudSync.isConnected) EmeraldHealth.copy(alpha = 0.2f) else ClinicalAmber.copy(alpha = 0.22f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (cloudSync.isConnected) EmeraldHealth else ClinicalAmber
                                ),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (cloudSync.isConnected) EmeraldHealth else ClinicalAmber)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (cloudSync.isConnected) "CLOUD SYNCED" else "OFFLINE CACHE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (cloudSync.isConnected) EmeraldHealth else ClinicalAmber
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        isDoctorScoped -> if (language == "hi") {
                                            "क्लिनिक कुल मरीज: ${allPatients.size} • आपके मरीज: ${visiblePatients.size}"
                                        } else {
                                            "Clinic Total: ${allPatients.size} Patients • Your Assigned: ${visiblePatients.size}"
                                        }
                                        activeFilteredDoctor != null -> if (language == "hi") {
                                            "डॉक्टर व्यू: ${activeFilteredDoctor!!.name.split(",").first()} (${visiblePatients.size}) • कुल क्लिनिक: ${allPatients.size}"
                                        } else {
                                            "Doctor View: ${activeFilteredDoctor!!.name.split(",").first()} (${visiblePatients.size}) • Clinic Total: ${allPatients.size}"
                                        }
                                        else -> if (language == "hi") {
                                            "समेकित क्लिनिक व्यू • ${doctorSummaries.size} डॉक्टर • कुल ${allPatients.size} मरीज"
                                        } else {
                                            "Consolidated Clinic View • ${doctorSummaries.size} Doctors • ${allPatients.size} Clinic Patients"
                                        }
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedicalTealLight,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (canToggleDoctorView && activeFilteredDoctor != null) {
                                    TextButton(
                                        onClick = { viewModel.setDoctorFilter(null) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(26.dp)
                                            .testTag("reset_consolidated_view_button")
                                    ) {
                                        Text(
                                            text = if (language == "hi") "सभी देखें" else "All Clinic",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (isDoctorScoped) Icons.Default.Visibility else Icons.Default.Domain,
                                        contentDescription = if (isDoctorScoped) "Doctor scoped view" else "Consolidated clinic view",
                                        tint = MedicalTealLight,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 4 Key Quick Status Chips (Adapts cleanly between Consolidated Clinic vs Individual Doctor View)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashboardMetricChip(
                                label = if (language == "hi") "प्रतीक्षारत" else "In Queue",
                                value = "$waitingCount",
                                icon = Icons.Default.HourglassTop,
                                accentColor = ClinicalAmber,
                                modifier = Modifier.weight(1f)
                            )
                            DashboardMetricChip(
                                label = if (language == "hi") "केबिन में" else "In Cabin",
                                value = "$inConsultationCount",
                                icon = Icons.Default.MeetingRoom,
                                accentColor = MedicalCyan,
                                modifier = Modifier.weight(1f)
                            )
                            DashboardMetricChip(
                                label = if (language == "hi") "संग्रह" else "Collected",
                                value = "₹${todayCollection.toInt()}",
                                icon = Icons.Default.CurrencyRupee,
                                accentColor = EmeraldHealth,
                                modifier = Modifier.weight(1f)
                            )
                            DashboardMetricChip(
                                label = if (isSingleDoctorActive) {
                                    if (language == "hi") "डॉ / कुल" else "Dr. / Clinic"
                                } else {
                                    if (language == "hi") "कुल मरीज" else "Clinic Total"
                                },
                                value = if (isSingleDoctorActive) "${visiblePatients.size} / ${allPatients.size}" else "${allPatients.size}",
                                icon = Icons.Default.People,
                                accentColor = MedicalTealLight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // --- 1B. Unified Clinic Administrator View Toggle & Consolidated Breakdown ---
        if (canToggleDoctorView) {
            item {
                AdminDashboardViewToggleCard(
                    doctorSummaries = doctorSummaries,
                    selectedDoctorFilterId = selectedDoctorFilterId,
                    totalClinicPatients = allPatients.size,
                    language = language,
                    onSelectConsolidated = { viewModel.setDoctorFilter(null) },
                    onSelectDoctor = { docId -> viewModel.setDoctorFilter(docId) },
                    onOpenSettings = { viewModel.navigateTo(ClinicNavScreen.SETTINGS) }
                )
            }

            item {
                AnimatedVisibility(
                    visible = selectedDoctorFilterId == null,
                    enter = expandVertically(animationSpec = spring()) + fadeIn(),
                    exit = shrinkVertically(animationSpec = spring()) + fadeOut()
                ) {
                    val assignedUniquePatientIds = doctorSummaries.flatMap { summary ->
                        val docId = summary.doctor.id
                        val bookedIds = allAppointments.filter { it.doctorId == docId }.map { it.patientId }
                        allPatients.filter { it.primaryDoctorId == docId || it.id in bookedIds }.map { it.id }
                    }.toSet()
                    val unassignedCount = allPatients.count { it.id !in assignedUniquePatientIds }

                    ConsolidatedDoctorBreakdownCard(
                        doctorSummaries = doctorSummaries,
                        totalClinicPatients = allPatients.size,
                        unassignedPatientCount = unassignedCount,
                        language = language,
                        onSelectDoctor = { docId -> viewModel.setDoctorFilter(docId) },
                        onOpenSettings = { viewModel.navigateTo(ClinicNavScreen.SETTINGS) }
                    )
                }
            }
        }

        // Onboarding Banner when starting clean on a fresh clinic
        if (allPatients.isEmpty() || tenant.name == "My Clinic" || tenant.phone.isBlank()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MedicalTealContainer),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MedicalTeal.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Setup Your Real Clinic Workspace",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No fake data is loaded. Add your clinic name, phone, UPI ID & doctors in Clinic Setup, then register patients or accept WhatsApp bookings.",
                            fontSize = 11.5.sp,
                            color = MedicalOnSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.navigateTo(ClinicNavScreen.SETTINGS) },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("1. Clinic & Doctors Setup", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.navigateTo(ClinicNavScreen.PATIENTS) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("2. Register Patient", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // --- 2. Live Spotlight Card: "Who is In Cabin / Next Up" ---
        if (activeCabinApt != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        if (activeCabinApt.status == AppointmentStatus.IN_CONSULTATION) EmeraldHealth else MedicalTeal.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = if (activeCabinApt.status == AppointmentStatus.IN_CONSULTATION) EmeraldContainer else MedicalTealContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (activeCabinApt.status == AppointmentStatus.IN_CONSULTATION) Icons.Default.Sensors else Icons.Default.Person,
                                            contentDescription = null,
                                            tint = if (activeCabinApt.status == AppointmentStatus.IN_CONSULTATION) EmeraldDark else MedicalTeal,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (activeCabinApt.status == AppointmentStatus.IN_CONSULTATION) "NOW IN CABIN 1" else "NEXT IN QUEUE",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (activeCabinApt.status == AppointmentStatus.IN_CONSULTATION) EmeraldDark else MedicalTeal
                                        )
                                    }
                                }
                            }

                            // Token Number
                            Surface(
                                color = NavyPrimary,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = activeCabinApt.tokenNumber.ifEmpty { "TOKEN" },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(NavyPrimaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeCabinApt.patientName.take(2).uppercase(),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeCabinApt.patientName,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedicalOnSurface
                                )
                                Text(
                                    text = "${activeCabinApt.patientUhid} • ${activeCabinApt.timeSlot} • ${activeCabinApt.specialty}",
                                    fontSize = 12.sp,
                                    color = MedicalOnSurfaceVariant
                                )
                                if (activeCabinApt.notes.isNotEmpty()) {
                                    Text(
                                        text = "Complaint: ${activeCabinApt.notes}",
                                        fontSize = 11.sp,
                                        color = MedicalTeal,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Primary Action Button: 1-Tap Open EMR
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.selectAppointment(activeCabinApt)
                                    viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_active_consultation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (language == "hi") "परामर्श शुरू करें (EMR)" else "Open AI Consultation & EMR",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (activeCabinApt.status == AppointmentStatus.CHECKED_IN) {
                                FilledTonalButton(
                                    onClick = {
                                        viewModel.updateAppointmentStatus(activeCabinApt.id, AppointmentStatus.IN_CONSULTATION)
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Call In", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 3. Interactive OPD Live Token Strip ---
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ConfirmationNumber,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == "hi") "आज के टोकन (Live Queue)" else "Today's Live Token Calling",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MedicalOnSurface
                        )
                    }

                    TextButton(onClick = { viewModel.navigateTo(ClinicNavScreen.APPOINTMENTS_QUEUE) }) {
                        Text("All Tokens (${appointments.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MedicalTeal)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(appointments) { apt ->
                        TokenChipCard(
                            appointment = apt,
                            onSelect = {
                                viewModel.selectAppointment(apt)
                                viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
                            },
                            onStatusChange = { newStatus ->
                                viewModel.updateAppointmentStatus(apt.id, newStatus)
                            }
                        )
                    }
                }
            }
        }

        // --- 4. Visual Step-by-Step OPD Flow Guide (Step 1 -> Step 5) ---
        item {
            OpdGuidedFlowCard(
                patientCount = visiblePatients.size,
                waitingCount = waitingCount,
                inCabinCount = inConsultationCount,
                rxCount = prescriptions.size,
                unpaidBillsCount = unpaidBillsCount,
                unpaidAmount = unpaidAmount,
                collectedAmount = todayCollection,
                activeCabinPatientName = activeCabinApt?.patientName,
                language = language,
                onStepClick = { screen -> viewModel.navigateTo(screen) }
            )
        }

        // --- 5. Core Healthcare Hubs Grid ---
        item {
            Text(
                text = if (language == "hi") "स्पेशलिटी एवं अतिरिक्त टूल्स" else "Specialty & Extra Tools",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MedicalOnSurface
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkflowHubCard(
                        title = if (language == "hi") "एआई परामर्श (EMR)" else "AI EMR & Prescriptions",
                        subtitle = "Voice dictation & Rx",
                        icon = Icons.Default.Psychology,
                        badge = "Voice AI",
                        iconTint = MedicalTeal,
                        containerTint = MedicalTealContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.navigateTo(ClinicNavScreen.CONSULTATION) }
                    )

                    WorkflowHubCard(
                        title = if (language == "hi") "लाइव ओपीडी कतार" else "OPD Queue & Tokens",
                        subtitle = "$waitingCount in waiting",
                        icon = Icons.Default.ConfirmationNumber,
                        badge = "$waitingCount Waiting",
                        iconTint = ClinicalAmber,
                        containerTint = ClinicalAmberContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.navigateTo(ClinicNavScreen.APPOINTMENTS_QUEUE) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkflowHubCard(
                        title = if (language == "hi") "मरीज रजिस्ट्री" else "Patient Registry",
                        subtitle = if (isSingleDoctorActive) "${visiblePatients.size} scoped / ${allPatients.size} clinic" else "${allPatients.size} unique UHIDs",
                        icon = Icons.Default.People,
                        badge = "UHID",
                        iconTint = EmeraldHealth,
                        containerTint = EmeraldContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.navigateTo(ClinicNavScreen.PATIENTS) }
                    )

                    WorkflowHubCard(
                        title = if (language == "hi") "बिलिंग एवं कैश रसीद" else "Cash Billing & GST",
                        subtitle = "₹${todayCollection.toInt()} settled",
                        icon = Icons.Default.ReceiptLong,
                        badge = "Cash / UPI",
                        iconTint = NavyPrimary,
                        containerTint = NavyPrimaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.navigateTo(ClinicNavScreen.BILLING) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tenant.dentalModuleEnabled) {
                        WorkflowHubCard(
                            title = if (language == "hi") "डेंटल ओडोंटोग्राम" else "Dental Chart (FDI)",
                            subtitle = "Per-patient 32 Teeth",
                            icon = Icons.Default.Healing,
                            badge = "Dentistry",
                            iconTint = ClinicalPurple,
                            containerTint = ClinicalPurpleContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.navigateTo(ClinicNavScreen.DENTAL) }
                        )
                    } else if (tenant.pharmacyModuleEnabled) {
                        WorkflowHubCard(
                            title = if (language == "hi") "फार्मेसी और स्टॉक" else "Pharmacy & Stock",
                            subtitle = "$lowStockCount low stock alert(s)",
                            icon = Icons.Default.Inventory2,
                            badge = "FEFO Stock",
                            iconTint = ClinicalPurple,
                            containerTint = ClinicalPurpleContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.navigateTo(ClinicNavScreen.INVENTORY) }
                        )
                    } else {
                        WorkflowHubCard(
                            title = if (language == "hi") "क्लिनिक सेटअप" else "Clinic Setup",
                            subtitle = tenant.clinicProfile.label,
                            icon = Icons.Default.Tune,
                            badge = "Universal",
                            iconTint = ClinicalPurple,
                            containerTint = ClinicalPurpleContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.navigateTo(ClinicNavScreen.SETTINGS) }
                        )
                    }

                    WorkflowHubCard(
                        title = if (language == "hi") "व्हाट्सएप रिकॉल" else "WhatsApp & Self-Service",
                        subtitle = "${whatsappRequests.size} bot requests",
                        icon = Icons.Default.Chat,
                        badge = "BOOK / REPORT",
                        iconTint = EmeraldHealth,
                        containerTint = EmeraldContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.navigateTo(ClinicNavScreen.WHATSAPP) }
                    )
                }

                // Quick Desk card when a patient calls or walks in asking for Rx/Bills
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { viewModel.navigateTo(ClinicNavScreen.PATIENTS) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NavyPrimaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (language == "hi") "मरीज हेल्प डेस्क (360° रिकॉर्ड)" else "Patient Inquiry Desk (360° Records)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "Look up any caller by phone/UHID & share Rx PDF or Bill via WhatsApp",
                                    fontSize = 11.sp,
                                    color = MedicalOnSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MedicalTeal)
                    }
                }
            }
        }

        // --- 5. Quick Schedule & Patients Today ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (language == "hi") "आज की अपॉइंटमेंट्स" else "Today's Patient Schedule",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MedicalOnSurface
                )
                Text(
                    text = if (isSingleDoctorActive) "${appointments.size} scoped (${allAppointments.size} clinic)" else "${appointments.size} slots",
                    fontSize = 12.sp,
                    color = MedicalOnSurfaceVariant
                )
            }
        }

        items(appointments.take(5)) { apt ->
            AppointmentQueueItemCard(
                appointment = apt,
                onSelect = {
                    viewModel.selectAppointment(apt)
                    viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
                },
                onStatusChange = { newStatus ->
                    viewModel.updateAppointmentStatus(apt.id, newStatus)
                }
            )
        }
    }
}

@Composable
fun DashboardMetricChip(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TokenChipCard(
    appointment: Appointment,
    onSelect: () -> Unit,
    onStatusChange: (AppointmentStatus) -> Unit
) {
    val statusColor = when (appointment.status) {
        AppointmentStatus.IN_CONSULTATION -> EmeraldHealth
        AppointmentStatus.CHECKED_IN -> ClinicalAmber
        AppointmentStatus.COMPLETED -> MedicalTeal
        else -> NavyPrimary
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (appointment.status == AppointmentStatus.IN_CONSULTATION) EmeraldHealth else ClinicalBorder
        ),
        modifier = Modifier
            .width(170.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSelect() }
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = statusColor,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = appointment.tokenNumber.ifEmpty { "T" },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = appointment.timeSlot,
                    fontSize = 10.sp,
                    color = MedicalOnSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = appointment.patientName,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MedicalOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = appointment.specialty,
                fontSize = 10.sp,
                color = MedicalOnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            when (appointment.status) {
                AppointmentStatus.CONFIRMED -> {
                    FilledTonalButton(
                        onClick = { onStatusChange(AppointmentStatus.CHECKED_IN) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {
                        Text("Check In", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                AppointmentStatus.CHECKED_IN -> {
                    Button(
                        onClick = { onStatusChange(AppointmentStatus.IN_CONSULTATION) },
                        colors = ButtonDefaults.buttonColors(containerColor = ClinicalAmber),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {
                        Text("Call Next", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                AppointmentStatus.IN_CONSULTATION -> {
                    Button(
                        onClick = onSelect,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {
                        Text("In Cabin", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                AppointmentStatus.COMPLETED -> {
                    Surface(
                        color = MedicalTealContainer,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Done ✓",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MedicalTeal,
                            modifier = Modifier.padding(vertical = 3.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
fun WorkflowHubCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: String,
    iconTint: Color,
    containerTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(containerTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    color = containerTint,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = badge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = iconTint,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MedicalOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MedicalOnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AppointmentQueueItemCard(
    appointment: Appointment,
    onSelect: () -> Unit,
    onStatusChange: (AppointmentStatus) -> Unit
) {
    val statusColor = when (appointment.status) {
        AppointmentStatus.IN_CONSULTATION -> EmeraldHealth
        AppointmentStatus.CHECKED_IN -> ClinicalAmber
        AppointmentStatus.COMPLETED -> MedicalTeal
        else -> NavyPrimary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onSelect() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Token Badge
                Surface(
                    color = statusColor,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = appointment.tokenNumber.ifEmpty { "APT" },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = appointment.patientName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedicalOnSurface
                    )
                    Text(
                        text = "${appointment.patientUhid} • ${appointment.timeSlot} • ${appointment.specialty}",
                        fontSize = 11.sp,
                        color = MedicalOnSurfaceVariant
                    )
                    if (appointment.notes.isNotEmpty()) {
                        Text(
                            text = appointment.notes,
                            fontSize = 11.sp,
                            color = MedicalTeal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Status chip & 1-tap action
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = when (appointment.status) {
                        AppointmentStatus.IN_CONSULTATION -> EmeraldContainer
                        AppointmentStatus.CHECKED_IN -> ClinicalAmberContainer
                        AppointmentStatus.COMPLETED -> MedicalTealContainer
                        else -> NavyPrimaryContainer
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = appointment.status.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (appointment.status) {
                            AppointmentStatus.IN_CONSULTATION -> EmeraldHealth
                            AppointmentStatus.CHECKED_IN -> ClinicalAmber
                            AppointmentStatus.COMPLETED -> MedicalTeal
                            else -> NavyPrimary
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (appointment.status == AppointmentStatus.CHECKED_IN) {
                    FilledTonalButton(
                        onClick = { onStatusChange(AppointmentStatus.IN_CONSULTATION) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Call In", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (appointment.status == AppointmentStatus.CONFIRMED) {
                    OutlinedButton(
                        onClick = { onStatusChange(AppointmentStatus.CHECKED_IN) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Check In", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDashboardViewToggleCard(
    doctorSummaries: List<DoctorDashboardSummary>,
    selectedDoctorFilterId: String?,
    totalClinicPatients: Int,
    language: String,
    onSelectConsolidated: () -> Unit,
    onSelectDoctor: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val isConsolidated = selectedDoctorFilterId == null
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MedicalSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_dashboard_view_toggle")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DashboardCustomize,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (language == "hi") "एडमिन व्यू नियंत्रण" else "Admin Dashboard Scope",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                }

                Surface(
                    color = if (isConsolidated) EmeraldContainer else MedicalTealContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isConsolidated) {
                            if (language == "hi") "समेकित क्लिनिक" else "CONSOLIDATED"
                        } else {
                            if (language == "hi") "व्यक्तिगत डॉक्टर" else "DOCTOR FOCUS"
                        },
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isConsolidated) EmeraldDark else NavyPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary 2-Way Mode Toggle: Consolidated Clinic-Wide vs Individual Doctor
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val consolidatedBg = if (isConsolidated) NavyPrimary else MedicalSurfaceVariant
                val consolidatedFg = if (isConsolidated) Color.White else MedicalOnSurfaceVariant
                Surface(
                    color = consolidatedBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectConsolidated() }
                        .testTag("toggle_consolidated_view")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = consolidatedFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == "hi") "पूरा क्लिनिक ($totalClinicPatients)" else "Clinic-Wide ($totalClinicPatients)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = consolidatedFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val firstDoctorId = doctorSummaries.firstOrNull()?.doctor?.id
                val docModeSelected = !isConsolidated
                val docBg = if (docModeSelected) MedicalTeal else MedicalSurfaceVariant
                val docFg = if (docModeSelected) Color.White else MedicalOnSurfaceVariant
                Surface(
                    color = docBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (firstDoctorId != null) {
                                val targetId = selectedDoctorFilterId ?: firstDoctorId
                                onSelectDoctor(targetId)
                            } else {
                                onOpenSettings()
                            }
                        }
                        .testTag("toggle_individual_doctor_view")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.MedicalServices,
                            contentDescription = null,
                            tint = docFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == "hi") "एक डॉक्टर व्यू" else "Individual Doctor",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = docFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (doctorSummaries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = isConsolidated,
                            onClick = onSelectConsolidated,
                            label = {
                                Text(
                                    text = if (language == "hi") "सभी ($totalClinicPatients)" else "All Clinic ($totalClinicPatients)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier.testTag("doctor_filter_chip_all")
                        )
                    }
                    items(doctorSummaries) { summary ->
                        val doc = summary.doctor
                        FilterChip(
                            selected = selectedDoctorFilterId == doc.id,
                            onClick = { onSelectDoctor(doc.id) },
                            label = {
                                Text(
                                    text = "${doc.name.split(",").first()} (${summary.patientCount})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier.testTag("doctor_filter_chip_${doc.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConsolidatedDoctorBreakdownCard(
    doctorSummaries: List<DoctorDashboardSummary>,
    totalClinicPatients: Int,
    unassignedPatientCount: Int,
    language: String,
    onSelectDoctor: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("consolidated_doctor_breakdown")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == "hi") "डॉक्टर-वार मरीज सारांश" else "Doctor-Wise Consolidated Count",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = if (language == "hi") "व्यक्तिगत व्यू खोलने के लिए किसी डॉक्टर पर टैप करें" else "Tap any doctor to switch into their focused OPD dashboard",
                        fontSize = 10.5.sp,
                        color = MedicalOnSurfaceVariant
                    )
                }

                Surface(
                    color = NavyPrimaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (language == "hi") "कुल $totalClinicPatients" else "$totalClinicPatients Total",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NavyPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (doctorSummaries.isEmpty()) {
                Surface(
                    color = MedicalSurfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = MedicalTeal,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No doctors registered in directory yet",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = "Add clinic doctors in Settings to compare per-doctor patient counts.",
                            fontSize = 11.sp,
                            color = MedicalOnSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onOpenSettings) {
                            Text("Open Clinic & Doctors Setup", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    doctorSummaries.forEach { summary ->
                        val doc = summary.doctor
                        Surface(
                            color = MedicalSurfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectDoctor(doc.id) }
                                .testTag("doctor_summary_card_${doc.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(NavyPrimaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = doc.avatarInitials.ifBlank { doc.name.take(2).uppercase() },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = NavyPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = doc.name,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MedicalOnSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${doc.specialization} • ${summary.waitingCount + summary.inCabinCount} active slots • ₹${summary.collectedAmount.toInt()}",
                                            fontSize = 10.sp,
                                            color = MedicalOnSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = EmeraldContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "${summary.patientCount} pts",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = EmeraldDark,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open ${doc.name} dashboard view",
                                        tint = MedicalTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (unassignedPatientCount > 0) {
                        Text(
                            text = "• Walk-in / Unassigned Registry: $unassignedPatientCount patient(s) included in Clinic Total ($totalClinicPatients).",
                            fontSize = 10.5.sp,
                            color = MedicalOnSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class GuidedOpdStepUi(
    val number: Int,
    val title: String,
    val desc: String,
    val badge: String,
    val accent: Color,
    val container: Color,
    val screen: ClinicNavScreen
)

@Composable
fun OpdGuidedFlowCard(
    patientCount: Int,
    waitingCount: Int,
    inCabinCount: Int,
    rxCount: Int,
    unpaidBillsCount: Int,
    unpaidAmount: Double,
    collectedAmount: Double,
    activeCabinPatientName: String?,
    language: String,
    onStepClick: (ClinicNavScreen) -> Unit
) {
    val (nextTitle, nextSubtitle, nextScreen) = when {
        patientCount == 0 -> Triple(
            if (language == "hi") "अगला कदम (Step 1): पहला मरीज जोड़ें" else "Up Next (Step 1): Register First Patient",
            if (language == "hi") "नाम व मोबाइल डालकर UHID बनाएं" else "Create patient profile & mobile UHID",
            ClinicNavScreen.PATIENTS
        )
        inCabinCount > 0 || waitingCount > 0 -> Triple(
            if (language == "hi") "अगला कदम (Step 3): ${activeCabinPatientName ?: "मरीज"} की जांच करें" else "Up Next (Step 3): Consult ${activeCabinPatientName ?: "Waiting Patient"}",
            if (language == "hi") "SOAP नोट्स लिखें और Rx साइन करें" else "Record symptoms, AI SOAP & sign Rx",
            ClinicNavScreen.CONSULTATION
        )
        unpaidBillsCount > 0 -> Triple(
            if (language == "hi") "अगला कदम (Step 5): ₹${unpaidAmount.toInt()} कैश बिल लें" else "Up Next (Step 5): Collect ₹${unpaidAmount.toInt()} Cash",
            if (language == "hi") "$unpaidBillsCount बकाया बिल रसीद बनाएं" else "$unpaidBillsCount pending bill(s) ready for Cash receipt",
            ClinicNavScreen.BILLING
        )
        else -> Triple(
            if (language == "hi") "अगला कदम (Step 2): नया टोकन / अपॉइंटमेंट दें" else "Up Next (Step 2): Issue Queue Token",
            if (language == "hi") "वॉक-इन या कॉल बुकिंग कतार में जोड़ें" else "Book walk-in or WhatsApp slot",
            ClinicNavScreen.APPOINTMENTS_QUEUE
        )
    }

    val steps = listOf(
        GuidedOpdStepUi(
            number = 1,
            title = if (language == "hi") "मरीज रजिस्टर / खोजें" else "Register or Find Patient",
            desc = if (language == "hi") "मोबाइल या UHID से मरीज चुनें" else "Add new patient or search caller phone",
            badge = "$patientCount pts",
            accent = EmeraldHealth,
            container = EmeraldContainer,
            screen = ClinicNavScreen.PATIENTS
        ),
        GuidedOpdStepUi(
            number = 2,
            title = if (language == "hi") "टोकन एवं डॉक्टर कतार" else "Assign Queue Token",
            desc = if (language == "hi") "समय स्लॉट व डॉक्टर तय करें" else "Check-in & assign doctor slot",
            badge = "$waitingCount wait",
            accent = ClinicalAmber,
            container = ClinicalAmberContainer,
            screen = ClinicNavScreen.APPOINTMENTS_QUEUE
        ),
        GuidedOpdStepUi(
            number = 3,
            title = if (language == "hi") "डॉक्टर जांच एवं AI पर्ची" else "Consult & AI SOAP Note",
            desc = if (language == "hi") "बोलकर नोट्स व दवाइयां लिखें" else "Voice/AI SOAP, allergy guard & Rx",
            badge = "$inCabinCount active",
            accent = MedicalTeal,
            container = MedicalTealContainer,
            screen = ClinicNavScreen.CONSULTATION
        ),
        GuidedOpdStepUi(
            number = 4,
            title = if (language == "hi") "पर्ची PDF / WhatsApp भेजें" else "Print / WhatsApp Signed Rx",
            desc = if (language == "hi") "मरीज को प्रिंट या व्हाट्सएप दें" else "A4 print or 1-tap WhatsApp share",
            badge = "$rxCount Rx",
            accent = NavyPrimary,
            container = NavyPrimaryContainer,
            screen = ClinicNavScreen.PRESCRIPTION
        ),
        GuidedOpdStepUi(
            number = 5,
            title = if (language == "hi") "कैश बिल और रसीद लें" else "Collect Cash & Issue Receipt",
            desc = if (language == "hi") "1-टैप कैश (या वैकल्पिक UPI)" else "1-tap Cash counter & GST receipt",
            badge = "₹${collectedAmount.toInt()}",
            accent = EmeraldDark,
            container = EmeraldContainer,
            screen = ClinicNavScreen.BILLING
        )
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("opd_guided_flow_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = if (language == "hi") "आसान ओपीडी कार्यप्रवाह (Step 1 → Step 5)" else "Easy Clinic Flow: Step 1 → Step 5",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = NavyPrimary
            )
            Text(
                text = if (language == "hi") "पहले क्या करें और उसके बाद क्या — सीधा क्रम में टैप करें" else "Follow steps 1 to 5 in order — tap any step to jump straight in",
                fontSize = 11.sp,
                color = MedicalOnSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Smart Next-Up Recommendation Banner
            Surface(
                color = MedicalTeal,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onStepClick(nextScreen) }
                    .testTag("recommended_next_step_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nextTitle,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = nextSubtitle,
                            fontSize = 10.5.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowForward,
                        contentDescription = "Go to recommended next step",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEach { step ->
                    Surface(
                        color = MedicalSurfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onStepClick(step.screen) }
                            .testTag("guided_flow_step_${step.number}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(step.container),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${step.number}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = step.accent
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = step.title,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedicalOnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = step.desc,
                                        fontSize = 10.5.sp,
                                        color = MedicalOnSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = step.container,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = step.badge,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = step.accent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open ${step.title}",
                                    tint = MedicalOnSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


