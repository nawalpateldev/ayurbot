package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.PrakritiAnalysisResult
import com.example.core.i18n.AppLanguage
import com.example.data.model.CartItem
import com.example.data.model.ConsultationRecord
import com.example.data.model.ConsultationStatus
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentGateway
import com.example.data.model.PendingSignupDraft
import com.example.data.model.PrakritiAssessmentRecord
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionRecord
import com.example.data.model.REVIEW_TARGET_MEDICINE
import com.example.data.model.REVIEW_TARGET_SELLER
import com.example.data.model.Review
import com.example.data.model.Seller
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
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

@OptIn(ExperimentalCoroutinesApi::class)
class AyurbotViewModel(
    private val repository: AyurbotRepository,
    val currentUserId: String,
    initialSignupDraft: PendingSignupDraft? = null
) : ViewModel() {

    val paymentRegistry = repository.paymentRegistry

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
    private val _sampleConsultations = MutableStateFlow<List<ConsultationRecord>>(emptyList())
    private val _samplePrescriptions = MutableStateFlow<List<PrescriptionRecord>>(emptyList())
    private val _localLanguageOverride = MutableStateFlow<AppLanguage?>(null)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        _retryTick.flatMapLatest { repository.observeUserProfile(currentUserId) }
            .toUiStateFlow("profile")

    private val rawApprovedSellers: StateFlow<UiState<List<Seller>>> =
        _retryTick.flatMapLatest { repository.observeApprovedSellers(currentUserId) }
            .toUiStateFlow("approved_sellers")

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

    val approvedSellers: StateFlow<UiState<List<Seller>>> =
        rawApprovedSellers
            .map { state ->
                if (state is UiState.Success && state.data.isEmpty()) {
                    UiState.Success(AyurbotSampleData.sampleSellers)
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
            _retryTick.flatMapLatest { repository.observeReviewsByType(currentUserId, REVIEW_TARGET_MEDICINE) }
                .catch { emit(emptyList()) },
            _sampleReviews
        ) { live, local ->
            val base = if (live.isEmpty()) AyurbotSampleData.sampleMedicineReviews else live
            local.filter { it.targetType == REVIEW_TARGET_MEDICINE } + base
        }.toUiStateFlow("medicine_reviews")

    val sellerReviews: StateFlow<UiState<List<Review>>> =
        combine(
            _retryTick.flatMapLatest { repository.observeReviewsByType(currentUserId, REVIEW_TARGET_SELLER) }
                .catch { emit(emptyList()) },
            _sampleReviews
        ) { live, local ->
            val base = if (live.isEmpty()) AyurbotSampleData.sampleSellerReviews else live
            local.filter { it.targetType == REVIEW_TARGET_SELLER } + base
        }.toUiStateFlow("seller_reviews")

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

    val preferredLanguage: StateFlow<AppLanguage> =
        combine(userProfile, _localLanguageOverride) { profileState, overrideLang ->
            overrideLang ?: AppLanguage.fromCode((profileState as? UiState.Success)?.data?.preferredLang)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AppLanguage.ENGLISH
        )

    val latestPrakritiAssessment: StateFlow<PrakritiAssessmentRecord?> =
        _retryTick.flatMapLatest { repository.observeLatestPrakritiAssessment(currentUserId) }
            .catch { emit(null) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    val consultations: StateFlow<UiState<List<ConsultationRecord>>> =
        combine(
            _retryTick.flatMapLatest { repository.observeCustomerConsultations(currentUserId) }
                .toUiStateFlow("consultations"),
            _sampleConsultations
        ) { liveState, localList ->
            when (liveState) {
                is UiState.Success -> {
                    val base = if (liveState.data.isEmpty() && localList.isEmpty()) AyurbotSampleData.sampleConsultations else liveState.data
                    UiState.Success(localList + base)
                }
                is UiState.Error -> if (localList.isNotEmpty()) UiState.Success(localList) else liveState
                is UiState.Loading -> if (localList.isNotEmpty()) UiState.Success(localList) else UiState.Loading
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val prescriptions: StateFlow<UiState<List<PrescriptionRecord>>> =
        combine(
            _retryTick.flatMapLatest { repository.observeCustomerPrescriptions(currentUserId) }
                .toUiStateFlow("prescriptions"),
            _samplePrescriptions
        ) { liveState, localList ->
            when (liveState) {
                is UiState.Success -> {
                    val base = if (liveState.data.isEmpty() && localList.isEmpty()) AyurbotSampleData.samplePrescriptions else liveState.data
                    UiState.Success(localList + base)
                }
                is UiState.Error -> if (localList.isNotEmpty()) UiState.Success(localList) else liveState
                is UiState.Loading -> if (localList.isNotEmpty()) UiState.Success(localList) else UiState.Loading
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

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayNameFallback = "Ayurbot Member",
                preferredRole = UserRole.CUSTOMER,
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
                        sellerId = medicine.sellerId,
                        sellerOwnerUid = medicine.sellerOwnerUid,
                        sellerName = medicine.sellerName,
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
                        sellerId = item.sellerId,
                        sellerOwnerUid = item.sellerOwnerUid,
                        sellerName = item.sellerName,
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
                        orderStatus = OrderStatus.DELIVERED.key,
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

    fun toggleLanguage() {
        val next = preferredLanguage.value.toggled()
        _localLanguageOverride.value = next
        viewModelScope.launch {
            repository.updatePreferredLanguage(next.code)
        }
    }

    fun savePrakritiAssessment(result: PrakritiAnalysisResult) {
        val record = PrakritiAssessmentRecord(
            userId = currentUserId,
            language = preferredLanguage.value.code,
            vataScore = result.vataScore,
            pittaScore = result.pittaScore,
            kaphaScore = result.kaphaScore,
            primaryDosha = result.primaryDosha,
            headline = result.headline,
            summary = result.summary,
            dailyRoutine = result.dailyRoutine,
            dietTips = result.dietTips,
            recommendedCategories = result.recommendedCategories
        )
        runAction("Dosha constitution saved to your profile.") {
            repository.savePrakritiAssessment(record, updateProfileDosha = true).map { }
        }
    }

    fun bookConsultation(
        seller: Seller,
        slotDate: String,
        slotTime: String,
        language: String,
        concerns: String
    ) {
        val profile = (userProfile.value as? UiState.Success)?.data
        val customerName = profile?.displayName?.ifBlank { "Ayurbot Member" } ?: "Ayurbot Member"
        val customerPhone = profile?.phone.orEmpty()
        if (AyurbotSampleData.isSampleId(seller.id)) {
            val preview = ConsultationRecord(
                id = "sample_consult_${System.currentTimeMillis()}",
                customerUserId = currentUserId,
                customerName = customerName,
                customerPhone = customerPhone,
                sellerId = seller.id,
                sellerOwnerUid = seller.ownerUserId,
                sellerName = seller.name,
                slotDate = slotDate,
                slotTime = slotTime,
                language = language,
                concerns = concerns,
                feeInr = seller.consultationFeeInr,
                status = ConsultationStatus.REQUESTED.key
            )
            _sampleConsultations.value = listOf(preview) + _sampleConsultations.value
            _feedback.value = "Consultation requested with ${seller.name} (preview)."
            return
        }
        runAction("Consultation requested with ${seller.name}.") {
            repository.bookConsultation(
                seller = seller,
                customerName = customerName,
                customerPhone = customerPhone,
                slotDate = slotDate,
                slotTime = slotTime,
                language = language,
                concerns = concerns
            ).map { }
        }
    }

    fun cancelConsultation(consultationId: String) {
        if (AyurbotSampleData.isSampleId(consultationId)) {
            _sampleConsultations.value = _sampleConsultations.value.map {
                if (it.id == consultationId) it.copy(status = ConsultationStatus.CANCELLED.key) else it
            }
            _feedback.value = "Consultation cancelled (preview)."
            return
        }
        runAction("Consultation cancelled.") {
            repository.updateConsultationStatus(consultationId, ConsultationStatus.CANCELLED)
        }
    }

    fun addPrescriptionToCart(items: List<PrescriptionItem>, onComplete: () -> Unit = {}) {
        val (sampleItems, realItems) = items.partition { AyurbotSampleData.isSampleId(it.medicineId) }
        viewModelScope.launch {
            _isBusy.value = true
            var addedCount = 0
            if (sampleItems.isNotEmpty()) {
                val merged = _sampleCart.value.toMutableList()
                sampleItems.forEach { rxItem ->
                    val med = AyurbotSampleData.sampleMedicines.firstOrNull { it.id == rxItem.medicineId }
                    val maxAllowed = med?.maxOrderableQty() ?: 0
                    if (maxAllowed > 0) {
                        val qty = rxItem.quantity.coerceIn(1, maxAllowed).toLong()
                        val idx = merged.indexOfFirst { it.medicineId == rxItem.medicineId }
                        if (idx >= 0) {
                            merged[idx] = merged[idx].copy(quantity = (merged[idx].quantity + qty).coerceAtMost(maxAllowed.toLong()))
                        } else {
                            merged.add(
                                CartItem(
                                    id = rxItem.medicineId,
                                    medicineId = rxItem.medicineId,
                                    medicineName = rxItem.medicineName,
                                    sellerId = rxItem.sellerId,
                                    sellerOwnerUid = rxItem.sellerOwnerUid,
                                    sellerName = rxItem.sellerName,
                                    unitPriceInr = rxItem.unitPriceInr,
                                    unitLabel = rxItem.unitLabel,
                                    imageKey = rxItem.imageKey,
                                    quantity = qty
                                )
                            )
                        }
                        addedCount++
                    }
                }
                _sampleCart.value = merged
            }
            if (realItems.isNotEmpty()) {
                repository.addPrescriptionToCartValidated(realItems).onSuccess { msg ->
                    _feedback.value = msg
                }.onFailure { err ->
                    _feedback.value = err.localizedMessage ?: "Unable to add prescription items."
                }
            } else {
                _feedback.value = "Added $addedCount prescription item(s) to cart (preview)."
            }
            _isBusy.value = false
            onComplete()
        }
    }
}
