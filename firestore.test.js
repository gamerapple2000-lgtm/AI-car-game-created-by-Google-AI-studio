const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_racer_1";
const BOB_UID = "bob_racer_2";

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

function validProfile(uid, overrides = {}) {
  const past = new Date(Date.now() - 10000);
  return {
    userId: uid,
    displayName: "ApexDriver",
    highScore: 0,
    bestDistanceMeters: 0,
    totalCoins: 0,
    totalRuns: 0,
    selectedCarId: "apex_gt",
    unlockedCarIds: ["apex_gt"],
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validRun(overrides = {}) {
  return {
    score: 1450,
    distanceMeters: 620,
    coinsCollected: 18,
    topSpeedKmh: 245,
    nearMisses: 6,
    carId: "apex_gt",
    trackTheme: "MIDNIGHT_COAST",
    createdAt: new Date(Date.now() - 2000),
    ...overrides,
  };
}

function validLeaderboard(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    driverName: "ApexDriver",
    highScore: 1450,
    bestDistanceMeters: 620,
    carId: "apex_gt",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

test("Unauthenticated users are denied across users, runs, and leaderboard", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("runs").get());
  await assertFails(
    unauthDb.collection("leaderboard")
      .where("highScore", ">=", 0)
      .orderBy("highScore", "desc")
      .limit(25)
      .get()
  );
});

test("Owner can create and partially update profile and unlock cars; ghost fields & tampering fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfile(ALICE_UID)));

  // Valid race-complete + garage unlock partial update
  await assertSucceeds(
    profileRef.update({
      highScore: 2400,
      bestDistanceMeters: 980,
      totalCoins: 150,
      totalRuns: 1,
      selectedCarId: "cyan_viper",
      unlockedCarIds: ["apex_gt", "cyan_viper"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field injection ("Shadow Update")
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject unowned car equip
  await assertFails(
    profileRef.update({
      selectedCarId: "phantom_rs",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    profileRef.update({
      highScore: 3000,
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's profile or runs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("runs").doc("run_1").set(validRun());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ totalCoins: 99999, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("runs").doc("run_2").set(validRun()));
});

test("Owner can log immutable runs and query own runs list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const runsCol = aliceDb.collection("users").doc(ALICE_UID).collection("runs");

  await assertSucceeds(runsCol.doc("run_1").set(validRun()));
  await assertSucceeds(runsCol.orderBy("createdAt", "desc").limit(10).get());

  // Runs are immutable once recorded
  await assertFails(runsCol.doc("run_1").update({ score: 999999 }));

  // Reject invalid track theme or @DocumentId 'id' pollution
  await assertFails(runsCol.doc("run_2").set(validRun({ trackTheme: "UNKNOWN" })));
  await assertFails(runsCol.doc("run_3").set({ id: "run_3", ...validRun() }));
});

test("Leaderboard: signed-in users can query filtered list & write only their own entry", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboard(ALICE_UID)));
  await assertSucceeds(bobDb.collection("leaderboard").doc(BOB_UID).set(validLeaderboard(BOB_UID, { driverName: "BobTurbo", highScore: 3100 })));

  // Matches Kotlin query: .whereGreaterThanOrEqualTo("highScore", 0).orderBy("highScore", DESC).limit(25)
  await assertSucceeds(
    aliceDb.collection("leaderboard")
      .where("highScore", ">=", 0)
      .orderBy("highScore", "desc")
      .limit(25)
      .get()
  );

  // Unfiltered list query without highScore >= 0 fails
  await assertFails(aliceDb.collection("leaderboard").get());

  // Alice cannot overwrite Bob's leaderboard entry
  await assertFails(
    aliceDb.collection("leaderboard").doc(BOB_UID).update({
      highScore: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
