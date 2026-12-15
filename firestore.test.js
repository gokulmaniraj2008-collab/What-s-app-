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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauth",
      email: "a@b.com",
      themeMode: "SYSTEM",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner can create and partially update UserProfile; cross-user and tampered payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Gokul",
      email: "gokul@example.com",
      businessName: "Relay Desk Support",
      themeMode: "LIGHT",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "DARK",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user get/update/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      themeMode: "LIGHT",
      updatedAt: pastDate(500),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "SYSTEM",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("AiSettings and IntegrationConfig allow owner CRUD and block cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("ai").set({
      userId: ALICE_UID,
      defaultLanguage: "TANGLISH",
      systemPrompt: "Reply politely in English, Tamil, or Tanglish.",
      tone: "FRIENDLY",
      useKnowledgeBase: true,
      autoReplyEnabled: false,
      maxReplySentences: 4,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("integrations").doc("whatsapp").set({
      userId: ALICE_UID,
      provider: "WHATSAPP_CLOUD_API",
      configured: false,
      autoReplyEnabled: false,
      phoneNumberId: "",
      businessAccountId: "",
      webhookVerifyToken: "verify_123",
      status: "NOT_CONFIGURED",
      statusMessage: "Not configured yet.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("integrations").doc("whatsapp").update({
      configured: true,
      phoneNumberId: "1234567890",
      accessToken: "EAAB_test_token",
      status: "CONNECTED",
      statusMessage: "Verified via Meta Graph API",
      lastCheckedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("integrations").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("ai").get());
});

test("Conversations and Messages enforce parent existence, immutability, and query isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Orphaned message without parent conversation must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("missing_conv")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        conversationId: "missing_conv",
        sender: "USER",
        content: "Hello",
        language: "ENGLISH",
        deliveryStatus: "LOCAL",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Create conversation (no @DocumentId id field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Customer Support - Tamil",
      channel: "AI_CHAT",
      language: "TAMIL",
      status: "OPEN",
      lastMessagePreview: "Vanakkam!",
      unreadCount: 0,
      aiResponseCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create message under existing conversation
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        conversationId: "conv_1",
        sender: "AI",
        content: "வணக்கம்! உங்களுக்கு எப்படி உதவலாம்?",
        language: "TAMIL",
        deliveryStatus: "LOCAL",
        modelUsed: "gemini-4-hydrogen",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Reject extra `id` field matching @DocumentId trap
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Invalid ID payload",
      channel: "AI_CHAT",
      language: "ENGLISH",
      status: "OPEN",
      lastMessagePreview: "Hi",
      unreadCount: 0,
      aiResponseCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List queries succeed for owner, fail for Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").orderBy("updatedAt", "desc").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .orderBy("createdAt", "asc")
      .get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("Contacts, KnowledgeBase, and immutable ActivityLogs enforce schema and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_1").set({
      userId: ALICE_UID,
      name: "Karthik",
      phoneNumber: "+919876543210",
      preferredLanguage: "TANGLISH",
      notes: "Order #402 enquiry",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("knowledge_base").doc("kb_1").set({
      userId: ALICE_UID,
      title: "Store Hours",
      category: "Support",
      content: "Open 9 AM to 9 PM IST daily.",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").set({
      userId: ALICE_UID,
      action: "AI_REPLY_GENERATED",
      category: "AI",
      detail: "Generated Tanglish response using Gemini.",
      status: "SUCCESS",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Activity logs are append-only (updates forbidden)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").update({
      detail: "Tampered",
      updatedAt: pastDate(500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("knowledge_base").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").get());
});
