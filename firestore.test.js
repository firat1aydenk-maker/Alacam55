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
const ADMIN_EMAIL = "merhabah5555@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write game collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("businesses").where("active", "==", true).get());
  await assertFails(db.collection("playerPositions").where("publicVisible", "==", true).get());
  await assertFails(db.collection("gameRooms").where("active", "==", true).get());
});

test("User profile isolation and Kotlin create/update payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Samsunlu55",
      walletBalance: 25000,
      deliveriesCompleted: 0,
      totalEarned: 0,
      vehicleType: "SEDAN_RED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 25750,
      deliveriesCompleted: 1,
      totalEarned: 750,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 26000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Business POI purchase, owner rename, and admin verified-email gate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb.collection("businesses").doc("poi_alacam_014").set({
      displayName: "Kardeş Makası",
      category: "Hizmet",
      street: "Atatürk Cad.",
      nameVersion: 1,
      posX: 380,
      posY: 420,
      themeBgHex: "#7F1D1D",
      themeFgHex: "#FDE047",
      weeklyRent: 1500,
      buyPrice: 12000,
      ownerId: "",
      ownerName: "Belediye (Satılık)",
      interiorGame: "",
      active: true,
      updatedAt: now,
    })
  );

  // Filtered list matches Kotlin query
  await assertSucceeds(bobDb.collection("businesses").where("active", "==", true).get());
  // Unfiltered list rejected
  await assertFails(bobDb.collection("businesses").get());

  // Alice buys unowned shop
  await assertSucceeds(
    aliceDb.collection("businesses").doc("poi_alacam_014").update({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot hijack Alice's shop
  await assertFails(
    bobDb.collection("businesses").doc("poi_alacam_014").update({
      ownerId: BOB_UID,
      ownerName: "Bob",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unverified spoof admin cannot rename
  await assertFails(
    spoofAdminDb.collection("businesses").doc("poi_alacam_014").update({
      displayName: "Spoof",
      nameVersion: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified admin can rename any shop
  await assertSucceeds(
    adminDb.collection("businesses").doc("poi_alacam_014").update({
      displayName: "Alaçam Berber",
      nameVersion: 2,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Game rooms lifecycle and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("gameRooms").doc("room_okey_1").set({
      gameType: "OKEY",
      poiId: "poi_alacam_044",
      roomTitle: "Meydan Okey Masası",
      hostUid: ALICE_UID,
      hostName: "Alice",
      buyIn: 500,
      maxSeats: 4,
      memberUids: [ALICE_UID],
      memberNames: ["Alice"],
      status: "WAITING",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("gameRooms").where("active", "==", true).get());
  await assertSucceeds(
    bobDb.collection("gameRooms").doc("room_okey_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: ["Alice", "Bob"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Properties buy/rent/release enforce optimistic version increment and anti-hijack", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("properties").doc("ev_alacam_01").set({
      displayName: "Sahil Daire 1",
      category: "Konut",
      propertyType: "HOME",
      street: "Geyikkoşan Bulv.",
      ownerId: "",
      ownerName: "Satılık",
      tenantId: "",
      tenantName: "",
      salePrice: 16000,
      weeklyRent: 1200,
      version: 1,
      themeBgHex: "#1E3A5F",
      themeFgHex: "#F5C518",
      active: true,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("properties").where("active", "==", true).get());
  await assertFails(bobDb.collection("properties").get());

  // Alice buys at version 1 -> 2
  await assertSucceeds(
    aliceDb.collection("properties").doc("ev_alacam_01").update({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      version: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot steal ownership
  await assertFails(
    bobDb.collection("properties").doc("ev_alacam_01").update({
      ownerId: BOB_UID,
      ownerName: "Bob",
      version: 3,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob rents vacant property (version 2 -> 3)
  await assertSucceeds(
    bobDb.collection("properties").doc("ev_alacam_01").update({
      tenantId: BOB_UID,
      tenantName: "Bob",
      version: 3,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Stale version update rejected
  await assertFails(
    bobDb.collection("properties").doc("ev_alacam_01").update({
      tenantId: "",
      tenantName: "",
      version: 3,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob releases own lease (version 3 -> 4)
  await assertSucceeds(
    bobDb.collection("properties").doc("ev_alacam_01").update({
      tenantId: "",
      tenantName: "",
      version: 4,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Job reward/penalty ledger prevents double-claim via deterministic ID and supports BUSINESS_INCOME", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const ledgerCol = aliceDb.collection("users").doc(ALICE_UID).collection("ledger");

  await assertSucceeds(
    ledgerCol.doc("job_pide001").set({
      userId: ALICE_UID,
      deltaAmount: 950,
      txType: "JOB_REWARD",
      description: "Pide Teslimatı ödülü",
      createdAt: now,
    })
  );

  // Append-only prevents overwriting or deleting same deterministic jobId
  await assertFails(
    ledgerCol.doc("job_pide001").update({
      deltaAmount: 9999,
    })
  );
  await assertFails(ledgerCol.doc("job_pide001").delete());

  // Valid penalty and business shift income
  await assertSucceeds(
    ledgerCol.doc("job_pen001").set({
      userId: ALICE_UID,
      deltaAmount: -250,
      txType: "JOB_PENALTY",
      description: "Süre aşımı cezası",
      createdAt: now,
    })
  );
  await assertSucceeds(
    ledgerCol.doc("shift_001").set({
      userId: ALICE_UID,
      deltaAmount: 650,
      txType: "BUSINESS_INCOME",
      description: "İş başı / komisyon geliri",
      createdAt: now,
    })
  );
});

test("Garage fields and VEHICLE_PURCHASE/FUEL/REPAIR ledger entries enforce allowlists", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);
  const ledgerCol = userDoc.collection("ledger");

  await assertSucceeds(
    userDoc.set({
      userId: ALICE_UID,
      displayName: "Samsunlu55",
      walletBalance: 25000,
      balance: 25000,
      ownedVehicles: ["sedan_red", "courier_bike", "hatchback"],
      activeVehicleId: "hatchback",
      vehicleStates: {
        sedan_red: { fuel: 100, damage: 0 },
        hatchback: { fuel: 85, damage: 12 },
      },
      deliveriesCompleted: 0,
      totalEarned: 0,
      vehicleType: "SEDAN_RED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unknown vehicle ID rejected
  await assertFails(
    userDoc.update({
      activeVehicleId: "rocket_ship",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    ledgerCol.doc("veh_buy_01").set({
      userId: ALICE_UID,
      deltaAmount: -9500,
      txType: "VEHICLE_PURCHASE",
      description: "Şehir Hatchback satın alındı",
      createdAt: now,
    })
  );
  await assertSucceeds(
    ledgerCol.doc("fuel_01").set({
      userId: ALICE_UID,
      deltaAmount: -120,
      txType: "VEHICLE_FUEL",
      description: "Şehir Hatchback yakıt ikmali",
      createdAt: now,
    })
  );
  await assertSucceeds(
    ledgerCol.doc("rep_01").set({
      userId: ALICE_UID,
      deltaAmount: -140,
      txType: "VEHICLE_REPAIR",
      description: "Şehir Hatchback tamir",
      createdAt: now,
    })
  );
});

test("Only verified admin can edit property price, rent, category, and isForSale/isForRent flags", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "merhabah5555@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("properties").doc("poi_alacam_031").set({
      displayName: "Sahil Pide & Fırın",
      category: "Fırın",
      propertyType: "BUSINESS",
      street: "Atatürk Cad. No:12",
      ownerId: "",
      ownerName: "Belediye (Satılık)",
      tenantId: "",
      tenantName: "",
      salePrice: 18000,
      weeklyRent: 2200,
      version: 1,
      nameVersion: 1,
      isForSale: true,
      isForRent: true,
      themeBgHex: "#0F4C5C",
      themeFgHex: "#F5C518",
      active: true,
      updatedAt: now,
    })
  );

  // Regular user cannot alter pricing or sale/rent flags
  await assertFails(
    aliceDb.collection("properties").doc("poi_alacam_031").update({
      salePrice: 100,
      weeklyRent: 50,
      isForSale: false,
      version: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified admin updates name, category, price, rent, flags and bumps version + nameVersion
  await assertSucceeds(
    adminDb.collection("properties").doc("poi_alacam_031").update({
      displayName: "Alaçam Pide Evi",
      category: "Restoran",
      salePrice: 21000,
      weeklyRent: 2500,
      isForSale: false,
      isForRent: true,
      version: 2,
      nameVersion: 2,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Regular user cannot buy property when isForSale == false
  await assertFails(
    aliceDb.collection("properties").doc("poi_alacam_031").update({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      version: 3,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Mini-game MINIGAME_BUYIN and MINIGAME_PAYOUT enforce deterministic IDs, bounds, and atomic wallet consistency", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const ledgerCol = userRef.collection("ledger");
  const matchId = "okey1234";

  await assertSucceeds(
    userRef.set({
      userId: ALICE_UID,
      displayName: "Samsunlu55",
      walletBalance: 5000,
      balance: 5000,
      deliveriesCompleted: 0,
      totalEarned: 0,
      vehicleType: "SEDAN_RED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Atomic buy-in batch (-500, balance 5000 -> 4500)
  const buyBatch = aliceDb.batch();
  buyBatch.update(userRef, { walletBalance: 4500, balance: 4500, updatedAt: new Date(Date.now() - 500) });
  buyBatch.set(ledgerCol.doc(`mgb_${matchId}_${ALICE_UID}`), {
    userId: ALICE_UID,
    deltaAmount: -500,
    txType: "MINIGAME_BUYIN",
    description: "Okey masa giriş ücreti",
    createdAt: now,
  });
  await assertSucceeds(buyBatch.commit());

  // Duplicate mgb_ overwrite blocked
  const dupBuyBatch = aliceDb.batch();
  dupBuyBatch.update(userRef, { walletBalance: 4000, balance: 4000, updatedAt: new Date(Date.now() - 450) });
  dupBuyBatch.set(ledgerCol.doc(`mgb_${matchId}_${ALICE_UID}`), {
    userId: ALICE_UID,
    deltaAmount: -500,
    txType: "MINIGAME_BUYIN",
    description: "Çift giriş denemesi",
    createdAt: now,
  });
  await assertFails(dupBuyBatch.commit());

  // Forged payout without matching wallet update blocked
  await assertFails(
    ledgerCol.doc(`mg_badbal_${ALICE_UID}`).set({
      userId: ALICE_UID,
      deltaAmount: 1400,
      txType: "MINIGAME_PAYOUT",
      description: "Bakiye tutarsız kazanç",
      createdAt: now,
    })
  );

  // Invalid matchId format / non-positive / oversized payout / positive buy-in blocked
  const badIdBatch = aliceDb.batch();
  badIdBatch.update(userRef, { walletBalance: 5900, balance: 5900, updatedAt: new Date(Date.now() - 420) });
  badIdBatch.set(ledgerCol.doc(`mg_x_${ALICE_UID}`), {
    userId: ALICE_UID,
    deltaAmount: 1400,
    txType: "MINIGAME_PAYOUT",
    description: "Kısa matchId",
    createdAt: now,
  });
  await assertFails(badIdBatch.commit());

  const zeroPayBatch = aliceDb.batch();
  zeroPayBatch.update(userRef, { walletBalance: 4500, balance: 4500, updatedAt: new Date(Date.now() - 410) });
  zeroPayBatch.set(ledgerCol.doc(`mg_zero123_${ALICE_UID}`), {
    userId: ALICE_UID,
    deltaAmount: 0,
    txType: "MINIGAME_PAYOUT",
    description: "Sıfır kazanç",
    createdAt: now,
  });
  await assertFails(zeroPayBatch.commit());

  const posBuyBatch = aliceDb.batch();
  posBuyBatch.update(userRef, { walletBalance: 5000, balance: 5000, updatedAt: new Date(Date.now() - 405) });
  posBuyBatch.set(ledgerCol.doc(`mgb_posbuy_${ALICE_UID}`), {
    userId: ALICE_UID,
    deltaAmount: 500,
    txType: "MINIGAME_BUYIN",
    description: "Pozitif giriş hilesi",
    createdAt: now,
  });
  await assertFails(posBuyBatch.commit());

  // Direct client MINIGAME_PAYOUT is strictly BLOCKED (must go through Cloud Function submitMiniGameResult)
  const directPayBatch = aliceDb.batch();
  directPayBatch.update(userRef, { walletBalance: 5900, balance: 5900, totalEarned: 1400, updatedAt: new Date(Date.now() - 400) });
  directPayBatch.set(ledgerCol.doc(`mg_${matchId}_${ALICE_UID}`), {
    userId: ALICE_UID,
    deltaAmount: 1400,
    txType: "MINIGAME_PAYOUT",
    description: "Doğrudan istemci kazanç denemesi",
    createdAt: now,
  });
  await assertFails(directPayBatch.commit());

  // Forged high payout without server verification blocked
  const highPayBatch = aliceDb.batch();
  highPayBatch.update(userRef, { walletBalance: 104500, balance: 104500, updatedAt: new Date(Date.now() - 380) });
  highPayBatch.set(ledgerCol.doc(`mg_hack999_${ALICE_UID}`), {
    userId: ALICE_UID,
    deltaAmount: 100000,
    txType: "MINIGAME_PAYOUT",
    description: "Sahte yüksek ödül",
    createdAt: now,
  });
  await assertFails(highPayBatch.commit());

  // Fraud alerts & server nonces strictly server-only for writes; admin-only read for fraudAlerts
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertFails(aliceDb.collection("fraudAlerts").get());
  await assertFails(aliceDb.collection("fraudAlerts").add({ uid: ALICE_UID, reason: "SPOOF" }));
  await assertFails(adminDb.collection("fraudAlerts").add({ uid: ALICE_UID, reason: "ADMIN_SPOOF" }));
  await assertSucceeds(adminDb.collection("fraudAlerts").get());
  await assertFails(aliceDb.collection("serverNonces").doc("n1").set({ uid: ALICE_UID }));
  await assertFails(userRef.collection("dailyStats").doc("2026-12-30").set({ miniGamePayoutTotal: 0 }));
});

test("Unauthorized isAdmin privilege escalation is strictly blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Blocked on profile create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      walletBalance: 25000,
      deliveriesCompleted: 0,
      totalEarned: 0,
      vehicleType: "SEDAN_RED",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      walletBalance: 25000,
      deliveriesCompleted: 0,
      totalEarned: 0,
      vehicleType: "SEDAN_RED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Blocked on profile update & admins collection write
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ enabled: true }));
});

test("Closed property buy/rent and version skip attacks are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("properties").doc("ev_closed_01").set({
      displayName: "Kapalı Konut",
      category: "Konut",
      propertyType: "HOME",
      street: "Bafra Cad.",
      ownerId: "",
      ownerName: "Belediye",
      tenantId: "",
      tenantName: "",
      salePrice: 12000,
      weeklyRent: 900,
      version: 1,
      nameVersion: 1,
      isForSale: true,
      isForRent: true,
      themeBgHex: "#1E3A5F",
      themeFgHex: "#F5C518",
      active: true,
      updatedAt: now,
    })
  );

  // Version skip (1 -> 3) blocked
  await assertFails(
    aliceDb.collection("properties").doc("ev_closed_01").update({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      version: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin closes both sale and rent
  await assertSucceeds(
    adminDb.collection("properties").doc("ev_closed_01").update({
      isForSale: false,
      isForRent: false,
      version: 2,
      nameVersion: 2,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Buying or renting closed property blocked
  await assertFails(
    aliceDb.collection("properties").doc("ev_closed_01").update({
      ownerId: ALICE_UID,
      ownerName: "Alice",
      version: 3,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("properties").doc("ev_closed_01").update({
      tenantId: ALICE_UID,
      tenantName: "Alice",
      version: 3,
      updatedAt: new Date(Date.now() - 250),
    })
  );
});

test("Zone-scoped playerPositions support shard/AOI subscriptions and reject invalid zoneId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("playerPositions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      posX: 600,
      posY: 460,
      headingDeg: 90,
      vehicleType: "SEDAN_RED",
      zoneId: "zone_meydan",
      roomId: "",
      publicVisible: true,
      updatedAt: now,
    })
  );

  // Invalid zone rejected
  await assertFails(
    bobDb.collection("playerPositions").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      posX: 500,
      posY: 400,
      headingDeg: 0,
      vehicleType: "COURIER_BIKE",
      zoneId: "zone_invalid_99",
      roomId: "",
      publicVisible: true,
      updatedAt: now,
    })
  );

  // Zone-scoped AOI query matches Kotlin subscribeZonePresence()
  await assertSucceeds(
    bobDb
      .collection("playerPositions")
      .where("publicVisible", "==", true)
      .where("zoneId", "==", "zone_meydan")
      .get()
  );
});

// CI / Local Emulator Verification Script:
// npx firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
