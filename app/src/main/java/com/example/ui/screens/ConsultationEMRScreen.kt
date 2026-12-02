package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.models.*
import com.example.ui.components.AllergyAlertBanner
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicNavScreen
import com.example.ui.viewmodel.ClinicViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConsultationEMRScreen(viewModel: ClinicViewModel) {
    val patientState by viewModel.selectedPatient.collectAsState()
    val allPatients by viewModel.visiblePatients.collectAsState()
    val isRecording by viewModel.isRecordingAudio.collectAsState()
    val dictationText by viewModel.dictationText.collectAsState()
    val aiUiState by viewModel.aiUiState.collectAsState()
    val aiSuggestion by viewModel.aiSuggestion.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val currentUser by viewModel.repository.currentUser.collectAsState()
    val context = LocalContext.current

    val selectedTemplate by viewModel.selectedTemplate.collectAsState()
    val draftChiefComplaints by viewModel.draftChiefComplaints.collectAsState()
    val draftExamNotes by viewModel.draftExamNotes.collectAsState()
    val draftDiagnosis by viewModel.consultationDiagnosis.collectAsState()
    val draftIcd10 by viewModel.draftIcd10.collectAsState()
    val draftInvestigations by viewModel.draftInvestigations.collectAsState()
    val draftAdvice by viewModel.draftAdvice.collectAsState()
    val draftPrescriptionItems by viewModel.draftPrescriptionItems.collectAsState()
    val draftVitals by viewModel.draftVitals.collectAsState()
    val draftFollowUpDays by viewModel.draftFollowUpDays.collectAsState()
    val historyReuseMessage by viewModel.historyReuseMessage.collectAsState()

    var activeStep by remember { mutableStateOf(0) } // 0 = Vitals & History, 1 = Voice AI & SOAP, 2 = Rx Builder, 3 = Sign & Issue
    var showAddMedicineDialog by remember { mutableStateOf(false) }
    var doctorAttestationChecked by remember { mutableStateOf(false) }
    var newInvestigationInput by remember { mutableStateOf("") }
    var speechStatusHint by remember { mutableStateOf<String?>(null) }

    // Local string states synced to selected patient's vitals for smooth typing
    var bpSysStr by remember(patientState?.id, draftVitals.bpSystolic) { mutableStateOf(draftVitals.bpSystolic.toString()) }
    var bpDiaStr by remember(patientState?.id, draftVitals.bpDiastolic) { mutableStateOf(draftVitals.bpDiastolic.toString()) }
    var pulseStr by remember(patientState?.id, draftVitals.pulseRate) { mutableStateOf(draftVitals.pulseRate.toString()) }
    var spo2Str by remember(patientState?.id, draftVitals.spO2) { mutableStateOf(draftVitals.spO2.toString()) }
    var tempStr by remember(patientState?.id, draftVitals.temperatureFahrenheit) { mutableStateOf(draftVitals.temperatureFahrenheit.toString()) }
    var weightStr by remember(patientState?.id, draftVitals.weightKg) { mutableStateOf(draftVitals.weightKg.toString()) }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                speechStatusHint = "Listening... speak symptoms clearly."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                viewModel.setRecordingAudio(false)
            }
            override fun onError(error: Int) {
                viewModel.setRecordingAudio(false)
                speechStatusHint = "Speech recognition unavailable or no audio heard. Type below or try a sample."
            }
            override fun onResults(results: Bundle?) {
                viewModel.setRecordingAudio(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    viewModel.updateDictationText(spoken)
                    viewModel.analyzeDictationWithAi(spoken)
                    speechStatusHint = "Voice transcript captured — structuring with Gemini AI..."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    viewModel.updateDictationText(partial)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startVoiceRecognition() {
        if (speechRecognizer == null) {
            viewModel.setRecordingAudio(false)
            speechStatusHint = "Device SpeechRecognizer unavailable (emulator). Type notes or tap 'Sample' below."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == "hi") "hi-IN" else "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        viewModel.setRecordingAudio(true)
        speechRecognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecognition()
        } else {
            viewModel.setRecordingAudio(false)
            speechStatusHint = "Microphone permission denied. Please type clinical notes or use quick templates."
        }
    }

    val currentPat = patientState ?: allPatients.firstOrNull()

    if (currentPat == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MedicalBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.PersonSearch,
                    contentDescription = null,
                    tint = MedicalTeal,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No Patients Registered in Clinic",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MedicalOnSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { viewModel.navigateTo(ClinicNavScreen.PATIENTS) },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Text("Register New Patient")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // --- 1. Quick Patient Switcher Strip ---
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SELECT PATIENT IN CABIN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedicalOnSurfaceVariant,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "${allPatients.size} Registered",
                        fontSize = 11.sp,
                        color = MedicalTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allPatients) { pat ->
                        val isSelected = pat.id == currentPat.id
                        Surface(
                            color = if (isSelected) NavyPrimary else Color.White,
                            shape = RoundedCornerShape(20.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) NavyPrimary else ClinicalBorder
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { viewModel.selectPatient(pat) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MedicalTealLight else NavyPrimaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pat.name.take(1),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) NavyPrimary else MedicalOnSurface
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = pat.name,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else MedicalOnSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- 2. Active Patient Header Card ---
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = currentPat.name.take(2).uppercase(),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = currentPat.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${currentPat.uhid} • ${currentPat.age} Y / ${currentPat.gender} • Blood: ${currentPat.bloodGroup}",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Surface(
                            color = MedicalTeal,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "EMR CABIN",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (currentPat.allergies.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        AllergyAlertBanner(allergies = currentPat.allergies)
                    }
                }
            }
        }

        // --- 3. 4-Step Consultation Tabs ---
        item {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val steps = listOf(
                        "1. Vitals",
                        "2. AI Notes",
                        "3. Medicines",
                        "4. Sign & Rx"
                    )

                    steps.forEachIndexed { index, title ->
                        val isCurrent = activeStep == index
                        Surface(
                            color = if (isCurrent) NavyPrimary else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { activeStep = index }
                        ) {
                            Text(
                                text = title,
                                fontSize = 10.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCurrent) Color.White else MedicalOnSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // --- STEP 0: Editable Vitals, Follow-up & History ---
        if (activeStep == 0) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Patient Vitals (Editable)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Surface(
                                color = MedicalTealContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "BMI ${String.format(Locale.US, "%.1f", draftVitals.bmi)}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MedicalTeal,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = bpSysStr,
                                onValueChange = { s ->
                                    bpSysStr = s
                                    s.toIntOrNull()?.let { viewModel.updateVitals(draftVitals.copy(bpSystolic = it)) }
                                },
                                label = { Text("BP Sys", fontSize = 10.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("vital_bp_sys_input")
                            )
                            OutlinedTextField(
                                value = bpDiaStr,
                                onValueChange = { s ->
                                    bpDiaStr = s
                                    s.toIntOrNull()?.let { viewModel.updateVitals(draftVitals.copy(bpDiastolic = it)) }
                                },
                                label = { Text("BP Dia", fontSize = 10.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("vital_bp_dia_input")
                            )
                            OutlinedTextField(
                                value = pulseStr,
                                onValueChange = { s ->
                                    pulseStr = s
                                    s.toIntOrNull()?.let { viewModel.updateVitals(draftVitals.copy(pulseRate = it)) }
                                },
                                label = { Text("Pulse", fontSize = 10.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("vital_pulse_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = spo2Str,
                                onValueChange = { s ->
                                    spo2Str = s
                                    s.toIntOrNull()?.let { viewModel.updateVitals(draftVitals.copy(spO2 = it)) }
                                },
                                label = { Text("SpO2 %", fontSize = 10.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("vital_spo2_input")
                            )
                            OutlinedTextField(
                                value = tempStr,
                                onValueChange = { s ->
                                    tempStr = s
                                    s.toDoubleOrNull()?.let { viewModel.updateVitals(draftVitals.copy(temperatureFahrenheit = it)) }
                                },
                                label = { Text("Temp °F", fontSize = 10.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("vital_temp_input")
                            )
                            OutlinedTextField(
                                value = weightStr,
                                onValueChange = { s ->
                                    weightStr = s
                                    s.toDoubleOrNull()?.let { viewModel.updateVitals(draftVitals.copy(weightKg = it)) }
                                },
                                label = { Text("Wt (kg)", fontSize = 10.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("vital_weight_input")
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(imageVector = Icons.Default.HistoryEdu, contentDescription = null, tint = NavyPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Longitudinal Patient History",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                    Text(
                                        text = "Import chronic conditions, ongoing meds & allergies",
                                        fontSize = 11.sp,
                                        color = MedicalOnSurfaceVariant
                                    )
                                }
                            }

                            Button(
                                onClick = { viewModel.reusePatientHistory() },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("reuse_patient_history_button")
                            ) {
                                Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reuse History", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (historyReuseMessage != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = EmeraldContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "✓ $historyReuseMessage",
                                    fontSize = 11.sp,
                                    color = EmeraldDark,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { activeStep = 1 },
                            colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Next: Voice Dictation & SOAP Notes →", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // --- STEP 1: Real SpeechRecognizer Voice Dictation & SOAP Notes ---
        if (activeStep == 1) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MedicalTeal.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(imageVector = Icons.Default.GraphicEq, contentDescription = null, tint = MedicalTeal)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (language == "hi") "वॉयस डिक्टेशन एवं क्लिनिकल ड्राफ्ट" else "Voice Dictation & Clinical Parser",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                    Text(
                                        text = "Android SpeechRecognizer (EN / HI) • On-device SOAP builder",
                                        fontSize = 11.sp,
                                        color = MedicalOnSurfaceVariant
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (isRecording) {
                                        speechRecognizer?.stopListening()
                                        viewModel.setRecordingAudio(false)
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            startVoiceRecognition()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isRecording) ClinicalRed else MedicalTeal)
                                    .testTag("mic_dictation_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = "Toggle Microphone Dictation",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        if (speechStatusHint != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = speechStatusHint!!,
                                fontSize = 10.5.sp,
                                color = if (isRecording) ClinicalRed else MedicalTeal,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = dictationText,
                            onValueChange = { viewModel.updateDictationText(it) },
                            label = { Text("Clinical Dictation / Doctor Note") },
                            placeholder = { Text("Tap mic to speak or type complaints (e.g. fever 3 days, dry cough, 100.2F)") },
                            modifier = Modifier.fillMaxWidth().testTag("dictation_input"),
                            minLines = 2
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { viewModel.analyzeDictationWithAi(dictationText) },
                                enabled = dictationText.isNotBlank() && aiUiState !is com.example.ui.viewmodel.AsyncUiState.Loading,
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1.3f).testTag("gemini_structure_button")
                            ) {
                                if (aiUiState is com.example.ui.viewmodel.AsyncUiState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gemini AI...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Structure with Gemini AI", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    if (dictationText.isNotBlank()) {
                                        viewModel.processDictation(dictationText)
                                    }
                                },
                                enabled = dictationText.isNotBlank(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).testTag("offline_parse_button")
                            ) {
                                Text("Offline Parser", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        when (val state = aiUiState) {
                            is com.example.ui.viewmodel.AsyncUiState.Success -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = EmeraldContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (aiSuggestion?.isCloudGemini == true) {
                                            "✓ Gemini 3.8 Flash Cloud AI: ${state.message}"
                                        } else {
                                            "✓ ${state.message}"
                                        },
                                        fontSize = 11.sp,
                                        color = EmeraldDark,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            is com.example.ui.viewmodel.AsyncUiState.Error -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = ClinicalRedContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "⚠ ${state.errorMessage} — You can edit SOAP manually or tap 'Offline Parser'.",
                                        fontSize = 11.sp,
                                        color = ClinicalRed,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            else -> {}
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Specialty Clinical Template:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(SpecialtyTemplates.allTemplates) { tpl ->
                                val isSelected = selectedTemplate.id == tpl.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.selectSpecialtyTemplate(tpl) },
                                    label = { Text(tpl.specialty, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("template_${tpl.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Editable SOAP Fields
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Clinical Notes (SOAP)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = draftChiefComplaints,
                            onValueChange = { viewModel.updateChiefComplaints(it) },
                            label = { Text("Subjective (Chief Complaints & Duration)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chief_complaints_input"),
                            minLines = 2
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = draftExamNotes,
                            onValueChange = { viewModel.updateExamNotes(it) },
                            label = { Text("Objective (Examination & Vitals Findings)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draftDiagnosis,
                                onValueChange = { viewModel.updateDiagnosis(it, draftIcd10) },
                                label = { Text("Assessment / Diagnosis") },
                                modifier = Modifier.weight(2f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = draftIcd10,
                                onValueChange = { viewModel.updateDiagnosis(draftDiagnosis, it) },
                                label = { Text("ICD-10") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { activeStep = 2 },
                            colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Next: Medicines, Tests & Follow-Up →", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // --- STEP 2: Rx Builder, Investigations & Follow-Up ---
        if (activeStep == 2) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prescribed Medicines (${draftPrescriptionItems.size})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )

                            Button(
                                onClick = { showAddMedicineDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("add_medicine_button")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Medicine", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Quick 1-Tap Indian Formulary Presets:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MedicalOnSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                PresetChip("Dolo 650mg") {
                                    viewModel.addDraftPrescriptionItem(
                                        PrescriptionItem(
                                            medicineName = "Dolo 650mg Tablet",
                                            genericName = "Paracetamol 650mg",
                                            dosage = "1 Tablet",
                                            frequency = "1-0-1 (SOS)",
                                            timing = "After Food",
                                            duration = "3 Days"
                                        )
                                    )
                                }
                            }
                            item {
                                PresetChip("Augmentin 625mg") {
                                    viewModel.addDraftPrescriptionItem(
                                        PrescriptionItem(
                                            medicineName = "Augmentin 625mg Tablet",
                                            genericName = "Amoxicillin 500mg + Clavulanic Acid 125mg",
                                            dosage = "1 Tablet",
                                            frequency = "1-0-1",
                                            timing = "After Food",
                                            duration = "5 Days"
                                        )
                                    )
                                }
                            }
                            item {
                                PresetChip("Pan 40mg") {
                                    viewModel.addDraftPrescriptionItem(
                                        PrescriptionItem(
                                            medicineName = "Pan 40mg Tablet",
                                            genericName = "Pantoprazole 40mg",
                                            dosage = "1 Tablet",
                                            frequency = "1-0-0",
                                            timing = "Empty Stomach",
                                            duration = "7 Days"
                                        )
                                    )
                                }
                            }
                            item {
                                PresetChip("Allegra 120mg") {
                                    viewModel.addDraftPrescriptionItem(
                                        PrescriptionItem(
                                            medicineName = "Allegra 120mg Tablet",
                                            genericName = "Fexofenadine 120mg",
                                            dosage = "1 Tablet",
                                            frequency = "0-0-1",
                                            timing = "After Food",
                                            duration = "5 Days"
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (draftPrescriptionItems.isEmpty()) {
                            Surface(
                                color = MedicalSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No medicines added yet. Use presets above or tap 'Add Medicine'.",
                                    fontSize = 11.5.sp,
                                    color = MedicalOnSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                draftPrescriptionItems.forEach { item ->
                                    val allergyWarning = viewModel.checkItemAllergy(item)
                                    Card(
                                        shape = RoundedCornerShape(10.dp),
                                        colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                                        border = if (allergyWarning != null) androidx.compose.foundation.BorderStroke(1.dp, ClinicalRed) else null,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.medicineName,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MedicalOnSurface
                                                    )
                                                    Text(
                                                        text = "${item.dosage} • ${item.frequency} • ${item.timing} • ${item.duration}",
                                                        fontSize = 11.sp,
                                                        color = MedicalTeal
                                                    )
                                                }

                                                IconButton(
                                                    onClick = { viewModel.removeDraftPrescriptionItem(item.id) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Remove medicine", tint = ClinicalRed, modifier = Modifier.size(18.dp))
                                                }
                                            }

                                            if (allergyWarning != null) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "⚠️ $allergyWarning",
                                                    fontSize = 10.sp,
                                                    color = ClinicalRed,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Lab / Investigations builder
                        Text(
                            text = "Tests / Investigations Advised (${draftInvestigations.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            draftInvestigations.forEach { inv ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.removeInvestigation(inv) },
                                    label = { Text(inv, fontSize = 10.5.sp) },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove test", modifier = Modifier.size(14.dp)) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newInvestigationInput,
                                onValueChange = { newInvestigationInput = it },
                                label = { Text("Add Lab / X-Ray Test", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (newInvestigationInput.isNotBlank()) {
                                        viewModel.addInvestigation(newInvestigationInput)
                                        newInvestigationInput = ""
                                    }
                                }
                            ) {
                                Text("Add", fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = draftAdvice,
                            onValueChange = { viewModel.updateAdvice(it) },
                            label = { Text("Dietary & General Advice") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Schedule Follow-Up Review:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val dayOptions = listOf(0 to "None", 3 to "3 Days", 5 to "5 Days", 7 to "7 Days", 14 to "14 Days", 30 to "30 Days")
                            items(dayOptions) { (days, label) ->
                                FilterChip(
                                    selected = draftFollowUpDays == days,
                                    onClick = { viewModel.updateFollowUpDays(days) },
                                    label = { Text(label, fontSize = 10.5.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { activeStep = 3 },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Next: Doctor Digital Approval & Sign →", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // --- STEP 3: Sign, Issue & WhatsApp ---
        if (activeStep == 3) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, EmeraldHealth),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Verified, contentDescription = null, tint = EmeraldHealth)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Doctor Clinical Attestation (NMC 2023)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = EmeraldContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "SIGNING PRACTITIONER:",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldDark
                                )
                                Text(
                                    text = "${currentUser.name} • ${currentUser.qualification}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "Council Reg No: ${currentUser.councilRegistrationNo.ifEmpty { "Requires Doctor role" }}",
                                    fontSize = 11.sp,
                                    color = EmeraldDark
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Vitals Summary: BP ${draftVitals.bpSystolic}/${draftVitals.bpDiastolic} • Pulse ${draftVitals.pulseRate} • SpO2 ${draftVitals.spO2}% • Temp ${draftVitals.temperatureFahrenheit}°F",
                            fontSize = 11.sp,
                            color = MedicalOnSurfaceVariant
                        )
                        Text(
                            text = "Follow-Up: ${if (draftFollowUpDays > 0) "In $draftFollowUpDays days (Auto recall task)" else "Not scheduled"}",
                            fontSize = 11.sp,
                            color = MedicalTeal,
                            fontWeight = FontWeight.SemiBold
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = doctorAttestationChecked,
                                onCheckedChange = { doctorAttestationChecked = it },
                                modifier = Modifier.testTag("doctor_attestation_checkbox")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "I certify that I have personally evaluated the patient, reviewed all findings and approved this diagnostic record and therapeutic prescription.",
                                fontSize = 11.5.sp,
                                color = MedicalOnSurface,
                                lineHeight = 16.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                viewModel.approveAndSignConsultation(attestationConfirmed = doctorAttestationChecked)
                            },
                            enabled = doctorAttestationChecked,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("confirm_sign_rx_button")
                        ) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign & Issue Official Rx", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showAddMedicineDialog) {
        var medName by remember { mutableStateOf("") }
        var generic by remember { mutableStateOf("") }
        var dosage by remember { mutableStateOf("1 Tablet") }
        var frequency by remember { mutableStateOf("1-0-1 (Twice Daily)") }
        var timing by remember { mutableStateOf("After Food") }
        var duration by remember { mutableStateOf("5 Days") }

        Dialog(onDismissRequest = { showAddMedicineDialog = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Add Medicine to Prescription",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = medName,
                        onValueChange = { medName = it },
                        label = { Text("Brand / Medicine Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = generic,
                        onValueChange = { generic = it },
                        label = { Text("Generic Composition") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dosage,
                            onValueChange = { dosage = it },
                            label = { Text("Dosage") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = frequency,
                            onValueChange = { frequency = it },
                            label = { Text("Frequency") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = timing,
                            onValueChange = { timing = it },
                            label = { Text("Timing") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = duration,
                            onValueChange = { duration = it },
                            label = { Text("Duration") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showAddMedicineDialog = false }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (medName.isNotBlank()) {
                                    viewModel.addDraftPrescriptionItem(
                                        PrescriptionItem(
                                            medicineName = medName,
                                            genericName = generic,
                                            dosage = dosage,
                                            frequency = frequency,
                                            timing = timing,
                                            duration = duration
                                        )
                                    )
                                    showAddMedicineDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MedicalTeal)
                        ) {
                            Text("Add to Rx")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PresetChip(label: String, onClick: () -> Unit) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MedicalTeal),
        modifier = Modifier.clip(RoundedCornerShape(16.dp))
    ) {
        TextButton(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.height(30.dp)
        ) {
            Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = NavyPrimary)
        }
    }
}
