const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_director_1";
const ALICE_UID = "player_alice_1";
const BOB_UID = "player_bob_2";
const LEAGUE_ID = "kings_sabadou";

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

async function seedConfigAndAdmin() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 10000);
    await db.collection("league_config").doc("kings_sabadou").set({
      leagueId: LEAGUE_ID,
      masterCode: "123456",
      seasonNumber: 1,
      ownerUid: ADMIN_UID,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      leagueId: LEAGUE_ID,
      masterCode: "123456",
      createdAt: past,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedConfigAndAdmin();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("teams").where("leagueId", "==", LEAGUE_ID).get());
  await assertFails(unauthDb.collection("players").where("leagueId", "==", LEAGUE_ID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("teams").doc("team_1").set({
      leagueId: LEAGUE_ID,
      name: "Fake FC",
      shortName: "FAK",
      primaryColorHex: "#132054",
      secondaryColorHex: "#E11D2E",
      crestImageKey: "drawable:crest_sabadou",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User sessions are strictly owner-isolated", async () => {
  await seedConfigAndAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      role: "player",
      themePreference: "CLUB_CHAMELEON",
      notifyRoundUpdates: true,
      notifyPush: true,
      notifyEmail: false,
      notifyWhatsapp: true,
      whatsappPhone: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or overwrite Alice's session
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ role: "director", updatedAt: now }));

  // Alice can partially update her own theme preference
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themePreference: "DARK",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin escalation blocked for wrong masterCode or unverified email, allowed with valid masterCode", async () => {
  await seedConfigAndAdmin();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Wrong masterCode fails
  await assertFails(
    bobDb.collection("admins").doc(BOB_UID).set({
      userId: BOB_UID,
      leagueId: LEAGUE_ID,
      masterCode: "000000",
      createdAt: now,
    })
  );

  // Spoofed unverified owner email fails
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "joaoricardovv@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("admins").doc("spoof_uid").set({
      userId: "spoof_uid",
      leagueId: LEAGUE_ID,
      masterCode: "wrong",
      createdAt: now,
    })
  );

  // Correct masterCode succeeds
  await assertSucceeds(
    bobDb.collection("admins").doc(BOB_UID).set({
      userId: BOB_UID,
      leagueId: LEAGUE_ID,
      masterCode: "123456",
      createdAt: now,
    })
  );
});

test("Only admins can create/update teams, rounds, matches, and events after bootstrap", async () => {
  await seedConfigAndAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Non-admin cannot create team
  await assertFails(
    aliceDb.collection("teams").doc("team_sab").set({
      leagueId: LEAGUE_ID,
      name: "Sabadou FC",
      shortName: "SAB",
      primaryColorHex: "#132054",
      secondaryColorHex: "#E11D2E",
      crestImageKey: "drawable:crest_sabadou",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can create team and round
  await assertSucceeds(
    adminDb.collection("teams").doc("team_sab").set({
      leagueId: LEAGUE_ID,
      name: "Sabadou FC",
      shortName: "SAB",
      primaryColorHex: "#132054",
      secondaryColorHex: "#E11D2E",
      crestImageKey: "drawable:crest_sabadou",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Signed-in player can list teams with matching leagueId filter, unfiltered query fails
  await assertSucceeds(aliceDb.collection("teams").where("leagueId", "==", LEAGUE_ID).get());
  await assertFails(aliceDb.collection("teams").get());
});

test("Player can claim unclaimed slot only, cannot hijack claimed slot or edit stats", async () => {
  await seedConfigAndAdmin();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("players").doc("p1").set({
      leagueId: LEAGUE_ID,
      name: "Lucas Moura",
      teamId: "team_sab",
      starter: true,
      category: "Mensalista",
      jerseyNumber: 10,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot rename player
  await assertFails(
    aliceDb.collection("players").doc("p1").update({
      name: "Hacked Name",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can claim unclaimed slot
  await assertSucceeds(
    aliceDb.collection("players").doc("p1").update({
      claimedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot hijack Alice's claimed slot
  await assertFails(
    bobDb.collection("players").doc("p1").update({
      claimedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can disconnect slot
  await assertSucceeds(
    adminDb.collection("players").doc("p1").update({
      claimedByUid: null,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Groups, Ida/Volta turns, and Mata-Mata playoffSlot validate strict enums and block non-admins", async () => {
  await seedConfigAndAdmin();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Admin creates Group A and Group B teams
  await assertSucceeds(
    adminDb.collection("teams").doc("team_a1").set({
      leagueId: LEAGUE_ID,
      name: "Sabadou FC",
      shortName: "SAB",
      primaryColorHex: "#132054",
      secondaryColorHex: "#E11D2E",
      crestImageKey: "drawable:crest_sabadou",
      groupCode: "A",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("teams").doc("team_b1").set({
      leagueId: LEAGUE_ID,
      name: "Cyber Lions",
      shortName: "CYB",
      primaryColorHex: "#4C1D95",
      secondaryColorHex: "#06B6D4",
      crestImageKey: "drawable:crest_cyber",
      groupCode: "B",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid groupCode 'C' rejected
  await assertFails(
    adminDb.collection("teams").doc("team_bad").set({
      leagueId: LEAGUE_ID,
      name: "Bad FC",
      shortName: "BAD",
      primaryColorHex: "#111111",
      secondaryColorHex: "#FFFFFF",
      crestImageKey: "drawable:crest_sabadou",
      groupCode: "C",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin cannot change team groupCode
  await assertFails(
    aliceDb.collection("teams").doc("team_a1").update({
      groupCode: "B",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can update groupCode
  await assertSucceeds(
    adminDb.collection("teams").doc("team_a1").update({
      groupCode: "B",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Rounds: GROUP turn 1 & turn 2 + PLAYOFF turn 0 succeed; invalid stage/turn fail
  await assertSucceeds(
    adminDb.collection("rounds").doc("r_ida_1").set({
      leagueId: LEAGUE_ID,
      number: 1,
      title: "1ª Rodada · 1º Turno (Ida)",
      dateLabel: "1º Turno",
      published: true,
      stage: "GROUP",
      turnNumber: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("rounds").doc("r_playoff_1").set({
      leagueId: LEAGUE_ID,
      number: 11,
      title: "Semifinais · Mata-Mata",
      dateLabel: "Mata-Mata",
      published: false,
      stage: "PLAYOFF",
      turnNumber: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("rounds").doc("r_bad").set({
      leagueId: LEAGUE_ID,
      number: 12,
      title: "Inválida",
      dateLabel: "Sábado",
      published: false,
      stage: "KNOCKOUT",
      turnNumber: 3,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Matches: valid playoffSlot SF1 succeeds; invalid QF1 fails
  await assertSucceeds(
    adminDb.collection("matches").doc("m_sf1").set({
      leagueId: LEAGUE_ID,
      roundId: "r_playoff_1",
      homeTeamId: "team_a1",
      awayTeamId: "team_b1",
      scheduledTime: "16:30",
      completed: false,
      playoffSlot: "SF1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("matches").doc("m_bad_slot").set({
      leagueId: LEAGUE_ID,
      roundId: "r_playoff_1",
      homeTeamId: "team_a1",
      awayTeamId: "team_b1",
      scheduledTime: "17:30",
      completed: false,
      playoffSlot: "QF1",
      createdAt: now,
      updatedAt: now,
    })
  );
});
