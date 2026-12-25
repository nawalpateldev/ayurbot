package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ApprovalStatus
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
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
import com.example.data.model.MAX_CART_QTY_PER_ITEM
import com.example.data.model.MAX_REVIEW_PHOTOS
import com.example.data.model.WishlistItem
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
                preferredRole == UserRole.VENDOR -> UserRole.VENDOR.key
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

    // =========================================================================
    // Storefront Observers (Publicly Readable — ONLY Approved Listings!)
    // =========================================================================

    fun observeApprovedVendors(userId: String? = null): Flow<List<Vendor>> = flow {
        emitAll(
            db.collection("vendors")
                .whereEqualTo("approvalStatus", ApprovalStatus.APPROVED.key)
                .snapshots()
                .map { snap -> snap.toObjects(Vendor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, "vendors")
        )
    }

    fun observeApprovedMedicines(userId: String? = null): Flow<List<Medicine>> = flow {
        emitAll(
            db.collection("medicines")
                .whereEqualTo("approvalStatus", ApprovalStatus.APPROVED.key)
                .whereEqualTo("vendorApprovalStatus", ApprovalStatus.APPROVED.key)
                .snapshots()
                .map { snap -> snap.toObjects(Medicine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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
    // Customer Cart & Multi-Vendor Orders (Live Stock Checks + Atomic Txn)
    // =========================================================================

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val path = "users/$userId/cart"
        emitAll(
            db.collection("users").document(userId).collection("cart")
                .snapshots()
                .map { snap -> snap.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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
            val liveVendorApproval = medSnap.getString("vendorApprovalStatus") ?: ApprovalStatus.PENDING.key
            require(liveApproval == ApprovalStatus.APPROVED.key && liveVendorApproval == ApprovalStatus.APPROVED.key) {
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
                    "vendorId" to (medSnap.getString("vendorId") ?: medicine.vendorId),
                    "vendorOwnerUid" to (medSnap.getString("vendorOwnerUid") ?: medicine.vendorOwnerUid),
                    "vendorName" to (medSnap.getString("vendorName") ?: medicine.vendorName).take(100),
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
                            "vendorId" to (medSnap.getString("vendorId") ?: item.vendorId),
                            "vendorOwnerUid" to (medSnap.getString("vendorOwnerUid") ?: item.vendorOwnerUid),
                            "vendorName" to (medSnap.getString("vendorName") ?: item.vendorName).take(100),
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

            // Atomic transaction: verify live approval & stock, decrement stockQty, create orders, clear cart
            db.runTransaction { txn ->
                val medSnapshots = cartItems.associate { item ->
                    val ref = db.collection("medicines").document(item.medicineId)
                    item.medicineId to (ref to txn.get(ref))
                }

                // Validate all lines BEFORE writing anything so partial failure never occurs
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

                // Commit decrements, orders, and cart deletions atomically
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
                        "vendorId" to (medSnap.getString("vendorId") ?: item.vendorId),
                        "vendorOwnerUid" to (medSnap.getString("vendorOwnerUid") ?: item.vendorOwnerUid),
                        "vendorName" to (medSnap.getString("vendorName") ?: item.vendorName).take(100),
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
                    snap.toObjects(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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
    // Dual Rating & Review System (Medicines AND Vaidhyas/Organizations)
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
            require(targetType == "medicine" || targetType == "vendor") { "Invalid review target" }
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
    // Vendor / Vaidhya / Organization Portal (Strict Pending Moderation!)
    // =========================================================================

    fun observeMyVendors(userId: String): Flow<List<Vendor>> = flow {
        emitAll(
            db.collection("vendors")
                .whereEqualTo("ownerUserId", userId)
                .snapshots()
                .map { snap -> snap.toObjects(Vendor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, "vendors")
        )
    }

    fun observeMyMedicines(userId: String): Flow<List<Medicine>> = flow {
        emitAll(
            db.collection("medicines")
                .whereEqualTo("vendorOwnerUid", userId)
                .snapshots()
                .map { snap -> snap.toObjects(Medicine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, "medicines")
        )
    }

    fun observeVendorOrders(userId: String): Flow<List<OrderRecord>> = flow {
        emitAll(
            db.collection("orders")
                .whereEqualTo("vendorOwnerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "orders")
        )
    }

    suspend fun registerVendor(
        name: String,
        vendorType: String,
        specialty: String,
        region: String,
        licenseNumber: String,
        bio: String,
        imageKey: String = "clinic"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("vendors").document()
        return try {
            require(name.trim().length >= 2) { "Store/Vaidhya name required" }
            require(specialty.trim().length >= 2) { "Specialty required" }
            require(region.trim().length >= 2) { "Region required" }
            require(licenseNumber.trim().length >= 2) { "AYUSH / registration license required" }
            val payload = mapOf(
                "ownerUserId" to uid,
                "name" to name.trim().take(100),
                "vendorType" to vendorType,
                "specialty" to specialty.trim().take(100),
                "region" to region.trim().take(80),
                "licenseNumber" to licenseNumber.trim().take(60),
                "bio" to bio.trim().take(500).ifBlank { null },
                "imageKey" to imageKey,
                // Always starts in pending moderation until admin approves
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

    suspend fun saveVendorMedicine(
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

            if (existingMedicineId.isNullOrBlank()) {
                val payload = mapOf(
                    "vendorId" to vendor.id,
                    "vendorOwnerUid" to uid,
                    "vendorName" to vendor.name.take(100),
                    "vendorType" to vendor.vendorType,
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
                    // Newly added medicines strictly start pending admin approval
                    "approvalStatus" to ApprovalStatus.PENDING.key,
                    "vendorApprovalStatus" to vendor.approvalStatus,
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
                    // Any vendor edit returns medicine to pending for admin re-approval
                    "approvalStatus" to ApprovalStatus.PENDING.key,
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
    // Admin Moderation, Analytics, User Directory & Dynamic Gateway Config
    // =========================================================================

    fun observeAllVendorsAdmin(userId: String): Flow<List<Vendor>> = flow {
        emitAll(
            db.collection("vendors")
                .snapshots()
                .map { snap -> snap.toObjects(Vendor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, "vendors")
        )
    }

    fun observeAllMedicinesAdmin(userId: String): Flow<List<Medicine>> = flow {
        emitAll(
            db.collection("medicines")
                .snapshots()
                .map { snap -> snap.toObjects(Medicine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, "medicines")
        )
    }

    fun observeAllOrdersAdmin(userId: String): Flow<List<OrderRecord>> = flow {
        emitAll(
            db.collection("orders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "orders")
        )
    }

    fun observeAllUsersAdmin(userId: String): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, "users")
        )
    }

    fun observeAllGatewaysAdmin(userId: String): Flow<List<PaymentGateway>> = flow {
        emitAll(
            db.collection("payment_gateways")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentGateway::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "payment_gateways")
        )
    }

    /**
     * Atomically updates a vendor's approvalStatus AND propagates `vendorApprovalStatus`
     * to every medicine belonging to that vendor so unapproved/suspended vendor medicines
     * disappear instantly from the customer storefront.
     */
    suspend fun moderateVendor(vendorId: String, status: ApprovalStatus): Result<Unit> {
        val path = "vendors/$vendorId"
        return try {
            requireUserId()
            val batch = db.batch()
            val vendorRef = db.collection("vendors").document(vendorId)
            batch.update(
                vendorRef,
                mapOf(
                    "approvalStatus" to status.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val medsSnap = db.collection("medicines")
                .whereEqualTo("vendorId", vendorId)
                .get()
                .await()
            for (doc in medsSnap.documents) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "vendorApprovalStatus" to status.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun moderateMedicine(
        medicineId: String,
        status: ApprovalStatus,
        vendorStatus: ApprovalStatus? = null
    ): Result<Unit> {
        val path = "medicines/$medicineId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "approvalStatus" to status.key,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (vendorStatus != null) {
                updates["vendorApprovalStatus"] = vendorStatus.key
            }
            db.collection("medicines").document(medicineId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserAccountStatus(targetUserId: String, accountStatus: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "accountStatus" to accountStatus,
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

    suspend fun savePaymentGateway(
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
    ): Result<Unit> {
        val normalizedCode = code.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_")
        val docRef = if (existingId.isNullOrBlank()) {
            db.collection("payment_gateways").document("gw_$normalizedCode")
        } else {
            db.collection("payment_gateways").document(existingId)
        }
        return try {
            requireUserId()
            require(normalizedCode.length >= 2) { "Gateway code must have at least 2 letters/digits" }
            require(displayName.trim().length >= 2) { "Display name required" }
            require(feePercent in 0.0..15.0) { "Fee % must be between 0 and 15" }

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "code" to normalizedCode.take(40),
                    "displayName" to displayName.trim().take(80),
                    "providerType" to providerType,
                    "enabled" to enabled,
                    "mode" to mode,
                    "merchantKeyHint" to merchantKeyHint.trim().take(80).ifBlank { null },
                    "feePercent" to feePercent,
                    "instructions" to instructions.trim().take(200).ifBlank { null },
                    "sortOrder" to sortOrder.coerceIn(0L, 100L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "code" to normalizedCode.take(40),
                    "displayName" to displayName.trim().take(80),
                    "providerType" to providerType,
                    "enabled" to enabled,
                    "mode" to mode,
                    "feePercent" to feePercent,
                    "sortOrder" to sortOrder.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (merchantKeyHint.isNotBlank()) updates["merchantKeyHint"] = merchantKeyHint.trim().take(80)
                if (instructions.isNotBlank()) updates["instructions"] = instructions.trim().take(200)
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

    suspend fun togglePaymentGateway(gatewayId: String, enabled: Boolean): Result<Unit> {
        val path = "payment_gateways/$gatewayId"
        return try {
            requireUserId()
            db.collection("payment_gateways").document(gatewayId).update(
                mapOf(
                    "enabled" to enabled,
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

    suspend fun deletePaymentGateway(gatewayId: String): Result<Unit> {
        val path = "payment_gateways/$gatewayId"
        return try {
            requireUserId()
            db.collection("payment_gateways").document(gatewayId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * One-tap Admin action to seed authentic regional Ayurvedic Vaidhyas, approved + pending
     * medicines (to demonstrate the moderation queue live), configurable payment gateways, and
     * initial dual reviews directly into Firestore.
     */
    suspend fun seedStarterMarketplace(): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val batch = db.batch()
            val ts = FieldValue.serverTimestamp()

            // Vendors (2 approved + 1 pending awaiting moderation)
            val vendors = listOf(
                "vendor_kottakkal_vaidya" to mapOf(
                    "ownerUserId" to adminUid,
                    "name" to "Vaidhya Madhavan Nair",
                    "vendorType" to "vaidhya",
                    "specialty" to "Rasayana & Panchakarma",
                    "region" to "Thrissur, Kerala",
                    "licenseNumber" to "AYUSH-KL-2014-882",
                    "bio" to "Fourth-generation classical Ashtangahridaya physician preparing small-batch decoctions and medicated oils.",
                    "imageKey" to "clinic",
                    "approvalStatus" to "approved",
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "vendor_himalayan_sangha" to mapOf(
                    "ownerUserId" to adminUid,
                    "name" to "Devbhoomi Herbals Co-op",
                    "vendorType" to "organization",
                    "specialty" to "Mountain Botanicals & Churnas",
                    "region" to "Rishikesh, Uttarakhand",
                    "licenseNumber" to "AYUSH-UK-2019-415",
                    "bio" to "Community-owned grower collective cultivating wild-harvested Ashwagandha, Brahmi, and Himalayan Amla.",
                    "imageKey" to "hero",
                    "approvalStatus" to "approved",
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "vendor_jaipur_rasashala" to mapOf(
                    "ownerUserId" to adminUid,
                    "name" to "Suryavanshi Rasashala",
                    "vendorType" to "manufacturer",
                    "specialty" to "Classical Vati & Asava",
                    "region" to "Jaipur, Rajasthan",
                    "licenseNumber" to "GMP-RJ-2025-119",
                    "bio" to "GMP-certified Ayurvedic manufacturer awaiting admin verification to list heritage formulations.",
                    "imageKey" to "churna",
                    "approvalStatus" to "pending",
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
            for ((id, data) in vendors) {
                batch.set(db.collection("vendors").document(id), data)
            }

            // Medicines (4 approved from approved vendors + 2 pending awaiting admin moderation)
            val medicines = listOf(
                "med_ashwagandha_rasayana" to mapOf(
                    "vendorId" to "vendor_himalayan_sangha",
                    "vendorOwnerUid" to adminUid,
                    "vendorName" to "Devbhoomi Herbals Co-op",
                    "vendorType" to "organization",
                    "name" to "Ashwagandha Rasayana",
                    "brandName" to "Devbhoomi Pure",
                    "category" to "rasayana",
                    "doshaSuitability" to "vata",
                    "description" to "Single-origin Nagori Ashwagandha root blended with organic jaggery and warming spices for calm vitality and restorative sleep.",
                    "symptoms" to "stress, anxiety, fatigue, sleeplessness, low energy, weakness",
                    "diseases" to "insomnia, chronic stress, adrenal fatigue, mild anxiety",
                    "usageInstructions" to "Used for stress relief, deeper sleep quality, stamina recovery, and calming aggravated Vata.",
                    "ingredients" to "Withania somnifera root, Amla, Cardamom, Black Pepper",
                    "dosage" to "1 tsp with warm milk before bedtime",
                    "priceInr" to 540.0,
                    "stockQty" to 42L,
                    "unitLabel" to "200g Amber Jar",
                    "imageKey" to "churna",
                    "approvalStatus" to "approved",
                    "vendorApprovalStatus" to "approved",
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "med_kumkumadi_taila" to mapOf(
                    "vendorId" to "vendor_kottakkal_vaidya",
                    "vendorOwnerUid" to adminUid,
                    "vendorName" to "Vaidhya Madhavan Nair",
                    "vendorType" to "vaidhya",
                    "name" to "Kumkumadi Taila Elixir",
                    "brandName" to "Nair Classical",
                    "category" to "taila",
                    "doshaSuitability" to "pitta",
                    "description" to "Slow-infused Kashmiri saffron, red sandalwood, and vetiver facial oil crafted in traditional bronze vessels.",
                    "symptoms" to "dull skin, dark spots, pigmentation, uneven tone, dryness",
                    "diseases" to "hyperpigmentation, blemishes, dry skin, premature aging",
                    "usageInstructions" to "Nightly facial oil used for glowing skin, reducing dark spots, and soothing redness.",
                    "ingredients" to "Crocus sativus, Santalum album, Manjistha, Sesame Oil",
                    "dosage" to "2–3 drops gently massaged at dusk",
                    "priceInr" to 1290.0,
                    "stockQty" to 18L,
                    "unitLabel" to "30ml Dropper Bottle",
                    "imageKey" to "tonic",
                    "approvalStatus" to "approved",
                    "vendorApprovalStatus" to "approved",
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "med_triphala_churna" to mapOf(
                    "vendorId" to "vendor_himalayan_sangha",
                    "vendorOwnerUid" to adminUid,
                    "vendorName" to "Devbhoomi Herbals Co-op",
                    "vendorType" to "organization",
                    "name" to "Organic Triphala Churna",
                    "brandName" to "Devbhoomi Pure",
                    "category" to "churna",
                    "doshaSuitability" to "tridosha",
                    "description" to "Balanced equal-ratio blend of sun-dried Amalaki, Bibhitaki, and Haritaki supporting gentle digestion and clarity.",
                    "symptoms" to "constipation, bloating, acidity, gas, sluggish digestion, eye strain",
                    "diseases" to "chronic constipation, indigestion, acidity, irritable bowel",
                    "usageInstructions" to "Daily herbal powder used for bowel cleansing, gentle digestion relief, and gut balance.",
                    "ingredients" to "Amalaki, Bibhitaki, Haritaki",
                    "dosage" to "1/2 tsp in warm water at night",
                    "priceInr" to 285.0,
                    "stockQty" to 90L,
                    "unitLabel" to "150g Glass Jar",
                    "imageKey" to "churna",
                    "approvalStatus" to "approved",
                    "vendorApprovalStatus" to "approved",
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "med_brahmi_kwatha" to mapOf(
                    "vendorId" to "vendor_kottakkal_vaidya",
                    "vendorOwnerUid" to adminUid,
                    "vendorName" to "Vaidhya Madhavan Nair",
                    "vendorType" to "vaidhya",
                    "name" to "Brahmi Shankhapushpi Tonic",
                    "brandName" to "Nair Classical",
                    "category" to "asava",
                    "doshaSuitability" to "pitta",
                    "description" to "Cooling herbal liquid tonic formulated to support memory retention, mindful focus, and mental serenity.",
                    "symptoms" to "poor memory, lack of focus, brain fog, headache, mental fatigue",
                    "diseases" to "migraine, mental stress, cognitive fatigue, insomnia",
                    "usageInstructions" to "Taken twice daily to calm the mind, sharpen memory, and relieve study or work stress.",
                    "ingredients" to "Bacopa monnieri, Shankhapushpi, Tulsi, Licorice",
                    "dosage" to "15ml diluted with warm water twice daily",
                    "priceInr" to 460.0,
                    "stockQty" to 34L,
                    "unitLabel" to "200ml Glass Bottle",
                    "imageKey" to "tonic",
                    "approvalStatus" to "approved",
                    "vendorApprovalStatus" to "approved",
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "med_tulsi_giloy_kwatha" to mapOf(
                    "vendorId" to "vendor_kottakkal_vaidya",
                    "vendorOwnerUid" to adminUid,
                    "vendorName" to "Vaidhya Madhavan Nair",
                    "vendorType" to "vaidhya",
                    "name" to "Tulsi Giloy Seasonal Kwatha",
                    "brandName" to "Nair Classical",
                    "category" to "kwatha",
                    "doshaSuitability" to "kapha",
                    "description" to "Newly submitted seasonal immunity decoction pending admin quality verification before going live.",
                    "symptoms" to "cough, cold, fever, sore throat, congestion, low immunity",
                    "diseases" to "seasonal flu, viral fever, bronchitis, allergic cold",
                    "usageInstructions" to "Warm decoction used to boost immunity and ease seasonal cough and congestion.",
                    "ingredients" to "Guduchi stem, Rama Tulsi, Dry Ginger, Mulethi",
                    "dosage" to "10ml with warm water each morning",
                    "priceInr" to 390.0,
                    "stockQty" to 50L,
                    "unitLabel" to "250ml Bottle",
                    "imageKey" to "tonic",
                    "approvalStatus" to "pending",
                    "vendorApprovalStatus" to "approved",
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "med_kanchanara_vati" to mapOf(
                    "vendorId" to "vendor_jaipur_rasashala",
                    "vendorOwnerUid" to adminUid,
                    "vendorName" to "Suryavanshi Rasashala",
                    "vendorType" to "manufacturer",
                    "name" to "Kanchanara Guggulu Vati",
                    "brandName" to "Suryavanshi",
                    "category" to "vati",
                    "doshaSuitability" to "kapha",
                    "description" to "Classical tablet preparation from a pending manufacturer awaiting both vendor and medicine approval.",
                    "symptoms" to "swelling, neck stiffness, sluggish metabolism, weight gain",
                    "diseases" to "thyroid imbalance, goiter, lipoma, lymphatic congestion",
                    "usageInstructions" to "Taken after meals with lukewarm water to support thyroid and lymphatic health.",
                    "ingredients" to "Bauhinia variegata, Purified Guggulu, Trikatu",
                    "dosage" to "2 tablets after meals with lukewarm water",
                    "priceInr" to 340.0,
                    "stockQty" to 60L,
                    "unitLabel" to "60 Tablets",
                    "imageKey" to "churna",
                    "approvalStatus" to "pending",
                    "vendorApprovalStatus" to "pending",
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
            for ((id, data) in medicines) {
                batch.set(db.collection("medicines").document(id), data)
            }

            // Configurable Payment Gateways (Admin can plug in, toggle, or remove live!)
            val gateways = listOf(
                "gw_razorpay" to mapOf(
                    "code" to "razorpay",
                    "displayName" to "Razorpay UPI & Cards",
                    "providerType" to "card_upi",
                    "enabled" to true,
                    "mode" to "sandbox",
                    "merchantKeyHint" to "rzp_test_••••91a",
                    "feePercent" to 1.5,
                    "instructions" to "Instant checkout via GPay, PhonePe, RuPay, Visa & Mastercard.",
                    "sortOrder" to 1L,
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "gw_stripe" to mapOf(
                    "code" to "stripe",
                    "displayName" to "Stripe Global Payments",
                    "providerType" to "international",
                    "enabled" to true,
                    "mode" to "sandbox",
                    "merchantKeyHint" to "pk_test_••••4x8",
                    "feePercent" to 2.9,
                    "instructions" to "Secure multi-currency cards for international Ayurvedic orders.",
                    "sortOrder" to 2L,
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "gw_cod" to mapOf(
                    "code" to "cod",
                    "displayName" to "Cash on Delivery",
                    "providerType" to "cod",
                    "enabled" to true,
                    "mode" to "live",
                    "merchantKeyHint" to "local_courier",
                    "feePercent" to 0.0,
                    "instructions" to "Pay via cash or QR scanner when your parcel arrives.",
                    "sortOrder" to 3L,
                    "createdAt" to ts,
                    "updatedAt" to ts
                ),
                "gw_phonepe" to mapOf(
                    "code" to "phonepe",
                    "displayName" to "PhonePe Business UPI",
                    "providerType" to "wallet",
                    "enabled" to false,
                    "mode" to "sandbox",
                    "merchantKeyHint" to "pp_merch_••••2k",
                    "feePercent" to 0.8,
                    "instructions" to "Disabled standby gateway — enable anytime from Admin config.",
                    "sortOrder" to 4L,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
            for ((id, data) in gateways) {
                batch.set(db.collection("payment_gateways").document(id), data)
            }

            // Starter dual reviews (medicine + vendor)
            batch.set(
                db.collection("reviews").document("rev_seed_med_1"),
                mapOf(
                    "targetType" to "medicine",
                    "targetId" to "med_ashwagandha_rasayana",
                    "targetName" to "Ashwagandha Rasayana",
                    "authorUserId" to adminUid,
                    "authorName" to "Kavya Menon",
                    "rating" to 5L,
                    "comment" to "Warm earthy aroma and noticeably deeper rest within two weeks.",
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
            batch.set(
                db.collection("reviews").document("rev_seed_vendor_1"),
                mapOf(
                    "targetType" to "vendor",
                    "targetId" to "vendor_kottakkal_vaidya",
                    "targetName" to "Vaidhya Madhavan Nair",
                    "authorUserId" to adminUid,
                    "authorName" to "Rohan Deshmukh",
                    "rating" to 5L,
                    "comment" to "Authentic glass packaging, batch certificate included, and prompt dispatch.",
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seed_marketplace")
            Result.failure(e)
        }
    }
}
