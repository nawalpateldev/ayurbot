package com.example.sellers.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Reviews
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ApprovalStatus
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.Review
import com.example.data.model.Seller
import com.example.data.model.SellerType
import com.example.data.model.ratingFor
import com.example.ui.components.ApprovalBadge
import com.example.ui.components.AyurImage
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DmraBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.OrderTrackingTimeline
import com.example.ui.components.RatingPill
import com.example.ui.components.ReviewCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.UiState
import com.example.ui.components.formatInr
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.WarningOchre

@Composable
internal fun SellerClinicsTab(
    sellersState: UiState<List<Seller>>,
    selectedSellerId: String?,
    onSelectSeller: (String) -> Unit,
    onRegisterClick: () -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Your Clinics & Brands",
                subtitle = "Register storefronts for admin verification",
                actionLabel = "Add",
                onAction = onRegisterClick
            )
        }
        when (sellersState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Storefront,
                    title = "Couldn't load clinics",
                    subtitle = sellersState.message,
                    actionLabel = "Retry",
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                val sellers = sellersState.data
                if (sellers.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Storefront,
                            title = "No clinics registered yet",
                            subtitle = "Add your Ayurvedic clinic, pharmacy, or manufacturing unit to start listing medicines.",
                            actionLabel = "Register Clinic / Seller",
                            onAction = onRegisterClick
                        )
                    }
                } else {
                    items(sellers, key = { it.id }) { seller ->
                        val isSelected = seller.id == (selectedSellerId ?: sellers.first().id)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 0.75.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seller_clinic_card_${seller.id}")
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        AyurImage(
                                            imageKey = seller.imageKey,
                                            contentDescription = seller.name,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(seller.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${SellerType.fromKey(seller.sellerType).label} • ${seller.region}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    ApprovalBadge(seller.approvalStatus)
                                }
                                Text(
                                    "License: ${seller.licenseNumber} • ${seller.specialty} • Consult: ${formatInr(seller.consultationFeeInr)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (seller.bio.isNotBlank()) {
                                    Text(seller.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                ModerationNoteBanner(note = seller.moderationNote)
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatusPill(
                                        label = if (isSelected) "Active Clinic" else "Tap to Manage",
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!isSelected) {
                                        OutlinedButton(onClick = { onSelectSeller(seller.id) }) {
                                            Text("Switch Here")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onRegisterClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_another_clinic_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Register Another Clinic / Brand")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SellerMedicinesTab(
    sellersState: UiState<List<Seller>>,
    medicinesState: UiState<List<Medicine>>,
    selectedSellerId: String?,
    isBusy: Boolean,
    onSelectSeller: (String) -> Unit,
    onRegisterSeller: () -> Unit,
    onAddMedicine: (Seller) -> Unit,
    onEditMedicine: (Seller, Medicine) -> Unit,
    onDeleteMedicine: (String) -> Unit,
    onRetry: () -> Unit
) {
    var lowStockOnly by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Medicine?>(null) }

    val sellers = (sellersState as? UiState.Success)?.data.orEmpty()
    val activeSeller = sellers.firstOrNull { it.id == selectedSellerId } ?: sellers.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (sellers.size > 1) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("seller_clinic_switcher")
                ) {
                    items(sellers, key = { it.id }) { seller ->
                        FilterChip(
                            selected = seller.id == activeSeller?.id,
                            onClick = { onSelectSeller(seller.id) },
                            label = { Text(seller.name) }
                        )
                    }
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SectionHeader(
                    title = "Medicines",
                    subtitle = activeSeller?.let { "Inventory for ${it.name}" } ?: "Register a clinic first",
                    modifier = Modifier.weight(1f)
                )
                if (activeSeller != null) {
                    Button(
                        onClick = { onAddMedicine(activeSeller) },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("seller_add_medicine_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        if (activeSeller != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !lowStockOnly,
                        onClick = { lowStockOnly = false },
                        label = { Text("All Stock") }
                    )
                    FilterChip(
                        selected = lowStockOnly,
                        onClick = { lowStockOnly = true },
                        leadingIcon = {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Low / Out of Stock") },
                        modifier = Modifier.testTag("seller_low_stock_filter")
                    )
                }
            }
        }

        when (medicinesState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Medication,
                    title = "Couldn't load medicines",
                    subtitle = medicinesState.message,
                    actionLabel = "Retry",
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                if (activeSeller == null) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Storefront,
                            title = "Register a clinic first",
                            subtitle = "Add your clinic or brand under the Clinics tab before listing medicines.",
                            actionLabel = "Register Clinic",
                            onAction = onRegisterSeller
                        )
                    }
                } else {
                    val scoped = medicinesState.data
                        .filter { it.sellerId == activeSeller.id }
                        .filter { !lowStockOnly || it.isLowStock() || it.isOutOfStock() }
                    if (scoped.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Medication,
                                title = if (lowStockOnly) "All stock healthy" else "No medicines listed yet",
                                subtitle = if (lowStockOnly) "No low-stock or out-of-stock formulations for ${activeSeller.name}."
                                else "Add your first Ayurvedic formulation for admin moderation.",
                                actionLabel = if (lowStockOnly) "Show All" else "Add Medicine",
                                onAction = {
                                    if (lowStockOnly) lowStockOnly = false else onAddMedicine(activeSeller)
                                }
                            )
                        }
                    } else {
                        items(scoped, key = { it.id }) { med ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().testTag("seller_med_card_${med.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        AyurImage(
                                            imageKey = med.imageKey,
                                            contentDescription = med.name,
                                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(med.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${MedicineCategory.fromKey(med.category).label} • ${med.unitLabel} • ${formatInr(med.priceInr)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                ApprovalBadge(med.approvalStatus)
                                                StockStatusBadge(stockQty = med.stockQty)
                                                DmraBadge(dmraStatus = med.dmraStatus)
                                            }
                                        }
                                    }
                                    ModerationNoteBanner(note = med.moderationNote)
                                    Row(
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        IconButton(
                                            onClick = { onEditMedicine(activeSeller, med) },
                                            modifier = Modifier.testTag("edit_med_${med.id}")
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${med.name}")
                                        }
                                        IconButton(
                                            onClick = { deleteTarget = med },
                                            modifier = Modifier.testTag("delete_med_${med.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete ${med.name}",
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

    deleteTarget?.let { med ->
        ConfirmDialog(
            title = "Delete Medicine?",
            message = "Remove \"${med.name}\" from your inventory? This cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteMedicine(med.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
internal fun SellerOrdersTab(
    ordersState: UiState<List<OrderRecord>>,
    isBusy: Boolean,
    onAdvanceStatus: (
        orderId: String,
        newStatus: OrderStatus,
        trackingNote: String,
        paymentStatus: String?,
        courierName: String?,
        trackingId: String?,
        dispatchNote: String?
    ) -> Unit,
    onRetry: () -> Unit
) {
    var trackingDialogState by remember { mutableStateOf<Pair<OrderRecord, OrderStatus>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Incoming Orders",
                subtitle = "Confirm, pack, ship with tracking ID, and complete delivery"
            )
        }
        when (ordersState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.LocalShipping,
                    title = "Couldn't load orders",
                    subtitle = ordersState.message,
                    actionLabel = "Retry",
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                val orders = ordersState.data
                if (orders.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.LocalShipping,
                            title = "No orders yet",
                            subtitle = "Buyer orders for your approved formulations will appear here in real time."
                        )
                    }
                } else {
                    items(orders, key = { it.id }) { order ->
                        val status = OrderStatus.fromKey(order.orderStatus)
                        val nextStatus = when (status) {
                            OrderStatus.PLACED -> OrderStatus.CONFIRMED
                            OrderStatus.CONFIRMED -> OrderStatus.PACKED
                            OrderStatus.PACKED -> OrderStatus.SHIPPED
                            OrderStatus.SHIPPED -> OrderStatus.OUT_FOR_DELIVERY
                            OrderStatus.OUT_FOR_DELIVERY -> OrderStatus.DELIVERED
                            OrderStatus.DELIVERED, OrderStatus.CANCELLED -> null
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("seller_order_card_${order.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(order.medicineName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Qty ${order.quantity} • ${order.sellerName} • ${formatInr(order.totalInr)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = status.label,
                                        containerColor = if (status == OrderStatus.CANCELLED) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (status == OrderStatus.CANCELLED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                                OrderTrackingTimeline(currentStatusKey = order.orderStatus)
                                HorizontalDivider()
                                Text(
                                    "Buyer: ${order.customerName} (${order.contactPhone})",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    "Ship to: ${order.shippingAddress}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (order.courierName.isNotBlank() || order.trackingId.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Courier: ${order.courierName} • AWB: ${order.trackingId}" +
                                                if (order.dispatchNote.isNotBlank()) "\n${order.dispatchNote}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                if (nextStatus != null) {
                                    Button(
                                        onClick = {
                                            if (nextStatus == OrderStatus.SHIPPED) {
                                                trackingDialogState = order to nextStatus
                                            } else {
                                                val payUpdate = if (nextStatus == OrderStatus.DELIVERED && order.paymentStatus == "cod_due") "paid" else null
                                                onAdvanceStatus(
                                                    order.id,
                                                    nextStatus,
                                                    "Marked as ${nextStatus.label} by seller.",
                                                    payUpdate,
                                                    null,
                                                    null,
                                                    null
                                                )
                                            }
                                        },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                        modifier = Modifier.fillMaxWidth().testTag("advance_order_${order.id}")
                                    ) {
                                        Text("Mark as ${nextStatus.label}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    trackingDialogState?.let { (order, nextStatus) ->
        ShipmentTrackingDialog(
            order = order,
            nextStatus = nextStatus,
            isBusy = isBusy,
            onDismiss = { trackingDialogState = null },
            onConfirm = { courier, trackingId, note ->
                onAdvanceStatus(
                    order.id,
                    nextStatus,
                    "Dispatched via $courier ($trackingId)",
                    null,
                    courier,
                    trackingId,
                    note
                )
                trackingDialogState = null
            }
        )
    }
}

@Composable
internal fun SellerReviewsTab(
    sellersState: UiState<List<Seller>>,
    reviewsState: UiState<List<Review>>,
    onRetry: () -> Unit
) {
    val sellers = (sellersState as? UiState.Success)?.data.orEmpty()
    val mySellerIds = remember(sellers) { sellers.map { it.id }.toSet() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Customer Reviews",
                subtitle = "Ratings & photo feedback for your verified clinics"
            )
        }
        when (reviewsState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Reviews,
                    title = "Couldn't load reviews",
                    subtitle = reviewsState.message,
                    actionLabel = "Retry",
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                val relevant = reviewsState.data.filter { it.targetId in mySellerIds }
                if (sellers.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(sellers, key = { "summary_${it.id}" }) { seller ->
                                val summary = relevant.ratingFor(seller.targetTypeKey(), seller.id)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(seller.name, style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(4.dp))
                                        RatingPill(summary)
                                    }
                                }
                            }
                        }
                    }
                }
                if (relevant.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Reviews,
                            title = "No seller reviews yet",
                            subtitle = "Verified buyer ratings and photos appear here after orders are delivered."
                        )
                    }
                } else {
                    items(relevant, key = { it.id }) { review ->
                        ReviewCard(review = review)
                    }
                }
            }
        }
    }
}

private fun Seller.targetTypeKey(): String = com.example.data.model.REVIEW_TARGET_SELLER

@Composable
private fun ModerationNoteBanner(note: String) {
    if (note.isBlank()) return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Icon(
                Icons.Rounded.Info,
                contentDescription = "Moderation note",
                tint = WarningOchre,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    "Admin Note",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}
