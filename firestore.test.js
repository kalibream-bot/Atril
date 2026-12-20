const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alice_123";
const VIEWER_UID = "viewer_bob_456";
const SESSION_CODE = "ATR482";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSongPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Luz en la oscuridad",
    artist: "Grupo Atril",
    musicalKey: "G",
    bpm: 76,
    rawLyrics: "[Estrofa 1]\n[G]Brilla la ma[D]ñana\n[Coro]\n[C]Cantaré tu [G]luz",
    sectionCount: 2,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSetlistPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Domingo 10:00 AM",
    dateLabel: "21 Dic",
    songIds: ["song_1", "song_2"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRecentPayload(userId, sessionCode, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    sessionCode,
    sessionTitle: "Domingo 10:00 AM",
    role: "host",
    hostName: "Alice",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSessionPayload(hostId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    hostId,
    hostName: "Alice",
    title: "Domingo 10:00 AM",
    status: "active",
    currentSongIndex: 0,
    totalSongs: 2,
    currentSongTitle: "Luz en la oscuridad",
    currentSongArtist: "Grupo Atril",
    currentSongKey: "G",
    currentSongBpm: 76,
    currentSongLyrics: "[Estrofa 1]\nBrilla la mañana\n[Coro]\nCantaré tu luz",
    currentSectionIndex: 0,
    nextSongTitle: "Canto nuevo",
    songTitles: ["Luz en la oscuridad", "Canto nuevo"],
    blackout: false,
    showChordsDefault: true,
    transposeSteps: 0,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(HOST_UID).collection("songs").get());
  await assertFails(unauth.collection("live_sessions").doc(SESSION_CODE).get());
  await assertFails(unauth.collection("live_sessions").get());
  await assertFails(
    unauth.collection("live_sessions").doc(SESSION_CODE).set(validSessionPayload(HOST_UID))
  );
});

test("Songs CRUD, ownership isolation, and ghost-field rejection", async () => {
  const host = testEnv.authenticatedContext(HOST_UID).firestore();
  const viewer = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const songRef = host.collection("users").doc(HOST_UID).collection("songs").doc("song_1");

  await assertSucceeds(songRef.set(validSongPayload(HOST_UID)));
  await assertSucceeds(host.collection("users").doc(HOST_UID).collection("songs").get());

  // Partial update preserving createdAt
  await assertSucceeds(
    songRef.update({
      title: "Luz en la noche",
      bpm: 80,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId 'id'
  await assertFails(
    host.collection("users").doc(HOST_UID).collection("songs").doc("song_2").set(
      validSongPayload(HOST_UID, { id: "song_2" })
    )
  );

  // Reject future timestamp
  await assertFails(
    host.collection("users").doc(HOST_UID).collection("songs").doc("song_3").set(
      validSongPayload(HOST_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject immutable createdAt modification
  await assertFails(
    songRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(viewer.collection("users").doc(HOST_UID).collection("songs").get());
  await assertFails(viewer.collection("users").doc(HOST_UID).collection("songs").doc("song_1").get());
  await assertFails(viewer.collection("users").doc(HOST_UID).collection("songs").doc("song_1").delete());
});

test("Setlists CRUD and cross-user isolation", async () => {
  const host = testEnv.authenticatedContext(HOST_UID).firestore();
  const viewer = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const setlistRef = host.collection("users").doc(HOST_UID).collection("setlists").doc("set_1");

  await assertSucceeds(setlistRef.set(validSetlistPayload(HOST_UID)));
  await assertSucceeds(
    setlistRef.update({
      songIds: ["song_2", "song_1"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(viewer.collection("users").doc(HOST_UID).collection("setlists").doc("set_1").get());
});

test("Recent sessions CRUD and strict code validation", async () => {
  const host = testEnv.authenticatedContext(HOST_UID).firestore();
  const ref = host.collection("users").doc(HOST_UID).collection("recent_sessions").doc(SESSION_CODE);

  await assertSucceeds(ref.set(validRecentPayload(HOST_UID, SESSION_CODE)));
  await assertSucceeds(
    ref.update({
      sessionTitle: "Ensayo viernes",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    host.collection("users").doc(HOST_UID).collection("recent_sessions").doc("bad").set(
      validRecentPayload(HOST_UID, "bad")
    )
  );
});

test("Live session: host creates/controls, viewers read by code only, cannot hijack or scrape", async () => {
  const host = testEnv.authenticatedContext(HOST_UID).firestore();
  const viewer = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const sessionRef = host.collection("live_sessions").doc(SESSION_CODE);

  // Host creates live room
  await assertSucceeds(sessionRef.set(validSessionPayload(HOST_UID)));

  // Host can list their own rooms (aligned with .whereEqualTo("hostId", uid))
  await assertSucceeds(host.collection("live_sessions").where("hostId", "==", HOST_UID).get());

  // Unfiltered list must fail (no scraping)
  await assertFails(viewer.collection("live_sessions").get());
  await assertFails(host.collection("live_sessions").get());

  // Viewer can get the room by exact 6-char code
  await assertSucceeds(viewer.collection("live_sessions").doc(SESSION_CODE).get());

  // Viewer CANNOT update or delete the room
  await assertFails(
    viewer.collection("live_sessions").doc(SESSION_CODE).update({
      currentSectionIndex: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(viewer.collection("live_sessions").doc(SESSION_CODE).delete());

  // Host updates slide / blackout
  await assertSucceeds(
    sessionRef.update({
      currentSectionIndex: 1,
      blackout: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Host changes song
  await assertSucceeds(
    sessionRef.update({
      currentSongIndex: 1,
      currentSongTitle: "Canto nuevo",
      currentSongArtist: "Equipo",
      currentSongKey: "D",
      currentSongBpm: 120,
      currentSongLyrics: "[Coro]\nCanto nuevo",
      currentSectionIndex: 0,
      nextSongTitle: "",
      blackout: false,
      transposeSteps: 2,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Invalid session code format fails
  await assertFails(
    host.collection("live_sessions").doc("lowercase").set(validSessionPayload(HOST_UID))
  );

  // Host ends session (terminal state)
  await assertSucceeds(
    sessionRef.update({
      status: "ended",
      blackout: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Subsequent updates to ended session fail (terminal state lock)
  await assertFails(
    sessionRef.update({
      currentSectionIndex: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
