package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ApprovalStatus
import com.example.data.model.GatewayProviderType
import com.example.data.model.Medicine
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentGateway
import com.example.data.model.UserProfile
import com.example.data.model.Vendor
import com.example.data.model.VendorType
import com.example.ui.components.ApprovalBadge
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OrderTrackingTimeline
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UiState
import com.example.ui.components.formatInr
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.WarningOchre

@Composable
fun AdminDashboardScreen(
    isAdminSession: Boolean,
    vendorsState: UiState<List<Vendor>>,
    medicinesState: UiState<List<Medicine>>,
    ordersState: UiState<List<OrderRecord>>,
    usersState: UiState<List<UserProfile>>,
    gatewaysState: UiState<List<PaymentGateway>>,
    onModerateVendor: (vendorId: String, status: ApprovalStatus) -> Unit,
    onModerateMedicine: (medicineId: String, status: ApprovalStatus, vendorStatus: ApprovalStatus?) -> Unit,
    onUpdateUserStatus: (userId: String, status: String) -> Unit,
    onSaveGateway: (
        existingId: String?, code: String, displayName: String, providerType: String,
        enabled: Boolean, mode: String, merchantKeyHint: String, feePercent: Double,
        instructions: String, sortOrder: Long
    ) -> Unit,
    onToggleGateway: (gatewayId: String, enabled: Boolean) -> Unit,
    onDeleteGateway: (gatewayId: String) -> Unit,
    onSeedStarterCatalog: () -> Unit
) {
    if (!isAdminSession) {
        EmptyStatePanel(
            icon = Icons.Rounded.Close,
            title = "Admin access required",
            subtitle = "Only verified platform administrators can approve vendors, moderate medicines, or configure payment gateways."
        )
        return
    }

    val vendors = (vendorsState as? UiState.Success)?.data.orEmpty()
    val medicines = (medicinesState as? UiState.Success)?.data.orEmpty()
    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val gateways = (gatewaysState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingGateway by remember { mutableStateOf<PaymentGateway?>(null) }
    var showGatewayDialog by remember { mutableStateOf(false) }
    var deleteGatewayCandidate by remember { mutableStateOf<PaymentGateway?>(null) }

    val pendingVendors = vendors.count { it.approvalStatus == ApprovalStatus.PENDING.key }
    val pendingMedicines = medicines.count { it.approvalStatus == ApprovalStatus.PENDING.key }
    val totalRevenue = orders.filter { it.orderStatus != OrderStatus.CANCELLED.key }.sumOf { it.totalInr }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            listOf(
                "Analytics",
                "Vendors ($pendingVendors)",
                "Medicines ($pendingMedicines)",
                "Orders (${orders.size})",
                "Users (${users.size})",
                "Gateways (${gateways.size})"
            ).forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        SectionHeader(
                            title = "Platform Analytics",
                            subtitle = "Live revenue, moderation queue & vendor performance",
                            actionLabel = "Seed Demo",
                            onAction = onSeedStarterCatalog
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Gross Revenue", formatInr(totalRevenue), "${orders.size} total orders", Modifier.weight(1f))
                            KpiCard("Pending Vendors", "$pendingVendors", "${vendors.size} registered", Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Pending Meds", "$pendingMedicines", "${medicines.size} total SKUs", Modifier.weight(1f))
                            KpiCard(
                                "Active Gateways",
                                "${gateways.count { it.enabled }}/${gateways.size}",
                                "Dynamic config",
                                Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        OrderPipelineChart(orders = orders)
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Load Starter Marketplace", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Seeds approved & pending Vaidhyas, medicines, and configurable payment gateways into Firestore.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                IconButton(
                                    onClick = onSeedStarterCatalog,
                                    modifier = Modifier.testTag("admin_seed_catalog_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Seed starter catalog")
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        SectionHeader(
                            title = "Vendor Moderation Queue",
                            subtitle = "Approving/suspending syncs to all medicines atomically"
                        )
                    }
                    val sortedVendors = vendors.sortedBy { if (it.approvalStatus == "pending") 0 else 1 }
                    items(sortedVendors, key = { it.id }) { vendor ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(vendor.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${VendorType.fromKey(vendor.vendorType).label} • ${vendor.region}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "License: ${vendor.licenseNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    ApprovalBadge(vendor.approvalStatus)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onModerateVendor(vendor.id, ApprovalStatus.APPROVED) },
                                        enabled = vendor.approvalStatus != ApprovalStatus.APPROVED.key,
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessJade),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("approve_vendor_${vendor.id}")
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { onModerateVendor(vendor.id, ApprovalStatus.SUSPENDED) },
                                        enabled = vendor.approvalStatus != ApprovalStatus.SUSPENDED.key,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Suspend")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val vendorMap = remember(vendors) { vendors.associateBy { it.id } }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        SectionHeader(
                            title = "Medicine Moderation Queue",
                            subtitle = "Visible on storefront only when BOTH medicine & vendor are approved"
                        )
                    }
                    val sortedMeds = medicines.sortedBy { if (it.approvalStatus == "pending") 0 else 1 }
                    items(sortedMeds, key = { it.id }) { med ->
                        val parentStatus = ApprovalStatus.fromKey(
                            vendorMap[med.vendorId]?.approvalStatus ?: med.vendorApprovalStatus
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(med.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${med.vendorName} • ${formatInr(med.priceInr)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "Parent vendor: ${parentStatus.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (parentStatus == ApprovalStatus.APPROVED) SuccessJade else WarningOchre
                                        )
                                    }
                                    ApprovalBadge(med.approvalStatus)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onModerateMedicine(med.id, ApprovalStatus.APPROVED, parentStatus) },
                                        enabled = med.approvalStatus != ApprovalStatus.APPROVED.key,
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessJade),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("approve_med_${med.id}")
                                    ) {
                                        Text("Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { onModerateMedicine(med.id, ApprovalStatus.REJECTED, parentStatus) },
                                        enabled = med.approvalStatus != ApprovalStatus.REJECTED.key,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Reject")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        SectionHeader(
                            title = "All Vendor Orders",
                            subtitle = "Cross-vendor order monitoring & payment audit"
                        )
                    }
                    items(orders, key = { it.id }) { ord ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${ord.paymentReference} • ${ord.paymentGatewayName}", style = MaterialTheme.typography.labelSmall)
                                        Text(ord.medicineName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Vendor: ${ord.vendorName} • Buyer: ${ord.customerName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(formatInr(ord.totalInr), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                OrderTrackingTimeline(ord.orderStatus)
                            }
                        }
                    }
                }
            }

            4 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        SectionHeader(
                            title = "User Accounts & Roles",
                            subtitle = "Manage customers, vendors, and platform moderators"
                        )
                    }
                    items(users, key = { it.id }) { user ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        user.email.ifBlank { user.userId },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            user.role.uppercase(),
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.primary
                                        )
                                        StatusPill(
                                            user.accountStatus.uppercase(),
                                            if (user.accountStatus == "active") MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.errorContainer,
                                            if (user.accountStatus == "active") MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        val next = if (user.accountStatus == "active") "suspended" else "active"
                                        onUpdateUserStatus(user.id, next)
                                    }
                                ) {
                                    Text(if (user.accountStatus == "active") "Suspend" else "Activate")
                                }
                            }
                        }
                    }
                }
            }

            5 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Payment Gateway Config", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "Plug in, toggle, or remove gateways live with zero checkout code changes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    editingGateway = null
                                    showGatewayDialog = true
                                },
                                modifier = Modifier.testTag("admin_add_gateway_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                    if (gateways.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.CreditCard,
                                title = "No payment gateways configured",
                                subtitle = "Add Razorpay, Stripe, COD, or any custom provider right here.",
                                actionLabel = "Add Gateway",
                                onAction = {
                                    editingGateway = null
                                    showGatewayDialog = true
                                }
                            )
                        }
                    } else {
                        items(gateways, key = { it.id }) { gw ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(gw.displayName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${gw.code} • ${GatewayProviderType.fromKey(gw.providerType).label} • ${gw.feePercent}% fee",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = gw.enabled,
                                            onCheckedChange = { onToggleGateway(gw.id, it) },
                                            modifier = Modifier.testTag("toggle_gateway_${gw.code}")
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StatusPill(
                                            "${gw.mode.uppercase()} • ${gw.merchantKeyHint.ifBlank { "No key hint" }}",
                                            MaterialTheme.colorScheme.surfaceContainerHigh,
                                            MaterialTheme.colorScheme.onSurface
                                        )
                                        Row {
                                            IconButton(onClick = {
                                                editingGateway = gw
                                                showGatewayDialog = true
                                            }) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${gw.displayName}")
                                            }
                                            IconButton(onClick = { deleteGatewayCandidate = gw }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete ${gw.displayName}",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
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

    if (showGatewayDialog) {
        GatewayConfigDialog(
            existing = editingGateway,
            onDismiss = { showGatewayDialog = false },
            onSubmit = { code, name, type, enabled, mode, keyHint, fee, note, sort ->
                onSaveGateway(editingGateway?.id, code, name, type, enabled, mode, keyHint, fee, note, sort)
                showGatewayDialog = false
            }
        )
    }

    deleteGatewayCandidate?.let { gw ->
        ConfirmDialog(
            title = "Remove Payment Gateway?",
            message = "Remove ${gw.displayName} (${gw.code}) from checkout options immediately?",
            confirmLabel = "Remove",
            onConfirm = {
                onDeleteGateway(gw.id)
                deleteGatewayCandidate = null
            },
            onDismiss = { deleteGatewayCandidate = null }
        )
    }
}

@Composable
private fun KpiCard(label: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OrderPipelineChart(orders: List<OrderRecord>) {
    val barColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val stages = OrderStatus.pipeline
    val counts = stages.map { st -> orders.count { it.orderStatus == st.key } }
    val maxCount = (counts.maxOrNull() ?: 1).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Order Fulfillment Distribution", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                val barSpacing = 12.dp.toPx()
                val totalSpacing = barSpacing * (stages.size - 1)
                val barWidth = (size.width - totalSpacing) / stages.size
                counts.forEachIndexed { i, count ->
                    val left = i * (barWidth + barSpacing)
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    val ratio = count.toFloat() / maxCount.toFloat()
                    val fillHeight = (size.height * ratio).coerceAtLeast(if (count > 0) 14f else 0f)
                    drawRoundRect(
                        color = if (i == stages.lastIndex) accentColor else barColor,
                        topLeft = Offset(left, size.height - fillHeight),
                        size = Size(barWidth, fillHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                stages.forEachIndexed { i, st ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("${counts[i]}", style = MaterialTheme.typography.labelLarge)
                        Text(st.label.take(6), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun GatewayConfigDialog(
    existing: PaymentGateway?,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, Boolean, String, String, Double, String, Long) -> Unit
) {
    var code by remember { mutableStateOf(existing?.code.orEmpty()) }
    var name by remember { mutableStateOf(existing?.displayName.orEmpty()) }
    var providerType by remember { mutableStateOf(existing?.providerType ?: GatewayProviderType.CARD_UPI.key) }
    var mode by remember { mutableStateOf(existing?.mode ?: "sandbox") }
    var enabled by remember { mutableStateOf(existing?.enabled ?: true) }
    var keyHint by remember { mutableStateOf(existing?.merchantKeyHint.orEmpty()) }
    var feeText by remember { mutableStateOf(existing?.feePercent?.toString() ?: "1.5") }
    var instructions by remember { mutableStateOf(existing?.instructions.orEmpty()) }
    var sortText by remember { mutableStateOf(existing?.sortOrder?.toString() ?: "5") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Plug In Payment Gateway" else "Edit Gateway Config", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    enabled = existing == null,
                    label = { Text("Gateway Code (e.g. cashfree)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GatewayProviderType.entries) { pt ->
                        FilterChip(
                            selected = providerType == pt.key,
                            onClick = { providerType = pt.key },
                            label = { Text(pt.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = mode == "sandbox", onClick = { mode = "sandbox" }, label = { Text("Sandbox") })
                    FilterChip(selected = mode == "live", onClick = { mode = "live" }, label = { Text("Live") })
                    Spacer(Modifier.weight(1f))
                    Text("Enabled", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Fee %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sortText,
                        onValueChange = { sortText = it },
                        label = { Text("Priority") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = keyHint,
                    onValueChange = { keyHint = it },
                    label = { Text("Masked Key Hint (never paste secret)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Checkout Instructions") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val fee = feeText.toDoubleOrNull()
                val sort = sortText.toLongOrNull() ?: 5L
                when {
                    code.trim().length < 2 -> error = "Gateway code must be at least 2 characters."
                    name.trim().length < 2 -> error = "Display name is required."
                    fee == null || fee < 0 || fee > 15 -> error = "Fee % must be 0 to 15."
                    else -> onSubmit(code, name, providerType, enabled, mode, keyHint, fee, instructions, sort)
                }
            }) { Text("Save Config") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
