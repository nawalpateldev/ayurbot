package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CartItem
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentGateway
import com.example.data.model.PendingSignupDraft
import com.example.data.model.Review
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.Vendor
import com.example.data.repository.AyurbotRepository
import com.example.data.sample.AyurbotSampleData
import com.example.ui.components.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MobileAppMode(val key: String, val appTitle: String, val label: String) {
    CUSTOMER("customer", "Ayurbot", "Customer App"),
    VENDOR("vendor", "Ayurbot Partner", "Vendor App")
}

@OptIn(ExperimentalCoroutinesApi::class)
class AyurbotViewModel(
    private val repository: AyurbotRepository,
    val currentUserId: String,
    initialRole: UserRole,
    initialSignupDraft: PendingSignupDraft? = null
) : ViewModel() {

    val paymentRegistry = repository.paymentRegistry

    private val _appMode = MutableStateFlow(
        if (initialRole == UserRole.VENDOR) MobileAppMode.VENDOR else MobileAppMode.CUSTOMER
    )
    val appMode: StateFlow<MobileAppMode> = _appMode.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("all")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedDosha = MutableStateFlow("all")
    val selectedDosha: StateFlow<String> = _selectedDosha.asStateFlow()

    private val _recentlyViewedIds = MutableStateFlow<List<String>>(emptyList())
    val recentlyViewedIds: StateFlow<List<String>> = _recentlyViewedIds.asStateFlow()

    private val _retryTick = MutableStateFlow(0)

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("AyurbotVM", "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _sampleCart = MutableStateFlow<List<CartItem>>(emptyList())
    private val _sampleWishlistIds = MutableStateFlow<Set<String>>(emptySet())
    private val _sampleReviews = MutableStateFlow<List<Review>>(emptyList())
    private val _sampleOrders = MutableStateFlow<List<OrderRecord>>(emptyList())

    val userProfile: StateFlow<UiState<UserProfile?>> =
        _retryTick.flatMapLatest { repository.observeUserProfile(currentUserId) }
            .toUiStateFlow("profile")

    // === Customer App Streams (ONLY approved vendors & approved medicines; falls back to sample catalog if empty!) ===
    private val rawApprovedVendors: StateFlow<UiState<List<Vendor>>> =
        _retryTick.flatMapLatest { repository.observeApprovedVendors(currentUserId) }
            .toUiStateFlow("approved_vendors")

    private val rawApprovedMedicines: StateFlow<UiState<List<Medicine>>> =
        _retryTick.flatMapLatest { repository.observeApprovedMedicines(currentUserId) }
            .toUiStateFlow("approved_medicines")

    val isSampleCatalog: StateFlow<Boolean> =
        rawApprovedMedicines
            .map { state -> state is UiState.Success && state.data.isEmpty() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = false
            )

    val approvedVendors: StateFlow<UiState<List<Vendor>>> =
        rawApprovedVendors
            .map { state ->
                if (state is UiState.Success && state.data.isEmpty()) {
                    UiState.Success(AyurbotSampleData.sampleVendors)
                } else state
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val approvedMedicines: StateFlow<UiState<List<Medicine>>> =
        rawApprovedMedicines
            .map { state ->
                if (state is UiState.Success && state.data.isEmpty()) {
                    UiState.Success(AyurbotSampleData.sampleMedicines)
                } else state
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val enabledGateways: StateFlow<UiState<List<PaymentGateway>>> =
        _retryTick.flatMapLatest { repository.observeEnabledGateways(currentUserId) }
            .map { list -> if (list.isEmpty()) AyurbotSampleData.sampleGateways else list }
            .toUiStateFlow("enabled_gateways")

    val medicineReviews: StateFlow<UiState<List<Review>>> =
        combine(
            _retryTick.flatMapLatest { repository.observeReviewsByType(currentUserId, "medicine") }
                .catch { emit(emptyList()) },
            _sampleReviews
        ) { live, local ->
            val base = if (live.isEmpty()) AyurbotSampleData.sampleMedicineReviews else live
            local.filter { it.targetType == "medicine" } + base
        }.toUiStateFlow("medicine_reviews")

    val vendorReviews: StateFlow<UiState<List<Review>>> =
        combine(
            _retryTick.flatMapLatest { repository.observeReviewsByType(currentUserId, "vendor") }
                .catch { emit(emptyList()) },
            _sampleReviews
        ) { live, local ->
            val base = if (live.isEmpty()) AyurbotSampleData.sampleVendorReviews else live
            local.filter { it.targetType == "vendor" } + base
        }.toUiStateFlow("vendor_reviews")

    val cartItems: StateFlow<UiState<List<CartItem>>> =
        combine(
            _retryTick.flatMapLatest { repository.observeCart(currentUserId) }
                .toUiStateFlow("cart"),
            _sampleCart
        ) { liveState, sampleList ->
            when (liveState) {
                is UiState.Success -> UiState.Success(liveState.data + sampleList)
                is UiState.Error -> if (sampleList.isNotEmpty()) UiState.Success(sampleList) else liveState
                is UiState.Loading -> if (sampleList.isNotEmpty()) UiState.Success(sampleList) else UiState.Loading
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val wishlistIds: StateFlow<Set<String>> =
        combine(
            _retryTick.flatMapLatest { repository.observeWishlistIds(currentUserId) }
                .catch { emit(emptySet()) },
            _sampleWishlistIds
        ) { live, local -> live + local }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptySet()
            )

    val customerOrders: StateFlow<UiState<List<OrderRecord>>> =
        combine(
            _retryTick.flatMapLatest { repository.observeCustomerOrders(currentUserId) }
                .toUiStateFlow("customer_orders"),
            _sampleOrders
        ) { liveState, sampleList ->
            when (liveState) {
                is UiState.Success -> UiState.Success(sampleList + liveState.data)
                is UiState.Error -> if (sampleList.isNotEmpty()) UiState.Success(sampleList) else liveState
                is UiState.Loading -> if (sampleList.isNotEmpty()) UiState.Success(sampleList) else UiState.Loading
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    // === Vendor App Streams ===
    val myVendors: StateFlow<UiState<List<Vendor>>> =
        _retryTick.flatMapLatest { repository.observeMyVendors(currentUserId) }
            .toUiStateFlow("my_vendors")

    val myMedicines: StateFlow<UiState<List<Medicine>>> =
        _retryTick.flatMapLatest { repository.observeMyMedicines(currentUserId) }
            .toUiStateFlow("my_medicines")

    val vendorOrders: StateFlow<UiState<List<OrderRecord>>> =
        _retryTick.flatMapLatest { repository.observeVendorOrders(currentUserId) }
            .toUiStateFlow("vendor_orders")

    init {
        viewModelScope.launch {
            val safeRole = if (initialRole == UserRole.VENDOR) UserRole.VENDOR else UserRole.CUSTOMER
            repository.ensureUserProfile(
                displayNameFallback = "Ayurbot Member",
                preferredRole = safeRole,
                signupDraft = initialSignupDraft
            ).onFailure {
                _feedback.value = it.localizedMessage ?: "Could not initialize account profile."
            }
        }
    }

    fun retryAll() {
        _retryTick.value += 1
        _feedback.value = "Refreshing live data..."
    }

    fun switchAppMode(mode: MobileAppMode) {
        _appMode.value = mode
        _feedback.value = "Switched to ${mode.label}"
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setCategoryFilter(categoryKey: String) {
        _selectedCategory.value = categoryKey
    }

    fun setDoshaFilter(doshaKey: String) {
        _selectedDosha.value = doshaKey
    }

    fun recordRecentlyViewed(medicineId: String) {
        if (medicineId.isBlank()) return
        val updated = listOf(medicineId) + _recentlyViewedIds.value.filterNot { it == medicineId }
        _recentlyViewedIds.value = updated.take(12)
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = successMessage
            }.onFailure { err ->
                _feedback.value = err.localizedMessage ?: "Operation failed. Please try again."
            }
        }
    }

    // === Account Profile & Customer Signup Details ===
    fun updateProfile(
        firstName: String,
        lastName: String,
        phone: String,
        address: String,
        city: String,
        state: String,
        country: String,
        pincode: String,
        doshaProfile: DoshaType,
        role: UserRole
    ) = runAction("Profile & delivery details saved.") {
        repository.updateUserProfile(
            firstName, lastName, phone, address, city, state, country, pincode, doshaProfile, role
        )
    }

    // === Customer Wishlist ===
    fun toggleWishlist(medicineId: String) {
        val shouldSave = medicineId !in wishlistIds.value
        if (AyurbotSampleData.isSampleId(medicineId)) {
            _sampleWishlistIds.value = if (shouldSave) {
                _sampleWishlistIds.value + medicineId
            } else {
                _sampleWishlistIds.value - medicineId
            }
            _feedback.value = if (shouldSave) "Saved to wishlist (preview)." else "Removed from wishlist."
            return
        }
        viewModelScope.launch {
            repository.toggleWishlist(medicineId, shouldSave).onSuccess {
                _feedback.value = if (shouldSave) "Saved to wishlist." else "Removed from wishlist."
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Could not update wishlist."
            }
        }
    }

    fun importGuestWishlist(ids: Set<String>) {
        if (ids.isEmpty()) return
        val (sampleIds, realIds) = ids.partition { AyurbotSampleData.isSampleId(it) }
        if (sampleIds.isNotEmpty()) {
            _sampleWishlistIds.value = _sampleWishlistIds.value + sampleIds
        }
        if (realIds.isNotEmpty()) {
            viewModelScope.launch {
                realIds.forEach { repository.toggleWishlist(it, true) }
            }
        }
    }

    // === Customer Cart & Orders ===
    fun addToCart(medicine: Medicine, qty: Int = 1) {
        if (AyurbotSampleData.isSampleId(medicine.id)) {
            val maxAllowed = medicine.maxOrderableQty()
            if (maxAllowed <= 0) {
                _feedback.value = "${medicine.name} is currently out of stock."
                return
            }
            val current = _sampleCart.value.toMutableList()
            val existingIdx = current.indexOfFirst { it.medicineId == medicine.id }
            if (existingIdx >= 0) {
                val existing = current[existingIdx]
                val nextQty = (existing.quantity + qty.toLong()).coerceAtMost(maxAllowed.toLong())
                if (nextQty == existing.quantity) {
                    _feedback.value = "Only $maxAllowed unit(s) available in stock."
                    return
                }
                current[existingIdx] = existing.copy(quantity = nextQty)
            } else {
                current.add(
                    CartItem(
                        id = medicine.id,
                        medicineId = medicine.id,
                        medicineName = medicine.name,
                        vendorId = medicine.vendorId,
                        vendorOwnerUid = medicine.vendorOwnerUid,
                        vendorName = medicine.vendorName,
                        unitPriceInr = medicine.priceInr,
                        unitLabel = medicine.unitLabel,
                        imageKey = medicine.imageKey,
                        quantity = qty.coerceIn(1, maxAllowed).toLong()
                    )
                )
            }
            _sampleCart.value = current
            _feedback.value = "Added ${medicine.name} to cart (preview)."
            return
        }
        runAction("Added ${medicine.name} to cart.") {
            repository.addToCart(medicine, qty)
        }
    }

    fun importGuestCart(items: List<CartItem>) {
        if (items.isEmpty()) return
        val (sampleItems, realItems) = items.partition { AyurbotSampleData.isSampleId(it.medicineId) }
        if (sampleItems.isNotEmpty()) {
            val merged = _sampleCart.value.toMutableList()
            sampleItems.forEach { incoming ->
                val med = AyurbotSampleData.sampleMedicines.firstOrNull { it.id == incoming.medicineId }
                val maxAllowed = med?.maxOrderableQty() ?: 0
                if (maxAllowed > 0) {
                    val idx = merged.indexOfFirst { it.medicineId == incoming.medicineId }
                    if (idx >= 0) {
                        val qty = (merged[idx].quantity + incoming.quantity).coerceAtMost(maxAllowed.toLong())
                        merged[idx] = merged[idx].copy(quantity = qty)
                    } else {
                        merged.add(incoming.copy(quantity = incoming.quantity.coerceAtMost(maxAllowed.toLong())))
                    }
                }
            }
            _sampleCart.value = merged
        }
        if (realItems.isNotEmpty()) {
            viewModelScope.launch {
                repository.importGuestCartValidated(realItems).onSuccess { message ->
                    _feedback.value = message
                }.onFailure {
                    _feedback.value = it.localizedMessage ?: "Some guest cart items could not be synced."
                }
            }
        }
    }

    fun updateCartQty(medicineId: String, newQty: Int) {
        if (AyurbotSampleData.isSampleId(medicineId)) {
            if (newQty <= 0) {
                _sampleCart.value = _sampleCart.value.filterNot { it.medicineId == medicineId }
                return
            }
            val med = AyurbotSampleData.sampleMedicines.firstOrNull { it.id == medicineId }
            val maxAllowed = med?.maxOrderableQty() ?: 50
            if (maxAllowed <= 0) {
                _feedback.value = "This medicine is now out of stock."
                return
            }
            if (newQty > maxAllowed) {
                _feedback.value = "Only $maxAllowed unit(s) available in stock."
            }
            _sampleCart.value = _sampleCart.value.map {
                if (it.medicineId == medicineId) it.copy(quantity = newQty.coerceIn(1, maxAllowed).toLong()) else it
            }
            return
        }
        viewModelScope.launch {
            repository.updateCartQuantity(medicineId, newQty).onFailure {
                _feedback.value = it.localizedMessage ?: "Unable to update cart."
            }
        }
    }

    fun placeOrder(
        items: List<CartItem>,
        gateway: PaymentGateway,
        customerName: String,
        shippingAddress: String,
        contactPhone: String,
        onSuccess: () -> Unit
    ) {
        val (sampleItems, realItems) = items.partition { AyurbotSampleData.isSampleId(it.medicineId) }
        viewModelScope.launch {
            _isBusy.value = true
            var totalPlaced = 0
            if (sampleItems.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val previewOrders = sampleItems.mapIndexed { idx, item ->
                    val quote = paymentRegistry.calculateQuote(item.unitPriceInr * item.quantity, gateway)
                    OrderRecord(
                        id = "sample_ord_${now}_$idx",
                        customerUserId = currentUserId,
                        customerName = customerName,
                        shippingAddress = shippingAddress,
                        contactPhone = contactPhone,
                        vendorId = item.vendorId,
                        vendorOwnerUid = item.vendorOwnerUid,
                        vendorName = item.vendorName,
                        medicineId = item.medicineId,
                        medicineName = item.medicineName,
                        quantity = item.quantity,
                        unitPriceInr = item.unitPriceInr,
                        gatewayFeeInr = quote.feeInr,
                        totalInr = quote.totalInr,
                        paymentGatewayCode = gateway.code,
                        paymentGatewayName = gateway.displayName,
                        paymentStatus = if (gateway.providerType == "cod") "cod_due" else "paid",
                        paymentReference = "PREVIEW-${(now % 100000).toString().padStart(5, '0')}",
                        orderStatus = OrderStatus.DELIVERED.key, // Allows testing delivered photo reviews immediately!
                        courierName = "BlueDart Ayurveda Express",
                        trackingId = "AYB-PREVIEW-${100 + idx}",
                        dispatchNote = "Preview order placed on sample catalog",
                        trackingNote = "Sample preview order — delivered state enabled to test medicine & seller photo reviews."
                    )
                }
                _sampleOrders.value = previewOrders + _sampleOrders.value
                _sampleCart.value = emptyList()
                totalPlaced += previewOrders.size
            }
            if (realItems.isNotEmpty()) {
                val result = repository.placeOrdersFromCart(realItems, gateway, customerName, shippingAddress, contactPhone)
                result.onSuccess { count ->
                    totalPlaced += count
                }.onFailure { err ->
                    _isBusy.value = false
                    _feedback.value = err.localizedMessage ?: "Checkout failed."
                    return@launch
                }
            }
            _isBusy.value = false
            _feedback.value = "Placed $totalPlaced order(s) via ${gateway.displayName}."
            onSuccess()
        }
    }

    fun cancelOrder(orderId: String, reason: String) {
        if (AyurbotSampleData.isSampleId(orderId)) {
            _sampleOrders.value = _sampleOrders.value.map {
                if (it.id == orderId) it.copy(orderStatus = OrderStatus.CANCELLED.key, trackingNote = reason) else it
            }
            _feedback.value = "Order cancelled (preview)."
            return
        }
        runAction("Order cancelled.") {
            repository.cancelOrderByCustomer(orderId, reason)
        }
    }

    // === Dual Photo Reviews (Medicines & Sellers/Vaidhyas) ===
    fun submitReview(
        targetType: String,
        targetId: String,
        targetName: String,
        rating: Int,
        comment: String,
        photoUrls: List<String> = emptyList()
    ) {
        val currentName = (userProfile.value as? UiState.Success)?.data?.displayName.orEmpty()
            .ifBlank { "Verified Member" }
        if (AyurbotSampleData.isSampleId(targetId)) {
            val previewReview = Review(
                id = "sample_rev_${System.currentTimeMillis()}",
                targetType = targetType,
                targetId = targetId,
                targetName = targetName,
                authorUserId = currentUserId,
                authorName = currentName,
                rating = rating.toLong(),
                comment = comment,
                photoUrls = photoUrls
            )
            _sampleReviews.value = listOf(previewReview) + _sampleReviews.value
            _feedback.value = "Thank you for reviewing $targetName (preview)."
            return
        }
        runAction("Thank you for reviewing $targetName.") {
            repository.submitReview(targetType, targetId, targetName, rating, comment, currentName, photoUrls)
        }
    }

    // === Vendor App Actions ===
    fun registerVendor(
        name: String,
        vendorType: String,
        specialty: String,
        region: String,
        licenseNumber: String,
        bio: String,
        imageKey: String
    ) = runAction("Vendor profile submitted — awaiting Admin Web approval.") {
        repository.registerVendor(name, vendorType, specialty, region, licenseNumber, bio, imageKey)
    }

    fun saveMedicine(
        vendor: Vendor,
        existingMedicineId: String?,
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
        imageKey: String
    ) = runAction("Medicine saved as Pending until approved on Admin Web Dashboard.") {
        repository.saveVendorMedicine(
            vendor, existingMedicineId, name, brandName, category, doshaSuitability,
            description, symptoms, diseases, usageInstructions, ingredients, dosage,
            priceInr, stockQty, unitLabel, imageKey
        )
    }

    fun deleteMedicine(medicineId: String) = runAction("Medicine removed.") {
        repository.deleteMedicine(medicineId)
    }

    fun advanceOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        note: String,
        courierName: String? = null,
        trackingId: String? = null,
        dispatchNote: String? = null,
        paymentStatus: String? = null
    ) = runAction("Order updated to ${newStatus.label}.") {
        repository.updateOrderTracking(orderId, newStatus, note, paymentStatus, courierName, trackingId, dispatchNote)
    }
}
