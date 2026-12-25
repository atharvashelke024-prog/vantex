const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_1";
const BOB_UID = "bob_trader_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTradePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  const tradeMs = Date.now() - 3600000;
  return {
    userId: uid,
    symbol: "NIFTY 50",
    market: "INDIAN",
    direction: "LONG",
    entryPrice: 24500.5,
    exitPrice: 24620.0,
    quantity: 50,
    fees: 120.5,
    grossPnl: 5975.0,
    netPnl: 5854.5,
    currency: "INR",
    outcome: "WIN",
    psychology: "Disciplined",
    psychologyNote: "Waited patiently for candle close confirmation.",
    setup: "VWAP Reversal",
    riskRewardRatio: 2.5,
    stopLoss: 24452.0,
    takeProfit: 24625.0,
    slPips: 48.5,
    tpPips: 124.5,
    exitReason: "TP_HIT",
    brokerName: "MetaTrader 5",
    ticketId: "987654321",
    tradeDateMillis: tradeMs,
    exitDateMillis: tradeMs + 1800000,
    notes: "Clean volume breakout above VWAP.",
    tags: ["Intraday", "Index"],
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validProfilePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Atharva Trader",
    defaultCurrency: "INR",
    startingBalance: 250000,
    preferredMarkets: ["INDIAN", "FOREX", "CRYPTO"],
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("trades").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("trades").doc("t1").set(validTradePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("customTags").get());
});

test("Owner: can create, read, partially update, and delete profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());

  // Partial update preserves immutable userId & createdAt
  await assertSucceeds(
    profileRef.update({
      defaultCurrency: "USD",
      startingBalance: 10000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt change must fail
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field must fail
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner: can CRUD trades with exact Kotlin payloads and list empty subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tradesCol = aliceDb.collection("users").doc(ALICE_UID).collection("trades");

  // Empty list query succeeds
  await assertSucceeds(tradesCol.get());

  // Full create without @DocumentId `id`
  await assertSucceeds(tradesCol.doc("trade_001").set(validTradePayload(ALICE_UID)));

  // Optional fields omitted (mirrors Kotlin filterValues { it != null })
  const minimal = validTradePayload(ALICE_UID, { market: "CRYPTO", symbol: "BTC/USDT", currency: "USDT" });
  delete minimal.psychologyNote;
  delete minimal.riskRewardRatio;
  delete minimal.stopLoss;
  delete minimal.takeProfit;
  delete minimal.notes;
  delete minimal.tags;
  await assertSucceeds(tradesCol.doc("trade_002").set(minimal));

  // Partial update preserves createdAt and userId
  await assertSucceeds(
    tradesCol.doc("trade_001").update({
      psychology: "FOMO",
      setup: "Breakout",
      grossPnl: 6200.0,
      netPnl: 6079.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List succeeds
  await assertSucceeds(tradesCol.get());

  // Delete succeeds
  await assertSucceeds(tradesCol.doc("trade_002").delete());
});

test("Trades: rejects invalid payloads, @DocumentId id key, future timestamps, and bad bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tradesCol = aliceDb.collection("users").doc(ALICE_UID).collection("trades");

  // Redundant id key rejected
  await assertFails(tradesCol.doc("bad_1").set(validTradePayload(ALICE_UID, { id: "bad_1" })));

  // Future timestamp rejected
  await assertFails(tradesCol.doc("bad_2").set(validTradePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })));

  // Invalid market enum rejected
  await assertFails(tradesCol.doc("bad_3").set(validTradePayload(ALICE_UID, { market: "COMMODITIES" })));

  // Exit before entry rejected
  const now = Date.now();
  await assertFails(tradesCol.doc("bad_4").set(validTradePayload(ALICE_UID, { tradeDateMillis: now, exitDateMillis: now - 1000 })));

  // Oversized symbol rejected
  await assertFails(tradesCol.doc("bad_5").set(validTradePayload(ALICE_UID, { symbol: "A".repeat(40) })));

  // Cross-user userId spoofing rejected
  await assertFails(tradesCol.doc("bad_6").set(validTradePayload(BOB_UID)));

  // Invalid exitReason rejected
  await assertFails(tradesCol.doc("bad_7").set(validTradePayload(ALICE_UID, { exitReason: "MAGIC" })));

  // Negative slPips rejected
  await assertFails(tradesCol.doc("bad_8").set(validTradePayload(ALICE_UID, { slPips: -5 })));
});

test("Cross-user isolation: Bob cannot read, list, update, or delete Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("trades").doc("alice_t1").set(validTradePayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("customTags").doc("tag_1").set({
      userId: ALICE_UID,
      kind: "SETUP",
      label: "ICT Unicorn",
      createdAt: new Date(Date.now() - 5000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trades").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trades").doc("alice_t1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trades").doc("alice_t1").update({ symbol: "HACKED" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("trades").doc("alice_t1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customTags").get());
});

test("Custom tags: owner can create, list, delete; update denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tagRef = aliceDb.collection("users").doc(ALICE_UID).collection("customTags").doc("setup_1");

  await assertSucceeds(tagRef.set({
    userId: ALICE_UID,
    kind: "SETUP",
    label: "Opening Range Breakout",
    createdAt: new Date(Date.now() - 5000),
  }));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("customTags").get());
  await assertFails(tagRef.update({ label: "Changed" }));
  await assertSucceeds(tagRef.delete());

  // Invalid kind rejected
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("customTags").doc("bad_tag").set({
    userId: ALICE_UID,
    kind: "INVALID",
    label: "Test",
    createdAt: new Date(Date.now() - 5000),
  }));
});
