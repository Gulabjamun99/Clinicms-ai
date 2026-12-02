package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.ai.ClinicalAIEngine
import com.example.data.models.ClinicSpecialtyProfile
import com.example.data.models.ClinicUser
import com.example.data.models.UserRole
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicViewModel
import com.example.util.WhatsAppAdapter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicSettingsScreen(viewModel: ClinicViewModel) {
    val tenant by viewModel.repository.currentTenant.collectAsState()
    val currentUser by viewModel.repository.currentUser.collectAsState()
    val clinicDoctors by viewModel.clinicDoctors.collectAsState()
    val cloudSync by viewModel.cloudSyncStatus.collectAsState()
    val auditLogs by viewModel.auditLogs.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val context = LocalContext.current

    var generatedTip by remember { mutableStateOf(ClinicalAIEngine.generateHealthTip("general", language)) }
    var showManualDialog by remember { mutableStateOf(false) }

    // Workspace Sharing & Multi-Doctor Directory States
    var joinClinicIdInput by remember { mutableStateOf("") }
    var addColleagueUidInput by remember { mutableStateOf("") }
    var showAddDoctorForm by remember { mutableStateOf(false) }
    var newDocName by remember { mutableStateOf("") }
    var newDocSpec by remember { mutableStateOf("General Medicine") }
    var newDocQual by remember { mutableStateOf("MBBS, MD") }
    var newDocReg by remember { mutableStateOf("") }
    var newDocFee by remember { mutableStateOf("500") }
    var newDocCabin by remember { mutableStateOf("Cabin ${clinicDoctors.size + 1}") }

    // Editable Clinic Configurator State
    var clinicNameInput by remember(tenant.id, tenant.name) { mutableStateOf(tenant.name) }
    var cityInput by remember(tenant.id, tenant.city) { mutableStateOf(tenant.city) }
    var phoneInput by remember(tenant.id, tenant.phone) { mutableStateOf(tenant.phone) }
    var gstinInput by remember(tenant.id, tenant.gstin) { mutableStateOf(tenant.gstin) }
    var upiVpaInput by remember(tenant.id, tenant.upiVpa) { mutableStateOf(tenant.upiVpa) }
    var feeInput by remember(tenant.id, tenant.defaultConsultationFee) { mutableStateOf(tenant.defaultConsultationFee.toInt().toString()) }
    var selectedProfile by remember(tenant.id, tenant.clinicProfile) { mutableStateOf(tenant.clinicProfile) }
    var dentalEnabled by remember(tenant.id, tenant.dentalModuleEnabled) { mutableStateOf(tenant.dentalModuleEnabled) }
    var pharmacyEnabled by remember(tenant.id, tenant.pharmacyModuleEnabled) { mutableStateOf(tenant.pharmacyModuleEnabled) }
    var queueEnabled by remember(tenant.id, tenant.queueModuleEnabled) { mutableStateOf(tenant.queueModuleEnabled) }
    var aiEmrEnabled by remember(tenant.id, tenant.aiEmrModuleEnabled) { mutableStateOf(tenant.aiEmrModuleEnabled) }
    var billingEnabled by remember(tenant.id, tenant.billingModuleEnabled) { mutableStateOf(tenant.billingModuleEnabled) }
    var whatsappEnabled by remember(tenant.id, tenant.whatsappModuleEnabled) { mutableStateOf(tenant.whatsappModuleEnabled) }
    var soloPractice by remember(tenant.id, tenant.soloPractice) { mutableStateOf(tenant.soloPractice) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // System Operational Manual & PDF Guide Banner
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = MedicalTealLight,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ClinicOS AI System Manual",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Surface(
                            color = EmeraldHealth,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "SOP v2.5",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "6-stage clinic workflow guide, Patient 360° Help Desk usage, role permissions & integrations status.",
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { showManualDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("open_manual_button")
                    ) {
                        Icon(imageVector = Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open System Manual & Flow Guide", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Universal Clinic Setup & Specialty Configurator
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MedicalTeal.copy(alpha = 0.4f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Universal Clinic Profile & Modules",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "Customize this app for any clinic type (General, Dental, Pediatrics, Gynae, Derma, Ortho or Polyclinic).",
                        fontSize = 11.sp,
                        color = MedicalOnSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Clinic Specialty Preset:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ClinicSpecialtyProfile.values()) { profile ->
                            FilterChip(
                                selected = selectedProfile == profile,
                                onClick = {
                                    selectedProfile = profile
                                    dentalEnabled = profile.defaultDentalEnabled
                                    pharmacyEnabled = profile.defaultPharmacyEnabled
                                },
                                label = { Text(profile.label, fontSize = 10.5.sp) },
                                modifier = Modifier.testTag("profile_chip_${profile.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = clinicNameInput,
                        onValueChange = { clinicNameInput = it },
                        label = { Text("Clinic / Hospital Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("clinic_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cityInput,
                            onValueChange = { cityInput = it },
                            label = { Text("City / State") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("Clinic Phone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = feeInput,
                            onValueChange = { feeInput = it },
                            label = { Text("Consult Fee (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("consult_fee_input")
                        )
                        OutlinedTextField(
                            value = upiVpaInput,
                            onValueChange = { upiVpaInput = it },
                            label = { Text("Clinic UPI ID (VPA)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f).testTag("upi_vpa_input")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = gstinInput,
                        onValueChange = { gstinInput = it },
                        label = { Text("GSTIN (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dental Odontogram (32 FDI)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Show interactive tooth chart & dental billing", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                        }
                        Switch(
                            checked = dentalEnabled,
                            onCheckedChange = { dentalEnabled = it },
                            modifier = Modifier.testTag("toggle_dental_module")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("In-House Pharmacy & Stock", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Auto-include medicine charges on Rx & track stock", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                        }
                        Switch(
                            checked = pharmacyEnabled,
                            onCheckedChange = { pharmacyEnabled = it },
                            modifier = Modifier.testTag("toggle_pharmacy_module")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("OPD Queue & Tokens", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Show token queue & appointment slot booking", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                        }
                        Switch(checked = queueEnabled, onCheckedChange = { queueEnabled = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Clinical EMR & Dictation", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Show AI SOAP notes, ICD-10 & Rx drafting", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                        }
                        Switch(checked = aiEmrEnabled, onCheckedChange = { aiEmrEnabled = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Billing, GST & UPI Receipts", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Show cash/UPI billing & GST invoice ledger", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                        }
                        Switch(checked = billingEnabled, onCheckedChange = { billingEnabled = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WhatsApp Recalls & Bot", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Show direct wa.me & Meta Cloud API setup", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                        }
                        Switch(checked = whatsappEnabled, onCheckedChange = { whatsappEnabled = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Solo Doctor Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Keep UI minimal without multi-staff switcher", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                        }
                        Switch(checked = soloPractice, onCheckedChange = { soloPractice = it })
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val updated = tenant.copy(
                                name = clinicNameInput.ifBlank { tenant.name },
                                city = cityInput.ifBlank { tenant.city },
                                phone = phoneInput.ifBlank { tenant.phone },
                                gstin = gstinInput,
                                upiVpa = upiVpaInput.trim(),
                                defaultConsultationFee = feeInput.toDoubleOrNull() ?: tenant.defaultConsultationFee,
                                clinicProfile = selectedProfile,
                                dentalModuleEnabled = dentalEnabled,
                                pharmacyModuleEnabled = pharmacyEnabled,
                                queueModuleEnabled = queueEnabled,
                                aiEmrModuleEnabled = aiEmrEnabled,
                                billingModuleEnabled = billingEnabled,
                                whatsappModuleEnabled = whatsappEnabled,
                                soloPractice = soloPractice,
                                onboardingCompleted = true
                            )
                            viewModel.updateClinicConfiguration(updated)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("save_clinic_setup_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Clinic Setup", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Cloud Firestore Workspace & Multi-Staff Sharing
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cloud Workspace & Staff Access",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Surface(
                            color = if (cloudSync.isConnected) EmeraldContainer else ClinicalAmberContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (cloudSync.isConnected) "SYNCED" else "OFFLINE",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (cloudSync.isConnected) EmeraldDark else ClinicalAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "Signed In: ${cloudSync.signedInEmail.ifBlank { "Google Account" }}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MedicalOnSurface
                    )
                    Text(
                        text = "Your UID: ${cloudSync.signedInUid.ifBlank { "-" }}\nClinic Workspace ID: ${tenant.id}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MedicalOnSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Clinic Workspace ID", tenant.id))
                                viewModel.setUserMessage("Copied Clinic Workspace ID (${tenant.id})!")
                            }
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy Clinic ID", fontSize = 11.sp)
                        }
                        if (cloudSync.signedInUid.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("User UID", cloudSync.signedInUid))
                                    viewModel.setUserMessage("Copied your Firebase UID!")
                                }
                            ) {
                                Text("Copy My UID", fontSize = 11.sp)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = addColleagueUidInput,
                            onValueChange = { addColleagueUidInput = it },
                            label = { Text("Authorize Colleague UID", fontSize = 10.5.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (addColleagueUidInput.isNotBlank()) {
                                    viewModel.addClinicMemberUid(addColleagueUidInput)
                                    addColleagueUidInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Text("Allow", fontSize = 11.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = joinClinicIdInput,
                            onValueChange = { joinClinicIdInput = it },
                            label = { Text("Join Existing Clinic ID", fontSize = 10.5.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                if (joinClinicIdInput.isNotBlank()) {
                                    viewModel.joinClinicWorkspace(joinClinicIdInput)
                                    joinClinicIdInput = ""
                                }
                            }
                        ) {
                            Text("Join", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Clinic Doctors Directory Manager (Multi-Doctor Privacy Scoping)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Clinic Doctors Directory (${clinicDoctors.size})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Text(
                                text = "Each doctor sees only their own assigned patients while Clinic Total shows all clinic patients.",
                                fontSize = 10.5.sp,
                                color = MedicalOnSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = { showAddDoctorForm = !showAddDoctorForm }) {
                            Text(if (showAddDoctorForm) "Close" else "+ Add Doctor", fontSize = 11.sp)
                        }
                    }

                    if (showAddDoctorForm) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MedicalSurfaceVariant, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = newDocName,
                                onValueChange = { newDocName = it },
                                label = { Text("Doctor Name *", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("new_doctor_name_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = newDocSpec,
                                    onValueChange = { newDocSpec = it },
                                    label = { Text("Specialty", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newDocQual,
                                    onValueChange = { newDocQual = it },
                                    label = { Text("Qualification", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = newDocReg,
                                    onValueChange = { newDocReg = it },
                                    label = { Text("Council Reg No", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newDocFee,
                                    onValueChange = { newDocFee = it },
                                    label = { Text("Fee (₹)", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(0.7f)
                                )
                                OutlinedTextField(
                                    value = newDocCabin,
                                    onValueChange = { newDocCabin = it },
                                    label = { Text("Cabin", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                            Button(
                                onClick = {
                                    if (newDocName.isNotBlank()) {
                                        viewModel.addClinicDoctor(
                                            name = newDocName,
                                            specialization = newDocSpec,
                                            qualification = newDocQual,
                                            councilRegNo = newDocReg,
                                            fee = newDocFee.toDoubleOrNull() ?: tenant.defaultConsultationFee,
                                            cabinName = newDocCabin,
                                            phone = tenant.phone
                                        )
                                        newDocName = ""
                                        newDocReg = ""
                                        showAddDoctorForm = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                modifier = Modifier.fillMaxWidth().testTag("save_new_doctor_button")
                            ) {
                                Text("Save Doctor Profile", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    clinicDoctors.forEach { doc ->
                        Surface(
                            color = MedicalSurfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                    Text(
                                        "${doc.specialization} • Reg: ${doc.councilRegistrationNo} • ₹${doc.consultationFee.toInt()} • ${doc.cabinName}",
                                        fontSize = 10.5.sp,
                                        color = MedicalOnSurfaceVariant
                                    )
                                }
                                if (clinicDoctors.size > 1) {
                                    IconButton(
                                        onClick = { viewModel.deleteClinicDoctor(doc.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove doctor", tint = ClinicalRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Staff Role-Based Access Control (RBAC) Switcher using Real Clinic Doctors
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Active Staff / Doctor View (RBAC)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "Active: ${currentUser.name} (${currentUser.role.label})",
                        fontSize = 11.sp,
                        color = MedicalTeal,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(clinicDoctors) { doc ->
                            FilterChip(
                                selected = currentUser.id == doc.id && currentUser.role == UserRole.DOCTOR,
                                onClick = { viewModel.repository.setCurrentUser(doc.copy(role = UserRole.DOCTOR)) },
                                label = { Text("Dr: ${doc.name.split(",").first()}", fontSize = 10.5.sp) }
                            )
                        }
                        item {
                            val leadDoc = clinicDoctors.firstOrNull()
                            FilterChip(
                                selected = currentUser.role == UserRole.CLINIC_OWNER,
                                onClick = {
                                    viewModel.repository.setCurrentUser(
                                        ClinicUser(
                                            id = leadDoc?.id ?: "owner_local",
                                            name = leadDoc?.name ?: "Clinic Owner",
                                            email = cloudSync.signedInEmail,
                                            phone = tenant.phone,
                                            role = UserRole.CLINIC_OWNER,
                                            specialization = leadDoc?.specialization ?: tenant.clinicProfile.label,
                                            councilRegistrationNo = leadDoc?.councilRegistrationNo ?: "REG-OWNER",
                                            qualification = leadDoc?.qualification ?: "Director",
                                            avatarInitials = "OW"
                                        )
                                    )
                                },
                                label = { Text("Clinic Owner (All)", fontSize = 10.5.sp) },
                                modifier = Modifier.testTag("role_chip_clinic_owner")
                            )
                        }
                        item {
                            FilterChip(
                                selected = currentUser.role == UserRole.RECEPTIONIST,
                                onClick = {
                                    viewModel.repository.setCurrentUser(
                                        ClinicUser(
                                            id = "staff_reception",
                                            name = "Front Desk Reception",
                                            email = cloudSync.signedInEmail,
                                            phone = tenant.phone,
                                            role = UserRole.RECEPTIONIST,
                                            avatarInitials = "FD"
                                        )
                                    )
                                },
                                label = { Text("Receptionist", fontSize = 10.5.sp) },
                                modifier = Modifier.testTag("role_chip_receptionist")
                            )
                        }
                        item {
                            FilterChip(
                                selected = currentUser.role == UserRole.ACCOUNTANT,
                                onClick = {
                                    viewModel.repository.setCurrentUser(
                                        ClinicUser(
                                            id = "staff_accountant",
                                            name = "Billing Cashier",
                                            email = cloudSync.signedInEmail,
                                            phone = tenant.phone,
                                            role = UserRole.ACCOUNTANT,
                                            avatarInitials = "AC"
                                        )
                                    )
                                },
                                label = { Text("Accountant", fontSize = 10.5.sp) },
                                modifier = Modifier.testTag("role_chip_accountant")
                            )
                        }
                    }
                }
            }
        }

        // Data Management (Explicit Optional Demo vs Clean Workspace Reset)
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Workspace Data Controls", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                    Text(
                        "Real clinics start clean with zero fake data. Optionally load showcase sample records for training, or wipe local operational cache.",
                        fontSize = 10.5.sp,
                        color = MedicalOnSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.loadDemoShowcaseData() }) {
                            Text("Load Training Sample", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { viewModel.wipeClinicOperationalData() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ClinicalRed)
                        ) {
                            Text("Clear Local Cache", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Health Awareness Content Studio
        item {
            Card(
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
                        Text(
                            text = "Patient Health Tip Broadcast Studio",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )

                        TextButton(
                            onClick = {
                                val specialty = listOf("general", "dental", "pediatrics").random()
                                generatedTip = ClinicalAIEngine.generateHealthTip(specialty, language)
                            }
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Tip", fontSize = 11.sp)
                        }
                    }

                    Surface(
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = generatedTip,
                            fontSize = 12.sp,
                            color = MedicalOnSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Honest Working vs Pending Secrets Integrations Status
        item {
            val metaLive = WhatsAppAdapter.isMetaApiConfigured()
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MedicalTeal.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Integration & Capabilities Status",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Active Live Cloud & Device Features:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EmeraldHealth)
                    Text(text = "• Google Sign-In (Credential Manager) + Multi-device Cloud Firestore (enterprise named DB)", fontSize = 10.5.sp, color = MedicalOnSurface)
                    Text(text = "• Gemini 3.8 Flash Clinical SOAP & Rx structuring (Firebase AI Logic + App Check)", fontSize = 10.5.sp, color = MedicalOnSurface)
                    Text(text = "• Multi-Doctor Patient Privacy + Clinic Total Count + Room offline cache", fontSize = 10.5.sp, color = MedicalOnSurface)
                    Text(text = "• Direct WhatsApp Click-to-Chat (wa.me), Self-Service Bot Desk & FileProvider A4 Rx PDF", fontSize = 10.5.sp, color = MedicalOnSurface)

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (metaLive) "Configured Automated Gateways:" else "Requires Credentials / External Setup:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (metaLive) EmeraldHealth else ClinicalAmber
                    )
                    Text(
                        text = if (metaLive) {
                            "• This clinic's Meta WhatsApp Cloud API v20.0 credentials are active"
                        } else {
                            "• Automated 24/7 Meta Cloud replies are per-clinic: each clinic enters its own Phone Number ID & Token in WhatsApp -> Clinic WA Setup (wa.me works out of the box)"
                        },
                        fontSize = 10.5.sp,
                        color = MedicalOnSurfaceVariant
                    )
                    Text(
                        text = "• Multi-tenant webhook (/backend/whatsapp-webhook) routes each clinic automatically by Phone Number ID — zero vendor WhatsApp needed",
                        fontSize = 10.5.sp,
                        color = MedicalOnSurfaceVariant
                    )
                }
            }
        }

        // Immutable Audit Trail
        item {
            Text(
                text = "Immutable Audit Trail (${auditLogs.size} Events)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MedicalOnSurface
            )
        }

        items(auditLogs) { log ->
            Surface(
                color = MedicalSurface,
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = log.action,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = log.timestamp,
                            fontSize = 9.sp,
                            color = MedicalOnSurfaceVariant
                        )
                    }
                    Text(
                        text = "${log.userName} (${log.userRole}): ${log.details}",
                        fontSize = 11.sp,
                        color = MedicalOnSurface
                    )
                }
            }
        }
    }

    if (showManualDialog) {
        ClinicManualDialog(onDismiss = { showManualDialog = false })
    }
}

@Composable
fun ClinicManualDialog(onDismiss: () -> Unit) {
    var selectedSection by remember { mutableStateOf(0) }
    val sections = listOf("1. Workflow", "2. Patient Desk", "3. Staff Roles", "4. Universal")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ClinicOS AI — Staff Manual",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "Clinic Management Operations Guide",
                        fontSize = 11.sp,
                        color = MedicalOnSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sections.forEachIndexed { idx, label ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selectedSection == idx) NavyPrimary else MedicalSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedSection = idx }
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = if (selectedSection == idx) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedSection == idx) Color.White else MedicalOnSurface,
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedSection) {
                        0 -> {
                            val steps = listOf(
                                Triple("1. Register Patient", "Patients Tab", "Capture Name, Phone & Known Allergies -> auto-assigns UHID."),
                                Triple("2. Queue & Slot Booking", "Queue Tab", "Book doctor slot (double-booking prevented) -> generate Token."),
                                Triple("3. Waiting Check-In", "Queue Tab", "Mark patient Waiting on arrival; Doctor taps 'Call In' when ready."),
                                Triple("4. EMR & Voice Dictation", "EMR Tab", "Enter vitals, dictate/type SOAP, prescribe medicines & digitally sign."),
                                Triple("5. Billing & UPI", "Billing Tab", "Auto-drafted bill collects cash/UPI/card with idempotent receipt."),
                                Triple("6. WhatsApp & Follow-Up", "Rx / Desk", "Share A4 PDF or formatted WhatsApp summary directly to patient phone.")
                            )
                            items(steps) { (title, screen, desc) ->
                                Card(
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                            Text(screen, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MedicalTeal)
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(desc, fontSize = 11.sp, color = MedicalOnSurface)
                                    }
                                }
                            }
                        }
                        1 -> {
                            val itemsInfo = listOf(
                                "How patients get their details" to "Patients do NOT need to log in. When a patient calls or messages the clinic, staff open Patients -> tap the patient card -> open Patient 360° Desk.",
                                "1-Tap Share Rx PDF or WhatsApp" to "Inside Patient 360° Desk, staff view all past Prescriptions, Visits & Bills and tap Call, Share PDF, Print, or WhatsApp Bill immediately.",
                                "Privacy & Safety" to "Clinical records stay under clinic staff access control (Doctor, Receptionist, Accountant, Pharmacist, Owner)."
                            )
                            items(itemsInfo) { (t, d) ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(t, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MedicalTeal)
                                        Text(d, fontSize = 10.5.sp, color = MedicalOnSurface)
                                    }
                                }
                            }
                        }
                        2 -> {
                            val roles = listOf(
                                "Doctor (MD/BDS)" to "Full clinical access: Vitals, SOAP notes, Rx sign-off, Dental chart, plus solo-clinic billing.",
                                "Receptionist" to "Front desk: Register patients, book slots, manage queue, look up Patient 360° Desk & collect counter bills.",
                                "Accountant" to "Cashier access: Invoices, UPI/Cash/Card settlements, idempotent receipts & financial audit.",
                                "Pharmacist" to "Inventory management: FEFO stock batches, expiry tracking and dispensing.",
                                "Clinic Owner" to "Full access: Clinic specialty profile, consultation fee setup, multi-branch & audit trail."
                            )
                            items(roles) { (role, perm) ->
                                Card(
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(role, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                        Text(perm, fontSize = 10.5.sp, color = MedicalOnSurface)
                                    }
                                }
                            }
                        }
                        3 -> {
                            val faqs = listOf(
                                "How does it work for ANY clinic?" to "Open Clinic Setup & RBAC -> choose your specialty preset (General, Dental, Pediatrics, Gynae, Derma, Ortho, Polyclinic) and toggle Dental/Pharmacy modules.",
                                "Does WhatsApp really send?" to "Tapping WhatsApp or wa.me opens real WhatsApp pre-filled to the patient's mobile number. Automated cloud outbox stays in Demo Mode until Meta WABA credentials are added."
                            )
                            items(faqs) { (q, a) ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(q, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = ClinicalAmber)
                                        Text(a, fontSize = 10.5.sp, color = MedicalOnSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text("Close Manual")
            }
        }
    )
}
