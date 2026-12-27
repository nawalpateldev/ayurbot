package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.CartItem
import com.example.data.model.GatewayProviderType
import com.example.data.model.PaymentGateway
import com.example.data.model.UserProfile
import com.example.data.model.isValidPhoneNumber
import com.example.data.payment.PaymentGatewayRegistry
import com.example.ui.components.AyurImage
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UiState
import com.example.ui.components.formatInr

@Composable
fun CartCheckoutScreen(
    cartState: UiState<List<CartItem>>,
    gatewaysState: UiState<List<PaymentGateway>>,
    profile: UserProfile?,
    paymentRegistry: PaymentGatewayRegistry,
    isBusy: Boolean,
    isGuest: Boolean = false,
    onRequireSignIn: () -> Unit = {},
    onUpdateQty: (medicineId: String, newQty: Int) -> Unit,
    onPlaceOrder: (
        items: List<CartItem>,
        gateway: PaymentGateway,
        customerName: String,
        shippingAddress: String,
        contactPhone: String
    ) -> Unit,
    onRetry: () -> Unit = {},
    onBrowseStore: () -> Unit
) {
    val gateways = (gatewaysState as? UiState.Success)?.data.orEmpty()
    var selectedGatewayId by remember { mutableStateOf<String?>(null) }
    val fullSavedName = remember(profile?.firstName, profile?.lastName, profile?.displayName) {
        listOf(profile?.firstName.orEmpty().trim(), profile?.lastName.orEmpty().trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { profile?.displayName.orEmpty() }
    }
    val formattedSavedAddress = remember(
        profile?.address, profile?.city, profile?.state, profile?.country, profile?.pincode
    ) {
        profile?.formattedAddress().orEmpty()
    }
    var customerName by remember(fullSavedName) { mutableStateOf(fullSavedName) }
    var shippingAddress by remember(formattedSavedAddress) { mutableStateOf(formattedSavedAddress) }
    var contactPhone by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(gateways) {
        if (selectedGatewayId == null || gateways.none { it.id == selectedGatewayId }) {
            selectedGatewayId = gateways.firstOrNull()?.id
        }
    }

    when (cartState) {
        is UiState.Loading -> LoadingPanel()
        is UiState.Error -> EmptyStatePanel(
            icon = Icons.Rounded.ShoppingBag,
            title = "Couldn't load cart",
            subtitle = cartState.message,
            actionLabel = "Retry",
            onAction = onRetry
        )
        is UiState.Success -> {
            val items = cartState.data
            if (items.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.ShoppingBag,
                    title = "Your botanical cart is empty",
                    subtitle = "Add admin-approved formulations from regional Vaidhyas to check out securely.",
                    actionLabel = "Explore Medicines",
                    onAction = onBrowseStore
                )
                return
            }

            val subtotal = items.sumOf { it.unitPriceInr * it.quantity }
            val activeGateway = gateways.firstOrNull { it.id == selectedGatewayId } ?: gateways.firstOrNull()
            val quote = activeGateway?.let { paymentRegistry.calculateQuote(subtotal, it) }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Your Cart",
                        subtitle = "${items.size} formulation(s) ready for dispatch"
                    )
                }

                items(items, key = { it.id }) { item ->
                    CartLineCard(item = item, onUpdateQty = onUpdateQty)
                }

                if (isGuest) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SummaryRow("Cart Subtotal", formatInr(subtotal))
                                Text(
                                    "Sign in or create an account to enter your delivery address, choose a payment gateway, and place your order securely.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onRequireSignIn,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("guest_sign_in_to_order_button")
                                ) {
                                    Text("Sign In / Sign Up to Order • ${formatInr(subtotal)}")
                                }
                            }
                        }
                    }
                } else {
                item {
                    SectionHeader(
                        title = "Delivery Details",
                        subtitle = "Shared only with the fulfilling Vaidhya & admin"
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = customerName,
                                onValueChange = { customerName = it },
                                label = { Text("Recipient Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_name_input")
                            )
                            OutlinedTextField(
                                value = shippingAddress,
                                onValueChange = {
                                    shippingAddress = it
                                    validationError = null
                                },
                                label = { Text("Full Shipping Address") },
                                placeholder = { Text("House, Street, City, PIN") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_address_input")
                            )
                            OutlinedTextField(
                                value = contactPhone,
                                onValueChange = {
                                    contactPhone = it
                                    validationError = null
                                },
                                label = { Text("Contact Phone *") },
                                placeholder = { Text("10-digit mobile number") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_phone_input")
                            )
                        }
                    }
                }

                // Dynamic Configurable Payment Gateway Selector
                item {
                    SectionHeader(
                        title = "Payment Gateway",
                        subtitle = "Dynamically loaded from active admin configuration"
                    )
                    Spacer(Modifier.height(8.dp))
                    if (gateways.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "No payment gateways are currently enabled. Ask an admin to enable a gateway in the Admin Dashboard.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            gateways.forEach { gw ->
                                val selected = gw.id == activeGateway?.id
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedGatewayId = gw.id }
                                        .testTag("gateway_option_${gw.code}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        RadioButton(
                                            selected = selected,
                                            onClick = { selectedGatewayId = gw.id }
                                        )
                                        Icon(
                                            imageVector = if (gw.providerType == GatewayProviderType.COD.key) {
                                                Icons.Rounded.Payments
                                            } else Icons.Rounded.CreditCard,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(gw.displayName, style = MaterialTheme.typography.titleSmall)
                                                StatusPill(
                                                    label = gw.mode.uppercase(),
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                            Text(
                                                text = gw.instructions.ifBlank {
                                                    GatewayProviderType.fromKey(gw.providerType).label
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = if (gw.feePercent == 0.0) "0% fee" else "+${gw.feePercent}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Order Summary
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryRow("Subtotal", formatInr(subtotal))
                            SummaryRow(
                                "Gateway Fee (${activeGateway?.feePercent ?: 0.0}%)",
                                formatInr(quote?.feeInr ?: 0.0)
                            )
                            HorizontalDivider()
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Total Payable", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    formatInr(quote?.totalInr ?: subtotal),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (validationError != null) {
                                Text(
                                    validationError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    when {
                                        activeGateway == null -> validationError = "Select an active payment gateway."
                                        shippingAddress.trim().length < 5 -> validationError = "Enter a full shipping address (min 5 characters)."
                                        !isValidPhoneNumber(contactPhone) -> validationError = "Enter a valid mobile number (10–15 digits)."
                                        else -> onPlaceOrder(
                                            items,
                                            activeGateway,
                                            customerName.ifBlank { profile?.displayName ?: "Ayurbot Buyer" },
                                            shippingAddress,
                                            contactPhone
                                        )
                                    }
                                },
                                enabled = !isBusy && activeGateway != null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("place_order_button")
                            ) {
                                Text(
                                    if (isBusy) "Processing Order..."
                                    else "Pay & Place Order • ${formatInr(quote?.totalInr ?: subtotal)}"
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

@Composable
private fun CartLineCard(item: CartItem, onUpdateQty: (String, Int) -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            AyurImage(
                imageKey = item.imageKey,
                contentDescription = item.medicineName,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.medicineName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    item.sellerName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    formatInr(item.unitPriceInr * item.quantity),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onUpdateQty(item.medicineId, item.quantity.toInt() - 1) }) {
                    Icon(
                        if (item.quantity <= 1) Icons.Rounded.DeleteOutline else Icons.Rounded.Remove,
                        contentDescription = "Decrease quantity",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "${item.quantity}",
                    style = MaterialTheme.typography.titleSmall
                )
                IconButton(onClick = { onUpdateQty(item.medicineId, item.quantity.toInt() + 1) }) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Increase quantity",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
