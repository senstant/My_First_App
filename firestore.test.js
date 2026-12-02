const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_veloura_1";
const BOB_UID = "bob_veloura_2";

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

test("Unauthenticated user: denied across wishlist, cart, addresses, and orders", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/wishlist`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/cart`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/addresses`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/orders`).get());

  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/cart`).doc("c1").set({
      productId: "solstice_camel_trench",
      title: "Solstice Wool Trench",
      subtitle: "Double-Faced Italian Virgin Wool",
      imageKey: "img_prod_trench",
      unitPriceCents: 89000,
      quantity: 1,
      selectedSize: "M",
      selectedColor: "Warm Camel",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Wishlist: owner can create, list, and delete; ghost fields and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("solstice_camel_trench")
      .set({
        productId: "solstice_camel_trench",
        title: "Solstice Wool Trench",
        subtitle: "Double-Faced Italian Virgin Wool",
        category: "Outerwear",
        imageKey: "img_prod_trench",
        priceCents: 89000,
        createdAt: past,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .orderBy("createdAt", "desc")
      .get()
  );

  // Cross-user read/delete must fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("wishlist").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("solstice_camel_trench")
      .delete()
  );

  // Ghost field (@DocumentId `id`) rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("monolith_leather_tote")
      .set({
        id: "monolith_leather_tote",
        productId: "monolith_leather_tote",
        title: "Monolith Architectural Tote",
        subtitle: "Full-Grain Tuscan Leather",
        category: "Leather Goods",
        imageKey: "img_prod_tote",
        priceCents: 64000,
        createdAt: past,
      })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("alps_cashmere_crew")
      .set({
        productId: "alps_cashmere_crew",
        title: "Alps Ribbed Cashmere Knit",
        subtitle: "12-Gauge Cashmere",
        category: "Outerwear",
        imageKey: "img_prod_sweater",
        priceCents: 34000,
        createdAt: new Date(Date.now() + 60000),
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("wishlist")
      .doc("solstice_camel_trench")
      .delete()
  );
});

test("Cart: owner can create, partial update quantity, list, and delete; price tampering fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const cartRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("cart")
    .doc("cart_item_1");

  await assertSucceeds(
    cartRef.set({
      productId: "monolith_leather_tote",
      title: "Monolith Architectural Tote",
      subtitle: "Full-Grain Tuscan Vegetable Leather",
      imageKey: "img_prod_tote",
      unitPriceCents: 64000,
      quantity: 1,
      selectedSize: "One Size",
      selectedColor: "Cognac",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update matching ShopRepository.updateCartQuantity
  await assertSucceeds(
    cartRef.update({
      quantity: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Tampering unitPriceCents or createdAt fails
  await assertFails(
    cartRef.update({
      unitPriceCents: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    cartRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    cartRef.update({
      quantity: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cart")
      .orderBy("createdAt", "desc")
      .get()
  );
  await assertSucceeds(cartRef.delete());
});

test("Addresses & Orders: owner CRUD and order immutability / terminal lock enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const addrRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("addresses")
    .doc("addr_1");

  await assertSucceeds(
    addrRef.set({
      label: "Home",
      fullName: "Aria Rahman",
      street: "42 Mercer Street",
      city: "New York",
      postalCode: "10013",
      phone: "+1 212 555 0144",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Order without optional promoCode (mirrors .filterValues { it != null })
  const orderRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("orders")
    .doc("order_1");

  await assertSucceeds(
    orderRef.set({
      orderNumber: "VLR-482910",
      status: "confirmed",
      itemsSummary: "1x Solstice Wool Trench (M)",
      itemCount: 1,
      subtotalCents: 89000,
      discountCents: 0,
      shippingCents: 0,
      totalCents: 89000,
      shippingAddress: "Aria Rahman · 42 Mercer Street, New York 10013 · +1 212 555 0144",
      paymentLabel: "Google Pay Express",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Order with promoCode succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("orders")
      .doc("order_2")
      .set({
        orderNumber: "VLR-992104",
        status: "confirmed",
        itemsSummary: "1x Aurelia Automatic 38mm (38mm)",
        itemCount: 1,
        subtotalCents: 78000,
        discountCents: 11700,
        shippingCents: 0,
        totalCents: 66300,
        shippingAddress: "Aria Rahman · 42 Mercer Street, New York 10013 · +1 212 555 0144",
        paymentLabel: "Visa •••• 4242",
        promoCode: "ATELIER15",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user read fails; deleting order fails; tampering totalCents fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("orders").get());
  await assertFails(orderRef.delete());
  await assertFails(
    orderRef.update({
      totalCents: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock after delivered
  await assertSucceeds(
    orderRef.update({
      status: "delivered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    orderRef.update({
      status: "confirmed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
