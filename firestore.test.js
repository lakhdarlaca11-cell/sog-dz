const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validListingPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    sellerName: "أمين بن علي",
    title: "هيونداي كريتا 2023 حالة ممتازة",
    description: "سيارة نظيفة جداً، صيانة دورية في الوكالة، جميع الوثائق متوفرة.",
    priceDzd: 3850000,
    negotiable: true,
    category: "cars",
    condition: "like_new",
    wilayaCode: 16,
    wilayaName: "الجزائر",
    commune: "باب الزوار",
    contactPhone: "0550123456",
    imagePreset: "car",
    status: "active",
    viewsCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("listings").where("status", "==", "active").get());
  await assertFails(unauthDb.collection("listings").doc("ad_1").set(validListingPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get());
});

test("User profile is strictly isolated to its owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أمين بن علي",
      email: "amin@example.dz",
      phone: "0550123456",
      wilayaCode: 16,
      wilayaName: "الجزائر",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "أمين الجزائر",
      wilayaCode: 31,
      wilayaName: "وهران",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Time",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Listings: owner create, partial edit, status transitions, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_1").set(validListingPayload(ALICE_UID))
  );

  // Reject ghost field / @DocumentId id field
  await assertFails(
    aliceDb.collection("listings").doc("ad_ghost").set(
      validListingPayload(ALICE_UID, { id: "ad_ghost", isVerified: true })
    )
  );

  // Reject spoofing another seller's userId
  await assertFails(
    bobDb.collection("listings").doc("ad_spoof").set(validListingPayload(ALICE_UID))
  );

  // Reject invalid wilayaCode (> 58)
  await assertFails(
    aliceDb.collection("listings").doc("ad_bad_wilaya").set(
      validListingPayload(ALICE_UID, { wilayaCode: 99 })
    )
  );

  // Owner partial edit succeeds
  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_1").update({
      title: "هيونداي كريتا 2023 بسعر مخفض",
      priceDzd: 3750000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-owner cannot edit or delete
  await assertFails(
    bobDb.collection("listings").doc("ad_1").update({
      priceDzd: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("listings").doc("ad_1").delete());

  // Mark as sold then archived; archived is terminally locked
  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_1").update({
      status: "sold",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_1").update({
      status: "archived",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("listings").doc("ad_1").update({
      title: "Edit after archived",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Listings queries: active browse & owner filter succeed; unfiltered fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_active").set(validListingPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_sold").set(validListingPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_sold").update({
      status: "sold",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Matches Kotlin marketplace browse query
  await assertSucceeds(
    bobDb.collection("listings").where("status", "==", "active").get()
  );

  // Matches Kotlin "My Ads" query
  await assertSucceeds(
    aliceDb.collection("listings").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query rejected
  await assertFails(bobDb.collection("listings").get());

  // Non-owner cannot read someone else's sold listing
  await assertFails(bobDb.collection("listings").doc("ad_sold").get());
  await assertSucceeds(aliceDb.collection("listings").doc("ad_sold").get());
});

test("Favorites subcollection is isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("ad_1").set({
      listingId: "ad_1",
      title: "شقة F3 مطلة على البحر",
      priceDzd: 14500000,
      category: "realestate",
      wilayaCode: 31,
      wilayaName: "وهران",
      imagePreset: "apartment",
      sellerName: "سارة",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );

  // Bob cannot read or delete Alice's favorites
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("favorites").doc("ad_1").delete()
  );

  // Alice can delete her favorite
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("ad_1").delete()
  );
});

test("Inquiries: buyer sends offer to seller; only buyer and seller can read", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 2000);

  // Alice posts listing
  await assertSucceeds(
    aliceDb.collection("listings").doc("ad_car").set(validListingPayload(ALICE_UID))
  );

  // Self-inquiry rejected
  await assertFails(
    aliceDb.collection("listings").doc("ad_car").collection("inquiries").doc("inq_self").set({
      listingId: "ad_car",
      listingTitle: "هيونداي كريتا 2023",
      buyerId: ALICE_UID,
      buyerName: "أمين",
      sellerId: ALICE_UID,
      message: "عرض ذاتي",
      createdAt: now,
    })
  );

  // Bob sends valid offer
  await assertSucceeds(
    bobDb.collection("listings").doc("ad_car").collection("inquiries").doc("inq_1").set({
      listingId: "ad_car",
      listingTitle: "هيونداي كريتا 2023",
      buyerId: BOB_UID,
      buyerName: "كريم",
      sellerId: ALICE_UID,
      message: "هل السعر قابل للتفاوض إذا كان الدفع نقداً؟",
      offerDzd: 3600000,
      createdAt: now,
    })
  );

  // Seller query & buyer query succeed
  await assertSucceeds(
    aliceDb
      .collection("listings")
      .doc("ad_car")
      .collection("inquiries")
      .where("sellerId", "==", ALICE_UID)
      .get()
  );
  await assertSucceeds(
    bobDb
      .collection("listings")
      .doc("ad_car")
      .collection("inquiries")
      .where("buyerId", "==", BOB_UID)
      .get()
  );

  // Third party cannot read or list
  await assertFails(
    charlieDb.collection("listings").doc("ad_car").collection("inquiries").doc("inq_1").get()
  );
  await assertFails(
    charlieDb.collection("listings").doc("ad_car").collection("inquiries").get()
  );
});
