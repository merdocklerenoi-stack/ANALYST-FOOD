const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";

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

function pastDate() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("meals").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("food_database").where("ownerId", "==", "system").get());
  await assertFails(unauthDb.collection("recipes").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("weight_history").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("daily_statistics").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("notifications_preferences").doc(ALICE_UID).get());
});

test("Users collection: owner create, partial update, no planTier escalation, no cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Awa Koné",
      firstName: "Awa",
      lastName: "Koné",
      email: "awa@example.com",
      planTier: "free",
      aiScansUsedToday: 0,
      aiScansDateKey: "2026-12-17",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject creating with premium plan directly
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      firstName: "Bob",
      lastName: "Diallo",
      email: "bob@example.com",
      planTier: "premium",
      aiScansUsedToday: 0,
      aiScansDateKey: "2026-12-17",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aiScansUsedToday: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update to planTier fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "premium",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("User profiles and notification preferences enforce owner isolation and schema bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("user_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      gender: "FEMALE",
      age: 28,
      currentWeightKg: 68.5,
      heightCm: 168,
      targetWeightKg: 62.0,
      activityLevel: "MODERATE",
      goal: "LOSE_WEIGHT",
      dailyCalorieTarget: 1750,
      proteinTargetG: 120,
      carbsTargetG: 185,
      fatTargetG: 58,
      waterTargetMl: 2200,
      onboardingCompleted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("notifications_preferences").doc(ALICE_UID).set({
      userId: ALICE_UID,
      mealRemindersEnabled: true,
      weightRemindersEnabled: true,
      waterRemindersEnabled: true,
      dailySummaryEnabled: false,
      encouragementEnabled: true,
      breakfastHour: 8,
      lunchHour: 13,
      dinnerHour: 20,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("notifications_preferences").doc(ALICE_UID).get());
});

test("Meals, food_scans, weight_history, and daily_statistics enforce userId query alignment and @DocumentId parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  // Create meal without "id" key
  await assertSucceeds(
    aliceDb.collection("meals").doc("meal_001").set({
      userId: ALICE_UID,
      name: "Poisson braisé & Attiéké",
      mealType: "LUNCH",
      dateKey: "2026-12-17",
      timeLabel: "13:15",
      loggedAtEpochMs: Date.now() - 1000,
      totalCalories: 640,
      totalProteinG: 42.0,
      totalCarbsG: 68.0,
      totalFatG: 20.0,
      totalFiberG: 5.5,
      confidenceNote: "Estimation basée sur une portion moyenne d'attiéké.",
      items: [
        { name: "Attiéké", grams: 200, calories: 320, proteinG: 2.0, carbsG: 72.0, fatG: 0.5, fiberG: 3.0 },
        { name: "Poisson braisé", grams: 180, calories: 320, proteinG: 40.0, carbsG: 0.0, fatG: 16.0, fiberG: 0.0 },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost "id" field on @DocumentId model
  await assertFails(
    aliceDb.collection("meals").doc("meal_002").set({
      id: "meal_002",
      userId: ALICE_UID,
      name: "Alloco",
      mealType: "SNACK",
      dateKey: "2026-12-17",
      timeLabel: "16:30",
      loggedAtEpochMs: Date.now(),
      totalCalories: 310,
      totalProteinG: 2.0,
      totalCarbsG: 48.0,
      totalFatG: 12.0,
      totalFiberG: 3.0,
      items: [{ name: "Alloco", grams: 120, calories: 310 }],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("meals").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("meals").get());
  await assertFails(bobDb.collection("meals").doc("meal_001").get());

  // Food scan audit record
  await assertSucceeds(
    aliceDb.collection("food_scans").doc("scan_001").set({
      userId: ALICE_UID,
      mealId: "meal_001",
      dateKey: "2026-12-17",
      overallConfidence: "MEDIUM",
      uncertaintyNotes: "L'huile ajoutée lors du braisage peut varier.",
      detectedItemsCount: 2,
      estimatedCalories: 640,
      modelUsed: "gemini-4-hydrogen",
      createdAt: ts,
    })
  );

  // Weight history
  await assertSucceeds(
    aliceDb.collection("weight_history").doc("w_001").set({
      userId: ALICE_UID,
      weightKg: 67.8,
      dateKey: "2026-12-17",
      recordedAtEpochMs: Date.now(),
      createdAt: ts,
    })
  );

  // Daily statistics
  await assertSucceeds(
    aliceDb.collection("daily_statistics").doc(`${ALICE_UID}_2026-12-17`).set({
      userId: ALICE_UID,
      dateKey: "2026-12-17",
      caloriesConsumed: 640,
      proteinG: 42.0,
      carbsG: 68.0,
      fatG: 20.0,
      fiberG: 5.5,
      waterMl: 750,
      mealsCount: 1,
      calorieTarget: 1750,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("weight_history").doc("w_future").set({
      userId: ALICE_UID,
      weightKg: 67.5,
      dateKey: "2026-12-18",
      recordedAtEpochMs: Date.now(),
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

test("Food database and recipes allow owner custom entries and block cross-user mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("food_database").doc("food_alice_1").set({
      ownerId: ALICE_UID,
      name: "Garba maison",
      category: "Plat ivoirien",
      origin: "Côte d'Ivoire",
      caloriesPer100g: 195,
      proteinPer100g: 11.5,
      carbsPer100g: 24.0,
      fatPer100g: 5.8,
      fiberPer100g: 1.8,
      defaultServingG: 350,
      servingDescription: "1 assiette moyenne (350 g)",
      estimated: true,
      custom: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot create fake 'system' food from client
  await assertFails(
    aliceDb.collection("food_database").doc("food_fake_sys").set({
      ownerId: "system",
      name: "Fake system food",
      category: "Autre",
      origin: "Global",
      caloriesPer100g: 100,
      proteinPer100g: 5.0,
      carbsPer100g: 10.0,
      fatPer100g: 2.0,
      fiberPer100g: 1.0,
      defaultServingG: 100,
      servingDescription: "100 g",
      estimated: false,
      custom: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("recipes").doc("rec_1").set({
      userId: ALICE_UID,
      title: "Kedjenou léger au poulet",
      description: "Mijoté ivoirien riche en protéines.",
      category: "DINNER",
      african: true,
      vegetarian: false,
      highProtein: true,
      lowCalorie: true,
      prepTimeMinutes: 35,
      difficulty: "EASY",
      calories: 420,
      proteinG: 38.0,
      carbsG: 22.0,
      fatG: 16.0,
      ingredients: ["400 g de blanc de poulet", "2 tomates", "1 aubergine"],
      steps: ["Couper le poulet", "Mijoter à couvert 30 min"],
      aiGenerated: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("food_database").where("ownerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("food_database").doc("food_alice_1").delete());
  await assertFails(bobDb.collection("recipes").doc("rec_1").get());
});
