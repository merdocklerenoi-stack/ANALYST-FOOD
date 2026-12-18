package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.AnalystFoodRoomDatabase
import com.example.data.local.CachedFoodEntity
import com.example.data.local.CuratedNutritionCatalog
import com.example.data.model.DailyStatistic
import com.example.data.model.DateKeyUtils
import com.example.data.model.FoodDatabaseItem
import com.example.data.model.FoodScanRecord
import com.example.data.model.LoggedMeal
import com.example.data.model.MealItemLine
import com.example.data.model.MealType
import com.example.data.model.NotificationPreferences
import com.example.data.model.NutritionCalculator
import com.example.data.model.RecipeRecord
import com.example.data.model.ScanConfidence
import com.example.data.model.UserAccount
import com.example.data.model.UserProfile
import com.example.data.model.WeightEntry
import com.example.security.OperationType
import com.example.security.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NutritionRepository(
    private val db: FirebaseFirestore,
    private val roomDb: AnalystFoodRoomDatabase,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        roomDb = AnalystFoodRoomDatabase.getInstance(context.applicationContext)
    )

    private val foodDao = roomDb.cachedFoodDao()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("L'utilisateur doit être connecté avec Google.")

    suspend fun ensureLocalCatalogSeeded() {
        val entities = CuratedNutritionCatalog.systemFoods.map { CachedFoodEntity.fromDomain(it) }
        foodDao.upsertAll(entities)
    }

    suspend fun ensureUserInitialized(userId: String): Result<Unit> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Session mismatch" }
            val firebaseUser = auth.currentUser
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            val today = DateKeyUtils.todayKey()

            if (!snapshot.exists()) {
                val rawName = firebaseUser?.displayName?.trim().orEmpty().ifBlank { "Utilisateur" }
                val parts = rawName.split(" ").filter { it.isNotBlank() }
                val firstName = parts.firstOrNull().orEmpty().take(50)
                val lastName = parts.drop(1).joinToString(" ").take(50)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to rawName.take(80),
                    "firstName" to firstName,
                    "lastName" to lastName,
                    "email" to (firebaseUser?.email ?: "").take(120),
                    "planTier" to "free",
                    "aiScansUsedToday" to 0,
                    "aiScansDateKey" to today,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                firebaseUser?.photoUrl?.toString()?.take(500)?.let { url ->
                    if (url.isNotBlank()) payload["photoUrl"] = url
                }
                docRef.set(payload).await()
            } else {
                val existingDate = snapshot.getString("aiScansDateKey") ?: ""
                if (existingDate != today) {
                    docRef.update(
                        mapOf(
                            "aiScansUsedToday" to 0,
                            "aiScansDateKey" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Ensure default notification preferences exist
            val notifRef = db.collection("notifications_preferences").document(uid)
            val notifSnap = notifRef.get().await()
            if (!notifSnap.exists()) {
                notifRef.set(
                    mapOf(
                        "userId" to uid,
                        "mealRemindersEnabled" to true,
                        "weightRemindersEnabled" to true,
                        "waterRemindersEnabled" to true,
                        "dailySummaryEnabled" to false,
                        "encouragementEnabled" to true,
                        "breakfastHour" to 8,
                        "lunchHour" to 13,
                        "dinnerHour" to 20,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank())
        val path = "user_profiles/$userId"
        emitAll(
            db.collection("user_profiles").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMeals(userId: String): Flow<List<LoggedMeal>> = flow {
        require(userId.isNotBlank())
        val path = "meals"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LoggedMeal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.loggedAtEpochMs }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDailyStatistics(userId: String): Flow<List<DailyStatistic>> = flow {
        require(userId.isNotBlank())
        val path = "daily_statistics"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DailyStatistic::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dateKey }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWeightHistory(userId: String): Flow<List<WeightEntry>> = flow {
        require(userId.isNotBlank())
        val path = "weight_history"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WeightEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.recordedAtEpochMs }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFoodCatalog(userId: String): Flow<List<FoodDatabaseItem>> {
        val localFlow = foodDao.observeAll().map { entities -> entities.map { it.toDomain() } }
        val remoteCustomFlow = flow {
            val path = "food_database"
            emitAll(
                db.collection(path)
                    .whereEqualTo("ownerId", userId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(FoodDatabaseItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val fsErr = extractFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        if (auth.currentUser?.uid == userId) {
                            handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                        }
                        emit(emptyList())
                    }
            )
        }

        return combine(localFlow, remoteCustomFlow) { cached, remoteCustom ->
            val map = linkedMapOf<String, FoodDatabaseItem>()
            CuratedNutritionCatalog.systemFoods.forEach { map[it.id] = it }
            cached.forEach { map[it.id] = it }
            remoteCustom.forEach { map[it.id] = it }
            map.values.sortedWith(compareByDescending<FoodDatabaseItem> { it.custom }.thenBy { it.name })
        }
    }

    fun observeUserRecipes(userId: String): Flow<List<RecipeRecord>> = flow {
        require(userId.isNotBlank())
        val path = "recipes"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RecipeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotificationPreferences(userId: String): Flow<NotificationPreferences?> = flow {
        require(userId.isNotBlank())
        val path = "notifications_preferences/$userId"
        emitAll(
            db.collection("notifications_preferences").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(NotificationPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateAccountName(userId: String, firstName: String, lastName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanFirst = firstName.trim().take(50)
            val cleanLast = lastName.trim().take(50)
            val displayName = listOf(cleanFirst, cleanLast).filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { "Utilisateur" }
                .take(80)
            db.collection("users").document(uid).update(
                mapOf(
                    "firstName" to cleanFirst,
                    "lastName" to cleanLast,
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(profile: UserProfile, logInitialWeight: Boolean): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "user_profiles/$uid"
        return try {
            val targets = NutritionCalculator.calculateTargets(
                gender = profile.genderEnum(),
                age = profile.age.coerceIn(13, 120),
                weightKg = profile.currentWeightKg.coerceIn(25.0, 350.0),
                heightCm = profile.heightCm.coerceIn(100, 250),
                activityLevel = profile.activityEnum(),
                goal = profile.goalEnum()
            )
            val docRef = db.collection("user_profiles").document(uid)
            val existing = docRef.get().await()

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "gender" to profile.genderEnum().name,
                    "age" to profile.age.coerceIn(13, 120),
                    "currentWeightKg" to profile.currentWeightKg.coerceIn(25.0, 350.0),
                    "heightCm" to profile.heightCm.coerceIn(100, 250),
                    "targetWeightKg" to profile.targetWeightKg.coerceIn(25.0, 350.0),
                    "activityLevel" to profile.activityEnum().name,
                    "goal" to profile.goalEnum().name,
                    "dailyCalorieTarget" to targets.dailyCalories,
                    "proteinTargetG" to targets.proteinG,
                    "carbsTargetG" to targets.carbsG,
                    "fatTargetG" to targets.fatG,
                    "waterTargetMl" to targets.waterMl,
                    "onboardingCompleted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "gender" to profile.genderEnum().name,
                    "age" to profile.age.coerceIn(13, 120),
                    "currentWeightKg" to profile.currentWeightKg.coerceIn(25.0, 350.0),
                    "heightCm" to profile.heightCm.coerceIn(100, 250),
                    "targetWeightKg" to profile.targetWeightKg.coerceIn(25.0, 350.0),
                    "activityLevel" to profile.activityEnum().name,
                    "goal" to profile.goalEnum().name,
                    "dailyCalorieTarget" to targets.dailyCalories,
                    "proteinTargetG" to targets.proteinG,
                    "carbsTargetG" to targets.carbsG,
                    "fatTargetG" to targets.fatG,
                    "waterTargetMl" to targets.waterMl,
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }

            if (logInitialWeight) {
                logWeightEntry(
                    weightKg = profile.currentWeightKg.coerceIn(25.0, 350.0),
                    note = "Profil initial",
                    updateProfileWeight = false
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logMeal(
        name: String,
        mealType: MealType,
        items: List<MealItemLine>,
        dateKey: String = DateKeyUtils.todayKey(),
        timeLabel: String = DateKeyUtils.currentTimeLabel(),
        localPhotoUri: String? = null,
        confidenceNote: String? = null,
        calorieTarget: Int = 2000
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("meals").document()
        return try {
            require(items.isNotEmpty()) { "Un repas doit contenir au moins un aliment." }
            val boundedItems = items.take(25)
            val totalCalories = boundedItems.sumOf { it.calories }.coerceIn(0, 10000)
            val totalProtein = boundedItems.sumOf { it.proteinG }.coerceIn(0.0, 1000.0)
            val totalCarbs = boundedItems.sumOf { it.carbsG }.coerceIn(0.0, 1000.0)
            val totalFat = boundedItems.sumOf { it.fatG }.coerceIn(0.0, 1000.0)
            val totalFiber = boundedItems.sumOf { it.fiberG }.coerceIn(0.0, 1000.0)

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "name" to name.trim().ifBlank { mealType.labelFr }.take(120),
                "mealType" to mealType.name,
                "dateKey" to dateKey.take(10),
                "timeLabel" to timeLabel.take(10),
                "loggedAtEpochMs" to System.currentTimeMillis(),
                "totalCalories" to totalCalories,
                "totalProteinG" to totalProtein,
                "totalCarbsG" to totalCarbs,
                "totalFatG" to totalFat,
                "totalFiberG" to totalFiber,
                "items" to boundedItems.map { it.toMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            localPhotoUri?.takeIf { it.isNotBlank() }?.let { payload["localPhotoUri"] = it.take(500) }
            confidenceNote?.takeIf { it.isNotBlank() }?.let { payload["confidenceNote"] = it.take(600) }

            docRef.set(payload).await()
            recomputeDailyStatistics(uid, dateKey, calorieTarget)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMeal(
        meal: LoggedMeal,
        newName: String,
        newMealType: MealType,
        newItems: List<MealItemLine>,
        calorieTarget: Int
    ): Result<Unit> {
        val path = "meals/${meal.id}"
        return try {
            val uid = requireUserId()
            check(meal.userId == uid && meal.id.isNotBlank())
            require(newItems.isNotEmpty()) { "Le repas doit contenir au moins un aliment." }
            val boundedItems = newItems.take(25)
            val totalCalories = boundedItems.sumOf { it.calories }.coerceIn(0, 10000)
            val totalProtein = boundedItems.sumOf { it.proteinG }.coerceIn(0.0, 1000.0)
            val totalCarbs = boundedItems.sumOf { it.carbsG }.coerceIn(0.0, 1000.0)
            val totalFat = boundedItems.sumOf { it.fatG }.coerceIn(0.0, 1000.0)
            val totalFiber = boundedItems.sumOf { it.fiberG }.coerceIn(0.0, 1000.0)

            db.collection("meals").document(meal.id).update(
                mapOf(
                    "name" to newName.trim().ifBlank { newMealType.labelFr }.take(120),
                    "mealType" to newMealType.name,
                    "totalCalories" to totalCalories,
                    "totalProteinG" to totalProtein,
                    "totalCarbsG" to totalCarbs,
                    "totalFatG" to totalFat,
                    "totalFiberG" to totalFiber,
                    "items" to boundedItems.map { it.toMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recomputeDailyStatistics(uid, meal.dateKey, calorieTarget)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(meal: LoggedMeal, calorieTarget: Int): Result<Unit> {
        val path = "meals/${meal.id}"
        return try {
            val uid = requireUserId()
            check(meal.userId == uid && meal.id.isNotBlank())
            db.collection("meals").document(meal.id).delete().await()
            recomputeDailyStatistics(uid, meal.dateKey, calorieTarget)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addWaterIntake(dateKey: String, deltaMl: Int, calorieTarget: Int): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val statId = "${uid}_${dateKey}"
        val path = "daily_statistics/$statId"
        return try {
            val docRef = db.collection("daily_statistics").document(statId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "caloriesConsumed" to 0,
                        "proteinG" to 0.0,
                        "carbsG" to 0.0,
                        "fatG" to 0.0,
                        "fiberG" to 0.0,
                        "waterMl" to deltaMl.coerceIn(0, 15000),
                        "mealsCount" to 0,
                        "calorieTarget" to calorieTarget.coerceIn(1000, 6000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val currentWater = (snap.getLong("waterMl") ?: 0L).toInt()
                val updatedWater = (currentWater + deltaMl).coerceIn(0, 15000)
                docRef.update(
                    mapOf(
                        "waterMl" to updatedWater,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun recomputeDailyStatistics(uid: String, dateKey: String, calorieTarget: Int) {
        val statId = "${uid}_${dateKey}"
        val mealsSnap = db.collection("meals")
            .whereEqualTo("userId", uid)
            .whereEqualTo("dateKey", dateKey)
            .get()
            .await()

        val meals = mealsSnap.toObjects(LoggedMeal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val totalCals = meals.sumOf { it.totalCalories }.coerceIn(0, 20000)
        val totalP = meals.sumOf { it.totalProteinG }.coerceIn(0.0, 1500.0)
        val totalC = meals.sumOf { it.totalCarbsG }.coerceIn(0.0, 1500.0)
        val totalF = meals.sumOf { it.totalFatG }.coerceIn(0.0, 1500.0)
        val totalFib = meals.sumOf { it.totalFiberG }.coerceIn(0.0, 1500.0)

        val statRef = db.collection("daily_statistics").document(statId)
        val existingStat = statRef.get().await()
        if (!existingStat.exists()) {
            statRef.set(
                mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "caloriesConsumed" to totalCals,
                    "proteinG" to totalP,
                    "carbsG" to totalC,
                    "fatG" to totalF,
                    "fiberG" to totalFib,
                    "waterMl" to 0,
                    "mealsCount" to meals.size.coerceIn(0, 50),
                    "calorieTarget" to calorieTarget.coerceIn(1000, 6000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            statRef.update(
                mapOf(
                    "caloriesConsumed" to totalCals,
                    "proteinG" to totalP,
                    "carbsG" to totalC,
                    "fatG" to totalF,
                    "fiberG" to totalFib,
                    "mealsCount" to meals.size.coerceIn(0, 50),
                    "calorieTarget" to calorieTarget.coerceIn(1000, 6000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun recordAiScanUsageAndAudit(
        mealId: String?,
        confidence: ScanConfidence,
        uncertaintyNotes: String,
        detectedItemsCount: Int,
        estimatedCalories: Int,
        modelUsed: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val scanRef = db.collection("food_scans").document()
        return try {
            val today = DateKeyUtils.todayKey()
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "dateKey" to today,
                "overallConfidence" to confidence.name,
                "uncertaintyNotes" to uncertaintyNotes.take(800),
                "detectedItemsCount" to detectedItemsCount.coerceIn(0, 25),
                "estimatedCalories" to estimatedCalories.coerceIn(0, 10000),
                "modelUsed" to modelUsed.ifBlank { "gemini-4-hydrogen" }.take(80),
                "createdAt" to FieldValue.serverTimestamp()
            )
            mealId?.takeIf { it.isNotBlank() }?.let { payload["mealId"] = it.take(128) }
            scanRef.set(payload).await()

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                val dateOnDoc = userSnap.getString("aiScansDateKey") ?: ""
                val prevCount = if (dateOnDoc == today) (userSnap.getLong("aiScansUsedToday") ?: 0L).toInt() else 0
                userRef.update(
                    mapOf(
                        "aiScansUsedToday" to (prevCount + 1).coerceAtMost(100),
                        "aiScansDateKey" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, scanRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementScanCounterOnly(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val today = DateKeyUtils.todayKey()
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (snap.exists()) {
                val dateOnDoc = snap.getString("aiScansDateKey") ?: ""
                val prevCount = if (dateOnDoc == today) (snap.getLong("aiScansUsedToday") ?: 0L).toInt() else 0
                userRef.update(
                    mapOf(
                        "aiScansUsedToday" to (prevCount + 1).coerceAtMost(100),
                        "aiScansDateKey" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCustomFood(food: FoodDatabaseItem): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("food_database").document()
        return try {
            val payload = mapOf(
                "ownerId" to uid,
                "name" to food.name.trim().take(120),
                "category" to food.category.trim().ifBlank { "Autre" }.take(60),
                "origin" to food.origin.trim().ifBlank { "Personnel" }.take(60),
                "caloriesPer100g" to food.caloriesPer100g.coerceIn(0, 1200),
                "proteinPer100g" to food.proteinPer100g.coerceIn(0.0, 100.0),
                "carbsPer100g" to food.carbsPer100g.coerceIn(0.0, 100.0),
                "fatPer100g" to food.fatPer100g.coerceIn(0.0, 100.0),
                "fiberPer100g" to food.fiberPer100g.coerceIn(0.0, 100.0),
                "defaultServingG" to food.defaultServingG.coerceIn(1, 2000),
                "servingDescription" to food.servingDescription.trim().ifBlank { "100 g" }.take(80),
                "estimated" to food.estimated,
                "custom" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            foodDao.upsertAll(listOf(CachedFoodEntity.fromDomain(food.copy(id = docRef.id, ownerId = uid, custom = true))))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomFood(food: FoodDatabaseItem): Result<Unit> {
        val path = "food_database/${food.id}"
        return try {
            val uid = requireUserId()
            check(food.custom && food.ownerId == uid && food.id.isNotBlank())
            db.collection("food_database").document(food.id).delete().await()
            foodDao.deleteById(food.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveRecipe(recipe: RecipeRecord): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("recipes").document()
        return try {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to recipe.title.trim().take(120),
                "description" to recipe.description.trim().take(600),
                "category" to recipe.categoryEnum().name,
                "african" to recipe.african,
                "vegetarian" to recipe.vegetarian,
                "highProtein" to recipe.highProtein,
                "lowCalorie" to recipe.lowCalorie,
                "prepTimeMinutes" to recipe.prepTimeMinutes.coerceIn(1, 600),
                "difficulty" to recipe.difficultyEnum().name,
                "calories" to recipe.calories.coerceIn(0, 5000),
                "proteinG" to recipe.proteinG.coerceIn(0.0, 500.0),
                "carbsG" to recipe.carbsG.coerceIn(0.0, 500.0),
                "fatG" to recipe.fatG.coerceIn(0.0, 500.0),
                "ingredients" to recipe.ingredients.take(40).ifEmpty { listOf("Ingrédients au goût") },
                "steps" to recipe.steps.take(30).ifEmpty { listOf("Préparer et servir chaud.") },
                "aiGenerated" to recipe.aiGenerated,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            recipe.imageKey?.takeIf { it.isNotBlank() }?.let { payload["imageKey"] = it.take(120) }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecipe(recipe: RecipeRecord): Result<Unit> {
        val path = "recipes/${recipe.id}"
        return try {
            val uid = requireUserId()
            check(recipe.userId == uid && recipe.id.isNotBlank())
            db.collection("recipes").document(recipe.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun logWeightEntry(
        weightKg: Double,
        note: String? = null,
        updateProfileWeight: Boolean = true
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("weight_history").document()
        return try {
            val safeWeight = weightKg.coerceIn(25.0, 350.0)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "weightKg" to safeWeight,
                "dateKey" to DateKeyUtils.todayKey(),
                "recordedAtEpochMs" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            note?.trim()?.takeIf { it.isNotBlank() }?.let { payload["note"] = it.take(200) }
            docRef.set(payload).await()

            if (updateProfileWeight) {
                val profRef = db.collection("user_profiles").document(uid)
                val profSnap = profRef.get().await()
                if (profSnap.exists()) {
                    val profile = profSnap.toObject(UserProfile::class.java)
                    if (profile != null) {
                        val targets = NutritionCalculator.calculateTargets(
                            gender = profile.genderEnum(),
                            age = profile.age.coerceIn(13, 120),
                            weightKg = safeWeight,
                            heightCm = profile.heightCm.coerceIn(100, 250),
                            activityLevel = profile.activityEnum(),
                            goal = profile.goalEnum()
                        )
                        profRef.update(
                            mapOf(
                                "currentWeightKg" to safeWeight,
                                "dailyCalorieTarget" to targets.dailyCalories,
                                "proteinTargetG" to targets.proteinG,
                                "carbsTargetG" to targets.carbsG,
                                "fatTargetG" to targets.fatG,
                                "waterTargetMl" to targets.waterMl,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveNotificationPreferences(prefs: NotificationPreferences): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("notifications_preferences").document(uid)
        return try {
            val snap = docRef.get().await()
            val common = mapOf(
                "mealRemindersEnabled" to prefs.mealRemindersEnabled,
                "weightRemindersEnabled" to prefs.weightRemindersEnabled,
                "waterRemindersEnabled" to prefs.waterRemindersEnabled,
                "dailySummaryEnabled" to prefs.dailySummaryEnabled,
                "encouragementEnabled" to prefs.encouragementEnabled,
                "breakfastHour" to prefs.breakfastHour.coerceIn(4, 12),
                "lunchHour" to prefs.lunchHour.coerceIn(11, 16),
                "dinnerHour" to prefs.dinnerHour.coerceIn(17, 23),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                docRef.set(
                    common + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(common).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserDataAndAccount(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val userCollections = listOf("meals", "food_scans", "recipes", "weight_history", "daily_statistics")
            for (col in userCollections) {
                val docs = db.collection(col).whereEqualTo("userId", uid).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }
            val customFoods = db.collection("food_database").whereEqualTo("ownerId", uid).get().await()
            for (doc in customFoods.documents) {
                doc.reference.delete().await()
            }
            foodDao.clearCustomFoods()
            db.collection("notifications_preferences").document(uid).delete().await()
            db.collection("user_profiles").document(uid).delete().await()
            db.collection("users").document(uid).delete().await()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    private fun extractFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
