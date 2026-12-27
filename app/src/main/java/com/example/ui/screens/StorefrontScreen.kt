package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.RatingSummary
import com.example.data.model.REVIEW_TARGET_MEDICINE
import com.example.data.model.REVIEW_TARGET_SELLER
import com.example.data.model.Review
import com.example.data.model.Seller
import com.example.data.model.SellerType
import com.example.data.model.ratingFor
import com.example.data.search.MedicineSearchEngine
import com.example.ui.components.AyurImage
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.RatingPill
import com.example.ui.components.ReviewCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.DmraBadge
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.UiState
import com.example.ui.components.WriteReviewDialog
import com.example.ui.components.formatInr
import com.example.ui.theme.ChampagneIvory
import com.example.ui.theme.OverlaySubtext
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.ScrimMedium
import com.example.ui.theme.ScrimPill
import com.example.ui.theme.SuccessJade
import java.util.Locale

private enum class StoreSortMode(val label: String) {
    FEATURED("Popular"),
    PRICE_LOW("Price ↑"),
    PRICE_HIGH("Price ↓"),
    TOP_RATED("Top Rated")
}

private fun categoryIcon(key: String): ImageVector = when (key) {
    "churna" -> Icons.Rounded.Spa
    "rasayana" -> Icons.Rounded.Eco
    "taila" -> Icons.Rounded.WaterDrop
    "kwatha" -> Icons.Rounded.Science
    "vati" -> Icons.Rounded.Medication
    "asava" -> Icons.Rounded.LocalFlorist
    else -> Icons.Rounded.LocalFlorist
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorefrontScreen(
    medicinesState: UiState<List<Medicine>>,
    sellersState: UiState<List<Seller>>,
    medicineReviewsState: UiState<List<Review>>,
    sellerReviewsState: UiState<List<Review>>,
    deliveryCity: String,
    searchQuery: String,
    selectedCategory: String,
    selectedDosha: String,
    wishlistIds: Set<String> = emptySet(),
    recentlyViewedIds: List<String> = emptyList(),
    isSampleCatalog: Boolean = false,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onDoshaChange: (String) -> Unit,
    onToggleWishlist: (String) -> Unit = {},
    onMedicineViewed: (String) -> Unit = {},
    onRetry: () -> Unit = {},
    onAddToCart: (Medicine) -> Unit,
    onBuyNow: (Medicine) -> Unit,
    onSubmitReview: (
        targetType: String,
        targetId: String,
        targetName: String,
        rating: Int,
        comment: String,
        photoUrls: List<String>
    ) -> Unit
) {
    val medReviews = (medicineReviewsState as? UiState.Success)?.data.orEmpty()
    val sellerReviews = (sellerReviewsState as? UiState.Success)?.data.orEmpty()
    val sellersList = (sellersState as? UiState.Success)?.data.orEmpty()
    val isSearching = searchQuery.isNotBlank()

    var sortMode by remember { mutableStateOf(StoreSortMode.FEATURED) }
    var savedOnly by remember { mutableStateOf(false) }
    var selectedMedicine by remember { mutableStateOf<Medicine?>(null) }
    var selectedSeller by remember { mutableStateOf<Seller?>(null) }
    var reviewTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    val medicinesSuccessData = (medicinesState as? UiState.Success)?.data.orEmpty()
    val recentlyViewedMedicines = remember(recentlyViewedIds, medicinesSuccessData) {
        recentlyViewedIds.mapNotNull { id -> medicinesSuccessData.firstOrNull { it.id == id } }
    }
    val sortedMatches = remember(
        medicinesSuccessData,
        sellersList,
        selectedCategory,
        selectedDosha,
        savedOnly,
        wishlistIds,
        searchQuery,
        sortMode,
        medReviews
    ) {
        val categoryAndDoshaFiltered = medicinesSuccessData.filter { med ->
            val matchesCat = selectedCategory == "all" || med.category == selectedCategory
            val matchesDosha = selectedDosha == "all" || med.doshaSuitability == selectedDosha
            val matchesSaved = !savedOnly || med.id in wishlistIds
            matchesCat && matchesDosha && matchesSaved
        }
        val ranked = MedicineSearchEngine.searchAndRank(categoryAndDoshaFiltered, sellersList, searchQuery)
        when (sortMode) {
            StoreSortMode.FEATURED -> ranked
            StoreSortMode.PRICE_LOW -> ranked.sortedBy { it.medicine.priceInr }
            StoreSortMode.PRICE_HIGH -> ranked.sortedByDescending { it.medicine.priceInr }
            StoreSortMode.TOP_RATED -> ranked.sortedByDescending {
                medReviews.ratingFor(REVIEW_TARGET_MEDICINE, it.medicine.id).average
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Delivery Location Bar (Flipkart-style)
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (deliveryCity.isNotBlank()) "Delivering to $deliveryCity" else "Pan-India Ayurvedic Delivery",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isSampleCatalog) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = if (isSampleCatalog) "PREVIEW CATALOG" else "AYURBOT ASSURED",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneIvory,
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                .testTag(if (isSampleCatalog) "preview_catalog_pill" else "assured_pill")
                        )
                    }
                }
            }
        }

        // Prominent Full-Width Marketplace Search Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search medicine, brand, seller, symptom, disease...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("store_search_input")
                )

                // Quick Symptom / Disease / Use Chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(MedicineSearchEngine.QUICK_SEARCH_SUGGESTIONS) { suggestion ->
                        val active = searchQuery.equals(suggestion, ignoreCase = true)
                        FilterChip(
                            selected = active,
                            onClick = { onSearchChange(if (active) "" else suggestion) },
                            label = { Text(suggestion, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("quick_search_${suggestion.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }
        }

        // Flipkart-style Circular Category Icon Strip
        item {
            val catTiles = listOf("all" to "All") + MedicineCategory.entries.map { it.key to it.label }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(catTiles) { (key, label) ->
                    val selected = selectedCategory == key
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clickable { onCategoryChange(key) }
                            .testTag("category_tile_$key")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = categoryIcon(key),
                                    contentDescription = label,
                                    tint = if (selected) ChampagneIvory else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Horizontal Promo Carousel Banners (hide while actively searching so relevant results stay above the fold)
        if (!isSearching) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PromoBannerCard(
                            badge = "VERIFIED MAKERS",
                            title = "Regional Kerala\nVaidhya Remedies",
                            subtitle = "Admin-moderated • Lab-certified",
                            imageKey = "hero"
                        )
                    }
                    item {
                        PromoBannerCard(
                            badge = "SMALL BATCH",
                            title = "Himalayan Pure\nChurnas & Oils",
                            subtitle = "Direct from grower co-ops",
                            imageKey = "churna"
                        )
                    }
                    item {
                        PromoBannerCard(
                            badge = "LIVE TRACKING",
                            title = "Track Every Herb\nDoor to Door",
                            subtitle = "Placed to Delivered in real time",
                            imageKey = "tonic"
                        )
                    }
                }
            }
        }

        // Sort, Saved Wishlist & Dosha Filter Ribbon
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = savedOnly,
                            onClick = { savedOnly = !savedOnly },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (savedOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (wishlistIds.isNotEmpty()) "Saved (${wishlistIds.size})" else "Saved",
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("filter_saved_wishlist")
                        )
                    }
                    items(StoreSortMode.entries) { mode ->
                        FilterChip(
                            selected = sortMode == mode,
                            onClick = { sortMode = mode },
                            label = { Text(mode.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                    items(listOf(DoshaType.VATA, DoshaType.PITTA, DoshaType.KAPHA, DoshaType.TRIDOSHA)) { dosha ->
                        val active = selectedDosha == dosha.key
                        FilterChip(
                            selected = active,
                            onClick = { onDoshaChange(if (active) "all" else dosha.key) },
                            label = { Text(dosha.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }
        }

        // Recently Viewed Strip
        if (recentlyViewedMedicines.isNotEmpty() && !isSearching) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Recently Viewed",
                        subtitle = "Pick up where you left off",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("recently_viewed_strip")
                    ) {
                        items(recentlyViewedMedicines, key = { "recent_${it.id}" }) { med ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable {
                                        onMedicineViewed(med.id)
                                        selectedMedicine = med
                                    }
                            ) {
                                Column(Modifier.padding(6.dp)) {
                                    AyurImage(
                                        imageKey = med.imageKey,
                                        contentDescription = med.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(72.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = med.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatInr(med.priceInr),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section Header for 2-Column Ecommerce Grid
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                SectionHeader(
                    title = "Shop Ayurvedic Medicines",
                    subtitle = "Approved formulations ready to dispatch"
                )
            }
        }

        // 2-Column Flipkart-Style Product Grid (strictly relevant results when searching)
        when (medicinesState) {
            is UiState.Loading -> item { LoadingPanel() }
            is UiState.Error -> item {
                EmptyStatePanel(
                    icon = Icons.Rounded.LocalFlorist,
                    title = "Couldn't load medicines",
                    subtitle = medicinesState.message,
                    actionLabel = "Retry",
                    onAction = onRetry
                )
            }
            is UiState.Success -> {
                val sorted = sortedMatches

                if (isSearching && sorted.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("search_results_banner")
                        ) {
                            Text(
                                text = "Showing ${sorted.size} relevant medicine(s) matching \"${searchQuery.trim()}\" in name, brand, seller, description, symptoms, disease, or uses.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                if (medicinesState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.LocalFlorist,
                            title = "Marketplace awaiting stock",
                            subtitle = "Approved medicines from verified Sellers will appear here once moderated on the Admin Web Dashboard."
                        )
                    }
                } else if (sorted.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Search,
                            title = "No matching medicines",
                            subtitle = if (isSearching) {
                                "No approved medicine mentions \"${searchQuery.trim()}\" in its name, brand, seller, symptoms, disease, description, or uses."
                            } else {
                                "Try selecting All categories or clearing filters."
                            },
                            actionLabel = "Reset Filters",
                            onAction = {
                                onSearchChange("")
                                onCategoryChange("all")
                                onDoshaChange("all")
                                savedOnly = false
                            }
                        )
                    }
                } else {
                    val rows = sorted.chunked(2)
                    items(rows) { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            pair.forEach { result ->
                                val med = result.medicine
                                val summary = remember(medReviews, med.id) {
                                    medReviews.ratingFor(REVIEW_TARGET_MEDICINE, med.id)
                                }
                                EcommerceProductTile(
                                    medicine = med,
                                    ratingSummary = summary,
                                    isWishlisted = med.id in wishlistIds,
                                    matchedFields = result.matchedFields,
                                    onClick = {
                                        onMedicineViewed(med.id)
                                        selectedMedicine = med
                                    },
                                    onToggleWishlist = { onToggleWishlist(med.id) },
                                    onAddToCart = { onAddToCart(med) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Verified Sellers & Organizations Horizontal Strip
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Top Verified Sellers",
                subtitle = "Rated independently for authenticity & dispatch",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
            when (sellersState) {
                is UiState.Loading -> LoadingPanel()
                is UiState.Error -> Text(
                    text = sellersState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                is UiState.Success -> {
                    if (sellersState.data.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Text(
                                "No approved Sellers listed yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(sellersState.data, key = { it.id }) { seller ->
                                val summary = remember(sellerReviews, seller.id) {
                                    sellerReviews.ratingFor(REVIEW_TARGET_SELLER, seller.id)
                                }
                                SellerHighlightCard(
                                    seller = seller,
                                    ratingSummary = summary,
                                    onClick = { selectedSeller = seller }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Medicine Detail Bottom Sheet with Dual Reviews (Medicine AND Seller) + Buy Now / Add to Cart
    selectedMedicine?.let { med ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var detailTab by remember(med.id) { mutableIntStateOf(0) }
        var withPhotosOnly by remember(med.id) { mutableStateOf(false) }
        val thisMedReviews = medReviews.filter { it.targetId == med.id && (!withPhotosOnly || it.hasPhotos()) }
        val thisSellerReviews = sellerReviews.filter { it.targetId == med.sellerId && (!withPhotosOnly || it.hasPhotos()) }
        val totalMedReviewsCount = medReviews.count { it.targetId == med.id }
        val totalSellerReviewsCount = sellerReviews.count { it.targetId == med.sellerId }
        val isWishlisted = med.id in wishlistIds
        val outOfStock = med.isOutOfStock()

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
                                contentDescription = "Approved seller",
                                tint = SuccessJade,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${med.sellerName} • ${SellerType.fromKey(med.sellerType).label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatInr(med.priceInr),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = { onToggleWishlist(med.id) },
                            modifier = Modifier.testTag("detail_wishlist_toggle")
                        ) {
                            Icon(
                                imageVector = if (isWishlisted) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isWishlisted) "Remove from wishlist" else "Save to wishlist",
                                tint = if (isWishlisted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StockStatusBadge(stockQty = med.stockQty)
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

                DmraBadge(
                    dmraStatus = med.dmraStatus,
                    showTraditionalUse = true
                )

                if (med.brandName.isNotBlank()) {
                    Text(
                        "Brand: ${med.brandName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(med.description, style = MaterialTheme.typography.bodyLarge)
                if (med.symptoms.isNotBlank()) {
                    Text(
                        "Symptoms & Relief: ${med.symptoms}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (med.diseases.isNotBlank()) {
                    Text(
                        "Conditions / Diseases: ${med.diseases}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (med.usageInstructions.isNotBlank()) {
                    Text(
                        "Uses: ${med.usageInstructions}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (med.ingredients.isNotBlank()) {
                    Text(
                        "Ingredients: ${med.ingredients}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (med.dosage.isNotBlank()) {
                    Text(
                        "Suggested Dosage: ${med.dosage}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Dual Flipkart-style CTA Row: Add to Cart + Buy Now
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            onAddToCart(med)
                            selectedMedicine = null
                        },
                        enabled = !outOfStock,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("detail_add_to_cart_button")
                    ) {
                        Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (outOfStock) "Out of Stock" else "Add to Cart")
                    }
                    Button(
                        onClick = {
                            onBuyNow(med)
                            selectedMedicine = null
                        },
                        enabled = !outOfStock,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("detail_buy_now_button")
                    ) {
                        Text(if (outOfStock) "Unavailable" else "Buy Now")
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))

                SecondaryTabRow(selectedTabIndex = detailTab) {
                    Tab(
                        selected = detailTab == 0,
                        onClick = { detailTab = 0 },
                        text = { Text("Medicine ($totalMedReviewsCount)") }
                    )
                    Tab(
                        selected = detailTab == 1,
                        onClick = { detailTab = 1 },
                        text = { Text("Seller ($totalSellerReviewsCount)") }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = withPhotosOnly,
                        onClick = { withPhotosOnly = !withPhotosOnly },
                        leadingIcon = {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("With Photos") },
                        modifier = Modifier.testTag("filter_reviews_with_photos")
                    )
                }

                if (detailTab == 0) {
                    OutlinedButton(
                        onClick = { reviewTarget = Triple(REVIEW_TARGET_MEDICINE, med.id, med.name) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rate_medicine_button")
                    ) {
                        Icon(Icons.Rounded.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rate this Medicine (Photos Optional)")
                    }
                    if (thisMedReviews.isEmpty()) {
                        Text(
                            if (withPhotosOnly) "No photo reviews for this medicine yet." else "No medicine reviews yet. Share the first review!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        thisMedReviews.forEach { ReviewCard(it) }
                    }
                } else {
                    OutlinedButton(
                        onClick = { reviewTarget = Triple(REVIEW_TARGET_SELLER, med.sellerId, med.sellerName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rate_seller_button")
                    ) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rate ${med.sellerName}")
                    }
                    if (thisSellerReviews.isEmpty()) {
                        Text(
                            if (withPhotosOnly) "No photo reviews for this Seller yet." else "No Seller reviews yet. Share your experience with this provider!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        thisSellerReviews.forEach { ReviewCard(it) }
                    }
                }
            }
        }
    }

    // Seller Detail Bottom Sheet
    selectedSeller?.let { seller ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sReviews = sellerReviews.filter { it.targetId == seller.id }
        ModalBottomSheet(
            onDismissRequest = { selectedSeller = null },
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
                    imageKey = seller.imageKey,
                    contentDescription = seller.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                )
                Text(seller.name, style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        SellerType.fromKey(seller.sellerType).label,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.primary
                    )
                    Text(seller.region, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "License: ${seller.licenseNumber} • Specialty: ${seller.specialty}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                if (seller.bio.isNotBlank()) {
                    Text(seller.bio, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = { reviewTarget = Triple(REVIEW_TARGET_SELLER, seller.id, seller.name) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rate Seller")
                }
                if (sReviews.isEmpty()) {
                    Text(
                        "No reviews for this seller yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    sReviews.forEach { ReviewCard(it) }
                }
            }
        }
    }

    reviewTarget?.let { (type, id, name) ->
        WriteReviewDialog(
            title = if (type == REVIEW_TARGET_MEDICINE) "Rate Medicine" else "Rate Seller",
            targetSubtitle = name,
            onDismiss = { reviewTarget = null },
            onSubmit = { rating, comment, photoUrls ->
                onSubmitReview(type, id, name, rating, comment, photoUrls)
                reviewTarget = null
            }
        )
    }
}

@Composable
private fun PromoBannerCard(
    badge: String,
    title: String,
    subtitle: String,
    imageKey: String
) {
    Box(
        modifier = Modifier
            .width(300.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(18.dp))
    ) {
        AyurImage(
            imageKey = imageKey,
            contentDescription = title,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(ScrimDark, ScrimMedium, Color.Transparent)
                    )
                )
        )
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.secondary
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = OverlaySubtext
            )
        }
    }
}

@Composable
private fun EcommerceProductTile(
    medicine: Medicine,
    ratingSummary: RatingSummary,
    isWishlisted: Boolean,
    matchedFields: List<String> = emptyList(),
    onClick: () -> Unit,
    onToggleWishlist: () -> Unit,
    onAddToCart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val outOfStock = medicine.isOutOfStock()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("medicine_card_${medicine.id}")
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                AyurImage(
                    imageKey = medicine.imageKey,
                    contentDescription = medicine.name,
                    modifier = Modifier.fillMaxSize()
                )
                // Wishlist heart button with full 48.dp touch target
                IconButton(
                    onClick = onToggleWishlist,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("wishlist_btn_${medicine.id}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.88f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isWishlisted) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isWishlisted) "Remove ${medicine.name} from wishlist" else "Save ${medicine.name} to wishlist",
                                tint = if (isWishlisted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                // Rating Pill overlaid cleanly bottom-left
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (ratingSummary.count > 0) SuccessJade else ScrimPill,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (ratingSummary.count > 0) {
                                String.format(Locale.US, "%.1f", ratingSummary.average)
                            } else "New",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        if (ratingSummary.count > 0) {
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = medicine.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Text(
                text = if (medicine.brandName.isNotBlank()) "${medicine.brandName} • ${medicine.sellerName}" else medicine.sellerName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            StockStatusBadge(stockQty = medicine.stockQty)
            if (matchedFields.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "Matched: ${matchedFields.take(2).joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatInr(medicine.priceInr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    Icons.Rounded.Verified,
                    contentDescription = "Assured",
                    tint = SuccessJade,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = "${medicine.unitLabel} • ${DoshaType.fromKey(medicine.doshaSuitability).label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onAddToCart,
                enabled = !outOfStock,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_cart_${medicine.id}")
            ) {
                Icon(
                    Icons.Rounded.AddShoppingCart,
                    contentDescription = if (outOfStock) "Out of stock" else "Add ${medicine.name} to cart",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (outOfStock) "Out of Stock" else "Add", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SellerHighlightCard(
    seller: Seller,
    ratingSummary: RatingSummary,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick)
            .testTag("seller_card_${seller.id}")
    ) {
        Column {
            AyurImage(
                imageKey = seller.imageKey,
                contentDescription = seller.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(98.dp)
            )
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = seller.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.Verified,
                        contentDescription = "Approved",
                        tint = SuccessJade,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = "${SellerType.fromKey(seller.sellerType).label} • ${seller.region}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                RatingPill(ratingSummary)
            }
        }
    }
}
