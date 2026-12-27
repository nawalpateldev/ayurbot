package com.example.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.navigation.openAyurbotSellersApp
import com.example.data.payment.PaymentGatewayRegistry
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.OfflineBanner
import com.example.ui.components.UiState
import com.example.ui.components.rememberIsOnline
import com.example.ui.screens.AiWellnessScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.ConsultScreen
import com.example.ui.screens.StorefrontScreen
import com.example.ui.theme.ChampagneIvory
import com.example.ui.viewmodel.AiWellnessViewModel
import com.example.ui.viewmodel.GuestStorefrontViewModel

private enum class GuestNavDest(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SHOP("shop", Icons.Rounded.LocalFlorist, Icons.Outlined.LocalFlorist),
    AI_QUIZ("ai_quiz", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    CONSULT("consult", Icons.Rounded.MedicalServices, Icons.Outlined.MedicalServices),
    CART("cart", Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
    ACCOUNT("account", Icons.Rounded.Person, Icons.Outlined.Person);

    fun label(strings: AppStrings): String = when (this) {
        SHOP -> strings.navShop
        AI_QUIZ -> strings.navAiQuiz
        CONSULT -> strings.navConsult
        CART -> strings.navCart
        ACCOUNT -> strings.navAccount
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestAppShell(
    viewModel: GuestStorefrontViewModel,
    aiViewModel: AiWellnessViewModel,
    onRequestSignIn: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val approvedSellers by viewModel.approvedSellers.collectAsStateWithLifecycle()
    val approvedMedicines by viewModel.approvedMedicines.collectAsStateWithLifecycle()
    val medicineReviews by viewModel.medicineReviews.collectAsStateWithLifecycle()
    val sellerReviews by viewModel.sellerReviews.collectAsStateWithLifecycle()
    val guestCart by viewModel.guestCart.collectAsStateWithLifecycle()
    val wishlistIds by viewModel.guestWishlistIds.collectAsStateWithLifecycle()
    val recentlyViewedIds by viewModel.recentlyViewedIds.collectAsStateWithLifecycle()
    val isSampleCatalog by viewModel.isSampleCatalog.collectAsStateWithLifecycle()
    val preferredLanguage by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val isOnline = rememberIsOnline()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedDosha by viewModel.selectedDosha.collectAsStateWithLifecycle()

    val strings = remember(preferredLanguage) { stringsFor(preferredLanguage) }
    val cartBadgeCount = guestCart.sumOf { it.quantity.toInt() }
    var currentDest by remember { mutableStateOf(GuestNavDest.SHOP) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    BackHandler(enabled = currentDest != GuestNavDest.SHOP) {
        currentDest = GuestNavDest.SHOP
    }

    CompositionLocalProvider(
        LocalAppLanguage provides preferredLanguage,
        LocalAppStrings provides strings
    ) {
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
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.LocalFlorist,
                                            contentDescription = null,
                                            tint = ChampagneIvory,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = when (currentDest) {
                                        GuestNavDest.SHOP -> "Ayurbot"
                                        GuestNavDest.AI_QUIZ -> strings.navAiQuiz
                                        GuestNavDest.CONSULT -> strings.navConsult
                                        GuestNavDest.CART -> strings.navCart
                                        GuestNavDest.ACCOUNT -> strings.navAccount
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            LanguageTogglePill(
                                language = preferredLanguage,
                                onToggle = viewModel::toggleLanguage
                            )
                            IconButton(
                                onClick = onRequestSignIn,
                                modifier = Modifier.testTag("top_bar_sign_in_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Login,
                                    contentDescription = "Sign In",
                                    tint = MaterialTheme.colorScheme.primary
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
                            GuestNavDest.entries.forEach { dest ->
                                val selected = currentDest == dest
                                val labelText = dest.label(strings)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentDest = dest },
                                    icon = { GuestNavIcon(dest, selected, cartBadgeCount, labelText) },
                                    label = { Text(labelText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("guest_nav_${dest.route}")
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
                            GuestNavDest.entries.forEach { dest ->
                                val selected = currentDest == dest
                                val labelText = dest.label(strings)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentDest = dest },
                                    icon = { GuestNavIcon(dest, selected, cartBadgeCount, labelText) },
                                    label = { Text(labelText, maxLines = 1) },
                                    modifier = Modifier.testTag("guest_rail_${dest.route}")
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
                                message = strings.offlineCustomer
                            )
                            when (currentDest) {
                                GuestNavDest.SHOP -> StorefrontScreen(
                                    medicinesState = approvedMedicines,
                                    sellersState = approvedSellers,
                                    medicineReviewsState = medicineReviews,
                                    sellerReviewsState = sellerReviews,
                                    deliveryCity = "",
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
                                    onAddToCart = { med -> viewModel.addToGuestCart(med) },
                                    onBuyNow = { med ->
                                        viewModel.addToGuestCart(med)
                                        onRequestSignIn()
                                    },
                                    onSubmitReview = { _, _, _, _, _, _ ->
                                        onRequestSignIn()
                                    }
                                )

                                GuestNavDest.AI_QUIZ -> AiWellnessScreen(
                                    viewModel = aiViewModel,
                                    approvedMedicines = (approvedMedicines as? UiState.Success)?.data.orEmpty(),
                                    existingAssessment = null,
                                    userDoshaProfile = "",
                                    isGuest = true,
                                    onSaveAssessmentToProfile = { onRequestSignIn() },
                                    onBookVaidyaClick = { currentDest = GuestNavDest.CONSULT },
                                    onExploreCategoryClick = { catKey ->
                                        viewModel.setCategoryFilter(catKey)
                                        currentDest = GuestNavDest.SHOP
                                    },
                                    onRequestSignIn = onRequestSignIn
                                )

                                GuestNavDest.CONSULT -> ConsultScreen(
                                    sellersState = approvedSellers,
                                    sellerReviews = (sellerReviews as? UiState.Success)?.data.orEmpty(),
                                    consultationsState = UiState.Success(emptyList()),
                                    prescriptionsState = UiState.Success(emptyList()),
                                    isGuest = true,
                                    isBusy = false,
                                    onBookConsultation = { _, _, _, _, _ -> onRequestSignIn() },
                                    onCancelConsultation = {},
                                    onAddPrescriptionToCart = { onRequestSignIn() },
                                    onRequestSignIn = onRequestSignIn,
                                    onRetry = viewModel::retryAll
                                )

                                GuestNavDest.CART -> CartCheckoutScreen(
                                    cartState = UiState.Success(guestCart),
                                    gatewaysState = UiState.Success(emptyList()),
                                    profile = null,
                                    paymentRegistry = PaymentGatewayRegistry(),
                                    isBusy = false,
                                    isGuest = true,
                                    onRequireSignIn = onRequestSignIn,
                                    onUpdateQty = viewModel::updateGuestCartQty,
                                    onPlaceOrder = { _, _, _, _, _ -> onRequestSignIn() },
                                    onBrowseStore = { currentDest = GuestNavDest.SHOP }
                                )

                                GuestNavDest.ACCOUNT -> Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 24.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(72.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = "Welcome to Ayurbot",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Sign in with Google to save your Prakriti profile, book Vaidyas, track orders, and checkout e-prescriptions.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(24.dp))
                                    Button(
                                        onClick = onRequestSignIn,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 360.dp)
                                            .height(52.dp)
                                            .testTag("guest_customer_login_button")
                                    ) {
                                        Text("Customer Sign In / Sign Up")
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = { openAyurbotSellersApp(context) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 360.dp)
                                            .height(50.dp)
                                            .testTag("guest_open_sellers_app_button")
                                    ) {
                                        Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sell on Ayurbot (Open Sellers App)")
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
private fun GuestNavIcon(
    dest: GuestNavDest,
    selected: Boolean,
    cartCount: Int,
    contentDescription: String
) {
    if (dest == GuestNavDest.CART && cartCount > 0) {
        BadgedBox(badge = { Badge { Text(cartCount.toString()) } }) {
            Icon(
                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                contentDescription = contentDescription
            )
        }
    } else {
        Icon(
            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
            contentDescription = contentDescription
        )
    }
}
