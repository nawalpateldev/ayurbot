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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ApprovalStatus
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.Review
import com.example.data.model.Vendor
import com.example.data.model.VendorType
import com.example.ui.components.ApprovalBadge
import com.example.ui.components.AyurImage
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.OrderTrackingTimeline
import com.example.ui.components.ReviewCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.UiState
import com.example.ui.components.formatInr

@Composable
fun VendorPortalScreen(
    myVendorsState: UiState<List<Vendor>>,
    myMedicinesState: UiState<List<Medicine>>,
    vendorOrdersState: UiState<List<OrderRecord>>,
    vendorReviewsState: UiState<List<Review>>,
    onRegisterVendor: (
        name: String, vendorType: String, specialty: String,
        region: String, licenseNumber: String, bio: String, imageKey: String
    ) -> Unit,
    onSaveMedicine: (
        vendor: Vendor, existingId: String?, name: String, brandName: String,
        category: String, dosha: String, desc: String, symptoms: String,
        diseases: String, usageInstructions: String, ingredients: String, dosage: String,
        priceInr: Double, stockQty: Long, unitLabel: String, imageKey: String
    ) -> Unit,
    onDeleteMedicine: (String) -> Unit,
    onAdvanceOrderStatus: (
        orderId: String,
        newStatus: OrderStatus,
        note: String,
        courierName: String?,
        trackingId: String?,
        dispatchNote: String?
    ) -> Unit,
    onRetry: () -> Unit = {},
    externalTab: Int? = null
) {
    var internalTab by remember { mutableIntStateOf(0) }
    val selectedTab = externalTab ?: internalTab
    var showRegisterDialog by remember { mutableStateOf(false) }
    var editingMedicine by remember { mutableStateOf<Medicine?>(null) }
    var showAddMedicineDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Medicine?>(null) }
    var selectedVendorId by remember { mutableStateOf<String?>(null) }
    var showLowStockOnly by remember { mutableStateOf(false) }
    var trackingDialogTarget by remember { mutableStateOf<Pair<OrderRecord, OrderStatus>?>(null) }

    val vendors = (myVendorsState as? UiState.Success)?.data.orEmpty()
    val primaryVendor = vendors.firstOrNull { it.id == selectedVendorId }
        ?: vendors.firstOrNull { it.approvalStatus == ApprovalStatus.APPROVED.key }
        ?: vendors.firstOrNull()
    val allMedicines = (myMedicinesState as? UiState.Success)?.data.orEmpty()
    val scopedMedicines = if (vendors.size > 1 && primaryVendor != null) {
        allMedicines.filter { it.vendorId == primaryVendor.id }
    } else {
        allMedicines
    }
    val medicines = if (showLowStockOnly) {
        scopedMedicines.filter { it.isOutOfStock() || it.isLowStock() }
    } else {
        scopedMedicines
    }
    val lowStockCount = scopedMedicines.count { it.isOutOfStock() || it.isLowStock() }
    val orders = (vendorOrdersState as? UiState.Success)?.data.orEmpty()
    val myVendorIds = remember(vendors) { vendors.map { it.id }.toSet() }
    val myReviews = (vendorReviewsState as? UiState.Success)?.data.orEmpty()
        .filter { it.targetId in myVendorIds }

    Column(modifier = Modifier.fillMaxSize()) {
        if (externalTab == null) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                listOf("Clinic / Store", "Medicines (${scopedMedicines.size})", "Orders (${orders.size})", "Reviews (${myReviews.size})")
                    .forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { internalTab = idx },
                            text = { Text(label) }
                        )
                    }
            }
        }

        // Multi-clinic switcher when vendor owns more than one clinic/store
        if (vendors.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(vendors, key = { it.id }) { clinic ->
                    FilterChip(
                        selected = clinic.id == primaryVendor?.id,
                        onClick = { selectedVendorId = clinic.id },
                        label = { Text(clinic.name, maxLines = 1) },
                        modifier = Modifier.testTag("vendor_switcher_${clinic.id}")
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                when (myVendorsState) {
                    is UiState.Loading -> LoadingPanel()
                    is UiState.Error -> EmptyStatePanel(
                        icon = Icons.Rounded.Storefront,
                        title = "Error loading vendor profile",
                        subtitle = myVendorsState.message,
                        actionLabel = "Retry",
                        onAction = onRetry
                    )
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                SectionHeader(
                                    title = "Vaidhya / Vendor Portal",
                                    subtitle = "All new registrations stay Pending until admin verification",
                                    actionLabel = if (vendors.isEmpty()) null else "+ New",
                                    onAction = { showRegisterDialog = true }
                                )
                            }
                            if (vendors.isEmpty()) {
                                item {
                                    EmptyStatePanel(
                                        icon = Icons.Rounded.Storefront,
                                        title = "Register your Ayurvedic Store",
                                        subtitle = "Onboard as a regional Vaidhya, Organization, or GMP Manufacturer. Once approved by an admin, your catalog becomes visible to buyers.",
                                        actionLabel = "Register Vendor Profile",
                                        onAction = { showRegisterDialog = true }
                                    )
                                }
                            } else {
                                items(vendors, key = { it.id }) { vendor ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 1.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(vendor.name, style = MaterialTheme.typography.titleLarge)
                                                    Text(
                                                        "${VendorType.fromKey(vendor.vendorType).label} • ${vendor.region}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                ApprovalBadge(vendor.approvalStatus)
                                            }
                                            Text("License: ${vendor.licenseNumber}", style = MaterialTheme.typography.labelLarge)
                                            Text("Specialty: ${vendor.specialty}", style = MaterialTheme.typography.bodyMedium)
                                            if (vendor.bio.isNotBlank()) {
                                                Text(
                                                    vendor.bio,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (vendor.moderationNote.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.errorContainer,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "Admin Note: ${vendor.moderationNote}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.padding(10.dp)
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

            1 -> {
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
                                Text("My Formulations", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "New or edited medicines require admin approval before appearing in store.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (primaryVendor != null) {
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        editingMedicine = null
                                        showAddMedicineDialog = true
                                    },
                                    modifier = Modifier.testTag("vendor_add_medicine_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                        }
                        if (scopedMedicines.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showLowStockOnly,
                                    onClick = { showLowStockOnly = false },
                                    label = { Text("All (${scopedMedicines.size})") }
                                )
                                FilterChip(
                                    selected = showLowStockOnly,
                                    onClick = { showLowStockOnly = true },
                                    label = { Text("Low / Out of Stock ($lowStockCount)") },
                                    modifier = Modifier.testTag("vendor_low_stock_filter")
                                )
                            }
                        }
                    }
                    if (primaryVendor == null) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Storefront,
                                title = "Create a vendor profile first",
                                subtitle = "Register your Vaidhya clinic or organization in the Clinic tab before adding medicines.",
                                actionLabel = "Register Now",
                                onAction = { showRegisterDialog = true }
                            )
                        }
                    } else if (medicines.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Medication,
                                title = "No medicines submitted yet",
                                subtitle = "Submit your first Ayurvedic formulation for admin review.",
                                actionLabel = "Add Medicine",
                                onAction = {
                                    editingMedicine = null
                                    showAddMedicineDialog = true
                                }
                            )
                        }
                    } else {
                        items(medicines, key = { it.id }) { med ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    AyurImage(
                                        imageKey = med.imageKey,
                                        contentDescription = med.name,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(med.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${formatInr(med.priceInr)} • Stock ${med.stockQty}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            ApprovalBadge(med.approvalStatus)
                                            StockStatusBadge(med.stockQty)
                                        }
                                        if (med.moderationNote.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "Admin Note: ${med.moderationNote}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingMedicine = med
                                        showAddMedicineDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${med.name}")
                                    }
                                    IconButton(onClick = { deleteCandidate = med }) {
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

            2 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        SectionHeader(
                            title = "Vendor Fulfillment Orders",
                            subtitle = "Advance tracking stages to update buyers in real time"
                        )
                    }
                    if (orders.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.LocalShipping,
                                title = "No incoming orders yet",
                                subtitle = "Orders placed for your approved medicines will appear here."
                            )
                        }
                    } else {
                        items(orders, key = { it.id }) { ord ->
                            val status = OrderStatus.fromKey(ord.orderStatus)
                            val nextStage = OrderStatus.pipeline.getOrNull(status.stepIndex + 1)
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
                                            Text(ord.paymentReference, style = MaterialTheme.typography.labelSmall)
                                            Text("${ord.medicineName} (x${ord.quantity})", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Buyer: ${ord.customerName} • ${ord.shippingAddress}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            formatInr(ord.totalInr),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    OrderTrackingTimeline(ord.orderStatus)
                                    if (nextStage != null && status != OrderStatus.CANCELLED) {
                                        Button(
                                            onClick = {
                                                if (nextStage == OrderStatus.SHIPPED) {
                                                    trackingDialogTarget = ord to nextStage
                                                } else {
                                                    onAdvanceOrderStatus(
                                                        ord.id,
                                                        nextStage,
                                                        "Marked ${nextStage.label} by ${ord.vendorName}.",
                                                        null,
                                                        null,
                                                        null
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Advance to ${nextStage.label}")
                                        }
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        SectionHeader(
                            title = "Vaidhya / Org Reviews",
                            subtitle = "Verified customer ratings for your practice"
                        )
                    }
                    if (myReviews.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Storefront,
                                title = "No vendor reviews yet",
                                subtitle = "Customer ratings for your store will appear here."
                            )
                        }
                    } else {
                        items(myReviews, key = { it.id }) { ReviewCard(it) }
                    }
                }
            }
        }
    }

    if (showRegisterDialog) {
        RegisterVendorDialog(
            onDismiss = { showRegisterDialog = false },
            onSubmit = { name, type, specialty, region, license, bio, img ->
                onRegisterVendor(name, type, specialty, region, license, bio, img)
                showRegisterDialog = false
            }
        )
    }

    if (showAddMedicineDialog && primaryVendor != null) {
        MedicineEditorDialog(
            existing = editingMedicine,
            onDismiss = { showAddMedicineDialog = false },
            onSubmit = { name, brand, cat, dosha, desc, symptoms, diseases, usage, ing, dose, price, stock, unit, img ->
                onSaveMedicine(
                    primaryVendor, editingMedicine?.id, name, brand, cat, dosha,
                    desc, symptoms, diseases, usage, ing, dose, price, stock, unit, img
                )
                showAddMedicineDialog = false
            }
        )
    }

    deleteCandidate?.let { med ->
        ConfirmDialog(
            title = "Delete Medicine?",
            message = "Remove ${med.name} from your catalog?",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteMedicine(med.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }

    trackingDialogTarget?.let { (ord, nextStage) ->
        ShipmentTrackingDialog(
            order = ord,
            nextStage = nextStage,
            onDismiss = { trackingDialogTarget = null },
            onConfirm = { courier, trackingId, note ->
                onAdvanceOrderStatus(
                    ord.id,
                    nextStage,
                    "Dispatched via ${courier.ifBlank { "courier" }}${if (trackingId.isNotBlank()) " (#$trackingId)" else ""}.",
                    courier.ifBlank { null },
                    trackingId.ifBlank { null },
                    note.ifBlank { null }
                )
                trackingDialogTarget = null
            }
        )
    }
}

@Composable
private fun ShipmentTrackingDialog(
    order: OrderRecord,
    nextStage: OrderStatus,
    onDismiss: () -> Unit,
    onConfirm: (courier: String, trackingId: String, note: String) -> Unit
) {
    var courier by remember { mutableStateOf(order.courierName) }
    var trackingId by remember { mutableStateOf(order.trackingId) }
    var note by remember { mutableStateOf(order.dispatchNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dispatch Details — ${nextStage.label}", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${order.medicineName} (x${order.quantity}) • ${order.customerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = courier,
                    onValueChange = { courier = it },
                    label = { Text("Courier Partner (e.g. Delhivery, BlueDart)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trackingId,
                    onValueChange = { trackingId = it },
                    label = { Text("Tracking / AWB Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Dispatch Note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(courier.trim(), trackingId.trim(), note.trim()) }) {
                Text("Mark ${nextStage.label}")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RegisterVendorDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var vendorType by remember { mutableStateOf(VendorType.VAIDHYA.key) }
    var specialty by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var license by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Vaidhya / Vendor", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Submitted profiles start as Pending until approved by an Ayurbot administrator.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(VendorType.entries) { vt ->
                        FilterChip(
                            selected = vendorType == vt.key,
                            onClick = { vendorType = vt.key },
                            label = { Text(vt.label) }
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Clinic / Brand Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = specialty, onValueChange = { specialty = it }, label = { Text("Specialty (e.g. Rasayana)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = region, onValueChange = { region = it }, label = { Text("City & State") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = license, onValueChange = { license = it }, label = { Text("AYUSH / GMP License No.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("About your practice") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.trim().length < 2 || specialty.trim().length < 2 || region.trim().length < 2 || license.trim().length < 2) {
                    error = "Fill name, specialty, region, and license number."
                } else {
                    onSubmit(name, vendorType, specialty, region, license, bio, "clinic")
                }
            }) { Text("Submit for Approval") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MedicineEditorDialog(
    existing: Medicine?,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String, brandName: String, category: String, dosha: String,
        desc: String, symptoms: String, diseases: String, usageInstructions: String,
        ingredients: String, dosage: String, priceInr: Double, stockQty: Long,
        unitLabel: String, imageKey: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var brandName by remember { mutableStateOf(existing?.brandName.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: MedicineCategory.CHURNA.key) }
    var dosha by remember { mutableStateOf(existing?.doshaSuitability ?: DoshaType.TRIDOSHA.key) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var symptoms by remember { mutableStateOf(existing?.symptoms.orEmpty()) }
    var diseases by remember { mutableStateOf(existing?.diseases.orEmpty()) }
    var usageInstructions by remember { mutableStateOf(existing?.usageInstructions.orEmpty()) }
    var ingredients by remember { mutableStateOf(existing?.ingredients.orEmpty()) }
    var dosage by remember { mutableStateOf(existing?.dosage.orEmpty()) }
    var priceText by remember { mutableStateOf(existing?.priceInr?.toString().orEmpty()) }
    var stockText by remember { mutableStateOf(existing?.stockQty?.toString() ?: "20") }
    var unitLabel by remember { mutableStateOf(existing?.unitLabel ?: "100g Jar") }
    var imageKey by remember { mutableStateOf(existing?.imageKey ?: "churna") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Medicine" else "Edit Medicine", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Note: All new or updated medicines go to the Pending moderation queue until approved by Admin. Add symptoms, diseases, and uses so shoppers can find this medicine accurately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Medicine Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = brandName, onValueChange = { brandName = it }, label = { Text("Brand / Manufacturer Name") }, placeholder = { Text("e.g. Kottakkal, Devbhoomi Pure") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MedicineCategory.entries) { cat ->
                        FilterChip(selected = category == cat.key, onClick = { category = cat.key }, label = { Text(cat.label) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(DoshaType.VATA, DoshaType.PITTA, DoshaType.KAPHA, DoshaType.TRIDOSHA)) { d ->
                        FilterChip(selected = dosha == d.key, onClick = { dosha = d.key }, label = { Text(d.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Price (INR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it },
                        label = { Text("Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = unitLabel, onValueChange = { unitLabel = it }, label = { Text("Unit (e.g. 200ml Bottle)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = imageKey == "churna", onClick = { imageKey = "churna" }, label = { Text("Powder Jar") })
                    FilterChip(selected = imageKey == "tonic", onClick = { imageKey = "tonic" }, label = { Text("Elixir Bottle") })
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = symptoms,
                    onValueChange = { symptoms = it },
                    label = { Text("Symptoms / Relief (comma-separated)") },
                    placeholder = { Text("e.g. acidity, bloating, stress, cough") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = diseases,
                    onValueChange = { diseases = it },
                    label = { Text("Diseases / Conditions (comma-separated)") },
                    placeholder = { Text("e.g. insomnia, constipation, migraine") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = usageInstructions,
                    onValueChange = { usageInstructions = it },
                    label = { Text("Uses / Therapeutic Benefits") },
                    placeholder = { Text("Describe when and what this medicine is used for") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = ingredients, onValueChange = { ingredients = it }, label = { Text("Key Ingredients") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text("Suggested Dosage") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val price = priceText.toDoubleOrNull()
                val stock = stockText.toLongOrNull()
                when {
                    name.trim().length < 2 -> error = "Medicine name is required."
                    description.trim().length < 5 -> error = "Description must be at least 5 characters."
                    price == null || price <= 0 -> error = "Enter a valid price."
                    stock == null || stock < 0 -> error = "Enter a valid stock count."
                    else -> onSubmit(
                        name, brandName, category, dosha, description,
                        symptoms, diseases, usageInstructions,
                        ingredients, dosage, price, stock, unitLabel, imageKey
                    )
                }
            }) { Text("Submit for Review") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
