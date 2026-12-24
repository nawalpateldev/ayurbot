package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApprovalStatus
import com.example.data.model.CartItem
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentGateway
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

class AyurbotViewModel(
    private val repository: AyurbotRepository,
    val currentUserId: String,
    private val preferredRole: UserRole
) : ViewModel() {

    val isAdminSession: Boolean = repository.isCurrentUserBootstrappedAdmin()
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

    // Helper: Two-tier Flow error unwrapping protecting Compose from CancellationException crashes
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

    // Storefront streams (ONLY approved vendors & approved medicines!)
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

    // Customer cart & live orders
    val cartItems: StateFlow<UiState<List<CartItem>>> =
        repository.observeCart(currentUserId).toUiStateFlow("cart")

    val customerOrders: StateFlow<UiState<List<OrderRecord>>> =
        repository.observeCustomerOrders(currentUserId).toUiStateFlow("customer_orders")

    // Vendor portal streams (own vendors, own medicines, incoming vendor orders)
    val myVendors: StateFlow<UiState<List<Vendor>>> =
        repository.observeMyVendors(currentUserId).toUiStateFlow("my_vendors")

    val myMedicines: StateFlow<UiState<List<Medicine>>> =
        repository.observeMyMedicines(currentUserId).toUiStateFlow("my_medicines")

    val vendorOrders: StateFlow<UiState<List<OrderRecord>>> =
        repository.observeVendorOrders(currentUserId).toUiStateFlow("vendor_orders")

    // Admin streams (attached only when user is authenticated admin!)
    val adminVendors: StateFlow<UiState<List<Vendor>>> =
        if (isAdminSession) repository.observeAllVendorsAdmin(currentUserId).toUiStateFlow("admin_vendors")
        else MutableStateFlow(UiState.Success(emptyList()))

    val adminMedicines: StateFlow<UiState<List<Medicine>>> =
        if (isAdminSession) repository.observeAllMedicinesAdmin(currentUserId).toUiStateFlow("admin_medicines")
        else MutableStateFlow(UiState.Success(emptyList()))

    val adminOrders: StateFlow<UiState<List<OrderRecord>>> =
        if (isAdminSession) repository.observeAllOrdersAdmin(currentUserId).toUiStateFlow("admin_orders")
        else MutableStateFlow(UiState.Success(emptyList()))

    val adminUsers: StateFlow<UiState<List<UserProfile>>> =
        if (isAdminSession) repository.observeAllUsersAdmin(currentUserId).toUiStateFlow("admin_users")
        else MutableStateFlow(UiState.Success(emptyList()))

    val adminGateways: StateFlow<UiState<List<PaymentGateway>>> =
        if (isAdminSession) repository.observeAllGatewaysAdmin(currentUserId).toUiStateFlow("admin_gateways")
        else MutableStateFlow(UiState.Success(emptyList()))

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayNameFallback = if (isAdminSession) "Ayurbot Admin" else "Ayurbot Member",
                preferredRole = preferredRole
            ).onFailure {
                _feedback.value = it.localizedMessage ?: "Could not initialize account profile."
            }
        }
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

    // === Profile ===
    fun updateProfile(
        displayName: String,
        phone: String,
        address: String,
        city: String,
        doshaProfile: DoshaType,
        role: UserRole? = null
    ) = runAction("Profile updated.") {
        repository.updateUserProfile(displayName, phone, address, city, doshaProfile, role)
    }

    // === Cart & Checkout ===
    fun addToCart(medicine: Medicine, qty: Int = 1) = runAction("Added ${medicine.name} to cart.") {
        repository.addToCart(medicine, qty)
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

    // === Vendor Portal ===
    fun registerVendor(
        name: String,
        vendorType: String,
        specialty: String,
        region: String,
        licenseNumber: String,
        bio: String,
        imageKey: String
    ) = runAction("Vendor application submitted — awaiting admin approval.") {
        repository.registerVendor(name, vendorType, specialty, region, licenseNumber, bio, imageKey)
    }

    fun saveMedicine(
        vendor: Vendor,
        existingMedicineId: String?,
        name: String,
        category: String,
        doshaSuitability: String,
        description: String,
        ingredients: String,
        dosage: String,
        priceInr: Double,
        stockQty: Long,
        unitLabel: String,
        imageKey: String
    ) = runAction("Medicine saved in Pending queue until admin approves.") {
        repository.saveVendorMedicine(
            vendor, existingMedicineId, name, category, doshaSuitability,
            description, ingredients, dosage, priceInr, stockQty, unitLabel, imageKey
        )
    }

    fun deleteMedicine(medicineId: String) = runAction("Medicine removed.") {
        repository.deleteMedicine(medicineId)
    }

    fun advanceOrderStatus(orderId: String, newStatus: OrderStatus, note: String, paymentStatus: String? = null) =
        runAction("Order updated to ${newStatus.label}.") {
            repository.updateOrderTracking(orderId, newStatus, note, paymentStatus)
        }

    // === Admin Moderation & Config ===
    fun moderateVendor(vendorId: String, status: ApprovalStatus) =
        runAction("Vendor marked ${status.label}. Related medicines updated.") {
            repository.moderateVendor(vendorId, status)
        }

    fun moderateMedicine(medicineId: String, status: ApprovalStatus, vendorStatus: ApprovalStatus? = null) =
        runAction("Medicine marked ${status.label}.") {
            repository.moderateMedicine(medicineId, status, vendorStatus)
        }

    fun updateUserStatus(targetUserId: String, newStatus: String) =
        runAction("User status updated to $newStatus.") {
            repository.updateUserAccountStatus(targetUserId, newStatus)
        }

    fun saveGateway(
        existingId: String?,
        code: String,
        displayName: String,
        providerType: String,
        enabled: Boolean,
        mode: String,
        merchantKeyHint: String,
        feePercent: Double,
        instructions: String,
        sortOrder: Long
    ) = runAction("Payment gateway configuration saved.") {
        repository.savePaymentGateway(
            existingId, code, displayName, providerType, enabled, mode,
            merchantKeyHint, feePercent, instructions, sortOrder
        )
    }

    fun toggleGateway(gatewayId: String, enabled: Boolean) =
        runAction(if (enabled) "Gateway enabled for checkout." else "Gateway disabled.") {
            repository.togglePaymentGateway(gatewayId, enabled)
        }

    fun deleteGateway(gatewayId: String) =
        runAction("Payment gateway removed.") {
            repository.deletePaymentGateway(gatewayId)
        }

    fun seedStarterCatalog() = runAction("Starter Ayurvedic catalog, vendors, and payment gateways loaded.") {
        repository.seedStarterMarketplace()
    }
}
