package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CartItem
import com.example.data.model.Medicine
import com.example.data.model.Review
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

/**
 * Unauthenticated Guest Storefront ViewModel.
 *
 * Strictly observes ONLY publicly readable, admin-approved catalog data
 * (approved vendors, approved medicines, public reviews) plus an in-memory guest cart.
 * Never queries PII, orders, payment gateways, or user profiles before sign-in.
 */
class GuestStorefrontViewModel(
    repository: AyurbotRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("all")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedDosha = MutableStateFlow("all")
    val selectedDosha: StateFlow<String> = _selectedDosha.asStateFlow()

    private val _guestCart = MutableStateFlow<List<CartItem>>(emptyList())
    val guestCart: StateFlow<List<CartItem>> = _guestCart.asStateFlow()

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("GuestStorefrontVM", "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val approvedVendors: StateFlow<UiState<List<Vendor>>> =
        repository.observeApprovedVendors(userId = null).toUiStateFlow("public_vendors")

    val approvedMedicines: StateFlow<UiState<List<Medicine>>> =
        repository.observeApprovedMedicines(userId = null).toUiStateFlow("public_medicines")

    val medicineReviews: StateFlow<UiState<List<Review>>> =
        repository.observeReviewsByType(userId = null, targetType = "medicine").toUiStateFlow("public_med_reviews")

    val vendorReviews: StateFlow<UiState<List<Review>>> =
        repository.observeReviewsByType(userId = null, targetType = "vendor").toUiStateFlow("public_vendor_reviews")

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setCategoryFilter(categoryKey: String) {
        _selectedCategory.value = categoryKey
    }

    fun setDoshaFilter(doshaKey: String) {
        _selectedDosha.value = doshaKey
    }

    fun addToGuestCart(medicine: Medicine) {
        val current = _guestCart.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.medicineId == medicine.id }
        if (existingIdx >= 0) {
            val existing = current[existingIdx]
            current[existingIdx] = existing.copy(quantity = (existing.quantity + 1L).coerceAtMost(50L))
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
                    quantity = 1L
                )
            )
        }
        _guestCart.value = current
    }

    fun updateGuestCartQty(medicineId: String, newQty: Int) {
        if (newQty <= 0) {
            _guestCart.value = _guestCart.value.filterNot { it.medicineId == medicineId }
        } else {
            _guestCart.value = _guestCart.value.map {
                if (it.medicineId == medicineId) it.copy(quantity = newQty.coerceIn(1, 50).toLong()) else it
            }
        }
    }

    fun consumeGuestCart(): List<CartItem> {
        val snapshot = _guestCart.value
        _guestCart.value = emptyList()
        return snapshot
    }
}
