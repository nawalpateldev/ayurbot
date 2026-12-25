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
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingBag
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.navigation.openAyurbotSellersApp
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
import com.example.ui.theme.ChampagneIvory
import com.example.ui.viewmodel.AyurbotViewModel

private enum class AppNavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SHOP("shop", "Shop", Icons.Rounded.LocalFlorist, Icons.Outlined.LocalFlorist),
    CART("cart", "Cart", Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
    ORDERS("orders", "Orders", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    PROFILE("profile", "Account", Icons.Rounded.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyurbotAppShell(viewModel: AyurbotViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val approvedSellers by viewModel.approvedSellers.collectAsStateWithLifecycle()
    val approvedMedicines by viewModel.approvedMedicines.collectAsStateWithLifecycle()
    val enabledGateways by viewModel.enabledGateways.collectAsStateWithLifecycle()
    val medicineReviews by viewModel.medicineReviews.collectAsStateWithLifecycle()
    val sellerReviews by viewModel.sellerReviews.collectAsStateWithLifecycle()
    val cartState by viewModel.cartItems.collectAsStateWithLifecycle()
    val customerOrders by viewModel.customerOrders.collectAsStateWithLifecycle()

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
    var currentDest by remember { mutableStateOf(AppNavDest.SHOP) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    BackHandler(enabled = currentDest != AppNavDest.SHOP) {
        currentDest = AppNavDest.SHOP
    }

    if (profile != null && !profile.hasCompleteCustomerDetails()) {
        CompleteProfileScreen(
            profile = profile,
            role = UserRole.CUSTOMER,
            isBusy = isBusy,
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
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.LocalFlorist,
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
                                    AppNavDest.ORDERS -> "My Orders"
                                    AppNavDest.PROFILE -> "My Account"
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
                        AppNavDest.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = { NavDestIcon(dest, selected, cartBadgeCount) },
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
                        AppNavDest.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = { NavDestIcon(dest, selected, cartBadgeCount) },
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
                        OfflineBanner(
                            isOnline = isOnline,
                            message = "You're offline. Showing cached data — reconnect to place orders."
                        )
                        when (currentDest) {
                            AppNavDest.SHOP -> StorefrontScreen(
                                medicinesState = approvedMedicines,
                                sellersState = approvedSellers,
                                medicineReviewsState = medicineReviews,
                                sellerReviewsState = sellerReviews,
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
                                        currentDest = AppNavDest.ORDERS
                                    }
                                },
                                onRetry = viewModel::retryAll,
                                onBrowseStore = { currentDest = AppNavDest.SHOP }
                            )

                            AppNavDest.ORDERS -> OrdersScreen(
                                ordersState = customerOrders,
                                onCancelOrder = viewModel::cancelOrder,
                                onSubmitReview = viewModel::submitReview,
                                onRetry = viewModel::retryAll,
                                onBrowseStore = { currentDest = AppNavDest.SHOP }
                            )

                            AppNavDest.PROFILE -> ProfileScreen(
                                profile = profile,
                                isBusy = isBusy,
                                onOpenSellersApp = { openAyurbotSellersApp(context) },
                                onSaveProfile = viewModel::updateProfile,
                                onSignOut = { signOutUser(credentialManager, scope) }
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
    cartCount: Int
) {
    if (dest == AppNavDest.CART && cartCount > 0) {
        BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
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
