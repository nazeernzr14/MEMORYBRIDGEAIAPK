const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PATIENT_UID = "patient_elena_01";
const CAREGIVER_UID = "caregiver_maya_02";
const STRANGER_UID = "stranger_eve_99";
const CARE_SPACE_ID = "space_elena_01";
const CARE_CODE = "K7M4P2";
const CONNECTION_ID = `${PATIENT_UID}_${CAREGIVER_UID}`;

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

async function seedCareSpaceAndConsent({
  accepted = true,
  canEditMemories = false,
} = {}) {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const members = accepted ? [PATIENT_UID, CAREGIVER_UID] : [PATIENT_UID];
    await db.collection("careSpaces").doc(CARE_SPACE_ID).set({
      patientUid: PATIENT_UID,
      patientName: "Elena",
      careCode: CARE_CODE,
      memberUids: members,
      emergencyContactName: "Maya",
      emergencyContactPhone: "+15550109999",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("careCodes").doc(CARE_CODE).set({
      careSpaceId: CARE_SPACE_ID,
      patientUid: PATIENT_UID,
      patientName: "Elena",
      createdAt: ts,
    });
    if (accepted) {
      await db.collection("caregiverConnections").doc(CONNECTION_ID).set({
        connectionId: CONNECTION_ID,
        patientUid: PATIENT_UID,
        patientName: "Elena",
        caregiverUid: CAREGIVER_UID,
        caregiverName: "Maya",
        caregiverEmail: "maya@example.com",
        careSpaceId: CARE_SPACE_ID,
        careCodeUsed: CARE_CODE,
        status: "ACCEPTED",
        patientConsent: true,
        canEditMemories,
        requestMessage: "Daughter",
        participantUids: [PATIENT_UID, CAREGIVER_UID],
        createdAt: ts,
        updatedAt: ts,
      });
    }
  });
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

// 1. Unauthenticated denial across all collections
test("Unauthenticated users cannot read or write any MemoryBridge AI collection", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(PATIENT_UID).get());
  await assertFails(unauthDb.collection("careSpaces").doc(CARE_SPACE_ID).get());
  await assertFails(unauthDb.collection("careCodes").doc(CARE_CODE).get());
  await assertFails(unauthDb.collection("caregiverConnections").doc(CONNECTION_ID).get());
  await assertFails(unauthDb.collection("caregiverInvitations").get());
  await assertFails(unauthDb.collection("memories").get());
  await assertFails(unauthDb.collection("familyMembers").get());
});

// 2. Stage 2 User profile schema, PII isolation, immutable role, and no password storage
test("User profile: Stage 2 schema works; password field, role change, cross-user read, and list denied", async () => {
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    patientDb.collection("users").doc(PATIENT_UID).set({
      uid: PATIENT_UID,
      fullName: "Elena Ramirez",
      email: "elena@example.com",
      role: "PATIENT",
      profileImageUrl: "https://example.com/elena.jpg",
      emailVerified: true,
      accountStatus: "ACTIVE",
      careSpaceId: CARE_SPACE_ID,
      careCode: CARE_CODE,
      emergencyContactName: "Maya",
      emergencyContactPhone: "+15550109999",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    strangerDb.collection("users").doc(STRANGER_UID).set({
      uid: STRANGER_UID,
      fullName: "Eve",
      email: "eve@example.com",
      password: "secret",
      role: "CAREGIVER",
      profileImageUrl: "",
      emailVerified: true,
      accountStatus: "ACTIVE",
      careSpaceId: "",
      careCode: "",
      emergencyContactName: "",
      emergencyContactPhone: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    patientDb.collection("users").doc(PATIENT_UID).update({
      fullName: "Elena M. Ramirez",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    patientDb.collection("users").doc(PATIENT_UID).update({
      role: "CAREGIVER",
      updatedAt: pastDate(500),
    })
  );

  await assertFails(caregiverDb.collection("users").doc(PATIENT_UID).get());
  await assertFails(strangerDb.collection("users").get());
});

// 3. Stage 2 & Stage 3 Caregiver Care Code request -> Patient Approval -> Permission Toggle -> Revocation
test("CaregiverConnection: Care Code request requires explicit patient consent, supports canEditMemories toggle, and revokes immediately", async () => {
  await seedCareSpaceAndConsent({ accepted: false });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);

  // Caregiver cannot self-approve without an invitation
  await assertFails(
    caregiverDb.collection("caregiverConnections").doc(CONNECTION_ID).set({
      connectionId: CONNECTION_ID,
      patientUid: PATIENT_UID,
      patientName: "Elena",
      caregiverUid: CAREGIVER_UID,
      caregiverName: "Maya",
      caregiverEmail: "maya@example.com",
      careSpaceId: CARE_SPACE_ID,
      careCodeUsed: CARE_CODE,
      status: "ACCEPTED",
      patientConsent: true,
      canEditMemories: false,
      requestMessage: "Auto-approve attempt",
      participantUids: [PATIENT_UID, CAREGIVER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Caregiver creates valid PENDING request via verified Care Code
  await assertSucceeds(
    caregiverDb.collection("caregiverConnections").doc(CONNECTION_ID).set({
      connectionId: CONNECTION_ID,
      patientUid: PATIENT_UID,
      patientName: "Elena",
      caregiverUid: CAREGIVER_UID,
      caregiverName: "Maya",
      caregiverEmail: "maya@example.com",
      careSpaceId: CARE_SPACE_ID,
      careCodeUsed: CARE_CODE,
      status: "PENDING",
      patientConsent: false,
      canEditMemories: false,
      requestMessage: "Hi Mom, it is Maya",
      participantUids: [PATIENT_UID, CAREGIVER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Caregiver cannot self-approve pending request
  await assertFails(
    caregiverDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      status: "ACCEPTED",
      patientConsent: true,
      updatedAt: pastDate(1500),
    })
  );

  // Patient explicitly approves connection
  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      status: "ACCEPTED",
      patientConsent: true,
      canEditMemories: false,
      updatedAt: pastDate(1200),
    })
  );

  // Caregiver cannot self-grant canEditMemories
  await assertFails(
    caregiverDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canEditMemories: true,
      updatedAt: pastDate(1000),
    })
  );

  // Patient grants canEditMemories
  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canEditMemories: true,
      updatedAt: pastDate(900),
    })
  );

  // Stranger cannot read connection
  await assertFails(strangerDb.collection("caregiverConnections").doc(CONNECTION_ID).get());

  // Patient revokes -> CareSpace read immediately fails
  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      status: "REVOKED",
      patientConsent: false,
      canEditMemories: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(caregiverDb.collection("careSpaces").doc(CARE_SPACE_ID).get());
});

// 4. Stage 3 Patient-Initiated Caregiver Invitation -> Invited Caregiver Accepts -> Stranger Blocked
test("CaregiverInvitation: Patient invites specific caregiver email; invited caregiver accepts; stranger blocked", async () => {
  await seedCareSpaceAndConsent({ accepted: false });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "Maya@Example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);
  const invId = "inv_maya_01";

  // Patient sends invitation to maya@example.com
  await assertSucceeds(
    patientDb.collection("caregiverInvitations").doc(invId).set({
      invitationId: invId,
      patientUid: PATIENT_UID,
      patientName: "Elena",
      careSpaceId: CARE_SPACE_ID,
      careCode: CARE_CODE,
      invitedCaregiverEmail: "maya@example.com",
      inviteMessage: "Please join my MemoryBridge AI family circle.",
      canEditMemories: true,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invited caregiver can list invitations matching their lowercased email
  await assertSucceeds(
    caregiverDb
      .collection("caregiverInvitations")
      .where("invitedCaregiverEmail", "==", "maya@example.com")
      .get()
  );

  // Stranger CANNOT read or accept Maya's invitation
  await assertFails(strangerDb.collection("caregiverInvitations").doc(invId).get());
  await assertFails(
    strangerDb.collection("caregiverConnections").doc(`${PATIENT_UID}_${STRANGER_UID}`).set({
      connectionId: `${PATIENT_UID}_${STRANGER_UID}`,
      patientUid: PATIENT_UID,
      patientName: "Elena",
      caregiverUid: STRANGER_UID,
      caregiverName: "Eve",
      caregiverEmail: "eve@example.com",
      careSpaceId: CARE_SPACE_ID,
      careCodeUsed: CARE_CODE,
      status: "ACCEPTED",
      patientConsent: true,
      canEditMemories: true,
      invitationId: invId,
      requestMessage: "",
      participantUids: [PATIENT_UID, STRANGER_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invited caregiver accepts invitation in atomic batch
  const acceptBatch = caregiverDb.batch();
  acceptBatch.update(caregiverDb.collection("caregiverInvitations").doc(invId), {
    status: "ACCEPTED",
    updatedAt: pastDate(1000),
  });
  acceptBatch.set(caregiverDb.collection("caregiverConnections").doc(CONNECTION_ID), {
    connectionId: CONNECTION_ID,
    patientUid: PATIENT_UID,
    patientName: "Elena",
    caregiverUid: CAREGIVER_UID,
    caregiverName: "Maya",
    caregiverEmail: "maya@example.com",
    careSpaceId: CARE_SPACE_ID,
    careCodeUsed: CARE_CODE,
    status: "ACCEPTED",
    patientConsent: true,
    canEditMemories: true,
    invitationId: invId,
    requestMessage: "",
    participantUids: [PATIENT_UID, CAREGIVER_UID],
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(acceptBatch.commit());

  // Caregiver now has consent to read Patient's CareSpace
  await assertSucceeds(caregiverDb.collection("careSpaces").doc(CARE_SPACE_ID).get());
});

// 5. Stage 3 Memory Book CRUD, Caregiver Add, Permission-Gated Caregiver Edit, Patient-Only Delete, Unauthorized Denial
test("Memories: Patient full CRUD; authorized caregiver read & add; caregiver edit requires canEditMemories; unauthorized denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true, canEditMemories: false });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);

  // Empty-collection list query works for Patient and authorized Caregiver
  await assertSucceeds(
    patientDb.collection("memories").where("patientUid", "==", PATIENT_UID).get()
  );
  await assertSucceeds(
    caregiverDb.collection("memories").where("patientUid", "==", PATIENT_UID).get()
  );
  // Unauthorized stranger list query DENIED
  await assertFails(
    strangerDb.collection("memories").where("patientUid", "==", PATIENT_UID).get()
  );

  // 1) Patient creates a memory with uploaded HTTPS photo URL
  await assertSucceeds(
    patientDb.collection("memories").doc("mem_1").set({
      memoryId: "mem_1",
      patientUid: PATIENT_UID,
      title: "Summer at Lake Tahoe",
      description: "The whole family gathered by the cabin dock for sunset.",
      imageUrls: ["https://firebasestorage.googleapis.com/v0/b/demo/o/mem_1.jpg"],
      storagePaths: [`patients/${PATIENT_UID}/memories/mem_1/photo_1.jpg`],
      memoryDate: pastDate(86400000),
      location: "Lake Tahoe, CA",
      category: "TRAVEL",
      createdBy: PATIENT_UID,
      createdByName: "Elena",
      updatedBy: PATIENT_UID,
      updatedByName: "Elena",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2) Authorized caregiver can read and list patient memories
  await assertSucceeds(caregiverDb.collection("memories").doc("mem_1").get());
  await assertSucceeds(
    caregiverDb.collection("memories").where("patientUid", "==", PATIENT_UID).get()
  );

  // 3) Authorized caregiver can add a new memory on behalf of the patient
  await assertSucceeds(
    caregiverDb.collection("memories").doc("mem_2").set({
      memoryId: "mem_2",
      patientUid: PATIENT_UID,
      title: "Graduation Day",
      description: "Elena celebrating Maya's nursing graduation.",
      imageUrls: [],
      storagePaths: [],
      memoryDate: pastDate(172800000),
      location: "San Francisco",
      category: "EDUCATION",
      createdBy: CAREGIVER_UID,
      createdByName: "Maya",
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4) Caregiver CANNOT edit memory when canEditMemories == false
  await assertFails(
    caregiverDb.collection("memories").doc("mem_1").update({
      title: "Unauthorized Edit",
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      updatedAt: pastDate(1000),
    })
  );

  // 5) Patient enables canEditMemories -> Caregiver CAN now edit memory
  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canEditMemories: true,
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    caregiverDb.collection("memories").doc("mem_1").update({
      title: "Summer Sunset at Lake Tahoe",
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      updatedAt: pastDate(900),
    })
  );

  // 6) Caregiver STILL cannot delete patient's memory (Patient retains deletion control)
  await assertFails(caregiverDb.collection("memories").doc("mem_1").delete());

  // 7) Stranger cannot read, create, update, or delete patient's memories
  await assertFails(strangerDb.collection("memories").doc("mem_1").get());
  await assertFails(strangerDb.collection("memories").doc("mem_1").delete());

  // 8) Patient edits and deletes own memory
  await assertSucceeds(
    patientDb.collection("memories").doc("mem_1").update({
      location: "South Lake Tahoe, CA",
      updatedBy: PATIENT_UID,
      updatedByName: "Elena",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(patientDb.collection("memories").doc("mem_1").delete());
});

// 6. Stage 3 Important People (familyMembers) CRUD & Privacy Rules
test("FamilyMembers: Patient full CRUD; authorized caregiver read-only; unauthorized caregiver denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);

  // Patient adds an Important Person
  await assertSucceeds(
    patientDb.collection("familyMembers").doc("person_1").set({
      personId: "person_1",
      patientUid: PATIENT_UID,
      name: "Maya Ramirez",
      relationship: "DAUGHTER",
      profileImageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/maya.jpg",
      storagePath: `patients/${PATIENT_UID}/familyMembers/person_1/avatar.jpg`,
      phoneNumber: "+1 555-019-2834",
      description: "Eldest daughter who visits every Sunday afternoon.",
      notes: "Lives 15 minutes away on Oak Street. Brings chamomile tea.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Consented caregiver can read and list Important People
  await assertSucceeds(caregiverDb.collection("familyMembers").doc("person_1").get());
  await assertSucceeds(
    caregiverDb.collection("familyMembers").where("patientUid", "==", PATIENT_UID).get()
  );

  // Caregiver CANNOT edit or delete Important People (patient-managed)
  await assertFails(
    caregiverDb.collection("familyMembers").doc("person_1").update({
      notes: "Tampered note",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(caregiverDb.collection("familyMembers").doc("person_1").delete());

  // Stranger CANNOT read or list Important People
  await assertFails(strangerDb.collection("familyMembers").doc("person_1").get());
  await assertFails(
    strangerDb.collection("familyMembers").where("patientUid", "==", PATIENT_UID).get()
  );

  // Patient updates and deletes Important Person
  await assertSucceeds(
    patientDb.collection("familyMembers").doc("person_1").update({
      notes: "Visits every Sunday at 2 PM.",
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(patientDb.collection("familyMembers").doc("person_1").delete());
});

// 7. Private Diary strict isolation preserved
test("Private Diary: patient owns entries; consented caregiver and stranger cannot read or list", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    patientDb.collection("users").doc(PATIENT_UID).collection("diaryEntries").doc("diary_1").set({
      ownerUid: PATIENT_UID,
      title: "Morning Walk",
      content: "The garden roses smelled wonderful today.",
      mood: "GRATEFUL",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    caregiverDb.collection("users").doc(PATIENT_UID).collection("diaryEntries").doc("diary_1").get()
  );
});

// 8. Stage 4 Medicines: Patient full CRUD, Consented Caregiver read, Schedule-only Caregiver edit (never dosage/instructions/name), Unauthorized denied
test("Medicines: Patient CRUD; consented caregiver read; caregiver cannot edit dosage or instructions even with schedule permission", async () => {
  await seedCareSpaceAndConsent({ accepted: true, canEditMemories: false });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);

  // Unauthenticated denied
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("medicines").get());

  // Patient creates a medicine
  await assertSucceeds(
    patientDb.collection("medicines").doc("med_1").set({
      medicineId: "med_1",
      patientUid: PATIENT_UID,
      medicineName: "Donepezil",
      imageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/med_1.jpg",
      storagePath: `patients/${PATIENT_UID}/medicines/med_1/photo.jpg`,
      dosage: "5 mg",
      instructions: "Take after dinner with water.",
      frequency: "ONCE_DAILY",
      reminderTimes: ["20:00"],
      selectedDays: [1, 2, 3, 4, 5, 6, 7],
      startDate: pastDate(86400000),
      endDate: null,
      notes: "Prescribed by Dr. Patel",
      createdBy: PATIENT_UID,
      createdByName: "Elena",
      updatedBy: PATIENT_UID,
      updatedByName: "Elena",
      createdAt: ts,
      updatedAt: ts,
      isActive: true,
    })
  );

  // Consented caregiver can read & list patient's medicines
  await assertSucceeds(caregiverDb.collection("medicines").doc("med_1").get());
  await assertSucceeds(
    caregiverDb.collection("medicines").where("patientUid", "==", PATIENT_UID).get()
  );

  // Stranger CANNOT read or list patient's medicines
  await assertFails(strangerDb.collection("medicines").doc("med_1").get());
  await assertFails(
    strangerDb.collection("medicines").where("patientUid", "==", PATIENT_UID).get()
  );

  // Caregiver CANNOT update schedule before patient grants canManageMedicineSchedules
  await assertFails(
    caregiverDb.collection("medicines").doc("med_1").update({
      reminderTimes: ["20:30"],
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      updatedAt: pastDate(1500),
    })
  );

  // Caregiver CANNOT self-grant canManageMedicineSchedules
  await assertFails(
    caregiverDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canManageMedicineSchedules: true,
      updatedAt: pastDate(1400),
    })
  );

  // Patient explicitly grants canManageMedicineSchedules
  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canManageMedicineSchedules: true,
      updatedAt: pastDate(1300),
    })
  );

  // Caregiver WITH permission CAN adjust reminderTimes & notes
  await assertSucceeds(
    caregiverDb.collection("medicines").doc("med_1").update({
      reminderTimes: ["20:30"],
      notes: "Moved 30 minutes later after dinner.",
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      updatedAt: pastDate(1200),
    })
  );

  // Caregiver WITH permission STILL CANNOT change dosage, instructions, or medicineName
  await assertFails(
    caregiverDb.collection("medicines").doc("med_1").update({
      dosage: "10 mg",
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      updatedAt: pastDate(1100),
    })
  );
  await assertFails(
    caregiverDb.collection("medicines").doc("med_1").update({
      instructions: "Take two tablets",
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      updatedAt: pastDate(1050),
    })
  );
  await assertFails(
    caregiverDb.collection("medicines").doc("med_1").update({
      medicineName: "Different Drug",
      updatedBy: CAREGIVER_UID,
      updatedByName: "Maya",
      updatedAt: pastDate(1000),
    })
  );

  // Caregiver CANNOT delete patient's medicine
  await assertFails(caregiverDb.collection("medicines").doc("med_1").delete());

  // Patient CAN edit dosage/instructions and delete own medicine
  await assertSucceeds(
    patientDb.collection("medicines").doc("med_1").update({
      dosage: "5 mg tablet",
      updatedBy: PATIENT_UID,
      updatedByName: "Elena",
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(patientDb.collection("medicines").doc("med_1").delete());
});

// 9. Stage 4 Medicine Logs: Patient writes & updates own logs; Consented Caregiver read-only; Unauthorized denied
test("MedicineLogs: Patient logs reminder responses; consented caregiver read-only; stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const scheduledTs = pastDate(60000);
  const ts = pastDate(5000);
  const logId = "med_1_29500000";

  // Patient logs SNOOZED first
  await assertSucceeds(
    patientDb.collection("medicineLogs").doc(logId).set({
      logId,
      medicineId: "med_1",
      medicineName: "Donepezil",
      dosage: "5 mg",
      patientUid: PATIENT_UID,
      scheduledTime: scheduledTs,
      responseTime: ts,
      status: "SNOOZED",
      notes: "Snoozed for 10 minutes",
      createdAt: ts,
    })
  );

  // Patient updates same dose to TAKEN
  await assertSucceeds(
    patientDb.collection("medicineLogs").doc(logId).update({
      status: "TAKEN",
      responseTime: pastDate(1000),
      notes: "Taken with evening tea",
    })
  );

  // Consented caregiver can read & list logs
  await assertSucceeds(caregiverDb.collection("medicineLogs").doc(logId).get());
  await assertSucceeds(
    caregiverDb.collection("medicineLogs").where("patientUid", "==", PATIENT_UID).get()
  );

  // Caregiver CANNOT write, update, or delete patient's logs
  await assertFails(
    caregiverDb.collection("medicineLogs").doc(logId).update({
      status: "MISSED",
      responseTime: pastDate(500),
    })
  );
  await assertFails(caregiverDb.collection("medicineLogs").doc(logId).delete());

  // Stranger CANNOT read or list logs
  await assertFails(strangerDb.collection("medicineLogs").doc(logId).get());
  await assertFails(
    strangerDb.collection("medicineLogs").where("patientUid", "==", PATIENT_UID).get()
  );
});

// 10. Stage 4 Caregiver Notifications & Reminder Settings
test("Notifications & ReminderSettings: Recipient-scoped notifications, caregiver read-only settings, stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(4000);

  // Patient saves reminderSettings
  await assertSucceeds(
    patientDb.collection("reminderSettings").doc(PATIENT_UID).set({
      patientUid: PATIENT_UID,
      snoozeMinutes: 10,
      missedGraceMinutes: 30,
      notifyCaregiverOnMissed: true,
      notifyCaregiverOnNotTaken: true,
      notifyCaregiverOnScheduleChange: true,
      updatedAt: ts,
    })
  );

  // Consented caregiver can read reminderSettings, cannot overwrite
  await assertSucceeds(caregiverDb.collection("reminderSettings").doc(PATIENT_UID).get());
  await assertFails(
    caregiverDb.collection("reminderSettings").doc(PATIENT_UID).update({
      snoozeMinutes: 30,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(strangerDb.collection("reminderSettings").doc(PATIENT_UID).get());

  // Patient creates a MISSED_MEDICINE notification for consented caregiver
  const notifId = `missed_medicine_med_1_29500000_${CAREGIVER_UID}`;
  await assertSucceeds(
    patientDb.collection("notifications").doc(notifId).set({
      notificationId: notifId,
      userUid: CAREGIVER_UID,
      patientUid: PATIENT_UID,
      type: "MISSED_MEDICINE",
      title: "Missed Medicine Reminder",
      message: "Elena missed Donepezil (5 mg) scheduled for 8:00 PM.",
      relatedMedicineId: "med_1",
      createdAt: ts,
      isRead: false,
    })
  );

  // Patient CANNOT send notification to unconsented stranger
  await assertFails(
    patientDb.collection("notifications").doc(`missed_med_1_${STRANGER_UID}`).set({
      notificationId: `missed_med_1_${STRANGER_UID}`,
      userUid: STRANGER_UID,
      patientUid: PATIENT_UID,
      type: "MISSED_MEDICINE",
      title: "Missed",
      message: "Unauthorized recipient",
      relatedMedicineId: "med_1",
      createdAt: ts,
      isRead: false,
    })
  );

  // Caregiver reads own notification and marks isRead = true (cannot alter message)
  await assertSucceeds(caregiverDb.collection("notifications").doc(notifId).get());
  await assertSucceeds(
    caregiverDb.collection("notifications").where("userUid", "==", CAREGIVER_UID).get()
  );
  await assertFails(
    caregiverDb.collection("notifications").doc(notifId).update({
      message: "Altered text",
      isRead: true,
    })
  );
  await assertSucceeds(
    caregiverDb.collection("notifications").doc(notifId).update({
      isRead: true,
    })
  );

  // Stranger cannot read caregiver's notification
  await assertFails(strangerDb.collection("notifications").doc(notifId).get());

  // Schedule-authorized caregiver sends SCHEDULE_CHANGE notification to patient
  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canManageMedicineSchedules: true,
      updatedAt: pastDate(2000),
    })
  );
  const schedNotifId = `schedule_change_med_1_29500001_${PATIENT_UID}`;
  await assertSucceeds(
    caregiverDb.collection("notifications").doc(schedNotifId).set({
      notificationId: schedNotifId,
      userUid: PATIENT_UID,
      patientUid: PATIENT_UID,
      type: "SCHEDULE_CHANGE",
      title: "Medicine Schedule Updated",
      message: "Maya updated Donepezil reminder time to 8:30 PM.",
      relatedMedicineId: "med_1",
      createdAt: pastDate(1500),
      isRead: false,
    })
  );
  await assertSucceeds(patientDb.collection("notifications").doc(schedNotifId).get());
});

// 11. Stage 5 Personal Diary: strict PRIVATE isolation, explicit patient sharing, instant revocation, caregiver write/flip denial
test("Stage 5 DiaryEntries: PRIVATE blocked from caregiver; SHARED readable by consented caregiver; revocation blocks immediately; caregiver cannot flip privacy", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);

  // Unauthenticated denied
  await assertFails(unauthDb.collection("diaryEntries").get());

  // Patient creates a PRIVATE diary entry
  await assertSucceeds(
    patientDb.collection("diaryEntries").doc("entry_1").set({
      entryId: "entry_1",
      patientUid: PATIENT_UID,
      title: "Quiet Morning Reflections",
      content: "Felt peaceful watering the jasmine on the porch today.",
      imageUrls: ["https://firebasestorage.googleapis.com/v0/b/demo/o/diary1.jpg"],
      storagePaths: [`patients/${PATIENT_UID}/diaryEntries/entry_1/photo_1.jpg`],
      entryDate: pastDate(60000),
      privacy: "PRIVATE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Patient can read and list all own diary entries
  await assertSucceeds(patientDb.collection("diaryEntries").doc("entry_1").get());
  await assertSucceeds(
    patientDb.collection("diaryEntries").where("patientUid", "==", PATIENT_UID).get()
  );

  // Consented caregiver CANNOT read PRIVATE entry or run unfiltered list query
  await assertFails(caregiverDb.collection("diaryEntries").doc("entry_1").get());
  await assertFails(
    caregiverDb.collection("diaryEntries").where("patientUid", "==", PATIENT_UID).get()
  );

  // Caregiver CANNOT flip a PRIVATE entry to SHARED_WITH_CAREGIVER, edit, or delete it
  await assertFails(
    caregiverDb.collection("diaryEntries").doc("entry_1").update({
      privacy: "SHARED_WITH_CAREGIVER",
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(caregiverDb.collection("diaryEntries").doc("entry_1").delete());

  // Patient explicitly shares entry with caregiver
  await assertSucceeds(
    patientDb.collection("diaryEntries").doc("entry_1").update({
      privacy: "SHARED_WITH_CAREGIVER",
      updatedAt: pastDate(1800),
    })
  );

  // Consented caregiver CAN now read entry and list SHARED_WITH_CAREGIVER entries
  await assertSucceeds(caregiverDb.collection("diaryEntries").doc("entry_1").get());
  await assertSucceeds(
    caregiverDb
      .collection("diaryEntries")
      .where("patientUid", "==", PATIENT_UID)
      .where("privacy", "==", "SHARED_WITH_CAREGIVER")
      .get()
  );

  // Stranger STILL CANNOT read even a shared diary entry
  await assertFails(strangerDb.collection("diaryEntries").doc("entry_1").get());
  await assertFails(
    strangerDb
      .collection("diaryEntries")
      .where("patientUid", "==", PATIENT_UID)
      .where("privacy", "==", "SHARED_WITH_CAREGIVER")
      .get()
  );

  // Patient revokes sharing back to PRIVATE -> caregiver immediately blocked again
  await assertSucceeds(
    patientDb.collection("diaryEntries").doc("entry_1").update({
      privacy: "PRIVATE",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(caregiverDb.collection("diaryEntries").doc("entry_1").get());

  // Patient deletes own entry
  await assertSucceeds(patientDb.collection("diaryEntries").doc("entry_1").delete());
});

// 12. Stage 5 Daily Routines & Routine Completion Logs
test("Stage 5 Routines & RoutineLogs: Patient full CRUD; consented caregiver read-only; stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);

  // Patient creates a daily routine
  await assertSucceeds(
    patientDb.collection("routines").doc("routine_1").set({
      routineId: "routine_1",
      patientUid: PATIENT_UID,
      title: "Evening walk",
      description: "Walk slowly around the courtyard garden for 15 minutes.",
      iconKey: "WALK",
      scheduledTime: "17:30",
      recurringDays: [1, 2, 3, 4, 5, 6, 7],
      isActive: true,
      createdBy: PATIENT_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Consented caregiver can read and list routines, CANNOT create/update/delete
  await assertSucceeds(caregiverDb.collection("routines").doc("routine_1").get());
  await assertSucceeds(
    caregiverDb.collection("routines").where("patientUid", "==", PATIENT_UID).get()
  );
  await assertFails(
    caregiverDb.collection("routines").doc("routine_1").update({
      scheduledTime: "18:00",
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(caregiverDb.collection("routines").doc("routine_1").delete());

  // Stranger denied
  await assertFails(strangerDb.collection("routines").doc("routine_1").get());
  await assertFails(
    strangerDb.collection("routines").where("patientUid", "==", PATIENT_UID).get()
  );

  // Patient logs routine completion
  const logId = "routine_1_29500000";
  await assertSucceeds(
    patientDb.collection("routineLogs").doc(logId).set({
      logId,
      routineId: "routine_1",
      routineTitle: "Evening walk",
      patientUid: PATIENT_UID,
      scheduledTime: pastDate(30000),
      completedAt: pastDate(2000),
      status: "COMPLETED",
      updatedAt: pastDate(2000),
    })
  );

  // Consented caregiver can read & list routine logs, CANNOT mutate
  await assertSucceeds(caregiverDb.collection("routineLogs").doc(logId).get());
  await assertSucceeds(
    caregiverDb.collection("routineLogs").where("patientUid", "==", PATIENT_UID).get()
  );
  await assertFails(
    caregiverDb.collection("routineLogs").doc(logId).update({
      status: "SKIPPED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(strangerDb.collection("routineLogs").doc(logId).get());

  // Patient updates and deletes routine & log
  await assertSucceeds(
    patientDb.collection("routines").doc("routine_1").update({
      scheduledTime: "18:00",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(patientDb.collection("routineLogs").doc(logId).delete());
  await assertSucceeds(patientDb.collection("routines").doc("routine_1").delete());
});

// 13. Stage 5 Mood Tracker privacy enforcement
test("Stage 5 MoodRecords: PRIVATE mood denied to caregiver; SHARED mood readable by consented caregiver; caregiver cannot mutate", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(4000);

  // Patient creates PRIVATE mood and SHARED mood
  await assertSucceeds(
    patientDb.collection("moodRecords").doc("mood_private").set({
      moodId: "mood_private",
      patientUid: PATIENT_UID,
      mood: "ANXIOUS",
      note: "Felt a bit overwhelmed before lunch.",
      moodDate: pastDate(10000),
      privacy: "PRIVATE",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    patientDb.collection("moodRecords").doc("mood_shared").set({
      moodId: "mood_shared",
      patientUid: PATIENT_UID,
      mood: "HAPPY",
      note: "Enjoyed looking at family photos.",
      moodDate: pastDate(5000),
      privacy: "SHARED_WITH_CAREGIVER",
      createdAt: ts,
    })
  );

  // Caregiver blocked on PRIVATE mood and unfiltered list
  await assertFails(caregiverDb.collection("moodRecords").doc("mood_private").get());
  await assertFails(
    caregiverDb.collection("moodRecords").where("patientUid", "==", PATIENT_UID).get()
  );

  // Caregiver allowed on SHARED mood and filtered list
  await assertSucceeds(caregiverDb.collection("moodRecords").doc("mood_shared").get());
  await assertSucceeds(
    caregiverDb
      .collection("moodRecords")
      .where("patientUid", "==", PATIENT_UID)
      .where("privacy", "==", "SHARED_WITH_CAREGIVER")
      .get()
  );

  // Caregiver CANNOT flip privacy or delete mood records
  await assertFails(
    caregiverDb.collection("moodRecords").doc("mood_private").update({
      privacy: "SHARED_WITH_CAREGIVER",
    })
  );
  await assertFails(caregiverDb.collection("moodRecords").doc("mood_shared").delete());

  // Stranger denied on both
  await assertFails(strangerDb.collection("moodRecords").doc("mood_shared").get());

  // Patient revokes sharing on mood_shared -> caregiver blocked
  await assertSucceeds(
    patientDb.collection("moodRecords").doc("mood_shared").update({
      privacy: "PRIVATE",
    })
  );
  await assertFails(caregiverDb.collection("moodRecords").doc("mood_shared").get());
});

// 14. Stage 5 Calendar Events & EVENT_UPDATE notifications
test("Stage 5 Events: Patient full CRUD; consented caregiver adds & manages own events only; EVENT_UPDATE notifications authorized; stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(5000);
  const futureEventDate = new Date(Date.now() + 86400000);
  const futureReminder = new Date(Date.now() + 86400000 - 1800000);

  // Patient creates an event
  await assertSucceeds(
    patientDb.collection("events").doc("evt_patient").set({
      eventId: "evt_patient",
      patientUid: PATIENT_UID,
      title: "Morning Tea with Neighbors",
      description: "Bring lemon scones.",
      category: "PERSONAL_ACTIVITY",
      eventDate: futureEventDate,
      startTime: "10:00",
      endTime: "11:00",
      location: "Sunroom",
      reminderTime: futureReminder,
      reminderMinutesBefore: 30,
      createdBy: PATIENT_UID,
      createdByName: "Elena",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Consented caregiver reads event and creates a Doctor Appointment event for Patient
  await assertSucceeds(caregiverDb.collection("events").doc("evt_patient").get());
  await assertSucceeds(
    caregiverDb.collection("events").doc("evt_caregiver").set({
      eventId: "evt_caregiver",
      patientUid: PATIENT_UID,
      title: "Dr. Patel Checkup",
      description: "Routine checkup. Maya will drive.",
      category: "DOCTOR_APPOINTMENT",
      eventDate: futureEventDate,
      startTime: "14:30",
      endTime: "15:30",
      location: "Mercy Health Clinic",
      reminderTime: futureReminder,
      reminderMinutesBefore: 60,
      createdBy: CAREGIVER_UID,
      createdByName: "Maya",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Caregiver CAN update own created event, CANNOT edit or delete Patient's event
  await assertSucceeds(
    caregiverDb.collection("events").doc("evt_caregiver").update({
      location: "Mercy Health Clinic, Suite 210",
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    caregiverDb.collection("events").doc("evt_patient").update({
      title: "Unauthorized Edit",
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(caregiverDb.collection("events").doc("evt_patient").delete());

  // Consented caregiver sends EVENT_UPDATE notification to Patient
  const evtNotifId = `event_update_evt_caregiver_${PATIENT_UID}`;
  await assertSucceeds(
    caregiverDb.collection("notifications").doc(evtNotifId).set({
      notificationId: evtNotifId,
      userUid: PATIENT_UID,
      patientUid: PATIENT_UID,
      type: "EVENT_UPDATE",
      title: "New Calendar Event",
      message: "Maya added Dr. Patel Checkup at 2:30 PM.",
      relatedMedicineId: "evt_caregiver",
      createdAt: pastDate(1200),
      isRead: false,
    })
  );

  // Stranger CANNOT read events or send EVENT_UPDATE
  await assertFails(strangerDb.collection("events").doc("evt_patient").get());
  await assertFails(
    strangerDb.collection("notifications").doc(`event_update_evt_stranger_${PATIENT_UID}`).set({
      notificationId: `event_update_evt_stranger_${PATIENT_UID}`,
      userUid: PATIENT_UID,
      patientUid: PATIENT_UID,
      type: "EVENT_UPDATE",
      title: "Spam",
      message: "Unauthorized event",
      relatedMedicineId: "evt_caregiver",
      createdAt: pastDate(1000),
      isRead: false,
    })
  );

  // Caregiver can delete own created event; Patient can delete any event on their calendar
  await assertSucceeds(caregiverDb.collection("events").doc("evt_caregiver").delete());
  await assertSucceeds(patientDb.collection("events").doc("evt_patient").delete());
});

// 15. Stage 6 Cognitive Games: gamePreferences privacy toggle & gameSessions anti-tampering
test("Stage 6 Games, GamePreferences & GameSessions: Patient owns scores/preferences; caregiver read-only only when shared; caregiver cannot fabricate or edit scores; stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(4000);

  // Unauthenticated denied across Stage 6 collections
  await assertFails(unauthDb.collection("games").get());
  await assertFails(unauthDb.collection("gamePreferences").doc(PATIENT_UID).get());
  await assertFails(unauthDb.collection("gameSessions").get());

  // Signed-in users can read /games catalog, nobody can overwrite it from client
  await assertSucceeds(patientDb.collection("games").get());
  await assertFails(
    patientDb.collection("games").doc("memory_card_matching").set({
      gameId: "memory_card_matching",
      gameName: "Tampered",
      description: "x",
      category: "Memory",
      difficultyLevels: ["EASY"],
      isActive: true,
    })
  );

  // Patient saves gamePreferences with sharing enabled
  await assertSucceeds(
    patientDb.collection("gamePreferences").doc(PATIENT_UID).set({
      patientUid: PATIENT_UID,
      favouriteGameIds: ["memory_card_matching", "word_puzzle"],
      preferredDifficulty: "EASY",
      shareProgressWithCaregivers: true,
      updatedAt: ts,
    })
  );

  // Consented caregiver can read preferences, CANNOT modify them; stranger denied
  await assertSucceeds(caregiverDb.collection("gamePreferences").doc(PATIENT_UID).get());
  await assertFails(
    caregiverDb.collection("gamePreferences").doc(PATIENT_UID).update({
      preferredDifficulty: "HARD",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(strangerDb.collection("gamePreferences").doc(PATIENT_UID).get());

  // Patient records a game session
  await assertSucceeds(
    patientDb.collection("gameSessions").doc("sess_01").set({
      sessionId: "sess_01",
      patientUid: PATIENT_UID,
      gameId: "memory_card_matching",
      gameName: "Memory Card Matching",
      difficulty: "EASY",
      score: 100,
      attempts: 5,
      completionStatus: "COMPLETED",
      durationSeconds: 48,
      playedAt: ts,
    })
  );

  // Consented caregiver CAN read & list patient's sessions while shareProgressWithCaregivers == true
  await assertSucceeds(caregiverDb.collection("gameSessions").doc("sess_01").get());
  await assertSucceeds(
    caregiverDb.collection("gameSessions").where("patientUid", "==", PATIENT_UID).get()
  );

  // Caregiver CANNOT fabricate, alter, or delete patient's game sessions
  await assertFails(
    caregiverDb.collection("gameSessions").doc("sess_fake").set({
      sessionId: "sess_fake",
      patientUid: PATIENT_UID,
      gameId: "word_puzzle",
      gameName: "Word Puzzle",
      difficulty: "HARD",
      score: 999,
      attempts: 1,
      completionStatus: "COMPLETED",
      durationSeconds: 10,
      playedAt: pastDate(2000),
    })
  );
  await assertFails(
    caregiverDb.collection("gameSessions").doc("sess_01").update({
      score: 999,
    })
  );
  await assertFails(caregiverDb.collection("gameSessions").doc("sess_01").delete());

  // Stranger CANNOT read or list patient's game sessions
  await assertFails(strangerDb.collection("gameSessions").doc("sess_01").get());
  await assertFails(
    strangerDb.collection("gameSessions").where("patientUid", "==", PATIENT_UID).get()
  );

  // Patient turns OFF shareProgressWithCaregivers -> Caregiver is IMMEDIATELY blocked from reading or listing sessions
  await assertSucceeds(
    patientDb.collection("gamePreferences").doc(PATIENT_UID).update({
      shareProgressWithCaregivers: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(caregiverDb.collection("gameSessions").doc("sess_01").get());
  await assertFails(
    caregiverDb.collection("gameSessions").where("patientUid", "==", PATIENT_UID).get()
  );

  // Patient can still read and delete own game session
  await assertSucceeds(patientDb.collection("gameSessions").doc("sess_01").get());
  await assertSucceeds(patientDb.collection("gameSessions").doc("sess_01").delete());
});

// 16. Stage 7 Emergency Contacts, Safe Places & Safety Preferences
test("Stage 7 EmergencyContacts, SafePlaces & SafetyPreferences: Patient owns CRUD; consented caregiver read-only; stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const nowMs = Date.now() - 2000;

  // Unauthenticated denied
  await assertFails(unauthDb.collection("emergencyContacts").doc("ec_1").get());
  await assertFails(unauthDb.collection("safePlaces").doc("sp_1").get());

  // Patient creates Emergency Contact & Safe Place & Safety Preferences
  await assertSucceeds(
    patientDb.collection("emergencyContacts").doc("ec_1").set({
      contactId: "ec_1",
      patientUid: PATIENT_UID,
      name: "Dr. Sarah Lin",
      relationship: "Family Doctor",
      phoneNumber: "+1 555 234 5678",
      email: "sarah@clinic.example.com",
      priority: 1,
      createdAt: nowMs,
      updatedAt: nowMs,
    })
  );
  await assertSucceeds(
    patientDb.collection("safePlaces").doc("sp_1").set({
      placeId: "sp_1",
      patientUid: PATIENT_UID,
      placeName: "Home",
      placeType: "HOME",
      address: "124 Oakwood Lane",
      latitude: 37.7749,
      longitude: -122.4194,
      notes: "Blue front door",
      createdAt: nowMs,
      updatedAt: nowMs,
    })
  );
  await assertSucceeds(
    patientDb.collection("safetyPreferences").doc(PATIENT_UID).set({
      patientUid: PATIENT_UID,
      sosNotifyCaregiverUids: [CAREGIVER_UID],
      shareLocationOnSos: true,
      saveVoiceHistory: false,
      allowAiAssistant: true,
      updatedAt: nowMs,
    })
  );

  // Consented caregiver can read/list Emergency Contacts & Safe Places, cannot edit or delete
  await assertSucceeds(caregiverDb.collection("emergencyContacts").doc("ec_1").get());
  await assertSucceeds(
    caregiverDb.collection("emergencyContacts").where("patientUid", "==", PATIENT_UID).get()
  );
  await assertFails(caregiverDb.collection("emergencyContacts").doc("ec_1").update({ priority: 2 }));
  await assertFails(caregiverDb.collection("emergencyContacts").doc("ec_1").delete());

  await assertSucceeds(caregiverDb.collection("safePlaces").doc("sp_1").get());
  await assertSucceeds(
    caregiverDb.collection("safePlaces").where("patientUid", "==", PATIENT_UID).get()
  );
  await assertFails(caregiverDb.collection("safePlaces").doc("sp_1").delete());

  await assertSucceeds(caregiverDb.collection("safetyPreferences").doc(PATIENT_UID).get());
  await assertFails(
    caregiverDb.collection("safetyPreferences").doc(PATIENT_UID).update({ shareLocationOnSos: false })
  );

  // Stranger denied everything
  await assertFails(strangerDb.collection("emergencyContacts").doc("ec_1").get());
  await assertFails(strangerDb.collection("safePlaces").doc("sp_1").get());
  await assertFails(strangerDb.collection("safetyPreferences").doc(PATIENT_UID).get());
});

// 17. Stage 7 SOS Events Lifecycle & Caregiver Acknowledgement
test("Stage 7 SosEvents: Patient triggers/cancels; consented caregiver reads/acknowledges/resolves; caregiver cannot fabricate or delete; stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const nowMs = Date.now() - 2000;

  // Caregiver CANNOT fabricate a fake SOS event for patient
  await assertFails(
    caregiverDb.collection("sosEvents").doc("sos_fake").set({
      sosId: "sos_fake",
      patientUid: PATIENT_UID,
      patientName: "Elena",
      status: "ACTIVE",
      latitude: null,
      longitude: null,
      locationAddress: "",
      activatedAt: nowMs,
      acknowledgedBy: "",
      acknowledgedByName: "",
      acknowledgedAt: null,
      resolvedBy: "",
      resolvedAt: null,
      notifiedCaregiverUids: [CAREGIVER_UID],
      notes: "",
      updatedAt: nowMs,
    })
  );

  // Patient creates legitimate SOS event
  await assertSucceeds(
    patientDb.collection("sosEvents").doc("sos_01").set({
      sosId: "sos_01",
      patientUid: PATIENT_UID,
      patientName: "Elena",
      status: "ACTIVE",
      latitude: 37.7749,
      longitude: -122.4194,
      locationAddress: "124 Oakwood Lane",
      activatedAt: nowMs,
      acknowledgedBy: "",
      acknowledgedByName: "",
      acknowledgedAt: null,
      resolvedBy: "",
      resolvedAt: null,
      notifiedCaregiverUids: [CAREGIVER_UID],
      notes: "Need assistance",
      updatedAt: nowMs,
    })
  );

  // Consented caregiver reads & lists SOS events
  await assertSucceeds(caregiverDb.collection("sosEvents").doc("sos_01").get());
  await assertSucceeds(
    caregiverDb.collection("sosEvents").where("patientUid", "==", PATIENT_UID).get()
  );

  // Stranger cannot read or acknowledge
  await assertFails(strangerDb.collection("sosEvents").doc("sos_01").get());
  await assertFails(
    strangerDb.collection("sosEvents").doc("sos_01").update({
      status: "ACKNOWLEDGED",
      acknowledgedBy: STRANGER_UID,
      acknowledgedByName: "Eve",
      acknowledgedAt: Date.now() - 1000,
      updatedAt: Date.now() - 1000,
    })
  );

  // Consented caregiver acknowledges SOS (must set acknowledgedBy == own UID)
  await assertFails(
    caregiverDb.collection("sosEvents").doc("sos_01").update({
      status: "ACKNOWLEDGED",
      acknowledgedBy: STRANGER_UID,
      acknowledgedByName: "Spoofed",
      acknowledgedAt: Date.now() - 1000,
      updatedAt: Date.now() - 1000,
    })
  );
  await assertSucceeds(
    caregiverDb.collection("sosEvents").doc("sos_01").update({
      status: "ACKNOWLEDGED",
      acknowledgedBy: CAREGIVER_UID,
      acknowledgedByName: "Maya",
      acknowledgedAt: Date.now() - 1000,
      updatedAt: Date.now() - 1000,
    })
  );

  // Consented caregiver resolves SOS, but CANNOT delete SOS record
  await assertSucceeds(
    caregiverDb.collection("sosEvents").doc("sos_01").update({
      status: "RESOLVED",
      resolvedBy: CAREGIVER_UID,
      resolvedAt: Date.now() - 500,
      updatedAt: Date.now() - 500,
    })
  );
  await assertFails(caregiverDb.collection("sosEvents").doc("sos_01").delete());
});

// 18. Stage 7 Patient-Caregiver Conversations & Messages (Unauthorized communication prevented)
test("Stage 7 Conversations & Messages: Consented participants chat and mark read; stranger denied; consent revocation blocks immediately", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const convId = `${PATIENT_UID}_${CAREGIVER_UID}`;
  const nowMs = Date.now() - 2000;

  // Unrelated stranger CANNOT create a conversation with patient
  await assertFails(
    strangerDb.collection("conversations").doc(`${PATIENT_UID}_${STRANGER_UID}`).set({
      conversationId: `${PATIENT_UID}_${STRANGER_UID}`,
      patientUid: PATIENT_UID,
      caregiverUid: STRANGER_UID,
      patientName: "Elena",
      caregiverName: "Eve",
      lastMessagePreview: "Hi",
      lastSenderUid: STRANGER_UID,
      createdAt: nowMs,
      updatedAt: nowMs,
    })
  );

  // Consented patient creates conversation and sends message to caregiver
  await assertSucceeds(
    patientDb.collection("conversations").doc(convId).set({
      conversationId: convId,
      patientUid: PATIENT_UID,
      caregiverUid: CAREGIVER_UID,
      patientName: "Elena",
      caregiverName: "Maya",
      lastMessagePreview: "Hi Maya, I am ready for our walk!",
      lastSenderUid: PATIENT_UID,
      createdAt: nowMs,
      updatedAt: nowMs,
    })
  );
  await assertSucceeds(
    patientDb.collection("messages").doc("msg_1").set({
      messageId: "msg_1",
      conversationId: convId,
      patientUid: PATIENT_UID,
      caregiverUid: CAREGIVER_UID,
      senderUid: PATIENT_UID,
      receiverUid: CAREGIVER_UID,
      messageText: "Hi Maya, I am ready for our walk!",
      sentAt: nowMs,
      readAt: null,
    })
  );

  // Caregiver reads messages and marks readAt (cannot alter messageText)
  await assertSucceeds(caregiverDb.collection("messages").doc("msg_1").get());
  await assertFails(
    caregiverDb.collection("messages").doc("msg_1").update({
      messageText: "Tampered text",
      readAt: Date.now() - 500,
    })
  );
  await assertSucceeds(
    caregiverDb.collection("messages").doc("msg_1").update({
      readAt: Date.now() - 500,
    })
  );

  // Stranger CANNOT read or send messages
  await assertFails(strangerDb.collection("messages").doc("msg_1").get());
  await assertFails(
    strangerDb.collection("messages").doc("msg_spoof").set({
      messageId: "msg_spoof",
      conversationId: convId,
      patientUid: PATIENT_UID,
      caregiverUid: CAREGIVER_UID,
      senderUid: STRANGER_UID,
      receiverUid: PATIENT_UID,
      messageText: "Unauthorized message",
      sentAt: Date.now() - 500,
      readAt: null,
    })
  );

  // Patient revokes caregiver consent -> caregiver immediately loses conversation & message access
  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      status: "REVOKED",
      patientConsent: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(caregiverDb.collection("conversations").doc(convId).get());
  await assertFails(caregiverDb.collection("messages").doc("msg_1").get());
});

// 19. Stage 8 User Settings & Extended Profile (Owner-only settings; immutable role)
test("Stage 8 UserSettings & Extended Profile: Owner manages settings and optional profile fields; role strictly immutable; caregiver and stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const ts = pastDate(3000);

  await assertSucceeds(
    patientDb.collection("users").doc(PATIENT_UID).set({
      uid: PATIENT_UID,
      fullName: "Elena Vance",
      email: "elena@example.com",
      role: "PATIENT",
      profileImageUrl: "https://example.com/elena.jpg",
      profileStoragePath: `profileImages/${PATIENT_UID}/avatar.jpg`,
      phoneNumber: "+1 555-0199",
      preferredName: "Nana Elena",
      dateOfBirth: "1948-05-12",
      personalNote: "Loves afternoon tea and gardening.",
      emailVerified: true,
      accountStatus: "ACTIVE",
      careSpaceId: CARE_SPACE_ID,
      careCode: CARE_CODE,
      emergencyContactName: "Maya",
      emergencyContactPhone: "555-0102",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    patientDb.collection("users").doc(PATIENT_UID).update({
      phoneNumber: "+1 555-0188",
      personalNote: "Updated note",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    patientDb.collection("users").doc(PATIENT_UID).update({
      role: "CAREGIVER",
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    patientDb.collection("userSettings").doc(PATIENT_UID).set({
      uid: PATIENT_UID,
      preferredLanguage: "kn",
      theme: "LIGHT",
      textSize: "EXTRA_LARGE",
      highContrast: true,
      reducedMotion: true,
      simplifiedInterface: true,
      voiceAssistantEnabled: true,
      spokenNotificationsEnabled: true,
      soundEnabled: true,
      use24HourTime: false,
      dateFormatPattern: "dd MMM yyyy",
      snoozeDurationMinutes: 10,
      medicineRemindersEnabled: true,
      routineRemindersEnabled: true,
      eventRemindersEnabled: true,
      caregiverMessagesEnabled: true,
      emergencyAlertsEnabled: true,
      memoryUpdatesEnabled: true,
      generalAnnouncementsEnabled: false,
      updatedAt: Date.now() - 1000,
    })
  );

  await assertFails(caregiverDb.collection("userSettings").doc(PATIENT_UID).get());
  await assertFails(strangerDb.collection("userSettings").doc(PATIENT_UID).get());
  await assertFails(
    caregiverDb.collection("userSettings").doc(PATIENT_UID).update({
      preferredLanguage: "en",
      updatedAt: Date.now() - 500,
    })
  );
});

// 20. Stage 8 Granular Caregiver Permissions & Global PrivacySettings Enforcement
test("Stage 8 Granular Caregiver Permissions & PrivacySettings: Toggling off specific permissions or privacySettings immediately blocks caregiver in Firestore rules; caregiver cannot self-grant permissions", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    patientDb.collection("memories").doc("mem_s8").set({
      memoryId: "mem_s8",
      patientUid: PATIENT_UID,
      title: "Beach Walk",
      description: "Sunset walk with family",
      imageUrls: [],
      storagePaths: [],
      memoryDate: ts,
      location: "Goa",
      category: "TRAVEL",
      createdBy: PATIENT_UID,
      createdByName: "Elena",
      updatedBy: PATIENT_UID,
      updatedByName: "Elena",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    patientDb.collection("diaryEntries").doc("diary_s8").set({
      entryId: "diary_s8",
      patientUid: PATIENT_UID,
      title: "Shared Reflection",
      content: "Felt peaceful today.",
      imageUrls: [],
      storagePaths: [],
      entryDate: ts,
      privacy: "SHARED_WITH_CAREGIVER",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    patientDb.collection("moodRecords").doc("mood_s8").set({
      moodId: "mood_s8",
      patientUid: PATIENT_UID,
      mood: "HAPPY",
      note: "Good morning",
      moodDate: ts,
      privacy: "SHARED_WITH_CAREGIVER",
      createdAt: ts,
    })
  );

  await assertSucceeds(caregiverDb.collection("memories").doc("mem_s8").get());
  await assertSucceeds(caregiverDb.collection("diaryEntries").doc("diary_s8").get());
  await assertSucceeds(caregiverDb.collection("moodRecords").doc("mood_s8").get());

  await assertSucceeds(
    patientDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canViewMemories: false,
      canAddMemories: false,
      canViewSharedDiary: false,
      canViewMoodRecords: true,
      updatedAt: pastDate(2000),
    })
  );

  await assertFails(caregiverDb.collection("memories").doc("mem_s8").get());
  await assertFails(caregiverDb.collection("diaryEntries").doc("diary_s8").get());
  await assertSucceeds(caregiverDb.collection("moodRecords").doc("mood_s8").get());

  await assertFails(
    caregiverDb.collection("caregiverConnections").doc(CONNECTION_ID).update({
      canViewMemories: true,
      canViewSharedDiary: true,
      updatedAt: pastDate(1500),
    })
  );

  await assertSucceeds(
    patientDb.collection("privacySettings").doc(PATIENT_UID).set({
      patientUid: PATIENT_UID,
      diarySharing: false,
      moodSharing: false,
      gameProgressSharing: false,
      locationSharing: false,
      defaultDiaryPrivacy: "PRIVATE",
      updatedAt: Date.now() - 1000,
    })
  );
  await assertFails(caregiverDb.collection("moodRecords").doc("mood_s8").get());

  await assertFails(
    caregiverDb.collection("privacySettings").doc(PATIENT_UID).update({
      moodSharing: true,
      updatedAt: Date.now() - 500,
    })
  );
});

// 21. Stage 8 Data Export & Deletion Requests (Strictly owner-only audit isolation)
test("Stage 8 DataExportRequests & DataDeletionRequests: Strictly owner-only create/read/update; caregiver and stranger denied", async () => {
  await seedCareSpaceAndConsent({ accepted: true });
  const patientDb = testEnv.authenticatedContext(PATIENT_UID, { email: "elena@example.com" }).firestore();
  const caregiverDb = testEnv.authenticatedContext(CAREGIVER_UID, { email: "maya@example.com" }).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID, { email: "eve@example.com" }).firestore();
  const nowMs = Date.now() - 2000;

  await assertSucceeds(
    patientDb.collection("dataExportRequests").doc("exp_1").set({
      requestId: "exp_1",
      uid: PATIENT_UID,
      status: "COMPLETED",
      exportFormat: "JSON",
      recordSummary: "12 records exported",
      requestedAt: nowMs,
      completedAt: nowMs + 500,
    })
  );
  await assertSucceeds(
    patientDb.collection("dataDeletionRequests").doc("del_1").set({
      requestId: "del_1",
      uid: PATIENT_UID,
      requestType: "SELECTED_DIARY",
      status: "COMPLETED",
      summary: "Deleted 2 selected diary entries",
      itemsDeletedCount: 2,
      reauthenticated: true,
      requestedAt: nowMs,
      completedAt: nowMs + 500,
    })
  );

  await assertSucceeds(patientDb.collection("dataExportRequests").doc("exp_1").get());
  await assertSucceeds(patientDb.collection("dataDeletionRequests").doc("del_1").get());

  await assertFails(caregiverDb.collection("dataExportRequests").doc("exp_1").get());
  await assertFails(caregiverDb.collection("dataDeletionRequests").doc("del_1").get());
  await assertFails(strangerDb.collection("dataExportRequests").doc("exp_1").get());
  await assertFails(strangerDb.collection("dataDeletionRequests").doc("del_1").get());
  await assertFails(
    caregiverDb.collection("dataDeletionRequests").doc("del_spoof").set({
      requestId: "del_spoof",
      uid: PATIENT_UID,
      requestType: "FULL_ACCOUNT",
      status: "REQUESTED",
      summary: "Spoofed",
      itemsDeletedCount: 0,
      reauthenticated: false,
      requestedAt: nowMs,
    })
  );
});




