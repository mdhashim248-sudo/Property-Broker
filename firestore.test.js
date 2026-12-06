const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_buyer_456";
const CHARLIE_UID = "charlie_intruder_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

async function grantListingCredits(db, uid, { saleCredits = 5, rentCredits = 5 } = {}) {
  const ts = pastDate();
  const ref = db.collection("users").doc(uid).collection("private").doc("membership");
  const snap = await ref.get();
  if (snap.exists) {
    await ref.update({
      saleListingCredits: saleCredits,
      rentListingCredits: rentCredits,
      updatedAt: pastDate(1000),
    });
  } else {
    await ref.set({
      userId: uid,
      planName: "Owner Listing Credits",
      amountPaid: 999,
      premiumActive: false,
      referenceCode: "UPI-LIST-1001",
      expiresAtMillis: 0,
      contactQuotaLimit: 0,
      contactsUsed: 0,
      saleListingCredits: saleCredits,
      rentListingCredits: rentCredits,
      cycleStartedAtMillis: Date.now(),
      activatedAt: ts,
      updatedAt: ts,
    });
  }
}

test("Unauthenticated users cannot read or write properties, profiles, referrals, or chats", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("properties").where("status", "==", "ACTIVE").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("referral_codes").doc("PB123456").get());
  await assertFails(unauthDb.collection("referrals").doc(BOB_UID).get());
});

test("User profile is owner-only, supports referralCode/referredByCode immutability, and rejects ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      role: "OWNER",
      referralCode: "PBALICE1",
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read or overwrite Alice's profile PII
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Cannot mutate referralCode once set
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referralCode: "PBNEW999",
      updatedAt: pastDate(1000),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "BOTH",
      lastActiveAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Listing creation enforces Sale (999) and Rent/Heavy Deposit (499) credits, 0-5 photos, and Sold/Rented/Leased statuses", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  // Without Sale listing credit during active payment window, SALE creation fails
  await assertFails(
    aliceDb.collection("properties").doc("prop_no_credit").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "Unpaid Sale Listing",
      description: "Should fail without ₹999 credit",
      price: 5500000,
      location: "Andheri West",
      listingType: "SALE",
      propertyCategory: "APARTMENT",
      bedrooms: 2,
      areaSqFt: 950,
      photoKeys: [],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 0,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Grant only rentListingCredits (₹499): RENT & HEAVY_DEPOSIT succeed, SALE still fails
  await grantListingCredits(aliceDb, ALICE_UID, { saleCredits: 0, rentCredits: 2 });

  await assertFails(
    aliceDb.collection("properties").doc("prop_sale_blocked").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "Sale Still Blocked",
      description: "Needs ₹999 sale credit",
      price: 8500000,
      location: "Bandra West",
      listingType: "SALE",
      propertyCategory: "APARTMENT",
      bedrooms: 2,
      areaSqFt: 950,
      photoKeys: [],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 0,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_rent_ok").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "2BHK Rental Flat",
      description: "With pin code, city, state and zero photos",
      price: 38000,
      location: "Andheri West",
      pinCode: "400053",
      city: "Mumbai",
      state: "Maharashtra",
      listingType: "RENT",
      propertyCategory: "APARTMENT",
      bedrooms: 2,
      areaSqFt: 920,
      floor: "4th Floor",
      depositAmount: 150000,
      buildingAge: "3 Years",
      hasLift: true,
      photoKeys: [],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 0,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_hd_ok").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "Heavy Deposit Gala",
      description: "Ground floor gala",
      price: 1500000,
      location: "Bhiwandi",
      listingType: "HEAVY_DEPOSIT",
      propertyCategory: "GALA",
      bedrooms: 0,
      areaSqFt: 1400,
      monthlyRent: 2000,
      photoKeys: ["preset:apartment"],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 180000,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Now grant saleListingCredits (₹999)
  await grantListingCredits(aliceDb, ALICE_UID, { saleCredits: 2, rentCredits: 2 });

  // 6 photos still rejected (max 5)
  await assertFails(
    aliceDb.collection("properties").doc("prop_six_photos").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "Too Many Photos Property",
      description: "Six photos attached",
      price: 5500000,
      location: "Mumbai",
      listingType: "SALE",
      propertyCategory: "APARTMENT",
      bedrooms: 2,
      areaSqFt: 950,
      photoKeys: ["p1", "p2", "p3", "p4", "p5", "p6"],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 500000,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid SALE listing succeeds
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_sale_101").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "2BHK Sea View Apartment",
      description: "Spacious modern flat near Worli Sea Face",
      price: 28500000,
      location: "Worli, Mumbai",
      pinCode: "400018",
      city: "Mumbai",
      state: "Maharashtra",
      listingType: "SALE",
      propertyCategory: "APARTMENT",
      bedrooms: 2,
      areaSqFt: 1280,
      photoKeys: ["data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/"],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 180000,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can mark property as SOLD, RENTED, LEASED, CLOSED, or ACTIVE
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_sale_101").update({
      status: "SOLD",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_rent_ok").update({
      status: "RENTED",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_hd_ok").update({
      status: "LEASED",
      updatedAt: pastDate(1000),
    })
  );

  // Non-owner cannot change property status
  await assertFails(
    bobDb.collection("properties").doc("prop_sale_101").update({
      status: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );
});

test("Buyer contact vault is hidden until ₹999 1-Month Pass unlock and enforces 10-contact monthly quota + ₹499 top-up", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await grantListingCredits(aliceDb, ALICE_UID, { saleCredits: 2, rentCredits: 2 });

  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_201").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "Luxury Tropical Villa",
      description: "Private pool villa",
      price: 120000,
      location: "Assagao, Goa",
      listingType: "RENT",
      propertyCategory: "VILLA",
      bedrooms: 4,
      areaSqFt: 3400,
      photoKeys: ["preset:villa"],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 180000,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("properties")
      .doc("prop_201")
      .collection("private")
      .doc("contact")
      .set({
        ownerId: ALICE_UID,
        contactPhone: "+919811122233",
        contactEmail: "villa@example.com",
        whatsappEnabled: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Without pass/unlock during active payment window, Bob CANNOT read private contact
  await assertFails(
    bobDb.collection("properties").doc("prop_201").collection("private").doc("contact").get()
  );

  // Bob activates ₹999 1-Month Buyer Pass (10 contacts quota)
  await assertSucceeds(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("private")
      .doc("membership")
      .set({
        userId: BOB_UID,
        planName: "1-Month Buyer Pass (UPI)",
        amountPaid: 999,
        premiumActive: true,
        referenceCode: "UPI-BUYER-999",
        expiresAtMillis: Date.now() + 30 * 24 * 60 * 60 * 1000,
        contactQuotaLimit: 10,
        contactsUsed: 0,
        saleListingCredits: 0,
        rentListingCredits: 0,
        cycleStartedAtMillis: Date.now(),
        activatedAt: ts,
        updatedAt: ts,
      })
  );

  // Bob records ₹999 UPI payment receipt
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("payments").doc("pay_999_1").set({
      userId: BOB_UID,
      purpose: "BUYER_PASS_999",
      amountInr: 999,
      upiId: "8881141188@okbizaxis",
      referenceCode: "UPI-BUYER-999",
      createdAt: ts,
    })
  );

  // Bob unlocks prop_201 using pass quota (0 extra INR)
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("unlocks").doc("prop_201").set({
      userId: BOB_UID,
      propertyId: "prop_201",
      amountPaid: 0,
      paymentMethod: "PASS_QUOTA",
      referenceCode: "QUOTA-1-OF-10",
      unlockedAt: pastDate(1000),
    })
  );

  // Now Bob CAN read private contact for prop_201!
  await assertSucceeds(
    bobDb.collection("properties").doc("prop_201").collection("private").doc("contact").get()
  );

  // Simulate Bob exhausting all 10 contacts in this month
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("private").doc("membership").update({
      contactsUsed: 10,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_202").set({
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      title: "11th Property Locked",
      description: "Requires ₹499 top-up",
      price: 45000,
      location: "Bandra, Mumbai",
      listingType: "RENT",
      propertyCategory: "APARTMENT",
      bedrooms: 1,
      areaSqFt: 600,
      photoKeys: [],
      hasVideo: false,
      videoLabel: "",
      totalMediaBytes: 0,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 11th unlock via PASS_QUOTA fails when contactsUsed == 10 and limit == 10!
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("unlocks").doc("prop_202").set({
      userId: BOB_UID,
      propertyId: "prop_202",
      amountPaid: 0,
      paymentMethod: "PASS_QUOTA",
      referenceCode: "QUOTA-11-BLOCKED",
      unlockedAt: pastDate(500),
    })
  );

  // Bob pays ₹499 extra top-up -> contactQuotaLimit becomes 20
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("private").doc("membership").update({
      contactQuotaLimit: 20,
      amountPaid: 1498,
      updatedAt: pastDate(500),
    })
  );

  // Now 11th unlock succeeds!
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("unlocks").doc("prop_202").set({
      userId: BOB_UID,
      propertyId: "prop_202",
      amountPaid: 0,
      paymentMethod: "PASS_QUOTA",
      referenceCode: "QUOTA-11-OF-20",
      unlockedAt: pastDate(200),
    })
  );
});

test("Referral codes & install attribution allow unique code generation, one-time redeem, +1 count, and admin visibility", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid_001", {
      email: "md.hashim248@gmail.com",
      email_verified: true,
    })
    .firestore();
  const ts = pastDate();

  // Alice creates her unique referral code
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("PBALICE9").set({
      code: "PBALICE9",
      ownerId: ALICE_UID,
      ownerName: "Alice Sharma",
      installCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice CANNOT refer herself
  await assertFails(
    aliceDb.collection("referrals").doc(ALICE_UID).set({
      referredUserId: ALICE_UID,
      referredUserName: "Alice Sharma",
      referredUserEmail: "alice@example.com",
      referrerUserId: ALICE_UID,
      referralCode: "PBALICE9",
      createdAt: ts,
    })
  );

  // Bob redeems Alice's referral code on app install
  await assertSucceeds(
    bobDb.collection("referrals").doc(BOB_UID).set({
      referredUserId: BOB_UID,
      referredUserName: "Bob Buyer",
      referredUserEmail: "bob@example.com",
      referrerUserId: ALICE_UID,
      referralCode: "PBALICE9",
      createdAt: ts,
    })
  );

  // Bob increments Alice's referral installCount by exactly +1
  await assertSucceeds(
    bobDb.collection("referral_codes").doc("PBALICE9").update({
      installCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Charlie (who did NOT redeem Alice's code) cannot spoof installCount
  await assertFails(
    charlieDb.collection("referral_codes").doc("PBALICE9").update({
      installCount: 2,
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot inflate installCount by +10
  await assertFails(
    bobDb.collection("referral_codes").doc("PBALICE9").update({
      installCount: 11,
      updatedAt: pastDate(500),
    })
  );

  // Admin can list all referral codes and all referral installs
  await assertSucceeds(adminDb.collection("referral_codes").get());
  await assertSucceeds(adminDb.collection("referrals").get());
  // Alice can query referrals attributed to her
  await assertSucceeds(
    aliceDb.collection("referrals").where("referrerUserId", "==", ALICE_UID).get()
  );
  // Charlie cannot list all referrals
  await assertFails(charlieDb.collection("referrals").get());
});

test("Property media video chunks and chats enforce strict ownership and participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate();

  await grantListingCredits(aliceDb, ALICE_UID, { saleCredits: 2, rentCredits: 2 });

  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_vid_1").set({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      title: "Video Tour Flat",
      description: "Walkthrough video + photos",
      price: 9500000,
      location: "Bandra West",
      pinCode: "400050",
      city: "Mumbai",
      state: "Maharashtra",
      listingType: "SALE",
      propertyCategory: "APARTMENT",
      bedrooms: 2,
      areaSqFt: 1050,
      photoKeys: ["data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/"],
      hasVideo: true,
      videoLabel: "firestore:video:1:video/mp4",
      totalMediaBytes: 350000,
      verifiedListing: true,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_vid_1").collection("media").doc("video_0").set({
      ownerId: ALICE_UID,
      propertyId: "prop_vid_1",
      kind: "VIDEO_CHUNK",
      chunkIndex: 0,
      totalChunks: 1,
      mimeType: "video/mp4",
      data: "AAAAIGZ0eXBpc29t",
      createdAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("properties").doc("prop_vid_1").collection("media").get());
  await assertFails(
    bobDb.collection("properties").doc("prop_vid_1").collection("media").doc("video_0").delete()
  );

  const chatId = `prop_vid_1_${BOB_UID}`;
  const participants = [BOB_UID, ALICE_UID];
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).set({
      propertyId: "prop_vid_1",
      propertyTitle: "Video Tour Flat",
      buyerId: BOB_UID,
      buyerName: "Bob",
      ownerId: ALICE_UID,
      ownerName: "Alice",
      participantUids: participants,
      lastMessage: "Is this available?",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
});

test("Admin-only isSuspended flag blocks unauthorized access and cannot be modified by regular users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid_001", {
      email: "md.hashim248@gmail.com",
      email_verified: true,
    })
    .firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      role: "OWNER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user cannot set isSuspended on themselves
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isSuspended: true,
      updatedAt: pastDate(1000),
    })
  );

  // Admin suspends Alice
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      isSuspended: true,
      suspendedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Admin can record USER_SUSPEND audit log
  await assertSucceeds(
    adminDb.collection("admin_audit_logs").doc("log_suspend_1").set({
      action: "USER_SUSPEND",
      entityType: "USER",
      entityId: ALICE_UID,
      summary: 'Suspended user "Alice Sharma"',
      details: "isSuspended: true",
      adminEmail: "md.hashim248@gmail.com",
      createdAt: pastDate(1000),
    })
  );

  // Suspended user can read own profile (so app can show Suspended screen)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Suspended user is blocked from updating/deleting own profile or reading/writing properties
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isSuspended: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Bypass Attempt",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
  await assertFails(aliceDb.collection("properties").where("status", "==", "ACTIVE").get());

  // Admin restores access
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      isSuspended: false,
      suspendedAt: null,
      updatedAt: pastDate(200),
    })
  );

  // Restored user can access properties again
  await assertSucceeds(aliceDb.collection("properties").where("status", "==", "ACTIVE").get());
});

