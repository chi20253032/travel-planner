const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-2c640168-104a-4994-a334-e4aefa92ed43";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";
const FAM_CODE = "FAM-7K4P9X";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function serverTs(firebase) {
  return firebase.firestore.FieldValue.serverTimestamp();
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

test("Unauthenticated user cannot read or write users or familyGroups", async () => {
  const db = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("familyGroups").doc(FAM_CODE).get());
  await assertFails(db.collection("familyGroups").get());
});

test("User can create and read own profile, cannot read another user's profile", async () => {
  const aliceCtx = testEnv.authenticatedContext(ALICE_UID);
  const aliceDb = aliceCtx.firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "ママ",
      avatarEmoji: "👩",
      activeFamilyGroupCode: "",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Owner can create FAM-XXXXXX group, joiner can join by exact code, outsider cannot read syncState", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore(DATABASE_ID);
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("familyGroups").doc(FAM_CODE).set({
      inviteCode: FAM_CODE,
      name: "佐藤ファミリー",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      membersJson: JSON.stringify([{ uid: ALICE_UID, name: "ママ" }]),
      updatedByUid: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid group code rejected
  await assertFails(
    aliceDb.collection("familyGroups").doc("BAD-CODE").set({
      inviteCode: "BAD-CODE",
      name: "Bad",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      membersJson: "[]",
      updatedByUid: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner pushes syncState
  await assertSucceeds(
    aliceDb.collection("familyGroups").doc(FAM_CODE).collection("syncState").doc("shared_trip").set({
      groupCode: FAM_CODE,
      memberUids: [ALICE_UID],
      tripTitle: "沖縄旅行",
      payloadJson: JSON.stringify({ title: "沖縄旅行" }),
      version: 1,
      updatedByUid: ALICE_UID,
      updatedByName: "ママ",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Outsider Charlie cannot read syncState or list familyGroups without filter
  await assertFails(charlieDb.collection("familyGroups").doc(FAM_CODE).collection("syncState").doc("shared_trip").get());
  await assertFails(charlieDb.collection("familyGroups").get());

  // Bob joins with FAM-XXXXXX code (appending only self)
  await assertSucceeds(
    bobDb.collection("familyGroups").doc(FAM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      membersJson: JSON.stringify([{ uid: ALICE_UID, name: "ママ" }, { uid: BOB_UID, name: "パパ" }]),
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now Bob can read syncState and send chat message!
  await assertSucceeds(
    bobDb.collection("familyGroups").doc(FAM_CODE).collection("syncState").doc("shared_trip").get()
  );
  await assertSucceeds(
    bobDb.collection("familyGroups").doc(FAM_CODE).collection("chatMessages").doc("msg_1").set({
      groupCode: FAM_CODE,
      memberUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      senderName: "パパ",
      senderAvatar: "👨",
      text: "参加しました！",
      isImportant: false,
      createdAt: ts,
    })
  );

  // Bob cannot delete group owned by Alice
  await assertFails(bobDb.collection("familyGroups").doc(FAM_CODE).delete());
});

test("User can save/update/read own full backup and extended profile, others cannot access or oversize", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "ママ",
      avatarEmoji: "avatar_fox",
      activeFamilyGroupCode: "",
      familyRole: "ママ",
      preferences: "温泉とグルメ中心",
      themeColorHex: "#FF6F91",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const backupRef = aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("full_state");
  await assertSucceeds(
    backupRef.set({
      userId: ALICE_UID,
      schemaVersion: 1,
      payloadJson: JSON.stringify({ plans: [{ title: "家族旅行" }] }),
      planCount: 1,
      appVersion: "1.0",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    backupRef.update({
      schemaVersion: 2,
      payloadJson: JSON.stringify({ plans: [{ title: "箱根旅行" }, { title: "京都旅行" }] }),
      planCount: 2,
      appVersion: "1.1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(backupRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("full_state").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("full_state").set({
      userId: BOB_UID,
      schemaVersion: 1,
      payloadJson: "{}",
      planCount: 0,
      appVersion: "1.0",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("too_big").set({
      userId: ALICE_UID,
      schemaVersion: 1,
      payloadJson: "a".repeat(900001),
      planCount: 1,
      appVersion: "1.0",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
