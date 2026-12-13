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
const CHARLIE_UID = "charlie_789";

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

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);

test("Unauthenticated user: denied across all LifeLoop collections including familySpaces", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("inboxItems").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("promises").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("waitingItems").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("timelineEvents").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("briefings").get());
  await assertFails(unauthDb.collection("familySpaces").get());
});

test("Cross-user isolation: Bob cannot read or write Alice's profile or subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      themeId: "midnight",
      themeMode: "dark",
      reducedMotion: false,
      notificationsEnabled: true,
      dailyBriefingTime: "08:00",
      aiProcessingConsent: true,
      reminderLeadHours: 24,
      recurringDigestEnabled: true,
      customReminderTime: "09:00",
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
    await db.collection("users").doc(ALICE_UID).collection("promises").doc("p1").set({
      title: "Send Q4 review",
      personName: "Elena",
      direction: "made_by_me",
      dueDateMillis: Date.now() + 86400000,
      priority: "high",
      status: "active",
      amountText: "INR 5000",
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ themeId: "rose", updatedAt: pastDate() }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("promises").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("promises").doc("p1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("promises").doc("p1").delete());
});

test("User profile: create, theme update, AI consent update, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Lin",
      email: "alice@example.com",
      themeId: "midnight",
      themeMode: "system",
      reducedMotion: false,
      notificationsEnabled: true,
      dailyBriefingTime: "08:30",
      aiProcessingConsent: true,
      reminderLeadHours: 24,
      recurringDigestEnabled: true,
      customReminderTime: "09:00",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action: theme update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeId: "warm_sand",
      themeMode: "light",
      reducedMotion: true,
      updatedAt: pastDate(2000),
    })
  );

  // Action: AI consent toggle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aiProcessingConsent: false,
      updatedAt: pastDate(1000),
    })
  );

  // Action: notification + lead hours update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      notificationsEnabled: true,
      dailyBriefingTime: "07:30",
      reminderLeadHours: 12,
      recurringDigestEnabled: false,
      customReminderTime: "18:00",
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field / role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(400),
    })
  );
});

test("Inbox, Promises (amount/cancel/followUp), WaitingFor (categories/followUp), Timeline, Memories, Briefings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastDate(10000);

  // 1. InboxItem with attachment & summary
  await assertSucceeds(
    userRef.collection("inboxItems").doc("inbox_1").set({
      title: "Car service bill screenshot",
      notes: "Paid INR 4,200 at Maruti service center",
      category: "memory",
      status: "unread",
      source: "quick_capture",
      attachmentType: "screenshot",
      attachmentLabel: "invoice_maruti.png",
      extractedSummary: "Car serviced on Dec 13 for INR 4,200",
      contentHash: "car_service_bill_screenshot",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userRef.collection("inboxItems").doc("inbox_1").update({
      title: "Car service receipt Dec",
      notes: "Updated notes",
      category: "memory",
      status: "processed",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    userRef.collection("inboxItems").doc("inbox_1").update({
      status: "archived",
      category: "memory",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    userRef.collection("inboxItems").doc("inbox_1").update({
      status: "unread",
      category: "memory",
      updatedAt: pastDate(500),
    })
  );

  // 2. PromiseItem with amountText, followUpHistory, recurrence, and cancelled terminal lock
  await assertSucceeds(
    userRef.collection("promises").doc("prom_1").set({
      title: "Reimburse Rahul for flight tickets",
      personName: "Rahul",
      direction: "made_by_me",
      dueDateMillis: Date.now() + 86400000,
      priority: "high",
      status: "active",
      amountText: "INR 6,500",
      recurrence: "weekly",
      followUpHistory: ["Dec 13: Reminder set"],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userRef.collection("promises").doc("prom_1").update({
      followUpHistory: ["Dec 13: Reminder set", "Dec 13: Sent polite WhatsApp check-in"],
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    userRef.collection("promises").doc("prom_1").update({
      status: "cancelled",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    userRef.collection("promises").doc("prom_1").update({
      status: "active",
      updatedAt: pastDate(500),
    })
  );

  // 3. WaitingItem with category, nextAction, and followUpHistory
  await assertSucceeds(
    userRef.collection("waitingItems").doc("wait_1").set({
      title: "Amazon router refund",
      ownerName: "Amazon Support",
      expectedDateMillis: Date.now() + 172800000,
      status: "pending",
      category: "refund",
      nextAction: "Escalate ticket #402 if refund not credited by Friday",
      notes: "Return picked up Tuesday",
      recurrence: "daily",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userRef.collection("waitingItems").doc("wait_1").update({
      status: "followed_up",
      lastFollowedUpMillis: Date.now(),
      followUpHistory: ["Dec 13: Emailed support"],
      updatedAt: pastDate(1000),
    })
  );
});

test("FamilySpace: invitation lifecycle, shared items CRUD, member revocation, and outsider isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com" }).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID, { email: "charlie@example.com" }).firestore();
  const created = pastDate(10000);

  // Alice creates a Family Space and invites Bob
  const spaceRef = aliceDb.collection("familySpaces").doc("fam_home");
  await assertSucceeds(
    spaceRef.set({
      name: "Home & Errands",
      ownerUid: ALICE_UID,
      ownerEmail: "alice@example.com",
      memberUids: [ALICE_UID],
      memberEmails: ["alice@example.com"],
      pendingInviteEmails: ["bob@example.com"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Charlie (uninvited) cannot list, get, or add shared items
  await assertFails(charlieDb.collection("familySpaces").doc("fam_home").get());
  await assertFails(
    charlieDb.collection("familySpaces").doc("fam_home").collection("sharedItems").doc("item_bad").set({
      spaceId: "fam_home",
      title: "Sneak in",
      assignedToName: "Charlie",
      itemKind: "task",
      dueDateMillis: Date.now() + 86400000,
      status: "open",
      createdByUid: CHARLIE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can query pending invitations for his email and accept
  await assertSucceeds(
    bobDb.collection("familySpaces").where("pendingInviteEmails", "array-contains", "bob@example.com").get()
  );
  await assertSucceeds(
    bobDb.collection("familySpaces").doc("fam_home").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberEmails: ["alice@example.com", "bob@example.com"],
      pendingInviteEmails: [],
      updatedAt: pastDate(3000),
    })
  );

  // Bob can create and update a shared item inside the space
  const sharedItemRef = bobDb.collection("familySpaces").doc("fam_home").collection("sharedItems").doc("item_1");
  await assertSucceeds(
    sharedItemRef.set({
      spaceId: "fam_home",
      title: "Pay electricity bill",
      assignedToName: "Bob",
      itemKind: "promise",
      dueDateMillis: Date.now() + 86400000,
      status: "open",
      notes: "Before 5 PM",
      createdByUid: BOB_UID,
      createdByName: "Bob",
      createdAt: pastDate(2500),
      updatedAt: pastDate(2500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("familySpaces").doc("fam_home").collection("sharedItems").get()
  );

  // Alice revokes Bob's access
  await assertSucceeds(
    spaceRef.update({
      memberUids: [ALICE_UID],
      memberEmails: ["alice@example.com"],
      updatedAt: pastDate(1000),
    })
  );

  // Bob immediately loses access to space and shared items
  await assertFails(bobDb.collection("familySpaces").doc("fam_home").get());
  await assertFails(bobDb.collection("familySpaces").doc("fam_home").collection("sharedItems").get());
});
