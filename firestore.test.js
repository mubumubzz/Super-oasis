const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_001";
const BARBER_UID = "barber_002";
const OUTSIDER_UID = "outsider_999";
const SALON_ID = "ROYAL01";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

async function seedSalonAndStaff(members = [OWNER_UID, BARBER_UID]) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(10000);
    await db.collection("salon_codes").doc(SALON_ID).set({
      salonId: SALON_ID,
      salonName: "Royal Studio",
      ownerId: OWNER_UID,
      createdAt: now,
    });
    await db.collection("salons").doc(SALON_ID).set({
      name: "Royal Studio",
      ownerId: OWNER_UID,
      joinCode: SALON_ID,
      memberUids: members,
      defaultCommissionPct: 40,
      currencySymbol: "₹",
      createdAt: now,
      updatedAt: now,
    });
    await db
      .collection("salons")
      .doc(SALON_ID)
      .collection("staff")
      .doc("staff_1")
      .set({
        salonId: SALON_ID,
        ownerId: OWNER_UID,
        memberUids: members,
        linkedUserId: BARBER_UID,
        name: "Arjun",
        role: "STYLIST",
        specialty: "Fade",
        commissionPct: 40,
        attendanceStatus: "PRESENT",
        chairStatus: "FREE",
        queueOrderMs: 1700000001000,
        checkedInAt: now,
        todayJobCount: 0,
        todayRevenue: 0,
        todayCommission: 0,
        createdAt: now,
        updatedAt: now,
      });
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  await seedSalonAndStaff();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("salon_codes").doc(SALON_ID).get());
  await assertFails(unauthDb.collection("salons").doc(SALON_ID).get());
  await assertFails(
    unauthDb.collection("salons").doc(SALON_ID).collection("staff").get()
  );
  await assertFails(
    unauthDb.collection("salons").doc(SALON_ID).collection("bookings").get()
  );
});

test("UserProfile strict owner isolation & schema validation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Salon Owner",
      email: "owner@example.com",
      language: "ml",
      notifyAllTurns: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider cannot read PII email or list users
  await assertFails(outsiderDb.collection("users").doc(OWNER_UID).get());
  await assertFails(outsiderDb.collection("users").get());

  // Partial update allowed
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).update({
      activeSalonId: SALON_ID,
      language: "en",
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      displayName: "Tampered",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can create salon code and salon; outsider cannot enumerate or read", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    ownerDb.collection("salon_codes").doc(SALON_ID).set({
      salonId: SALON_ID,
      salonName: "Royal Studio",
      ownerId: OWNER_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("salons").doc(SALON_ID).set({
      name: "Royal Studio",
      ownerId: OWNER_UID,
      joinCode: SALON_ID,
      memberUids: [OWNER_UID],
      defaultCommissionPct: 40,
      currencySymbol: "₹",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider can lookup code by exact ID, cannot list codes, cannot read salon
  await assertSucceeds(outsiderDb.collection("salon_codes").doc(SALON_ID).get());
  await assertFails(outsiderDb.collection("salon_codes").get());
  await assertFails(outsiderDb.collection("salons").doc(SALON_ID).get());
  await assertFails(outsiderDb.collection("salons").get());

  // Member query succeeds; unfiltered query fails
  await assertSucceeds(
    ownerDb.collection("salons").where("memberUids", "array-contains", OWNER_UID).get()
  );
  await assertFails(ownerDb.collection("salons").get());
});

test("Join request flow prevents ownerId spoofing and enforces PENDING -> APPROVED", async () => {
  await seedSalonAndStaff([OWNER_UID]);
  const barberDb = testEnv.authenticatedContext(BARBER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = pastDate();

  const jrRef = barberDb
    .collection("salons")
    .doc(SALON_ID)
    .collection("join_requests")
    .doc(BARBER_UID);

  // Spoofed ownerId fails
  await assertFails(
    jrRef.set({
      requestUid: BARBER_UID,
      salonId: SALON_ID,
      ownerId: BARBER_UID,
      memberUids: [BARBER_UID, BARBER_UID],
      displayName: "Arjun",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid join request succeeds
  await assertSucceeds(
    jrRef.set({
      requestUid: BARBER_UID,
      salonId: SALON_ID,
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, BARBER_UID],
      displayName: "Arjun",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Requester cannot self-approve
  await assertFails(
    jrRef.update({ status: "APPROVED", updatedAt: pastDate(1000) })
  );

  // Owner approves
  await assertSucceeds(
    ownerDb
      .collection("salons")
      .doc(SALON_ID)
      .collection("join_requests")
      .doc(BARBER_UID)
      .update({ status: "APPROVED", updatedAt: pastDate(1000) })
  );
});

test("Staff queue rotation, filtered queries, and owner-only commission edits", async () => {
  await seedSalonAndStaff();
  const barberDb = testEnv.authenticatedContext(BARBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const staffCol = barberDb.collection("salons").doc(SALON_ID).collection("staff");

  // Seed a doc without BARBER_UID so emulator proves unfiltered list is denied
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const now = pastDate(10000);
    await ctx.firestore().collection("salons").doc(SALON_ID).collection("staff").doc("staff_private").set({
      salonId: SALON_ID,
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID],
      name: "Other",
      role: "STYLIST",
      commissionPct: 40,
      attendanceStatus: "PRESENT",
      chairStatus: "FREE",
      queueOrderMs: 1700000002000,
      todayJobCount: 0,
      todayRevenue: 0,
      todayCommission: 0,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Aligned memberUids query succeeds; unfiltered query fails
  await assertSucceeds(
    staffCol.where("memberUids", "array-contains", BARBER_UID).get()
  );
  await assertFails(staffCol.get());
  await assertFails(
    outsiderDb
      .collection("salons")
      .doc(SALON_ID)
      .collection("staff")
      .doc("staff_1")
      .get()
  );

  // Barber can rotate queue timestamp & mark busy
  await assertSucceeds(
    staffCol.doc("staff_1").update({
      chairStatus: "BUSY",
      queueOrderMs: 1700000999000,
      lastTurnStartedAt: pastDate(1000),
      activeBookingId: "bk_1",
      activeCustomerName: "Rahul",
      updatedAt: pastDate(1000),
    })
  );

  // Barber cannot escalate commissionPct
  await assertFails(
    staffCol.doc("staff_1").update({
      commissionPct: 99,
      updatedAt: pastDate(500),
    })
  );
});

test("Bookings enforce terminal state lock; ledger and notifications validate cleanly", async () => {
  await seedSalonAndStaff();
  const barberDb = testEnv.authenticatedContext(BARBER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = pastDate();

  const bkRef = barberDb
    .collection("salons")
    .doc(SALON_ID)
    .collection("bookings")
    .doc("bk_1");

  await assertSucceeds(
    bkRef.set({
      salonId: SALON_ID,
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, BARBER_UID],
      customerName: "Rahul",
      serviceName: "Haircut",
      price: 250,
      bookingType: "REGULAR",
      assignedStaffId: "staff_1",
      assignedStaffName: "Arjun",
      assignedStaffUserId: BARBER_UID,
      requestedStaffId: "staff_1",
      status: "IN_PROGRESS",
      paymentMethod: "PENDING",
      startedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Complete booking
  await assertSucceeds(
    bkRef.update({
      status: "COMPLETED",
      paymentMethod: "UPI",
      completedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock blocks re-opening or changing price
  await assertFails(
    bkRef.update({
      price: 0,
      status: "WAITING",
      updatedAt: pastDate(500),
    })
  );

  // Ledger create
  await assertSucceeds(
    barberDb
      .collection("salons")
      .doc(SALON_ID)
      .collection("ledger")
      .doc("led_1")
      .set({
        salonId: SALON_ID,
        ownerId: OWNER_UID,
        memberUids: [OWNER_UID, BARBER_UID],
        entryType: "SERVICE_INCOME",
        title: "Haircut - Rahul",
        category: "Haircut",
        amount: 250,
        staffId: "staff_1",
        staffName: "Arjun",
        commissionAmount: 100,
        bookingId: "bk_1",
        paymentMethod: "UPI",
        dateKey: "2026-12-28",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Notification create & acknowledge
  const notifRef = barberDb
    .collection("salons")
    .doc(SALON_ID)
    .collection("notifications")
    .doc("n_1");
  await assertSucceeds(
    notifRef.set({
      salonId: SALON_ID,
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, BARBER_UID],
      targetStaffId: "staff_1",
      targetStaffName: "Arjun",
      targetUserId: BARBER_UID,
      eventType: "YOUR_TURN",
      title: "It's your turn!",
      message: "Next walk-in customer is ready.",
      titleMl: "നിങ്ങളുടെ പണിയായി!",
      messageMl: "അടുത്ത കസ്റ്റമർ തയ്യാറാണ്.",
      acknowledged: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    notifRef.update({
      acknowledged: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid dateKey in ledger
  await assertFails(
    ownerDb
      .collection("salons")
      .doc(SALON_ID)
      .collection("ledger")
      .doc("led_bad")
      .set({
        salonId: SALON_ID,
        ownerId: OWNER_UID,
        memberUids: [OWNER_UID, BARBER_UID],
        entryType: "EXPENSE",
        title: "Bad date",
        category: "Rent",
        amount: 100,
        commissionAmount: 0,
        paymentMethod: "CASH",
        dateKey: "28-12-2026",
        createdAt: now,
        updatedAt: now,
      })
  );
});
