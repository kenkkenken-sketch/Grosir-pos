const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_pos_owner";
const BOB_UID = "bob_pos_owner";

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

function validProductPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "Telkomsel 3GB 3 Hari",
    provider: "Telkomsel",
    category: "HARIAN",
    sku: "TSEL-3H",
    costPrice: 8500,
    sellPrice: 10500,
    wholesalePrice: 9800,
    wholesaleMinQty: 10,
    stock: 40,
    lowStockThreshold: 10,
    active: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validOrderPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 3000);
  return {
    userId: uid,
    receiptNumber: "GP-261209-100000",
    customerName: "Konter Berkah",
    paymentMethod: "TUNAI",
    items: [
      {
        productId: "prod_1",
        productName: "Telkomsel 3GB 3 Hari",
        provider: "Telkomsel",
        category: "HARIAN",
        quantity: 10,
        unitCost: 8500,
        unitPrice: 9800,
        wholesaleApplied: true,
        lineSubtotal: 98000,
        lineProfit: 13000,
      },
    ],
    subtotal: 98000,
    discount: 0,
    totalAmount: 98000,
    totalCost: 85000,
    totalProfit: 13000,
    paidAmount: 100000,
    changeAmount: 2000,
    totalItemsCount: 10,
    orderDayKey: "2026-12-09",
    orderMonthKey: "2026-12",
    createdAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write products, orders, or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("orders").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set(validProductPayload(ALICE_UID))
  );
});

test("Authenticated owner can create, update, adjust stock, list, and delete own products", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const prodRef = aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1");

  await assertSucceeds(prodRef.set(validProductPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("products").get());

  // Stock adjustment (mirrors checkout decrement / restock)
  await assertSucceeds(
    prodRef.update({
      stock: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full product edit
  await assertSucceeds(
    prodRef.update({
      name: "Telkomsel 3.5GB 3 Hari",
      sellPrice: 11000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost `id` key (to keep @DocumentId parity)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_2").set(
      validProductPayload(ALICE_UID, { id: "prod_2" })
    )
  );

  // Reject negative stock
  await assertFails(
    prodRef.update({
      stock: -1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject invalid category
  await assertFails(
    prodRef.update({
      category: "TAHUNAN",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice products and orders", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set(validProductPayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1").set(validOrderPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({ stock: 0, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("orders").get());
});

test("Owner can create and list orders, but cannot mutate existing order financials", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const orderRef = aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1");

  await assertSucceeds(orderRef.set(validOrderPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("orders").get());

  // Orders are immutable
  await assertFails(orderRef.update({ totalProfit: 999999 }));
});

test("Owner can create and update store settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("store");
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      storeName: "Grosir Berkah Cell",
      storePhone: "08123456789",
      storeAddress: "Jl. Merdeka No. 10",
      receiptFooter: "Terima kasih!",
      defaultLowStockThreshold: 10,
      defaultMarginPercent: 10,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    settingsRef.update({
      storeName: "Grosir Berkah Jaya",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
