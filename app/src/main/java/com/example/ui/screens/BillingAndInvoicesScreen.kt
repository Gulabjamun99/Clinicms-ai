package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.Invoice
import com.example.data.models.PaymentMode
import com.example.data.models.PaymentRecord
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicViewModel
import com.example.util.DocSecurityService
import com.example.util.WhatsAppAdapter
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingAndInvoicesScreen(viewModel: ClinicViewModel) {
    val invoices by viewModel.visibleInvoices.collectAsState()
    val patients by viewModel.visiblePatients.collectAsState()
    val paymentRecords by viewModel.paymentRecords.collectAsState()
    val tenant by viewModel.repository.currentTenant.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()
    val selectedPatient by viewModel.selectedPatient.collectAsState()
    val context = LocalContext.current

    var selectedTab by remember { mutableStateOf(0) } // 0 = Invoices, 1 = Payment Ledger & Receipts, 2 = Payment Gateway Setup
    var selectedInvoiceForPayment by remember { mutableStateOf<Invoice?>(null) }
    var selectedPaymentForReceipt by remember { mutableStateOf<PaymentRecord?>(null) }

    val totalBilled = invoices.sumOf { it.netTotal }
    val totalCollected = invoices.sumOf { it.amountPaid }
    val totalOutstanding = invoices.sumOf { it.balanceDue }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MedicalBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Financial Metrics Header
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
                        Column {
                            Text(
                                text = if (language == "hi") "क्लिनिक बिलिंग एवं जीएसटी लेखा" else "Billing, Invoices & GST Reconciliation",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "GSTIN: ${tenant.gstin.ifBlank { "Exempt Medical" }} • Cash Counter & Optional UPI / Card",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }

                        Surface(
                            color = EmeraldHealth.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "CASH & GST READY",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldHealth,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FinancialStatPill("Total Invoiced", "₹${totalBilled.toInt()}", EmeraldHealth)
                        FinancialStatPill("Collected", "₹${totalCollected.toInt()}", MedicalTeal)
                        FinancialStatPill("Outstanding", "₹${totalOutstanding.toInt()}", if (totalOutstanding > 0) ClinicalRed else Color.White)
                    }
                }
            }
        }

        // Navigation Tabs
        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MedicalSurface,
                contentColor = NavyPrimary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Invoices (${invoices.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Receipts Ledger (${paymentRecords.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Cash & UPI Info", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                // Invoices List
                if (invoices.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MedicalSurface)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text("No Invoices Generated Yet", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Bills are drafted automatically from Consultation/Rx or Dental plans, or you can draft a quick OPD Cash bill right here.",
                                    fontSize = 12.sp,
                                    color = MedicalOnSurfaceVariant
                                )
                                if (selectedPatient != null) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = { viewModel.draftCashBillForPatient(selectedPatient!!) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                                        modifier = Modifier.testTag("draft_cash_bill_button")
                                    ) {
                                        Text("Draft Cash Bill for ${selectedPatient!!.name}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(invoices) { inv ->
                        InvoiceCard(
                            invoice = inv,
                            onCollectPayment = { selectedInvoiceForPayment = inv },
                            onShareInvoice = {
                                val patPhone = patients.find { it.id == inv.patientId }?.phone.orEmpty()
                                val shareText = WhatsAppAdapter.formatInvoiceMessage(inv, tenant)
                                try {
                                    val intent = WhatsAppAdapter.createClickToChatIntent(patPhone, shareText)
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Invoice Summary", shareText))
                                    viewModel.setUserMessage("Copied invoice summary for ${inv.patientName} to clipboard.")
                                }
                            }
                        )
                    }
                    item {
                        Surface(
                            color = NavyPrimaryContainer,
                            shape = RoundedCornerShape(12.dp),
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
                                        text = if (language == "hi") "बिलिंग के बाद अगला मरीज देखें" else "All Settled? Ready for Next Patient",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary
                                    )
                                    Text(
                                        text = if (language == "hi") "अगले टोकन के लिए कतार या होम पर जाएं" else "Jump back to Live Queue or Home Dashboard",
                                        fontSize = 10.5.sp,
                                        color = MedicalOnSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = { viewModel.navigateTo(com.example.ui.viewmodel.ClinicNavScreen.APPOINTMENTS_QUEUE) },
                                    modifier = Modifier.testTag("billing_next_patient_queue_button")
                                ) {
                                    Text("Next Patient →", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                // Payment Records & Receipts Ledger
                if (paymentRecords.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MedicalSurface)
                        ) {
                            Text(
                                "No payment records recorded yet.",
                                modifier = Modifier.padding(24.dp),
                                color = MedicalOnSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(paymentRecords) { pay ->
                        PaymentRecordCard(
                            record = pay,
                            onViewReceipt = { selectedPaymentForReceipt = pay },
                            onShareViaWhatsApp = {
                                val patPhone = patients.find { it.id == pay.patientId }?.phone.orEmpty()
                                val text = "Namaste ${pay.patientName} ji, payment receipt ${pay.receiptNumber} for ₹${pay.amount.toInt()} (${pay.paymentMode.label}) at ${tenant.name} is confirmed. Contact: ${tenant.phone}"
                                try {
                                    val intent = WhatsAppAdapter.createClickToChatIntent(patPhone, text)
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Receipt Summary", text))
                                    viewModel.setUserMessage("Copied receipt summary for ${pay.patientName} to clipboard.")
                                }
                            }
                        )
                    }
                }
            }
            2 -> {
                // Gateway & UPI Setup Card
                item {
                    PaymentGatewaySetupCard(tenantGstin = tenant.gstin, upiVpa = tenant.upiVpa)
                }
            }
        }
    }

    if (selectedInvoiceForPayment != null) {
        CollectPaymentDialog(
            invoice = selectedInvoiceForPayment!!,
            upiVpa = tenant.upiVpa,
            clinicName = tenant.name,
            onDismiss = { selectedInvoiceForPayment = null },
            onConfirmPayment = { amount, mode, ref, key, notes ->
                viewModel.recordPaymentWithIdempotency(
                    invoiceId = selectedInvoiceForPayment!!.id,
                    amount = amount,
                    mode = mode,
                    ref = ref,
                    idempotencyKey = key,
                    notes = notes
                )
                selectedInvoiceForPayment = null
            }
        )
    }

    if (selectedPaymentForReceipt != null) {
        ReceiptDetailsDialog(
            record = selectedPaymentForReceipt!!,
            onDismiss = { selectedPaymentForReceipt = null }
        )
    }
}

@Composable
fun FinancialStatPill(label: String, value: String, color: Color) {
    Surface(
        color = Color.White.copy(alpha = 0.15f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(text = label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
            Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
fun InvoiceCard(
    invoice: Invoice,
    onCollectPayment: () -> Unit,
    onShareInvoice: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                Column {
                    Text(
                        text = invoice.invoiceNumber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = "${invoice.patientName} (${invoice.patientUhid}) • ${invoice.date}",
                        fontSize = 11.sp,
                        color = MedicalOnSurfaceVariant
                    )
                }

                Surface(
                    color = if (invoice.isPaid) EmeraldHealth.copy(alpha = 0.15f) else ClinicalRed.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (invoice.isPaid) "PAID IN FULL" else "DUE: ₹${invoice.balanceDue.toInt()}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (invoice.isPaid) EmeraldHealth else ClinicalRed,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MedicalSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))

            // Line items
            invoice.items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${item.description} (x${item.quantity})",
                        fontSize = 11.sp,
                        color = MedicalOnSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "₹${(item.unitPrice * item.quantity).toInt()}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MedicalOnSurface
                    )
                }
            }

            if (invoice.discountAmount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Special Concession / Discount:", fontSize = 11.sp, color = ClinicalRed)
                    Text("-₹${invoice.discountAmount.toInt()}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ClinicalRed)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MedicalSurfaceVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Net Bill: ₹${invoice.netTotal.toInt()}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = NavyPrimary)
                    Text(text = "Paid: ₹${invoice.amountPaid.toInt()}", fontSize = 10.sp, color = MedicalOnSurfaceVariant)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onShareInvoice,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share Link", fontSize = 11.sp)
                    }

                    if (!invoice.isPaid) {
                        Button(
                            onClick = onCollectPayment,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("collect_payment_button")
                        ) {
                            Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Collect ₹${invoice.balanceDue.toInt()}", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentRecordCard(
    record: PaymentRecord,
    onViewReceipt: () -> Unit,
    onShareViaWhatsApp: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(EmeraldHealth.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = EmeraldHealth, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(text = record.receiptNumber, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Text(text = "${record.patientName} (${record.patientUhid})", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                    }
                }

                Surface(
                    color = EmeraldHealth.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "₹${record.amount.toInt()}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldHealth,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Mode: ${record.paymentMode.label} • Ref: ${record.transactionRef.ifEmpty { "N/A" }}",
                fontSize = 10.sp,
                color = MedicalOnSurfaceVariant
            )
            Text(
                text = "Idempotency Key: ${record.idempotencyKey}",
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                color = MedicalOnSurfaceVariant.copy(alpha = 0.8f)
            )
            Text(
                text = "Timestamp: ${record.timestamp} • Status: ${record.gatewayMode.label}",
                fontSize = 9.sp,
                color = MedicalOnSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onViewReceipt) {
                    Text("View Digital Receipt", fontSize = 11.sp)
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(
                    onClick = onShareViaWhatsApp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp wa.me", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun CollectPaymentDialog(
    invoice: Invoice,
    upiVpa: String,
    clinicName: String,
    onDismiss: () -> Unit,
    onConfirmPayment: (amount: Double, mode: PaymentMode, ref: String, idempotencyKey: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    var paymentMode by remember { mutableStateOf(PaymentMode.CASH) }
    var referenceId by remember { mutableStateOf("CASH-COUNTER") }
    val idempotencyKey = remember { "PAY-KEY-${System.currentTimeMillis()}-${(1000..9999).random()}" }
    var notes by remember { mutableStateOf("") }
    val dueAmount = invoice.balanceDue

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Collect Clinic Payment", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MedicalTealContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Patient: ${invoice.patientName}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Invoice: ${invoice.invoiceNumber}", fontSize = 11.sp, color = MedicalOnSurfaceVariant)
                        Text(
                            text = "Amount Due: ₹${dueAmount.toInt()}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldHealth
                        )
                    }
                }

                Text("Payment Mode (Cash Default):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.CARD).forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = {
                                paymentMode = mode
                                when (mode) {
                                    PaymentMode.CASH -> if (referenceId.startsWith("UPI/") || referenceId.startsWith("CARD/")) referenceId = "CASH-COUNTER"
                                    PaymentMode.UPI -> if (referenceId == "CASH-COUNTER" || referenceId.startsWith("CARD/")) referenceId = "UPI/${System.currentTimeMillis().toString().takeLast(8)}"
                                    PaymentMode.CARD -> if (referenceId == "CASH-COUNTER" || referenceId.startsWith("UPI/")) referenceId = "CARD/${System.currentTimeMillis().toString().takeLast(6)}"
                                    else -> Unit
                                }
                            },
                            label = { Text(mode.label.split("(").first().trim(), fontSize = 10.sp) }
                        )
                    }
                }

                if (paymentMode == PaymentMode.UPI) {
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MedicalSurfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(40.dp))
                            Text("Optional Clinic UPI Link", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                            Text("VPA: ${upiVpa.ifBlank { "Not configured" }} • $clinicName", fontSize = 9.5.sp, color = MedicalOnSurfaceVariant)
                            if (upiVpa.isNotBlank() && dueAmount > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = {
                                        val upiUri = WhatsAppAdapter.buildUpiPaymentUri(
                                            payeeVpa = upiVpa,
                                            payeeName = clinicName,
                                            amount = dueAmount,
                                            transactionNote = "Invoice ${invoice.invoiceNumber}",
                                            transactionRef = referenceId
                                        )
                                        try {
                                            context.startActivity(
                                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(upiUri)).apply {
                                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        } catch (_: Exception) {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("UPI VPA", upiVpa))
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Open UPI App / Copy VPA", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (paymentMode != PaymentMode.CASH) {
                    OutlinedTextField(
                        value = referenceId,
                        onValueChange = { referenceId = it },
                        label = { Text("Transaction Reference / UTR") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Counter Note (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmPayment(dueAmount, paymentMode, referenceId, idempotencyKey, notes) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldHealth),
                modifier = Modifier.testTag("record_payment_button")
            ) {
                Text("Collect ₹${dueAmount.toInt()} (${paymentMode.label.split(" ").first()})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ReceiptDetailsDialog(
    record: PaymentRecord,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Official Digital GST Receipt", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MedicalSurfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Receipt #: ${record.receiptNumber}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Invoice #: ${record.invoiceNumber}", fontSize = 11.sp)
                        Text("Patient: ${record.patientName} (${record.patientUhid})", fontSize = 11.sp)
                        Text("Amount Settled: ₹${record.amount.toInt()}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = EmeraldHealth)
                        Text("Payment Mode: ${record.paymentMode.label}", fontSize = 10.sp)
                        Text("UTR / Ref: ${record.transactionRef}", fontSize = 10.sp)
                        Text("Collected By: ${record.collectedBy}", fontSize = 10.sp)
                        Text("Date: ${record.timestamp}", fontSize = 10.sp)
                    }
                }

                Text("Secure Digital Verification Link:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = record.secureReceiptUrl,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = NavyPrimary,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Receipt URL", record.secureReceiptUrl))
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Link", fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PaymentGatewaySetupCard(tenantGstin: String, upiVpa: String) {
    val hasUpi = upiVpa.isNotBlank()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MedicalSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cash Counter & Optional Clinic UPI",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
                Surface(
                    color = EmeraldContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (hasUpi) "CASH + UPI READY" else "CASH COUNTER LIVE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldDark,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Most clinics collect consultation & procedure fees in Cash at the reception counter. ClinicOS AI generates instant digital & WhatsApp receipts with zero payment gateway fees.",
                fontSize = 11.sp,
                color = MedicalOnSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))
            SetupStepItem("1", "1-Tap Cash Collection (Default)", "Cash is selected by default when collecting any invoice—no UTR or gateway configuration required.")
            SetupStepItem("2", "GSTIN & Tax Invoices", "Active GSTIN: ${tenantGstin.ifBlank { "Exempt Medical Services (0%)" }}. Line-item tax and concession totals calculate automatically.")
            SetupStepItem("3", "Duplicate-Safe Receipts Ledger", "Every receipt generates a unique receipt number (REC-...) and prevents accidental double entries.")
            SetupStepItem("4", "Optional Bharat UPI / Card Recording", if (hasUpi) "Clinic UPI VPA ($upiVpa) is saved—patients who pay by UPI or Card can also be logged cleanly." else "If patients ask to pay via UPI, you can optionally add your clinic UPI ID in Settings.")
        }
    }
}

@Composable
private fun SetupStepItem(step: String, title: String, description: String) {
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
