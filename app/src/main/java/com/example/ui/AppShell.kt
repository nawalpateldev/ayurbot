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
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Person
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
import com.example.data.model.ApprovalStatus
import com.example.data.model.UserRole
import com.example.ui.auth.signOutUser
import com.example.ui.components.UiState
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StorefrontScreen
import com.example.ui.screens.VendorPortalScreen
import com.example.ui.viewmodel.AyurbotViewModel

enum class AyurDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    STORE("store", "Shop", Icons.Rounded.LocalFlorist, Icons.Outlined.LocalFlorist),
    CART("cart", "Cart", Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
    ORDERS("orders", "Orders", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    VENDOR("vendor", "Vendor", Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    ADMIN("admin", "Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
    PROFILE("profile", "Account", Icons.Rounded.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyurbotAppShell(
    viewModel: AyurbotViewModel,
    initialPortalRole: UserRole
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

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
    val adminVendors by viewModel.adminVendors.collectAsStateWithLifecycle()
    val adminMedicines by viewModel.adminMedicines.collectAsStateWithLifecycle()
    val adminOrders by viewModel.adminOrders.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminGateways by viewModel.adminGateways.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedDosha by viewModel.selectedDosha.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val cartBadgeCount = (cartState as? UiState.Success)?.data?.sumOf { it.quantity.toInt() } ?: 0
    val pendingAdminCount = if (viewModel.isAdminSession) {
        val pv = (adminVendors as? UiState.Success)?.data?.count { it.approvalStatus == ApprovalStatus.PENDING.key } ?: 0
        val pm = (adminMedicines as? UiState.Success)?.data?.count { it.approvalStatus == ApprovalStatus.PENDING.key } ?: 0
        pv + pm
    } else 0

    val destinations = remember(viewModel.isAdminSession) {
        if (viewModel.isAdminSession) {
            listOf(AyurDest.STORE, AyurDest.CART, AyurDest.VENDOR, AyurDest.ADMIN, AyurDest.PROFILE)
        } else {
            listOf(AyurDest.STORE, AyurDest.CART, AyurDest.ORDERS, AyurDest.VENDOR, AyurDest.PROFILE)
        }
    }

    var currentDest by remember {
        mutableStateOf(
            when {
                initialPortalRole == UserRole.ADMIN && viewModel.isAdminSession -> AyurDest.ADMIN
                initialPortalRole == UserRole.VENDOR -> AyurDest.VENDOR
                else -> AyurDest.STORE
            }
        )
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    // Back handler returns secondary tabs to Storefront cleanly
    BackHandler(enabled = currentDest != AyurDest.STORE) {
        currentDest = AyurDest.STORE
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.statusBars,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.LocalFlorist,
                                        contentDescription = null,
                                        tint = Color(0xFFF6E6C2),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (currentDest) {
                                    AyurDest.STORE -> "Ayurbot"
                                    AyurDest.CART -> "Cart & Checkout"
                                    AyurDest.ORDERS -> "My Orders"
                                    AyurDest.VENDOR -> "Vendor Portal"
                                    AyurDest.ADMIN -> "Admin Console"
                                    AyurDest.PROFILE -> "Account"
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
                                        adminPending = pendingAdminCount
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
                                        adminPending = pendingAdminCount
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
                        when (currentDest) {
                            AyurDest.STORE -> StorefrontScreen(
                                medicinesState = approvedMedicines,
                                vendorsState = approvedVendors,
                                medicineReviewsState = medicineReviews,
                                vendorReviewsState = vendorReviews,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                selectedDosha = selectedDosha,
                                isAdminSession = viewModel.isAdminSession,
                                onSearchChange = viewModel::setSearchQuery,
                                onCategoryChange = viewModel::setCategoryFilter,
                                onDoshaChange = viewModel::setDoshaFilter,
                                onAddToCart = { viewModel.addToCart(it) },
                                onSubmitReview = viewModel::submitReview,
                                onSeedCatalog = viewModel::seedStarterCatalog,
                                onOpenAdmin = { currentDest = AyurDest.ADMIN }
                            )

                            AyurDest.CART -> CartCheckoutScreen(
                                cartState = cartState,
                                gatewaysState = enabledGateways,
                                profile = profile,
                                paymentRegistry = viewModel.paymentRegistry,
                                isBusy = isBusy,
                                onUpdateQty = viewModel::updateCartQty,
                                onPlaceOrder = { items, gw, name, addr, phone ->
                                    viewModel.placeOrder(items, gw, name, addr, phone) {
                                        currentDest = if (viewModel.isAdminSession) AyurDest.ADMIN else AyurDest.ORDERS
                                    }
                                },
                                onBrowseStore = { currentDest = AyurDest.STORE }
                            )

                            AyurDest.ORDERS -> OrdersScreen(
                                ordersState = customerOrders,
                                onCancelOrder = viewModel::cancelOrder,
                                onSubmitReview = viewModel::submitReview,
                                onBrowseStore = { currentDest = AyurDest.STORE }
                            )

                            AyurDest.VENDOR -> VendorPortalScreen(
                                myVendorsState = myVendors,
                                myMedicinesState = myMedicines,
                                vendorOrdersState = vendorOrders,
                                vendorReviewsState = vendorReviews,
                                onRegisterVendor = viewModel::registerVendor,
                                onSaveMedicine = viewModel::saveMedicine,
                                onDeleteMedicine = viewModel::deleteMedicine,
                                onAdvanceOrderStatus = { id, status, note ->
                                    viewModel.advanceOrderStatus(id, status, note)
                                }
                            )

                            AyurDest.ADMIN -> AdminDashboardScreen(
                                isAdminSession = viewModel.isAdminSession,
                                vendorsState = adminVendors,
                                medicinesState = adminMedicines,
                                ordersState = adminOrders,
                                usersState = adminUsers,
                                gatewaysState = adminGateways,
                                onModerateVendor = viewModel::moderateVendor,
                                onModerateMedicine = viewModel::moderateMedicine,
                                onUpdateUserStatus = viewModel::updateUserStatus,
                                onSaveGateway = viewModel::saveGateway,
                                onToggleGateway = viewModel::toggleGateway,
                                onDeleteGateway = viewModel::deleteGateway,
                                onSeedStarterCatalog = viewModel::seedStarterCatalog
                            )

                            AyurDest.PROFILE -> ProfileScreen(
                                profile = profile,
                                isAdminSession = viewModel.isAdminSession,
                                isBusy = isBusy,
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
    dest: AyurDest,
    selected: Boolean,
    cartCount: Int,
    adminPending: Int
) {
    val badgeValue = when (dest) {
        AyurDest.CART -> cartCount
        AyurDest.ADMIN -> adminPending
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
