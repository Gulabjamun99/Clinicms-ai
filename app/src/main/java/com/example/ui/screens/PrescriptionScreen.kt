package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.Prescription
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicNavScreen
import com.example.ui.viewmodel.ClinicViewModel
import com.example.util.ClinicPrintService

@Composable
fun PrescriptionScreen(viewModel: ClinicViewModel) {
    val prescriptions by viewModel.visiblePrescriptions.collectAsState()
    val patients by viewModel.visiblePatients.collectAsState()
    val tenant by viewModel.repository.currentTenant.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val context = LocalContext.current

    var selectedRxNumber by remember { mutableStateOf<String?>(null) }
    val activeRx = prescriptions.find { it.rxNumber == selectedRxNumber } ?: prescriptions.firstOrNull()

    if (activeRx == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MedicalBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(MedicalTealContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Medication,
                            contentDescription = null,
                            tint = MedicalTeal,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No Prescriptions Generated Yet",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Complete an EMR consultation and obtain doctor digital attestation to generate official PDF & WhatsApp prescriptions.",
                        fontSize = 12.sp,
                        color = MedicalOnSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.navigateTo(ClinicNavScreen.CONSULTATION) },
                        colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Start Consultation & Issue Rx", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Prescriptions Selector Strip if multiple
        if (prescriptions.size > 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rx History: ",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(prescriptions) { rx ->
                            val isSelected = rx.rxNumber == activeRx.rxNumber
                            Surface(
                                color = if (isSelected) NavyPrimary else Color.White,
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) NavyPrimary else ClinicalBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedRxNumber = rx.rxNumber }
                            ) {
                                Text(
                                    text = "${rx.rxNumber} (${rx.patientName.split(" ").first()})",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else MedicalOnSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Actions toolbar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (language == "hi") "डिजिटल दवा पर्ची (Rx)" else "Prescription Document (Rx)",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "Official A4 clinical document • Doctor Verified",
                        fontSize = 11.sp,
                        color = MedicalOnSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // WhatsApp Share (Real patient phone + standalone Rx summary)
                    Button(
                        onClick = {
                            val patPhone = patients.find { it.id == activeRx.patientId }?.phone.orEmpty()
                            val waMsg = com.example.util.WhatsAppAdapter.formatPrescriptionMessage(activeRx, tenant)
                            try {
                                val intent = com.example.util.WhatsAppAdapter.createClickToChatIntent(patPhone, waMsg)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Rx WhatsApp", waMsg))
                                viewModel.setUserMessage("Copied formatted Rx for ${activeRx.patientName} to clipboard.")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("whatsapp_share_rx_button")
                    ) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Share PDF
                    OutlinedButton(
                        onClick = {
                            ClinicPrintService.sharePrescriptionPdf(context, activeRx, tenant)
                        },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("share_pdf_rx_button")
                    ) {
                        Icon(imageVector = Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Print / PDF Button via Android PrintManager
                    FilledTonalButton(
                        onClick = {
                            ClinicPrintService.printPrescription(context, activeRx, tenant)
                        },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("print_rx_button")
                    ) {
                        Icon(imageVector = Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Print A4", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Next Step (Step 4 -> Step 5): Collect Cash Bill CTA
        item {
            Surface(
                color = EmeraldContainer,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldHealth.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (language == "hi") "पर्ची तैयार! अगला कदम (Step 5):" else "Rx Ready! Next Step (Step 5):",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDark
                        )
                        Text(
                            text = if (language == "hi") "${activeRx.patientName} का कैश बिल बनाएं / लें" else "Collect Cash consultation fee for ${activeRx.patientName}",
                            fontSize = 10.5.sp,
                            color = NavyPrimary
                        )
                    }
                    Button(
                        onClick = { viewModel.proceedFromRxToBilling(activeRx) },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("rx_next_to_billing_button")
                    ) {
                        Text(
                            text = if (language == "hi") "5. कैश बिल →" else "Collect Cash →",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Print-Ready A4 Document Sheet
        item {
            Card(
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ClinicalBorder, RoundedCornerShape(8.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Clinic Letterhead
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tenant.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = NavyPrimary
                            )
                            Text(
                                text = tenant.tagline,
                                fontSize = 10.sp,
                                color = MedicalTeal,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = tenant.address,
                                fontSize = 10.sp,
                                color = MedicalOnSurfaceVariant
                            )
                            Text(
                                text = "Phone: ${tenant.phone} | Reg: ${tenant.registrationNo}",
                                fontSize = 10.sp,
                                color = MedicalOnSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = activeRx.doctorName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Text(
                                text = activeRx.doctorQualifications,
                                fontSize = 10.sp,
                                color = MedicalOnSurfaceVariant
                            )
                            Text(
                                text = "Council Reg: ${activeRx.doctorCouncilRegNo}",
                                fontSize = 10.sp,
                                color = MedicalTeal,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Date: ${activeRx.date}",
                                fontSize = 10.sp,
                                color = MedicalOnSurfaceVariant
                            )
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 12.dp), color = NavyPrimary, thickness = 2.dp)

                    // Patient Meta Box
                    Surface(
                        color = MedicalSurfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Patient: ${activeRx.patientName}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "UHID: ${activeRx.patientUhid}",
                                    fontSize = 11.sp,
                                    color = MedicalOnSurfaceVariant
                                )
                            }
                            Column {
                                Text(
                                    text = "Age / Gender: ${activeRx.patientAgeGender}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Rx ID: ${activeRx.rxNumber}",
                                    fontSize = 11.sp,
                                    color = MedicalOnSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Clinical Diagnosis & Vitals
                    Text(
                        text = "Clinical Diagnosis: ${activeRx.diagnosis}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "Vitals: ${activeRx.vitalsSummary}",
                        fontSize = 10.sp,
                        color = MedicalOnSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Rx Symbol & Medicines List
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "℞",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = MedicalTeal,
                            fontFamily = FontFamily.Serif
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "PRESCRIPTION MEDICATIONS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Medicines Table Header
                    Surface(color = NavyPrimaryContainer, shape = RoundedCornerShape(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(text = "Medicine & Generic", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.5f))
                            Text(text = "Dosage & Freq", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2f))
                            Text(text = "Timing & Duration", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2f))
                        }
                    }

                    activeRx.items.forEachIndexed { index, med ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(2.5f)) {
                                Text(
                                    text = "${index + 1}. ${med.medicineName}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedicalOnSurface
                                )
                                if (med.genericName.isNotEmpty()) {
                                    Text(
                                        text = "(${med.genericName})",
                                        fontSize = 10.sp,
                                        color = MedicalOnSurfaceVariant
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(2f)) {
                                Text(text = med.dosage, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                Text(text = med.frequency, fontSize = 10.sp, color = MedicalTeal, fontWeight = FontWeight.Bold)
                            }

                            Column(modifier = Modifier.weight(2f)) {
                                Text(text = med.timing, fontSize = 11.sp, color = MedicalOnSurface)
                                Text(text = med.duration, fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                            }
                        }
                        Divider(color = ClinicalBorder, thickness = 0.5.dp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Investigations and General Advice
                    if (activeRx.investigationsAdvised.isNotEmpty()) {
                        Text(
                            text = "Investigations Advised:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        activeRx.investigationsAdvised.forEach { inv ->
                            Text(text = "• $inv", fontSize = 11.sp, color = MedicalOnSurface)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Text(
                        text = "General Instructions & Dietary Advice:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = activeRx.generalAdvice,
                        fontSize = 11.sp,
                        color = MedicalOnSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Review Date: ${activeRx.followUpDate} or earlier if symptoms aggravate.",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldHealth
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Doctor Signature & Verification Seal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Surface(
                            color = EmeraldContainer,
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldHealth)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = EmeraldHealth,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Digitally Signed & Verified",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldHealth
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = activeRx.doctorName.split(",").first(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary,
                                fontFamily = FontFamily.Cursive
                            )
                            Text(
                                text = "Signature of Medical Practitioner",
                                fontSize = 9.sp,
                                color = MedicalOnSurfaceVariant
                            )
                            Text(
                                text = "Reg No: ${activeRx.doctorCouncilRegNo}",
                                fontSize = 9.sp,
                                color = MedicalTeal
                            )
                        }
                    }
                }
            }
        }
    }
}
