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

function buildDraftPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    workspaceId: "ws_g04",
    grade: "G04",
    bookKey: "ARAB",
    unitKey: "unit_01",
    lessonKey: "lesson_01",
    task: "explanation",
    title: "الدرس الأول",
    provider: "Gemini",
    model: "gemini-2.5-flash",
    content: "شرح الدرس الأول بالتفصيل.",
    status: "DRAFT",
    version: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function buildProgressPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    workspaceId: "ws_g04",
    bookKey: "ARAB",
    unitKey: "unit_01",
    lessonKey: "lesson_01",
    lessonTitle: "الدرس الأول",
    completed: true,
    xpEarned: 45,
    scorePercent: 90,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write drafts or progress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/drafts`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/drafts`).doc("draft_1").set(buildDraftPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/progress`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/progress`).doc("prog_1").set(buildProgressPayload(ALICE_UID))
  );
});

test("AI model catalogue is readable by signed-in users and writable only by provisioned admins", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("ai_model_catalog").get());

  const studentDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(studentDb.collection("ai_model_catalog").get());
  const modelPayload = {
    modelId: "gemini-managed-flash",
    displayName: "Gemini Managed Flash",
    provider: "gemini",
    lifecycleStatus: "AVAILABLE",
    isDefault: false,
    isEnabled: true,
    supportsGenerateContent: true,
    source: "SYSTEM_ADMIN",
    updatedAt: new Date(Date.now() - 1000),
  };
  await assertFails(studentDb.collection("ai_model_catalog").doc(modelPayload.modelId).set(modelPayload));

  // An application admin/teacher is not automatically a system administrator.
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      role: "admin",
      createdAt: new Date(Date.now() - 3000),
      updatedAt: new Date(Date.now() - 2000),
    });
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      role: "admin",
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 1000),
    });
    await context.firestore().collection("system_admins").doc(BOB_UID).set({
      enabled: true,
      permissions: ["manage_ai_models"],
    });
  });
  await assertFails(studentDb.collection("ai_model_catalog").doc(modelPayload.modelId).set(modelPayload));
  const adminDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(adminDb.collection("system_admins").doc(BOB_UID).update({ enabled: false }));
  await assertSucceeds(adminDb.collection("ai_model_catalog").doc(modelPayload.modelId).set(modelPayload));
  await assertSucceeds(studentDb.collection("ai_model_catalog").doc(modelPayload.modelId).get());
  await assertFails(studentDb.collection("ai_model_catalog").doc(modelPayload.modelId).update({ displayName: "Student changed this" }));

  const defaultPayload = { ...modelPayload, modelId: "gemini-default", isDefault: true };
  await assertSucceeds(adminDb.collection("ai_model_catalog").doc(defaultPayload.modelId).set(defaultPayload));
  await assertFails(adminDb.collection("ai_model_catalog").doc(defaultPayload.modelId).delete());
  await assertSucceeds(adminDb.collection("ai_model_catalog").doc(modelPayload.modelId).delete());
});

test("Authenticated owner: valid Kotlin draft CRUD, partial update, and @DocumentId exclusion", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const draftsRef = aliceDb.collection(`users/${ALICE_UID}/drafts`);

  await assertSucceeds(draftsRef.doc("draft_1").set(buildDraftPayload(ALICE_UID)));
  await assertSucceeds(draftsRef.get());
  await assertSucceeds(draftsRef.doc("draft_1").get());

  // Partial status update (approve)
  await assertSucceeds(
    draftsRef.doc("draft_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Content edit update
  await assertSucceeds(
    draftsRef.doc("draft_1").update({
      title: "الدرس الأول - محدث",
      content: "محتوى محدث",
      status: "DRAFT",
      version: 2,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    draftsRef.doc("draft_with_id").set(buildDraftPayload(ALICE_UID, { id: "draft_with_id" }))
  );

  // Reject ghost field
  await assertFails(
    draftsRef.doc("draft_ghost").set(buildDraftPayload(ALICE_UID, { isVerified: true }))
  );

  // Reject immutable createdAt mutation
  await assertFails(
    draftsRef.doc("draft_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Owner delete
  await assertSucceeds(draftsRef.doc("draft_1").delete());
});

test("Draft provenance: optional legacy fields, validated create, and provenance update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const draftsRef = aliceDb.collection(`users/${ALICE_UID}/drafts`);

  // Legacy documents remain valid because provenance fields are optional.
  await assertSucceeds(draftsRef.doc("draft_legacy").set(buildDraftPayload(ALICE_UID)));

  const provenance = {
    templateId: "lesson-explanation-v1",
    templateVersion: 3,
    responseSchemaHash: "a".repeat(64),
    requestFingerprint: "b".repeat(64),
    contentHash: "c".repeat(64),
    sourcePdfHash: "d".repeat(64),
  };
  await assertSucceeds(
    draftsRef.doc("draft_provenance").set(buildDraftPayload(ALICE_UID, provenance))
  );

  // Match FirestoreSyncRepository.upsertDraft: content and all provenance values
  // can be refreshed together without changing ownership or createdAt.
  await assertSucceeds(
    draftsRef.doc("draft_provenance").update({
      title: "نسخة محدثة",
      content: "محتوى جديد",
      version: 2,
      templateId: "lesson-explanation-v2",
      templateVersion: 4,
      responseSchemaHash: "e".repeat(64),
      requestFingerprint: "f".repeat(64),
      contentHash: "1".repeat(64),
      sourcePdfHash: "2".repeat(64),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    draftsRef.doc("draft_invalid_hash").set(
      buildDraftPayload(ALICE_UID, { ...provenance, contentHash: "not-a-sha256" })
    )
  );
  await assertFails(
    draftsRef.doc("draft_invalid_template_version").set(
      buildDraftPayload(ALICE_UID, { ...provenance, templateVersion: 0 })
    )
  );
});

test("Authenticated owner: valid LessonProgress CRUD with optional notes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const progressRef = aliceDb.collection(`users/${ALICE_UID}/progress`);

  await assertSucceeds(progressRef.doc("prog_1").set(buildProgressPayload(ALICE_UID)));

  // Update with optional notes
  await assertSucceeds(
    progressRef.doc("prog_1").update({
      completed: true,
      xpEarned: 60,
      scorePercent: 100,
      notes: "ملاحظة الطالب",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject explicit null optional field
  await assertFails(
    progressRef.doc("prog_null").set(buildProgressPayload(ALICE_UID, { notes: null }))
  );

  // Reject score > 100
  await assertFails(
    progressRef.doc("prog_bad_score").set(buildProgressPayload(ALICE_UID, { scorePercent: 150 }))
  );

  await assertSucceeds(progressRef.get());
});

test("Temporal integrity: reject future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const future = new Date(Date.now() + 60000);

  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/drafts`)
      .doc("draft_future")
      .set(buildDraftPayload(ALICE_UID, { createdAt: future, updatedAt: future }))
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/progress`)
      .doc("prog_future")
      .set(buildProgressPayload(ALICE_UID, { createdAt: future, updatedAt: future }))
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection(`users/${BOB_UID}/drafts`).doc("bob_draft").set(buildDraftPayload(BOB_UID));
    await adminDb.collection(`users/${BOB_UID}/progress`).doc("bob_prog").set(buildProgressPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(aliceDb.collection(`users/${BOB_UID}/drafts`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/drafts`).doc("bob_draft").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/drafts`).doc("hijack").set(buildDraftPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb
      .collection(`users/${BOB_UID}/drafts`)
      .doc("bob_draft")
      .update({ status: "APPROVED", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/drafts`).doc("bob_draft").delete());

  await assertFails(aliceDb.collection(`users/${BOB_UID}/progress`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/progress`).doc("bob_prog").get());
  await assertFails(
    aliceDb
      .collection(`users/${BOB_UID}/progress`)
      .doc("bob_prog")
      .update({ completed: false, xpEarned: 0, scorePercent: 0, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

function buildUserPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    role: "student",
    displayName: "أحمد",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Users collection: role lookup, default student creation, and privilege escalation prevention", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildUserPayload(ALICE_UID)));

  // Seed Bob as pre-provisioned admin (e.g. from server/console)
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .set(buildUserPayload(BOB_UID, { role: "admin", displayName: "المدير" }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Admin can read own role document; cannot list collection
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Student cannot self-create with role: 'admin' or enrolledGradeKey or ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(buildUserPayload(ALICE_UID, { role: "admin" }))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(buildUserPayload(ALICE_UID, { enrolledGradeKey: "G04" }))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(buildUserPayload(ALICE_UID, { isVerified: true }))
  );

  // Valid initial default student creation succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildUserPayload(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Student can update displayName only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "أحمد محمد",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Student cannot escalate role to admin or mutate createdAt or delete profile
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      enrolledGradeKey: "G07",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 300),
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());

  // Cross-user read/write blocked
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).set(buildUserPayload(ALICE_UID)));
});

test("Remediation draft supports targetLearnerId and PUBLISHED status with length validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const draftsRef = aliceDb.collection(`users/${ALICE_UID}/drafts`);

  await assertSucceeds(
    draftsRef.doc("rem_alice_1").set(
      buildDraftPayload(ALICE_UID, {
        task: "remediation",
        targetLearnerId: "learner-alice-01",
        status: "PUBLISHED",
      })
    )
  );

  await assertFails(
    draftsRef.doc("rem_too_long").set(
      buildDraftPayload(ALICE_UID, {
        task: "remediation",
        targetLearnerId: "x".repeat(97),
      })
    )
  );
});

test("Full FirestoreSyncRepository parity: drafts accept promptUsed, responseSchemaJson, and sourceIndexSha256", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const draftsRef = aliceDb.collection(`users/${ALICE_UID}/drafts`);

  await assertSucceeds(
    draftsRef.doc("draft_full_sync").set(
      buildDraftPayload(ALICE_UID, {
        templateId: "lesson-explanation-v2",
        templateVersion: 2,
        responseSchemaHash: "a".repeat(64),
        requestFingerprint: "b".repeat(64),
        contentHash: "c".repeat(64),
        sourcePdfHash: "d".repeat(64),
        promptUsed: "قالب الشرح بدون بيانات شخصية",
        responseSchemaJson: '{"type":"OBJECT","properties":{"summary":{"type":"STRING"}}}',
        sourceIndexSha256: "e".repeat(64),
        targetLearnerId: "",
      })
    )
  );

  await assertSucceeds(
    draftsRef.doc("draft_full_sync").update({
      title: "الدرس الأول - محدث",
      content: "محتوى محدث بالكامل",
      templateId: "lesson-explanation-v3",
      templateVersion: 3,
      responseSchemaHash: "1".repeat(64),
      requestFingerprint: "2".repeat(64),
      contentHash: "3".repeat(64),
      sourcePdfHash: "4".repeat(64),
      promptUsed: "قالب محدث",
      responseSchemaJson: '{"type":"OBJECT"}',
      sourceIndexSha256: "5".repeat(64),
      targetLearnerId: "",
      status: "APPROVED",
      version: 2,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    draftsRef.doc("draft_bad_index_hash").set(
      buildDraftPayload(ALICE_UID, { sourceIndexSha256: "invalid-sha" })
    )
  );

  await assertFails(
    draftsRef.doc("draft_prompt_too_big").set(
      buildDraftPayload(ALICE_UID, { promptUsed: "x".repeat(100001) })
    )
  );
});

test("Full FirestoreSyncRepository parity: progress accepts learnerId on create and update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const progressRef = aliceDb.collection(`users/${ALICE_UID}/progress`);

  await assertSucceeds(
    progressRef.doc("prog_with_learner").set(
      buildProgressPayload(ALICE_UID, { learnerId: "learner_child_01" })
    )
  );

  await assertSucceeds(
    progressRef.doc("prog_with_learner").update({
      learnerId: "learner_child_01",
      completed: true,
      xpEarned: 80,
      scorePercent: 95,
      notes: "تقدم ممتاز",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    progressRef.doc("prog_bad_learner").set(
      buildProgressPayload(ALICE_UID, { learnerId: "" })
    )
  );

  await assertFails(
    progressRef.doc("prog_long_learner").set(
      buildProgressPayload(ALICE_UID, { learnerId: "l".repeat(97) })
    )
  );
});

test("Parent role: server-provisioned parent can update displayName but cannot mutate role or linkedStudentIds", async () => {
  const parentUid = "parent_789";
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(parentUid).set(
      buildUserPayload(parentUid, {
        role: "parent",
        displayName: "ولي أمر",
        linkedStudentIds: ["student_1", "student_2"],
      })
    );
  });

  const parentDb = testEnv.authenticatedContext(parentUid).firestore();
  await assertSucceeds(parentDb.collection("users").doc(parentUid).get());
  await assertSucceeds(
    parentDb.collection("users").doc(parentUid).update({
      displayName: "ولي أمر محدث",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    parentDb.collection("users").doc(parentUid).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    parentDb.collection("users").doc(parentUid).update({
      linkedStudentIds: ["student_1", "student_999"],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Clients cannot self-create as parent or attach linkedStudentIds
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      buildUserPayload(ALICE_UID, { role: "parent" })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(
      buildUserPayload(ALICE_UID, { linkedStudentIds: ["student_1"] })
    )
  );
});

function buildLessonTextPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    workspaceId: "ws_g04",
    gradeKey: "G04",
    bookKey: "ARAB",
    unitKey: "unit_01",
    lessonKey: "lesson_01",
    lessonTitle: "الدرس الأول",
    extractionMethod: "AI_PROMPT",
    extractionStatus: "COMPLETE",
    sourceType: "WORKSPACE_IMAGES",
    sourcePages: "1-3",
    sourcePdfHash: "a".repeat(64),
    sourceIndexSha256: "b".repeat(64),
    contentHash: "c".repeat(64),
    missingPagesJson: "[]",
    warningsJson: "[]",
    chunkCount: 1,
    version: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function buildLessonTextChunkPayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    chunkIndex: 0,
    heading: "المقدمة",
    content: "محتوى نصي منظم للدرس.",
    contentHash: "d".repeat(64),
    updatedAt: now,
    ...overrides,
  };
}

test("Lesson texts and chunks: owner CRUD, schema validation, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const docId = "ws_g04__ARAB__unit_01__lesson_01";
  const aliceDocRef = aliceDb.collection(`users/${ALICE_UID}/lesson_texts`).doc(docId);
  const aliceChunkRef = aliceDocRef.collection("chunks").doc("0");

  // Unauthenticated denied
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/lesson_texts`).get());
  await assertFails(aliceDocRef.set(buildLessonTextPayload(ALICE_UID, { extractionStatus: "INVALID" })));
  await assertFails(aliceDocRef.set(buildLessonTextPayload(ALICE_UID, { chunkCount: -1 })));
  await assertFails(aliceDocRef.set(buildLessonTextPayload(ALICE_UID, { contentHash: "bad" })));
  await assertFails(aliceDocRef.set(buildLessonTextPayload(ALICE_UID, { ghostField: true })));

  // Owner create, read, update, and chunk operations succeed
  await assertSucceeds(aliceDocRef.set(buildLessonTextPayload(ALICE_UID)));
  await assertSucceeds(aliceDocRef.get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/lesson_texts`).get());
  await assertSucceeds(aliceChunkRef.set(buildLessonTextChunkPayload()));
  await assertSucceeds(aliceDocRef.collection("chunks").get());

  // Invalid chunk ID and empty/oversized chunk rejected
  await assertFails(aliceDocRef.collection("chunks").doc("chunk_zero").set(buildLessonTextChunkPayload()));
  await assertFails(aliceDocRef.collection("chunks").doc("1").set(buildLessonTextChunkPayload({ chunkIndex: 1, content: "" })));
  await assertFails(
    aliceDocRef.collection("chunks").doc("1").set(
      buildLessonTextChunkPayload({ chunkIndex: 1, content: "x".repeat(60001) })
    )
  );

  // Immutable identity fields cannot be changed on update
  await assertFails(
    aliceDocRef.update({
      lessonKey: "lesson_02",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDocRef.update({
      extractionStatus: "PARTIAL",
      missingPagesJson: '["3"]',
      version: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lesson_texts`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lesson_texts`).doc(docId).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lesson_texts`).doc(docId).collection("chunks").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/lesson_texts`).doc(docId).delete());

  // Owner delete succeeds
  await assertSucceeds(aliceChunkRef.delete());
  await assertSucceeds(aliceDocRef.delete());
});

test("Linked parent can read student drafts and progress read-only; unlinked parent denied", async () => {
  const linkedParentUid = "parent_linked_1";
  const unlinkedParentUid = "parent_unlinked_2";

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(linkedParentUid).set(
      buildUserPayload(linkedParentUid, {
        role: "parent",
        displayName: "ولي أمر مرتبط",
        linkedStudentIds: [ALICE_UID],
      })
    );
    await adminDb.collection("users").doc(unlinkedParentUid).set(
      buildUserPayload(unlinkedParentUid, {
        role: "parent",
        displayName: "ولي أمر غير مرتبط",
        linkedStudentIds: [BOB_UID],
      })
    );
    await adminDb.collection(`users/${ALICE_UID}/drafts`).doc("d1").set(buildDraftPayload(ALICE_UID));
    await adminDb.collection(`users/${ALICE_UID}/progress`).doc("p1").set(buildProgressPayload(ALICE_UID));
    await adminDb.collection(`users/${ALICE_UID}/lesson_texts`).doc("lt1").set(buildLessonTextPayload(ALICE_UID));
  });

  const linkedParentDb = testEnv.authenticatedContext(linkedParentUid).firestore();
  const unlinkedParentDb = testEnv.authenticatedContext(unlinkedParentUid).firestore();

  // Linked parent can read drafts and progress
  await assertSucceeds(linkedParentDb.collection(`users/${ALICE_UID}/drafts`).get());
  await assertSucceeds(linkedParentDb.collection(`users/${ALICE_UID}/drafts`).doc("d1").get());
  await assertSucceeds(linkedParentDb.collection(`users/${ALICE_UID}/progress`).get());
  await assertSucceeds(linkedParentDb.collection(`users/${ALICE_UID}/progress`).doc("p1").get());

  // Linked parent CANNOT write student data or access private lesson_texts
  await assertFails(
    linkedParentDb.collection(`users/${ALICE_UID}/drafts`).doc("d1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    linkedParentDb.collection(`users/${ALICE_UID}/progress`).doc("p1").update({
      scorePercent: 100,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(linkedParentDb.collection(`users/${ALICE_UID}/lesson_texts`).get());

  // Unlinked parent denied
  await assertFails(unlinkedParentDb.collection(`users/${ALICE_UID}/drafts`).get());
  await assertFails(unlinkedParentDb.collection(`users/${ALICE_UID}/progress`).get());
});
