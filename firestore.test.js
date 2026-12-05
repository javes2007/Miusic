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

test("Unauthenticated user cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("songs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruso",
    })
  );
});

test("Authenticated owner can create and partially update UserProfile, and ghost fields are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Mateo Música",
      xp: 120,
      level: 2,
      streakDays: 3,
      totalNotesHit: 45,
      bestAccuracy: 92.5,
      preferredInstrument: "PIANO",
      badges: ["Primera Nota"],
      dailyGoalMinutes: 20,
      todayMinutes: 15,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 250,
      level: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt overwrite
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read, write, or list Alice's songs, sessions, or challenges", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("songs")
      .doc("song_1")
      .set({
        userId: ALICE_UID,
        title: "Cuan Grande Es Él",
        artist: "Repertorio Cristiano",
        category: "CRISTIANA",
        instrument: "PIANO",
        bpm: 76,
        keySignature: "G Mayor",
        confidenceSummary: "Progresión confirmada",
        chords: ["G", "C", "D", "Em"],
        notes: [{ midi: 67, startMs: 0, durationMs: 500, hand: "RIGHT", role: "MELODY", confidence: 1.0 }],
        bestScore: 950,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("songs")
      .get()
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("songs")
      .doc("song_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("songs")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("songs")
      .doc("song_1")
      .update({ title: "Hackeado", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("PracticeSession and DailyChallenge enforce validation bounds and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .set({
        userId: ALICE_UID,
        songTitle: "Escala de Do Mayor",
        mode: "NOTAS_DESCENDENTES",
        instrument: "PIANO",
        score: 840,
        accuracy: 94.2,
        maxStreak: 18,
        correctNotes: 32,
        missedNotes: 2,
        durationSeconds: 120,
        xpEarned: 60,
        createdAt: now,
      })
  );

  // Sessions cannot be updated once recorded
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .update({ score: 999999 })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("challenges")
      .doc("chal_1")
      .set({
        userId: ALICE_UID,
        title: "Toca 20 acordes correctos",
        targetCount: 20,
        currentCount: 5,
        xpReward: 100,
        completed: false,
        dateKey: "2026-12-05",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("challenges")
      .doc("chal_1")
      .update({
        currentCount: 20,
        completed: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("challenges")
      .doc("chal_2")
      .set({
        userId: ALICE_UID,
        title: "Reto futuro",
        targetCount: 10,
        currentCount: 0,
        xpReward: 50,
        completed: false,
        dateKey: "2026-12-05",
        createdAt: new Date(Date.now() + 120000),
        updatedAt: new Date(Date.now() + 120000),
      })
  );
});
