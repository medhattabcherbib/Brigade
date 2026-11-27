const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "chef_alice_123";
const BOB_UID = "chef_bob_456";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// 1. Unauthenticated access denied across all collections
test("Unauthenticated user: denied read and write across all kitchen collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/orders`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/haccp_logs`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/prep_tasks`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/inventory_items`).get());

  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/orders/order_1`).set({
      userId: ALICE_UID,
      ticketNumber: "#101",
      tableNumber: "Table 4",
      station: "CHAUD",
      dishes: ["1x Côte de boeuf"],
      priority: "NORMAL",
      status: "EN_ATTENTE",
      timestamp: past,
      updatedAt: past,
    })
  );
});

// 2. Order: Create, partial status update, terminal SERVI lock, @DocumentId trap, cross-user denial
test("Order: valid Kotlin payloads succeed; terminal state lock, shadow fields, and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Create without optional notes and without @DocumentId "id"
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_1`).set({
      userId: ALICE_UID,
      ticketNumber: "#101",
      tableNumber: "Table 12",
      station: "CHAUD",
      dishes: ["2x Magret de canard", "1x Risotto cèpes"],
      priority: "URGENT",
      status: "EN_ATTENTE",
      timestamp: created,
      updatedAt: created,
    })
  );

  // Query list matches Kotlin repository
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/orders`).get());

  // Cross-user read & write must fail
  await assertFails(bobDb.collection(`users/${ALICE_UID}/orders`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/orders/order_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/orders/order_1`).update({
      status: "EN_COURS",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId "id" field or empty dishes
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_bad_id`).set({
      id: "order_bad_id",
      userId: ALICE_UID,
      ticketNumber: "#102",
      tableNumber: "Table 2",
      station: "FROID",
      dishes: ["1x Tartare de dorade"],
      priority: "NORMAL",
      status: "EN_ATTENTE",
      timestamp: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_empty_dishes`).set({
      userId: ALICE_UID,
      ticketNumber: "#102",
      tableNumber: "Table 2",
      station: "FROID",
      dishes: [],
      priority: "NORMAL",
      status: "EN_ATTENTE",
      timestamp: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_future`).set({
      userId: ALICE_UID,
      ticketNumber: "#103",
      tableNumber: "Table 3",
      station: "FROID",
      dishes: ["1x Salade"],
      priority: "NORMAL",
      status: "EN_ATTENTE",
      timestamp: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Partial status update: EN_ATTENTE -> EN_COURS -> PRET -> SERVI
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_1`).update({
      status: "EN_COURS",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject immutable timestamp modification
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_1`).update({
      status: "PRET",
      timestamp: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_1`).update({
      status: "SERVI",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state locking: once SERVI, updates must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/orders/order_1`).update({
      status: "EN_COURS",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Delete remains allowed by owner
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/orders/order_1`).delete());
});

// 3. HACCP Logs: Create with numeric temperature, compliant flag, optional correctiveAction
test("HaccpLog: valid payloads succeed; out-of-range temp and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/haccp_logs/log_1`).set({
      userId: ALICE_UID,
      equipmentName: "Chambre froide positive #1",
      controlType: "FROID_POSITIF",
      temperatureC: 2.8,
      compliant: true,
      operatorName: "Chef Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/haccp_logs`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/haccp_logs`).get());

  // Update with corrective action
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/haccp_logs/log_1`).update({
      equipmentName: "Chambre froide positive #1",
      controlType: "FROID_POSITIF",
      temperatureC: 6.5,
      compliant: false,
      correctiveAction: "Porte refermée et vérification groupe froid",
      operatorName: "Chef Alice",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Out-of-bounds temperature fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/haccp_logs/log_bad`).set({
      userId: ALICE_UID,
      equipmentName: "Four",
      controlType: "MAINTIEN_CHAUD",
      temperatureC: 999,
      compliant: true,
      operatorName: "Chef Alice",
      createdAt: now,
      updatedAt: now,
    })
  );
});

// 4. Prep Tasks: Create, toggle completed, edit, cross-user denial
test("PrepTask: valid payloads and partial toggle succeed; cross-user and invalid station fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/prep_tasks/prep_1`).set({
      userId: ALICE_UID,
      title: "Réduire jus de veau",
      station: "CHAUD",
      quantityLabel: "4 L",
      priority: "HAUTE",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/prep_tasks`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/prep_tasks/prep_1`).get());

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/prep_tasks/prep_1`).update({
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid station fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/prep_tasks/prep_bad`).set({
      userId: ALICE_UID,
      title: "Test",
      station: "UNKNOWN",
      quantityLabel: "1 kg",
      priority: "NORMALE",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

// 5. Inventory Items: Create, quick quantity update, negative quantity rejected
test("InventoryItem: valid payloads and quick adjustment succeed; negative quantity and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/inventory_items/inv_1`).set({
      userId: ALICE_UID,
      name: "Beurre AOP Charentes",
      category: "FRAIS",
      quantity: 12.0,
      minThreshold: 4.0,
      unit: "kg",
      supplier: "Maison Bordier",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/inventory_items`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/inventory_items`).get());

  // Quick quantity decrement
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/inventory_items/inv_1`).update({
      quantity: 3.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Negative quantity must fail
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/inventory_items/inv_1`).update({
      quantity: -1.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
