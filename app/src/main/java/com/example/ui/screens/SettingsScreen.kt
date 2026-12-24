package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppSettingsEntity
import com.example.data.model.BackupData
import com.example.data.model.BackupFileInfo
import com.example.data.model.RestoreResult
import com.example.data.remote.CloudSyncResult
import com.example.data.remote.SmsBalanceResult
import com.example.data.remote.SmsSendResult
import com.example.ui.components.AppButton
import com.example.ui.components.AppCard
import com.example.ui.components.AppTextField
import com.example.ui.components.AppearanceCard
import com.example.ui.components.ReceiptDesignCard
import com.example.ui.components.ScreenHeader
import com.example.ui.components.SegmentedControl
import com.example.ui.components.screenBackground
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.DebtRed
import com.example.ui.theme.FarmGreen
import com.example.util.DatabaseBackupHelper
import com.example.util.Formatters
import com.example.util.receiptLook
import com.example.util.withReceiptLook
import java.io.File

enum class SettingsTab(val title: String, val icon: ImageVector, val subtitle: String) {
    PROFILE("Business", Icons.Outlined.Storefront, "Appearance, business details and payment info"),
    BACKUP("Backup", Icons.Outlined.CloudSync, "Cloud sync and phone backups"),
    SMS("SMS", Icons.Outlined.Sms, "SMS gateway and automatic alerts")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettingsEntity,
    onSaveSettings: (AppSettingsEntity) -> Unit,
    onTestSms: ((testPhone: String, (SmsSendResult) -> Unit) -> Unit)? = null,
    onCheckBalance: ((apiKey: String, (SmsBalanceResult) -> Unit) -> Unit)? = null,
    isTestingSms: Boolean = false,
    lastBackupTime: Long = 0L,
    lastBackupStatus: String = "Auto-backup scheduled",
    lastBackupCount: Int = 0,
    savedBackupFiles: List<BackupFileInfo> = emptyList(),
    isBackingUp: Boolean = false,
    isRestoring: Boolean = false,
    onManualBackup: ((onSuccess: (File, BackupData) -> Unit, onError: (String) -> Unit) -> Unit)? = null,
    onRestoreUri: ((Uri, onResult: (RestoreResult) -> Unit) -> Unit)? = null,
    onRestoreFile: ((File, onResult: (RestoreResult) -> Unit) -> Unit)? = null,
    onSaveBackupToUri: ((Uri, BackupData, onResult: (Boolean) -> Unit) -> Unit)? = null,
    onRefreshBackups: (() -> Unit)? = null,
    // Cloud Sync parameters
    isCloudSyncing: Boolean = false,
    cloudSyncStatusMsg: String? = null,
    onSyncToCloud: ((url: String, key: String, (CloudSyncResult) -> Unit) -> Unit)? = null,
    onRestoreFromCloud: ((url: String, key: String, (RestoreResult) -> Unit) -> Unit)? = null,
    onTestCloudConnection: ((url: String, key: String, (CloudSyncResult) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(SettingsTab.PROFILE) }

    // Form states
    var businessName by remember(settings) { mutableStateOf(settings.businessName) }
    var businessTagline by remember(settings) { mutableStateOf(settings.businessTagline) }
    var businessPhone by remember(settings) { mutableStateOf(settings.businessPhone) }
    var momoPaymentDetails by remember(settings) { mutableStateOf(settings.momoPaymentDetails) }
    var currencySymbol by remember(settings) { mutableStateOf(settings.currencySymbol) }
    val savedReceiptLook = settings.receiptLook()
    var receiptLook by remember(savedReceiptLook) { mutableStateOf(savedReceiptLook) }

    // Cloud Sync fields
    var cloudSyncUrl by remember(settings) { mutableStateOf(settings.cloudSyncUrl) }
    var cloudSyncSecretKey by remember(settings) { mutableStateOf(settings.cloudSyncSecretKey) }
    var cloudAutoSyncOnSale by remember(settings) { mutableStateOf(settings.cloudAutoSyncOnSale) }
    var showSecretKey by remember { mutableStateOf(false) }
    var testCloudResultStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isTestingCloudConn by remember { mutableStateOf(false) }
    var showSetupGuideDialog by remember { mutableStateOf(false) }
    var showConfirmCloudRestoreDialog by remember { mutableStateOf(false) }

    // SMS fields
    var smsApiKey by remember(settings) { mutableStateOf(settings.smsApiKey) }
    var smsSenderId by remember(settings) { mutableStateOf(settings.smsSenderId) }
    var smsAutoSendOnSale by remember(settings) { mutableStateOf(settings.smsAutoSendOnSale) }
    var smsAutoSendOnPayment by remember(settings) { mutableStateOf(settings.smsAutoSendOnPayment) }
    var showApiKey by remember { mutableStateOf(false) }
    var testPhoneInput by remember { mutableStateOf("") }
    var testResultStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isCheckingBalance by remember { mutableStateOf(false) }
    var balanceResultText by remember { mutableStateOf<String?>(null) }

    // Backup dialog states
    var pendingBackupDataForSave by remember { mutableStateOf<BackupData?>(null) }
    var recentBackupSuccessData by remember { mutableStateOf<Pair<File, BackupData>?>(null) }
    var fileToConfirmRestore by remember { mutableStateOf<File?>(null) }
    var uriToConfirmRestore by remember { mutableStateOf<Uri?>(null) }

    // Track unsaved changes for prominent feedback
    val hasUnsavedChanges = remember(
        businessName, businessTagline, businessPhone, momoPaymentDetails, currencySymbol, receiptLook,
        cloudSyncUrl, cloudSyncSecretKey, cloudAutoSyncOnSale,
        smsApiKey, smsSenderId, smsAutoSendOnSale, smsAutoSendOnPayment,
        settings
    ) {
        businessName.trim() != settings.businessName ||
        businessTagline.trim() != settings.businessTagline ||
        businessPhone.trim() != settings.businessPhone ||
        momoPaymentDetails.trim() != settings.momoPaymentDetails ||
        currencySymbol.trim() != settings.currencySymbol ||
        receiptLook.trimmed() != savedReceiptLook ||
        cloudSyncUrl.trim() != settings.cloudSyncUrl ||
        cloudSyncSecretKey.trim() != settings.cloudSyncSecretKey ||
        cloudAutoSyncOnSale != settings.cloudAutoSyncOnSale ||
        smsApiKey.trim() != settings.smsApiKey ||
        smsSenderId.trim() != settings.smsSenderId ||
        smsAutoSendOnSale != settings.smsAutoSendOnSale ||
        smsAutoSendOnPayment != settings.smsAutoSendOnPayment
    }

    val currentSettingsSnapshot = remember(
        businessName, businessTagline, businessPhone, momoPaymentDetails, currencySymbol, receiptLook,
        cloudSyncUrl, cloudSyncSecretKey, cloudAutoSyncOnSale,
        smsApiKey, smsSenderId, smsAutoSendOnSale, smsAutoSendOnPayment,
        settings
    ) {
        settings.copy(
            businessName = businessName.trim(),
            businessTagline = businessTagline.trim(),
            businessPhone = businessPhone.trim(),
            momoPaymentDetails = momoPaymentDetails.trim(),
            smsApiKey = smsApiKey.trim(),
            smsSenderId = smsSenderId.trim(),
            smsAutoSendOnSale = smsAutoSendOnSale,
            smsAutoSendOnPayment = smsAutoSendOnPayment,
            currencySymbol = currencySymbol.trim(),
            cloudSyncUrl = cloudSyncUrl.trim(),
            cloudSyncSecretKey = cloudSyncSecretKey.trim(),
            cloudAutoSyncOnSale = cloudAutoSyncOnSale
        ).let { if (receiptLook.trimmed() == savedReceiptLook) it else it.withReceiptLook(receiptLook) }
    }

    // Document Launchers
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null && pendingBackupDataForSave != null) {
            onSaveBackupToUri?.invoke(uri, pendingBackupDataForSave!!) {
                pendingBackupDataForSave = null
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            uriToConfirmRestore = uri
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.screenBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // Save bar only appears when there is something to save.
            AnimatedVisibility(visible = hasUnsavedChanges, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = 16.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unsaved changes", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Save to apply them", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        AppButton(
                            text = "Save",
                            icon = Icons.Outlined.Check,
                            onClick = {
                                onSaveSettings(currentSettingsSnapshot)
                                Toast.makeText(context, "Settings saved", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("save_settings_button")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = SIDE, end = SIDE, top = 10.dp)) {
                ScreenHeader(title = "Settings", subtitle = selectedTab.subtitle)
                Spacer(modifier = Modifier.height(12.dp))
                SegmentedControl(
                    options = SettingsTab.entries,
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    label = { it.title }
                )
            }

            // Tab Content with Smooth Scrolling
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = SIDE),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (selectedTab) {
                        SettingsTab.PROFILE -> {
                            AppearanceCard()
                            ProfileTabContent(
                                businessName = businessName,
                                onBusinessNameChange = { businessName = it },
                                businessTagline = businessTagline,
                                onBusinessTaglineChange = { businessTagline = it },
                                businessPhone = businessPhone,
                                onBusinessPhoneChange = { businessPhone = it },
                                momoPaymentDetails = momoPaymentDetails,
                                onMomoPaymentDetailsChange = { momoPaymentDetails = it },
                                currencySymbol = currencySymbol,
                                onCurrencySymbolChange = { currencySymbol = it }
                            )
                            ReceiptDesignCard(currentSettingsSnapshot, receiptLook) { receiptLook = it }
                        }
                        SettingsTab.BACKUP -> {
                            BackupTabContent(
                                context = context,
                                settings = settings,
                                cloudSyncUrl = cloudSyncUrl,
                                onCloudSyncUrlChange = {
                                    cloudSyncUrl = it
                                    testCloudResultStatus = null
                                },
                                cloudSyncSecretKey = cloudSyncSecretKey,
                                onCloudSyncSecretKeyChange = {
                                    cloudSyncSecretKey = it
                                    testCloudResultStatus = null
                                },
                                showSecretKey = showSecretKey,
                                onToggleShowSecretKey = { showSecretKey = !showSecretKey },
                                isTestingCloudConn = isTestingCloudConn,
                                testCloudResultStatus = testCloudResultStatus,
                                isCloudSyncing = isCloudSyncing,
                                onTestCloudConnection = {
                                    if (cloudSyncUrl.isBlank()) {
                                        testCloudResultStatus = Pair(false, "Please enter your Sync URL first")
                                        return@BackupTabContent
                                    }
                                    isTestingCloudConn = true
                                    testCloudResultStatus = null
                                    onTestCloudConnection?.invoke(cloudSyncUrl.trim(), cloudSyncSecretKey.trim()) { res ->
                                        isTestingCloudConn = false
                                        testCloudResultStatus = Pair(res.success, res.message)
                                    }
                                },
                                onSyncToCloud = {
                                    onSyncToCloud?.invoke(cloudSyncUrl.trim(), cloudSyncSecretKey.trim()) { res ->
                                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                    }
                                },
                                onRequestCloudRestore = { showConfirmCloudRestoreDialog = true },
                                onShowSetupGuide = { showSetupGuideDialog = true },
                                lastBackupTime = lastBackupTime,
                                isBackingUp = isBackingUp,
                                isRestoring = isRestoring,
                                onManualBackup = {
                                    onManualBackup?.invoke(
                                        { file, backupData ->
                                            recentBackupSuccessData = Pair(file, backupData)
                                        },
                                        { errorMsg ->
                                            Toast.makeText(context, "Backup failed: $errorMsg", Toast.LENGTH_LONG).show()
                                        }
                                    )
                                },
                                onOpenFilePicker = {
                                    openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                savedBackupFiles = savedBackupFiles,
                                onConfirmFileRestore = { file -> fileToConfirmRestore = file }
                            )
                        }
                        SettingsTab.SMS -> {
                            SmsTabContent(
                                context = context,
                                smsApiKey = smsApiKey,
                                onSmsApiKeyChange = {
                                    smsApiKey = it.trim()
                                    balanceResultText = null
                                },
                                showApiKey = showApiKey,
                                onToggleShowApiKey = { showApiKey = !showApiKey },
                                isCheckingBalance = isCheckingBalance,
                                balanceResultText = balanceResultText,
                                onCheckBalance = {
                                    if (onCheckBalance != null && smsApiKey.isNotBlank()) {
                                        isCheckingBalance = true
                                        balanceResultText = null
                                        onCheckBalance(smsApiKey) { res ->
                                            isCheckingBalance = false
                                            balanceResultText = when (res) {
                                                is SmsBalanceResult.Success -> "Units: ${res.balanceText}"
                                                is SmsBalanceResult.Failure -> "Failed: ${res.errorMessage}"
                                            }
                                        }
                                    }
                                },
                                smsSenderId = smsSenderId,
                                onSmsSenderIdChange = { smsSenderId = it.take(11) },
                                smsAutoSendOnSale = smsAutoSendOnSale,
                                onToggleAutoSendSale = { smsAutoSendOnSale = it },
                                smsAutoSendOnPayment = smsAutoSendOnPayment,
                                onToggleAutoSendPayment = { smsAutoSendOnPayment = it },
                                testPhoneInput = testPhoneInput,
                                onTestPhoneInputChange = { testPhoneInput = it },
                                isTestingSms = isTestingSms,
                                testResultStatus = testResultStatus,
                                onSendTestSms = {
                                    if (onTestSms != null && testPhoneInput.isNotBlank() && smsApiKey.isNotBlank()) {
                                        testResultStatus = null
                                        onTestSms(testPhoneInput) { result ->
                                            when (result) {
                                                is SmsSendResult.Success -> testResultStatus = Pair(true, result.responseMessage)
                                                is SmsSendResult.Failure -> testResultStatus = Pair(false, result.errorMessage)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    // ==========================================
    // Modals & Dialogs
    // ==========================================

    // 1. Successful Backup Details Dialog
    recentBackupSuccessData?.let { (file, data) ->
        AlertDialog(
            onDismissRequest = { recentBackupSuccessData = null },
            icon = {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = FarmGreen, modifier = Modifier.size(36.dp))
            },
            title = {
                Text("Database Backup Complete", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your business data has been exported to your phone's storage:")
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("• Products: ${data.summary.totalProducts}", style = MaterialTheme.typography.bodySmall)
                            Text("• Customers: ${data.summary.totalCustomers}", style = MaterialTheme.typography.bodySmall)
                            Text("• Sales Invoices: ${data.summary.totalSalesOrders}", style = MaterialTheme.typography.bodySmall)
                            Text("• Payment Records: ${data.summary.totalPayments}", style = MaterialTheme.typography.bodySmall)
                            Text("• Inventory History: ${data.summary.totalInventoryLogs}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        text = "File: ${file.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shareIntent = DatabaseBackupHelper.createShareIntent(context, file)
                        context.startActivity(Intent.createChooser(shareIntent, "Share Database Backup"))
                        recentBackupSuccessData = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share JSON")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            pendingBackupDataForSave = data
                            val dateStr = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                            createDocumentLauncher.launch("biztrack_backup_$dateStr.json")
                            recentBackupSuccessData = null
                        }
                    ) {
                        Text("Save to Folder")
                    }
                    TextButton(onClick = { recentBackupSuccessData = null }) {
                        Text("Done")
                    }
                }
            }
        )
    }

    // 2. Confirm Restore from Local File Dialog
    fileToConfirmRestore?.let { file ->
        AlertDialog(
            onDismissRequest = { fileToConfirmRestore = null },
            icon = {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            },
            title = {
                Text("Restore Database from File?", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Restoring from: ${file.name}")
                    Text(
                        "This will merge and update all products, customer ledgers, sales orders, and settings in your active database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetFile = file
                        fileToConfirmRestore = null
                        onRestoreFile?.invoke(targetFile) { result ->
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand)
                ) {
                    Text("Confirm Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToConfirmRestore = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3. Confirm Restore from External URI Dialog
    uriToConfirmRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { uriToConfirmRestore = null },
            icon = {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            },
            title = {
                Text("Restore Database from Selected File?", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("You selected a backup file to import.")
                    Text(
                        "This will read the JSON backup and restore all products, customer balances, sales records, and settings into your database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetUri = uri
                        uriToConfirmRestore = null
                        onRestoreUri?.invoke(targetUri) { result ->
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand)
                ) {
                    Text("Confirm Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { uriToConfirmRestore = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 4. Confirm Restore from Cloud MySQL Dialog
    if (showConfirmCloudRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmCloudRestoreDialog = false },
            icon = {
                Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            },
            title = {
                Text("Pull & Restore from Cloud MySQL?", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This will fetch all products, customers, debt balances, and sales records from your MySQL server and merge them into this phone's database.")
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Target: ${cloudSyncUrl.ifBlank { "Not set" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmCloudRestoreDialog = false
                        onRestoreFromCloud?.invoke(cloudSyncUrl.trim(), cloudSyncSecretKey.trim()) { result ->
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand)
                ) {
                    Text("Start Cloud Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCloudRestoreDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // 5. Namecheap Setup Guide Dialog
    if (showSetupGuideDialog) {
        AlertDialog(
            onDismissRequest = { showSetupGuideDialog = false },
            icon = {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            },
            title = {
                Text("Cloud sync setup guide", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Follow these 3 quick steps on your cPanel hosting account:",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("1. Create MySQL Database", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Text("Log into cPanel -> 'MySQL Databases'. Create a database and user, grant all privileges, and note the username & password.", style = MaterialTheme.typography.bodySmall)

                            Spacer(modifier = Modifier.height(4.dp))
                            Text("2. Import schema.sql", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Text("Open phpMyAdmin in cPanel, select your new database, and import schema.sql (provided in project assets).", style = MaterialTheme.typography.bodySmall)

                            Spacer(modifier = Modifier.height(4.dp))
                            Text("3. Upload sync.php", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            Text("Upload sync.php to your website public_html/api/sync.php. Edit the DB credentials and \$API_SECRET_KEY at the top of the file.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Text(
                        "Then enter your sync URL (e.g., https://yourdomain.com/api/sync.php) and secret key in the Cloud Sync card and tap 'Test API'.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showSetupGuideDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand)
                ) {
                    Text("Got it")
                }
            }
        )
    }
}

// ==========================================
// 1. PROFILE TAB CONTENT
// ==========================================
@Composable
private fun ProfileTabContent(
    businessName: String,
    onBusinessNameChange: (String) -> Unit,
    businessTagline: String,
    onBusinessTaglineChange: (String) -> Unit,
    businessPhone: String,
    onBusinessPhoneChange: (String) -> Unit,
    momoPaymentDetails: String,
    onMomoPaymentDetailsChange: (String) -> Unit,
    currencySymbol: String,
    onCurrencySymbolChange: (String) -> Unit
) {
    AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(BrandGreenPrimary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Storefront, contentDescription = null, tint = BrandGreenPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Business identity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Appears on receipts, invoices & debtor reminders",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            AppTextField(
                value = businessName,
                onValueChange = onBusinessNameChange,
                label = "Business Name",
                placeholder = "e.g. BizTrack Store",
                singleLine = true,
                leadingIcon = Icons.Outlined.Business,
                modifier = Modifier.fillMaxWidth()
            )

            AppTextField(
                value = businessTagline,
                onValueChange = onBusinessTaglineChange,
                label = "Tagline / Slogan",
                placeholder = "e.g. Quality you can trust",
                singleLine = true,
                leadingIcon = Icons.Outlined.FormatQuote,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppTextField(
                    value = businessPhone,
                    onValueChange = onBusinessPhoneChange,
                    label = "Contact Phone",
                    placeholder = "024 000 0000",
                    singleLine = true,
                    keyboardType = KeyboardType.Phone,
                    leadingIcon = Icons.Outlined.Phone,
                    modifier = Modifier.weight(1.5f)
                )

                AppTextField(
                    value = currencySymbol,
                    onValueChange = onCurrencySymbolChange,
                    label = "Currency",
                    placeholder = "GH₵",
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            AppTextField(
                value = momoPaymentDetails,
                onValueChange = onMomoPaymentDetailsChange,
                label = "Mobile Money / Payment Instructions",
                placeholder = "e.g. MTN MoMo: 0244XXXXXX (BizTrack Store)",
                supportingText = "Included automatically in customer receipts & debt reminders",
                singleLine = false,
                leadingIcon = Icons.Outlined.Payment,
                fieldModifier = Modifier.testTag("momo_details_input")
            )
        }
    }
}

// ==========================================
// 2. BACKUP & CLOUD SYNC TAB CONTENT
// ==========================================
@Composable
private fun BackupTabContent(
    context: android.content.Context,
    settings: AppSettingsEntity,
    cloudSyncUrl: String,
    onCloudSyncUrlChange: (String) -> Unit,
    cloudSyncSecretKey: String,
    onCloudSyncSecretKeyChange: (String) -> Unit,
    showSecretKey: Boolean,
    onToggleShowSecretKey: () -> Unit,
    isTestingCloudConn: Boolean,
    testCloudResultStatus: Pair<Boolean, String>?,
    isCloudSyncing: Boolean,
    onTestCloudConnection: () -> Unit,
    onSyncToCloud: () -> Unit,
    onRequestCloudRestore: () -> Unit,
    onShowSetupGuide: () -> Unit,
    lastBackupTime: Long,
    isBackingUp: Boolean,
    isRestoring: Boolean,
    onManualBackup: () -> Unit,
    onOpenFilePicker: () -> Unit,
    savedBackupFiles: List<BackupFileInfo>,
    onConfirmFileRestore: (File) -> Unit
) {
    var expandedCloudCard by remember { mutableStateOf(true) }
    var expandedPhoneCard by remember { mutableStateOf(true) }

    // Section 1: Namecheap Cloud Database
    AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedCloudCard = !expandedCloudCard },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "MySQL cloud sync",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.cloudSyncUrl.isNotBlank()) "Connected to remote server" else "Tap to configure remote sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onShowSetupGuide,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(Icons.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Guide", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { expandedCloudCard = !expandedCloudCard }) {
                        Icon(
                            imageVector = if (expandedCloudCard) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null
                        )
                    }
                }
            }

            if (expandedCloudCard) {
                // Status Banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (settings.cloudSyncUrl.isNotBlank()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.CloudDone,
                            contentDescription = null,
                            tint = if (settings.cloudSyncUrl.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (settings.lastCloudSyncTime > 0L) {
                                    "Last synced: ${Formatters.formatDate(settings.lastCloudSyncTime)}"
                                } else {
                                    "Remote database sync active"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = settings.lastCloudSyncStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Inputs
                AppTextField(
                    value = cloudSyncUrl,
                    onValueChange = onCloudSyncUrlChange,
                    label = "Sync endpoint URL",
                    placeholder = "https://yourdomain.com/api/sync.php",
                    leadingIcon = Icons.Outlined.Language,
                    singleLine = true,
                    fieldModifier = Modifier.testTag("cloud_sync_url_input")
                )

                AppTextField(
                    value = cloudSyncSecretKey,
                    onValueChange = onCloudSyncSecretKeyChange,
                    label = "Secret API Key (X-Api-Key)",
                    placeholder = "Matches \$API_SECRET_KEY in sync.php",
                    leadingIcon = Icons.Outlined.VpnKey,
                    trailing = {
                        IconButton(onClick = onToggleShowSecretKey) {
                            Icon(
                                imageVector = if (showSecretKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showSecretKey) "Hide key" else "Show key"
                            )
                        }
                    },
                    visualTransformation = if (showSecretKey) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    fieldModifier = Modifier.testTag("cloud_sync_key_input")
                )

                // Test Connection Status Banner
                testCloudResultStatus?.let { (success, message) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = if (success) AppTheme.status.successContainer else AppTheme.status.dangerContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (success) Icons.Outlined.CheckCircle else Icons.Outlined.Error,
                                contentDescription = null,
                                tint = if (success) FarmGreen else DebtRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (success) FarmGreen else DebtRed
                            )
                        }
                    }
                }

                // Action Buttons: Hick's Law - 1 primary, 2 secondary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onTestCloudConnection,
                        enabled = !isTestingCloudConn && !isCloudSyncing,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isTestingCloudConn) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testing...", style = MaterialTheme.typography.labelSmall)
                        } else {
                            Icon(Icons.Outlined.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test API", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Button(
                        onClick = onSyncToCloud,
                        enabled = !isCloudSyncing && cloudSyncUrl.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        if (isCloudSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Syncing...", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
                        } else {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync to Cloud", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onRequestCloudRestore,
                    enabled = !isCloudSyncing && cloudSyncUrl.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restore Database from Cloud MySQL", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    // Section 2: Local Phone Database & 24h WorkManager
    AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedPhoneCard = !expandedPhoneCard },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(BrandGreenPrimary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, tint = BrandGreenPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Phone Storage & Auto-Backup",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "24h periodic JSON snapshot on device",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = AppTheme.status.successContainer
                ) {
                    Text(
                        text = "Auto Active",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = FarmGreen,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (expandedPhoneCard) {
                // Info Banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = AppTheme.status.successContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, AppTheme.status.success.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Last Auto-Backup",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (lastBackupTime > 0) Formatters.formatDate(lastBackupTime) else "Scheduled every 24 hours",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = FarmGreen
                            )
                        }
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = FarmGreen, modifier = Modifier.size(22.dp))
                    }
                }

                // Quick Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onManualBackup,
                        enabled = !isBackingUp && !isRestoring,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("manual_backup_now_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand)
                    ) {
                        if (isBackingUp) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saving...", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup Now", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenFilePicker,
                        enabled = !isBackingUp && !isRestoring,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("restore_from_file_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = BrandGreenPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore File", color = BrandGreenPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Saved Backups List (Miller's law: limit 3-5 latest)
                if (savedBackupFiles.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Text(
                        text = "Recent Local Backups (${savedBackupFiles.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        savedBackupFiles.take(4).forEach { backupInfo ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.Description, contentDescription = null, tint = BrandGreenPrimary, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = backupInfo.fileName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${backupInfo.formattedDate} • ${backupInfo.formattedSize}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = {
                                                val file = File(backupInfo.filePath)
                                                if (file.exists()) {
                                                    val shareIntent = DatabaseBackupHelper.createShareIntent(context, file)
                                                    context.startActivity(Intent.createChooser(shareIntent, "Share Database Backup"))
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = BrandGreenPrimary, modifier = Modifier.size(15.dp))
                                        }

                                        Button(
                                            onClick = { onConfirmFileRestore(File(backupInfo.filePath)) },
                                            shape = RoundedCornerShape(6.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("Restore", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. SMS GATEWAY TAB CONTENT
// ==========================================
@Composable
private fun SmsTabContent(
    context: android.content.Context,
    smsApiKey: String,
    onSmsApiKeyChange: (String) -> Unit,
    showApiKey: Boolean,
    onToggleShowApiKey: () -> Unit,
    isCheckingBalance: Boolean,
    balanceResultText: String?,
    onCheckBalance: () -> Unit,
    smsSenderId: String,
    onSmsSenderIdChange: (String) -> Unit,
    smsAutoSendOnSale: Boolean,
    onToggleAutoSendSale: (Boolean) -> Unit,
    smsAutoSendOnPayment: Boolean,
    onToggleAutoSendPayment: (Boolean) -> Unit,
    testPhoneInput: String,
    onTestPhoneInputChange: (String) -> Unit,
    isTestingSms: Boolean,
    testResultStatus: Pair<Boolean, String>?,
    onSendTestSms: () -> Unit
) {
    AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(BrandGreenPrimary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, tint = BrandGreenPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "SMSOnlineGH Gateway",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Automated transaction receipts & debtor alerts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TextButton(
                    onClick = {
                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.smsonlinegh.com/"))
                        context.startActivity(browserIntent)
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Portal", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(12.dp))
                }
            }

            // Connection Status
            val isConfigured = smsApiKey.isNotBlank()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (isConfigured) AppTheme.status.successContainer else AppTheme.status.warningContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isConfigured) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                        contentDescription = null,
                        tint = if (isConfigured) FarmGreen else AppTheme.status.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isConfigured) "Service Connected • Ready for alerts" else "API Key Required for automatic SMS delivery",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isConfigured) FarmGreen else AppTheme.status.onWarningContainer
                    )
                }
            }

            // API Key Input
            AppTextField(
                value = smsApiKey,
                onValueChange = onSmsApiKeyChange,
                label = "SMSOnlineGH API Key",
                placeholder = "Paste API key from SMSOnlineGH dashboard",
                singleLine = true,
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    IconButton(onClick = onToggleShowApiKey) {
                        Icon(
                            imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showApiKey) "Hide API Key" else "Show API Key"
                        )
                    }
                },
                fieldModifier = Modifier.testTag("sms_api_key_input")
            )

            // Balance Check Row
            if (smsApiKey.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onCheckBalance,
                        enabled = !isCheckingBalance,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        if (isCheckingBalance) {
                            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Checking...", style = MaterialTheme.typography.labelSmall)
                        } else {
                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Verify Key & Balance", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    balanceResultText?.let { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (!text.startsWith("Failed")) FarmGreen else DebtRed
                        )
                    }
                }
            }

            // Sender ID
            AppTextField(
                value = smsSenderId,
                onValueChange = onSmsSenderIdChange,
                label = "Sender ID (Max 11 characters)",
                placeholder = "BizTrack",
                singleLine = true,
                supportingText = "${smsSenderId.length}/11 chars • Must match approved sender name on SMSOnlineGH",
                fieldModifier = Modifier.testTag("sms_sender_id_input")
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Automated Triggers Section
            Text(
                text = "AUTOMATED NOTIFICATION TRIGGERS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = BrandGreenPrimary
            )

            // Trigger 1: Sales
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-send on New Sale", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Sends instant receipt directly to customer upon checkout", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = smsAutoSendOnSale,
                    onCheckedChange = onToggleAutoSendSale,
                    modifier = Modifier.testTag("toggle_auto_sms_sale")
                )
            }

            // Trigger 2: Payments
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-send on Debt Payment", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Sends payment acknowledgment & remaining debt update", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = smsAutoSendOnPayment,
                    onCheckedChange = onToggleAutoSendPayment,
                    modifier = Modifier.testTag("toggle_auto_sms_payment")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Test SMS Tool
            Text(
                text = "SEND A TEST SMS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppTextField(
                    value = testPhoneInput,
                    onValueChange = onTestPhoneInputChange,
                    placeholder = "0244123456",
                    singleLine = true,
                    keyboardType = KeyboardType.Phone,
                    modifier = Modifier.weight(1f),
                    fieldModifier = Modifier.testTag("test_sms_phone_input")
                )

                Button(
                    onClick = onSendTestSms,
                    enabled = !isTestingSms && testPhoneInput.isNotBlank() && smsApiKey.isNotBlank(),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("send_test_sms_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.brand, contentColor = AppTheme.status.onBrand)
                ) {
                    if (isTestingSms) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test")
                    }
                }
            }

            testResultStatus?.let { (success, message) ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (success) AppTheme.status.successContainer else AppTheme.status.dangerContainer
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (success) Icons.Outlined.CheckCircle else Icons.Outlined.Error,
                            contentDescription = null,
                            tint = if (success) FarmGreen else DebtRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (success) FarmGreen else DebtRed
                        )
                    }
                }
            }
        }
    }
}
