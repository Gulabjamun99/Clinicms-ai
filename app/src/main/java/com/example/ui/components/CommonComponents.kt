package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.ClinicTenant
import com.example.data.models.ClinicUser
import com.example.data.models.Patient
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicNavScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicTopBar(
    tenant: ClinicTenant,
    currentUser: ClinicUser,
    appLanguage: String,
    onToggleLanguage: () -> Unit,
    onRoleSwitchClick: () -> Unit,
    onMenuClick: () -> Unit,
    onToolsClick: () -> Unit = {}
) {
    Surface(
        color = NavyPrimary,
        contentColor = Color.White,
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Main App Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Nav Drawer Toggle + Brand
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .testTag("nav_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Open Navigation Menu",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ClinicOS",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                letterSpacing = (-0.3).sp
                            )
                            Text(
                                text = " AI",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedicalTealLight,
                                letterSpacing = (-0.3).sp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldHealth)
                            )
                        }
                        Text(
                            text = tenant.name,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Right: Action controls (Tools + Language Toggle + Role Switcher)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Quick Tools sheet launcher
                    IconButton(
                        onClick = onToolsClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .testTag("topbar_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = "All Clinic Modules",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Quick Language Switcher
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleLanguage() }
                            .testTag("lang_toggle_button")
                    ) {
                        Text(
                            text = if (appLanguage == "hi") "हिन्दी" else "ENG",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }

                    // Role Switcher Chip with Avatar
                    Surface(
                        color = Color.White.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onRoleSwitchClick() }
                            .testTag("role_switcher_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldHealth),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = currentUser.avatarInitials.ifEmpty { "U" },
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = currentUser.role.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MedicalOnSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(iconColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MedicalOnSurface
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MedicalOnSurfaceVariant
            )
        }
    }
}

@Composable
fun AllergyAlertBanner(allergies: List<String>, modifier: Modifier = Modifier) {
    if (allergies.isEmpty()) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ClinicalRedContainer,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ClinicalRed)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Allergy Warning",
                tint = ClinicalRed,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "CRITICAL DRUG ALLERGY ALERT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ClinicalRed
                )
                Text(
                    text = "Patient allergic to: ${allergies.joinToString(", ")}. Avoid prescribing contra-indicated medications.",
                    fontSize = 12.sp,
                    color = Color(0xFF7F1D1D)
                )
            }
        }
    }
}

private data class OpdFlowStepSpec(
    val number: Int,
    val screen: ClinicNavScreen,
    val labelEn: String,
    val labelHi: String
)

@Composable
fun OpdJourneyStepperBar(
    currentScreen: ClinicNavScreen,
    selectedPatient: Patient?,
    appLanguage: String,
    onSelectScreen: (ClinicNavScreen) -> Unit
) {
    val steps = listOf(
        OpdFlowStepSpec(1, ClinicNavScreen.PATIENTS, "Patient", "मरीज"),
        OpdFlowStepSpec(2, ClinicNavScreen.APPOINTMENTS_QUEUE, "Token", "टोकन"),
        OpdFlowStepSpec(3, ClinicNavScreen.CONSULTATION, "Consult", "जांच"),
        OpdFlowStepSpec(4, ClinicNavScreen.PRESCRIPTION, "Rx PDF", "पर्ची"),
        OpdFlowStepSpec(5, ClinicNavScreen.BILLING, "Cash Bill", "कैश बिल")
    )
    val activeIdx = steps.indexOfFirst { it.screen == currentScreen }

    Surface(
        color = MedicalSurface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("opd_journey_stepper_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            if (selectedPatient != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (appLanguage == "hi") {
                            "सक्रिय मरीज: ${selectedPatient.name} (${selectedPatient.uhid})"
                        } else {
                            "Active Patient: ${selectedPatient.name} • ${selectedPatient.uhid}"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MedicalTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (appLanguage == "hi") "क्रम: 1 → 5" else "OPD Flow 1 → 5",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedicalOnSurfaceVariant
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(steps) { idx, step ->
                    val isSelected = step.screen == currentScreen
                    val isCompleted = activeIdx > idx
                    val pillBg = when {
                        isSelected -> NavyPrimary
                        isCompleted -> EmeraldContainer
                        else -> MedicalSurfaceVariant
                    }
                    val pillFg = when {
                        isSelected -> Color.White
                        isCompleted -> EmeraldDark
                        else -> MedicalOnSurfaceVariant
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = pillBg,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectScreen(step.screen) }
                                .testTag("stepper_step_${step.number}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (isCompleted) "✓" else "${step.number}.",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = pillFg
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (appLanguage == "hi") step.labelHi else step.labelEn,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = pillFg,
                                    maxLines = 1
                                )
                            }
                        }

                        if (idx < steps.lastIndex) {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MedicalOnSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

