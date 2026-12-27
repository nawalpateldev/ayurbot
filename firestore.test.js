const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "customer_alice";
const VENDOR_UID = "vendor_charaka";
const OTHER_UID = "user_bob";
const ADMIN_EMAIL = "pyarinawalpatel@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated guests can browse approved catalog & reviews only; PII/orders/writes denied", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = nowMinus(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("vendors").doc("v_approved").set({
      ownerUserId: VENDOR_UID,
      name: "Vaidhya Approved",
      vendorType: "vaidhya",
      specialty: "Rasayana",
      region: "Kerala",
      licenseNumber: "AYUSH-1",
      imageKey: "clinic",
      approvalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("vendors").doc("v_pending").set({
      ownerUserId: VENDOR_UID,
      name: "Vaidhya Pending",
      vendorType: "vaidhya",
      specialty: "Rasayana",
      region: "Kerala",
      licenseNumber: "AYUSH-2",
      imageKey: "clinic",
      approvalStatus: "pending",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("medicines").doc("m_approved").set({
      vendorId: "v_approved",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya Approved",
      vendorType: "vaidhya",
      name: "Triphala Churna",
      category: "churna",
      doshaSuitability: "tridosha",
      description: "Digestive herbal blend.",
      priceInr: 290,
      stockQty: 20,
      unitLabel: "100g",
      imageKey: "churna",
      approvalStatus: "approved",
      vendorApprovalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("medicines").doc("m_pending").set({
      vendorId: "v_approved",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya Approved",
      vendorType: "vaidhya",
      name: "Pending Tonic",
      category: "asava",
      doshaSuitability: "pitta",
      description: "Not yet moderated.",
      priceInr: 400,
      stockQty: 5,
      unitLabel: "200ml",
      imageKey: "tonic",
      approvalStatus: "pending",
      vendorApprovalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Public browsing allowed strictly for approved listings & public reviews
  await assertSucceeds(
    unauth.collection("medicines").where("approvalStatus", "==", "approved").where("vendorApprovalStatus", "==", "approved").get()
  );
  await assertSucceeds(
    unauth.collection("vendors").where("approvalStatus", "==", "approved").get()
  );
  await assertSucceeds(
    unauth.collection("reviews").where("targetType", "==", "medicine").get()
  );

  // Unapproved items, unfiltered lists, PII, gateways, and writes remain strictly denied
  await assertFails(unauth.collection("medicines").doc("m_pending").get());
  await assertFails(unauth.collection("vendors").doc("v_pending").get());
  await assertFails(unauth.collection("medicines").get());
  await assertFails(unauth.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(unauth.collection("orders").where("customerUserId", "==", CUSTOMER_UID).get());
  await assertFails(unauth.collection("payment_gateways").where("enabled", "==", true).get());
  await assertFails(
    unauth.collection("orders").doc("ord_guest").set({
      customerUserId: CUSTOMER_UID,
      customerName: "Guest",
      shippingAddress: "123 Lane",
      vendorId: "v_approved",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya Approved",
      medicineId: "m_approved",
      medicineName: "Triphala Churna",
      quantity: 1,
      unitPriceInr: 290,
      gatewayFeeInr: 0,
      totalInr: 290,
      paymentGatewayCode: "cod",
      paymentGatewayName: "COD",
      paymentStatus: "cod_due",
      paymentReference: "PAY-1",
      orderStatus: "placed",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("User profile isolation and prevention of admin role escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      doshaProfile: "pitta",
      role: "customer",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject self-escalation to admin
  await assertFails(
    bobDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      displayName: "Mallory",
      doshaProfile: "vata",
      role: "admin",
      accountStatus: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject cross-user PII read
  await assertFails(bobDb.collection("users").doc(CUSTOMER_UID).get());

  // Reject role upgrade to admin on update
  await assertFails(
    aliceDb.collection("users").doc(CUSTOMER_UID).update({
      role: "admin",
      updatedAt: nowMinus(500),
    })
  );

  // Customer saving structured signup details (name, mobile, address, city, state, country, pincode) works
  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).update({
      firstName: "Alice",
      lastName: "Sharma",
      phone: "+919876543210",
      address: "14 Neem Grove, MG Road",
      city: "Jaipur",
      state: "Rajasthan",
      country: "India",
      pincode: "302001",
      profileCompleted: true,
      role: "vendor",
      updatedAt: nowMinus(500),
    })
  );
});

test("Unverified email claiming admin email is denied", async () => {
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const ts = nowMinus(2000);

  await assertFails(
    spoofedDb.collection("payment_gateways").doc("gw_spoof").set({
      code: "spoofpay",
      displayName: "Spoof Pay",
      providerType: "card_upi",
      enabled: true,
      mode: "sandbox",
      feePercent: 0,
      sortOrder: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Vendor approval and medicine visibility workflow", async () => {
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const ts = nowMinus(5000);

  // Vendor cannot self-approve
  await assertFails(
    vendorDb.collection("vendors").doc("vendor_1").set({
      ownerUserId: VENDOR_UID,
      name: "Vaidhya Charaka Heritage",
      vendorType: "vaidhya",
      specialty: "Rasayana & Immunity",
      region: "Kerala",
      licenseNumber: "AYUSH-KL-1042",
      imageKey: "clinic",
      approvalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Vendor registers as pending
  await assertSucceeds(
    vendorDb.collection("vendors").doc("vendor_1").set({
      ownerUserId: VENDOR_UID,
      name: "Vaidhya Charaka Heritage",
      vendorType: "vaidhya",
      specialty: "Rasayana & Immunity",
      region: "Kerala",
      licenseNumber: "AYUSH-KL-1042",
      imageKey: "clinic",
      approvalStatus: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customer cannot read pending vendor
  await assertFails(customerDb.collection("vendors").doc("vendor_1").get());

  // Vendor adds pending medicine with searchable brand, symptoms, diseases, and usage
  await assertSucceeds(
    vendorDb.collection("medicines").doc("med_1").set({
      vendorId: "vendor_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya Charaka Heritage",
      vendorType: "vaidhya",
      name: "Ashwagandha Rasayana",
      brandName: "Charaka Pure",
      category: "rasayana",
      doshaSuitability: "vata",
      description: "Traditional adaptogenic rejuvenative root formulation.",
      symptoms: "stress, anxiety, insomnia, fatigue",
      diseases: "chronic stress, insomnia",
      usageInstructions: "Used for stress relief and deeper sleep.",
      priceInr: 499,
      stockQty: 25,
      unitLabel: "100g Glass Jar",
      imageKey: "churna",
      approvalStatus: "pending",
      vendorApprovalStatus: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Vendor updating symptoms/brand must remain pending
  await assertSucceeds(
    vendorDb.collection("medicines").doc("med_1").update({
      brandName: "Charaka Classical",
      symptoms: "stress, anxiety, sleeplessness",
      approvalStatus: "pending",
      updatedAt: nowMinus(600),
    })
  );

  // Vendor cannot self-approve medicine
  await assertFails(
    vendorDb.collection("medicines").doc("med_1").update({
      approvalStatus: "approved",
      updatedAt: nowMinus(500),
    })
  );

  // Customer cannot read pending medicine
  await assertFails(customerDb.collection("medicines").doc("med_1").get());

  // Admin approves vendor and medicine
  await assertSucceeds(
    adminDb.collection("vendors").doc("vendor_1").update({
      approvalStatus: "approved",
      updatedAt: nowMinus(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("medicines").doc("med_1").update({
      approvalStatus: "approved",
      vendorApprovalStatus: "approved",
      updatedAt: nowMinus(1000),
    })
  );

  // Customer can now query approved medicines & vendors
  await assertSucceeds(
    customerDb
      .collection("medicines")
      .where("approvalStatus", "==", "approved")
      .where("vendorApprovalStatus", "==", "approved")
      .get()
  );
  await assertSucceeds(
    customerDb.collection("vendors").where("approvalStatus", "==", "approved").get()
  );

  // Unfiltered medicine list rejected for customers
  await assertFails(customerDb.collection("medicines").get());
});

test("Configurable payment gateways managed exclusively by admin", async () => {
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const ts = nowMinus(3000);

  await assertSucceeds(
    adminDb.collection("payment_gateways").doc("gw_razorpay").set({
      code: "razorpay",
      displayName: "Razorpay UPI & Cards",
      providerType: "card_upi",
      enabled: true,
      mode: "sandbox",
      merchantKeyHint: "rzp_test_••••91a",
      feePercent: 1.5,
      sortOrder: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("payment_gateways").doc("gw_disabled").set({
      code: "old_wallet",
      displayName: "Legacy Wallet",
      providerType: "wallet",
      enabled: false,
      mode: "sandbox",
      feePercent: 0,
      sortOrder: 9,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Customers can list enabled gateways only
  await assertSucceeds(
    customerDb.collection("payment_gateways").where("enabled", "==", true).get()
  );
  await assertFails(customerDb.collection("payment_gateways").get());
  await assertFails(customerDb.collection("payment_gateways").doc("gw_disabled").get());

  // Customer cannot modify gateways
  await assertFails(
    customerDb.collection("payment_gateways").doc("gw_razorpay").update({
      enabled: false,
      updatedAt: nowMinus(500),
    })
  );
});

test("Orders isolation, terminal locking, and cart scoping", async () => {
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowMinus(4000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("medicines").doc("med_1").set({
      vendorId: "vendor_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya Charaka",
      vendorType: "vaidhya",
      name: "Triphala Churna",
      category: "churna",
      doshaSuitability: "tridosha",
      description: "Digestive rasayana powder.",
      priceInr: 250,
      stockQty: 10,
      unitLabel: "100g",
      imageKey: "churna",
      approvalStatus: "approved",
      vendorApprovalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Cart item scoped to owner
  await assertSucceeds(
    customerDb.collection("users").doc(CUSTOMER_UID).collection("cart").doc("med_1").set({
      medicineId: "med_1",
      medicineName: "Triphala Churna",
      vendorId: "vendor_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya Charaka",
      unitPriceInr: 250,
      unitLabel: "100g",
      imageKey: "churna",
      quantity: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(otherDb.collection("users").doc(CUSTOMER_UID).collection("cart").get());

  // Customer creates order
  await assertSucceeds(
    customerDb.collection("orders").doc("ord_1").set({
      customerUserId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      shippingAddress: "14 Neem Grove, Pune 411001",
      vendorId: "vendor_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya Charaka",
      medicineId: "med_1",
      medicineName: "Triphala Churna",
      quantity: 2,
      unitPriceInr: 250,
      gatewayFeeInr: 7.5,
      totalInr: 507.5,
      paymentGatewayCode: "razorpay",
      paymentGatewayName: "Razorpay UPI & Cards",
      paymentStatus: "paid",
      paymentReference: "PAY-RZP-1001",
      orderStatus: "placed",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Other user cannot read order
  await assertFails(otherDb.collection("orders").doc("ord_1").get());

  // Vendor updates status to delivered
  await assertSucceeds(
    vendorDb.collection("orders").doc("ord_1").update({
      orderStatus: "delivered",
      trackingNote: "Delivered by courier.",
      updatedAt: nowMinus(500),
    })
  );

  // Terminal state lock: vendor cannot alter delivered order
  await assertFails(
    vendorDb.collection("orders").doc("ord_1").update({
      orderStatus: "cancelled",
      updatedAt: nowMinus(200),
    })
  );
});

test("Dual reviews for medicines and vendors enforce ownership and bounds", async () => {
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(
    customerDb.collection("reviews").doc("rev_med_1").set({
      targetType: "medicine",
      targetId: "med_1",
      targetName: "Triphala Churna",
      authorUserId: CUSTOMER_UID,
      authorName: "Alice Sharma",
      rating: 5,
      comment: "Very fresh and balanced aroma.",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    customerDb.collection("reviews").doc("rev_vendor_1").set({
      targetType: "vendor",
      targetId: "vendor_1",
      targetName: "Vaidhya Charaka",
      authorUserId: CUSTOMER_UID,
      authorName: "Alice Sharma",
      rating: 5,
      comment: "Authentic packaging and prompt dispatch.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid rating rejected
  await assertFails(
    customerDb.collection("reviews").doc("rev_bad").set({
      targetType: "medicine",
      targetId: "med_1",
      targetName: "Triphala Churna",
      authorUserId: CUSTOMER_UID,
      authorName: "Alice Sharma",
      rating: 6,
      comment: "Out of bounds rating.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Other user cannot edit Alice's review
  await assertFails(
    otherDb.collection("reviews").doc("rev_med_1").update({
      rating: 1,
      comment: "Tampered",
      updatedAt: nowMinus(200),
    })
  );

  // Filtered query by targetType succeeds
  await assertSucceeds(
    otherDb.collection("reviews").where("targetType", "==", "medicine").get()
  );
});

test("Wishlist isolation, photoUrls cap, courier tracking, moderationNote restriction, and atomic stock decrement", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const ts = nowMinus(5000);

  // Wishlist owner scoping + immutable updates
  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).collection("wishlist").doc("med_1").set({
      medicineId: "med_1",
      createdAt: ts,
    })
  );
  await assertFails(
    otherDb.collection("users").doc(CUSTOMER_UID).collection("wishlist").doc("med_1").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(CUSTOMER_UID).collection("wishlist").doc("med_1").update({
      medicineId: "med_2",
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).collection("wishlist").doc("med_1").delete()
  );

  // Review photoUrls allowed up to 3, denied at 4
  await assertSucceeds(
    aliceDb.collection("reviews").doc("rev_photos_ok").set({
      targetType: "medicine",
      targetId: "med_1",
      targetName: "Triphala Churna",
      authorUserId: CUSTOMER_UID,
      authorName: "Alice Sharma",
      rating: 5,
      comment: "Glass jar arrived sealed and intact.",
      photoUrls: [
        "data:image/jpeg;base64,abc",
        "data:image/jpeg;base64,def",
        "data:image/jpeg;base64,ghi",
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("reviews").doc("rev_photos_too_many").set({
      targetType: "medicine",
      targetId: "med_1",
      targetName: "Triphala Churna",
      authorUserId: CUSTOMER_UID,
      authorName: "Alice Sharma",
      rating: 5,
      comment: "Too many photos attached.",
      photoUrls: ["p1", "p2", "p3", "p4"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Seed approved vendor + approved medicine + placed order
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("vendors").doc("v_1").set({
      ownerUserId: VENDOR_UID,
      name: "Vaidhya One",
      vendorType: "vaidhya",
      specialty: "Digestive Care",
      region: "Kerala",
      licenseNumber: "AYUSH-111",
      imageKey: "clinic",
      approvalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("medicines").doc("m_1").set({
      vendorId: "v_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya One",
      vendorType: "vaidhya",
      name: "Triphala Churna",
      category: "churna",
      doshaSuitability: "tridosha",
      description: "Digestive blend.",
      priceInr: 250,
      stockQty: 10,
      unitLabel: "100g",
      imageKey: "churna",
      approvalStatus: "approved",
      vendorApprovalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("orders").doc("o_ship").set({
      customerUserId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      shippingAddress: "14 Neem Grove, Pune 411001",
      vendorId: "v_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya One",
      medicineId: "m_1",
      medicineName: "Triphala Churna",
      quantity: 2,
      unitPriceInr: 250,
      gatewayFeeInr: 0,
      totalInr: 500,
      paymentGatewayCode: "cod",
      paymentGatewayName: "COD",
      paymentStatus: "cod_due",
      paymentReference: "PAY-SHIP-1",
      orderStatus: "packed",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Customer checkout transaction may decrement stockQty ONLY
  await assertSucceeds(
    aliceDb.collection("medicines").doc("m_1").update({
      stockQty: 8,
      updatedAt: nowMinus(500),
    })
  );
  // Customer cannot increase stockQty or alter priceInr or go negative
  await assertFails(
    aliceDb.collection("medicines").doc("m_1").update({
      stockQty: 99,
      updatedAt: nowMinus(400),
    })
  );
  await assertFails(
    aliceDb.collection("medicines").doc("m_1").update({
      stockQty: -1,
      updatedAt: nowMinus(400),
    })
  );
  await assertFails(
    aliceDb.collection("medicines").doc("m_1").update({
      stockQty: 7,
      priceInr: 1,
      updatedAt: nowMinus(400),
    })
  );

  // Vendor cannot overwrite admin moderationNote; admin can
  await assertFails(
    vendorDb.collection("vendors").doc("v_1").update({
      moderationNote: "Self cleared",
      updatedAt: nowMinus(300),
    })
  );
  await assertSucceeds(
    adminDb.collection("vendors").doc("v_1").update({
      approvalStatus: "rejected",
      moderationNote: "Please upload renewed GMP certificate.",
      updatedAt: nowMinus(200),
    })
  );

  // Vendor can add courierName, trackingId, dispatchNote when shipping
  await assertSucceeds(
    vendorDb.collection("orders").doc("o_ship").update({
      orderStatus: "shipped",
      courierName: "BlueDart Express",
      trackingId: "BD123456789IN",
      dispatchNote: "Handed over to evening pickup.",
      trackingNote: "Shipped via BlueDart Express",
      updatedAt: nowMinus(100),
    })
  );
});

test("Ayurbot 2.0 prakriti_assessments, consultations, and prescriptions enforce owner/seller isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const vendorDb = testEnv.authenticatedContext(VENDOR_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = nowMinus(3000);

  // Prakriti assessment owner isolation
  await assertSucceeds(
    aliceDb.collection("prakriti_assessments").doc("pk_1").set({
      userId: CUSTOMER_UID,
      language: "hi",
      vataScore: 40,
      pittaScore: 40,
      kaphaScore: 20,
      primaryDosha: "pitta",
      headline: "संतुलित पित्त-वात प्रकृति",
      summary: "Cooling daily routine recommended.",
      dailyRoutine: ["Early morning walk"],
      dietTips: ["Warm herbal water"],
      recommendedCategories: ["churna"],
      createdAt: ts,
    })
  );
  await assertFails(otherDb.collection("prakriti_assessments").doc("pk_1").get());
  await assertFails(
    aliceDb.collection("prakriti_assessments").doc("pk_1").update({ headline: "Tampered" })
  );

  // Seed approved vendor v_1 and pending vendor v_pending for consultation validation
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("vendors").doc("v_1").set({
      ownerUserId: VENDOR_UID,
      name: "Vaidhya One",
      vendorType: "vaidhya",
      specialty: "Digestive Care",
      region: "Kerala",
      licenseNumber: "AYUSH-111",
      imageKey: "clinic",
      consultationFeeInr: 499,
      languagesSpoken: ["en", "hi"],
      approvalStatus: "approved",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("vendors").doc("v_pending").set({
      ownerUserId: VENDOR_UID,
      name: "Pending Clinic",
      vendorType: "vaidhya",
      specialty: "General Wellness",
      region: "Pune",
      licenseNumber: "AYUSH-222",
      imageKey: "clinic",
      approvalStatus: "pending",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Reject consultation with spoofed vendorOwnerUid or unapproved vendor
  await assertFails(
    aliceDb.collection("consultations").doc("c_spoof").set({
      customerUserId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      vendorId: "v_1",
      vendorOwnerUid: OTHER_UID,
      vendorName: "Vaidhya One",
      slotDate: "Tomorrow",
      slotTime: "11:30 AM",
      language: "en",
      concerns: "Trying to spoof seller ownership on booking.",
      feeInr: 499,
      status: "requested",
      meetingLink: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("consultations").doc("c_pending_vendor").set({
      customerUserId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      vendorId: "v_pending",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Pending Clinic",
      slotDate: "Tomorrow",
      slotTime: "11:30 AM",
      language: "en",
      concerns: "Trying to book unapproved clinic.",
      feeInr: 499,
      status: "requested",
      meetingLink: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Consultation booking strictly requested by customer against approved vendor
  await assertSucceeds(
    aliceDb.collection("consultations").doc("c_1").set({
      customerUserId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      customerPhone: "9876543210",
      vendorId: "v_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya One",
      slotDate: "Tomorrow",
      slotTime: "11:30 AM",
      language: "en",
      concerns: "Looking to improve evening rest and digestion balance.",
      feeInr: 499,
      status: "requested",
      meetingLink: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(otherDb.collection("consultations").doc("c_1").get());

  // Non-HTTPS call link rejected
  await assertFails(
    vendorDb.collection("consultations").doc("c_1").update({
      status: "confirmed",
      meetingLink: "http://insecure.example.com",
      updatedAt: nowMinus(500),
    })
  );

  // Seller confirms with HTTPS link
  await assertSucceeds(
    vendorDb.collection("consultations").doc("c_1").update({
      status: "confirmed",
      meetingLink: "https://meet.google.com/abc-defg-hij",
      updatedAt: nowMinus(400),
    })
  );

  // Reject cross-seller or mismatched-customer prescription creation
  await assertFails(
    otherDb.collection("prescriptions").doc("rx_spoof_seller").set({
      consultationId: "c_1",
      customerUserId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      vendorId: "v_1",
      vendorOwnerUid: OTHER_UID,
      vendorName: "Vaidhya One",
      notes: "Unauthorized cross-seller prescription.",
      items: [
        {
          medicineId: "m_1",
          medicineName: "Triphala Churna",
          quantity: 1,
        },
      ],
      createdAt: ts,
    })
  );
  await assertFails(
    vendorDb.collection("prescriptions").doc("rx_wrong_customer").set({
      consultationId: "c_1",
      customerUserId: OTHER_UID,
      customerName: "Bob",
      vendorId: "v_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya One",
      notes: "Mismatched customer UID.",
      items: [
        {
          medicineId: "m_1",
          medicineName: "Triphala Churna",
          quantity: 1,
        },
      ],
      createdAt: ts,
    })
  );

  // Seller issues immutable e-prescription; cross-user blocked
  await assertSucceeds(
    vendorDb.collection("prescriptions").doc("rx_1").set({
      consultationId: "c_1",
      customerUserId: CUSTOMER_UID,
      customerName: "Alice Sharma",
      vendorId: "v_1",
      vendorOwnerUid: VENDOR_UID,
      vendorName: "Vaidhya One",
      notes: "Warm nourishing evening routine.",
      lifestyleAdvice: "Sleep before 10:30 PM.",
      items: [
        {
          medicineId: "m_1",
          medicineName: "Triphala Churna",
          vendorId: "v_1",
          vendorOwnerUid: VENDOR_UID,
          vendorName: "Vaidhya One",
          unitPriceInr: 250,
          unitLabel: "100g",
          imageKey: "churna",
          dosage: "1 tsp",
          timing: "Bedtime",
          durationDays: 30,
          quantity: 1,
        },
      ],
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("prescriptions").doc("rx_1").get());
  await assertFails(otherDb.collection("prescriptions").doc("rx_1").get());
  await assertFails(
    vendorDb.collection("prescriptions").doc("rx_1").update({ notes: "Altered" })
  );
});


