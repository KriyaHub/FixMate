const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_homeowner_123";
const BOB_UID = "bob_carpenter_456";
const CHARLIE_UID = "charlie_other_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Alice Homeowner",
    email: "alice@example.com",
    role: "customer",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validProviderPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    businessName: "Bob's Fine Carpentry",
    ownerName: "Bob Builder",
    trade: "carpenter",
    bio: "Custom cabinets, doors, shelving, and general home woodwork repairs.",
    hourlyRate: 45.0,
    experienceYears: 8,
    city: "Austin",
    serviceArea: "Central & South Austin",
    latitude: 30.2672,
    longitude: -97.7431,
    available: true,
    skills: ["Door Repair", "Custom Shelving", "Cabinet Hinges"],
    responseTime: "Within 30 min",
    completedJobs: 0,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validJobPayload(customerId, providerId, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    customerId,
    customerName: "Alice Homeowner",
    customerPhone: "555-0199",
    providerId,
    providerName: "Bob's Fine Carpentry",
    providerTrade: "carpenter",
    title: "Fix kitchen cabinet hinge",
    description: "Two upper oak cabinet doors are sagging and need alignment or new hinges.",
    address: "123 Maple St, Apt 4B, Austin",
    preferredDate: "Dec 24, 2026",
    preferredTime: "10:00 AM - 12:00 PM",
    estimatedBudget: 120.0,
    status: "pending",
    createdAt: past,
    updatedAt: past,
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
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(unauth.collection("providers").where("available", "==", true).get());
  await assertFails(unauth.collection("providers").doc(BOB_UID).set(validProviderPayload(BOB_UID)));
  await assertFails(unauth.collection("jobs").where("customerId", "==", ALICE_UID).get());
});

test("Users collection: owner can create/read/update private profile; other users denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phone: "555-0100",
      address: "123 Maple St, Austin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read/write (PII protection)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ phone: "999-9999" }));

  // Reject ghost field & extra id field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      ...validUserPayload(BOB_UID),
    })
  );

  // Reject future timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(
      validUserPayload(BOB_UID, { createdAt: new Date(Date.now() + 120000) })
    )
  );
});

test("Providers collection: owner manages listing; signed-in users discover only available pros", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner can read their own non-existent provider profile path without PERMISSION_DENIED
  await assertSucceeds(bobDb.collection("providers").doc(BOB_UID).get());
  // Other users cannot read a non-existent provider profile path
  await assertFails(aliceDb.collection("providers").doc(BOB_UID).get());

  // Realistic first-time create with multiple services, no hourlyRate, empty skills, Google photoUrl, and no GPS coordinates
  await assertSucceeds(
    bobDb.collection("providers").doc(BOB_UID).set(
      (() => {
        const p = validProviderPayload(BOB_UID, {
          trades: ["carpenter", "plumber", "electrician"],
          skills: [],
          photoUrl: "https://lh3.googleusercontent.com/a/ACg8ocSamplePhotoUrl",
        });
        delete p.hourlyRate;
        delete p.latitude;
        delete p.longitude;
        return p;
      })()
    )
  );

  // Alice cannot spoof Bob's provider profile
  await assertFails(
    aliceDb.collection("providers").doc(BOB_UID).set(validProviderPayload(BOB_UID))
  );

  // Alice can query available providers (matches Kotlin discovery query)
  await assertSucceeds(aliceDb.collection("providers").where("available", "==", true).get());
  await assertSucceeds(
    aliceDb
      .collection("providers")
      .where("available", "==", true)
      .where("trade", "==", "carpenter")
      .get()
  );

  // Unfiltered providers query fails (must scope to available == true or userId == uid)
  await assertFails(aliceDb.collection("providers").get());

  // Bob switches availability off -> Alice can no longer get/discover him, Bob still can
  await assertSucceeds(
    bobDb.collection("providers").doc(BOB_UID).update({
      available: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("providers").doc(BOB_UID).get());
  await assertSucceeds(bobDb.collection("providers").doc(BOB_UID).get());
  await assertSucceeds(bobDb.collection("providers").where("userId", "==", BOB_UID).get());

  // Reject non-zero initial completedJobs on create
  await assertFails(
    aliceDb
      .collection("providers")
      .doc(ALICE_UID)
      .set(validProviderPayload(ALICE_UID, { completedJobs: 50 }))
  );

  // Reject jumping completedJobs by > 1 on update
  await assertFails(
    bobDb.collection("providers").doc(BOB_UID).update({
      completedJobs: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid +1 increment on completedJobs
  await assertSucceeds(
    bobDb.collection("providers").doc(BOB_UID).update({
      completedJobs: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Jobs collection: full request -> accept -> complete lifecycle & strict participant isolation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("providers").doc(BOB_UID).set(validProviderPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Self-booking must fail
  await assertFails(
    bobDb.collection("jobs").doc("self_job").set(validJobPayload(BOB_UID, BOB_UID))
  );

  // Non-existent provider must fail
  await assertFails(
    aliceDb.collection("jobs").doc("ghost_job").set(validJobPayload(ALICE_UID, CHARLIE_UID))
  );

  // Valid job creation by Alice targeting Bob
  await assertSucceeds(
    aliceDb.collection("jobs").doc("job_1").set(validJobPayload(ALICE_UID, BOB_UID))
  );

  // Matching participant queries succeed; unfiltered & third-party reads fail
  await assertSucceeds(aliceDb.collection("jobs").where("customerId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("jobs").where("providerId", "==", BOB_UID).get());
  await assertFails(aliceDb.collection("jobs").get());
  await assertFails(charlieDb.collection("jobs").doc("job_1").get());
  await assertFails(charlieDb.collection("jobs").where("customerId", "==", ALICE_UID).get());

  // Customer cannot self-accept a job
  await assertFails(
    aliceDb.collection("jobs").doc("job_1").update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Provider accepts pending job with arrival/contact note
  await assertSucceeds(
    bobDb.collection("jobs").doc("job_1").update({
      status: "accepted",
      providerNote: "I can come at 10 AM. Call me at 555-0244.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Provider cannot edit job description or title
  await assertFails(
    bobDb.collection("jobs").doc("job_1").update({
      title: "Tampered Title",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Customer marks accepted job completed
  await assertSucceeds(
    aliceDb.collection("jobs").doc("job_1").update({
      status: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot modify a completed job
  await assertFails(
    bobDb.collection("jobs").doc("job_1").update({
      status: "accepted",
      providerNote: "Reopening",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("jobs").doc("job_1").update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Portfolio & Catalog subcollections: owner manages items and photos; customers view only when provider is available", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Bob creates available provider profile with businessPhone
  await assertSucceeds(
    bobDb.collection("providers").doc(BOB_UID).set(
      validProviderPayload(BOB_UID, {
        trades: ["carpenter", "handyman"],
        businessPhone: "+91 9876543210",
      })
    )
  );

  // Bob adds previous job with photo
  await assertSucceeds(
    bobDb
      .collection("providers")
      .doc(BOB_UID)
      .collection("portfolio")
      .doc("job_prev_1")
      .set({
        providerId: BOB_UID,
        title: "Oak Wardrobe Assembly",
        trade: "carpenter",
        description: "Built and mounted 3-door custom wardrobe.",
        completedDate: "Dec 2026",
        duration: "6 hours",
        location: "Oakwood",
        photoData: ["data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/"],
        createdAt: past,
        updatedAt: past,
      })
  );

  // Bob adds catalog service with optional photo
  await assertSucceeds(
    bobDb
      .collection("providers")
      .doc(BOB_UID)
      .collection("catalog")
      .doc("cat_1")
      .set({
        providerId: BOB_UID,
        name: "Door Hinge Alignment",
        trade: "carpenter",
        description: "Adjust sagging doors and tighten hinges.",
        estimatedDuration: "1 hour",
        priceNote: "Depends on work & time",
        photoData: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/",
        createdAt: past,
        updatedAt: past,
      })
  );

  // Alice can read Bob's portfolio & catalog while Bob is available
  await assertSucceeds(
    aliceDb.collection("providers").doc(BOB_UID).collection("portfolio").get()
  );
  await assertSucceeds(
    aliceDb.collection("providers").doc(BOB_UID).collection("catalog").get()
  );

  // Alice cannot write or delete Bob's portfolio or catalog
  await assertFails(
    aliceDb
      .collection("providers")
      .doc(BOB_UID)
      .collection("portfolio")
      .doc("spoof_1")
      .set({
        providerId: BOB_UID,
        title: "Spoof Job",
        trade: "carpenter",
        photoData: [],
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    aliceDb
      .collection("providers")
      .doc(BOB_UID)
      .collection("catalog")
      .doc("cat_1")
      .delete()
  );

  // Reject more than 3 photos in portfolio
  await assertFails(
    bobDb
      .collection("providers")
      .doc(BOB_UID)
      .collection("portfolio")
      .doc("too_many_photos")
      .set({
        providerId: BOB_UID,
        title: "Too Many Photos",
        trade: "carpenter",
        photoData: ["a", "b", "c", "d"],
        createdAt: past,
        updatedAt: past,
      })
  );

  // Bob updates catalog item cleanly
  await assertSucceeds(
    bobDb
      .collection("providers")
      .doc(BOB_UID)
      .collection("catalog")
      .doc("cat_1")
      .update({
        estimatedDuration: "1–2 hours",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // When Bob pauses availability, Alice can no longer list his portfolio/catalog, Bob still can
  await assertSucceeds(
    bobDb.collection("providers").doc(BOB_UID).update({
      available: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("providers").doc(BOB_UID).collection("portfolio").get()
  );
  await assertFails(
    aliceDb.collection("providers").doc(BOB_UID).collection("catalog").get()
  );
  await assertSucceeds(
    bobDb.collection("providers").doc(BOB_UID).collection("portfolio").get()
  );
  await assertSucceeds(
    bobDb.collection("providers").doc(BOB_UID).collection("catalog").get()
  );
});

