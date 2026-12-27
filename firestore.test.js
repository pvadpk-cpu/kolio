const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_folio_1";
const BOB_UID = "bob_folio_2";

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

test("Unauthenticated users cannot read or write entries or reminders", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(db.collection("users").doc(ALICE_UID).collection("entries").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("entries").doc("e1").set({
      title: "Sneaky entry",
      content: "Should fail",
      mood: "calm",
      entryDate: "2026-12-27",
      tags: [],
      hasReminder: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, list, update, and delete DiaryEntry matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const entryRef = aliceDb.collection("users").doc(ALICE_UID).collection("entries").doc("entry_1");

  // Create without @DocumentId `id`
  await assertSucceeds(
    entryRef.set({
      title: "Morning Coffee in Kyoto",
      content: "# Quiet Morning\nWarm light across **wooden shutters**.",
      mood: "grateful",
      entryDate: "2026-12-27",
      tags: ["travel", "morning"],
      hasReminder: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List matches repository query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("entries").get()
  );

  // Partial update preserves immutable createdAt
  await assertSucceeds(
    entryRef.update({
      title: "Morning Tea in Kyoto",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject changing createdAt
  await assertFails(
    entryRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId `id` on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("entries").doc("entry_bad").set({
      id: "entry_bad",
      title: "Invalid",
      content: "Extra id key",
      mood: "calm",
      entryDate: "2026-12-27",
      tags: [],
      hasReminder: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid mood enum & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("entries").doc("entry_mood").set({
      title: "Bad mood",
      content: "Test",
      mood: "furious",
      entryDate: "2026-12-27",
      tags: [],
      hasReminder: false,
      createdAt: created,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(entryRef.delete());
});

test("Owner can manage ScheduledReminder including optional note and linkedEntryId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const remRef = aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1");

  // Create with optional fields omitted
  await assertSucceeds(
    remRef.set({
      title: "Reflect on the year",
      triggerDate: "2026-12-31",
      triggerTime: "20:00",
      triggerAtEpochMs: Date.now() + 86400000,
      recurrence: "yearly",
      alertRead: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update alertRead and attach optional note/linkedEntryId
  await assertSucceeds(
    remRef.update({
      note: "Check last December's goals",
      linkedEntryId: "entry_1",
      alertRead: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid time format
  await assertFails(
    remRef.update({
      triggerTime: "25:99",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(remRef.delete());
});

test("Cross-user access to another user's entries and reminders is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 10000);
    await db.collection("users").doc(BOB_UID).collection("entries").doc("bob_e1").set({
      title: "Private",
      content: "Bob only",
      mood: "reflective",
      entryDate: "2026-12-27",
      tags: [],
      hasReminder: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(BOB_UID).collection("reminders").doc("bob_r1").set({
      title: "Private alert",
      triggerDate: "2026-12-28",
      triggerTime: "09:00",
      triggerAtEpochMs: Date.now() + 3600000,
      recurrence: "once",
      alertRead: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("entries").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("entries").doc("bob_e1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("entries").doc("bob_e1").delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("reminders").doc("bob_r1").get());
});
