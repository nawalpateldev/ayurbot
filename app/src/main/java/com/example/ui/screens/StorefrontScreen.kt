package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.Review
import com.example.data.model.Vendor
import com.example.data.model.VendorType
import com.example.data.model.ratingFor
import com.example.ui.components.AyurImage
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.RatingPill
import com.example.ui.components.ReviewCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UiState
import com.example.ui.components.WriteReviewDialog
import com.example.ui.components.formatInr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorefrontScreen(
    medicinesState: UiState<List<Medicine>>,
    vendorsState: UiState<List<Vendor>>,
    medicineReviewsState: UiState<List<Review>>,
    vendorReviewsState: UiState<List<Review>>,
    searchQuery: String,
    selectedCategory: String,
    selectedDosha: String,
    isAdminSession: Boolean,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onDoshaChange: (String) -> Unit,
    onAddToCart: (Medicine) -> Unit,
    onSubmitReview: (targetType: String, targetId: String, targetName: String, rating: Int, comment: String) -> Unit,
    onSeedCatalog: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val medReviews = (medicineReviewsState as? UiState.Success)?.data.orEmpty()
    val vendReviews = (vendorReviewsState as? UiState.Success)?.data.orEmpty()

    var selectedMedicine by remember { mutableStateOf<Medicine?>(null) }
    var selectedVendor by remember { mutableStateOf<Vendor?>(null) }
    var reviewTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) } // type, id, name

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                AyurImage(
                    imageKey = "hero",
                    contentDescription = "Ayurbot classical formulations",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xDE0F221A), Color(0x550F221A), Color.Transparent)
                            )
                        )
                )
                Column(
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    StatusPill(
                        label = "Admin-Verified Apothecary",
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color.White
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Pure Botanical\nRemedies",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color(0xFFFFFCF6)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Direct from regional Vaidhyas & GMP organizations",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE9E2D4),
                        modifier = Modifier.fillMaxWidth(0.76f)
                    )
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search Ashwagandha, Churna, Vaidhya...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("store_search_input")
            )
        }

        // Category Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == "all",
                        onClick = { onCategoryChange("all") },
                        label = { Text("All Herbs") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
                items(MedicineCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.key,
                        onClick = { onCategoryChange(cat.key) },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        // Dosha Quick Filter
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedDosha == "all",
                        onClick = { onDoshaChange("all") },
                        label = { Text("All Doshas") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
                items(listOf(DoshaType.VATA, DoshaType.PITTA, DoshaType.KAPHA, DoshaType.TRIDOSHA)) { dosha ->
                    FilterChip(
                        selected = selectedDosha == dosha.key,
                        onClick = { onDoshaChange(dosha.key) },
                        label = { Text(dosha.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }
        }

        // Verified Regional Vaidhyas & Organizations
        item {
            SectionHeader(
                title = "Verified Vaidhyas & Makers",
                subtitle = "Only admin-approved practitioners appear here"
            )
            Spacer(Modifier.height(10.dp))
            when (vendorsState) {
                is UiState.Loading -> LoadingPanel()
                is UiState.Error -> Text(
                    text = vendorsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                is UiState.Success -> {
                    if (vendorsState.data.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No approved Vaidhyas listed yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(vendorsState.data, key = { it.id }) { vendor ->
                                val summary = remember(vendReviews, vendor.id) {
                                    vendReviews.ratingFor("vendor", vendor.id)
                                }
                                VendorHighlightCard(
                                    vendor = vendor,
                                    ratingSummary = summary,
                                    onClick = { selectedVendor = vendor }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Approved Medicines Catalog
        item {
            SectionHeader(
                title = "Approved Formulations",
                subtitle = "Pending vendor medicines stay hidden until moderated"
            )
        }

        when (medicinesState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.LocalFlorist,
                    title = "Couldn't load medicines",
                    subtitle = medicinesState.message
                )
            }
            is UiState.Success -> {
                val filtered = medicinesState.data.filter { med ->
                    val matchesSearch = searchQuery.isBlank() ||
                        med.name.contains(searchQuery, ignoreCase = true) ||
                        med.vendorName.contains(searchQuery, ignoreCase = true) ||
                        med.description.contains(searchQuery, ignoreCase = true)
                    val matchesCat = selectedCategory == "all" || med.category == selectedCategory
                    val matchesDosha = selectedDosha == "all" || med.doshaSuitability == selectedDosha
                    matchesSearch && matchesCat && matchesDosha
                }

                if (medicinesState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.LocalFlorist,
                            title = "Marketplace awaiting stock",
                            subtitle = if (isAdminSession) {
                                "Load starter Vaidhyas, approved & pending medicines, and configurable payment gateways into Firestore."
                            } else {
                                "Approved medicines from verified Vaidhyas will appear here once moderated by an admin."
                            },
                            actionLabel = if (isAdminSession) "Load Starter Catalog" else null,
                            onAction = if (isAdminSession) onSeedCatalog else null
                        )
                    }
                } else if (filtered.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Search,
                            title = "No matching formulations",
                            subtitle = "Try clearing your search or selecting All Herbs / All Doshas.",
                            actionLabel = "Reset Filters",
                            onAction = {
                                onSearchChange("")
                                onCategoryChange("all")
                                onDoshaChange("all")
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { medicine ->
                        val medRating = remember(medReviews, medicine.id) {
                            medReviews.ratingFor("medicine", medicine.id)
                        }
                        MedicineCatalogCard(
                            medicine = medicine,
                            ratingSummary = medRating,
                            onClick = { selectedMedicine = medicine },
                            onAddToCart = { onAddToCart(medicine) }
                        )
                    }
                }
            }
        }

        if (isAdminSession) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Admin Moderation Queue",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "Approve pending vendors, medicines & configure gateways.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = onOpenAdmin, modifier = Modifier.testTag("open_admin_shortcut")) {
                            Text("Open")
                        }
                    }
                }
            }
        }
    }

    // Medicine Detail Bottom Sheet with Dual Reviews (Medicine AND Vaidhya!)
    selectedMedicine?.let { med ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var detailTab by remember(med.id) { mutableIntStateOf(0) }
        val thisMedReviews = medReviews.filter { it.targetId == med.id }
        val thisVendorReviews = vendReviews.filter { it.targetId == med.vendorId }

        ModalBottomSheet(
            onDismissRequest = { selectedMedicine = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AyurImage(
                    imageKey = med.imageKey,
                    contentDescription = med.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(18.dp))
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(med.name, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Verified,
                                contentDescription = "Approved vendor",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${med.vendorName} • ${VendorType.fromKey(med.vendorType).label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = formatInr(med.priceInr),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        MedicineCategory.fromKey(med.category).label,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.primary
                    )
                    StatusPill(
                        "${DoshaType.fromKey(med.doshaSuitability).label} Balance",
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    StatusPill(
                        med.unitLabel,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(med.description, style = MaterialTheme.typography.bodyLarge)
                if (med.ingredients.isNotBlank()) {
                    Text(
                        "Ingredients: ${med.ingredients}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (med.dosage.isNotBlank()) {
                    Text(
                        "Suggested Use: ${med.dosage}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        onAddToCart(med)
                        selectedMedicine = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("detail_add_to_cart_button")
                ) {
                    Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add to Cart • ${formatInr(med.priceInr)}")
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))

                // Dual Reviews Tab: Medicine Reviews vs Vaidhya/Org Reviews
                TabRow(selectedTabIndex = detailTab) {
                    Tab(
                        selected = detailTab == 0,
                        onClick = { detailTab = 0 },
                        text = { Text("Medicine (${thisMedReviews.size})") }
                    )
                    Tab(
                        selected = detailTab == 1,
                        onClick = { detailTab = 1 },
                        text = { Text("Vaidhya (${thisVendorReviews.size})") }
                    )
                }

                if (detailTab == 0) {
                    OutlinedButton(
                        onClick = { reviewTarget = Triple("medicine", med.id, med.name) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rate_medicine_button")
                    ) {
                        Icon(Icons.Rounded.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rate this Medicine")
                    }
                    if (thisMedReviews.isEmpty()) {
                        Text(
                            "No medicine reviews yet. Share the first review!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        thisMedReviews.forEach { ReviewCard(it) }
                    }
                } else {
                    OutlinedButton(
                        onClick = { reviewTarget = Triple("vendor", med.vendorId, med.vendorName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rate_vendor_button")
                    ) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rate ${med.vendorName}")
                    }
                    if (thisVendorReviews.isEmpty()) {
                        Text(
                            "No Vaidhya reviews yet. Share your experience with this provider!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        thisVendorReviews.forEach { ReviewCard(it) }
                    }
                }
            }
        }
    }

    // Vendor Detail Bottom Sheet
    selectedVendor?.let { vendor ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val vReviews = vendReviews.filter { it.targetId == vendor.id }
        ModalBottomSheet(
            onDismissRequest = { selectedVendor = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AyurImage(
                    imageKey = vendor.imageKey,
                    contentDescription = vendor.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                )
                Text(vendor.name, style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        VendorType.fromKey(vendor.vendorType).label,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.primary
                    )
                    Text(vendor.region, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "License: ${vendor.licenseNumber} • Specialty: ${vendor.specialty}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (vendor.bio.isNotBlank()) {
                    Text(vendor.bio, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = { reviewTarget = Triple("vendor", vendor.id, vendor.name) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Write a Vaidhya Review")
                }
                if (vReviews.isEmpty()) {
                    Text(
                        "No reviews for this vendor yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    vReviews.forEach { ReviewCard(it) }
                }
            }
        }
    }

    reviewTarget?.let { (type, id, name) ->
        WriteReviewDialog(
            title = if (type == "medicine") "Rate Medicine" else "Rate Vaidhya / Organization",
            targetSubtitle = name,
            onDismiss = { reviewTarget = null },
            onSubmit = { rating, comment ->
                onSubmitReview(type, id, name, rating, comment)
                reviewTarget = null
            }
        )
    }
}

@Composable
private fun VendorHighlightCard(
    vendor: Vendor,
    ratingSummary: com.example.data.model.RatingSummary,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick)
            .testTag("vendor_card_${vendor.id}")
    ) {
        Column {
            AyurImage(
                imageKey = vendor.imageKey,
                contentDescription = vendor.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            )
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = vendor.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.Verified,
                        contentDescription = "Approved",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "${VendorType.fromKey(vendor.vendorType).label} • ${vendor.region}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                RatingPill(ratingSummary)
            }
        }
    }
}

@Composable
private fun MedicineCatalogCard(
    medicine: Medicine,
    ratingSummary: com.example.data.model.RatingSummary,
    onClick: () -> Unit,
    onAddToCart: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("medicine_card_${medicine.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AyurImage(
                imageKey = medicine.imageKey,
                contentDescription = medicine.name,
                modifier = Modifier
                    .size(94.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        MedicineCategory.fromKey(medicine.category).label,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    RatingPill(ratingSummary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = medicine.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = medicine.vendorName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = formatInr(medicine.priceInr),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = medicine.unitLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = onAddToCart)
                            .testTag("add_cart_${medicine.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.AddShoppingCart,
                                contentDescription = "Add ${medicine.name} to cart",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
