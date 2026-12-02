package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.ClinicSpecialtyProfile
import com.example.data.models.ClinicTenant
import com.example.ui.theme.*

@Composable
fun OnboardingWizardScreen(
    tenant: ClinicTenant,
    onCompleteSetup: (ClinicTenant) -> Unit,
    onSkip: () -> Unit
) {
    var step by remember { mutableStateOf(1) }

    var clinicName by remember(tenant.id) { mutableStateOf(if (tenant.name == "My Clinic") "" else tenant.name) }
    var city by remember(tenant.id) { mutableStateOf(tenant.city) }
    var phone by remember(tenant.id) { mutableStateOf(tenant.phone) }
    var selectedProfile by remember(tenant.id) { mutableStateOf(tenant.clinicProfile) }

    var queueEnabled by remember { mutableStateOf(tenant.queueModuleEnabled) }
    var aiEmrEnabled by remember { mutableStateOf(tenant.aiEmrModuleEnabled) }
    var dentalEnabled by remember { mutableStateOf(selectedProfile.defaultDentalEnabled) }
    var pharmacyEnabled by remember { mutableStateOf(selectedProfile.defaultPharmacyEnabled) }
    var billingEnabled by remember { mutableStateOf(tenant.billingModuleEnabled) }
    var whatsappEnabled by remember { mutableStateOf(tenant.whatsappModuleEnabled) }

    var soloPractice by remember { mutableStateOf(tenant.soloPractice) }
    var consultFee by remember { mutableStateOf(tenant.defaultConsultationFee.toInt().toString()) }
    var upiVpa by remember { mutableStateOf(tenant.upiVpa) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NavyPrimary, Color(0xFF103A5C), MedicalBackground)
                )
            )
            .systemBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MedicalTealContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NavyPrimary)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("60-Second Clinic Setup", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = NavyPrimary)
                            Text("Step $step of 3 • Customise only what you need", fontSize = 11.5.sp, color = MedicalOnSurfaceVariant)
                        }
                    }
                    TextButton(onClick = onSkip) {
                        Text("Skip", fontSize = 12.sp, color = MedicalOnSurfaceVariant)
                    }
                }

                LinearProgressIndicator(
                    progress = { step / 3f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                    color = MedicalTeal,
                    trackColor = MedicalSurfaceVariant
                )

                when (step) {
                    1 -> {
                        Text("1. Clinic Identity & Specialty", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        OutlinedTextField(
                            value = clinicName,
                            onValueChange = { clinicName = it },
                            label = { Text("Clinic / Hospital Name *") },
                            placeholder = { Text("e.g. Sharma Care Clinic") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text("City") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Clinic Phone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text("Select Clinic Specialty:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MedicalOnSurface)
                        ClinicSpecialtyProfile.entries.forEach { profile ->
                            val selected = selectedProfile == profile
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) NavyPrimaryContainer else MedicalSurfaceVariant,
                                border = if (selected) BorderStroke(1.5.dp, NavyPrimary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedProfile = profile
                                        dentalEnabled = profile.defaultDentalEnabled
                                        pharmacyEnabled = profile.defaultPharmacyEnabled
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = profile.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = NavyPrimary
                                    )
                                    if (selected) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        Text("2. Pick Only What You Need", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Text(
                            "Disabled modules are completely hidden from your menus to keep the app clean and fast.",
                            fontSize = 12.sp,
                            color = MedicalOnSurfaceVariant
                        )
                        ModuleToggleRow(Icons.Default.ConfirmationNumber, "OPD Queue & Tokens", "Walk-in tokens, waiting list & slot booking", queueEnabled) { queueEnabled = it }
                        ModuleToggleRow(Icons.Default.Psychology, "AI Clinical EMR & Rx", "Voice/text dictation to SOAP, ICD-10 & Rx", aiEmrEnabled) { aiEmrEnabled = it }
                        ModuleToggleRow(Icons.Default.Healing, "Dental 32-FDI Chart", "Interactive odontogram & tooth procedures", dentalEnabled) { dentalEnabled = it }
                        ModuleToggleRow(Icons.Default.Inventory2, "In-House Pharmacy & Stock", "Medicine stock, batch & expiry tracking", pharmacyEnabled) { pharmacyEnabled = it }
                        ModuleToggleRow(Icons.Default.ReceiptLong, "Billing, GST & UPI Receipts", "Cash/UPI invoices & payment ledger", billingEnabled) { billingEnabled = it }
                        ModuleToggleRow(Icons.Default.Chat, "WhatsApp Recalls & Bot", "Direct wa.me sharing & Cloud API bot", whatsappEnabled) { whatsappEnabled = it }
                    }
                    3 -> {
                        Text("3. Team Mode & Consultation Fee", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (soloPractice) NavyPrimaryContainer else MedicalSurfaceVariant,
                                border = if (soloPractice) BorderStroke(1.5.dp, NavyPrimary) else null,
                                modifier = Modifier.weight(1f).clickable { soloPractice = true }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = NavyPrimary)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Solo Doctor", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                                    Text("Minimal UI without staff switcher", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (!soloPractice) NavyPrimaryContainer else MedicalSurfaceVariant,
                                border = if (!soloPractice) BorderStroke(1.5.dp, NavyPrimary) else null,
                                modifier = Modifier.weight(1f).clickable { soloPractice = false }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = NavyPrimary)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Clinic Team", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                                    Text("Multi-doctor, reception & billing roles", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = consultFee,
                            onValueChange = { consultFee = it },
                            label = { Text("Default Consultation Fee (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = upiVpa,
                            onValueChange = { upiVpa = it },
                            label = { Text("Clinic UPI ID (Optional)") },
                            placeholder = { Text("e.g. myclinic@okicici") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (step > 1) {
                        OutlinedButton(
                            onClick = { step -= 1 },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (step < 3) {
                                step += 1
                            } else {
                                onCompleteSetup(
                                    tenant.copy(
                                        name = clinicName.trim().ifBlank { tenant.name.ifBlank { "My Clinic" } },
                                        city = city.trim(),
                                        phone = phone.trim(),
                                        clinicProfile = selectedProfile,
                                        queueModuleEnabled = queueEnabled,
                                        aiEmrModuleEnabled = aiEmrEnabled,
                                        dentalModuleEnabled = dentalEnabled,
                                        pharmacyModuleEnabled = pharmacyEnabled,
                                        billingModuleEnabled = billingEnabled,
                                        whatsappModuleEnabled = whatsappEnabled,
                                        soloPractice = soloPractice,
                                        defaultConsultationFee = consultFee.toDoubleOrNull() ?: tenant.defaultConsultationFee,
                                        upiVpa = upiVpa.trim(),
                                        onboardingCompleted = true
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.5f).height(48.dp)
                    ) {
                        Text(
                            text = if (step < 3) "Continue" else "Launch My Clinic",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MedicalSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NavyPrimary)
                Text(subtitle, fontSize = 11.sp, color = MedicalOnSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
