package com.example.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.DentalToothRecord
import com.example.data.models.ToothCondition
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DentalOdontogramScreen(viewModel: ClinicViewModel) {
    val dentalRecords by viewModel.dentalRecords.collectAsState()
    val patient by viewModel.selectedPatient.collectAsState()
    val allPatients by viewModel.patients.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()

    var selectedToothNumber by remember { mutableStateOf(46) }
    val currentRecord = dentalRecords[selectedToothNumber] ?: DentalToothRecord(selectedToothNumber)

    var showEditToothDialog by remember { mutableStateOf(false) }

    val totalEstimate = dentalRecords.values.sumOf { it.estimatedCost }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Patient Switcher Strip
        if (allPatients.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allPatients) { pat ->
                        val isSel = pat.id == patient?.id
                        FilterChip(
                            selected = isSel,
                            onClick = { viewModel.selectPatient(pat) },
                            label = { Text(pat.name.split(" ").first(), fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Header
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == "hi") "डेंटल ओडोंटोग्राम चार्ट (FDI)" else "Interactive Dental Odontogram",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Patient: ${patient?.name ?: "No patient selected"} (${patient?.uhid ?: "-"})",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        Surface(
                            color = MedicalTeal,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text("Treatment Est.", fontSize = 9.sp, color = Color.White.copy(alpha = 0.8f))
                                Text("₹${totalEstimate.toInt()}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "32 Permanent Teeth (FDI Two-Digit Notation: 11-48). Chart is saved per patient.",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
        }

        // Visual Dental Quadrants Chart (FDI System)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "UPPER ARCH (Maxillary)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Upper Arch: Q1 (18-11) and Q2 (21-28)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Quadrant 1 (Upper Right 18-11)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Q1: Upper Right", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(listOf(18, 17, 16, 15, 14, 13, 12, 11)) { tNum ->
                                    val rec = dentalRecords[tNum] ?: DentalToothRecord(tNum)
                                    ToothPill(
                                        toothNumber = tNum,
                                        record = rec,
                                        isSelected = selectedToothNumber == tNum,
                                        onClick = { selectedToothNumber = tNum }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Quadrant 2 (Upper Left 21-28)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Q2: Upper Left", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(listOf(21, 22, 23, 24, 25, 26, 27, 28)) { tNum ->
                                    val rec = dentalRecords[tNum] ?: DentalToothRecord(tNum)
                                    ToothPill(
                                        toothNumber = tNum,
                                        record = rec,
                                        isSelected = selectedToothNumber == tNum,
                                        onClick = { selectedToothNumber = tNum }
                                    )
                                }
                            }
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 12.dp), color = ClinicalBorder)

                    Text(
                        text = "LOWER ARCH (Mandibular)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Lower Arch: Q4 (48-41) and Q3 (31-38)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Quadrant 4 (Lower Right 48-41)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Q4: Lower Right", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(listOf(48, 47, 46, 45, 44, 43, 42, 41)) { tNum ->
                                    val rec = dentalRecords[tNum] ?: DentalToothRecord(tNum)
                                    ToothPill(
                                        toothNumber = tNum,
                                        record = rec,
                                        isSelected = selectedToothNumber == tNum,
                                        onClick = { selectedToothNumber = tNum }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Quadrant 3 (Lower Left 31-38)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Q3: Lower Left", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(listOf(31, 32, 33, 34, 35, 36, 37, 38)) { tNum ->
                                    val rec = dentalRecords[tNum] ?: DentalToothRecord(tNum)
                                    ToothPill(
                                        toothNumber = tNum,
                                        record = rec,
                                        isSelected = selectedToothNumber == tNum,
                                        onClick = { selectedToothNumber = tNum }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tooth Detail & Treatment Plan Editor
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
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
                                    .background(Color(currentRecord.condition.colorHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#$selectedToothNumber",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Tooth #$selectedToothNumber (${getToothAnatomicalName(selectedToothNumber)})",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedicalOnSurface
                                )
                                Text(
                                    text = "Status: ${currentRecord.condition.displayName}",
                                    fontSize = 12.sp,
                                    color = Color(currentRecord.condition.colorHex),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            color = MedicalSurfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Est: ₹${currentRecord.estimatedCost.toInt()}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text("Change Tooth Condition:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))

                    // Condition Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToothCondition.values().take(4).forEach { cond ->
                            FilterChip(
                                selected = currentRecord.condition == cond,
                                onClick = {
                                    val defaultPlan = when (cond) {
                                        ToothCondition.CARIES -> "Deep Caries - RCT Access Opening"
                                        ToothCondition.RCT -> "Root Canal Treatment + Crown"
                                        ToothCondition.FILLING -> "Composite Light-Cure Restoration"
                                        else -> ""
                                    }
                                    val defaultCost = when (cond) {
                                        ToothCondition.CARIES, ToothCondition.RCT -> 4500.0
                                        ToothCondition.FILLING -> 1500.0
                                        ToothCondition.CROWN -> 5000.0
                                        ToothCondition.IMPLANT -> 25000.0
                                        else -> 0.0
                                    }
                                    viewModel.updateToothCondition(
                                        toothNumber = selectedToothNumber,
                                        condition = cond,
                                        surfaces = listOf("Occlusal"),
                                        procedurePlan = defaultPlan,
                                        estimatedCost = defaultCost,
                                        notes = currentRecord.notes
                                    )
                                },
                                label = { Text(cond.displayName.split("/").first().trim(), fontSize = 10.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToothCondition.values().drop(4).forEach { cond ->
                            FilterChip(
                                selected = currentRecord.condition == cond,
                                onClick = {
                                    val defaultPlan = when (cond) {
                                        ToothCondition.CROWN -> "Zirconia High Strength Crown"
                                        ToothCondition.IMPLANT -> "Titanium Dental Implant Placement"
                                        ToothCondition.MISSING -> "Surgically extracted"
                                        else -> "Clinical procedure planned"
                                    }
                                    val defaultCost = when (cond) {
                                        ToothCondition.CROWN -> 6000.0
                                        ToothCondition.IMPLANT -> 28000.0
                                        else -> 0.0
                                    }
                                    viewModel.updateToothCondition(
                                        toothNumber = selectedToothNumber,
                                        condition = cond,
                                        surfaces = listOf("Occlusal"),
                                        procedurePlan = defaultPlan,
                                        estimatedCost = defaultCost,
                                        notes = currentRecord.notes
                                    )
                                },
                                label = { Text(cond.displayName.split("/").first().trim(), fontSize = 10.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (currentRecord.procedurePlan.isNotEmpty()) {
                        Surface(
                            color = MedicalTealContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Planned Dental Treatment:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedicalTealOnContainer
                                )
                                Text(
                                    text = currentRecord.procedurePlan,
                                    fontSize = 12.sp,
                                    color = MedicalOnSurface
                                )
                                if (currentRecord.notes.isNotEmpty()) {
                                    Text(
                                        text = "Clinical Notes: ${currentRecord.notes}",
                                        fontSize = 11.sp,
                                        color = MedicalOnSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = { showEditToothDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit Procedure Plan, Cost & Notes", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.addDentalFindingsToConsultation(
                                    toothNumber = selectedToothNumber,
                                    condition = currentRecord.condition.displayName,
                                    plan = currentRecord.procedurePlan
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copy_dental_to_consultation_button"),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(imageVector = Icons.Default.SendToMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Send to EMR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { viewModel.convertDentalPlanToInvoice() },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("convert_dental_to_invoice_button"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bill Plan (₹${totalEstimate.toInt()})", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showEditToothDialog) {
        var planInput by remember(selectedToothNumber, currentRecord) { mutableStateOf(currentRecord.procedurePlan) }
        var costInput by remember(selectedToothNumber, currentRecord) { mutableStateOf(currentRecord.estimatedCost.toInt().toString()) }
        var notesInput by remember(selectedToothNumber, currentRecord) { mutableStateOf(currentRecord.notes) }

        AlertDialog(
            onDismissRequest = { showEditToothDialog = false },
            title = { Text("Edit Tooth #$selectedToothNumber Details", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = planInput,
                        onValueChange = { planInput = it },
                        label = { Text("Procedure Plan") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = costInput,
                        onValueChange = { costInput = it },
                        label = { Text("Estimated Cost (₹)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Clinical Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateToothCondition(
                            toothNumber = selectedToothNumber,
                            condition = currentRecord.condition,
                            surfaces = currentRecord.surfaces,
                            procedurePlan = planInput,
                            estimatedCost = costInput.toDoubleOrNull() ?: currentRecord.estimatedCost,
                            notes = notesInput
                        )
                        showEditToothDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditToothDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ToothPill(
    toothNumber: Int,
    record: DentalToothRecord,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val conditionColor = Color(record.condition.colorHex)

    Surface(
        color = if (isSelected) NavyPrimary else MedicalSurfaceVariant,
        shape = RoundedCornerShape(6.dp),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, conditionColor) else null,
        modifier = Modifier
            .width(34.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(conditionColor)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$toothNumber",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else MedicalOnSurface
            )
        }
    }
}

fun getToothAnatomicalName(number: Int): String {
    return when (number) {
        18, 28, 38, 48 -> "Third Molar (Wisdom Tooth)"
        17, 27, 37, 47 -> "Second Molar"
        16, 26, 36, 46 -> "First Molar"
        15, 25, 35, 45 -> "Second Premolar"
        14, 24, 34, 44 -> "First Premolar"
        13, 23, 33, 43 -> "Canine / Cuspid"
        12, 22, 32, 42 -> "Lateral Incisor"
        11, 21, 31, 41 -> "Central Incisor"
        else -> "Permanent Tooth"
    }
}
