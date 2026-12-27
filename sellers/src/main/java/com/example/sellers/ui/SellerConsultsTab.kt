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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.ApprovalStatus
import com.example.data.model.ConsultationRecord
import com.example.data.model.ConsultationStatus
import com.example.data.model.Medicine
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionRecord
import com.example.ui.components.ConsultationStatusBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.UiState
import com.example.ui.components.formatInr

@Composable
internal fun SellerConsultsTab(
    consultationsState: UiState<List<ConsultationRecord>>,
    prescriptionsState: UiState<List<PrescriptionRecord>>,
    medicinesState: UiState<List<Medicine>>,
    isBusy: Boolean,
    onConfirmWithLink: (consultationId: String, meetingLink: String) -> Unit,
    onIssuePrescription: (consultation: ConsultationRecord, notes: String, lifestyle: String, items: List<PrescriptionItem>) -> Unit,
    onRetry: () -> Unit
) {
    val strings = LocalAppStrings.current
    var linkTarget by remember { mutableStateOf<ConsultationRecord?>(null) }
    var rxTarget by remember { mutableStateOf<ConsultationRecord?>(null) }

    val approvedMedicines = ((medicinesState as? UiState.Success)?.data.orEmpty())
        .filter { it.approvalStatus == ApprovalStatus.APPROVED.key }
    val prescriptionsByConsult = ((prescriptionsState as? UiState.Success)?.data.orEmpty())
        .associateBy { it.consultationId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = strings.sellerConsultsTitle,
                subtitle = strings.sellerConsultsSubtitle
            )
        }

        when (consultationsState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.MedicalServices,
                    title = "Couldn't load consultations",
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
                            icon = Icons.Rounded.MedicalServices,
                            title = "No consultation requests yet",
                            subtitle = "Bookings from Ayurbot buyers appear here in real time so you can share a call link and issue an e-prescription."
                        )
                    }
                } else {
                    items(list, key = { it.id }) { consult ->
                        val status = ConsultationStatus.fromKey(consult.status)
                        val existingRx = prescriptionsByConsult[consult.id]
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seller_consult_card_${consult.id}")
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
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = consult.customerName,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${consult.slotDate} • ${consult.slotTime} • ${if (consult.language == "hi") "हिंदी" else "English"} • ${formatInr(consult.feeInr)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    ConsultationStatusBadge(consult.status)
                                }
                                Text(
                                    text = consult.concerns,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (consult.meetingLink.isNotBlank()) {
                                    Text(
                                        text = "Link: ${consult.meetingLink}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (existingRx != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "E-Prescription issued (${existingRx.items.size} items)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (status == ConsultationStatus.REQUESTED) {
                                        Button(
                                            onClick = { linkTarget = consult },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("seller_confirm_consult_${consult.id}")
                                        ) {
                                            Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.sellerConfirmMeetingCta)
                                        }
                                    }
                                    if (status == ConsultationStatus.CONFIRMED) {
                                        OutlinedButton(
                                            onClick = { linkTarget = consult },
                                            enabled = !isBusy
                                        ) {
                                            Text("Edit Link")
                                        }
                                        Button(
                                            onClick = { rxTarget = consult },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("seller_issue_rx_${consult.id}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.sellerMarkCompletedCta)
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

    linkTarget?.let { consult ->
        ConfirmMeetingLinkDialog(
            consult = consult,
            isBusy = isBusy,
            onDismiss = { linkTarget = null },
            onConfirm = { link ->
                onConfirmWithLink(consult.id, link)
                linkTarget = null
            }
        )
    }

    rxTarget?.let { consult ->
        val scopedMeds = approvedMedicines.filter { it.sellerId == consult.sellerId }
            .ifEmpty { approvedMedicines }
        IssuePrescriptionDialog(
            consult = consult,
            availableMedicines = scopedMeds,
            isBusy = isBusy,
            onDismiss = { rxTarget = null },
            onSubmit = { notes, lifestyle, items ->
                onIssuePrescription(consult, notes, lifestyle, items)
                rxTarget = null
            }
        )
    }
}

@Composable
private fun ConfirmMeetingLinkDialog(
    consult: ConsultationRecord,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var link by remember { mutableStateOf(consult.meetingLink.ifBlank { "https://meet.google.com/" }) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.sellerConfirmMeetingCta, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Share a secure HTTPS link (Google Meet, Jitsi, or WhatsApp) for ${consult.customerName} (${consult.slotDate} • ${consult.slotTime}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it; localError = null },
                    label = { Text("HTTPS Video Call Link *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("seller_meeting_link_input")
                )
                localError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = link.trim()
                    if (!trimmed.startsWith("https://", ignoreCase = true) || trimmed.length < 12) {
                        localError = "Enter a valid https:// video meeting link."
                    } else {
                        onConfirm(trimmed)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("seller_meeting_link_confirm")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun IssuePrescriptionDialog(
    consult: ConsultationRecord,
    availableMedicines: List<Medicine>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (notes: String, lifestyle: String, items: List<PrescriptionItem>) -> Unit
) {
    val strings = LocalAppStrings.current
    var notes by remember { mutableStateOf("") }
    var lifestyle by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.rxIssueCta, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "For ${consult.customerName}",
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
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it; localError = null },
                    label = { Text("Vaidya Wellness Notes *") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rx_notes_input")
                )
                OutlinedTextField(
                    value = lifestyle,
                    onValueChange = { lifestyle = it },
                    label = { Text("Dinacharya & Diet Advice") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                Text(
                    "Select Approved Medicines",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (availableMedicines.isEmpty()) {
                    Text(
                        "No approved medicines found under this clinic yet. Get at least one medicine approved before issuing an e-prescription.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    availableMedicines.forEach { med ->
                        val checked = med.id in selectedIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) selectedIds.add(med.id) else selectedIds.remove(med.id)
                                    localError = null
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(med.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${med.dosage.ifBlank { med.unitLabel }} • ${formatInr(med.priceInr)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                localError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = availableMedicines.filter { it.id in selectedIds }.map { med ->
                        PrescriptionItem(
                            medicineId = med.id,
                            medicineName = med.name,
                            sellerId = med.sellerId,
                            sellerOwnerUid = med.sellerOwnerUid,
                            sellerName = med.sellerName,
                            unitPriceInr = med.priceInr,
                            unitLabel = med.unitLabel,
                            imageKey = med.imageKey,
                            dosage = med.dosage.ifBlank { "As directed by Vaidya" },
                            timing = "After meals",
                            durationDays = 30,
                            quantity = 1
                        )
                    }
                    when {
                        notes.trim().length < 3 -> localError = "Enter brief wellness notes."
                        chosen.isEmpty() -> localError = "Select at least one approved medicine."
                        else -> onSubmit(notes.trim(), lifestyle.trim(), chosen)
                    }
                },
                enabled = !isBusy && availableMedicines.isNotEmpty(),
                modifier = Modifier.testTag("rx_issue_submit_button")
            ) {
                Text("Issue Rx & Complete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
