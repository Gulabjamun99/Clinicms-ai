package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.InventoryMedicine
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PharmacyInventoryScreen(viewModel: ClinicViewModel) {
    val inventory by viewModel.inventory.collectAsState()
    val language by viewModel.repository.appLanguage.collectAsState()

    var searchQuery by remember { mutableStateOf("") }

    val filteredInventory = inventory.filter { med ->
        searchQuery.isEmpty() ||
                med.name.contains(searchQuery, ignoreCase = true) ||
                med.genericFormula.contains(searchQuery, ignoreCase = true) ||
                med.batchNumber.contains(searchQuery, ignoreCase = true)
    }

    val lowStockCount = inventory.count { it.isLowStock }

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
                Text(
                    text = if (language == "hi") "फार्मेसी एवं दवा स्टॉक प्रबंधन" else "Pharmacy, Inventory & Dispensing",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Batch numbers, expiry tracking & automatic low-stock alerts",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )

                if (lowStockCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = ClinicalAmberContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = ClinicalAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ATTENTION: $lowStockCount medicines are below reorder threshold!",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ClinicalAmber
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search by medicine name, generic formula or batch...") },
            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MedicalTeal) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inventory_search_input"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MedicalTeal,
                unfocusedContainerColor = MedicalSurface,
                focusedContainerColor = MedicalSurface
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filteredInventory) { med ->
                InventoryItemCard(
                    medicine = med,
                    onAddStock = { viewModel.updateMedicineStock(med.id, 50) },
                    onDispense = { viewModel.updateMedicineStock(med.id, -10) }
                )
            }
        }
    }
}

@Composable
fun InventoryItemCard(
    medicine: InventoryMedicine,
    onAddStock: () -> Unit,
    onDispense: () -> Unit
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = medicine.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedicalOnSurface
                    )
                    Text(
                        text = medicine.genericFormula,
                        fontSize = 11.sp,
                        color = MedicalTeal,
                        fontWeight = FontWeight.Medium
                    )
                }

                Surface(
                    color = if (medicine.isLowStock) ClinicalAmberContainer else EmeraldContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${medicine.stockQuantity} Units",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (medicine.isLowStock) ClinicalAmber else EmeraldHealth,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Mfg: ${medicine.manufacturer} • Batch: ${medicine.batchNumber} • Expiry: ${medicine.expiryDate}",
                fontSize = 10.sp,
                color = MedicalOnSurfaceVariant
            )

            Divider(modifier = Modifier.padding(vertical = 8.dp), color = ClinicalBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MRP: ₹${medicine.unitPrice} / unit",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onDispense,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Dispense -10", fontSize = 10.sp)
                    }

                    Button(
                        onClick = onAddStock,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("+50 Stock", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
