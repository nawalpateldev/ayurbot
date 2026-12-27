package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.ConsultationRecord
import com.example.data.model.ConsultationStatus
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionRecord
import com.example.data.model.REVIEW_TARGET_SELLER
import com.example.data.model.Review
import com.example.data.model.Seller
import com.example.data.model.SellerType
import com.example.data.model.ratingFor
import com.example.ui.components.AyurImage
import com.example.ui.components.ConsultationStatusBadge
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.RatingPill
import com.example.ui.components.UiState
import com.example.ui.components.formatInr

private val DEFAULT_DATE_SLOTS = listOf("Today", "Tomorrow", "In 2 Days", "This Weekend")
private val DEFAULT_TIME_SLOTS = listOf("10:00 AM", "11:30 AM", "03:00 PM", "05:30 PM", "07:00 PM")

@Composable
fun ConsultScreen(
    sellersState: UiState<List<Seller>>,
    sellerReviews: List<Review>,
    consultationsState: UiState<List<ConsultationRecord>>,
    prescriptionsState: UiState<List<PrescriptionRecord>>,
    isGuest: Boolean,
    isBusy: Boolean,
    onBookConsultation: (seller: Seller, slotDate: String, slotTime: String, language: String, concerns: String) -> Unit,
    onCancelConsultation: (consultationId: String) -> Unit,
    onAddPrescriptionToCart: (items: List<PrescriptionItem>) -> Unit,
    onRequestSignIn: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var bookingTarget by remember { mutableStateOf<Seller?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = strings.consultScreenTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = strings.consultSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            DisclaimerBanner(text = strings.aiMedicalDisclaimer)
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.consultTabVaidyas) },
                modifier = Modifier.testTag("consult_tab_vaidyas")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(strings.consultTabBookings) },
                modifier = Modifier.testTag("consult_tab_bookings")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(strings.consultTabRx) },
                modifier = Modifier.testTag("consult_tab_rx")
            )
        }

        when (selectedTab) {
            0 -> VaidyasDirectoryPane(
                sellersState = sellersState,
                sellerReviews = sellerReviews,
                onBookClick = { seller ->
                    if (isGuest) onRequestSignIn() else bookingTarget = seller
                },
                onRetry = onRetry
            )
            1 -> CustomerBookingsPane(
                consultationsState = consultationsState,
                isGuest = isGuest,
                isBusy = isBusy,
                onCancel = onCancelConsultation,
                onRequestSignIn = onRequestSignIn,
                onSwitchToVaidyas = { selectedTab = 0 },
                onRetry = onRetry
            )
            else -> CustomerPrescriptionsPane(
                prescriptionsState = prescriptionsState,
                isGuest = isGuest,
                isBusy = isBusy,
                onAddAllToCart = onAddPrescriptionToCart,
                onRequestSignIn = onRequestSignIn,
                onSwitchToVaidyas = { selectedTab = 0 },
                onRetry = onRetry
            )
        }
    }

    bookingTarget?.let { seller ->
        BookConsultationDialog(
            seller = seller,
            defaultLanguage = language,
            isBusy = isBusy,
            onDismiss = { bookingTarget = null },
            onConfirm = { slotDate, slotTime, langCode, concerns ->
                onBookConsultation(seller, slotDate, slotTime, langCode, concerns)
                bookingTarget = null
                selectedTab = 1
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaidyasDirectoryPane(
    sellersState: UiState<List<Seller>>,
    sellerReviews: List<Review>,
    onBookClick: (Seller) -> Unit,
    onRetry: () -> Unit
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        when (sellersState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.MedicalServices,
                    title = "Couldn't load Vaidyas",
                    subtitle = sellersState.message,
                    actionLabel = strings.retry,
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                val vaidyas = sellersState.data.sortedByDescending {
                    it.sellerType.equals(SellerType.VAIDHYA.key, ignoreCase = true)
                }
                if (vaidyas.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.MedicalServices,
                            title = "No verified Vaidyas yet",
                            subtitle = "Approved Ayurvedic clinics and Vaidyas will appear here once verified."
                        )
                    }
                } else {
                    items(vaidyas, key = { it.id }) { seller ->
                        val summary = sellerReviews.ratingFor(REVIEW_TARGET_SELLER, seller.id)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("consult_vaidya_card_${seller.id}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    AyurImage(
                                        imageKey = seller.imageKey,
                                        contentDescription = seller.name,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = seller.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Verified,
                                                contentDescription = "Verified",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = "${SellerType.fromKey(seller.sellerType).label} • ${seller.region}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        RatingPill(summary)
                                    }
                                }
                                Text(
                                    text = seller.specialty,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (seller.bio.isNotBlank()) {
                                    Text(
                                        text = seller.bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Translate,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = seller.languagesSpoken.joinToString(" / ") {
                                                    if (it.equals("hi", ignoreCase = true)) "हिं" else "EN"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "AYUSH: ${seller.licenseNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                                            text = strings.consultFeeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = formatInr(seller.consultationFeeInr),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Button(
                                        onClick = { onBookClick(seller) },
                                        modifier = Modifier.testTag("book_consult_${seller.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.consultBookCta)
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

@Composable
private fun CustomerBookingsPane(
    consultationsState: UiState<List<ConsultationRecord>>,
    isGuest: Boolean,
    isBusy: Boolean,
    onCancel: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onSwitchToVaidyas: () -> Unit,
    onRetry: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    if (isGuest) {
        EmptyStatePanel(
            icon = Icons.Rounded.CalendarMonth,
            title = "Sign in to manage bookings",
            subtitle = "Book 1:1 Vaidya video sessions and track your confirmed meeting links.",
            actionLabel = "Sign in with Google",
            onAction = onRequestSignIn
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        when (consultationsState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Couldn't load bookings",
                    subtitle = consultationsState.message,
                    actionLabel = strings.retry,
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                val list = consultationsState.data
                if (list.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "No bookings yet",
                            subtitle = strings.consultNoBookings,
                            actionLabel = strings.consultTabVaidyas,
                            onAction = onSwitchToVaidyas
                        )
                    }
                } else {
                    items(list, key = { it.id }) { consult ->
                        val status = ConsultationStatus.fromKey(consult.status)
                        val validMeetingLink = consult.meetingLink.startsWith("https://", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("booking_card_${consult.id}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = consult.sellerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ConsultationStatusBadge(consult.status)
                                }
                                Text(
                                    text = "${consult.slotDate} • ${consult.slotTime} • ${if (consult.language == "hi") "हिंदी" else "English"} • ${formatInr(consult.feeInr)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = consult.concerns,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (status == ConsultationStatus.CONFIRMED && validMeetingLink) {
                                        Button(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(consult.meetingLink))
                                                runCatching { context.startActivity(intent) }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("join_call_${consult.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Videocam,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.consultJoinCall)
                                        }
                                    }
                                    if (status == ConsultationStatus.REQUESTED) {
                                        OutlinedButton(
                                            onClick = { onCancel(consult.id) },
                                            enabled = !isBusy,
                                            modifier = Modifier.testTag("cancel_consult_${consult.id}")
                                        ) {
                                            Text(strings.cancel)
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

@Composable
private fun CustomerPrescriptionsPane(
    prescriptionsState: UiState<List<PrescriptionRecord>>,
    isGuest: Boolean,
    isBusy: Boolean,
    onAddAllToCart: (List<PrescriptionItem>) -> Unit,
    onRequestSignIn: () -> Unit,
    onSwitchToVaidyas: () -> Unit,
    onRetry: () -> Unit
) {
    val strings = LocalAppStrings.current

    if (isGuest) {
        EmptyStatePanel(
            icon = Icons.Rounded.ReceiptLong,
            title = "Sign in to view e-prescriptions",
            subtitle = "After a completed Vaidya session, add recommended remedies to your cart in one tap.",
            actionLabel = "Sign in with Google",
            onAction = onRequestSignIn
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        when (prescriptionsState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "Couldn't load prescriptions",
                    subtitle = prescriptionsState.message,
                    actionLabel = strings.retry,
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                val list = prescriptionsState.data
                if (list.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No e-prescriptions yet",
                            subtitle = strings.consultNoRx,
                            actionLabel = strings.consultTabVaidyas,
                            onAction = onSwitchToVaidyas
                        )
                    }
                } else {
                    items(list, key = { it.id }) { rx ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rx_card_${rx.id}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = strings.rxTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${rx.items.size} item(s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = rx.sellerName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = rx.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (rx.lifestyleAdvice.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Lifestyle: ${rx.lifestyleAdvice}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                HorizontalDivider()
                                rx.items.forEach { item ->
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.medicineName} (×${item.quantity})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${item.dosage} • ${item.timing} • ${item.durationDays}d",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = formatInr(item.unitPriceInr * item.quantity),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onAddAllToCart(rx.items) },
                                    enabled = !isBusy && rx.items.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("rx_add_to_cart_${rx.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingCartCheckout,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.rxAddAllToCart)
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
private fun BookConsultationDialog(
    seller: Seller,
    defaultLanguage: AppLanguage,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (slotDate: String, slotTime: String, language: String, concerns: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedDate by remember { mutableStateOf(DEFAULT_DATE_SLOTS.first()) }
    var selectedTime by remember { mutableStateOf(DEFAULT_TIME_SLOTS[1]) }
    var selectedLang by remember { mutableStateOf(defaultLanguage.code) }
    var concerns by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.consultBookCta, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${seller.name} • ${formatInr(seller.consultationFeeInr)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Preferred Day", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DEFAULT_DATE_SLOTS) { d ->
                        FilterChip(
                            selected = selectedDate == d,
                            onClick = { selectedDate = d },
                            label = { Text(d) }
                        )
                    }
                }
                Text("Preferred Time", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DEFAULT_TIME_SLOTS) { t ->
                        FilterChip(
                            selected = selectedTime == t,
                            onClick = { selectedTime = t },
                            label = { Text(t) }
                        )
                    }
                }
                Text("Consultation Language", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedLang == "en",
                        onClick = { selectedLang = "en" },
                        label = { Text("English") }
                    )
                    FilterChip(
                        selected = selectedLang == "hi",
                        onClick = { selectedLang = "hi" },
                        label = { Text("हिंदी") }
                    )
                }
                OutlinedTextField(
                    value = concerns,
                    onValueChange = { concerns = it; localError = null },
                    label = { Text(strings.consultConcernsHint) },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("consult_concerns_input")
                )
                localError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (concerns.trim().length < 5) {
                        localError = "Please describe your wellness goal (at least 5 characters)."
                    } else {
                        onConfirm(selectedDate, selectedTime, selectedLang, concerns.trim())
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("consult_confirm_button")
            ) {
                Text(strings.consultConfirmBooking)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
