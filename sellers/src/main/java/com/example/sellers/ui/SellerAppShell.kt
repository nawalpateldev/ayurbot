package com.example.sellers.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Reviews
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Reviews
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.OrderStatus
import com.example.data.model.Seller
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.sellers.viewmodel.SellersViewModel
import com.example.ui.auth.signOutUser
import com.example.ui.components.OfflineBanner
import com.example.ui.components.UiState
import com.example.ui.components.rememberIsOnline
import com.example.ui.screens.CompleteProfileScreen
import com.example.ui.theme.ObsidianPrimary

private enum class SellerNavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CLINICS("clinics", "Clinics", Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    MEDICINES("medicines", "Medicines", Icons.Rounded.Medication, Icons.Outlined.Medication),
    ORDERS("orders", "Orders", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    REVIEWS("reviews", "Reviews", Icons.Rounded.Reviews, Icons.Outlined.Reviews),
    ACCOUNT("account", "Account", Icons.Rounded.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellerAppShell(viewModel: SellersViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val sellersState by viewModel.mySellers.collectAsStateWithLifecycle()
    val medicinesState by viewModel.myMedicines.collectAsStateWithLifecycle()
    val ordersState by viewModel.sellerOrders.collectAsStateWithLifecycle()
    val reviewsState by viewModel.sellerReviews.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val isOnline = rememberIsOnline()

    val pendingOrderCount = (ordersState as? UiState.Success)?.data
        ?.count { it.orderStatus == OrderStatus.PLACED.key || it.orderStatus == OrderStatus.CONFIRMED.key }
        ?: 0

    var currentDest by remember { mutableStateOf(SellerNavDest.CLINICS) }
    var selectedSellerId by remember { mutableStateOf<String?>(null) }
    var showRegisterDialog by remember { mutableStateOf(false) }
    var medDialogTarget by remember { mutableStateOf<Pair<Seller, Medicine?>?>(null) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    BackHandler(enabled = currentDest != SellerNavDest.CLINICS) {
        currentDest = SellerNavDest.CLINICS
    }

    if (profile != null && !profile.hasCompleteCustomerDetails()) {
        CompleteProfileScreen(
            profile = profile,
            role = UserRole.SELLER,
            isBusy = isBusy,
            title = "Complete Seller Details",
            subtitle = "Verify your business contact details before registering clinics or fulfilling orders.",
            serverError = feedback,
            onSubmit = viewModel::updateProfile,
            onSignOut = { signOutUser(credentialManager, scope) }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.statusBars,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Storefront,
                                        contentDescription = null,
                                        tint = ObsidianPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (currentDest) {
                                    SellerNavDest.CLINICS -> "Ayurbot Sellers"
                                    SellerNavDest.MEDICINES -> "Inventory"
                                    SellerNavDest.ORDERS -> "Fulfillment"
                                    SellerNavDest.REVIEWS -> "Seller Reviews"
                                    SellerNavDest.ACCOUNT -> "Seller Account"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        SellerNavDest.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = { SellerNavIcon(dest, selected, pendingOrderCount) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("seller_nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(Modifier.weight(0.2f))
                        SellerNavDest.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = { SellerNavIcon(dest, selected, pendingOrderCount) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("seller_rail_${dest.route}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                    ) {
                        OfflineBanner(
                            isOnline = isOnline,
                            message = "You're offline. Showing cached data — reconnect to sync orders and inventory."
                        )
                        when (currentDest) {
                            SellerNavDest.CLINICS -> SellerClinicsTab(
                                sellersState = sellersState,
                                selectedSellerId = selectedSellerId,
                                onSelectSeller = {
                                    selectedSellerId = it
                                    currentDest = SellerNavDest.MEDICINES
                                },
                                onRegisterClick = { showRegisterDialog = true },
                                onRetry = viewModel::retryAll
                            )

                            SellerNavDest.MEDICINES -> SellerMedicinesTab(
                                sellersState = sellersState,
                                medicinesState = medicinesState,
                                selectedSellerId = selectedSellerId,
                                isBusy = isBusy,
                                onSelectSeller = { selectedSellerId = it },
                                onRegisterSeller = { showRegisterDialog = true },
                                onAddMedicine = { seller -> medDialogTarget = seller to null },
                                onEditMedicine = { seller, med -> medDialogTarget = seller to med },
                                onDeleteMedicine = viewModel::deleteMedicine,
                                onRetry = viewModel::retryAll
                            )

                            SellerNavDest.ORDERS -> SellerOrdersTab(
                                ordersState = ordersState,
                                isBusy = isBusy,
                                onAdvanceStatus = viewModel::advanceOrderStatus,
                                onRetry = viewModel::retryAll
                            )

                            SellerNavDest.REVIEWS -> SellerReviewsTab(
                                sellersState = sellersState,
                                reviewsState = reviewsState,
                                onRetry = viewModel::retryAll
                            )

                            SellerNavDest.ACCOUNT -> SellerAccountTab(
                                profile = profile,
                                isBusy = isBusy,
                                onSaveProfile = viewModel::updateProfile,
                                onSignOut = { signOutUser(credentialManager, scope) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRegisterDialog) {
        RegisterSellerDialog(
            isBusy = isBusy,
            onDismiss = { showRegisterDialog = false },
            onSubmit = { name, type, specialty, region, license, bio, imageKey ->
                viewModel.registerSeller(name, type, specialty, region, license, bio, imageKey)
                showRegisterDialog = false
            }
        )
    }

    medDialogTarget?.let { (seller, existing) ->
        SaveMedicineDialog(
            seller = seller,
            existing = existing,
            isBusy = isBusy,
            onDismiss = { medDialogTarget = null },
            onSubmit = { name, brand, cat, dosha, desc, sym, dis, usage, ing, dosage, price, stock, unit, img ->
                viewModel.saveMedicine(
                    seller = seller,
                    existingMedicineId = existing?.id,
                    name = name,
                    brandName = brand,
                    category = cat,
                    doshaSuitability = dosha,
                    description = desc,
                    symptoms = sym,
                    diseases = dis,
                    usageInstructions = usage,
                    ingredients = ing,
                    dosage = dosage,
                    priceInr = price,
                    stockQty = stock,
                    unitLabel = unit,
                    imageKey = img
                )
                medDialogTarget = null
            }
        )
    }
}

@Composable
private fun SellerNavIcon(dest: SellerNavDest, selected: Boolean, pendingOrderCount: Int) {
    if (dest == SellerNavDest.ORDERS && pendingOrderCount > 0) {
        BadgedBox(badge = { Badge { Text(pendingOrderCount.toString()) } }) {
            Icon(
                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                contentDescription = dest.label
            )
        }
    } else {
        Icon(
            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
            contentDescription = dest.label
        )
    }
}

@Composable
private fun SellerAccountTab(
    profile: UserProfile?,
    isBusy: Boolean,
    onSaveProfile: (
        firstName: String,
        lastName: String,
        phone: String,
        address: String,
        city: String,
        state: String,
        country: String,
        pincode: String,
        dosha: DoshaType,
        role: UserRole
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var firstName by remember(profile?.userId, profile?.firstName) { mutableStateOf(profile?.firstName.orEmpty()) }
    var lastName by remember(profile?.userId, profile?.lastName) { mutableStateOf(profile?.lastName.orEmpty()) }
    var phone by remember(profile?.userId, profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var address by remember(profile?.userId, profile?.address) { mutableStateOf(profile?.address.orEmpty()) }
    var city by remember(profile?.userId, profile?.city) { mutableStateOf(profile?.city.orEmpty()) }
    var stateName by remember(profile?.userId, profile?.state) { mutableStateOf(profile?.state.orEmpty()) }
    var country by remember(profile?.userId, profile?.country) { mutableStateOf(profile?.country?.ifBlank { "India" } ?: "India") }
    var pincode by remember(profile?.userId, profile?.pincode) { mutableStateOf(profile?.pincode.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(profile?.displayName.orEmpty().ifBlank { "Ayurbot Seller" }, style = MaterialTheme.typography.titleLarge)
                Text(
                    profile?.email.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Business Contact Details", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("First Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("Last Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Business / Dispatch Address") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pincode,
                        onValueChange = { pincode = it },
                        label = { Text("Pincode") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stateName,
                        onValueChange = { stateName = it },
                        label = { Text("State") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("Country") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        onSaveProfile(
                            firstName,
                            lastName,
                            phone,
                            address,
                            city,
                            stateName,
                            country,
                            pincode,
                            DoshaType.fromKey(profile?.doshaProfile),
                            UserRole.SELLER
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("seller_save_profile_button")
                ) {
                    Text(if (isBusy) "Saving..." else "Save Account Details")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Icon(
                    Icons.Rounded.AdminPanelSettings,
                    contentDescription = "Web-only admin notice",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Admin moderation, approvals, and payment gateway configuration are web-only on admin.ayurbot.in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("seller_sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign Out")
        }
        Spacer(Modifier.height(24.dp))
    }
}
