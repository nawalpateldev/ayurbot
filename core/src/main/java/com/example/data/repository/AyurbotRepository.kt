package com.example.data.repository

import android.content.Context
import com.example.core.R
import com.example.core.compliance.DmraComplianceEngine
import com.example.data.model.ApprovalStatus
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.CartItem
import com.example.data.model.ConsultationRecord
import com.example.data.model.ConsultationStatus
import com.example.data.model.DoshaType
import com.example.data.model.FIRESTORE_SELLERS_COLLECTION
import com.example.data.model.MAX_CART_QTY_PER_ITEM
import com.example.data.model.MAX_REVIEW_PHOTOS
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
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
import com.example.data.model.SellerType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.payment.PaymentGatewayRegistry
import com.example.data.payment.PaymentRequest
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

// Explicit Firestore <-> Kotlin mappers keep wire field names ("vendor*") unchanged
// while exposing clean Seller / seller* terminology throughout both Android apps.
private fun DocumentSnapshot.toSeller(): Seller = Seller(
    id = id,
    ownerUserId = getString("ownerUserId").orEmpty(),
    name = getString("name").orEmpty(),
    sellerType = getString("vendorType") ?: SellerType.VAIDHYA.key,
    specialty = getString("specialty").orEmpty(),
    region = getString("region").orEmpty(),
    licenseNumber = getString("licenseNumber").orEmpty(),
    bio = getString("bio").orEmpty(),
    imageKey = getString("imageKey") ?: "clinic",
    approvalStatus = getString("approvalStatus") ?: ApprovalStatus.PENDING.key,
    moderationNote = getString("moderationNote").orEmpty(),
    consultationFeeInr = getDouble("consultationFeeInr") ?: 499.0,
    languagesSpoken = (get("languagesSpoken") as? List<*>)?.mapNotNull { it as? String }?.takeIf { it.isNotEmpty() }
        ?: listOf("en", "hi"),
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
)

private fun DocumentSnapshot.toMedicine(): Medicine = Medicine(
    id = id,
    sellerId = getString("vendorId").orEmpty(),
    sellerOwnerUid = getString("vendorOwnerUid").orEmpty(),
    sellerName = getString("vendorName").orEmpty(),
    sellerType = getString("vendorType") ?: SellerType.VAIDHYA.key,
    name = getString("name").orEmpty(),
    brandName = getString("brandName").orEmpty(),
    category = getString("category") ?: MedicineCategory.CHURNA.key,
    doshaSuitability = getString("doshaSuitability") ?: DoshaType.TRIDOSHA.key,
    description = getString("description").orEmpty(),
    symptoms = getString("symptoms").orEmpty(),
    diseases = getString("diseases").orEmpty(),
    usageInstructions = getString("usageInstructions").orEmpty(),
    ingredients = getString("ingredients").orEmpty(),
    dosage = getString("dosage").orEmpty(),
    priceInr = getDouble("priceInr") ?: 0.0,
    stockQty = getLong("stockQty") ?: 0L,
    unitLabel = getString("unitLabel") ?: "100g Jar",
    imageKey = getString("imageKey") ?: "churna",
    approvalStatus = getString("approvalStatus") ?: ApprovalStatus.PENDING.key,
    sellerApprovalStatus = getString("vendorApprovalStatus") ?: ApprovalStatus.PENDING.key,
    moderationNote = getString("moderationNote").orEmpty(),
    dmraStatus = getString("dmraStatus") ?: "screened",
    dmraFlaggedTerms = (get("dmraFlaggedTerms") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
    disclaimerAccepted = getBoolean("disclaimerAccepted") ?: true,
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
)

private fun DocumentSnapshot.toConsultationRecord(): ConsultationRecord = ConsultationRecord(
    id = id,
    customerUserId = getString("customerUserId").orEmpty(),
    customerName = getString("customerName").orEmpty(),
    customerPhone = getString("customerPhone").orEmpty(),
    sellerId = getString("vendorId").orEmpty(),
    sellerOwnerUid = getString("vendorOwnerUid").orEmpty(),
    sellerName = getString("vendorName").orEmpty(),
    slotDate = getString("slotDate").orEmpty(),
    slotTime = getString("slotTime").orEmpty(),
    language = getString("language") ?: "en",
    concerns = getString("concerns").orEmpty(),
    feeInr = getDouble("feeInr") ?: 499.0,
    status = getString("status") ?: ConsultationStatus.REQUESTED.key,
    meetingLink = getString("meetingLink").orEmpty(),
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
)

private fun DocumentSnapshot.toPrescriptionRecord(): PrescriptionRecord {
    val rawItems = (get("items") as? List<*>).orEmpty()
    val items = rawItems.mapNotNull { entry ->
        val map = entry as? Map<*, *> ?: return@mapNotNull null
        PrescriptionItem(
            medicineId = map["medicineId"] as? String ?: "",
            medicineName = map["medicineName"] as? String ?: "",
            sellerId = (map["vendorId"] as? String) ?: (map["sellerId"] as? String).orEmpty(),
            sellerOwnerUid = (map["vendorOwnerUid"] as? String) ?: (map["sellerOwnerUid"] as? String).orEmpty(),
            sellerName = (map["vendorName"] as? String) ?: (map["sellerName"] as? String).orEmpty(),
            unitPriceInr = (map["unitPriceInr"] as? Number)?.toDouble() ?: 0.0,
            unitLabel = map["unitLabel"] as? String ?: "",
            imageKey = map["imageKey"] as? String ?: "churna",
            dosage = map["dosage"] as? String ?: "",
            timing = map["timing"] as? String ?: "",
            durationDays = (map["durationDays"] as? Number)?.toInt() ?: 30,
            quantity = (map["quantity"] as? Number)?.toInt() ?: 1
        )
    }
    return PrescriptionRecord(
        id = id,
        consultationId = getString("consultationId").orEmpty(),
        customerUserId = getString("customerUserId").orEmpty(),
        customerName = getString("customerName").orEmpty(),
        sellerId = getString("vendorId").orEmpty(),
        sellerOwnerUid = getString("vendorOwnerUid").orEmpty(),
        sellerName = getString("vendorName").orEmpty(),
        notes = getString("notes").orEmpty(),
        lifestyleAdvice = getString("lifestyleAdvice").orEmpty(),
        items = items,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )
}

private fun DocumentSnapshot.toPrakritiAssessmentRecord(): PrakritiAssessmentRecord = PrakritiAssessmentRecord(
    id = id,
    userId = getString("userId").orEmpty(),
    language = getString("language") ?: "en",
    vataScore = (getLong("vataScore") ?: 33L).toInt(),
    pittaScore = (getLong("pittaScore") ?: 33L).toInt(),
    kaphaScore = (getLong("kaphaScore") ?: 34L).toInt(),
    primaryDosha = getString("primaryDosha") ?: DoshaType.TRIDOSHA.key,
    headline = getString("headline").orEmpty(),
    summary = getString("summary").orEmpty(),
    dailyRoutine = (get("dailyRoutine") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
    dietTips = (get("dietTips") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
    recommendedCategories = (get("recommendedCategories") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
)

private fun DocumentSnapshot.toOrderRecord(): OrderRecord = OrderRecord(
    id = id,
    customerUserId = getString("customerUserId").orEmpty(),
    customerName = getString("customerName").orEmpty(),
    shippingAddress = getString("shippingAddress").orEmpty(),
    contactPhone = getString("contactPhone").orEmpty(),
    sellerId = getString("vendorId").orEmpty(),
    sellerOwnerUid = getString("vendorOwnerUid").orEmpty(),
    sellerName = getString("vendorName").orEmpty(),
    medicineId = getString("medicineId").orEmpty(),
    medicineName = getString("medicineName").orEmpty(),
    quantity = getLong("quantity") ?: 1L,
    unitPriceInr = getDouble("unitPriceInr") ?: 0.0,
    gatewayFeeInr = getDouble("gatewayFeeInr") ?: 0.0,
    totalInr = getDouble("totalInr") ?: 0.0,
    paymentGatewayCode = getString("paymentGatewayCode").orEmpty(),
    paymentGatewayName = getString("paymentGatewayName").orEmpty(),
    paymentStatus = getString("paymentStatus") ?: "pending",
    paymentReference = getString("paymentReference").orEmpty(),
    orderStatus = getString("orderStatus") ?: OrderStatus.PLACED.key,
    trackingNote = getString("trackingNote").orEmpty(),
    courierName = getString("courierName").orEmpty(),
    trackingId = getString("trackingId").orEmpty(),
    dispatchNote = getString("dispatchNote").orEmpty(),
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
)

private fun DocumentSnapshot.toCartItem(): CartItem = CartItem(
    id = id,
    medicineId = getString("medicineId").orEmpty(),
    medicineName = getString("medicineName").orEmpty(),
    sellerId = getString("vendorId").orEmpty(),
    sellerOwnerUid = getString("vendorOwnerUid").orEmpty(),
    sellerName = getString("vendorName").orEmpty(),
    unitPriceInr = getDouble("unitPriceInr") ?: 0.0,
    unitLabel = getString("unitLabel").orEmpty(),
    imageKey = getString("imageKey") ?: "churna",
    quantity = getLong("quantity") ?: 1L,
    createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
)

class AyurbotRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    val paymentRegistry: PaymentGatewayRegistry = PaymentGatewayRegistry()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun isCurrentUserBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String?,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (uid == null || auth.currentUser?.uid == uid)) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // =========================================================================
    // User Profile & Auth Role Management
    // =========================================================================

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    suspend fun ensureUserProfile(
        displayNameFallback: String,
        preferredRole: UserRole,
        signupDraft: PendingSignupDraft? = null
    ): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val isAdminEmail = isCurrentUserBootstrappedAdmin()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid, displayName = displayNameFallback)
                return Result.success(existing)
            }
            val safeRole = when {
                isAdminEmail -> UserRole.ADMIN.key
                preferredRole == UserRole.SELLER -> UserRole.SELLER.key
                else -> UserRole.CUSTOMER.key
            }
            val fallbackName = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: displayNameFallback)
                .trim().take(80).ifBlank { "Ayurbot Member" }
            val fallbackParts = fallbackName.split(Regex("\\s+")).filter { it.isNotBlank() }
            val initialFirst = signupDraft?.firstName?.trim()?.takeIf { it.isNotBlank() }?.take(40)
                ?: fallbackParts.firstOrNull().orEmpty().take(40)
            val initialLast = signupDraft?.lastName?.trim()?.takeIf { it.isNotBlank() }?.take(40)
                ?: fallbackParts.drop(1).joinToString(" ").take(40)
            val initialPhone = signupDraft?.phone?.trim()?.takeIf { it.isNotBlank() }?.take(20)
            val name = listOf(initialFirst, initialLast).filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { fallbackName }.take(80)
            val initialEmail = (auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: signupDraft?.email)
                ?.trim()?.take(120)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to name,
                "firstName" to initialFirst.ifBlank { null },
                "lastName" to initialLast.ifBlank { null },
                "email" to initialEmail,
                "phone" to initialPhone,
                "country" to "India",
                "doshaProfile" to DoshaType.UNSPECIFIED.key,
                "role" to safeRole,
                "accountStatus" to "active",
                "profileCompleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = name,
                    firstName = initialFirst,
                    lastName = initialLast,
                    email = initialEmail.orEmpty(),
                    phone = initialPhone.orEmpty(),
                    country = "India",
                    role = safeRole,
                    accountStatus = "active",
                    profileCompleted = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        firstName: String,
        lastName: String,
        phone: String,
        address: String,
        city: String,
        state: String,
        country: String,
        pincode: String,
        doshaProfile: DoshaType,
        role: UserRole? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanFirst = firstName.trim().take(40)
            val cleanLast = lastName.trim().take(40)
            val cleanPhone = phone.trim().take(20)
            val cleanAddress = address.trim().take(250)
            val cleanCity = city.trim().take(60)
            val cleanState = state.trim().take(60)
            val cleanCountry = country.trim().take(60)
            val cleanPincode = pincode.trim().take(15)
            val digitsOnlyPhone = cleanPhone.filter { it.isDigit() }

            require(cleanFirst.isNotEmpty()) { "First name is required" }
            require(cleanLast.isNotEmpty()) { "Last name is required" }
            require(digitsOnlyPhone.length in 10..15) { "Enter a valid mobile number (10–15 digits)" }
            require(cleanAddress.length >= 5) { "Street address is required (min 5 characters)" }
            require(cleanCity.isNotEmpty()) { "City is required" }
            require(cleanState.isNotEmpty()) { "State is required" }
            require(cleanCountry.isNotEmpty()) { "Country is required" }
            require(cleanPincode.length in 4..12) { "Enter a valid pincode / postal code" }

            val fullName = "$cleanFirst $cleanLast".trim().take(80)
            val updates = mutableMapOf<String, Any>(
                "displayName" to fullName,
                "firstName" to cleanFirst,
                "lastName" to cleanLast,
                "phone" to cleanPhone,
                "address" to cleanAddress,
                "city" to cleanCity,
                "state" to cleanState,
                "country" to cleanCountry,
                "pincode" to cleanPincode,
                "doshaProfile" to doshaProfile.key,
                "profileCompleted" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (role != null && (role != UserRole.ADMIN || isCurrentUserBootstrappedAdmin())) {
                updates["role"] = role.key
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(langCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeLang = if (langCode.equals("hi", ignoreCase = true)) "hi" else "en"
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLang" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Storefront Observers (Publicly Readable — ONLY Approved Listings!)
    // =========================================================================

    fun observeApprovedSellers(userId: String? = null): Flow<List<Seller>> = flow {
        emitAll(
            db.collection(FIRESTORE_SELLERS_COLLECTION)
                .whereEqualTo("approvalStatus", ApprovalStatus.APPROVED.key)
                .snapshots()
                .map { snap -> snap.documents.map { it.toSeller() } }
                .logFirestoreErrors(userId, OperationType.LIST, FIRESTORE_SELLERS_COLLECTION)
        )
    }

    fun observeApprovedMedicines(userId: String? = null): Flow<List<Medicine>> = flow {
        emitAll(
            db.collection("medicines")
                .whereEqualTo("approvalStatus", ApprovalStatus.APPROVED.key)
                .whereEqualTo("vendorApprovalStatus", ApprovalStatus.APPROVED.key)
                .snapshots()
                .map { snap -> snap.documents.map { it.toMedicine() } }
                .logFirestoreErrors(userId, OperationType.LIST, "medicines")
        )
    }

    fun observeEnabledGateways(userId: String): Flow<List<PaymentGateway>> = flow {
        emitAll(
            db.collection("payment_gateways")
                .whereEqualTo("enabled", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentGateway::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "payment_gateways")
        )
    }

    fun observeReviewsByType(userId: String? = null, targetType: String): Flow<List<Review>> = flow {
        emitAll(
            db.collection("reviews")
                .whereEqualTo("targetType", targetType)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "reviews")
        )
    }

    // =========================================================================
    // Customer Wishlist (Persisted per user)
    // =========================================================================

    fun observeWishlistIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/wishlist"
        emitAll(
            db.collection("users").document(userId).collection("wishlist")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun toggleWishlist(medicineId: String, shouldSave: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/wishlist/$medicineId"
        return try {
            require(medicineId.isNotBlank()) { "Medicine ID missing" }
            val ref = db.collection("users").document(uid).collection("wishlist").document(medicineId)
            if (shouldSave) {
                ref.set(
                    mapOf(
                        "medicineId" to medicineId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Customer Cart & Multi-Seller Orders (Live Stock Checks + Atomic Txn)
    // =========================================================================

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val path = "users/$userId/cart"
        emitAll(
            db.collection("users").document(userId).collection("cart")
                .snapshots()
                .map { snap -> snap.documents.map { it.toCartItem() } }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun addToCart(medicine: Medicine, deltaQty: Int = 1): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/cart/${medicine.id}"
        return try {
            require(medicine.id.isNotBlank()) { "Medicine ID missing" }
            val medSnap = db.collection("medicines").document(medicine.id).get().await()
            require(medSnap.exists()) { "${medicine.name} is no longer available." }
            val liveApproval = medSnap.getString("approvalStatus") ?: ApprovalStatus.PENDING.key
            val liveSellerApproval = medSnap.getString("vendorApprovalStatus") ?: ApprovalStatus.PENDING.key
            require(liveApproval == ApprovalStatus.APPROVED.key && liveSellerApproval == ApprovalStatus.APPROVED.key) {
                "${medicine.name} is currently unavailable for purchase."
            }
            val liveStock = (medSnap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
            require(liveStock > 0L) { "${medicine.name} is out of stock." }
            val maxAllowed = liveStock.coerceAtMost(MAX_CART_QTY_PER_ITEM.toLong()).toInt()
            val livePrice = medSnap.getDouble("priceInr") ?: medicine.priceInr

            val ref = db.collection("users").document(uid).collection("cart").document(medicine.id)
            val snap = ref.get().await()
            if (snap.exists()) {
                val current = (snap.getLong("quantity") ?: 1L).toInt()
                require(current < maxAllowed) {
                    "Only $maxAllowed unit(s) of ${medicine.name} available in stock."
                }
                val next = (current + deltaQty).coerceIn(1, maxAllowed)
                ref.update(
                    mapOf(
                        "quantity" to next.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "medicineId" to medicine.id,
                    "medicineName" to (medSnap.getString("name") ?: medicine.name).take(100),
                    "vendorId" to (medSnap.getString("vendorId") ?: medicine.sellerId),
                    "vendorOwnerUid" to (medSnap.getString("vendorOwnerUid") ?: medicine.sellerOwnerUid),
                    "vendorName" to (medSnap.getString("vendorName") ?: medicine.sellerName).take(100),
                    "unitPriceInr" to livePrice,
                    "unitLabel" to (medSnap.getString("unitLabel") ?: medicine.unitLabel).take(30),
                    "imageKey" to (medSnap.getString("imageKey") ?: medicine.imageKey).take(40),
                    "quantity" to deltaQty.coerceIn(1, maxAllowed).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun importGuestCartValidated(items: List<CartItem>): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        var synced = 0
        var adjusted = 0
        var dropped = 0
        return try {
            for (item in items) {
                val medSnap = db.collection("medicines").document(item.medicineId).get().await()
                val approved = medSnap.exists() &&
                    medSnap.getString("approvalStatus") == ApprovalStatus.APPROVED.key &&
                    medSnap.getString("vendorApprovalStatus") == ApprovalStatus.APPROVED.key
                val liveStock = (medSnap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                if (!approved || liveStock <= 0L) {
                    dropped++
                    continue
                }
                val maxAllowed = liveStock.coerceAtMost(MAX_CART_QTY_PER_ITEM.toLong()).toInt()
                val desiredQty = item.quantity.toInt().coerceAtLeast(1)
                val finalQty = desiredQty.coerceAtMost(maxAllowed)
                if (finalQty < desiredQty) adjusted++

                val cartRef = db.collection("users").document(uid).collection("cart").document(item.medicineId)
                val existingSnap = cartRef.get().await()
                if (existingSnap.exists()) {
                    val cur = (existingSnap.getLong("quantity") ?: 0L).toInt()
                    val mergedQty = (cur + finalQty).coerceIn(1, maxAllowed)
                    if (mergedQty < cur + finalQty) adjusted++
                    cartRef.update(
                        mapOf(
                            "quantity" to mergedQty.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    cartRef.set(
                        mapOf(
                            "medicineId" to item.medicineId,
                            "medicineName" to (medSnap.getString("name") ?: item.medicineName).take(100),
                            "vendorId" to (medSnap.getString("vendorId") ?: item.sellerId),
                            "vendorOwnerUid" to (medSnap.getString("vendorOwnerUid") ?: item.sellerOwnerUid),
                            "vendorName" to (medSnap.getString("vendorName") ?: item.sellerName).take(100),
                            "unitPriceInr" to (medSnap.getDouble("priceInr") ?: item.unitPriceInr),
                            "unitLabel" to (medSnap.getString("unitLabel") ?: item.unitLabel).take(30),
                            "imageKey" to (medSnap.getString("imageKey") ?: item.imageKey).take(40),
                            "quantity" to finalQty.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                synced++
            }
            val msg = buildString {
                append("Synced $synced item(s) from guest cart")
                if (adjusted > 0) append(" • $adjusted adjusted to live stock")
                if (dropped > 0) append(" • $dropped removed (unavailable/out of stock)")
                append(".")
            }
            Result.success(msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/cart")
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(medicineId: String, newQty: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/cart/$medicineId"
        return try {
            val ref = db.collection("users").document(uid).collection("cart").document(medicineId)
            if (newQty <= 0) {
                ref.delete().await()
            } else {
                val medSnap = db.collection("medicines").document(medicineId).get().await()
                val liveStock = (medSnap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                require(liveStock > 0L) { "This medicine is now out of stock. Remove it to continue." }
                val maxAllowed = liveStock.coerceAtMost(MAX_CART_QTY_PER_ITEM.toLong()).toInt()
                require(newQty <= maxAllowed) { "Only $maxAllowed unit(s) available in stock." }
                ref.update(
                    mapOf(
                        "quantity" to newQty.coerceIn(1, maxAllowed).toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun placeOrdersFromCart(
        cartItems: List<CartItem>,
        gateway: PaymentGateway,
        customerName: String,
        shippingAddress: String,
        contactPhone: String
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(cartItems.isNotEmpty()) { "Cart is empty" }
            require(shippingAddress.trim().length >= 5) { "Please enter a full delivery address (min 5 chars)" }
            val phoneDigits = contactPhone.filter { it.isDigit() }
            require(phoneDigits.length in 10..15) { "Enter a valid 10–15 digit contact phone number" }
            val safeCustomerName = customerName.trim().take(80).ifBlank { "Ayurbot Customer" }

            db.runTransaction { txn ->
                val medSnapshots = cartItems.associate { item ->
                    val ref = db.collection("medicines").document(item.medicineId)
                    item.medicineId to (ref to txn.get(ref))
                }

                for (item in cartItems) {
                    val (_, snap) = medSnapshots.getValue(item.medicineId)
                    if (!snap.exists()) {
                        throw IllegalStateException("${item.medicineName} is no longer available.")
                    }
                    val approved = snap.getString("approvalStatus") == ApprovalStatus.APPROVED.key &&
                        snap.getString("vendorApprovalStatus") == ApprovalStatus.APPROVED.key
                    if (!approved) {
                        throw IllegalStateException("${item.medicineName} is not currently available for sale.")
                    }
                    val liveStock = (snap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                    if (liveStock < item.quantity) {
                        throw IllegalStateException(
                            if (liveStock == 0L) "${item.medicineName} just went out of stock."
                            else "Only $liveStock left of ${item.medicineName}. Please lower the quantity."
                        )
                    }
                }

                for (item in cartItems) {
                    val (medRef, medSnap) = medSnapshots.getValue(item.medicineId)
                    val liveStock = (medSnap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                    val liveUnitPrice = medSnap.getDouble("priceInr") ?: item.unitPriceInr
                    val orderQty = item.quantity.coerceIn(1L, MAX_CART_QTY_PER_ITEM.toLong())
                    val newStock = (liveStock - orderQty).coerceAtLeast(0L)

                    txn.update(
                        medRef,
                        mapOf(
                            "stockQty" to newStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    val subtotal = ((liveUnitPrice * orderQty) * 100.0).roundToInt() / 100.0
                    val quote = paymentRegistry.calculateQuote(subtotal, gateway)
                    val execResult = paymentRegistry.process(
                        PaymentRequest(gateway = gateway, subtotalInr = subtotal, customerName = safeCustomerName)
                    )
                    val orderRef = db.collection("orders").document()
                    val orderData = mapOf(
                        "customerUserId" to uid,
                        "customerName" to safeCustomerName,
                        "shippingAddress" to shippingAddress.trim().take(250),
                        "contactPhone" to contactPhone.trim().take(20),
                        "vendorId" to (medSnap.getString("vendorId") ?: item.sellerId),
                        "vendorOwnerUid" to (medSnap.getString("vendorOwnerUid") ?: item.sellerOwnerUid),
                        "vendorName" to (medSnap.getString("vendorName") ?: item.sellerName).take(100),
                        "medicineId" to item.medicineId,
                        "medicineName" to (medSnap.getString("name") ?: item.medicineName).take(100),
                        "quantity" to orderQty,
                        "unitPriceInr" to liveUnitPrice,
                        "gatewayFeeInr" to quote.feeInr,
                        "totalInr" to quote.totalInr,
                        "paymentGatewayCode" to gateway.code,
                        "paymentGatewayName" to gateway.displayName.take(80),
                        "paymentStatus" to execResult.paymentStatus,
                        "paymentReference" to execResult.referenceId,
                        "orderStatus" to OrderStatus.PLACED.key,
                        "trackingNote" to execResult.note.take(240),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    txn.set(orderRef, orderData)

                    val cartRef = db.collection("users").document(uid).collection("cart").document(item.medicineId)
                    txn.delete(cartRef)
                }
                cartItems.size
            }.await()

            Result.success(cartItems.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "orders")
            Result.failure(e)
        }
    }

    fun observeCustomerOrders(userId: String): Flow<List<OrderRecord>> = flow {
        emitAll(
            db.collection("orders")
                .whereEqualTo("customerUserId", userId)
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.toOrderRecord() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "orders")
        )
    }

    suspend fun cancelOrderByCustomer(orderId: String, reason: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to OrderStatus.CANCELLED.key,
                    "trackingNote" to reason.trim().take(240).ifBlank { "Cancelled by customer." },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Dual Rating & Review System (Medicines AND Sellers / Vaidhyas)
    // =========================================================================

    suspend fun submitReview(
        targetType: String,
        targetId: String,
        targetName: String,
        rating: Int,
        comment: String,
        authorName: String,
        photoUrls: List<String> = emptyList()
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("reviews").document()
        return try {
            require(targetType == REVIEW_TARGET_MEDICINE || targetType == REVIEW_TARGET_SELLER) {
                "Invalid review target"
            }
            require(rating in 1..5) { "Rating must be between 1 and 5" }
            require(comment.trim().length >= 3) { "Please write at least 3 characters" }
            val cleanPhotos = photoUrls
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.length <= 210_000 }
                .take(MAX_REVIEW_PHOTOS)
            val payload = mutableMapOf<String, Any>(
                "targetType" to targetType,
                "targetId" to targetId,
                "targetName" to targetName.trim().take(100),
                "authorUserId" to uid,
                "authorName" to authorName.trim().take(80).ifBlank { "Verified Buyer" },
                "rating" to rating.toLong(),
                "comment" to comment.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhotos.isNotEmpty()) {
                payload["photoUrls"] = cleanPhotos
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Sellers Portal (Ayurbot Sellers App — Strict Pending Moderation!)
    // =========================================================================

    fun observeMySellers(userId: String): Flow<List<Seller>> = flow {
        emitAll(
            db.collection(FIRESTORE_SELLERS_COLLECTION)
                .whereEqualTo("ownerUserId", userId)
                .snapshots()
                .map { snap -> snap.documents.map { it.toSeller() } }
                .logFirestoreErrors(userId, OperationType.LIST, FIRESTORE_SELLERS_COLLECTION)
        )
    }

    fun observeMyMedicines(userId: String): Flow<List<Medicine>> = flow {
        emitAll(
            db.collection("medicines")
                .whereEqualTo("vendorOwnerUid", userId)
                .snapshots()
                .map { snap -> snap.documents.map { it.toMedicine() } }
                .logFirestoreErrors(userId, OperationType.LIST, "medicines")
        )
    }

    fun observeSellerOrders(userId: String): Flow<List<OrderRecord>> = flow {
        emitAll(
            db.collection("orders")
                .whereEqualTo("vendorOwnerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.toOrderRecord() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "orders")
        )
    }

    suspend fun registerSeller(
        name: String,
        sellerType: String,
        specialty: String,
        region: String,
        licenseNumber: String,
        bio: String,
        imageKey: String = "clinic",
        consultationFeeInr: Double = 499.0,
        languagesSpoken: List<String> = listOf("en", "hi")
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection(FIRESTORE_SELLERS_COLLECTION).document()
        return try {
            require(name.trim().length >= 2) { "Store / Seller name required" }
            require(specialty.trim().length >= 2) { "Specialty required" }
            require(region.trim().length >= 2) { "Region required" }
            require(licenseNumber.trim().length >= 2) { "AYUSH / registration license required" }
            val safeFee = consultationFeeInr.coerceIn(0.0, 25000.0)
            val safeLangs = languagesSpoken.map { it.trim().lowercase() }.filter { it in setOf("en", "hi") }
                .distinct().ifEmpty { listOf("en", "hi") }
            val payload = mapOf(
                "ownerUserId" to uid,
                "name" to name.trim().take(100),
                "vendorType" to sellerType,
                "specialty" to specialty.trim().take(100),
                "region" to region.trim().take(80),
                "licenseNumber" to licenseNumber.trim().take(60),
                "bio" to bio.trim().take(500).ifBlank { null },
                "imageKey" to imageKey,
                "consultationFeeInr" to safeFee,
                "languagesSpoken" to safeLangs,
                "approvalStatus" to ApprovalStatus.PENDING.key,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveSellerMedicine(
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
        imageKey: String,
        disclaimerAccepted: Boolean = true
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = if (existingMedicineId.isNullOrBlank()) {
            db.collection("medicines").document()
        } else {
            db.collection("medicines").document(existingMedicineId)
        }
        return try {
            require(name.trim().length >= 2) { "Medicine name required" }
            require(description.trim().length >= 5) { "Description must be at least 5 characters" }
            require(priceInr > 0 && priceInr <= 100000) { "Enter a valid price in INR" }
            require(stockQty in 0..100000) { "Enter a valid stock count" }
            require(disclaimerAccepted) { "Please confirm the DMRA 1954 compliance declaration." }

            val dmraReport = DmraComplianceEngine.evaluateMedicineFields(
                name = name,
                description = description,
                symptoms = symptoms,
                diseases = diseases,
                usageInstructions = usageInstructions
            )
            require(!dmraReport.hasBlockingViolations) {
                "DMRA compliance violation: ${dmraReport.issues.first { it.severity == com.example.core.compliance.DmraSeverity.BLOCK }.term}"
            }

            if (existingMedicineId.isNullOrBlank()) {
                val payload = mapOf(
                    "vendorId" to seller.id,
                    "vendorOwnerUid" to uid,
                    "vendorName" to seller.name.take(100),
                    "vendorType" to seller.sellerType,
                    "name" to name.trim().take(100),
                    "brandName" to brandName.trim().take(100).ifBlank { null },
                    "category" to category,
                    "doshaSuitability" to doshaSuitability,
                    "description" to description.trim().take(600),
                    "symptoms" to symptoms.trim().take(400).ifBlank { null },
                    "diseases" to diseases.trim().take(400).ifBlank { null },
                    "usageInstructions" to usageInstructions.trim().take(400).ifBlank { null },
                    "ingredients" to ingredients.trim().take(300).ifBlank { null },
                    "dosage" to dosage.trim().take(200).ifBlank { null },
                    "priceInr" to priceInr,
                    "stockQty" to stockQty,
                    "unitLabel" to unitLabel.trim().take(30).ifBlank { "100g Jar" },
                    "imageKey" to imageKey,
                    "approvalStatus" to ApprovalStatus.PENDING.key,
                    "vendorApprovalStatus" to seller.approvalStatus,
                    "dmraStatus" to dmraReport.status.key,
                    "dmraFlaggedTerms" to dmraReport.flaggedTerms.take(10),
                    "disclaimerAccepted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to name.trim().take(100),
                    "category" to category,
                    "doshaSuitability" to doshaSuitability,
                    "description" to description.trim().take(600),
                    "priceInr" to priceInr,
                    "stockQty" to stockQty,
                    "unitLabel" to unitLabel.trim().take(30).ifBlank { "100g Jar" },
                    "imageKey" to imageKey,
                    "approvalStatus" to ApprovalStatus.PENDING.key,
                    "dmraStatus" to dmraReport.status.key,
                    "dmraFlaggedTerms" to dmraReport.flaggedTerms.take(10),
                    "disclaimerAccepted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["brandName"] = brandName.trim().take(100)
                updates["symptoms"] = symptoms.trim().take(400)
                updates["diseases"] = diseases.trim().take(400)
                updates["usageInstructions"] = usageInstructions.trim().take(400)
                if (ingredients.isNotBlank()) updates["ingredients"] = ingredients.trim().take(300)
                if (dosage.isNotBlank()) updates["dosage"] = dosage.trim().take(200)
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicine(medicineId: String): Result<Unit> {
        val path = "medicines/$medicineId"
        return try {
            requireUserId()
            db.collection("medicines").document(medicineId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderTracking(
        orderId: String,
        newStatus: OrderStatus,
        trackingNote: String,
        paymentStatus: String? = null,
        courierName: String? = null,
        trackingId: String? = null,
        dispatchNote: String? = null
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "orderStatus" to newStatus.key,
                "trackingNote" to trackingNote.trim().take(240).ifBlank { "Updated to ${newStatus.label}" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!paymentStatus.isNullOrBlank()) updates["paymentStatus"] = paymentStatus
            if (!courierName.isNullOrBlank()) updates["courierName"] = courierName.trim().take(80)
            if (!trackingId.isNullOrBlank()) updates["trackingId"] = trackingId.trim().take(80)
            if (!dispatchNote.isNullOrBlank()) updates["dispatchNote"] = dispatchNote.trim().take(240)
            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // Ayurbot 2.0: Prakriti Assessments, Tele-Consultations & E-Prescriptions
    // =========================================================================

    fun observeLatestPrakritiAssessment(userId: String): Flow<PrakritiAssessmentRecord?> = flow {
        emitAll(
            db.collection("prakriti_assessments")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.toPrakritiAssessmentRecord() }
                        .maxByOrNull { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "prakriti_assessments")
        )
    }

    suspend fun savePrakritiAssessment(
        assessment: PrakritiAssessmentRecord,
        updateProfileDosha: Boolean = true
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("prakriti_assessments").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "language" to if (assessment.language == "hi") "hi" else "en",
                "vataScore" to assessment.vataScore.coerceIn(0, 100),
                "pittaScore" to assessment.pittaScore.coerceIn(0, 100),
                "kaphaScore" to assessment.kaphaScore.coerceIn(0, 100),
                "primaryDosha" to DoshaType.fromKey(assessment.primaryDosha).key,
                "headline" to assessment.headline.trim().take(160),
                "summary" to assessment.summary.trim().take(800),
                "dailyRoutine" to assessment.dailyRoutine.map { it.trim().take(240) }.filter { it.isNotEmpty() }.take(6),
                "dietTips" to assessment.dietTips.map { it.trim().take(240) }.filter { it.isNotEmpty() }.take(6),
                "recommendedCategories" to assessment.recommendedCategories.map { it.trim().lowercase() }.take(4),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            if (updateProfileDosha) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "doshaProfile" to DoshaType.fromKey(assessment.primaryDosha).key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeCustomerConsultations(userId: String): Flow<List<ConsultationRecord>> = flow {
        emitAll(
            db.collection("consultations")
                .whereEqualTo("customerUserId", userId)
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.toConsultationRecord() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "consultations")
        )
    }

    fun observeSellerConsultations(userId: String): Flow<List<ConsultationRecord>> = flow {
        emitAll(
            db.collection("consultations")
                .whereEqualTo("vendorOwnerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.toConsultationRecord() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "consultations")
        )
    }

    suspend fun bookConsultation(
        seller: Seller,
        customerName: String,
        customerPhone: String,
        slotDate: String,
        slotTime: String,
        language: String,
        concerns: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("consultations").document()
        return try {
            require(seller.id.isNotBlank() && seller.ownerUserId.isNotBlank()) { "Please choose a verified live Vaidya." }
            require(slotDate.isNotBlank() && slotTime.isNotBlank()) { "Select a preferred date and time slot." }
            require(concerns.trim().length >= 5) { "Share a brief note about your wellness goal (min 5 chars)." }
            val safeLang = if (language.equals("hi", ignoreCase = true)) "hi" else "en"
            val payload = mapOf(
                "customerUserId" to uid,
                "customerName" to customerName.trim().take(80).ifBlank { "Ayurbot Member" },
                "customerPhone" to customerPhone.trim().take(20),
                "vendorId" to seller.id,
                "vendorOwnerUid" to seller.ownerUserId,
                "vendorName" to seller.name.trim().take(100),
                "slotDate" to slotDate.trim().take(20),
                "slotTime" to slotTime.trim().take(20),
                "language" to safeLang,
                "concerns" to concerns.trim().take(500),
                "feeInr" to seller.consultationFeeInr.coerceIn(0.0, 25000.0),
                "status" to ConsultationStatus.REQUESTED.key,
                "meetingLink" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateConsultationStatus(
        consultationId: String,
        newStatus: ConsultationStatus,
        meetingLink: String? = null
    ): Result<Unit> {
        val path = "consultations/$consultationId"
        return try {
            requireUserId()
            val cleanLink = meetingLink?.trim().orEmpty()
            if (cleanLink.isNotEmpty()) {
                require(cleanLink.startsWith("https://", ignoreCase = true) && cleanLink.length <= 250) {
                    "Enter a valid https:// video call link (Meet, Jitsi, or WhatsApp)."
                }
            }
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.key,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (meetingLink != null) {
                updates["meetingLink"] = cleanLink
            }
            db.collection("consultations").document(consultationId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCustomerPrescriptions(userId: String): Flow<List<PrescriptionRecord>> = flow {
        emitAll(
            db.collection("prescriptions")
                .whereEqualTo("customerUserId", userId)
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.toPrescriptionRecord() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "prescriptions")
        )
    }

    fun observeSellerPrescriptions(userId: String): Flow<List<PrescriptionRecord>> = flow {
        emitAll(
            db.collection("prescriptions")
                .whereEqualTo("vendorOwnerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.toPrescriptionRecord() }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "prescriptions")
        )
    }

    suspend fun createPrescription(
        consultation: ConsultationRecord,
        notes: String,
        lifestyleAdvice: String,
        items: List<PrescriptionItem>
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("prescriptions").document()
        return try {
            require(consultation.id.isNotBlank() && consultation.customerUserId.isNotBlank()) {
                "Invalid consultation reference."
            }
            require(notes.trim().length >= 3) { "Please add brief clinical or wellness notes." }
            require(items.isNotEmpty()) { "Select at least one approved medicine for the e-prescription." }

            val itemMaps = items.take(10).map { item ->
                mapOf(
                    "medicineId" to item.medicineId,
                    "medicineName" to item.medicineName.trim().take(100),
                    "vendorId" to item.sellerId.ifBlank { consultation.sellerId },
                    "vendorOwnerUid" to item.sellerOwnerUid.ifBlank { uid },
                    "vendorName" to item.sellerName.ifBlank { consultation.sellerName }.take(100),
                    "unitPriceInr" to item.unitPriceInr.coerceAtLeast(0.0),
                    "unitLabel" to item.unitLabel.take(30),
                    "imageKey" to item.imageKey.take(40),
                    "dosage" to item.dosage.trim().take(120),
                    "timing" to item.timing.trim().take(120),
                    "durationDays" to item.durationDays.coerceIn(1, 180),
                    "quantity" to item.quantity.coerceIn(1, 10)
                )
            }
            val payload = mapOf(
                "consultationId" to consultation.id,
                "customerUserId" to consultation.customerUserId,
                "customerName" to consultation.customerName.trim().take(80),
                "vendorId" to consultation.sellerId,
                "vendorOwnerUid" to uid,
                "vendorName" to consultation.sellerName.trim().take(100),
                "notes" to notes.trim().take(600),
                "lifestyleAdvice" to lifestyleAdvice.trim().take(600),
                "items" to itemMaps,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            db.collection("consultations").document(consultation.id).update(
                mapOf(
                    "status" to ConsultationStatus.COMPLETED.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addPrescriptionToCartValidated(items: List<PrescriptionItem>): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("No medicines listed in this prescription."))
        var added = 0
        var skipped = 0
        return try {
            for (item in items) {
                val medSnap = db.collection("medicines").document(item.medicineId).get().await()
                val approved = medSnap.exists() &&
                    medSnap.getString("approvalStatus") == ApprovalStatus.APPROVED.key &&
                    medSnap.getString("vendorApprovalStatus") == ApprovalStatus.APPROVED.key
                val liveStock = (medSnap.getLong("stockQty") ?: 0L).coerceAtLeast(0L)
                if (!approved || liveStock <= 0L) {
                    skipped++
                    continue
                }
                val maxAllowed = liveStock.coerceAtMost(MAX_CART_QTY_PER_ITEM.toLong()).toInt()
                val targetQty = item.quantity.coerceIn(1, maxAllowed)
                val cartRef = db.collection("users").document(uid).collection("cart").document(item.medicineId)
                val existing = cartRef.get().await()
                if (existing.exists()) {
                    val cur = (existing.getLong("quantity") ?: 0L).toInt()
                    val next = (cur + targetQty).coerceIn(1, maxAllowed)
                    cartRef.update(
                        mapOf(
                            "quantity" to next.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    cartRef.set(
                        mapOf(
                            "medicineId" to item.medicineId,
                            "medicineName" to (medSnap.getString("name") ?: item.medicineName).take(100),
                            "vendorId" to (medSnap.getString("vendorId") ?: item.sellerId),
                            "vendorOwnerUid" to (medSnap.getString("vendorOwnerUid") ?: item.sellerOwnerUid),
                            "vendorName" to (medSnap.getString("vendorName") ?: item.sellerName).take(100),
                            "unitPriceInr" to (medSnap.getDouble("priceInr") ?: item.unitPriceInr),
                            "unitLabel" to (medSnap.getString("unitLabel") ?: item.unitLabel).take(30),
                            "imageKey" to (medSnap.getString("imageKey") ?: item.imageKey).take(40),
                            "quantity" to targetQty.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                added++
            }
            val msg = buildString {
                append("Added $added prescription item(s) to cart")
                if (skipped > 0) append(" ($skipped unavailable/out of stock)")
                append(".")
            }
            Result.success(msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/cart")
            Result.failure(e)
        }
    }
}
