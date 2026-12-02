package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.DiseaseTerminology
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiseaseLibraryScreen(viewModel: ClinicViewModel) {
    val diseases by viewModel.diseases.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedSpecialty by remember { mutableStateOf("All") }

    val specialties = listOf("All", "General", "Dental", "Pediatrics", "Dermatology", "Orthopedics", "Gynecology")

    val filteredDiseases = diseases.filter { dis ->
        (selectedSpecialty == "All" || dis.specialty.contains(selectedSpecialty, ignoreCase = true)) &&
                (searchQuery.isEmpty() ||
                        dis.nameEn.contains(searchQuery, ignoreCase = true) ||
                        dis.nameHi.contains(searchQuery, ignoreCase = true) ||
                        dis.icd10Code.contains(searchQuery, ignoreCase = true) ||
                        dis.organSystem.contains(searchQuery, ignoreCase = true))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(16.dp)
    ) {
        // Header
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
                            text = if (language == "hi") "सार्वभौमिक रोग एवं शब्दावली पुस्तकालय (WHO ICD-10)" else "Verified Clinical Terminology & Disease Library",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Official WHO ICD-10 (2019/2024 release) • Authentic Indian clinical guidelines & dosages",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Surface(
                        color = EmeraldHealth,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "WHO VERIFIED",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search by Disease Name, Hindi name, or ICD-10 code...") },
            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MedicalTeal) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("disease_search_input"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MedicalTeal,
                unfocusedContainerColor = MedicalSurface,
                focusedContainerColor = MedicalSurface
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Specialty Filter Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(specialties) { spec ->
                FilterChip(
                    selected = selectedSpecialty == spec,
                    onClick = { selectedSpecialty = spec },
                    label = { Text(spec, fontSize = 11.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filteredDiseases) { dis ->
                DiseaseCard(
                    disease = dis,
                    onImportToConsultation = { viewModel.importDiseaseToConsultation(dis) },
                    onOpenSource = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(dis.sourceUrl))
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}

@Composable
fun DiseaseCard(
    disease: DiseaseTerminology,
    onImportToConsultation: () -> Unit,
    onOpenSource: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MedicalSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = disease.nameEn,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = disease.nameHi,
                        fontSize = 13.sp,
                        color = MedicalTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Surface(
                    color = NavyPrimaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = disease.icd10Code,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NavyPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Verified source badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = EmeraldContainer,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = disease.codeSystem,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldHealth,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                if (disease.categoryBlock.isNotEmpty()) {
                    Surface(
                        color = MedicalSurfaceVariant,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = disease.categoryBlock,
                            fontSize = 9.5.sp,
                            color = MedicalOnSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (disease.whoChapter.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = disease.whoChapter,
                    fontSize = 10.5.sp,
                    color = MedicalOnSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Specialty: ${disease.specialty} • System: ${disease.organSystem}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MedicalOnSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Common Symptoms: ${disease.commonSymptoms.joinToString(", ")}",
                fontSize = 11.sp,
                color = MedicalOnSurface
            )

            if (disease.clinicalGuideline.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = MedicalBackground,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "Verified Clinical Guideline:",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Text(
                            text = disease.clinicalGuideline,
                            fontSize = 11.sp,
                            color = MedicalOnSurface
                        )
                        if (disease.standardDosageRecommendation.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Standard Pharmacopoeia Dosing: ${disease.standardDosageRecommendation}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MedicalTeal
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Recommended Investigations: ${disease.recommendedInvestigations.joinToString(" • ")}",
                fontSize = 11.sp,
                color = MedicalTeal,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Action buttons: Import to Consultation & Source link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onOpenSource,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(imageVector = Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = MedicalTeal)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WHO Browser", fontSize = 11.sp, color = MedicalTeal)
                }

                Button(
                    onClick = onImportToConsultation,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("import_disease_button_${disease.icd10Code}")
                ) {
                    Icon(imageVector = Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import to EMR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
