package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.data.model.CartItem
import com.example.data.model.Medicine
import com.example.data.model.REVIEW_TARGET_MEDICINE
import com.example.data.model.REVIEW_TARGET_SELLER
import com.example.data.model.Review
import com.example.data.model.Seller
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class GuestStorefrontViewModel(
    private val repository: AyurbotRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("all")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedDosha = MutableStateFlow("all")
    val selectedDosha: StateFlow<String> = _selectedDosha.asStateFlow()

    private val _guestCart = MutableStateFlow<List<CartItem>>(emptyList())
    val guestCart: StateFlow<List<CartItem>> = _guestCart.asStateFlow()

    private val _guestWishlistIds = MutableStateFlow<Set<String>>(emptySet())
    val guestWishlistIds: StateFlow<Set<String>> = _guestWishlistIds.asStateFlow()

    private val _recentlyViewedIds = MutableStateFlow<List<String>>(emptyList())
    val recentlyViewedIds: StateFlow<List<String>> = _recentlyViewedIds.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _preferredLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val preferredLanguage: StateFlow<AppLanguage> = _preferredLanguage.asStateFlow()

    private val _retryTick = MutableStateFlow(0)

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

    private val rawApprovedSellers: StateFlow<UiState<List<Seller>>> =
        _retryTick.flatMapLatest { repository.observeApprovedSellers(userId = null) }
            .toUiStateFlow("public_sellers")

    private val rawApprovedMedicines: StateFlow<UiState<List<Medicine>>> =
        _retryTick.flatMapLatest { repository.observeApprovedMedicines(userId = null) }
            .toUiStateFlow("public_medicines")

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

    val medicineReviews: StateFlow<UiState<List<Review>>> =
        _retryTick.flatMapLatest { repository.observeReviewsByType(userId = null, targetType = REVIEW_TARGET_MEDICINE) }
            .map { list -> if (list.isEmpty()) AyurbotSampleData.sampleMedicineReviews else list }
            .toUiStateFlow("public_med_reviews")

    val sellerReviews: StateFlow<UiState<List<Review>>> =
        _retryTick.flatMapLatest { repository.observeReviewsByType(userId = null, targetType = REVIEW_TARGET_SELLER) }
            .map { list -> if (list.isEmpty()) AyurbotSampleData.sampleSellerReviews else list }
            .toUiStateFlow("public_seller_reviews")

    fun retryAll() {
        _retryTick.value += 1
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun toggleLanguage() {
        _preferredLanguage.value = _preferredLanguage.value.toggled()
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

    fun toggleWishlist(medicineId: String) {
        val current = _guestWishlistIds.value
        val added = medicineId !in current
        _guestWishlistIds.value = if (added) current + medicineId else current - medicineId
        _feedback.value = if (added) "Saved to wishlist (syncs on sign-in)." else "Removed from wishlist."
    }

    fun recordRecentlyViewed(medicineId: String) {
        if (medicineId.isBlank()) return
        val updated = listOf(medicineId) + _recentlyViewedIds.value.filterNot { it == medicineId }
        _recentlyViewedIds.value = updated.take(12)
    }

    fun addToGuestCart(medicine: Medicine) {
        val maxAllowed = medicine.maxOrderableQty()
        if (maxAllowed <= 0) {
            _feedback.value = "${medicine.name} is currently out of stock."
            return
        }
        val current = _guestCart.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.medicineId == medicine.id }
        if (existingIdx >= 0) {
            val existing = current[existingIdx]
            if (existing.quantity >= maxAllowed.toLong()) {
                _feedback.value = "Only $maxAllowed unit(s) available in stock."
                return
            }
            current[existingIdx] = existing.copy(
                quantity = (existing.quantity + 1L).coerceAtMost(maxAllowed.toLong())
            )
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
                    quantity = 1L
                )
            )
        }
        _guestCart.value = current
        _feedback.value = "Added ${medicine.name} to cart."
    }

    fun updateGuestCartQty(medicineId: String, newQty: Int) {
        if (newQty <= 0) {
            _guestCart.value = _guestCart.value.filterNot { it.medicineId == medicineId }
            return
        }
        val liveMed = (approvedMedicines.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == medicineId }
        val maxAllowed = liveMed?.maxOrderableQty() ?: 50
        if (maxAllowed <= 0) {
            _feedback.value = "This medicine is now out of stock."
            return
        }
        val clamped = newQty.coerceIn(1, maxAllowed)
        if (newQty > maxAllowed) {
            _feedback.value = "Only $maxAllowed unit(s) available in stock."
        }
        _guestCart.value = _guestCart.value.map {
            if (it.medicineId == medicineId) it.copy(quantity = clamped.toLong()) else it
        }
    }

    fun consumeGuestCart(): List<CartItem> {
        val snapshot = _guestCart.value
        _guestCart.value = emptyList()
        return snapshot
    }

    fun consumeGuestWishlist(): Set<String> {
        val snapshot = _guestWishlistIds.value
        _guestWishlistIds.value = emptySet()
        return snapshot
    }
}
