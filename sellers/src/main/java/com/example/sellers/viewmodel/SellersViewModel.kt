package com.example.sellers.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.OrderRecord
import com.example.data.model.OrderStatus
import com.example.data.model.PendingSignupDraft
import com.example.data.model.REVIEW_TARGET_SELLER
import com.example.data.model.Review
import com.example.data.model.Seller
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.AyurbotRepository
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SellersViewModel(
    private val repository: AyurbotRepository,
    val currentUserId: String,
    initialSignupDraft: PendingSignupDraft? = null
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _retryTick = MutableStateFlow(0)

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("SellersVM", "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        _retryTick.flatMapLatest { repository.observeUserProfile(currentUserId) }
            .toUiStateFlow("seller_profile")

    val mySellers: StateFlow<UiState<List<Seller>>> =
        _retryTick.flatMapLatest { repository.observeMySellers(currentUserId) }
            .toUiStateFlow("my_sellers")

    val myMedicines: StateFlow<UiState<List<Medicine>>> =
        _retryTick.flatMapLatest { repository.observeMyMedicines(currentUserId) }
            .toUiStateFlow("my_medicines")

    val sellerOrders: StateFlow<UiState<List<OrderRecord>>> =
        _retryTick.flatMapLatest { repository.observeSellerOrders(currentUserId) }
            .toUiStateFlow("seller_orders")

    val sellerReviews: StateFlow<UiState<List<Review>>> =
        _retryTick.flatMapLatest { repository.observeReviewsByType(currentUserId, REVIEW_TARGET_SELLER) }
            .toUiStateFlow("seller_reviews")

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayNameFallback = "Ayurbot Seller",
                preferredRole = UserRole.SELLER,
                signupDraft = initialSignupDraft
            ).onFailure {
                _feedback.value = it.localizedMessage ?: "Could not initialize seller profile."
            }
        }
    }

    fun retryAll() {
        _retryTick.value += 1
        _feedback.value = "Refreshing live seller data..."
    }

    fun clearFeedback() {
        _feedback.value = null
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
    ) = runAction("Seller account details saved.") {
        repository.updateUserProfile(
            firstName, lastName, phone, address, city, state, country, pincode, doshaProfile, role
        )
    }

    fun registerSeller(
        name: String,
        sellerType: String,
        specialty: String,
        region: String,
        licenseNumber: String,
        bio: String,
        imageKey: String = "clinic"
    ) = runAction("Submitted \"$name\" for admin approval.") {
        repository.registerSeller(name, sellerType, specialty, region, licenseNumber, bio, imageKey)
    }

    fun saveMedicine(
        seller: Seller,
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
    ) = runAction(
        if (existingMedicineId.isNullOrBlank()) "Submitted \"$name\" for moderation."
        else "Updated \"$name\" — sent back for admin review."
    ) {
        repository.saveSellerMedicine(
            seller = seller,
            existingMedicineId = existingMedicineId,
            name = name,
            brandName = brandName,
            category = category,
            doshaSuitability = doshaSuitability,
            description = description,
            symptoms = symptoms,
            diseases = diseases,
            usageInstructions = usageInstructions,
            ingredients = ingredients,
            dosage = dosage,
            priceInr = priceInr,
            stockQty = stockQty,
            unitLabel = unitLabel,
            imageKey = imageKey
        )
    }

    fun deleteMedicine(medicineId: String) = runAction("Medicine removed.") {
        repository.deleteMedicine(medicineId)
    }

    fun advanceOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        trackingNote: String,
        paymentStatus: String? = null,
        courierName: String? = null,
        trackingId: String? = null,
        dispatchNote: String? = null
    ) = runAction("Order updated to ${newStatus.label}.") {
        repository.updateOrderTracking(
            orderId = orderId,
            newStatus = newStatus,
            trackingNote = trackingNote,
            paymentStatus = paymentStatus,
            courierName = courierName,
            trackingId = trackingId,
            dispatchNote = dispatchNote
        )
    }
}
