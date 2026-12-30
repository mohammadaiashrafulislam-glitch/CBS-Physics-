const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEACHER_UID = "teacher_uid_001";
const OTHER_TEACHER_UID = "teacher_uid_002";
const STUDENT_UID = "student_uid_999";
const VALID_HASH = "a".repeat(64);
const INVALID_HASH = "not_a_sha256_hash";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validStudentPortalPayload(ownerUid, createdAt) {
  return {
    ownerUid,
    studentLocalId: 1,
    studentName: "Rafiq Hasan",
    displayId: "CBS-0001",
    className: "HSC 1st Year",
    section: "Batch A",
    rollNumber: "28",
    gender: "ছাত্র",
    guardianName: "Hasan Ali",
    guardianPhone: "01712345678",
    address: "Dhaka",
    dateOfBirth: "2008-01-01",
    bloodGroup: "O+",
    monthlyFee: 1000,
    admissionDate: "2026-01-01",
    notes: "",
    attendanceList: [{ localId: 1, studentId: 1, date: "2026-12-27", status: "PRESENT", note: "" }],
    resultsList: [{ localId: 1, studentId: 1, examName: "Model Test 1", subject: "Physics", obtainedMarks: 88, fullMarks: 100, examDate: "2026-12-20", remarks: "" }],
    paymentsList: [{ localId: 1, studentId: 1, year: 2026, month: 12, amountPaid: 1000, paymentDate: "2026-12-05", paymentMethod: "নগদ", receiptNo: "R-1", notes: "" }],
    examSchedulesList: [],
    classRoutinesList: [],
    createdAt,
    updatedAt: createdAt,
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
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("workspaces").doc(TEACHER_UID).get());
  await assertFails(unauthDb.collection("studentPortals").doc(VALID_HASH).get());
  await assertFails(
    unauthDb.collection("studentPortals").doc(VALID_HASH).set(validStudentPortalPayload(TEACHER_UID, now))
  );
});

test("Teacher workspace and backup chunks allow owner only and reject cross-user access", async () => {
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_TEACHER_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    teacherDb.collection("workspaces").doc(TEACHER_UID).set({
      ownerUid: TEACHER_UID,
      ownerEmail: "teacher@example.com",
      appName: "CBS Physics",
      studentCount: 25,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    teacherDb.collection("workspaces").doc(TEACHER_UID).update({
      studentCount: 26,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    teacherDb.collection("workspaces").doc(TEACHER_UID).collection("backup").doc("students").set({
      ownerUid: TEACHER_UID,
      chunkType: "students",
      items: [{ studentLocalId: 1, fullName: "Rafiq Hasan" }],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read & write denied
  await assertFails(otherDb.collection("workspaces").doc(TEACHER_UID).get());
  await assertFails(otherDb.collection("workspaces").doc(TEACHER_UID).collection("backup").get());
  await assertFails(otherDb.collection("workspaces").doc(TEACHER_UID).update({ studentCount: 0 }));

  // Immutable createdAt mutation denied
  await assertFails(
    teacherDb.collection("workspaces").doc(TEACHER_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp denied
  await assertFails(
    teacherDb.collection("workspaces").doc(OTHER_TEACHER_UID).set({
      ownerUid: OTHER_TEACHER_UID,
      appName: "CBS Physics",
      studentCount: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Hashed student portals support exact GET by signed-in users, block LIST scraping, and enforce teacher ownership on writes", async () => {
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_TEACHER_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Teacher creates portal entry
  await assertSucceeds(
    teacherDb.collection("studentPortals").doc(VALID_HASH).set(validStudentPortalPayload(TEACHER_UID, created))
  );

  // Invalid doc ID rejected
  await assertFails(
    teacherDb.collection("studentPortals").doc(INVALID_HASH).set(validStudentPortalPayload(TEACHER_UID, created))
  );

  // Shadow field injection rejected
  await assertFails(
    teacherDb.collection("studentPortals").doc("b".repeat(64)).set({
      ...validStudentPortalPayload(TEACHER_UID, created),
      isAdmin: true,
    })
  );

  // Student can GET exact known hash
  await assertSucceeds(studentDb.collection("studentPortals").doc(VALID_HASH).get());

  // Student CANNOT list/scrape all student portals
  await assertFails(studentDb.collection("studentPortals").get());

  // Student and other teacher CANNOT overwrite or delete teacher's portal doc
  await assertFails(
    studentDb.collection("studentPortals").doc(VALID_HASH).update({
      monthlyFee: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(otherDb.collection("studentPortals").doc(VALID_HASH).delete());

  // Owning teacher can update mutable fields while preserving createdAt
  await assertSucceeds(
    teacherDb.collection("studentPortals").doc(VALID_HASH).update({
      monthlyFee: 1200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owning teacher can delete
  await assertSucceeds(teacherDb.collection("studentPortals").doc(VALID_HASH).delete());
});

test("Feedback inbox allows signed-in students/guardians to create validated 'new' items while strictly isolating read/update/delete to owning teacher", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const created = new Date(Date.now() - 4000);
  const feedbackRef = (db) =>
    db.collection("workspaces").doc(TEACHER_UID).collection("feedback").doc("fb_001");

  const validFeedback = {
    ownerUid: TEACHER_UID,
    studentLocalId: 1,
    studentDisplayId: "CBS-0001",
    studentName: "Rafiq Hasan",
    className: "HSC 1st Year",
    rollNumber: "28",
    senderName: "Hasan Ali",
    senderPhone: "01712345678",
    senderType: "guardian",
    category: "পরামর্শ",
    message: "ক্লাসের সময়টা ১৫ মিনিট পরে করলে ভালো হয়।",
    rating: 5,
    status: "new",
    teacherReply: "",
    createdAt: created,
    updatedAt: created,
  };

  // Unauthenticated cannot create or read
  await assertFails(feedbackRef(unauthDb).set(validFeedback));
  await assertFails(feedbackRef(unauthDb).get());

  // Invalid status on create denied
  await assertFails(
    studentDb.collection("workspaces").doc(TEACHER_UID).collection("feedback").doc("fb_bad_status").set({
      ...validFeedback,
      status: "replied",
    })
  );

  // Invalid rating (>5) denied
  await assertFails(
    studentDb.collection("workspaces").doc(TEACHER_UID).collection("feedback").doc("fb_bad_rating").set({
      ...validFeedback,
      rating: 6,
    })
  );

  // Shadow field injection denied
  await assertFails(
    studentDb.collection("workspaces").doc(TEACHER_UID).collection("feedback").doc("fb_shadow").set({
      ...validFeedback,
      isAdmin: true,
    })
  );

  // Future timestamp denied
  await assertFails(
    studentDb.collection("workspaces").doc(TEACHER_UID).collection("feedback").doc("fb_future").set({
      ...validFeedback,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Signed-in student/guardian CAN submit valid 'new' feedback
  await assertSucceeds(feedbackRef(studentDb).set(validFeedback));

  // Student and other teacher CANNOT read, list, update, or delete feedback
  await assertFails(feedbackRef(studentDb).get());
  await assertFails(studentDb.collection("workspaces").doc(TEACHER_UID).collection("feedback").get());
  await assertFails(
    feedbackRef(studentDb).update({ status: "read", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(feedbackRef(studentDb).delete());
  await assertFails(feedbackRef(otherDb).get());
  await assertFails(otherDb.collection("workspaces").doc(TEACHER_UID).collection("feedback").get());

  // Owning teacher CAN get, list, update status/reply, and delete
  await assertSucceeds(feedbackRef(teacherDb).get());
  await assertSucceeds(teacherDb.collection("workspaces").doc(TEACHER_UID).collection("feedback").get());

  // Owning teacher CANNOT mutate original message
  await assertFails(
    feedbackRef(teacherDb).update({
      message: "tampered",
      status: "read",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    feedbackRef(teacherDb).update({
      status: "replied",
      teacherReply: "ধন্যবাদ! বিষয়টি বিবেচনা করবো।",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(feedbackRef(teacherDb).delete());
});

test("Online admission applications enforce student isolation, PENDING-only create, and authorized-teacher review", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, {
    email: "aiashrafulislama@gmail.com",
    email_verified: true,
  }).firestore();
  const otherTeacherDb = testEnv.authenticatedContext(OTHER_TEACHER_UID, {
    email: "other@example.com",
    email_verified: true,
  }).firestore();
  const studentADb = testEnv.authenticatedContext("student_a_uid", {
    email: "studenta@example.com",
    email_verified: true,
  }).firestore();
  const studentBDb = testEnv.authenticatedContext("student_b_uid", {
    email: "studentb@example.com",
    email_verified: true,
  }).firestore();

  const created = new Date(Date.now() - 4000);
  const validApp = {
    applicationCode: "ADM-2612-1001",
    applicantUid: "student_a_uid",
    fullName: "Ariful Islam",
    className: "HSC 1st Year",
    section: "ক",
    gender: "ছাত্র",
    guardianName: "Rafiqul Islam",
    guardianPhone: "01712345678",
    address: "Mirpur, Dhaka",
    dateOfBirth: "2009-05-10",
    bloodGroup: "B+",
    previousSchool: "Ideal School",
    notes: "Physics batch needed",
    status: "PENDING",
    assignedRoll: "",
    monthlyFee: 0,
    teacherNote: "",
    createdAt: created,
    updatedAt: created,
  };

  // Unauthenticated denied
  await assertFails(
    unauthDb.collection("admissionApplications").doc("ADM-2612-1001").set(validApp)
  );
  await assertFails(
    unauthDb.collection("admissionApplications").doc("ADM-2612-1001").get()
  );

  // Cannot create with APPROVED status
  await assertFails(
    studentADb.collection("admissionApplications").doc("ADM-2612-1002").set({
      ...validApp,
      applicationCode: "ADM-2612-1002",
      status: "APPROVED",
    })
  );

  // Cannot spoof applicantUid
  await assertFails(
    studentADb.collection("admissionApplications").doc("ADM-2612-1003").set({
      ...validApp,
      applicationCode: "ADM-2612-1003",
      applicantUid: "student_b_uid",
    })
  );

  // Cannot inject shadow field
  await assertFails(
    studentADb.collection("admissionApplications").doc("ADM-2612-1004").set({
      ...validApp,
      applicationCode: "ADM-2612-1004",
      isAdmin: true,
    })
  );

  // Student A can submit valid PENDING application
  await assertSucceeds(
    studentADb.collection("admissionApplications").doc("ADM-2612-1001").set(validApp)
  );

  // Student A can read & list their own application
  await assertSucceeds(
    studentADb.collection("admissionApplications").doc("ADM-2612-1001").get()
  );
  await assertSucceeds(
    studentADb.collection("admissionApplications").where("applicantUid", "==", "student_a_uid").get()
  );

  // Student B cannot read Student A's application or list all
  await assertFails(
    studentBDb.collection("admissionApplications").doc("ADM-2612-1001").get()
  );
  await assertFails(
    studentBDb.collection("admissionApplications").get()
  );

  // Student A cannot self-approve or delete
  await assertFails(
    studentADb.collection("admissionApplications").doc("ADM-2612-1001").update({
      status: "APPROVED",
      assignedRoll: "01",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    studentADb.collection("admissionApplications").doc("ADM-2612-1001").delete()
  );

  // Other teacher cannot read/list/update/delete
  await assertFails(
    otherTeacherDb.collection("admissionApplications").doc("ADM-2612-1001").get()
  );
  await assertFails(
    otherTeacherDb.collection("admissionApplications").get()
  );

  // Authorized teacher CAN list, read, approve (preserving immutable fields), and delete
  await assertSucceeds(teacherDb.collection("admissionApplications").get());
  await assertSucceeds(
    teacherDb.collection("admissionApplications").doc("ADM-2612-1001").get()
  );
  await assertFails(
    teacherDb.collection("admissionApplications").doc("ADM-2612-1001").update({
      fullName: "Tampered Name",
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("admissionApplications").doc("ADM-2612-1001").update({
      status: "APPROVED",
      assignedRoll: "12",
      monthlyFee: 800,
      teacherNote: "স্বাগতম CBS Physics-এ!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    teacherDb.collection("admissionApplications").doc("ADM-2612-1001").delete()
  );
});


