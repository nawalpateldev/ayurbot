package com.example.data.sample

import com.example.data.model.ApprovalStatus
import com.example.data.model.ConsultationRecord
import com.example.data.model.ConsultationStatus
import com.example.data.model.DoshaType
import com.example.data.model.GatewayProviderType
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.PaymentGateway
import com.example.data.model.PrescriptionItem
import com.example.data.model.PrescriptionRecord
import com.example.data.model.REVIEW_TARGET_MEDICINE
import com.example.data.model.REVIEW_TARGET_SELLER
import com.example.data.model.Review
import com.example.data.model.Seller
import com.example.data.model.SellerType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole

/**
 * Curated sample dataset (users, approved sellers, medicines, dual reviews, and payment gateways)
 * used as an automatic empty-catalog preview fallback until live Firestore records or
 * `ayurbot-backend` Laravel seeders populate the database.
 */
object AyurbotSampleData {

    fun isSampleId(id: String): Boolean = id.startsWith("sample_")

    val sampleUsers: List<UserProfile> = listOf(
        UserProfile(
            id = "sample_user_cust_1",
            userId = "sample_user_cust_1",
            displayName = "Aarav Sharma",
            firstName = "Aarav",
            lastName = "Sharma",
            email = "aarav.sharma@example.com",
            phone = "9876543210",
            address = "14 MG Road, Indiranagar",
            city = "Bengaluru",
            state = "Karnataka",
            country = "India",
            pincode = "560038",
            doshaProfile = DoshaType.PITTA.key,
            role = UserRole.CUSTOMER.key,
            profileCompleted = true
        ),
        UserProfile(
            id = "sample_user_cust_2",
            userId = "sample_user_cust_2",
            displayName = "Priya Nair",
            firstName = "Priya",
            lastName = "Nair",
            email = "priya.nair@example.com",
            phone = "9820112233",
            address = "42 Bandra West, Linking Road",
            city = "Mumbai",
            state = "Maharashtra",
            country = "India",
            pincode = "400050",
            doshaProfile = DoshaType.VATA.key,
            role = UserRole.CUSTOMER.key,
            profileCompleted = true
        ),
        UserProfile(
            id = "sample_user_seller_1",
            userId = "sample_user_seller_1",
            displayName = "Dr. Rajesh Joshi",
            firstName = "Rajesh",
            lastName = "Joshi",
            email = "dr.joshi@example.com",
            phone = "9414001122",
            address = "78 Civil Lines",
            city = "Jaipur",
            state = "Rajasthan",
            country = "India",
            pincode = "302006",
            doshaProfile = DoshaType.TRIDOSHA.key,
            role = UserRole.SELLER.key,
            profileCompleted = true
        ),
        UserProfile(
            id = "sample_user_seller_2",
            userId = "sample_user_seller_2",
            displayName = "Meera Iyer",
            firstName = "Meera",
            lastName = "Iyer",
            email = "meera.iyer@example.com",
            phone = "9447112244",
            address = "19 Kozhikode Road",
            city = "Kottakkal",
            state = "Kerala",
            country = "India",
            pincode = "676503",
            doshaProfile = DoshaType.KAPHA.key,
            role = UserRole.SELLER.key,
            profileCompleted = true
        )
    )

    val sampleSellers: List<Seller> = listOf(
        Seller(
            id = "sample_seller_kottakkal",
            ownerUserId = "sample_user_seller_2",
            name = "Kottakkal Heritage Vaidyasala",
            sellerType = SellerType.ORGANIZATION.key,
            specialty = "Classical Kerala Churnas & Kwathas",
            region = "Kottakkal, Kerala",
            licenseNumber = "AYUSH-KL-1984-221",
            bio = "Fourth-generation Kerala Ayurvedic pharmacy crafting small-batch decoctions and herbal powders under GMP standards.",
            imageKey = "clinic",
            approvalStatus = ApprovalStatus.APPROVED.key
        ),
        Seller(
            id = "sample_seller_joshi",
            ownerUserId = "sample_user_seller_1",
            name = "Dr. Rajesh Joshi Ayurvedalaya",
            sellerType = SellerType.VAIDHYA.key,
            specialty = "Joint Care, Digestion & Immunity",
            region = "Jaipur, Rajasthan",
            licenseNumber = "AYUSH-RJ-2009-440",
            bio = "BAMS, MD (Ayurveda) clinic specializing in classical Rasayana formulations for chronic joint pain and gut balance.",
            imageKey = "clinic",
            approvalStatus = ApprovalStatus.APPROVED.key
        ),
        Seller(
            id = "sample_seller_himalaya_lab",
            ownerUserId = "sample_user_seller_1",
            name = "Rishikesh Botanical Rasayana Lab",
            sellerType = SellerType.MANUFACTURER.key,
            specialty = "Adaptogens, Stress & Sleep Balance",
            region = "Rishikesh, Uttarakhand",
            licenseNumber = "GMP-UK-2016-892",
            bio = "High-altitude sourced organic Ashwagandha, Brahmi, and Shilajit extracts lab-tested for purity and potency.",
            imageKey = "clinic",
            approvalStatus = ApprovalStatus.APPROVED.key
        ),
        Seller(
            id = "sample_seller_narmada",
            ownerUserId = "sample_user_seller_2",
            name = "Narmada Herbal Pharmacy",
            sellerType = SellerType.ORGANIZATION.key,
            specialty = "Skin Radiance, Liver & Respiratory Care",
            region = "Indore, Madhya Pradesh",
            licenseNumber = "AYUSH-MP-2013-517",
            bio = "Authentic botanical oils, tonics, and vati tablets prepared with sustainably harvested central Indian herbs.",
            imageKey = "clinic",
            approvalStatus = ApprovalStatus.APPROVED.key
        )
    )

    val sampleMedicines: List<Medicine> = listOf(
        Medicine(
            id = "sample_med_triphala",
            sellerId = "sample_seller_kottakkal",
            sellerOwnerUid = "sample_user_seller_2",
            sellerName = "Kottakkal Heritage Vaidyasala",
            sellerType = SellerType.ORGANIZATION.key,
            name = "Classical Triphala Churna",
            brandName = "Kottakkal Pure",
            category = MedicineCategory.CHURNA.key,
            doshaSuitability = DoshaType.TRIDOSHA.key,
            description = "Gentle daily detoxifying blend of Amalaki, Bibhitaki, and Haritaki supporting smooth digestion and gut flora.",
            symptoms = "constipation, bloating, acidity, sluggish digestion, gas",
            diseases = "indigestion, irritable bowel, mild hyperacidity",
            usageInstructions = "Take with warm water before bedtime for gentle overnight bowel cleansing and metabolic balance.",
            ingredients = "Amalaki, Bibhitaki, Haritaki",
            dosage = "1 tsp (3-5g) with warm water at night",
            priceInr = 285.0,
            stockQty = 34L,
            unitLabel = "150g Glass Jar",
            imageKey = "churna",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_ashwagandha",
            sellerId = "sample_seller_himalaya_lab",
            sellerOwnerUid = "sample_user_seller_1",
            sellerName = "Rishikesh Botanical Rasayana Lab",
            sellerType = SellerType.MANUFACTURER.key,
            name = "KSM-66 Ashwagandha Rasayana",
            brandName = "Rishikesh Botanicals",
            category = MedicineCategory.RASAYANA.key,
            doshaSuitability = DoshaType.VATA.key,
            description = "Potent full-spectrum root extract that helps reduce cortisol, restore restful sleep, and boost daily stamina.",
            symptoms = "stress, anxiety, fatigue, insomnia, low energy, poor sleep",
            diseases = "chronic fatigue, sleep disorder, adrenal stress",
            usageInstructions = "Consume after dinner with warm milk or water to calm the nervous system and improve recovery.",
            ingredients = "Organic Withania somnifera Root Extract",
            dosage = "1/2 tsp or 1 scoop daily after dinner",
            priceInr = 540.0,
            stockQty = 4L,
            unitLabel = "120g Amber Jar",
            imageKey = "churna",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_mahanarayan",
            sellerId = "sample_seller_joshi",
            sellerOwnerUid = "sample_user_seller_1",
            sellerName = "Dr. Rajesh Joshi Ayurvedalaya",
            sellerType = SellerType.VAIDHYA.key,
            name = "Mahanarayan Joint Relief Taila",
            brandName = "Joshi Ayurvedalaya",
            category = MedicineCategory.TAILA.key,
            doshaSuitability = DoshaType.VATA.key,
            description = "Slow-infused sesame herbal oil containing 28 classical botanicals for soothing stiff knees, backaches, and muscles.",
            symptoms = "joint pain, knee pain, backache, stiffness, muscle soreness",
            diseases = "arthritis, osteoarthritis, sciatica, spondylitis",
            usageInstructions = "Warm gently and massage onto affected joints in circular motions 20 minutes before a warm bath.",
            ingredients = "Ashwagandha, Bala, Shatavari, Dashamoola, Sesame Oil",
            dosage = "Apply externally twice daily",
            priceInr = 460.0,
            stockQty = 19L,
            unitLabel = "200ml Glass Bottle",
            imageKey = "tonic",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_tulsi_kwatha",
            sellerId = "sample_seller_narmada",
            sellerOwnerUid = "sample_user_seller_2",
            sellerName = "Narmada Herbal Pharmacy",
            sellerType = SellerType.ORGANIZATION.key,
            name = "Tulsi Giloy Immunity Kwatha",
            brandName = "Narmada Pure",
            category = MedicineCategory.KWATHA.key,
            doshaSuitability = DoshaType.KAPHA.key,
            description = "Concentrated herbal decoction brewed with Rama Tulsi, Giloy stem, and black pepper for respiratory comfort.",
            symptoms = "cough, cold, sore throat, congestion, low immunity, fever",
            diseases = "bronchitis, allergic rhinitis, seasonal flu",
            usageInstructions = "Dilute in warm water and sip slowly morning and evening during seasonal changes.",
            ingredients = "Tulsi, Giloy, Mulethi, Kali Mirch, Ginger",
            dosage = "15ml diluted in 50ml warm water twice daily",
            priceInr = 320.0,
            stockQty = 28L,
            unitLabel = "250ml Bottle",
            imageKey = "tonic",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_brahmi_vati",
            sellerId = "sample_seller_himalaya_lab",
            sellerOwnerUid = "sample_user_seller_1",
            sellerName = "Rishikesh Botanical Rasayana Lab",
            sellerType = SellerType.MANUFACTURER.key,
            name = "Brahmi Shankhpushpi Vati",
            brandName = "Rishikesh Botanicals",
            category = MedicineCategory.VATI.key,
            doshaSuitability = DoshaType.PITTA.key,
            description = "Traditional cognitive support tablets formulated to sharpen focus, memory recall, and calm mental restlessness.",
            symptoms = "headache, brain fog, poor focus, anxiety, restlessness",
            diseases = "migraine, insomnia, tension headache",
            usageInstructions = "Take with water after meals to nourish mental clarity without causing daytime drowsiness.",
            ingredients = "Brahmi, Shankhpushpi, Jatamansi, Vacha",
            dosage = "2 tablets twice daily after meals",
            priceInr = 395.0,
            stockQty = 0L,
            unitLabel = "60 Tablets",
            imageKey = "churna",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_dashamoolarishta",
            sellerId = "sample_seller_kottakkal",
            sellerOwnerUid = "sample_user_seller_2",
            sellerName = "Kottakkal Heritage Vaidyasala",
            sellerType = SellerType.ORGANIZATION.key,
            name = "Dashamoolarishta Restorative Tonic",
            brandName = "Kottakkal Pure",
            category = MedicineCategory.ASAVA.key,
            doshaSuitability = DoshaType.VATA.key,
            description = "Naturally fermented ten-root tonic widely recommended for postnatal recovery, nerve strength, and easing body ache.",
            symptoms = "body ache, weakness, joint pain, fatigue, cough",
            diseases = "postnatal recovery, asthma, neurological weakness",
            usageInstructions = "Mix with equal parts lukewarm water and take after lunch and dinner.",
            ingredients = "Dashamoola, Guduchi, Draksha, Dhataki, Honey",
            dosage = "20ml with equal warm water twice daily",
            priceInr = 410.0,
            stockQty = 3L,
            unitLabel = "450ml Bottle",
            imageKey = "tonic",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_avipattikar",
            sellerId = "sample_seller_joshi",
            sellerOwnerUid = "sample_user_seller_1",
            sellerName = "Dr. Rajesh Joshi Ayurvedalaya",
            sellerType = SellerType.VAIDHYA.key,
            name = "Avipattikar Cooling Churna",
            brandName = "Joshi Ayurvedalaya",
            category = MedicineCategory.CHURNA.key,
            doshaSuitability = DoshaType.PITTA.key,
            description = "Classical Pitta-pacifying herbal powder that cools burning sensations, relieves heartburn, and balances stomach acid.",
            symptoms = "acidity, heartburn, indigestion, nausea, burning stomach",
            diseases = "gastritis, GERD, peptic ulcer support",
            usageInstructions = "Take before meals with cool or room-temperature water to soothe gastric irritation.",
            ingredients = "Amla, Trivrit, Clove, Cardamom, Ginger, Vidanga",
            dosage = "1/2 tsp before meals twice daily",
            priceInr = 245.0,
            stockQty = 42L,
            unitLabel = "100g Jar",
            imageKey = "churna",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_kumkumadi",
            sellerId = "sample_seller_narmada",
            sellerOwnerUid = "sample_user_seller_2",
            sellerName = "Narmada Herbal Pharmacy",
            sellerType = SellerType.ORGANIZATION.key,
            name = "Kumkumadi Saffron Facial Taila",
            brandName = "Narmada Pure",
            category = MedicineCategory.TAILA.key,
            doshaSuitability = DoshaType.TRIDOSHA.key,
            description = "Luxurious night elixir crafted with Kashmiri saffron strands, sandalwood, and vetiver to brighten dull, uneven skin.",
            symptoms = "dull skin, pigmentation, dark spots, dryness, acne scars",
            diseases = "hyperpigmentation, uneven skin tone, eczema support",
            usageInstructions = "Warm 3 drops between palms and massage onto clean damp skin before sleep.",
            ingredients = "Kashmiri Saffron, Sandalwood, Manjistha, Lotus, Vetiver",
            dosage = "3-4 drops externally every night",
            priceInr = 890.0,
            stockQty = 16L,
            unitLabel = "30ml Dropper Bottle",
            imageKey = "tonic",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_chyawanprash",
            sellerId = "sample_seller_joshi",
            sellerOwnerUid = "sample_user_seller_1",
            sellerName = "Dr. Rajesh Joshi Ayurvedalaya",
            sellerType = SellerType.VAIDHYA.key,
            name = "Forest Amla Chyawanprash Rasayana",
            brandName = "Joshi Ayurvedalaya",
            category = MedicineCategory.RASAYANA.key,
            doshaSuitability = DoshaType.TRIDOSHA.key,
            description = "Authentic bilona-ghee Chyawanprash simmered with fresh wild Amla and 40+ rejuvenating herbs for year-round vitality.",
            symptoms = "weak immunity, cough, fatigue, seasonal cold, low stamina",
            diseases = "recurrent cold, respiratory weakness",
            usageInstructions = "Enjoy a spoonful every morning with warm milk or directly for sustained energy.",
            ingredients = "Wild Amla, Bilona Ghee, Raw Honey, Ashwagandha, Pippali",
            dosage = "1 tbsp every morning",
            priceInr = 650.0,
            stockQty = 22L,
            unitLabel = "500g Glass Jar",
            imageKey = "churna",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        ),
        Medicine(
            id = "sample_med_livcare_vati",
            sellerId = "sample_seller_narmada",
            sellerOwnerUid = "sample_user_seller_2",
            sellerName = "Narmada Herbal Pharmacy",
            sellerType = SellerType.ORGANIZATION.key,
            name = "Bhumyamalaki Liver Detox Vati",
            brandName = "Narmada Pure",
            category = MedicineCategory.VATI.key,
            doshaSuitability = DoshaType.PITTA.key,
            description = "Herbal liver-protecting tablets combining Kutki, Bhumyamalaki, and Punarnava to support healthy enzymes and digestion.",
            symptoms = "bloating, loss of appetite, indigestion, fatigue, acidity",
            diseases = "fatty liver support, jaundice recovery, sluggish liver",
            usageInstructions = "Take after breakfast and dinner with lukewarm water for 6-8 weeks.",
            ingredients = "Bhumyamalaki, Kutki, Kalmegh, Punarnava",
            dosage = "2 tablets twice daily after meals",
            priceInr = 375.0,
            stockQty = 27L,
            unitLabel = "60 Tablets",
            imageKey = "churna",
            approvalStatus = ApprovalStatus.APPROVED.key,
            sellerApprovalStatus = ApprovalStatus.APPROVED.key
        )
    )

    val sampleMedicineReviews: List<Review> = listOf(
        Review(
            id = "sample_rev_med_1",
            targetType = REVIEW_TARGET_MEDICINE,
            targetId = "sample_med_triphala",
            targetName = "Classical Triphala Churna",
            authorUserId = "sample_user_cust_1",
            authorName = "Aarav Sharma",
            rating = 5L,
            comment = "Very fresh aroma and gentle effect within three days. Glass jar packaging kept the powder completely moisture-free."
        ),
        Review(
            id = "sample_rev_med_2",
            targetType = REVIEW_TARGET_MEDICINE,
            targetId = "sample_med_ashwagandha",
            targetName = "KSM-66 Ashwagandha Rasayana",
            authorUserId = "sample_user_cust_2",
            authorName = "Priya Nair",
            rating = 5L,
            comment = "Sleep quality improved noticeably after two weeks. Pairs great with warm almond milk at night."
        ),
        Review(
            id = "sample_rev_med_3",
            targetType = REVIEW_TARGET_MEDICINE,
            targetId = "sample_med_mahanarayan",
            targetName = "Mahanarayan Joint Relief Taila",
            authorUserId = "sample_user_cust_1",
            authorName = "Aarav Sharma",
            rating = 4L,
            comment = "Really soothing on stiff knees after morning walks. Authentic herbal scent and absorbs well when warmed."
        ),
        Review(
            id = "sample_rev_med_4",
            targetType = REVIEW_TARGET_MEDICINE,
            targetId = "sample_med_kumkumadi",
            targetName = "Kumkumadi Saffron Facial Taila",
            authorUserId = "sample_user_cust_2",
            authorName = "Priya Nair",
            rating = 5L,
            comment = "Three drops are enough for the whole face. Skin looks visibly brighter and calmer in the morning."
        )
    )

    val sampleSellerReviews: List<Review> = listOf(
        Review(
            id = "sample_rev_seller_1",
            targetType = REVIEW_TARGET_SELLER,
            targetId = "sample_seller_kottakkal",
            targetName = "Kottakkal Heritage Vaidyasala",
            authorUserId = "sample_user_cust_1",
            authorName = "Aarav Sharma",
            rating = 5L,
            comment = "Super reliable Kerala pharmacy. Fast dispatch and authentic glass packaging every time."
        ),
        Review(
            id = "sample_rev_seller_2",
            targetType = REVIEW_TARGET_SELLER,
            targetId = "sample_seller_joshi",
            targetName = "Dr. Rajesh Joshi Ayurvedalaya",
            authorUserId = "sample_user_cust_2",
            authorName = "Priya Nair",
            rating = 5L,
            comment = "Clear dosage notes included inside the parcel. Feels genuinely guided by a Vaidhya."
        ),
        Review(
            id = "sample_rev_seller_3",
            targetType = REVIEW_TARGET_SELLER,
            targetId = "sample_seller_himalaya_lab",
            targetName = "Rishikesh Botanical Rasayana Lab",
            authorUserId = "sample_user_cust_1",
            authorName = "Aarav Sharma",
            rating = 4L,
            comment = "High purity extracts with batch numbers clearly printed on every amber jar."
        )
    )

    val sampleGateways: List<PaymentGateway> = listOf(
        PaymentGateway(
            id = "sample_gw_upi",
            code = "upi_cards",
            displayName = "UPI / Credit & Debit Cards",
            providerType = GatewayProviderType.CARD_UPI.key,
            enabled = true,
            mode = "sandbox",
            feePercent = 0.0,
            instructions = "Instant GPay, PhonePe, Paytm UPI & Cards (Preview Mode)",
            sortOrder = 1L
        ),
        PaymentGateway(
            id = "sample_gw_cod",
            code = "cod",
            displayName = "Cash on Delivery",
            providerType = GatewayProviderType.COD.key,
            enabled = true,
            mode = "sandbox",
            feePercent = 0.0,
            instructions = "Pay cash or UPI at your doorstep",
            sortOrder = 2L
        ),
        PaymentGateway(
            id = "sample_gw_netbank",
            code = "netbanking",
            displayName = "NetBanking / NEFT",
            providerType = GatewayProviderType.BANK_TRANSFER.key,
            enabled = true,
            mode = "sandbox",
            feePercent = 1.5,
            instructions = "All major Indian banks supported",
            sortOrder = 3L
        )
    )

    val sampleConsultations: List<ConsultationRecord> = listOf(
        ConsultationRecord(
            id = "sample_consult_1",
            customerUserId = "sample_user_cust_1",
            customerName = "Aarav Sharma",
            customerPhone = "9876543210",
            sellerId = "sample_seller_joshi",
            sellerOwnerUid = "sample_user_seller_1",
            sellerName = "Dr. Rajesh Joshi Ayurvedalaya",
            slotDate = "2026-12-28",
            slotTime = "11:00 AM",
            language = "en",
            concerns = "Evening fatigue and irregular sleep cycle over the last month.",
            feeInr = 499.0,
            status = ConsultationStatus.CONFIRMED.key,
            meetingLink = "https://meet.google.com/lookup/ayurbot-demo"
        )
    )

    val samplePrescriptions: List<PrescriptionRecord> = listOf(
        PrescriptionRecord(
            id = "sample_rx_1",
            consultationId = "sample_consult_1",
            customerUserId = "sample_user_cust_1",
            customerName = "Aarav Sharma",
            sellerId = "sample_seller_joshi",
            sellerOwnerUid = "sample_user_seller_1",
            sellerName = "Dr. Rajesh Joshi Ayurvedalaya",
            notes = "Focus on calming Vata before bedtime with warm nourishing foods and a consistent wind-down hour.",
            lifestyleAdvice = "Avoid screens 45 minutes before sleep. Sip warm jeera-fennel water after dinner.",
            items = listOf(
                PrescriptionItem(
                    medicineId = "sample_med_ashwagandha",
                    medicineName = "KSM-66 Ashwagandha Rasayana",
                    sellerId = "sample_seller_himalaya_lab",
                    sellerOwnerUid = "sample_user_seller_1",
                    sellerName = "Rishikesh Botanical Rasayana Lab",
                    unitPriceInr = 540.0,
                    unitLabel = "120g Amber Jar",
                    imageKey = "churna",
                    dosage = "1/2 tsp with warm milk",
                    timing = "After dinner",
                    durationDays = 30,
                    quantity = 1
                ),
                PrescriptionItem(
                    medicineId = "sample_med_triphala",
                    medicineName = "Classical Triphala Churna",
                    sellerId = "sample_seller_kottakkal",
                    sellerOwnerUid = "sample_user_seller_2",
                    sellerName = "Kottakkal Heritage Vaidyasala",
                    unitPriceInr = 285.0,
                    unitLabel = "150g Glass Jar",
                    imageKey = "churna",
                    dosage = "1 tsp with warm water",
                    timing = "Before bedtime",
                    durationDays = 30,
                    quantity = 1
                )
            )
        )
    )
}
