package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.Appointment
import com.example.data.models.AppointmentStatus
import com.example.data.models.ClinicUser
import com.example.data.models.Patient
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicNavScreen
import com.example.ui.viewmodel.ClinicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueAndAppointmentsScreen(viewModel: ClinicViewModel) {
    val allAppointments by viewModel.appointments.collectAsState()
    val appointments by viewModel.visibleAppointments.collectAsState()
    val patients by viewModel.visiblePatients.collectAsState()
    val doctors by viewModel.clinicDoctors.collectAsState()
    val currentUser by viewModel.repository.currentUser.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()

    val isDoctorScoped = currentUser.role == com.example.data.models.UserRole.DOCTOR
    var showBookingDialog by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("ALL") }

    val filteredAppointments = when (selectedFilter) {
        "QUEUE" -> appointments.filter { it.status == AppointmentStatus.CHECKED_IN || it.status == AppointmentStatus.IN_CONSULTATION }
        "COMPLETED" -> appointments.filter { it.status == AppointmentStatus.COMPLETED }
        else -> appointments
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
            // Screen Header & Live Queue Banner
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (language == "hi") "ओपीडी लाइव कतार" else "Live OPD Queue & Tokens",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = EmeraldHealth,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "LIVE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isDoctorScoped) {
                                "Your Queue: ${appointments.size} • Clinic Total: ${allAppointments.size} slots"
                            } else {
                                "Digital tokens, cabin status & conflict-free booking (${appointments.size} slots)"
                            },
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { showBookingDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("new_booking_button")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Book Slot", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Token Board Summary
            val currentCabin = appointments.find { it.status == AppointmentStatus.IN_CONSULTATION }
            val nextWaiting = appointments.find { it.status == AppointmentStatus.CHECKED_IN }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = if (currentCabin != null) EmeraldContainer else MedicalSurfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = currentCabin?.tokenNumber ?: "None",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (currentCabin != null) EmeraldDark else MedicalOnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "IN CABIN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedicalOnSurfaceVariant
                            )
                            Text(
                                text = currentCabin?.patientName ?: "No active consultation",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MedicalOnSurface,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = if (nextWaiting != null) ClinicalAmberContainer else MedicalSurfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = nextWaiting?.tokenNumber ?: "--",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (nextWaiting != null) ClinicalAmber else MedicalOnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "NEXT UP",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedicalOnSurfaceVariant
                            )
                            Text(
                                text = nextWaiting?.patientName ?: "Queue clear",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MedicalOnSurface,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == "ALL",
                    onClick = { selectedFilter = "ALL" },
                    label = { Text("All (${appointments.size})") }
                )
                FilterChip(
                    selected = selectedFilter == "QUEUE",
                    onClick = { selectedFilter = "QUEUE" },
                    label = { Text("Active Queue (${appointments.count { it.status == AppointmentStatus.CHECKED_IN || it.status == AppointmentStatus.IN_CONSULTATION }})") }
                )
                FilterChip(
                    selected = selectedFilter == "COMPLETED",
                    onClick = { selectedFilter = "COMPLETED" },
                    label = { Text("Completed (${appointments.count { it.status == AppointmentStatus.COMPLETED }})") }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Appointment List
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredAppointments) { apt ->
                    AppointmentDetailCard(
                        appointment = apt,
                        onCheckIn = { viewModel.checkInPatient(apt.id) },
                        onCallIn = {
                            viewModel.startConsultation(apt.id)
                            viewModel.selectAppointment(apt)
                            viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
                        },
                        onComplete = { viewModel.completeConsultation(apt.id) },
                        onSelect = {
                            viewModel.selectAppointment(apt)
                            viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
                        }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showBookingDialog = true },
            containerColor = NavyPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("book_appointment_fab")
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Book Appointment")
        }
    }

    if (showBookingDialog) {
        BookAppointmentDialog(
            patients = patients,
            doctors = doctors,
            onDismiss = { showBookingDialog = false },
            onConfirm = { pat, doc, date, slot, cat, notes ->
                viewModel.createAppointment(pat, doc, date, slot, cat, notes)
                showBookingDialog = false
            }
        )
    }
}

@Composable
fun AppointmentDetailCard(
    appointment: Appointment,
    onCheckIn: () -> Unit,
    onCallIn: () -> Unit,
    onComplete: () -> Unit,
    onSelect: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSelect() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MedicalSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = when (appointment.status) {
                            AppointmentStatus.IN_CONSULTATION -> EmeraldHealth
                            AppointmentStatus.CHECKED_IN -> ClinicalAmber
                            AppointmentStatus.COMPLETED -> MedicalTeal
                            else -> NavyPrimary
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = appointment.tokenNumber.ifEmpty { "APT" },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = appointment.patientName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedicalOnSurface
                            )
                            if (appointment.bookingSource == "WHATSAPP_BOT") {
                                Surface(
                                    color = EmeraldContainer,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "WA BOT",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmeraldDark,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${appointment.patientUhid} • ${appointment.patientPhone}",
                            fontSize = 12.sp,
                            color = MedicalOnSurfaceVariant
                        )
                    }
                }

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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = when (appointment.status) {
                            AppointmentStatus.IN_CONSULTATION -> EmeraldHealth
                            AppointmentStatus.CHECKED_IN -> ClinicalAmber
                            AppointmentStatus.COMPLETED -> MedicalTeal
                            else -> NavyPrimary
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Divider(modifier = Modifier.padding(vertical = 10.dp), color = ClinicalBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = MedicalTeal, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = appointment.doctorName, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.AccessTime, contentDescription = null, tint = MedicalOnSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "${appointment.timeSlot} (${appointment.category})", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                    }
                }

                // Interactive Queue Action Buttons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (appointment.status) {
                        AppointmentStatus.SCHEDULED -> {
                            Button(
                                onClick = onCheckIn,
                                colors = ButtonDefaults.buttonColors(containerColor = ClinicalAmber),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Check-In", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        AppointmentStatus.CHECKED_IN -> {
                            Button(
                                onClick = onCallIn,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Call to Cabin", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        AppointmentStatus.IN_CONSULTATION -> {
                            Button(
                                onClick = onComplete,
                                colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Complete Visit", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        AppointmentStatus.COMPLETED -> {
                            OutlinedButton(
                                onClick = onSelect,
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("View Rx", fontSize = 11.sp)
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookAppointmentDialog(
    patients: List<Patient>,
    doctors: List<ClinicUser>,
    onDismiss: () -> Unit,
    onConfirm: (Patient, ClinicUser, String, String, String, String) -> Unit
) {
    var selectedPatient by remember { mutableStateOf(patients.firstOrNull()) }
    var selectedDoctor by remember { mutableStateOf(doctors.firstOrNull()) }
    var selectedDate by remember { mutableStateOf("28/10/2026") }
    var selectedSlot by remember { mutableStateOf("02:00 PM") }
    var selectedCategory by remember { mutableStateOf("New Consultation") }
    var notes by remember { mutableStateOf("") }

    val slots = listOf("09:30 AM", "10:00 AM", "10:30 AM", "11:15 AM", "12:00 PM", "02:00 PM", "03:30 PM", "04:15 PM", "05:00 PM")
    val categories = listOf("New Consultation", "Follow-up", "Procedure", "Emergency", "Walk-in")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Book Doctor Appointment",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Patient:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                LazyColumn(modifier = Modifier.height(100.dp)) {
                    items(patients) { pat ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedPatient = pat }
                                .padding(vertical = 2.dp),
                            color = if (selectedPatient?.id == pat.id) NavyPrimaryContainer else MedicalSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(pat.name, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(pat.uhid, fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                            }
                        }
                    }
                }

                Text("Select Doctor:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                LazyColumn(modifier = Modifier.height(80.dp)) {
                    items(doctors) { doc ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedDoctor = doc }
                                .padding(vertical = 2.dp),
                            color = if (selectedDoctor?.id == doc.id) MedicalTealContainer else MedicalSurfaceVariant
                        ) {
                            Text(
                                text = "${doc.name} (${doc.specialization.split("&").first().trim()})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }

                Text("Available Time Slots:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("02:00 PM", "03:30 PM", "04:15 PM", "05:00 PM").forEach { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = { Text(slot, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Chief Complaint / Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedPatient != null && selectedDoctor != null) {
                        onConfirm(selectedPatient!!, selectedDoctor!!, selectedDate, selectedSlot, selectedCategory, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.testTag("confirm_booking_button")
            ) {
                Text("Confirm Slot")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
