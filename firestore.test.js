const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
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

test("app_config/{security,wallet_limits,support_links} allow single-doc get only and block list/writes/other docs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("app_config").doc("security").set({
      defaultFallbackUpi: "adityakumar28yt-2@okicici",
      multiQrSlots: [
        {
          label: "Primary QR",
          upiId: "adityakumar28yt-2@okicici",
          qrImageUrl: "https://example.com/qr1.png",
          isActive: "YES",
        },
      ],
    });
    await db.collection("app_config").doc("wallet_limits").set({
      minDeposit: 10,
      maxDeposit: 500,
      minWithdrawal: 50,
      maxWithdrawal: 300,
    });
    await db.collection("app_config").doc("support_links").set({
      telegram: "https://t.me/survivetimeofficial",
      whatsapp: "https://wa.me/916203098554",
      youtube: "https://www.youtube.com/@survivetime",
      instagram: "https://instagram.com/survivetime",
      tagline: "Free Fire Multi-Mode Esports & Custom Tournaments",
      appShareLink: "https://survivetime.app/download",
    });
  });

  const clientDb = testEnv.unauthenticatedContext().firestore();

  // Allowed: exact single-document get on the 3 hybrid config documents
  await assertSucceeds(clientDb.collection("app_config").doc("security").get());
  await assertSucceeds(clientDb.collection("app_config").doc("wallet_limits").get());
  await assertSucceeds(clientDb.collection("app_config").doc("support_links").get());

  // Denied: listing collection, reading unknown/legacy docs, and all client writes
  await assertFails(clientDb.collection("app_config").get());
  await assertFails(clientDb.collection("app_config").doc("other").get());
  await assertFails(clientDb.collection("app_config").doc("main").get());
  await assertFails(
    clientDb.collection("app_config").doc("security").set({ defaultFallbackUpi: "evil@upi" })
  );
  await assertFails(
    clientDb.collection("app_config").doc("wallet_limits").update({ minDeposit: 1 })
  );
  await assertFails(
    clientDb.collection("app_config").doc("support_links").delete()
  );
});

test("admin_gate/config allows single-document get and blocks list/writes/other docs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admin_gate").doc("config").set({
      authorizedPhone: "6203098554",
      pinSha256: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      pinSalt: "demo-salt",
      enabled: true,
      maxAttempts: 5,
    });
  });

  const clientDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(clientDb.collection("admin_gate").doc("config").get());

  await assertFails(clientDb.collection("admin_gate").get());
  await assertFails(clientDb.collection("admin_gate").doc("backup").get());
  await assertFails(
    clientDb.collection("admin_gate").doc("config").update({ enabled: false })
  );
  await assertFails(
    clientDb.collection("admin_gate").doc("config").set({ authorizedPhone: "9999999999" })
  );
  await assertFails(clientDb.collection("admin_gate").doc("config").delete());
});

test("telemetry_logs and all Supabase-only collections are strictly denied in Firestore", async () => {
  const clientDb = testEnv.unauthenticatedContext().firestore();
  const authedDb = testEnv.authenticatedContext("some_uid").firestore();

  for (const col of [
    "telemetry_logs",
    "users",
    "players",
    "profiles",
    "wallets",
    "wallet_requests",
    "wallet_ledger",
    "ledger",
    "tournaments",
    "leaderboard",
    "notices",
    "banned_phones",
  ]) {
    await assertFails(clientDb.collection(col).get());
    await assertFails(clientDb.collection(col).doc("doc_1").get());
    await assertFails(clientDb.collection(col).doc("doc_1").set({ test: true }));
    await assertFails(authedDb.collection(col).get());
    await assertFails(authedDb.collection(col).doc("doc_1").set({ test: true }));
  }
});
