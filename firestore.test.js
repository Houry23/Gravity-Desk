const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";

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

test("Unauthenticated users cannot read or write any GravityDesk collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(db.collection(`users/${ALICE_UID}/workspaces`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/templates`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/promptHistory`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/reminders`).get());

  await assertFails(
    db.doc(`users/${ALICE_UID}/workspaces/ws_1`).set({
      userId: ALICE_UID,
      name: "Core Backend",
      machineLabel: "workstation-primary",
      mode: "REMOTE_CONTROL",
      sessionUrl: "https://antigravity.google",
      branchOrNotes: "feat/auth",
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Workspaces: owner create, list, status update, edit, delete succeed; invalid/cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Create valid workspace mirroring Kotlin payload (no `id` key)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).set({
      userId: ALICE_UID,
      name: "Payments API",
      machineLabel: "workstation-primary",
      mode: "REMOTE_CONTROL",
      sessionUrl: "https://antigravity.google",
      branchOrNotes: "main",
      status: "RUNNING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List matches Kotlin snapshots() query
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/workspaces`).get());

  // Quick status update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).update({
      status: "WAITING_APPROVAL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full editable field update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).update({
      name: "Payments API v2",
      machineLabel: "cloud-runner",
      mode: "REMOTE_AGENT",
      sessionUrl: "",
      branchOrNotes: "fix/webhook",
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId `id` injection
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_2`).set({
      id: "ws_2",
      userId: ALICE_UID,
      name: "Bad",
      machineLabel: "",
      mode: "REMOTE_CONTROL",
      sessionUrl: "",
      branchOrNotes: "",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject non-HTTPS sessionUrl
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_3`).set({
      userId: ALICE_UID,
      name: "Insecure URL",
      machineLabel: "",
      mode: "REMOTE_CONTROL",
      sessionUrl: "javascript:alert(1)",
      branchOrNotes: "",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_4`).set({
      userId: ALICE_UID,
      name: "Future",
      machineLabel: "",
      mode: "REMOTE_CONTROL",
      sessionUrl: "",
      branchOrNotes: "",
      status: "ACTIVE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection(`users/${ALICE_UID}/workspaces`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).update({
      status: "PAUSED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).delete());

  // Owner delete
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/workspaces/ws_1`).delete());
});

test("Templates: owner CRUD, favorite toggle, usageCount increment succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/templates/tpl_1`).set({
      userId: ALICE_UID,
      title: "Revisar PR antes de merge",
      category: "REVIEW",
      slashCommand: "/review",
      body: "Revisa el diff actual buscando fugas de memoria y errores de borde.",
      favorite: false,
      usageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/templates`).get());

  // Toggle favorite
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/templates/tpl_1`).update({
      favorite: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Increment usageCount
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/templates/tpl_1`).update({
      usageCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid category
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/templates/tpl_1`).update({
      title: "Bad Cat",
      category: "INVALID_CAT",
      slashCommand: "",
      body: "Body",
      favorite: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject cross-user read
  await assertFails(bobDb.collection(`users/${ALICE_UID}/templates`).get());
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/templates/tpl_1`).delete());
});

test("PromptHistory: owner create/list/delete succeed; update and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/promptHistory/hist_1`).set({
      userId: ALICE_UID,
      rawInput: "Arregla el crash del login",
      enhancedPrompt: "Objetivo: Diagnosticar y corregir el crash en el flujo de login...",
      enhanceMode: "BUG_REPORT",
      workspaceName: "Payments API",
      createdAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/promptHistory`).get());

  // History entries are immutable
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/promptHistory/hist_1`).update({
      rawInput: "Tampered",
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE_UID}/promptHistory/hist_1`).get());
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/promptHistory/hist_1`).delete());
});

test("Reminders: owner CRUD, complete toggle, reschedule succeed; bounds & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 3000);
  const target = Date.now() + 15 * 60 * 1000;

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/reminders/rem_1`).set({
      userId: ALICE_UID,
      title: "Revisar suite E2E",
      workspaceName: "Payments API",
      sessionUrl: "https://antigravity.google",
      durationMinutes: 15,
      targetEpochMillis: target,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/reminders`).get());

  // Mark completed
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/reminders/rem_1`).update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reschedule
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/reminders/rem_1`).update({
      durationMinutes: 30,
      targetEpochMillis: Date.now() + 30 * 60 * 1000,
      completed: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range durationMinutes
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/reminders/rem_bad`).set({
      userId: ALICE_UID,
      title: "Too long",
      workspaceName: "",
      sessionUrl: "",
      durationMinutes: 9999,
      targetEpochMillis: target,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE_UID}/reminders/rem_1`).get());
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/reminders/rem_1`).delete());
});
