package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.REVIEW_TARGET_MEDICINE
import com.example.data.model.REVIEW_TARGET_SELLER
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.OrderTrackingTimeline
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UiState
import com.example.ui.components.WriteReviewDialog
import com.example.ui.components.formatInr
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.WarningOchre

@Composable
fun OrdersScreen(
    ordersState: UiState<List<OrderRecord>>,
    onCancelOrder: (orderId: String, reason: String) -> Unit,
    onSubmitReview: (targetType: String, targetId: String, targetName: String, rating: Int, comment: String, photoUrls: List<String>) -> Unit,
    onRetry: () -> Unit = {},
    onBrowseStore: () -> Unit
) {
    var reviewTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var cancelTarget by remember { mutableStateOf<OrderRecord?>(null) }

    when (ordersState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> EmptyStatePanel(
            icon = Icons.Rounded.LocalShipping,
            title = "Couldn't load orders",
            subtitle = ordersState.message,
            actionLabel = "Retry",
            onAction = onRetry
        )
        is UiState.Success -> {
            val orders = ordersState.data
            if (orders.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.LocalShipping,
                    title = "No orders placed yet",
                    subtitle = "Once you place an order, track fulfillment in real time from Placed to Delivered.",
                    actionLabel = "Shop Formulations",
                    onAction = onBrowseStore
                )
                return
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Real-Time Order Tracking",
                        subtitle = "Live fulfillment updates directly from regional Vaidhyas"
                    )
                }

                items(orders, key = { it.id }) { order ->
                    CustomerOrderCard(
                        order = order,
                        onCancelClick = { cancelTarget = order },
                        onRateMedicine = {
                            reviewTarget = Triple(REVIEW_TARGET_MEDICINE, order.medicineId, order.medicineName)
                        },
                        onRateSeller = {
                            reviewTarget = Triple(REVIEW_TARGET_SELLER, order.sellerId, order.sellerName)
                        }
                    )
                }
            }
        }
    }

    reviewTarget?.let { (type, id, name) ->
        WriteReviewDialog(
            title = if (type == REVIEW_TARGET_MEDICINE) "Rate Medicine" else "Rate Seller / Vaidhya",
            targetSubtitle = name,
            onDismiss = { reviewTarget = null },
            onSubmit = { rating, comment, photoUrls ->
                onSubmitReview(type, id, name, rating, comment, photoUrls)
                reviewTarget = null
            }
        )
    }

    cancelTarget?.let { ord ->
        ConfirmDialog(
            title = "Cancel Order?",
            message = "Cancel ${ord.medicineName} (x${ord.quantity}) before the Vaidhya confirms it?",
            confirmLabel = "Cancel Order",
            onConfirm = {
                onCancelOrder(ord.id, "Cancelled by customer before dispatch.")
                cancelTarget = null
            },
            onDismiss = { cancelTarget = null }
        )
    }
}

@Composable
private fun CustomerOrderCard(
    order: OrderRecord,
    onCancelClick: () -> Unit,
    onRateMedicine: () -> Unit,
    onRateSeller: () -> Unit
) {
    val status = OrderStatus.fromKey(order.orderStatus)
    var showInvoice by remember { mutableStateOf(false) }

    val (pillBg, pillFg) = when (status) {
        OrderStatus.DELIVERED -> MaterialTheme.colorScheme.primaryContainer to SuccessJade
        OrderStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        OrderStatus.PLACED -> MaterialTheme.colorScheme.secondaryContainer to WarningOchre
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = order.paymentReference,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(order.medicineName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${order.sellerName} • Qty ${order.quantity}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status.label, pillBg, pillFg)
            }

            OrderTrackingTimeline(currentStatusKey = order.orderStatus)

            if (order.courierName.isNotBlank() || order.trackingId.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (order.courierName.isNotBlank()) {
                            Text(
                                text = "Courier: ${order.courierName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (order.trackingId.isNotBlank()) {
                            Text(
                                text = "Tracking ID: ${order.trackingId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (order.dispatchNote.isNotBlank()) {
                            Text(
                                text = order.dispatchNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (order.trackingNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = order.trackingNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        "${order.paymentGatewayName} (${order.paymentStatus.replace('_', ' ')})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        formatInr(order.totalInr),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showInvoice = !showInvoice },
                        modifier = Modifier.testTag("order_invoice_toggle_${order.id}")
                    ) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Invoice")
                        Icon(
                            imageVector = if (showInvoice) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (status == OrderStatus.PLACED) {
                        TextButton(onClick = onCancelClick) {
                            Text("Cancel", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showInvoice) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Price Breakdown", style = MaterialTheme.typography.labelLarge)
                        InvoiceRow("Unit Price × ${order.quantity}", formatInr(order.subtotalInr()))
                        InvoiceRow("Gateway Fee", formatInr(order.gatewayFeeInr))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InvoiceRow("Total Paid", formatInr(order.totalInr), bold = true)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ship to: ${order.customerName}, ${order.shippingAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (order.contactPhone.isNotBlank()) {
                            Text(
                                "Phone: ${order.contactPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Verified-purchase reviews restricted strictly to DELIVERED orders (never cancelled/pending)
            if (status.canBeReviewed()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onRateMedicine,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_rate_med_${order.id}")
                    ) {
                        Icon(Icons.Rounded.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rate Medicine", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRateSeller,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("order_rate_seller_${order.id}")
                    ) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rate Seller", maxLines = 1)
                    }
                }
            } else if (status != OrderStatus.CANCELLED) {
                Text(
                    text = "Ratings & photo reviews unlock once your order is delivered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InvoiceRow(label: String, value: String, bold: Boolean = false) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
