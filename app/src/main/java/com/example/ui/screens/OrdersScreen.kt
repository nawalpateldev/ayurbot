package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.RateReview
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
    onSubmitReview: (targetType: String, targetId: String, targetName: String, rating: Int, comment: String) -> Unit,
    onBrowseStore: () -> Unit
) {
    var reviewTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var cancelTarget by remember { mutableStateOf<OrderRecord?>(null) }

    when (ordersState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> EmptyStatePanel(
            icon = Icons.Rounded.LocalShipping,
            title = "Couldn't load orders",
            subtitle = ordersState.message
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
                            reviewTarget = Triple("medicine", order.medicineId, order.medicineName)
                        },
                        onRateVendor = {
                            reviewTarget = Triple("vendor", order.vendorId, order.vendorName)
                        }
                    )
                }
            }
        }
    }

    reviewTarget?.let { (type, id, name) ->
        WriteReviewDialog(
            title = if (type == "medicine") "Rate Medicine" else "Rate Vaidhya / Org",
            targetSubtitle = name,
            onDismiss = { reviewTarget = null },
            onSubmit = { rating, comment ->
                onSubmitReview(type, id, name, rating, comment)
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
    onRateVendor: () -> Unit
) {
    val status = OrderStatus.fromKey(order.orderStatus)
    val (pillBg, pillFg) = when (status) {
        OrderStatus.DELIVERED -> MaterialTheme.colorScheme.primaryContainer to SuccessJade
        OrderStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        OrderStatus.PLACED -> MaterialTheme.colorScheme.secondaryContainer to WarningOchre
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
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
                        "${order.vendorName} • Qty ${order.quantity}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status.label, pillBg, pillFg)
            }

            OrderTrackingTimeline(currentStatusKey = order.orderStatus)

            if (order.trackingNote.isNotBlank()) {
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

            HorizontalDivider()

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
                if (status == OrderStatus.PLACED) {
                    TextButton(onClick = onCancelClick) {
                        Text("Cancel", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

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
                    Text("Rate Herb", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRateVendor,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("order_rate_vendor_${order.id}")
                ) {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rate Vaidhya", maxLines = 1)
                }
            }
        }
    }
}
