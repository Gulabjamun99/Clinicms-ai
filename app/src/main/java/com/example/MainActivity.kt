package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.models.ClinicUser
import com.example.data.models.UserRole
import com.example.ui.components.ClinicTopBar
import com.example.ui.components.OpdJourneyStepperBar
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.ClinicNavScreen
import com.example.ui.viewmodel.ClinicViewModel
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                AppRoot(auth = Firebase.auth)
            }
        }
    }
}

@Composable
fun AppRoot(auth: FirebaseAuth) {
    val currentFirebaseUser by auth.authStateFlow().collectAsState(initial = auth.currentUser)

    val signedInUser = currentFirebaseUser
    if (signedInUser == null) {
        AuthScreen(auth = auth)
    } else {
        key(signedInUser.uid) {
            val viewModel: ClinicViewModel = viewModel()
            LaunchedEffect(signedInUser.uid) {
                viewModel.attachAuthenticatedSession(
                    uid = signedInUser.uid,
                    email = signedInUser.email.orEmpty(),
                    displayName = signedInUser.displayName.orEmpty()
                )
            }
            ClinicApp(
                viewModel = viewModel,
                signedInEmail = signedInUser.email.orEmpty(),
                onSignOut = {
                    viewModel.detachAuthenticatedSession()
                    auth.signOut()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicApp(
    viewModel: ClinicViewModel = viewModel(),
    signedInEmail: String = "",
    onSignOut: () -> Unit = {}
) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    val tenant by viewModel.repository.currentTenant.collectAsState()
    val currentUser by viewModel.repository.currentUser.collectAsState()
    val clinicDoctors by viewModel.clinicDoctors.collectAsState()
    val cloudSync by viewModel.cloudSyncStatus.collectAsState()
    val appLanguage by viewModel.repository.appLanguage.collectAsState()
    val userMessage by viewModel.userMessage.collectAsState()
    val selectedPatient by viewModel.selectedPatient.collectAsState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showRoleDialog by remember { mutableStateOf(false) }
    var showMoreToolsSheet by remember { mutableStateOf(false) }
    var onboardingDismissed by remember(tenant.id) { mutableStateOf(false) }

    val isOwner = tenant.ownerUid.isBlank() || tenant.ownerUid == cloudSync.signedInUid || cloudSync.signedInUid.isBlank()
    if (!tenant.onboardingCompleted && !onboardingDismissed && isOwner && cloudSync.isConnected) {
        OnboardingWizardScreen(
            tenant = tenant,
            onCompleteSetup = { configured ->
                viewModel.updateClinicConfiguration(configured)
                onboardingDismissed = true
            },
            onSkip = { onboardingDismissed = true }
        )
        return
    }

    val role = currentUser.role
    val canSeePatients = role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.DOCTOR, UserRole.RECEPTIONIST, UserRole.ACCOUNTANT)
    val canSeeQueue = tenant.queueModuleEnabled && role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.DOCTOR, UserRole.RECEPTIONIST)
    val canSeeEmr = tenant.aiEmrModuleEnabled && role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.DOCTOR)
    val canSeeRx = role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.DOCTOR, UserRole.PHARMACIST)
    val canSeeBilling = tenant.billingModuleEnabled && role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.RECEPTIONIST, UserRole.ACCOUNTANT)
    val canSeeDental = tenant.dentalModuleEnabled && role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.DOCTOR)
    val canSeePharmacy = tenant.pharmacyModuleEnabled && role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.PHARMACIST, UserRole.DOCTOR)
    val canSeeWhatsApp = tenant.whatsappModuleEnabled && role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.RECEPTIONIST, UserRole.DOCTOR)
    val canSeeSettings = role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN)

    // Handle back button
    BackHandler(enabled = currentScreen != ClinicNavScreen.DASHBOARD) {
        viewModel.navigateTo(ClinicNavScreen.DASHBOARD)
    }

    LaunchedEffect(userMessage) {
        userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearUserMessage()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(300.dp),
                drawerContainerColor = MedicalSurface
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(
                        text = "ClinicOS AI",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        text = tenant.name,
                        fontSize = 12.sp,
                        color = MedicalTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (signedInEmail.isNotBlank()) {
                        Text(
                            text = "$signedInEmail • ${if (cloudSync.isConnected) "Cloud Sync ON" else "Local"}",
                            fontSize = 11.sp,
                            color = if (cloudSync.isConnected) EmeraldDark else MedicalOnSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Universal Clinic SaaS • India",
                            fontSize = 11.sp,
                            color = MedicalOnSurfaceVariant
                        )
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 10.dp), color = ClinicalBorder)

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    label = { Text(if (appLanguage == "hi") "होम डैशबोर्ड" else "Home Dashboard") },
                    selected = currentScreen == ClinicNavScreen.DASHBOARD,
                    onClick = {
                        viewModel.navigateTo(ClinicNavScreen.DASHBOARD)
                        coroutineScope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Text(
                    text = if (appLanguage == "hi") "दैनिक ओपीडी क्रम (Step 1 → 5)" else "DAILY OPD FLOW (STEP 1 → 5)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MedicalTeal,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                )

                if (canSeePatients) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.People, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "1. मरीज रजिस्ट्री (UHID)" else "1. Register / Find Patient") },
                        selected = currentScreen == ClinicNavScreen.PATIENTS,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.PATIENTS)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (canSeeQueue) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.ConfirmationNumber, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "2. टोकन एवं लाइव कतार" else "2. Queue Token & Slots") },
                        selected = currentScreen == ClinicNavScreen.APPOINTMENTS_QUEUE,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.APPOINTMENTS_QUEUE)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (canSeeEmr) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Psychology, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "3. डॉक्टर जांच एवं एआई" else "3. Doctor Consult & AI EMR") },
                        selected = currentScreen == ClinicNavScreen.CONSULTATION,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.CONSULTATION)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (canSeeRx) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Medication, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "4. दवा पर्ची PDF / WhatsApp" else "4. Rx Print & WhatsApp") },
                        selected = currentScreen == ClinicNavScreen.PRESCRIPTION,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.PRESCRIPTION)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (canSeeBilling) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "5. कैश बिलिंग एवं रसीद" else "5. Cash Billing & Receipts") },
                        selected = currentScreen == ClinicNavScreen.BILLING,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.BILLING)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                Text(
                    text = if (appLanguage == "hi") "विशेष मॉड्यूल एवं सेटिंग्स" else "SPECIALTY & CLINIC TOOLS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MedicalOnSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                )

                if (canSeeDental) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Healing, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "डेंटल ओडोंटोग्राम" else "Dental Odontogram (32 FDI)") },
                        selected = currentScreen == ClinicNavScreen.DENTAL,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.DENTAL)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.DOCTOR)) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "रोग पुस्तकालय (ICD-10)" else "Disease Library (ICD-10)") },
                        selected = currentScreen == ClinicNavScreen.DISEASE_LIBRARY,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.DISEASE_LIBRARY)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (canSeePharmacy) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "फार्मेसी एवं स्टॉक" else "Pharmacy & Inventory") },
                        selected = currentScreen == ClinicNavScreen.INVENTORY,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.INVENTORY)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (canSeeWhatsApp) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Chat, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "व्हाट्सएप संचार" else "WhatsApp Communications") },
                        selected = currentScreen == ClinicNavScreen.WHATSAPP,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.WHATSAPP)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                if (canSeeSettings) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text(if (appLanguage == "hi") "सेटिंग्स एवं ऑडिट" else "Clinic Setup & RBAC") },
                        selected = currentScreen == ClinicNavScreen.SETTINGS,
                        onClick = {
                            viewModel.navigateTo(ClinicNavScreen.SETTINGS)
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                Divider(modifier = Modifier.padding(vertical = 8.dp), color = ClinicalBorder)

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Logout, contentDescription = null, tint = ClinicalRed) },
                    label = { Text(if (appLanguage == "hi") "साइन आउट (Google)" else "Sign Out", color = ClinicalRed) },
                    selected = false,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onSignOut()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_sign_out_button")
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ClinicTopBar(
                        tenant = tenant,
                        currentUser = currentUser,
                        appLanguage = appLanguage,
                        onToggleLanguage = {
                            viewModel.repository.setAppLanguage(if (appLanguage == "hi") "en" else "hi")
                        },
                        onRoleSwitchClick = { showRoleDialog = true },
                        onMenuClick = { coroutineScope.launch { drawerState.open() } },
                        onToolsClick = { showMoreToolsSheet = true }
                    )
                    val showFlowBar = currentScreen in setOf(
                        ClinicNavScreen.DASHBOARD,
                        ClinicNavScreen.PATIENTS,
                        ClinicNavScreen.APPOINTMENTS_QUEUE,
                        ClinicNavScreen.CONSULTATION,
                        ClinicNavScreen.PRESCRIPTION,
                        ClinicNavScreen.BILLING
                    )
                    if (showFlowBar) {
                        OpdJourneyStepperBar(
                            currentScreen = currentScreen,
                            selectedPatient = selectedPatient,
                            appLanguage = appLanguage,
                            onSelectScreen = { viewModel.navigateTo(it) }
                        )
                    }
                }
            },
            bottomBar = {
                val appointments by viewModel.visibleAppointments.collectAsState()
                val waitingCount = appointments.count { it.status == com.example.data.models.AppointmentStatus.CHECKED_IN }

                NavigationBar(
                    containerColor = MedicalSurface,
                    contentColor = NavyPrimary,
                    tonalElevation = 6.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    NavigationBarItem(
                        selected = currentScreen == ClinicNavScreen.DASHBOARD,
                        onClick = { viewModel.navigateTo(ClinicNavScreen.DASHBOARD) },
                        icon = { Icon(imageVector = Icons.Default.Dashboard, contentDescription = "Home") },
                        label = { Text("Home", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = NavyPrimary,
                            indicatorColor = NavyPrimary
                        ),
                        modifier = Modifier.testTag("nav_item_home")
                    )

                    if (canSeeQueue) {
                        NavigationBarItem(
                            selected = currentScreen == ClinicNavScreen.APPOINTMENTS_QUEUE,
                            onClick = { viewModel.navigateTo(ClinicNavScreen.APPOINTMENTS_QUEUE) },
                            icon = {
                                if (waitingCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$waitingCount") } }) {
                                        Icon(imageVector = Icons.Default.ConfirmationNumber, contentDescription = "Queue")
                                    }
                                } else {
                                    Icon(imageVector = Icons.Default.ConfirmationNumber, contentDescription = "Queue")
                                }
                            },
                            label = { Text("Queue", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = NavyPrimary,
                                indicatorColor = NavyPrimary
                            ),
                            modifier = Modifier.testTag("nav_item_queue")
                        )
                    }

                    if (canSeePatients) {
                        NavigationBarItem(
                            selected = currentScreen == ClinicNavScreen.PATIENTS,
                            onClick = { viewModel.navigateTo(ClinicNavScreen.PATIENTS) },
                            icon = { Icon(imageVector = Icons.Default.People, contentDescription = "Patients") },
                            label = { Text("Patients", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = NavyPrimary,
                                indicatorColor = NavyPrimary
                            ),
                            modifier = Modifier.testTag("nav_item_patients")
                        )
                    }

                    if (canSeeEmr) {
                        NavigationBarItem(
                            selected = currentScreen == ClinicNavScreen.CONSULTATION,
                            onClick = { viewModel.navigateTo(ClinicNavScreen.CONSULTATION) },
                            icon = { Icon(imageVector = Icons.Default.Psychology, contentDescription = "EMR") },
                            label = { Text("EMR", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = NavyPrimary,
                                indicatorColor = NavyPrimary
                            ),
                            modifier = Modifier.testTag("nav_item_emr")
                        )
                    }

                    if (canSeeBilling) {
                        NavigationBarItem(
                            selected = currentScreen == ClinicNavScreen.BILLING,
                            onClick = { viewModel.navigateTo(ClinicNavScreen.BILLING) },
                            icon = { Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = "Billing") },
                            label = { Text("Billing", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = NavyPrimary,
                                indicatorColor = NavyPrimary
                            ),
                            modifier = Modifier.testTag("nav_item_billing")
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = androidx.compose.ui.Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1280.dp)
                ) {
                    when (currentScreen) {
                        ClinicNavScreen.DASHBOARD -> DashboardScreen(viewModel = viewModel)
                        ClinicNavScreen.APPOINTMENTS_QUEUE -> QueueAndAppointmentsScreen(viewModel = viewModel)
                        ClinicNavScreen.PATIENTS -> PatientManagementScreen(viewModel = viewModel)
                        ClinicNavScreen.CONSULTATION -> ConsultationEMRScreen(viewModel = viewModel)
                        ClinicNavScreen.DENTAL -> DentalOdontogramScreen(viewModel = viewModel)
                        ClinicNavScreen.PRESCRIPTION -> PrescriptionScreen(viewModel = viewModel)
                        ClinicNavScreen.BILLING -> BillingAndInvoicesScreen(viewModel = viewModel)
                        ClinicNavScreen.DISEASE_LIBRARY -> DiseaseLibraryScreen(viewModel = viewModel)
                        ClinicNavScreen.INVENTORY -> PharmacyInventoryScreen(viewModel = viewModel)
                        ClinicNavScreen.WHATSAPP -> WhatsAppCommunicationScreen(viewModel = viewModel)
                        ClinicNavScreen.SETTINGS -> ClinicSettingsScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (showMoreToolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreToolsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ClinicOS Tools & Modules",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Specialty workflows & clinic administration",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showMoreToolsSheet = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close sheet")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val toolItems = buildList {
                    if (canSeeDental) {
                        add(Triple(ClinicNavScreen.DENTAL, "Dental Odontogram", "FDI 32-tooth interactive chart & treatment planner"))
                    }
                    if (canSeeRx) {
                        add(Triple(ClinicNavScreen.PRESCRIPTION, "Prescriptions & Print", "Doctor-signed Rx with A4 PDF & direct WhatsApp"))
                    }
                    if (canSeePharmacy) {
                        add(Triple(ClinicNavScreen.INVENTORY, "Pharmacy Stock & Expiry", "FEFO batch tracking, low-stock alerts & formulary"))
                    }
                    if (canSeeWhatsApp) {
                        add(Triple(ClinicNavScreen.WHATSAPP, "WhatsApp Recalls & Reminders", "Direct wa.me messaging, follow-ups & Cloud API outbox"))
                    }
                    if (role in setOf(UserRole.CLINIC_OWNER, UserRole.PLATFORM_SUPER_ADMIN, UserRole.DOCTOR)) {
                        add(Triple(ClinicNavScreen.DISEASE_LIBRARY, "WHO ICD-10 Library", "Searchable clinical terms, codes & treatment guidelines"))
                    }
                    if (canSeeSettings) {
                        add(Triple(ClinicNavScreen.SETTINGS, "Clinic Setup, Profile & RBAC", "Clinic specialty mode, fees, UPI VPA, roles & audit logs"))
                    }
                }

                toolItems.forEach { (screen, title, desc) ->
                    Surface(
                        onClick = {
                            viewModel.navigateTo(screen)
                            showMoreToolsSheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (currentScreen == screen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            val icon = when (screen) {
                                ClinicNavScreen.DENTAL -> Icons.Default.MedicalServices
                                ClinicNavScreen.PRESCRIPTION -> Icons.Default.Description
                                ClinicNavScreen.INVENTORY -> Icons.Default.Medication
                                ClinicNavScreen.WHATSAPP -> Icons.Default.Send
                                ClinicNavScreen.DISEASE_LIBRARY -> Icons.Default.MenuBook
                                ClinicNavScreen.SETTINGS -> Icons.Default.Settings
                                else -> Icons.Default.Circle
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (currentScreen == screen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    ),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (currentScreen == screen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRoleDialog) {
        RoleSwitcherDialog(
            currentUser = currentUser,
            clinicDoctors = clinicDoctors,
            tenantPhone = tenant.phone,
            signedInEmail = signedInEmail,
            onDismiss = { showRoleDialog = false },
            onSelectUser = { selected ->
                viewModel.repository.setCurrentUser(selected)
                showRoleDialog = false
            }
        )
    }
}

@Composable
fun RoleSwitcherDialog(
    currentUser: ClinicUser,
    clinicDoctors: List<ClinicUser>,
    tenantPhone: String,
    signedInEmail: String,
    onDismiss: () -> Unit,
    onSelectUser: (ClinicUser) -> Unit
) {
    val leadDoc = clinicDoctors.firstOrNull()
    val staffProfiles = buildList {
        clinicDoctors.forEach { doc ->
            add(doc.copy(role = UserRole.DOCTOR))
        }
        add(
            ClinicUser(
                id = "staff_reception",
                name = "Front Desk Reception",
                email = signedInEmail,
                phone = tenantPhone,
                role = UserRole.RECEPTIONIST,
                specialization = "All Doctors Queue & Desk",
                avatarInitials = "FD"
            )
        )
        add(
            ClinicUser(
                id = "staff_accountant",
                name = "Clinic Billing & Cashier",
                email = signedInEmail,
                phone = tenantPhone,
                role = UserRole.ACCOUNTANT,
                specialization = "Invoices & UPI Ledger",
                avatarInitials = "AC"
            )
        )
        add(
            ClinicUser(
                id = "staff_pharmacist",
                name = "Pharmacy Counter",
                email = signedInEmail,
                phone = tenantPhone,
                role = UserRole.PHARMACIST,
                specialization = "Stock & Dispensing",
                avatarInitials = "PH"
            )
        )
        add(
            ClinicUser(
                id = leadDoc?.id ?: "staff_owner",
                name = leadDoc?.name ?: "Clinic Owner",
                email = signedInEmail,
                phone = tenantPhone,
                role = UserRole.CLINIC_OWNER,
                specialization = leadDoc?.specialization ?: "Full Clinic Director",
                councilRegistrationNo = leadDoc?.councilRegistrationNo ?: "REG-OWNER",
                qualification = leadDoc?.qualification ?: "MD / Director",
                avatarInitials = leadDoc?.avatarInitials ?: "OW"
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Switch Doctor / Staff View",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select a registered Doctor (scoped to their own patients) or Clinic Admin/Desk role (full clinic view):",
                    fontSize = 12.sp,
                    color = MedicalOnSurfaceVariant
                )
                staffProfiles.forEach { profile ->
                    val isSelected = currentUser.id == profile.id && currentUser.role == profile.role
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) NavyPrimaryContainer else MedicalSurfaceVariant),
                        shape = RoundedCornerShape(8.dp),
                        onClick = { onSelectUser(profile) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${profile.name} (${profile.role.label})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Text(
                                text = if (profile.role == UserRole.DOCTOR) {
                                    "${profile.specialization} • Sees own assigned patients + clinic total"
                                } else {
                                    profile.specialization.ifBlank { profile.role.description }
                                },
                                fontSize = 11.sp,
                                color = MedicalOnSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
