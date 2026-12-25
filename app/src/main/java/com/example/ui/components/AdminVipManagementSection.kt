package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MyanmarPaymentConfig
import com.example.data.model.VipActivationSource
import com.example.data.model.VipEntitlement
import com.example.data.model.VipKeyRecord
import com.example.data.model.VipKeyStatus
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VipAdminGold = Color(0xFFD97706)
private val VipAdminViolet = Color(0xFF7C3AED)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminVipAndPaymentsSection(
    vipPlans: Map<VipTier, VipPlanConfig>,
    onUpdateVipPlan: (VipTier, VipPlanConfig) -> Unit,
    myanmarPaymentConfig: MyanmarPaymentConfig,
    onUpdateMyanmarPayment: (MyanmarPaymentConfig) -> Unit,
    onSaveVipConfigNow: () -> Unit,
    paymentRequests: List<VipPaymentRequest>,
    vipKeys: List<VipKeyRecord>,
    activeVipAccounts: List<VipEntitlement> = emptyList(),
    isLoadingVipAdmin: Boolean,
    vipActionInFlight: Boolean,
    onRefreshVipAdmin: () -> Unit,
    onReviewPaymentRequest: (requestId: String, approve: Boolean, adminNote: String, durationDaysOverride: Int?) -> Unit,
    onGenerateVipKey: (tier: VipTier, durationDays: Int, note: String, onResult: (VipKeyRecord?, String) -> Unit) -> Unit,
    onRevokeVipKey: (keyCode: String) -> Unit,
    onDirectActivateByEmail: (email: String, tier: VipTier, durationDays: Int, note: String) -> Unit = { _, _, _, _ -> },
    onDirectActivateByUid: (uid: String, email: String, tier: VipTier, durationDays: Int, note: String) -> Unit = { _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    var reqFilter by remember { mutableStateOf("ALL") }

    var directEmailInput by remember { mutableStateOf("") }
    var directTier by remember { mutableStateOf(VipTier.VIP_V1) }
    var directDuration by remember { mutableStateOf("30") }
    var directNote by remember { mutableStateOf("") }

    var genKeyTier by remember { mutableStateOf(VipTier.VIP_V1) }
    var genKeyDuration by remember { mutableStateOf("30") }
    var genKeyNote by remember { mutableStateOf("") }
    var generatedKeyFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Refresh
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VIP Tiers, Direct Activation & Keys",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onRefreshVipAdmin, enabled = !isLoadingVipAdmin) {
                if (isLoadingVipAdmin) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh")
            }
        }

        // 0. Direct User VIP Activation (By Email) + Active VIP Accounts
        ClaySurface(
            cornerRadius = 18.dp,
            accentColor = EmeraldSuccess,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(19.dp))
                    Text(
                        text = "Direct User VIP Activation (By Email)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Grant VIP v1, v2, or v3 directly to any user's Google email (even before they sign in again). Updates the user's header VIP badge immediately.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = directEmailInput,
                    onValueChange = { directEmailInput = it },
                    label = { Text("User Email") },
                    placeholder = { Text("user@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_direct_vip_email_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(VipTier.VIP_V1, VipTier.VIP_V2, VipTier.VIP_V3).forEach { tier ->
                        FilterChip(
                            selected = directTier == tier,
                            onClick = { directTier = tier },
                            label = { Text(tier.displayName) }
                        )
                    }
                    listOf("30", "90", "365").forEach { d ->
                        FilterChip(
                            selected = directDuration == d,
                            onClick = { directDuration = d },
                            label = { Text("${d}d") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = directDuration,
                        onValueChange = { directDuration = it.filter(Char::isDigit).take(4) },
                        label = { Text("Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .width(96.dp)
                            .testTag("admin_direct_vip_days_input")
                    )
                    OutlinedTextField(
                        value = directNote,
                        onValueChange = { directNote = it },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("e.g. KBZPay direct verified") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                val emailTrimmed = directEmailInput.trim()
                val emailLooksValid = emailTrimmed.contains('@') && emailTrimmed.substringAfter('@').contains('.')
                Button(
                    onClick = {
                        val days = directDuration.toIntOrNull()?.coerceIn(1, 3650) ?: 30
                        onDirectActivateByEmail(emailTrimmed, directTier, days, directNote)
                        directNote = ""
                    },
                    enabled = !vipActionInFlight && emailLooksValid,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_direct_activate_vip_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Activate ${directTier.displayName} for Email", fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                Text(
                    text = "Active VIP Accounts (${activeVipAccounts.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (activeVipAccounts.isEmpty()) {
                    Text(
                        text = "No active VIP accounts right now. Activate one above or redeem a key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val expiryFmt = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }
                    activeVipAccounts.forEach { acc ->
                        val curTier = acc.effectiveTier()
                        val remDays = acc.remainingDays().coerceAtLeast(1)
                        val tierColor = when (curTier) {
                            VipTier.VIP_V3 -> VipAdminViolet
                            VipTier.VIP_V2, VipTier.VIP_V1 -> VipAdminGold
                            VipTier.FREE -> MaterialTheme.colorScheme.outline
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.8.dp, tierColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_vip_account_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.email.ifBlank { acc.userId },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sourceLabel = VipActivationSource.fromRaw(acc.vipActivationSource).name
                                        val expLabel = if (acc.vipExpiresAtMs > 0L) expiryFmt.format(Date(acc.vipExpiresAtMs)) else "No expiry"
                                        Text(
                                            text = "$remDays day(s) left · Exp $expLabel · $sourceLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = tierColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = curTier.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = tierColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val nextDays = (remDays + 30).coerceIn(1, 3650)
                                            if (acc.email.isNotBlank()) {
                                                onDirectActivateByEmail(acc.email, curTier, nextDays, "Extended +30d by Admin")
                                            } else {
                                                onDirectActivateByUid(acc.userId, acc.email, curTier, nextDays, "Extended +30d by Admin")
                                            }
                                        },
                                        enabled = !vipActionInFlight,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Text("+30d", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    listOf(VipTier.VIP_V1, VipTier.VIP_V2, VipTier.VIP_V3).forEach { targetTier ->
                                        if (targetTier != curTier) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (acc.email.isNotBlank()) {
                                                        onDirectActivateByEmail(acc.email, targetTier, remDays, "Changed tier to ${targetTier.displayName}")
                                                    } else {
                                                        onDirectActivateByUid(acc.userId, acc.email, targetTier, remDays, "Changed tier to ${targetTier.displayName}")
                                                    }
                                                },
                                                enabled = !vipActionInFlight,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.heightIn(min = 40.dp)
                                            ) {
                                                Text(targetTier.badge, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (acc.email.isNotBlank()) {
                                                onDirectActivateByEmail(acc.email, VipTier.FREE, 1, "Revoked by Admin")
                                            } else {
                                                onDirectActivateByUid(acc.userId, acc.email, VipTier.FREE, 1, "Revoked by Admin")
                                            }
                                        },
                                        enabled = !vipActionInFlight,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Text("Revoke VIP", color = CrimsonError, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1. Pending & Historical MMK Payment Requests
        ClaySurface(
            cornerRadius = 18.dp,
            accentColor = VipAdminGold,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val pendingCount = paymentRequests.count { VipPaymentRequestStatus.fromRaw(it.status) == VipPaymentRequestStatus.PENDING }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, tint = VipAdminGold, modifier = Modifier.size(19.dp))
                        Text(
                            text = "VIP Orders ($pendingCount Pending)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to "All", "PENDING" to "Pending", "APPROVED" to "Approved", "REJECTED" to "Rejected").forEach { (key, label) ->
                        FilterChip(
                            selected = reqFilter == key,
                            onClick = { reqFilter = key },
                            label = { Text(label) }
                        )
                    }
                }

                val filteredRequests = remember(paymentRequests, reqFilter) {
                    when (reqFilter) {
                        "PENDING" -> paymentRequests.filter { VipPaymentRequestStatus.fromRaw(it.status) == VipPaymentRequestStatus.PENDING }
                        "APPROVED" -> paymentRequests.filter { VipPaymentRequestStatus.fromRaw(it.status) == VipPaymentRequestStatus.APPROVED }
                        "REJECTED" -> paymentRequests.filter { VipPaymentRequestStatus.fromRaw(it.status) == VipPaymentRequestStatus.REJECTED }
                        else -> paymentRequests
                    }
                }

                if (filteredRequests.isEmpty()) {
                    Text(
                        text = "No payment requests in this filter yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }
                    filteredRequests.forEach { req ->
                        val status = VipPaymentRequestStatus.fromRaw(req.status)
                        val statusColor = when (status) {
                            VipPaymentRequestStatus.APPROVED -> EmeraldSuccess
                            VipPaymentRequestStatus.REJECTED -> CrimsonError
                            VipPaymentRequestStatus.PENDING -> AmberWarning
                        }
                        var adminNoteDraft by remember(req.id, req.adminNote) { mutableStateOf(req.adminNote) }
                        var durationOverrideText by remember(req.id, req.grantedDurationDays) {
                            mutableStateOf(req.grantedDurationDays.coerceIn(1, 3650).toString())
                        }
                        val receiptBmp = remember(req.receiptBase64) {
                            decodeReceiptBitmap(req.receiptBase64)
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${req.userName.ifBlank { "User" }} · ${VipTier.fromRaw(req.requestedTier).displayName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = statusColor.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = status.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${req.userEmail.ifBlank { req.userId }} · ${VipMembershipPolicy.formatMmk(req.amountMmk)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${req.paymentMethod} · Ref: ${req.transactionRef} · ${if (req.createdAtMs > 0L) dateFmt.format(Date(req.createdAtMs)) else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = StudioMonoFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (req.userNote.isNotBlank()) {
                                    Text(
                                        text = "User note: ${req.userNote}",
                                        style = MaterialTheme.typography.bodySmall.withMyanmarSupport(req.userNote)
                                    )
                                }
                                if (receiptBmp != null) {
                                    Image(
                                        bitmap = receiptBmp.asImageBitmap(),
                                        contentDescription = "Payment receipt screenshot",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }

                                if (status == VipPaymentRequestStatus.PENDING) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = durationOverrideText,
                                            onValueChange = { durationOverrideText = it.filter(Char::isDigit).take(4) },
                                            label = { Text("Days") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.width(92.dp)
                                        )
                                        OutlinedTextField(
                                            value = adminNoteDraft,
                                            onValueChange = { adminNoteDraft = it },
                                            label = { Text("Admin Note") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val days = durationOverrideText.toIntOrNull()?.coerceIn(1, 3650)
                                                onReviewPaymentRequest(req.id, true, adminNoteDraft, days)
                                            },
                                            enabled = !vipActionInFlight,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldSuccess,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_approve_payment_${req.id}")
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Approve VIP Order", modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("✓ Approve", fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onReviewPaymentRequest(req.id, false, adminNoteDraft, null)
                                            },
                                            enabled = !vipActionInFlight,
                                            border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_reject_payment_${req.id}")
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Reject VIP Order", tint = CrimsonError, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("✕ Reject", color = CrimsonError, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else if (req.reviewedByEmail.isNotBlank()) {
                                    Text(
                                        text = "Reviewed by ${req.reviewedByEmail}${if (req.adminNote.isNotBlank()) " · ${req.adminNote}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. VIP Key Generator & Registry
        ClaySurface(
            cornerRadius = 18.dp,
            accentColor = VipAdminViolet,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = VipAdminViolet, modifier = Modifier.size(19.dp))
                    Text(
                        text = "VIP Key Generator (${vipKeys.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(VipTier.VIP_V1, VipTier.VIP_V2, VipTier.VIP_V3).forEach { tier ->
                        FilterChip(
                            selected = genKeyTier == tier,
                            onClick = { genKeyTier = tier },
                            label = { Text(tier.displayName) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = genKeyDuration,
                        onValueChange = { genKeyDuration = it.filter(Char::isDigit).take(4) },
                        label = { Text("Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(96.dp)
                    )
                    OutlinedTextField(
                        value = genKeyNote,
                        onValueChange = { genKeyNote = it },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("Buyer / Promo label") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val days = genKeyDuration.toIntOrNull()?.coerceIn(1, 3650) ?: 30
                        onGenerateVipKey(genKeyTier, days, genKeyNote) { rec, msg ->
                            generatedKeyFeedback = rec?.code ?: msg
                            if (rec != null) genKeyNote = ""
                        }
                    },
                    enabled = !vipActionInFlight,
                    colors = ButtonDefaults.buttonColors(containerColor = VipAdminViolet, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_generate_vip_key_button")
                ) {
                    Text("Generate ${genKeyTier.displayName} Key", fontWeight = FontWeight.Bold)
                }

                generatedKeyFeedback?.let { fb ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldSuccess.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = fb,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = StudioMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { copyToClipboard(context, "VIP Key", fb) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy VIP key", tint = EmeraldSuccess)
                            }
                        }
                    }
                }

                if (vipKeys.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    vipKeys.take(25).forEach { keyRec ->
                        val kStatus = keyRec.effectiveStatus()
                        val kColor = when (kStatus) {
                            VipKeyStatus.ACTIVE -> EmeraldSuccess
                            VipKeyStatus.REDEEMED -> VipAdminViolet
                            VipKeyStatus.REVOKED -> CrimsonError
                            VipKeyStatus.EXPIRED -> AmberWarning
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${keyRec.code} · ${VipTier.fromRaw(keyRec.tier).displayName} (${keyRec.durationDays}d)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = StudioMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val sub = when {
                                        kStatus == VipKeyStatus.REDEEMED && keyRec.redeemedByEmail.isNotBlank() ->
                                            "Redeemed by ${keyRec.redeemedByEmail}"
                                        keyRec.note.isNotBlank() -> "${kStatus.name} · ${keyRec.note}"
                                        else -> kStatus.name
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = kColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { copyToClipboard(context, "VIP Key", keyRec.code) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy VIP key", modifier = Modifier.size(18.dp))
                                }
                                if (kStatus == VipKeyStatus.ACTIVE) {
                                    OutlinedButton(
                                        onClick = { onRevokeVipKey(keyRec.code) },
                                        enabled = !vipActionInFlight,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Text("Revoke", color = CrimsonError, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Editable Tier MMK Pricing & Quotas
        ClaySurface(
            cornerRadius = 18.dp,
            accentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = VipAdminGold, modifier = Modifier.size(19.dp))
                    Text(
                        text = "VIP Tier Pricing (MMK) & Daily Quotas",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                VipTier.entries.forEach { tier ->
                    val cfg = vipPlans[tier] ?: VipMembershipPolicy.planFor(tier, emptyList())
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cfg.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (tier == VipTier.FREE) "Starter Tier (Image ON)" else "VIP No Image Generation",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tier == VipTier.FREE) EmeraldSuccess else AmberWarning
                                )
                            }
                            if (tier != VipTier.FREE) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = cfg.priceMmk.toString(),
                                        onValueChange = { raw ->
                                            val v = raw.filter(Char::isDigit).toLongOrNull() ?: 0L
                                            onUpdateVipPlan(tier, cfg.copy(priceMmk = v))
                                        },
                                        label = { Text("Price (MMK)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = cfg.durationDays.toString(),
                                        onValueChange = { raw ->
                                            val d = raw.filter(Char::isDigit).toIntOrNull() ?: 30
                                            onUpdateVipPlan(tier, cfg.copy(durationDays = d))
                                        },
                                        label = { Text("Days") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.width(90.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QuotaNumberBox("Credits/d", cfg.dailyCreditAllocation) { v ->
                                    onUpdateVipPlan(tier, cfg.copy(dailyCreditAllocation = v))
                                }
                                QuotaNumberBox("Chat/d", cfg.dailyChatLimit) { v ->
                                    onUpdateVipPlan(tier, cfg.copy(dailyChatLimit = v))
                                }
                                QuotaNumberBox("Voice/d", cfg.dailyVoiceLimit) { v ->
                                    onUpdateVipPlan(tier, cfg.copy(dailyVoiceLimit = v))
                                }
                                QuotaNumberBox("Video/d", cfg.dailyVideoLimit) { v ->
                                    onUpdateVipPlan(tier, cfg.copy(dailyVideoLimit = v))
                                }
                                QuotaNumberBox("Recap/d", cfg.dailyRecapLimit) { v ->
                                    onUpdateVipPlan(tier, cfg.copy(dailyRecapLimit = v))
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                val effectivePayment = myanmarPaymentConfig.effectiveWithDefaults()
                Text(
                    text = "Myanmar Payment Receiver Info (KBZPay Default)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = myanmarPaymentConfig.kbzPayName.ifBlank { MyanmarPaymentConfig.DEFAULT_KBZ_ACCOUNT_NAME },
                        onValueChange = { onUpdateMyanmarPayment(effectivePayment.copy(kbzPayName = it)) },
                        label = { Text("KBZPay Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = myanmarPaymentConfig.kbzPayNumber.ifBlank { MyanmarPaymentConfig.DEFAULT_KBZ_PHONE },
                        onValueChange = { onUpdateMyanmarPayment(effectivePayment.copy(kbzPayNumber = it)) },
                        label = { Text("KBZPay Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = myanmarPaymentConfig.wavePayName,
                        onValueChange = { onUpdateMyanmarPayment(myanmarPaymentConfig.copy(wavePayName = it)) },
                        label = { Text("WavePay Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = myanmarPaymentConfig.wavePayNumber,
                        onValueChange = { onUpdateMyanmarPayment(myanmarPaymentConfig.copy(wavePayNumber = it)) },
                        label = { Text("WavePay Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = myanmarPaymentConfig.bankName,
                        onValueChange = { onUpdateMyanmarPayment(myanmarPaymentConfig.copy(bankName = it)) },
                        label = { Text("Bank Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = myanmarPaymentConfig.bankAccountNumber,
                        onValueChange = { onUpdateMyanmarPayment(myanmarPaymentConfig.copy(bankAccountNumber = it)) },
                        label = { Text("Bank Account No.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = myanmarPaymentConfig.instructions,
                    onValueChange = { onUpdateMyanmarPayment(myanmarPaymentConfig.copy(instructions = it)) },
                    label = { Text("Myanmar Payment Instructions") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = onSaveVipConfigNow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_save_vip_config_button")
                ) {
                    Text("Publish VIP Prices & Payment Info", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun QuotaNumberBox(
    label: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { raw ->
            onChange(raw.filter(Char::isDigit).toIntOrNull() ?: 0)
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.width(82.dp)
    )
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
