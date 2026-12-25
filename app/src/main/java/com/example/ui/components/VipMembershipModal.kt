package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DailyUsageRecord
import com.example.data.model.MyanmarPaymentConfig
import com.example.data.model.VipActivationSource
import com.example.data.model.VipEntitlement
import com.example.data.model.VipMembershipPolicy
import com.example.data.model.VipPaymentRequest
import com.example.data.model.VipPaymentRequestStatus
import com.example.data.model.VipPlanConfig
import com.example.data.model.VipTier
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import com.example.ui.theme.withMyanmarSupport
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VipGoldAccent = Color(0xFFD97706)
private val VipProAccent = Color(0xFF7C3AED)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VipMembershipScreen(
    isAdminUser: Boolean,
    vipEntitlement: VipEntitlement,
    vipPlans: List<VipPlanConfig>,
    myanmarPaymentConfig: MyanmarPaymentConfig,
    dailyUsage: DailyUsageRecord,
    userPaymentRequests: List<VipPaymentRequest>,
    actionInFlight: Boolean,
    onRedeemKey: (rawCode: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onSubmitPaymentRequest: (
        tier: VipTier,
        amountMmk: Long,
        paymentMethod: String,
        transactionRef: String,
        receiptUri: Uri?,
        userNote: String,
        durationDays: Int,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sanitizedPlans = remember(vipPlans) { VipMembershipPolicy.sanitizePlans(vipPlans) }
    val effectiveTier = remember(vipEntitlement, isAdminUser) {
        if (isAdminUser) VipTier.VIP_V3 else vipEntitlement.effectiveTier()
    }
    val activePlan = remember(effectiveTier, sanitizedPlans, isAdminUser) {
        val plan = VipMembershipPolicy.planFor(effectiveTier, sanitizedPlans)
        if (isAdminUser) plan.copy(allowsImageGeneration = true) else plan
    }

    var keyCodeInput by remember { mutableStateOf("") }
    var keyFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    var selectedPurchaseTier by remember { mutableStateOf(VipTier.VIP_V1) }
    var selectedMethod by remember { mutableStateOf("KBZPay") }
    var transactionRefInput by remember { mutableStateOf("") }
    var userNoteInput by remember { mutableStateOf("") }
    var selectedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var paymentFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedReceiptUri = uri
        }
    }

    val expiryDateStr = remember(vipEntitlement.vipExpiresAtMs) {
        if (vipEntitlement.vipExpiresAtMs > 0L) {
            SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(vipEntitlement.vipExpiresAtMs))
        } else ""
    }

    val effectivePayment = remember(myanmarPaymentConfig) {
        myanmarPaymentConfig.effectiveWithDefaults()
    }
    val remainingCredits = remember(vipEntitlement, sanitizedPlans) {
        vipEntitlement.effectiveRemainingCredits(plans = sanitizedPlans)
    }
    val dailyCreditQuota = remember(vipEntitlement, sanitizedPlans) {
        vipEntitlement.dailyCreditQuota(plans = sanitizedPlans)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vip_screen_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = VipGoldAccent
                        )
                        Text(
                            text = "VIP Plans (MMK)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Current Membership & Daily Credits Status
                val cardAccent = when {
                    isAdminUser || effectiveTier == VipTier.VIP_V3 -> VipProAccent
                    effectiveTier != VipTier.FREE -> VipGoldAccent
                    else -> MaterialTheme.colorScheme.primary
                }
                ClaySurface(
                    cornerRadius = 20.dp,
                    accentColor = cardAccent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAdminUser) "Admin Pro Access" else "Current Tier: ${activePlan.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val subtitle = when {
                                    isAdminUser -> "Verified Admin · All features unlocked"
                                    effectiveTier != VipTier.FREE && expiryDateStr.isNotBlank() ->
                                        "Active · ${vipEntitlement.remainingDurationLabel()} (until $expiryDateStr)"
                                    vipEntitlement.isExpired() -> "Previous VIP expired ($expiryDateStr) · Renew below"
                                    else -> "Free tier · Upgrade via MMK Payment or VIP Key"
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (effectiveTier != VipTier.FREE || isAdminUser) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = cardAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = if (isAdminUser) "Admin" else activePlan.tier.badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cardAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        if (!isAdminUser && effectiveTier != VipTier.FREE && dailyCreditQuota > 0) {
                            UsageProgressRow(
                                label = "Daily Credits (${dailyUsage.dateKey}) · Refreshes daily",
                                used = (dailyCreditQuota - remainingCredits).coerceIn(0, dailyCreditQuota),
                                limit = dailyCreditQuota,
                                customValueLabel = "$remainingCredits / $dailyCreditQuota Credits left"
                            )
                        } else if (!isAdminUser) {
                            UsageProgressRow(
                                label = "Free Daily Access (${dailyUsage.dateKey})",
                                used = dailyUsage.chatCount,
                                limit = activePlan.dailyChatLimit,
                                customValueLabel = "${(activePlan.dailyChatLimit - dailyUsage.chatCount).coerceAtLeast(0)} / ${activePlan.dailyChatLimit} starter chats"
                            )
                        }
                    }
                }

                // 2. Redeem VIP Key
                ClaySurface(
                    cornerRadius = 20.dp,
                    accentColor = VipProAccent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = VipProAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Redeem VIP Key",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Received a one-time VIP activation code from Admin (e.g. FC-V1-XXXX-XXXX)? Enter it below for instant verification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = keyCodeInput,
                                onValueChange = { keyCodeInput = it.uppercase(Locale.US) },
                                label = { Text("VIP Key Code") },
                                placeholder = { Text("FC-V1-8A4D-91C2") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vip_key_input")
                            )
                            Button(
                                onClick = {
                                    keyFeedback = null
                                    onRedeemKey(keyCodeInput) { ok, msg ->
                                        keyFeedback = ok to msg
                                        if (ok) keyCodeInput = ""
                                    }
                                },
                                enabled = !actionInFlight && keyCodeInput.trim().length >= 6,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("vip_redeem_key_button")
                            ) {
                                if (actionInFlight) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text("Redeem", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        keyFeedback?.let { (ok, msg) ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (ok) EmeraldSuccess else CrimsonError
                            )
                        }
                    }
                }

                // 3. VIP Plans (MMK)
                Text(
                    text = "VIP Membership Tiers (MMK)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                sanitizedPlans.filter { it.tier != VipTier.FREE }.forEach { plan ->
                    val isSelected = selectedPurchaseTier == plan.tier
                    val isCurrentActive = !isAdminUser && effectiveTier == plan.tier
                    val tierColor = when (plan.tier) {
                        VipTier.VIP_V3 -> VipProAccent
                        VipTier.VIP_V2 -> VipGoldAccent
                        else -> MaterialTheme.colorScheme.primary
                    }
                    ClaySurface(
                        cornerRadius = 18.dp,
                        accentColor = if (isSelected) tierColor else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = plan.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (isCurrentActive) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = EmeraldSuccess.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = EmeraldSuccess,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${plan.durationDays} day · ${plan.dailyCreditAllocation} Daily Credits",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tierColor
                                    )
                                }
                                Text(
                                    text = VipMembershipPolicy.formatMmk(plan.priceMmk),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tierColor
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                plan.summaryFeatureLines().forEach { featureLabel ->
                                    PlanFeaturePill(featureLabel)
                                }
                            }

                            Button(
                                onClick = { selectedPurchaseTier = plan.tier },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) tierColor else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("select_vip_plan_${plan.tier.id.lowercase()}")
                            ) {
                                Text(
                                    text = if (isSelected) "Selected for Payment Below" else "Choose ${plan.title} (${VipMembershipPolicy.formatMmk(plan.priceMmk)})",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 4. Myanmar Payment Accounts & Receipt Submission
                val targetPlan = VipMembershipPolicy.planFor(selectedPurchaseTier, sanitizedPlans)
                ClaySurface(
                    cornerRadius = 20.dp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Pay ${VipMembershipPolicy.formatMmk(targetPlan.priceMmk)} (${targetPlan.title})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (effectivePayment.hasConfiguredAccounts()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (effectivePayment.kbzPayNumber.isNotBlank()) {
                                    PaymentReceiverRow(
                                        channel = "KBZPay",
                                        accountName = effectivePayment.kbzPayName,
                                        accountNumber = effectivePayment.kbzPayNumber,
                                        onCopyNumber = { num ->
                                            copyTextToClipboard(context, "KBZPay Number", num)
                                            scope.launch { snackbarHostState.showSnackbar("Copied KBZPay phone: $num") }
                                        },
                                        onCopyName = { accName ->
                                            copyTextToClipboard(context, "KBZPay Account Name", accName)
                                            scope.launch { snackbarHostState.showSnackbar("Copied account name: $accName") }
                                        }
                                    )
                                }
                                if (effectivePayment.wavePayNumber.isNotBlank()) {
                                    PaymentReceiverRow(
                                        channel = "WavePay",
                                        accountName = effectivePayment.wavePayName,
                                        accountNumber = effectivePayment.wavePayNumber,
                                        onCopyNumber = { num ->
                                            copyTextToClipboard(context, "WavePay Number", num)
                                            scope.launch { snackbarHostState.showSnackbar("Copied WavePay phone: $num") }
                                        },
                                        onCopyName = { accName ->
                                            copyTextToClipboard(context, "WavePay Account Name", accName)
                                            scope.launch { snackbarHostState.showSnackbar("Copied account name: $accName") }
                                        }
                                    )
                                }
                                if (effectivePayment.bankAccountNumber.isNotBlank()) {
                                    PaymentReceiverRow(
                                        channel = effectivePayment.bankName.ifBlank { "Bank Transfer" },
                                        accountName = effectivePayment.bankAccountName,
                                        accountNumber = effectivePayment.bankAccountNumber,
                                        onCopyNumber = { num ->
                                            copyTextToClipboard(context, "Bank Account", num)
                                            scope.launch { snackbarHostState.showSnackbar("Copied bank account number") }
                                        },
                                        onCopyName = { accName ->
                                            copyTextToClipboard(context, "Bank Account Name", accName)
                                            scope.launch { snackbarHostState.showSnackbar("Copied account name: $accName") }
                                        }
                                    )
                                }
                            }
                        }

                        if (effectivePayment.instructions.isNotBlank()) {
                            Text(
                                text = effectivePayment.instructions,
                                style = MaterialTheme.typography.bodySmall.withMyanmarSupport(effectivePayment.instructions),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = "Payment Method Used",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("KBZPay", "WavePay", "Bank Transfer").forEach { method ->
                                FilterChip(
                                    selected = selectedMethod == method,
                                    onClick = { selectedMethod = method },
                                    label = { Text(method) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = transactionRefInput,
                            onValueChange = { transactionRefInput = it },
                            label = { Text("Transaction ID / Last 6 Digits") },
                            placeholder = { Text("e.g. 0123456789 or 482910") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vip_tx_ref_input")
                        )

                        OutlinedTextField(
                            value = userNoteInput,
                            onValueChange = { userNoteInput = it },
                            label = { Text("Note for Admin (optional)") },
                            placeholder = { Text("Transfer time or sender name") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedButton(
                            onClick = {
                                receiptPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("vip_pick_receipt_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (selectedReceiptUri != null) {
                                    "Receipt Screenshot Attached (Tap to Change)"
                                } else {
                                    "Attach Payment Screenshot (Optional)"
                                }
                            )
                        }

                        selectedReceiptUri?.let { uri ->
                            AsyncImage(
                                model = uri,
                                contentDescription = "Selected payment receipt screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }

                        paymentFeedback?.let { (ok, msg) ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (ok) EmeraldSuccess else CrimsonError
                            )
                        }

                        Button(
                            onClick = {
                                paymentFeedback = null
                                onSubmitPaymentRequest(
                                    targetPlan.tier,
                                    targetPlan.priceMmk,
                                    selectedMethod,
                                    transactionRefInput,
                                    selectedReceiptUri,
                                    userNoteInput,
                                    targetPlan.durationDays
                                ) { ok, msg ->
                                    paymentFeedback = ok to msg
                                    if (ok) {
                                        transactionRefInput = ""
                                        userNoteInput = ""
                                        selectedReceiptUri = null
                                    }
                                }
                            },
                            enabled = !actionInFlight && (selectedReceiptUri != null || transactionRefInput.trim().length >= 2),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("vip_submit_payment_button")
                        ) {
                            if (actionInFlight) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = "Submit Pending ${targetPlan.title} Request",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // 5. My Payment Requests History
                if (userPaymentRequests.isNotEmpty()) {
                    Text(
                        text = "My Payment Requests (${userPaymentRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    userPaymentRequests.forEach { req ->
                        val status = VipPaymentRequestStatus.fromRaw(req.status)
                        val statusColor = when (status) {
                            VipPaymentRequestStatus.APPROVED -> EmeraldSuccess
                            VipPaymentRequestStatus.REJECTED -> CrimsonError
                            VipPaymentRequestStatus.PENDING -> AmberWarning
                        }
                        val statusIcon = when (status) {
                            VipPaymentRequestStatus.APPROVED -> Icons.Rounded.CheckCircle
                            VipPaymentRequestStatus.REJECTED -> Icons.Rounded.Block
                            VipPaymentRequestStatus.PENDING -> Icons.Rounded.HourglassTop
                        }
                        ClaySurface(
                            cornerRadius = 16.dp,
                            accentColor = statusColor,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${VipTier.fromRaw(req.requestedTier).displayName} · ${VipMembershipPolicy.formatMmk(req.amountMmk)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = statusColor.copy(alpha = 0.14f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = statusIcon,
                                                contentDescription = null,
                                                tint = statusColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = status.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${req.paymentMethod} · Ref: ${req.transactionRef} · ${req.grantedDurationDays} days",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = StudioMonoFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (req.adminNote.isNotBlank()) {
                                    Text(
                                        text = "Admin Note: ${req.adminNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusColor
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun UsageProgressRow(
    label: String,
    used: Int,
    limit: Int,
    customValueLabel: String? = null
) {
    val safeLimit = limit.coerceAtLeast(1)
    val frac = (used.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = customValueLabel ?: if (limit <= 0) "Not in tier" else "$used / $limit today",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = StudioMonoFamily,
                color = if (limit <= 0 || used >= limit) AmberWarning else EmeraldSuccess
            )
        }
        LinearProgressIndicator(
            progress = { if (limit <= 0) 0f else (1f - frac).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun PlanFeaturePill(text: String, isRestriction: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isRestriction) {
            AmberWarning.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (isRestriction) BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)) else null
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isRestriction) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isRestriction) AmberWarning else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PaymentReceiverRow(
    channel: String,
    accountName: String,
    accountNumber: String,
    onCopyNumber: (String) -> Unit,
    onCopyName: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = channel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = accountNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = StudioMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onCopyNumber(accountNumber) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("copy_payment_phone_${channel.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy $channel phone number",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Copy Phone", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (accountName.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = accountName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onCopyName(accountName) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("copy_payment_name_${channel.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy $channel account name",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Copy Name", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

fun decodeReceiptBitmap(base64: String): android.graphics.Bitmap? {
    if (base64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
