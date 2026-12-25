package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserRole
import com.example.ui.auth.signOutUser
import com.example.ui.components.OfflineBanner
import com.example.ui.components.UiState
import com.example.ui.components.rememberIsOnline
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.CompleteProfileScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StorefrontScreen
import com.example.ui.screens.VendorPortalScreen
import com.example.ui.theme.ChampagneIvory
import com.example.ui.viewmodel.AyurbotViewModel
import com.example.ui.viewmodel.MobileAppMode

private enum class AppNavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    // Customer App Tabs
    SHOP("shop", "Shop", Icons.Rounded.LocalFlorist, Icons.Outlined.LocalFlorist),
    CART("cart", "Cart", Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
    CUSTOMER_ORDERS("orders", "Orders", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    // Vendor App Tabs
    VENDOR_CLINIC("v_clinic", "Clinic", Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    VENDOR_MEDS("v_meds", "Meds", Icons.Rounded.Medication, Icons.Outlined.Medication),
    VENDOR_ORDERS("v_orders", "Orders", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    VENDOR_REVIEWS("v_reviews", "Reviews", Icons.Rounded.RateReview, Icons.Outlined.RateReview),
    // Shared Account Tab
    PROFILE("profile", "Account", Icons.Rounded.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyurbotAppShell(viewModel: AyurbotViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val appMode by viewModel.appMode.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val approvedVendors by viewModel.approvedVendors.collectAsStateWithLifecycle()
    val approvedMedicines by viewModel.approvedMedicines.collectAsStateWithLifecycle()
    val enabledGateways by viewModel.enabledGateways.collectAsStateWithLifecycle()
    val medicineReviews by viewModel.medicineReviews.collectAsStateWithLifecycle()
    val vendorReviews by viewModel.vendorReviews.collectAsStateWithLifecycle()
    val cartState by viewModel.cartItems.collectAsStateWithLifecycle()
    val customerOrders by viewModel.customerOrders.collectAsStateWithLifecycle()
    val myVendors by viewModel.myVendors.collectAsStateWithLifecycle()
    val myMedicines by viewModel.myMedicines.collectAsStateWithLifecycle()
    val vendorOrders by viewModel.vendorOrders.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedDosha by viewModel.selectedDosha.collectAsStateWithLifecycle()
    val wishlistIds by viewModel.wishlistIds.collectAsStateWithLifecycle()
    val recentlyViewedIds by viewModel.recentlyViewedIds.collectAsStateWithLifecycle()
    val isSampleCatalog by viewModel.isSampleCatalog.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val isOnline = rememberIsOnline()

    val cartBadgeCount = (cartState as? UiState.Success)?.data?.sumOf { it.quantity.toInt() } ?: 0
    val vendorOrderBadgeCount = (vendorOrders as? UiState.Success)?.data?.count {
        it.orderStatus == "placed" || it.orderStatus == "confirmed"
    } ?: 0

    // Completely separate navigation shells for Customer App vs Vendor App — NO Admin mobile app!
    val destinations = remember(appMode) {
        if (appMode == MobileAppMode.CUSTOMER) {
            listOf(AppNavDest.SHOP, AppNavDest.CART, AppNavDest.CUSTOMER_ORDERS, AppNavDest.PROFILE)
        } else {
            listOf(
                AppNavDest.VENDOR_CLINIC,
                AppNavDest.VENDOR_MEDS,
                AppNavDest.VENDOR_ORDERS,
                AppNavDest.VENDOR_REVIEWS,
                AppNavDest.PROFILE
            )
        }
    }

    var currentDest by remember(appMode) {
        mutableStateOf(
            if (appMode == MobileAppMode.CUSTOMER) AppNavDest.SHOP else AppNavDest.VENDOR_CLINIC
        )
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val homeDest = destinations.first()
    BackHandler(enabled = currentDest != homeDest) {
        currentDest = homeDest
    }

    // Enforce required customer signup details (name, mobile no, full address) before customer app usage
    if (appMode == MobileAppMode.CUSTOMER && profile != null && !profile.hasCompleteCustomerDetails()) {
        CompleteProfileScreen(
            profile = profile,
            role = UserRole.CUSTOMER,
            isBusy = isBusy,
            serverError = feedback,
            onSubmit = viewModel::updateProfile,
            onSignOut = {
                signOutUser(credentialManager, scope)
            }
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
                                color = if (appMode == MobileAppMode.VENDOR) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (appMode == MobileAppMode.VENDOR) Icons.Rounded.Storefront else Icons.Rounded.LocalFlorist,
                                        contentDescription = null,
                                        tint = ChampagneIvory,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (currentDest) {
                                    AppNavDest.SHOP -> "Ayurbot"
                                    AppNavDest.CART -> "Cart & Checkout"
                                    AppNavDest.CUSTOMER_ORDERS -> "My Orders"
                                    AppNavDest.VENDOR_CLINIC -> "Ayurbot Partner"
                                    AppNavDest.VENDOR_MEDS -> "Partner Medicines"
                                    AppNavDest.VENDOR_ORDERS -> "Incoming Orders"
                                    AppNavDest.VENDOR_REVIEWS -> "Vaidhya Reviews"
                                    AppNavDest.PROFILE -> if (appMode == MobileAppMode.VENDOR) "Partner Account" else "My Account"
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
                        destinations.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    NavDestIcon(
                                        dest = dest,
                                        selected = selected,
                                        cartCount = cartBadgeCount,
                                        vendorOrderCount = vendorOrderBadgeCount
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                        destinations.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    NavDestIcon(
                                        dest = dest,
                                        selected = selected,
                                        cartCount = cartBadgeCount,
                                        vendorOrderCount = vendorOrderBadgeCount
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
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
                        OfflineBanner(isOnline = isOnline)
                        when (currentDest) {
                            AppNavDest.SHOP -> StorefrontScreen(
                                medicinesState = approvedMedicines,
                                vendorsState = approvedVendors,
                                medicineReviewsState = medicineReviews,
                                vendorReviewsState = vendorReviews,
                                deliveryCity = profile?.city.orEmpty(),
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                selectedDosha = selectedDosha,
                                wishlistIds = wishlistIds,
                                recentlyViewedIds = recentlyViewedIds,
                                isSampleCatalog = isSampleCatalog,
                                onSearchChange = viewModel::setSearchQuery,
                                onCategoryChange = viewModel::setCategoryFilter,
                                onDoshaChange = viewModel::setDoshaFilter,
                                onToggleWishlist = viewModel::toggleWishlist,
                                onMedicineViewed = viewModel::recordRecentlyViewed,
                                onRetry = viewModel::retryAll,
                                onAddToCart = { viewModel.addToCart(it) },
                                onBuyNow = { med ->
                                    viewModel.addToCart(med)
                                    currentDest = AppNavDest.CART
                                },
                                onSubmitReview = viewModel::submitReview
                            )

                            AppNavDest.CART -> CartCheckoutScreen(
                                cartState = cartState,
                                gatewaysState = enabledGateways,
                                profile = profile,
                                paymentRegistry = viewModel.paymentRegistry,
                                isBusy = isBusy,
                                onUpdateQty = viewModel::updateCartQty,
                                onPlaceOrder = { items, gw, name, addr, phone ->
                                    viewModel.placeOrder(items, gw, name, addr, phone) {
                                        currentDest = AppNavDest.CUSTOMER_ORDERS
                                    }
                                },
                                onRetry = viewModel::retryAll,
                                onBrowseStore = { currentDest = AppNavDest.SHOP }
                            )

                            AppNavDest.CUSTOMER_ORDERS -> OrdersScreen(
                                ordersState = customerOrders,
                                onCancelOrder = viewModel::cancelOrder,
                                onSubmitReview = viewModel::submitReview,
                                onRetry = viewModel::retryAll,
                                onBrowseStore = { currentDest = AppNavDest.SHOP }
                            )

                            AppNavDest.VENDOR_CLINIC,
                            AppNavDest.VENDOR_MEDS,
                            AppNavDest.VENDOR_ORDERS,
                            AppNavDest.VENDOR_REVIEWS -> {
                                val vendorTab = when (currentDest) {
                                    AppNavDest.VENDOR_CLINIC -> 0
                                    AppNavDest.VENDOR_MEDS -> 1
                                    AppNavDest.VENDOR_ORDERS -> 2
                                    else -> 3
                                }
                                VendorPortalScreen(
                                    myVendorsState = myVendors,
                                    myMedicinesState = myMedicines,
                                    vendorOrdersState = vendorOrders,
                                    vendorReviewsState = vendorReviews,
                                    onRegisterVendor = viewModel::registerVendor,
                                    onSaveMedicine = viewModel::saveMedicine,
                                    onDeleteMedicine = viewModel::deleteMedicine,
                                    onAdvanceOrderStatus = { id, status, note, courier, tracking, dispatch ->
                                        viewModel.advanceOrderStatus(id, status, note, courier, tracking, dispatch)
                                    },
                                    onRetry = viewModel::retryAll,
                                    externalTab = vendorTab
                                )
                            }

                            AppNavDest.PROFILE -> ProfileScreen(
                                profile = profile,
                                appMode = appMode,
                                isBusy = isBusy,
                                onSwitchAppMode = viewModel::switchAppMode,
                                onSaveProfile = viewModel::updateProfile,
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavDestIcon(
    dest: AppNavDest,
    selected: Boolean,
    cartCount: Int,
    vendorOrderCount: Int
) {
    val badgeValue = when (dest) {
        AppNavDest.CART -> cartCount
        AppNavDest.VENDOR_ORDERS -> vendorOrderCount
        else -> 0
    }
    if (badgeValue > 0) {
        BadgedBox(badge = { Badge { Text(badgeValue.toString()) } }) {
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
