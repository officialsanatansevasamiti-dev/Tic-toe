import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from "@firebase/rules-unit-testing";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-dgtictac-fd0b90c3-24dd-4b79-b2cd-ab678d809bee";

let testEnv;

const pastTime = () => new Date(Date.now() - 1000);

const validThemeConfig = () => ({
  bgTopHex: "#0B0C1A",
  bgBottomHex: "#15172E",
  surfaceHex: "#1D203B",
  boardBgHex: "#111327",
  gridLineHex: "#394070",
  primaryHex: "#7C5CFF",
  secondaryHex: "#00E5FF",
  xHex: "#00F5D4",
  oHex: "#FF4D8D",
  textHex: "#F4F6FF",
  winLineHex: "#FFD166",
  symbolStyle: "NEON",
  boardStyle: "GLASS",
  buttonStyle: "GRADIENT",
  cardStyle: "GLASS",
  glowIntensity: 75,
  fontStyle: "GEOMETRIC",
  animationStyle: "PULSE",
  soundProfile: "SYNTH",
  backgroundEffect: "PARTICLES",
  winEffect: "CONFETTI",
});

const validProfile = (uid, username = "Alice", visibility = "public") => ({
  ownerId: uid,
  username,
  usernameLower: username.toLowerCase(),
  playerCode: "DG12345",
  photoUrl: "https://example.com/p.png",
  totalMatches: 0,
  wins: 0,
  losses: 0,
  draws: 0,
  winStreak: 0,
  points: 0,
  level: 1,
  favoriteThemeId: "neon_cyberpunk",
  profileVisibility: visibility,
  statusState: "online",
  lastActiveAt: pastTime(),
  createdAt: pastTime(),
  updatedAt: pastTime(),
});

const validRoom = (hostUid = "alice") => ({
  roomCode: "AB12CD",
  mode: "CLASSIC_3X3",
  hostUid,
  hostName: "Alice",
  memberUids: [hostUid],
  visibility: "public",
  status: "waiting",
  board: ["", "", "", "", "", "", "", "", ""],
  turn: "X",
  winner: "",
  winningLine: [],
  moveCount: 0,
  rematchBy: [],
  lastActiveAt: pastTime(),
  createdAt: pastTime(),
  updatedAt: pastTime(),
});

const failMsg = (label, err) => `${label}: ${err?.message ?? err}`;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

function dbFor(uid) {
  return testEnv.authenticatedContext(uid).firestore(DATABASE_ID);
}

function unauthDb() {
  return testEnv.unauthenticatedContext().firestore(DATABASE_ID);
}

test("unauthenticated access denied across collections", async () => {
  const db = unauthDb();
  await assertFails(db.collection("users").doc("alice").get());
  await assertFails(db.collection("profiles").doc("alice").get());
  await assertFails(db.collection("game_rooms").doc("r1").get());
  await assertFails(db.collection("shared_themes").doc("t1").get());
  await assertFails(db.collection("matches").doc("m1").get());
});

test("users private settings: owner CRUD & cross-user/list denied", async () => {
  const alice = dbFor("alice");
  const bob = dbFor("bob");
  const payload = {
    userId: "alice",
    email: "alice@example.com",
    appearanceMode: "DARK",
    soundEnabled: true,
    hapticsEnabled: true,
    muteChatByDefault: false,
    notificationsEnabled: true,
    profileVisibility: "public",
    activeThemeId: "neon_cyberpunk",
    createdAt: pastTime(),
    updatedAt: pastTime(),
  };

  await assertSucceeds(alice.collection("users").doc("alice").set(payload));
  await assertSucceeds(alice.collection("users").doc("alice").get());
  await assertFails(bob.collection("users").doc("alice").get());
  await assertFails(alice.collection("users").get());
  await assertSucceeds(
    alice.collection("users").doc("alice").update({ appearanceMode: "LIGHT", updatedAt: pastTime() })
  );
  // Cannot spoof userId or change createdAt
  await assertFails(
    alice.collection("users").doc("alice").update({ userId: "bob", updatedAt: pastTime() })
  );
  await assertSucceeds(alice.collection("users").doc("alice").delete());
});

test("profiles: public list, privacy isolation, bounded stat updates, tamper blocked", async () => {
  const alice = dbFor("alice");
  const bob = dbFor("bob");

  await assertSucceeds(alice.collection("profiles").doc("alice").set(validProfile("alice", "Alice", "public")));
  await assertSucceeds(bob.collection("profiles").doc("bob").set(validProfile("bob", "Bob", "private")));

  // Public profile visible and listable
  await assertSucceeds(bob.collection("profiles").doc("alice").get());
  await assertSucceeds(
    bob.collection("profiles").where("profileVisibility", "==", "public").get()
  );
  // Private profile cannot be fetched by others
  await assertFails(alice.collection("profiles").doc("bob").get());

  // Valid single-match stat update
  await assertSucceeds(
    alice.collection("profiles").doc("alice").update({
      totalMatches: 1,
      wins: 1,
      losses: 0,
      draws: 0,
      winStreak: 1,
      points: 20,
      level: 1,
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Score tampering blocked (+500 points in one match)
  await assertFails(
    alice.collection("profiles").doc("alice").update({
      totalMatches: 2,
      wins: 2,
      losses: 0,
      draws: 0,
      winStreak: 2,
      points: 520,
      level: 2,
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Valid bounded rewarded ad / partner app bonus (+50 allowed)
  await assertSucceeds(
    alice.collection("profiles").doc("alice").update({
      points: 70,
      level: 1,
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Oversized bonus tampering blocked (+100 exceeds +60 cap)
  await assertFails(
    alice.collection("profiles").doc("alice").update({
      points: 170,
      level: 2,
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Negative bonus blocked
  await assertFails(
    alice.collection("profiles").doc("alice").update({
      points: 60,
      level: 1,
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Cannot create profile with inflated starting points
  const mallory = dbFor("mallory");
  await assertFails(
    mallory.collection("profiles").doc("mallory").set({
      ...validProfile("mallory", "Mallory", "public"),
      points: 9999,
    })
  );
});

test("friend_requests & friends lifecycle", async () => {
  const alice = dbFor("alice");
  const bob = dbFor("bob");
  const carol = dbFor("carol");

  const reqPayload = {
    fromUid: "alice",
    toUid: "bob",
    fromUsername: "Alice",
    toUsername: "Bob",
    memberUids: ["alice", "bob"],
    status: "pending",
    createdAt: pastTime(),
    updatedAt: pastTime(),
  };

  await assertSucceeds(alice.collection("friend_requests").doc("alice_bob").set(reqPayload));
  await assertFails(carol.collection("friend_requests").doc("alice_bob").get());
  // Sender cannot self-accept
  await assertFails(
    alice.collection("friend_requests").doc("alice_bob").update({ status: "accepted", updatedAt: pastTime() })
  );
  // Recipient can accept
  await assertSucceeds(
    bob.collection("friend_requests").doc("alice_bob").update({ status: "accepted", updatedAt: pastTime() })
  );
  // Both can query their requests
  await assertSucceeds(
    alice.collection("friend_requests").where("memberUids", "array-contains", "alice").get()
  );

  // Friendship creation
  await assertSucceeds(
    bob.collection("friends").doc("alice_bob").set({
      memberUids: ["alice", "bob"],
      userA: "alice",
      userB: "bob",
      nameA: "Alice",
      nameB: "Bob",
      createdAt: pastTime(),
    })
  );
  await assertFails(carol.collection("friends").doc("alice_bob").get());
  await assertSucceeds(alice.collection("friends").doc("alice_bob").delete());
});

test("game_rooms, moves & participant-only chat", async () => {
  const alice = dbFor("alice");
  const bob = dbFor("bob");
  const carol = dbFor("carol");

  // Host creates room
  await assertSucceeds(alice.collection("game_rooms").doc("room1").set(validRoom("alice")));
  // List waiting public rooms
  await assertSucceeds(
    bob.collection("game_rooms").where("status", "==", "waiting").where("visibility", "==", "public").get()
  );
  // Join by room code
  await assertSucceeds(
    bob.collection("game_rooms").where("status", "==", "waiting").where("roomCode", "==", "AB12CD").get()
  );

  // Host cannot join own room
  await assertFails(
    alice.collection("game_rooms").doc("room1").update({
      guestUid: "alice",
      guestName: "Alice",
      memberUids: ["alice", "alice"],
      status: "playing",
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Bob joins waiting room
  await assertSucceeds(
    bob.collection("game_rooms").doc("room1").update({
      guestUid: "bob",
      guestName: "Bob",
      memberUids: ["alice", "bob"],
      status: "playing",
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Carol cannot play out of turn / non-participant
  await assertFails(
    carol.collection("game_rooms").doc("room1").update({
      board: ["X", "", "", "", "", "", "", "", ""],
      turn: "O",
      winner: "",
      winningLine: [],
      moveCount: 1,
      lastMoveBy: "carol",
      status: "playing",
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Bob cannot move on X's turn
  await assertFails(
    bob.collection("game_rooms").doc("room1").update({
      board: ["O", "", "", "", "", "", "", "", ""],
      turn: "X",
      winner: "",
      winningLine: [],
      moveCount: 1,
      lastMoveBy: "bob",
      status: "playing",
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Alice makes valid X move
  await assertSucceeds(
    alice.collection("game_rooms").doc("room1").update({
      board: ["X", "", "", "", "", "", "", "", ""],
      turn: "O",
      winner: "",
      winningLine: [],
      moveCount: 1,
      lastMoveBy: "alice",
      status: "playing",
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Move history entry
  await assertSucceeds(
    alice.collection("game_rooms").doc("room1").collection("moves").doc("m1").set({
      roomId: "room1",
      playerUid: "alice",
      symbol: "X",
      cellIndex: 0,
      moveNumber: 1,
      memberUids: ["alice", "bob"],
      createdAt: pastTime(),
    })
  );

  // Chat: participant allowed, outsider denied
  await assertSucceeds(
    alice.collection("chat_messages").doc("room1").collection("messages").doc("c1").set({
      roomId: "room1",
      senderUid: "alice",
      senderName: "Alice",
      text: "Good luck!",
      messageType: "quick",
      deliveryStatus: "delivered",
      memberUids: ["alice", "bob"],
      createdAt: pastTime(),
    })
  );
  await assertFails(
    carol.collection("chat_messages").doc("room1").collection("messages").doc("c2").set({
      roomId: "room1",
      senderUid: "carol",
      senderName: "Carol",
      text: "Sneaking in",
      messageType: "text",
      deliveryStatus: "delivered",
      memberUids: ["alice", "bob", "carol"],
      createdAt: pastTime(),
    })
  );
  await assertFails(
    carol.collection("chat_messages").doc("room1").collection("messages").doc("c1").get()
  );
  await assertSucceeds(
    bob.collection("chat_messages").doc("room1").collection("messages")
      .where("memberUids", "array-contains", "bob").get()
  );

  // Finishing match locks board/winner from tampering
  await assertSucceeds(
    bob.collection("game_rooms").doc("room1").update({
      board: ["X", "O", "", "", "", "", "", "", ""],
      turn: "X",
      winner: "DRAW",
      winningLine: [],
      moveCount: 2,
      lastMoveBy: "bob",
      status: "finished",
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    alice.collection("game_rooms").doc("room1").update({
      winner: "X",
      board: ["X", "X", "X", "", "", "", "", "", ""],
      moveCount: 3,
      lastMoveBy: "alice",
      status: "playing",
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  // Rematch vote still allowed
  await assertSucceeds(
    alice.collection("game_rooms").doc("room1").update({
      rematchBy: ["alice"],
      lastActiveAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("themes & shared_themes validation, hex enforcement, likes & author cleanup", async () => {
  const alice = dbFor("alice");
  const bob = dbFor("bob");

  const themeDoc = {
    userId: "alice",
    name: "Midnight Neon",
    description: "Electric neon arena",
    prompt: "Create a midnight neon theme",
    source: "gemini",
    config: validThemeConfig(),
    createdAt: pastTime(),
    updatedAt: pastTime(),
  };

  await assertSucceeds(alice.collection("themes").doc("t1").set(themeDoc));
  await assertFails(bob.collection("themes").doc("t1").get());

  // Invalid hex color rejected
  await assertFails(
    alice.collection("themes").doc("bad1").set({
      ...themeDoc,
      config: { ...validThemeConfig(), primaryHex: "javascript:alert(1)" },
    })
  );
  // Unexpected CSS injection property rejected
  await assertFails(
    alice.collection("themes").doc("bad2").set({
      ...themeDoc,
      config: { ...validThemeConfig(), customCss: "body{display:none}" },
    })
  );

  // Shared theme creation & gallery query
  await assertSucceeds(
    alice.collection("shared_themes").doc("s1").set({
      authorUid: "alice",
      authorName: "Alice",
      name: "Midnight Neon",
      description: "Shared neon arena",
      shareCode: "TH123456",
      visibility: "public",
      likesCount: 0,
      config: validThemeConfig(),
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    bob.collection("shared_themes").where("visibility", "==", "public").get()
  );
  // Author cleanup query works (matches RoyaleRepository.deleteAccountAndData)
  await assertSucceeds(
    alice.collection("shared_themes").where("visibility", "==", "public").where("authorUid", "==", "alice").get()
  );
  // Like increment by +1 allowed, +100 denied
  await assertSucceeds(
    bob.collection("shared_themes").doc("s1").update({ likesCount: 1, updatedAt: pastTime() })
  );
  await assertFails(
    bob.collection("shared_themes").doc("s1").update({ likesCount: 100, updatedAt: pastTime() })
  );
  // Author can delete own shared theme, Bob cannot
  await assertFails(bob.collection("shared_themes").doc("s1").delete());
  await assertSucceeds(alice.collection("shared_themes").doc("s1").delete());
});

test("matches, blocked_users, reports, notifications, and account_deletion_requests", async () => {
  const alice = dbFor("alice");
  const bob = dbFor("bob");

  await assertSucceeds(
    alice.collection("matches").doc("m1").set({
      userId: "alice",
      opponentName: "Expert AI",
      mode: "CLASSIC_3X3",
      playType: "COMPUTER",
      difficulty: "EXPERT",
      result: "DRAW",
      playerSymbol: "X",
      movesCount: 9,
      pointsDelta: 6,
      createdAt: pastTime(),
    })
  );
  await assertFails(bob.collection("matches").doc("m1").get());

  await assertSucceeds(
    alice.collection("blocked_users").doc("alice").collection("list").doc("bob").set({
      blockedUid: "bob",
      blockedUsername: "Bob",
      createdAt: pastTime(),
    })
  );
  await assertFails(bob.collection("blocked_users").doc("alice").collection("list").get());

  await assertSucceeds(
    alice.collection("reports").doc("rep1").set({
      reporterUid: "alice",
      reportedUid: "bob",
      roomId: "room1",
      reason: "Unsportsmanlike chat spam",
      createdAt: pastTime(),
    })
  );
  await assertFails(alice.collection("reports").get());

  // Bob sends notification to Alice; only Alice can read/mark read
  await assertSucceeds(
    bob.collection("notifications").doc("alice").collection("items").doc("n1").set({
      senderUid: "bob",
      senderName: "Bob",
      type: "GAME_INVITE",
      title: "Match Invitation",
      body: "Join room AB12CD",
      roomId: "room1",
      roomCode: "AB12CD",
      readFlag: false,
      createdAt: pastTime(),
    })
  );
  await assertFails(bob.collection("notifications").doc("alice").collection("items").doc("n1").get());
  await assertSucceeds(
    alice.collection("notifications").doc("alice").collection("items").doc("n1").update({ readFlag: true })
  );

  // Account deletion request flow
  await assertSucceeds(
    alice.collection("account_deletion_requests").doc("alice").set({
      userId: "alice",
      reason: "Testing deletion",
      status: "requested",
      createdAt: pastTime(),
    })
  );
  await assertSucceeds(
    alice.collection("account_deletion_requests").doc("alice").update({ status: "completed" })
  );
  await assertFails(bob.collection("account_deletion_requests").doc("alice").get());
});
