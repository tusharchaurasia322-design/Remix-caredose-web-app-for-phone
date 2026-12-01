const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PATIENT_UID = "patient_uid_123";
const GUARDIAN_UID = "guardian_uid_456";
const STRANGER_UID = "stranger_uid_789";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("profile_directory").doc("prof_1").get());
  await assertFails(unauth.collection("pair_requests").get());
  await assertFails(
    unauth.collection("pairings").doc("pair_abc123").set({
      patientUid: PATIENT_UID,
      guardianUid: GUARDIAN_UID,
      memberUids: [PATIENT_UID, GUARDIAN_UID],
      patientPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1",
      guardianPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE2",
      status: "PAIRED",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Profile directory enforces owner-only writes and denies unfiltered list", async () => {
  const patientDb = testEnv.authenticatedContext(PATIENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(
    patientDb.collection("profile_directory").doc("prof-uuid-111").set({
      ownerUid: PATIENT_UID,
      pk: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1111",
      updatedAt: ts,
    })
  );

  // Ghost field rejected
  await assertFails(
    patientDb.collection("profile_directory").doc("prof-uuid-222").set({
      ownerUid: PATIENT_UID,
      pk: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1111",
      name: "ShouldNotExist",
      updatedAt: ts,
    })
  );

  // Signed-in scanner can get specific unguessable profile doc
  await assertSucceeds(
    strangerDb.collection("profile_directory").doc("prof-uuid-111").get()
  );

  // Unfiltered list or spoofing ownerUid fails
  await assertFails(strangerDb.collection("profile_directory").get());
  await assertFails(
    strangerDb.collection("profile_directory").doc("prof-uuid-111").set({
      ownerUid: STRANGER_UID,
      pk: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE9999",
      updatedAt: ts,
    })
  );
});

test("Full mutual pairing confirmation, encrypted messages, and terminal revocation", async () => {
  const patientDb = testEnv.authenticatedContext(PATIENT_UID).firestore();
  const guardianDb = testEnv.authenticatedContext(GUARDIAN_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const pairingId = "pair_9f8e7d6c5b4a";
  const ts = new Date(Date.now() - 5000);

  // 1. Guardian creates encrypted pairing request
  await assertSucceeds(
    guardianDb.collection("pair_requests").doc(pairingId).set({
      senderUid: GUARDIAN_UID,
      recipientUid: PATIENT_UID,
      memberUids: [GUARDIAN_UID, PATIENT_UID],
      targetProfileId: "prof-uuid-111",
      guardianPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEGUARD",
      iv: "AAAAAAAAAAAAAAAA",
      ciphertext: "ENCRYPTED_GUARDIAN_META",
      status: "PENDING",
      patientConfirmed: false,
      guardianConfirmed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Stranger cannot read or query pair_requests
  await assertFails(strangerDb.collection("pair_requests").doc(pairingId).get());
  await assertFails(patientDb.collection("pair_requests").get());

  // Patient queries with memberUids filter
  await assertSucceeds(
    patientDb.collection("pair_requests").where("memberUids", "array-contains", PATIENT_UID).get()
  );

  // Creating /pairings BEFORE both confirm must FAIL
  await assertFails(
    guardianDb.collection("pairings").doc(pairingId).set({
      patientUid: PATIENT_UID,
      guardianUid: GUARDIAN_UID,
      memberUids: [PATIENT_UID, GUARDIAN_UID],
      patientPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEPATIENT",
      guardianPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEGUARD",
      status: "PAIRED",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2. Patient confirms 6-digit SAS code
  await assertSucceeds(
    patientDb.collection("pair_requests").doc(pairingId).update({
      patientConfirmed: true,
      status: "VERIFYING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Patient cannot spoof guardianConfirmed
  await assertFails(
    patientDb.collection("pair_requests").doc(pairingId).update({
      guardianConfirmed: true,
      status: "PAIRED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Guardian confirms 6-digit SAS code
  await assertSucceeds(
    guardianDb.collection("pair_requests").doc(pairingId).update({
      guardianConfirmed: true,
      status: "PAIRED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 4. Both confirmed -> Create trusted /pairings/{pairingId}
  await assertSucceeds(
    guardianDb.collection("pairings").doc(pairingId).set({
      patientUid: PATIENT_UID,
      guardianUid: GUARDIAN_UID,
      memberUids: [PATIENT_UID, GUARDIAN_UID],
      patientPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEPATIENT",
      guardianPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEGUARD",
      status: "PAIRED",
      createdAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 5. Encrypted alert + receipt messages succeed with memberUids; stranger is blocked
  await assertSucceeds(
    patientDb
      .collection("pairings")
      .doc(pairingId)
      .collection("messages")
      .doc("alert_dose_1")
      .set({
        senderUid: PATIENT_UID,
        memberUids: [PATIENT_UID, GUARDIAN_UID],
        iv: "BBBBBBBBBBBBBBBB",
        ciphertext: "AES_GCM_MISSED_DOSE_PACKET",
        createdAt: new Date(Date.now() - 200),
      })
  );

  await assertSucceeds(
    guardianDb
      .collection("pairings")
      .doc(pairingId)
      .collection("messages")
      .where("memberUids", "array-contains", GUARDIAN_UID)
      .get()
  );

  await assertFails(
    strangerDb
      .collection("pairings")
      .doc(pairingId)
      .collection("messages")
      .doc("evil_msg")
      .set({
        senderUid: STRANGER_UID,
        memberUids: [PATIENT_UID, STRANGER_UID],
        iv: "CCCCCCCCCCCCCCCC",
        ciphertext: "EVIL_PACKET",
        createdAt: new Date(Date.now() - 100),
      })
  );

  // 6. Revocation stops further messages & cannot be undone
  await assertSucceeds(
    patientDb.collection("pairings").doc(pairingId).update({
      status: "REVOKED",
      revokedByUid: PATIENT_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    guardianDb
      .collection("pairings")
      .doc(pairingId)
      .collection("messages")
      .doc("msg_after_revoke")
      .set({
        senderUid: GUARDIAN_UID,
        memberUids: [PATIENT_UID, GUARDIAN_UID],
        iv: "DDDDDDDDDDDDDDDD",
        ciphertext: "BLOCKED_AFTER_REVOKE",
        createdAt: new Date(Date.now() - 50),
      })
  );

  await assertFails(
    guardianDb.collection("pairings").doc(pairingId).update({
      status: "PAIRED",
      revokedByUid: GUARDIAN_UID,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});
