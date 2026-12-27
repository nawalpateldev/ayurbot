package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.core.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAPPED_ADMIN_EMAIL = "pyarinawalpatel@gmail.com"
const val LOW_STOCK_THRESHOLD = 5L
const val MAX_CART_QTY_PER_ITEM = 50
const val MAX_REVIEW_PHOTOS = 3

// Firestore wire constants — keep "vendor" values so existing collections, docs, and rules stay compatible.
const val FIRESTORE_SELLERS_COLLECTION = "vendors"
const val REVIEW_TARGET_MEDICINE = "medicine"
const val REVIEW_TARGET_SELLER = "vendor"

fun isValidPhoneNumber(raw: String): Boolean {
    val digits = raw.filter { it.isDigit() }
    return digits.length in 10..15
}

enum class UserRole(val key: String, val label: String) {
    CUSTOMER("customer", "Customer"),
    // Wire key stays "vendor" to stay compatible with deployed firestore.rules & existing user docs.
    SELLER("vendor", "Seller"),
    ADMIN("admin", "Admin");

    companion object {
        fun fromKey(raw: String?): UserRole = when {
            raw.equals("seller", ignoreCase = true) || raw.equals("vendor", ignoreCase = true) -> SELLER
            raw.equals("admin", ignoreCase = true) -> ADMIN
            else -> CUSTOMER
        }
    }
}

enum class SellerType(val key: String, val label: String) {
    VAIDHYA("vaidhya", "Vaidhya"),
    ORGANIZATION("organization", "Organization"),
    MANUFACTURER("manufacturer", "Manufacturer");

    companion object {
        fun fromKey(raw: String?): SellerType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: VAIDHYA
    }
}

enum class ApprovalStatus(val key: String, val label: String) {
    PENDING("pending", "Pending Approval"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    SUSPENDED("suspended", "Suspended");

    companion object {
        fun fromKey(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class MedicineCategory(val key: String, val label: String) {
    CHURNA("churna", "Churna"),
    RASAYANA("rasayana", "Rasayana"),
    TAILA("taila", "Taila"),
    KWATHA("kwatha", "Kwatha"),
    VATI("vati", "Vati"),
    ASAVA("asava", "Asava");

    companion object {
        fun fromKey(raw: String?): MedicineCategory =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CHURNA
    }
}

enum class DoshaType(val key: String, val label: String) {
    VATA("vata", "Vata"),
    PITTA("pitta", "Pitta"),
    KAPHA("kapha", "Kapha"),
    TRIDOSHA("tridosha", "Tridosha"),
    UNSPECIFIED("unspecified", "Unspecified");

    companion object {
        fun fromKey(raw: String?): DoshaType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: TRIDOSHA
    }
}

enum class OrderStatus(val key: String, val label: String, val stepIndex: Int) {
    PLACED("placed", "Placed", 0),
    CONFIRMED("confirmed", "Confirmed", 1),
    PACKED("packed", "Packed", 2),
    SHIPPED("shipped", "Shipped", 3),
    OUT_FOR_DELIVERY("out_for_delivery", "Out for Delivery", 4),
    DELIVERED("delivered", "Delivered", 5),
    CANCELLED("cancelled", "Cancelled", -1);

    fun canBeReviewed(): Boolean = this == DELIVERED

    companion object {
        val pipeline: List<OrderStatus> = listOf(
            PLACED, CONFIRMED, PACKED, SHIPPED, OUT_FOR_DELIVERY, DELIVERED
        )

        fun fromKey(raw: String?): OrderStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: PLACED
    }
}

enum class GatewayProviderType(val key: String, val label: String) {
    CARD_UPI("card_upi", "Cards & UPI"),
    INTERNATIONAL("international", "Global Cards"),
    WALLET("wallet", "Digital Wallet"),
    COD("cod", "Cash on Delivery"),
    BANK_TRANSFER("bank_transfer", "NetBanking / NEFT");

    companion object {
        fun fromKey(raw: String?): GatewayProviderType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CARD_UPI
    }
}

@DrawableRes
fun resolveAyurDrawable(imageKey: String?): Int = when (imageKey?.lowercase()) {
    "tonic" -> R.drawable.img_med_herbal_tonic
    "churna" -> R.drawable.img_med_churna_jar
    "clinic" -> R.drawable.img_vaidhya_clinic
    "hero" -> R.drawable.img_hero_ayurveda
    else -> R.drawable.img_med_churna_jar
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val country: String = "India",
    val pincode: String = "",
    val doshaProfile: String = DoshaType.UNSPECIFIED.key,
    val role: String = UserRole.CUSTOMER.key,
    val accountStatus: String = "active",
    val profileCompleted: Boolean = false,
    val preferredLang: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasCompleteCustomerDetails(): Boolean =
        firstName.trim().isNotEmpty() &&
            lastName.trim().isNotEmpty() &&
            isValidPhoneNumber(phone) &&
            address.trim().length >= 5 &&
            city.trim().isNotEmpty() &&
            state.trim().isNotEmpty() &&
            country.trim().isNotEmpty() &&
            pincode.trim().length >= 4

    fun formattedAddress(): String = listOfNotNull(
        address.trim().takeIf { it.isNotBlank() },
        city.trim().takeIf { it.isNotBlank() },
        state.trim().takeIf { it.isNotBlank() },
        country.trim().takeIf { it.isNotBlank() }
    ).joinToString(", ").let { base ->
        val pin = pincode.trim()
        when {
            base.isBlank() -> pin
            pin.isBlank() -> base
            else -> "$base - $pin"
        }
    }
}

data class PendingSignupDraft(
    val firstName: String = "",
    val lastName: String = "",
    val phone: String = "",
    val email: String = ""
)

@Keep
data class Seller(
    val id: String = "",
    val ownerUserId: String = "",
    val name: String = "",
    val sellerType: String = SellerType.VAIDHYA.key,
    val specialty: String = "",
    val region: String = "",
    val licenseNumber: String = "",
    val bio: String = "",
    val imageKey: String = "clinic",
    val approvalStatus: String = ApprovalStatus.PENDING.key,
    val moderationNote: String = "",
    val consultationFeeInr: Double = 499.0,
    val languagesSpoken: List<String> = listOf("en", "hi"),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class Medicine(
    val id: String = "",
    val sellerId: String = "",
    val sellerOwnerUid: String = "",
    val sellerName: String = "",
    val sellerType: String = SellerType.VAIDHYA.key,
    val name: String = "",
    val brandName: String = "",
    val category: String = MedicineCategory.CHURNA.key,
    val doshaSuitability: String = DoshaType.TRIDOSHA.key,
    val description: String = "",
    val symptoms: String = "",
    val diseases: String = "",
    val usageInstructions: String = "",
    val ingredients: String = "",
    val dosage: String = "",
    val priceInr: Double = 0.0,
    val stockQty: Long = 0L,
    val unitLabel: String = "100g Jar",
    val imageKey: String = "churna",
    val approvalStatus: String = ApprovalStatus.PENDING.key,
    val sellerApprovalStatus: String = ApprovalStatus.PENDING.key,
    val moderationNote: String = "",
    val dmraStatus: String = "screened",
    val dmraFlaggedTerms: List<String> = emptyList(),
    val disclaimerAccepted: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun isOutOfStock(): Boolean = stockQty <= 0L
    fun isLowStock(): Boolean = stockQty in 1L..LOW_STOCK_THRESHOLD
    fun maxOrderableQty(): Int = stockQty.coerceIn(0L, MAX_CART_QTY_PER_ITEM.toLong()).toInt()
}

@Keep
@IgnoreExtraProperties
data class PaymentGateway(
    @DocumentId val id: String = "",
    val code: String = "",
    val displayName: String = "",
    val providerType: String = GatewayProviderType.CARD_UPI.key,
    val enabled: Boolean = true,
    val mode: String = "sandbox",
    val merchantKeyHint: String = "",
    val feePercent: Double = 0.0,
    val instructions: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
data class OrderRecord(
    val id: String = "",
    val customerUserId: String = "",
    val customerName: String = "",
    val shippingAddress: String = "",
    val contactPhone: String = "",
    val sellerId: String = "",
    val sellerOwnerUid: String = "",
    val sellerName: String = "",
    val medicineId: String = "",
    val medicineName: String = "",
    val quantity: Long = 1L,
    val unitPriceInr: Double = 0.0,
    val gatewayFeeInr: Double = 0.0,
    val totalInr: Double = 0.0,
    val paymentGatewayCode: String = "",
    val paymentGatewayName: String = "",
    val paymentStatus: String = "pending",
    val paymentReference: String = "",
    val orderStatus: String = OrderStatus.PLACED.key,
    val trackingNote: String = "",
    val courierName: String = "",
    val trackingId: String = "",
    val dispatchNote: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun subtotalInr(): Double = unitPriceInr * quantity
}

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val targetType: String = REVIEW_TARGET_MEDICINE,
    val targetId: String = "",
    val targetName: String = "",
    val authorUserId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val photoUrls: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPhotos(): Boolean = photoUrls.isNotEmpty()
}

@Keep
data class CartItem(
    val id: String = "",
    val medicineId: String = "",
    val medicineName: String = "",
    val sellerId: String = "",
    val sellerOwnerUid: String = "",
    val sellerName: String = "",
    val unitPriceInr: Double = 0.0,
    val unitLabel: String = "",
    val imageKey: String = "churna",
    val quantity: Long = 1L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val medicineId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class RatingSummary(
    val average: Double = 0.0,
    val count: Int = 0
)

fun List<Review>.ratingFor(targetType: String, targetId: String): RatingSummary {
    val matching = filter { it.targetType == targetType && it.targetId == targetId }
    if (matching.isEmpty()) return RatingSummary()
    return RatingSummary(
        average = matching.map { it.rating.toDouble() }.average(),
        count = matching.size
    )
}

enum class ConsultationStatus(val key: String, val label: String) {
    REQUESTED("requested", "Requested"),
    CONFIRMED("confirmed", "Confirmed"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromKey(raw: String?): ConsultationStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: REQUESTED
    }
}

@Keep
data class ConsultationRecord(
    val id: String = "",
    val customerUserId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val sellerId: String = "",
    val sellerOwnerUid: String = "",
    val sellerName: String = "",
    val slotDate: String = "",
    val slotTime: String = "",
    val language: String = "en",
    val concerns: String = "",
    val feeInr: Double = 499.0,
    val status: String = ConsultationStatus.REQUESTED.key,
    val meetingLink: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class PrescriptionItem(
    val medicineId: String = "",
    val medicineName: String = "",
    val sellerId: String = "",
    val sellerOwnerUid: String = "",
    val sellerName: String = "",
    val unitPriceInr: Double = 0.0,
    val unitLabel: String = "",
    val imageKey: String = "churna",
    val dosage: String = "",
    val timing: String = "",
    val durationDays: Int = 30,
    val quantity: Int = 1
)

@Keep
data class PrescriptionRecord(
    val id: String = "",
    val consultationId: String = "",
    val customerUserId: String = "",
    val customerName: String = "",
    val sellerId: String = "",
    val sellerOwnerUid: String = "",
    val sellerName: String = "",
    val notes: String = "",
    val lifestyleAdvice: String = "",
    val items: List<PrescriptionItem> = emptyList(),
    val createdAt: Timestamp? = null
)

@Keep
data class PrakritiAssessmentRecord(
    val id: String = "",
    val userId: String = "",
    val language: String = "en",
    val vataScore: Int = 33,
    val pittaScore: Int = 33,
    val kaphaScore: Int = 34,
    val primaryDosha: String = DoshaType.TRIDOSHA.key,
    val headline: String = "",
    val summary: String = "",
    val dailyRoutine: List<String> = emptyList(),
    val dietTips: List<String> = emptyList(),
    val recommendedCategories: List<String> = emptyList(),
    val createdAt: Timestamp? = null
)
