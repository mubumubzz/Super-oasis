const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DB_ID = "ai-studio-android-salontur-030e3269-489e-4f44-b813-458c51f0e9a6";
const SHOP_ID = "super_oasis_main";
const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "mubachuballa@gmail.com";
const STAFF_UID = "staff_uid_1";
const STAFF_EMAIL = "staff1@example.com";
const OUTSIDER_UID = "outsider_uid_9";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: emulatorHost,
      port: emulatorPort,
      rules: fs.readFileSync("./firestore.rules", "utf8"),
      databaseId: DB_ID
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

function baseShop(ownerUid = ADMIN_UID, memberUids = [ADMIN_UID], memberEmails = [ADMIN_EMAIL]) {
  const ts = nowMinus(2000);
  return {
    ownerUid,
    memberUids,
    memberEmails,
    salonName: "Super Oasis Group",
    salonNameAr: "مجموعة سوبر اوايسيس",
    salonPhone: "+971501234567",
    salonAddressEn: "Al Karama, Dubai",
    salonAddressAr: "الكرامة، دبي",
    vatNumber: "",
    vatPct: 5,
    vatInclusive: false,
    nextInvoiceNo: 1004,
    defaultCommissionPct: 40,
    currencySymbol: "AED ",
    notifyAllTurnsForAdmin: true,
    geofenceEnabled: false,
    shopLatitude: 0,
    shopLongitude: 0,
    geofenceRadiusMeters: 10,
    createdAt: ts,
    updatedAt: ts
  };
}

function adminDb() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true
  }).firestore();
}

function staffDb(verified = true, email = STAFF_EMAIL) {
  return testEnv.authenticatedContext(STAFF_UID, {
    email,
    email_verified: verified
  }).firestore();
}

function outsiderDb() {
  return testEnv.authenticatedContext(OUTSIDER_UID, {
    email: "stranger@example.com",
    email_verified: true
  }).firestore();
}

test("unauthenticated users cannot read or write shops", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("shops").doc(SHOP_ID).get());
  await assertFails(unauth.collection("shops").doc(SHOP_ID).set(baseShop()));
});

test("bootstrapped admin can create shop; spoofed unverified admin email cannot", async () => {
  const spoof = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false
  }).firestore();
  await assertFails(spoof.collection("shops").doc(SHOP_ID).set(baseShop("spoof_uid", ["spoof_uid"])));

  await assertSucceeds(adminDb().collection("shops").doc(SHOP_ID).set(baseShop()));
});

test("non-member outsider cannot read shop, read staff job, or run unfiltered/spoofed list queries", async () => {
  const ts = nowMinus(2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("shops").doc(SHOP_ID).set(baseShop(ADMIN_UID, [ADMIN_UID, STAFF_UID], [ADMIN_EMAIL, STAFF_EMAIL]));
    await db.collection("shops").doc(SHOP_ID).collection("jobs").doc("job_1").set({
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, STAFF_UID],
      customerName: "Rahul",
      serviceName: "Haircut",
      price: 35,
      type: "WALK_IN",
      status: "IN_PROGRESS",
      paymentMethod: "PENDING",
      createdAt: ts,
      updatedAt: ts
    });
  });
  await assertFails(outsiderDb().collection("shops").doc(SHOP_ID).get());
  await assertFails(outsiderDb().collection("shops").doc(SHOP_ID).collection("jobs").doc("job_1").get());
  await assertFails(outsiderDb().collection("shops").doc(SHOP_ID).collection("jobs").get());
  await assertFails(
    outsiderDb().collection("shops").doc(SHOP_ID).collection("jobs")
      .where("memberUids", "array-contains", STAFF_UID).get()
  );
});

test("approved verified email can join shop memberUids atomically; unverified cannot", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("shops").doc(SHOP_ID).set(baseShop(ADMIN_UID, [ADMIN_UID], [ADMIN_EMAIL, STAFF_EMAIL]));
  });
  await assertFails(
    staffDb(false).collection("shops").doc(SHOP_ID).update({
      memberUids: [ADMIN_UID, STAFF_UID],
      updatedAt: nowMinus(500)
    })
  );
  await assertSucceeds(
    staffDb(true).collection("shops").doc(SHOP_ID).update({
      memberUids: [ADMIN_UID, STAFF_UID],
      updatedAt: nowMinus(500)
    })
  );
});

test("valid Kotlin account create, member scoped list, and shadow-field / future-timestamp denials", async () => {
  const db = adminDb();
  const ts = nowMinus(2000);
  await assertSucceeds(db.collection("shops").doc(SHOP_ID).set(baseShop(ADMIN_UID, [ADMIN_UID, STAFF_UID], [ADMIN_EMAIL, STAFF_EMAIL])));

  const validAcc = {
    ownerUid: ADMIN_UID,
    memberUids: [ADMIN_UID, STAFF_UID],
    username: "sajeevan",
    passwordSalt: "salt123",
    passwordHash: "hash123",
    role: "STYLIST",
    displayName: "Sajeevan",
    specialty: "Senior",
    cabinNumber: "1",
    commissionPct: 40,
    attendance: "PRESENT",
    chair: "FREE",
    queueOrderMs: 1000,
    checkedInAtMs: 1000,
    lastTurnStartedAtMs: 0,
    breakStartedAtMs: 0,
    vacationStartedAtMs: 0,
    activeJobId: "",
    activeCustomerName: "",
    todayJobs: 0,
    todayRevenue: 0,
    todayCommission: 0,
    createdAt: ts,
    updatedAt: ts
  };

  await assertSucceeds(db.collection("shops").doc(SHOP_ID).collection("accounts").doc("u_sajeevan").set(validAcc));

  // Shadow field rejected
  await assertFails(db.collection("shops").doc(SHOP_ID).collection("accounts").doc("u_evil").set({
    ...validAcc,
    isSuperAdmin: true
  }));

  // Tampered future timestamp rejected
  await assertFails(db.collection("shops").doc(SHOP_ID).collection("accounts").doc("u_future").set({
    ...validAcc,
    createdAt: new Date(Date.now() + 60000),
    updatedAt: new Date(Date.now() + 60000)
  }));

  // Scoped member list query succeeds; unfiltered query fails
  await assertSucceeds(
    staffDb(true).collection("shops").doc(SHOP_ID).collection("accounts")
      .where("memberUids", "array-contains", STAFF_UID).get()
  );
  await assertFails(
    staffDb(true).collection("shops").doc(SHOP_ID).collection("accounts").get()
  );
});

test("staff can increment nextInvoiceNo on billing but cannot tamper geofence or delete shop", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("shops").doc(SHOP_ID).set(baseShop(ADMIN_UID, [ADMIN_UID, STAFF_UID], [ADMIN_EMAIL, STAFF_EMAIL]));
  });
  const sdb = staffDb(true);
  await assertSucceeds(sdb.collection("shops").doc(SHOP_ID).update({
    nextInvoiceNo: 1005,
    updatedAt: nowMinus(500)
  }));
  await assertFails(sdb.collection("shops").doc(SHOP_ID).update({
    geofenceEnabled: true,
    updatedAt: nowMinus(500)
  }));
  await assertFails(sdb.collection("shops").doc(SHOP_ID).delete());
});
