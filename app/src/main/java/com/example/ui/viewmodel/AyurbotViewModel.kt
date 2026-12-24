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
import com.example.ui.components.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MobileAppMode(val key: String, val appTitle: String, val label: String) {
    CUSTOMER("customer", "Ayurbot", "Customer App"),
    VENDOR("vendor", "Ayurbot Partner", "Vendor App")
}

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

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

    // === Customer App Streams (ONLY approved vendors & approved medicines!) ===
    val approvedVendors: StateFlow<UiState<List<Vendor>>> =
        repository.observeApprovedVendors(currentUserId).toUiStateFlow("approved_vendors")

    val approvedMedicines: StateFlow<UiState<List<Medicine>>> =
        repository.observeApprovedMedicines(currentUserId).toUiStateFlow("approved_medicines")

    val enabledGateways: StateFlow<UiState<List<PaymentGateway>>> =
        repository.observeEnabledGateways(currentUserId).toUiStateFlow("enabled_gateways")

    val medicineReviews: StateFlow<UiState<List<Review>>> =
        repository.observeReviewsByType(currentUserId, "medicine").toUiStateFlow("medicine_reviews")

    val vendorReviews: StateFlow<UiState<List<Review>>> =
        repository.observeReviewsByType(currentUserId, "vendor").toUiStateFlow("vendor_reviews")

    val cartItems: StateFlow<UiState<List<CartItem>>> =
        repository.observeCart(currentUserId).toUiStateFlow("cart")

    val customerOrders: StateFlow<UiState<List<OrderRecord>>> =
        repository.observeCustomerOrders(currentUserId).toUiStateFlow("customer_orders")

    // === Vendor App Streams ===
    val myVendors: StateFlow<UiState<List<Vendor>>> =
        repository.observeMyVendors(currentUserId).toUiStateFlow("my_vendors")

    val myMedicines: StateFlow<UiState<List<Medicine>>> =
        repository.observeMyMedicines(currentUserId).toUiStateFlow("my_medicines")

    val vendorOrders: StateFlow<UiState<List<OrderRecord>>> =
        repository.observeVendorOrders(currentUserId).toUiStateFlow("vendor_orders")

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

    // === Customer Cart & Orders ===
    fun addToCart(medicine: Medicine, qty: Int = 1) = runAction("Added ${medicine.name} to cart.") {
        repository.addToCart(medicine, qty)
    }

    fun importGuestCart(items: List<CartItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach { item ->
                val med = Medicine(
                    id = item.medicineId,
                    vendorId = item.vendorId,
                    vendorOwnerUid = item.vendorOwnerUid,
                    vendorName = item.vendorName,
                    name = item.medicineName,
                    priceInr = item.unitPriceInr,
                    unitLabel = item.unitLabel,
                    imageKey = item.imageKey
                )
                repository.addToCart(med, item.quantity.toInt().coerceAtLeast(1))
            }
            _feedback.value = "Synced ${items.size} item(s) from your guest cart."
        }
    }

    fun updateCartQty(medicineId: String, newQty: Int) {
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
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.placeOrdersFromCart(items, gateway, customerName, shippingAddress, contactPhone)
            _isBusy.value = false
            result.onSuccess { count ->
                _feedback.value = "Placed $count order(s) via ${gateway.displayName}."
                onSuccess()
            }.onFailure { err ->
                _feedback.value = err.localizedMessage ?: "Checkout failed."
            }
        }
    }

    fun cancelOrder(orderId: String, reason: String) = runAction("Order cancelled.") {
        repository.cancelOrderByCustomer(orderId, reason)
    }

    // === Dual Reviews ===
    fun submitReview(
        targetType: String,
        targetId: String,
        targetName: String,
        rating: Int,
        comment: String
    ) {
        val currentName = (userProfile.value as? UiState.Success)?.data?.displayName.orEmpty()
            .ifBlank { "Verified Member" }
        runAction("Thank you for reviewing $targetName.") {
            repository.submitReview(targetType, targetId, targetName, rating, comment, currentName)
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

    fun advanceOrderStatus(orderId: String, newStatus: OrderStatus, note: String, paymentStatus: String? = null) =
        runAction("Order updated to ${newStatus.label}.") {
            repository.updateOrderTracking(orderId, newStatus, note, paymentStatus)
        }
}
