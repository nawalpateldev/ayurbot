package com.example.sellers.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.compliance.DmraComplianceEngine
import com.example.core.compliance.DmraSeverity
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.Seller
import com.example.data.model.SellerType
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.WarningOchre

private val IMAGE_KEY_OPTIONS = listOf("churna" to "Churna", "tonic" to "Elixir", "clinic" to "Clinic", "hero" to "Apothecary")

@Composable
internal fun RegisterSellerDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        sellerType: String,
        specialty: String,
        region: String,
        licenseNumber: String,
        bio: String,
        imageKey: String,
        consultationFeeInr: Double
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var sellerType by remember { mutableStateOf(SellerType.VAIDHYA.key) }
    var specialty by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var license by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var consultFeeText by remember { mutableStateOf("499") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Clinic / Seller", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "New storefronts stay hidden from buyers until verified on the Admin Web Dashboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; localError = null },
                    label = { Text("Clinic / Brand Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("seller_reg_name_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SellerType.entries) { type ->
                        FilterChip(
                            selected = sellerType == type.key,
                            onClick = { sellerType = type.key },
                            label = { Text(type.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it; localError = null },
                    label = { Text("Specialty *") },
                    placeholder = { Text("e.g. Rasayana & Panchakarma") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("seller_reg_specialty_input")
                )
                OutlinedTextField(
                    value = region,
                    onValueChange = { region = it; localError = null },
                    label = { Text("City & State *") },
                    placeholder = { Text("e.g. Thrissur, Kerala") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("seller_reg_region_input")
                )
                OutlinedTextField(
                    value = license,
                    onValueChange = { license = it; localError = null },
                    label = { Text("AYUSH / Mfg License No. *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("seller_reg_license_input")
                )
                OutlinedTextField(
                    value = consultFeeText,
                    onValueChange = { consultFeeText = it; localError = null },
                    label = { Text("1:1 Video Consult Fee (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("seller_reg_fee_input")
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Short Bio (Optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                localError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fee = consultFeeText.toDoubleOrNull() ?: 499.0
                    when {
                        name.trim().length < 2 -> localError = "Enter a valid clinic or seller name."
                        specialty.trim().length < 2 -> localError = "Specialty is required."
                        region.trim().length < 2 -> localError = "City & state is required."
                        license.trim().length < 2 -> localError = "AYUSH license number is required."
                        fee < 0.0 || fee > 25000.0 -> localError = "Enter a valid consultation fee (INR)."
                        else -> onSubmit(name, sellerType, specialty, region, license, bio, "clinic", fee)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("seller_reg_submit_button")
            ) {
                Text(if (isBusy) "Submitting..." else "Submit for Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun SaveMedicineDialog(
    seller: Seller,
    existing: Medicine?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        brandName: String,
        category: String,
        doshaSuitability: String,
        description: String,
        symptoms: String,
        diseases: String,
        usageInstructions: String,
        ingredients: String,
        dosage: String,
        priceInr: Double,
        stockQty: Long,
        unitLabel: String,
        imageKey: String,
        disclaimerAccepted: Boolean
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var brandName by remember { mutableStateOf(existing?.brandName.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: MedicineCategory.CHURNA.key) }
    var dosha by remember { mutableStateOf(existing?.doshaSuitability ?: DoshaType.TRIDOSHA.key) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var symptoms by remember { mutableStateOf(existing?.symptoms.orEmpty()) }
    var diseases by remember { mutableStateOf(existing?.diseases.orEmpty()) }
    var usage by remember { mutableStateOf(existing?.usageInstructions.orEmpty()) }
    var ingredients by remember { mutableStateOf(existing?.ingredients.orEmpty()) }
    var dosage by remember { mutableStateOf(existing?.dosage.orEmpty()) }
    var priceText by remember { mutableStateOf(existing?.priceInr?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty()) }
    var stockText by remember { mutableStateOf(existing?.stockQty?.toString() ?: "20") }
    var unitLabel by remember { mutableStateOf(existing?.unitLabel ?: "100g Jar") }
    var imageKey by remember { mutableStateOf(existing?.imageKey ?: "churna") }
    var disclaimerAccepted by remember { mutableStateOf(existing?.disclaimerAccepted ?: false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val dmraReport = remember(name, description, symptoms, diseases, usage) {
        DmraComplianceEngine.evaluateMedicineFields(
            name = name,
            description = description,
            symptoms = symptoms,
            diseases = diseases,
            usageInstructions = usage
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(if (existing == null) "Add Medicine" else "Edit Medicine", style = MaterialTheme.typography.headlineSmall)
                Text("Seller: ${seller.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; localError = null },
                    label = { Text("Medicine Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("med_name_input")
                )
                OutlinedTextField(
                    value = brandName,
                    onValueChange = { brandName = it },
                    label = { Text("Brand Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MedicineCategory.entries) { c ->
                        FilterChip(
                            selected = category == c.key,
                            onClick = { category = c.key },
                            label = { Text(c.label) }
                        )
                    }
                }
                Text("Dosha Balance", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(DoshaType.TRIDOSHA, DoshaType.VATA, DoshaType.PITTA, DoshaType.KAPHA)) { d ->
                        FilterChip(
                            selected = dosha == d.key,
                            onClick = { dosha = d.key },
                            label = { Text(d.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it; localError = null },
                        label = { Text("Price (INR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("med_price_input")
                    )
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it; localError = null },
                        label = { Text("Stock *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("med_stock_input")
                    )
                }
                OutlinedTextField(
                    value = unitLabel,
                    onValueChange = { unitLabel = it },
                    label = { Text("Pack Size (e.g. 100g Jar)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; localError = null },
                    label = { Text("Description *") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("med_desc_input")
                )
                OutlinedTextField(
                    value = symptoms,
                    onValueChange = { symptoms = it },
                    label = { Text("Symptoms (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = diseases,
                    onValueChange = { diseases = it },
                    label = { Text("Conditions / Diseases") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = usage,
                    onValueChange = { usage = it },
                    label = { Text("Usage Instructions") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ingredients,
                    onValueChange = { ingredients = it },
                    label = { Text("Key Ingredients") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    label = { Text("Suggested Dosage") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Image Style", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(IMAGE_KEY_OPTIONS) { (key, label) ->
                        FilterChip(
                            selected = imageKey == key,
                            onClick = { imageKey = key },
                            label = { Text(label) }
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        dmraReport.hasBlockingViolations -> MaterialTheme.colorScheme.errorContainer
                        dmraReport.hasWarnings -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            dmraReport.hasBlockingViolations -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            dmraReport.hasWarnings -> WarningOchre.copy(alpha = 0.5f)
                            else -> SuccessJade.copy(alpha = 0.4f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("dmra_compliance_panel")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when {
                                    dmraReport.hasBlockingViolations -> Icons.Rounded.Block
                                    dmraReport.hasWarnings -> Icons.Rounded.WarningAmber
                                    else -> Icons.Rounded.VerifiedUser
                                },
                                contentDescription = null,
                                tint = when {
                                    dmraReport.hasBlockingViolations -> MaterialTheme.colorScheme.error
                                    dmraReport.hasWarnings -> WarningOchre
                                    else -> SuccessJade
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.dmraWarningTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (dmraReport.issues.isEmpty()) {
                            Text(
                                text = strings.dmraCleanMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessJade
                            )
                        } else {
                            dmraReport.issues.forEach { issue ->
                                Text(
                                    text = "${if (issue.severity == DmraSeverity.BLOCK) "BLOCKED" else "HINT"}: \"${issue.term}\" — ${issue.suggestion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (issue.severity == DmraSeverity.BLOCK) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = disclaimerAccepted,
                        onCheckedChange = { disclaimerAccepted = it; localError = null },
                        modifier = Modifier.testTag("dmra_disclaimer_checkbox")
                    )
                    Text(
                        text = strings.dmraDisclaimerCheckbox,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                localError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull()
                    val stock = stockText.toLongOrNull()
                    when {
                        name.trim().length < 2 -> localError = "Enter a valid medicine name."
                        description.trim().length < 5 -> localError = "Description must be at least 5 characters."
                        price == null || price <= 0.0 || price > 100000.0 -> localError = "Enter a valid price in INR."
                        stock == null || stock !in 0L..100000L -> localError = "Enter a valid stock quantity."
                        dmraReport.hasBlockingViolations -> localError = strings.dmraBlockedMessage
                        !disclaimerAccepted -> localError = "Please confirm the DMRA 1954 compliance declaration."
                        else -> onSubmit(
                            name, brandName, category, dosha, description, symptoms, diseases,
                            usage, ingredients, dosage, price, stock, unitLabel, imageKey, true
                        )
                    }
                },
                enabled = !isBusy && !dmraReport.hasBlockingViolations,
                modifier = Modifier.testTag("med_save_submit_button")
            ) {
                Text(if (isBusy) "Saving..." else "Submit for Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun ShipmentTrackingDialog(
    order: OrderRecord,
    nextStatus: OrderStatus,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (courierName: String, trackingId: String, dispatchNote: String) -> Unit
) {
    var courier by remember { mutableStateOf(order.courierName) }
    var trackingId by remember { mutableStateOf(order.trackingId) }
    var dispatchNote by remember { mutableStateOf(order.dispatchNote) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Mark as ${nextStatus.label}", style = MaterialTheme.typography.headlineSmall)
                Text(order.medicineName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Add courier and tracking details so the buyer can follow their parcel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = courier,
                    onValueChange = { courier = it; localError = null },
                    label = { Text("Courier Partner *") },
                    placeholder = { Text("e.g. BlueDart, Delhivery, India Post") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tracking_courier_input")
                )
                OutlinedTextField(
                    value = trackingId,
                    onValueChange = { trackingId = it; localError = null },
                    label = { Text("AWB / Tracking ID *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tracking_id_input")
                )
                OutlinedTextField(
                    value = dispatchNote,
                    onValueChange = { dispatchNote = it },
                    label = { Text("Dispatch Note (Optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("tracking_note_input")
                )
                localError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (courier.trim().length < 2 || trackingId.trim().length < 3) {
                        localError = "Enter both courier partner and tracking ID."
                    } else {
                        onConfirm(courier.trim(), trackingId.trim(), dispatchNote.trim())
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("tracking_confirm_button")
            ) {
                Text("Update Order")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
