package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import com.example.data.models.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicViewModel
import com.example.util.DocSecurityService
import com.example.util.WhatsAppAdapter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppCommunicationScreen(viewModel: ClinicViewModel) {
    val jobs by viewModel.communicationJobs.collectAsState()
    val followUpTasks by viewModel.followUpTasks.collectAsState()
    val whatsappRequests by viewModel.whatsappRequests.collectAsState()
    val lastBotResult by viewModel.lastBotResult.collectAsState()
    val tenant by viewModel.repository.currentTenant.collectAsState()
    val clinicWhatsAppToken by viewModel.clinicWhatsAppToken.collectAsState()
    val patients by viewModel.visiblePatients.collectAsState()
    val prescriptions by viewModel.visiblePrescriptions.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val context = LocalContext.current

    var selectedTab by remember { mutableStateOf(0) } // 0 = Self-Service Bot, 1 = Outbox, 2 = Compose, 3 = Follow-ups, 4 = Meta & DLT Setup
    var selectedPatient by remember { mutableStateOf(patients.firstOrNull()) }
    var selectedTemplate by remember { mutableStateOf("Appointment Reminder") }

    // Self-Service Bot Inquiry inputs
    var inboundPhone by remember { mutableStateOf("") }
    var inboundName by remember { mutableStateOf("") }
    var inboundMessage by remember { mutableStateOf("BOOK appointment") }
    var autoBookSlot by remember { mutableStateOf(true) }

    LaunchedEffect(patients) {
        if (selectedPatient == null && patients.isNotEmpty()) {
            selectedPatient = patients.first()
        }
    }

    val activePatient = selectedPatient ?: patients.firstOrNull()
    val patientRx = prescriptions.find { it.patientId == activePatient?.id }

    val templates = listOf(
        "Appointment Reminder" to "Namaste ${activePatient?.name ?: "Patient"} ji, reminder for your appointment at ${tenant.name} (${tenant.phone}). Please arrive 10 mins before your slot.",
        "Prescription Summary" to (patientRx?.let { WhatsAppAdapter.formatPrescriptionMessage(it, tenant) }
            ?: "Namaste ${activePatient?.name ?: "Patient"} ji, your consultation summary from ${tenant.name} (${tenant.phone}) is ready. Reply here if you need the PDF re-sent."),
        "Invoice & Dues Reminder" to "Namaste ${activePatient?.name ?: "Patient"} ji, thank you for visiting ${tenant.name}. You can pay via UPI (${tenant.upiVpa}) or at our front desk. Contact: ${tenant.phone}",
        "Follow-up Health Check" to "Namaste ${activePatient?.name ?: "Patient"} ji, gentle recall reminder from ${tenant.name} regarding your follow-up review. Call ${tenant.phone} to book your slot."
    )

    val currentTemplateMessage = templates.find { it.first == selectedTemplate }?.second ?: ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(16.dp)
    ) {
        // Header
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = EmeraldHealth),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (language == "hi") "व्हाट्सएप एवं स्व-सेवा हब" else "WhatsApp & Patient Self-Service",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "BOOK slots, REPORT / Rx & BILL lookup backed by real clinic DB",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (WhatsAppAdapter.isMetaApiConfigured()) "META API LIVE" else "wa.me LIVE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Scrollable 5-Tab Bar
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MedicalSurface,
            contentColor = NavyPrimary,
            edgePadding = 4.dp
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Self-Service (${whatsappRequests.size})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Outbox (${jobs.size})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Compose", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Follow-ups (${followUpTasks.size})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = selectedTab == 4,
                onClick = { selectedTab = 4 },
                text = { Text("Clinic WA Setup", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            0 -> {
                // Patient WhatsApp Self-Service Hub & Real DB Request Desk
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Patient Self-Service WhatsApp Link (Your Clinic Number)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "Patients message YOUR clinic's WhatsApp number with BOOK, REPORT or BILL (no patient login needed).",
                                    fontSize = 11.sp,
                                    color = MedicalOnSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                val clinicWaPhone = tenant.effectiveWhatsAppPhone
                                val selfServiceUrl = WhatsAppAdapter.buildClinicSelfServiceLink(clinicWaPhone)
                                Surface(
                                    color = MedicalSurfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (clinicWaPhone.isBlank()) {
                                            "Enter your clinic's own WhatsApp number in 'Clinic WA Setup' tab to generate your clinic booking link."
                                        } else {
                                            selfServiceUrl
                                        },
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = NavyPrimary,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Clinic WhatsApp Link", selfServiceUrl))
                                            viewModel.setUserMessage("Copied Clinic WhatsApp Self-Service link!")
                                        },
                                        enabled = clinicWaPhone.isNotBlank()
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy Clinic Link", fontSize = 11.sp)
                                    }
                                    if (clinicWaPhone.isBlank()) {
                                        Button(
                                            onClick = { selectedTab = 4 },
                                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                                        ) {
                                            Text("Connect Clinic WA", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Patient WhatsApp Inquiry & Auto-Booking Desk",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "Process an incoming patient WhatsApp message (BOOK / REPORT / BILL) against real Firestore/Room records:",
                                    fontSize = 11.sp,
                                    color = MedicalOnSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = inboundPhone,
                                    onValueChange = { inboundPhone = it },
                                    label = { Text("Patient WhatsApp Mobile *", fontSize = 11.sp) },
                                    placeholder = { Text("+91 98XXXXXXXX") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("wa_inbound_phone_input")
                                )
                                OutlinedTextField(
                                    value = inboundName,
                                    onValueChange = { inboundName = it },
                                    label = { Text("Patient Name (if new)", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("BOOK appointment", "REPORT", "BILL").forEach { cmd ->
                                        FilterChip(
                                            selected = inboundMessage.equals(cmd, ignoreCase = true),
                                            onClick = { inboundMessage = cmd },
                                            label = { Text(cmd.split(" ").first(), fontSize = 10.5.sp) }
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = inboundMessage,
                                    onValueChange = { inboundMessage = it },
                                    label = { Text("Patient Message Command", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("wa_inbound_message_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Auto-book slot on BOOK command", fontSize = 11.5.sp, color = MedicalOnSurface)
                                    Switch(checked = autoBookSlot, onCheckedChange = { autoBookSlot = it })
                                }

                                Button(
                                    onClick = {
                                        viewModel.processWhatsAppInboundCommand(
                                            phone = inboundPhone,
                                            callerName = inboundName,
                                            message = inboundMessage,
                                            autoBook = autoBookSlot
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                    modifier = Modifier.fillMaxWidth().testTag("process_wa_command_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Process Request from Clinic DB", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                if (lastBotResult != null) {
                                    val bot = lastBotResult!!
                                    Surface(
                                        color = EmeraldContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "Prepared Reply (${bot.intent.label})",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldDark
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(bot.replyText, fontSize = 11.sp, color = MedicalOnSurface)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Button(
                                                onClick = {
                                                    val intent = WhatsAppAdapter.createClickToChatIntent(inboundPhone, bot.replyText)
                                                    try {
                                                        context.startActivity(intent)
                                                    } catch (e: Exception) {
                                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("Bot Reply", bot.replyText))
                                                        viewModel.setUserMessage("Copied WhatsApp reply to clipboard!")
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth)
                                            ) {
                                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Send Reply on WhatsApp (wa.me)", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (whatsappRequests.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent Patient Self-Service Log (${whatsappRequests.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                        }
                        items(whatsappRequests) { req ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${req.patientName} (${req.patientPhone})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                        Surface(color = MedicalTealContainer, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = req.status,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MedicalTeal,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text("Command: ${req.incomingMessage} • ${req.intentType.label}", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                                    if (req.botReplySummary.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(req.botReplySummary, fontSize = 10.5.sp, color = MedicalOnSurface, maxLines = 3)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Outbox Queue & Logs
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val retryableCount = jobs.count { it.status == JobStatus.FAILED_RETRYABLE }
                                Column {
                                    Text("Background Job Worker", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(
                                        "$retryableCount retryable failure(s) pending",
                                        fontSize = 10.sp,
                                        color = if (retryableCount > 0) ClinicalRed else MedicalOnSurfaceVariant
                                    )
                                }

                                Button(
                                    onClick = { viewModel.retryFailedCommunicationJobs() },
                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("retry_failed_jobs_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry Failed Jobs", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    items(jobs) { job ->
                        JobItemCard(
                            job = job,
                            onRetryJob = { viewModel.processCommunicationJob(job.id, simulateNetworkFailure = false) },
                            onOpenClickToChat = {
                                val intent = WhatsAppAdapter.createClickToChatIntent(job.recipientPhone, job.content)
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Message", job.content))
                                    viewModel.setUserMessage("Copied WhatsApp message to clipboard!")
                                }
                            }
                        )
                    }
                }
            }

            2 -> {
                // Compose Message Box
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Recipient Patient:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    patients.take(3).forEach { p ->
                                        FilterChip(
                                            selected = activePatient?.id == p.id,
                                            onClick = { selectedPatient = p },
                                            label = { Text(p.name.split(" ").first(), fontSize = 10.sp) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Approved Message Template:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))

                                templates.forEach { (tName, _) ->
                                    FilterChip(
                                        selected = selectedTemplate == tName,
                                        onClick = { selectedTemplate = tName },
                                        label = { Text(tName, fontSize = 10.sp) },
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Message Preview:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Surface(
                                    color = MedicalSurfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = currentTemplateMessage,
                                        fontSize = 11.sp,
                                        color = MedicalOnSurface,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (activePatient != null) {
                                                val mType = when (selectedTemplate) {
                                                    "Appointment Reminder" -> MessageJobType.APPOINTMENT_REMINDER
                                                    "Prescription Summary" -> MessageJobType.PRESCRIPTION_LINK
                                                    "Invoice & Dues Reminder" -> MessageJobType.INVOICE_RECEIPT
                                                    else -> MessageJobType.FOLLOW_UP_RECALL
                                                }
                                                viewModel.queueCustomCommunicationJob(
                                                    patient = activePatient,
                                                    messageType = mType,
                                                    templateName = selectedTemplate,
                                                    content = currentTemplateMessage,
                                                    docUrl = null
                                                )
                                                selectedTab = 1
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.ScheduleSend, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Queue Outbox Job", fontSize = 11.sp)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            if (activePatient != null) {
                                                val intent = WhatsAppAdapter.createClickToChatIntent(activePatient.phone, currentTemplateMessage)
                                                try {
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("Message", currentTemplateMessage))
                                                    viewModel.setUserMessage("Copied WhatsApp text to clipboard!")
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("whatsapp_click_to_chat_button")
                                    ) {
                                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Open wa.me", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                // Follow-up Tasks & Recalls
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(followUpTasks) { task ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = MedicalSurface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = task.patientName, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Surface(
                                        color = if (task.status == FollowUpStatus.PENDING) ClinicalAmber.copy(alpha = 0.2f) else EmeraldHealth.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = task.status.label,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (task.status == FollowUpStatus.PENDING) ClinicalAmber else EmeraldHealth,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Text(text = "Specialty: ${task.specialty} • Due Date: ${task.dueDate}", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = task.recallReason, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = NavyPrimary)
                                if (task.notes.isNotEmpty()) {
                                    Text(text = "Clinical Notes: ${task.notes}", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (task.status == FollowUpStatus.PENDING) {
                                        TextButton(
                                            onClick = {
                                                val message = "Namaste ${task.patientName}, gentle recall from ${tenant.name}: Your ${task.recallReason} is due on ${task.dueDate}."
                                                val intent = WhatsAppAdapter.createClickToChatIntent(task.patientPhone, message)
                                                try {
                                                    context.startActivity(intent)
                                                    viewModel.updateFollowUpStatus(task.id, FollowUpStatus.REMINDER_SENT)
                                                } catch (e: Exception) {
                                                    viewModel.setUserMessage("Copied recall message.")
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(12.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Send Recall (wa.me)", fontSize = 11.sp)
                                        }

                                        Button(
                                            onClick = { viewModel.updateFollowUpStatus(task.id, FollowUpStatus.DISMISSED) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text("Dismiss / Done", fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                // Per-Clinic Own WhatsApp Business & Meta Cloud API Setup
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ClinicWhatsAppSetupCard(
                            tenant = tenant,
                            existingToken = clinicWhatsAppToken,
                            onSave = { waPhone, phoneId, wabaId, token, autoBot ->
                                viewModel.saveClinicWhatsAppIntegration(
                                    businessPhone = waPhone,
                                    phoneNumberId = phoneId,
                                    wabaId = wabaId,
                                    accessToken = token,
                                    autoBotEnabled = autoBot
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun JobItemCard(
    job: CommunicationJob,
    onRetryJob: () -> Unit,
    onOpenClickToChat: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MedicalSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = job.recipientName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                    Text(text = "${job.messageType.label} • ${job.recipientPhone}", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                }

                val badgeColor: Color
                val textColor: Color
                when (job.status) {
                    JobStatus.SENT -> {
                        badgeColor = EmeraldHealth.copy(alpha = 0.2f)
                        textColor = EmeraldHealth
                    }
                    JobStatus.FAILED_RETRYABLE -> {
                        badgeColor = ClinicalAmber.copy(alpha = 0.2f)
                        textColor = ClinicalAmber
                    }
                    JobStatus.FAILED_PERMANENT -> {
                        badgeColor = ClinicalRed.copy(alpha = 0.2f)
                        textColor = ClinicalRed
                    }
                    else -> {
                        badgeColor = MedicalTealContainer
                        textColor = NavyPrimary
                    }
                }

                Surface(color = badgeColor, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "${job.status.label} (${job.retryCount}/${job.maxRetries})",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = job.content,
                fontSize = 11.sp,
                color = MedicalOnSurface,
                maxLines = 2
            )

            if (!job.lastError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Last Error: ${job.lastError}",
                    fontSize = 10.sp,
                    color = ClinicalRed
                )
            }

            Text(
                text = "Idempotency Key: ${job.idempotencyKey}",
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = MedicalOnSurfaceVariant.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = job.gatewayMode.label,
                    fontSize = 9.sp,
                    color = MedicalOnSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (job.status == JobStatus.FAILED_RETRYABLE || job.status == JobStatus.FAILED_PERMANENT) {
                        Button(
                            onClick = onRetryJob,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Retry", fontSize = 10.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenClickToChat,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("whatsapp_click_to_chat_button")
                    ) {
                        Text("wa.me", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ClinicWhatsAppSetupCard(
    tenant: ClinicTenant,
    existingToken: String,
    onSave: (businessPhone: String, phoneNumberId: String, wabaId: String, accessToken: String, autoBotEnabled: Boolean) -> Unit
) {
    var waPhone by remember(tenant.id, tenant.effectiveWhatsAppPhone) {
        mutableStateOf(tenant.effectiveWhatsAppPhone)
    }
    var phoneNumberId by remember(tenant.id, tenant.whatsappPhoneNumberId) {
        mutableStateOf(tenant.whatsappPhoneNumberId)
    }
    var wabaId by remember(tenant.id, tenant.whatsappWabaId) {
        mutableStateOf(tenant.whatsappWabaId)
    }
    var accessToken by remember(tenant.id, existingToken) {
        mutableStateOf(existingToken)
    }
    var autoBotEnabled by remember(tenant.id, tenant.whatsappAutoBotEnabled) {
        mutableStateOf(tenant.whatsappAutoBotEnabled)
    }
    var showToken by remember { mutableStateOf(false) }

    val metaConnected = phoneNumberId.isNotBlank() && accessToken.isNotBlank()
    val hasPhoneOnly = waPhone.isNotBlank() && !metaConnected

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MedicalSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Connect This Clinic's WhatsApp",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "Every doctor/clinic connects their own WhatsApp number. Software vendor's WhatsApp is not used.",
                        fontSize = 10.5.sp,
                        color = MedicalOnSurfaceVariant
                    )
                }
                Surface(
                    color = when {
                        metaConnected -> EmeraldContainer
                        hasPhoneOnly -> MedicalTealContainer
                        else -> ClinicalAmberContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            metaConnected -> "META API LIVE"
                            hasPhoneOnly -> "wa.me ACTIVE"
                            else -> "ADD PHONE"
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            metaConnected -> EmeraldDark
                            hasPhoneOnly -> NavyPrimary
                            else -> ClinicalAmber
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = waPhone,
                onValueChange = { waPhone = it },
                label = { Text("Clinic WhatsApp Number (for patients to message)", fontSize = 11.sp) },
                placeholder = { Text("+91 98XXXXXXXX") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("clinic_wa_phone_input")
            )

            HorizontalDivider()

            Text(
                text = "Optional: 24×7 Automated Bot (Clinic's Own Meta Business Cloud API)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
            Text(
                text = "If this clinic has its own Meta WhatsApp Business API account, enter Phone Number ID & Token below. The multi-tenant webhook routes patient messages automatically to ${tenant.name} using Phone Number ID.",
                fontSize = 10.5.sp,
                color = MedicalOnSurfaceVariant
            )

            OutlinedTextField(
                value = phoneNumberId,
                onValueChange = { phoneNumberId = it },
                label = { Text("Clinic Meta Phone Number ID (Optional)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("clinic_wa_phone_id_input")
            )

            OutlinedTextField(
                value = wabaId,
                onValueChange = { wabaId = it },
                label = { Text("Clinic WhatsApp Business Account / WABA ID (Optional)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = accessToken,
                onValueChange = { accessToken = it },
                label = { Text("Clinic Meta Cloud API Permanent Token (Optional)", fontSize = 11.sp) },
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(
                            imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle token visibility"
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("clinic_wa_token_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Reply BOOK / REPORT / BILL via Meta", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Requires Phone Number ID & Token above", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                }
                Switch(
                    checked = autoBotEnabled,
                    onCheckedChange = { autoBotEnabled = it }
                )
            }

            Button(
                onClick = { onSave(waPhone, phoneNumberId, wabaId, accessToken, autoBotEnabled) },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("save_clinic_wa_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save This Clinic's WhatsApp Setup", fontWeight = FontWeight.Bold)
            }

            HorizontalDivider()

            DltStepItem("1", "Instant Free Mode (No Meta API needed)", "Enter only Clinic WhatsApp Number above -> patients message BOOK/REPORT/BILL on your clinic WhatsApp, and staff respond via Self-Service Desk & wa.me.")
            DltStepItem("2", "Automated Mode (Clinic's Own Meta WABA)", "Clinic owner creates their own Meta Business Cloud App, enters Phone Number ID + Permanent Token above, and points Meta webhook to your SaaS webhook URL.")
            DltStepItem("3", "Zero Vendor Dependency", "As software owner/seller, you never share your personal WhatsApp or tokens — each clinic uses its own number and isolated Firestore workspace.")
        }
    }
}

@Composable
private fun DltStepItem(step: String, title: String, description: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(MedicalTealContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(text = step, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(text = title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
            Text(text = description, fontSize = 10.sp, color = MedicalOnSurfaceVariant)
        }
    }
}
