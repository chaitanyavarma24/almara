const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_wardrobe_1";
const BOB_UID = "bob_wardrobe_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write clothing items", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).collection("clothing_items").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("clothing_items").doc("item_1").set({
      userId: ALICE_UID,
      name: "White Shirt",
      categoryGroup: "TOPS",
      subcategory: "Shirts",
      quantity: 1,
      status: "AVAILABLE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete clothing item; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  const itemRef = aliceDb.collection("users").doc(ALICE_UID).collection("clothing_items").doc("shirt_1");
  await assertSucceeds(
    itemRef.set({
      userId: ALICE_UID,
      name: "Oxford White Shirt",
      categoryGroup: "TOPS",
      subcategory: "Shirts",
      quantity: 1,
      color: "White",
      status: "AVAILABLE",
      favorite: true,
      wearCount: 0,
      laundryCount: 0,
      updatedAtMillis: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    itemRef.update({
      status: "WASHING",
      laundryCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    itemRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    itemRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner list succeeds on user-scoped subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clothing_items").get()
  );

  // Cross-user read/write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("clothing_items").doc("shirt_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("clothing_items").doc("shirt_1").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(itemRef.delete());
});

test("Wear logs are immutable once created", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("wear_logs").doc("log_1");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      dateEpochDay: 20000,
      wornAtEpochMillis: Date.now() - 1000,
      outfitNameSnapshot: "Office Look",
      itemNamesSnapshotCsv: "Oxford White Shirt||Navy Trousers",
      occasion: "Work",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(logRef.update({ occasion: "Changed" }));
  await assertFails(logRef.delete());
});

test("Outfits and calendar events reject invalid userId spoofing and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("outfits").doc("o_1").set({
      userId: BOB_UID,
      name: "Spoofed",
      occasion: "Casual",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("calendar_events").doc("e_1").set({
      userId: ALICE_UID,
      title: "Future TS",
      dateEpochDay: 20010,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});
