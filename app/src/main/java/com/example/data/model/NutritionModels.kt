package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class Gender(val labelFr: String) {
    FEMALE("Femme"),
    MALE("Homme"),
    OTHER("Autre");

    companion object {
        fun fromRaw(raw: String?): Gender =
            entries.firstOrNull { it.name == raw } ?: FEMALE
    }
}

enum class ActivityLevel(val labelFr: String, val subtitleFr: String, val multiplier: Double) {
    SEDENTARY("Sédentaire", "Peu ou pas d'exercice", 1.2),
    LIGHT("Légèrement actif", "1 à 2 séances / semaine", 1.375),
    MODERATE("Modérément actif", "3 à 4 séances / semaine", 1.55),
    ACTIVE("Très actif", "5 à 6 séances / semaine", 1.725),
    VERY_ACTIVE("Athlète", "Entraînement intense quotidien", 1.9);

    companion object {
        fun fromRaw(raw: String?): ActivityLevel =
            entries.firstOrNull { it.name == raw } ?: MODERATE
    }
}

enum class NutritionGoal(val labelFr: String, val subtitleFr: String, val calorieDelta: Int) {
    LOSE_WEIGHT("Perdre du poids", "Déficit modéré et durable", -400),
    GAIN_WEIGHT("Prendre du poids", "Surplus progressif sain", 350),
    BUILD_MUSCLE("Développer ma masse musculaire", "Riche en protéines", 250),
    MAINTAIN("Maintenir mon poids", "Équilibre calorique", 0),
    BALANCED_EATING("Manger plus équilibré", "Qualité nutritionnelle optimale", 0);

    companion object {
        fun fromRaw(raw: String?): NutritionGoal =
            entries.firstOrNull { it.name == raw } ?: BALANCED_EATING
    }
}

enum class MealType(val labelFr: String) {
    BREAKFAST("Petit-déjeuner"),
    LUNCH("Déjeuner"),
    DINNER("Dîner"),
    SNACK("Collation");

    companion object {
        fun fromRaw(raw: String?): MealType =
            entries.firstOrNull { it.name == raw } ?: LUNCH
    }
}

enum class DifficultyLevel(val labelFr: String) {
    EASY("Facile"),
    MEDIUM("Moyen"),
    HARD("Élaboré");

    companion object {
        fun fromRaw(raw: String?): DifficultyLevel =
            entries.firstOrNull { it.name == raw } ?: EASY
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val planTier: String = "free",
    val aiScansUsedToday: Int = 0,
    val aiScansDateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isPremium: Boolean get() = planTier == "premium"
    val dailyScanLimit: Int get() = if (isPremium) 50 else 5
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gender: String = Gender.FEMALE.name,
    val age: Int = 28,
    val currentWeightKg: Double = 68.0,
    val heightCm: Int = 170,
    val targetWeightKg: Double = 65.0,
    val activityLevel: String = ActivityLevel.MODERATE.name,
    val goal: String = NutritionGoal.BALANCED_EATING.name,
    val dailyCalorieTarget: Int = 2000,
    val proteinTargetG: Int = 120,
    val carbsTargetG: Int = 220,
    val fatTargetG: Int = 65,
    val waterTargetMl: Int = 2200,
    val onboardingCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun genderEnum(): Gender = Gender.fromRaw(gender)
    fun activityEnum(): ActivityLevel = ActivityLevel.fromRaw(activityLevel)
    fun goalEnum(): NutritionGoal = NutritionGoal.fromRaw(goal)
}

@Keep
@IgnoreExtraProperties
data class FoodDatabaseItem(
    @DocumentId val id: String = "",
    val ownerId: String = "system",
    val name: String = "",
    val category: String = "",
    val origin: String = "International",
    val caloriesPer100g: Int = 0,
    val proteinPer100g: Double = 0.0,
    val carbsPer100g: Double = 0.0,
    val fatPer100g: Double = 0.0,
    val fiberPer100g: Double = 0.0,
    val defaultServingG: Int = 100,
    val servingDescription: String = "100 g",
    val estimated: Boolean = false,
    val custom: Boolean = false,
    val imageKey: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MealItemLine(
    val name: String = "",
    val grams: Int = 100,
    val calories: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name.take(100),
        "grams" to grams.coerceIn(1, 3000),
        "calories" to calories.coerceIn(0, 5000),
        "proteinG" to proteinG.coerceIn(0.0, 500.0),
        "carbsG" to carbsG.coerceIn(0.0, 500.0),
        "fatG" to fatG.coerceIn(0.0, 500.0),
        "fiberG" to fiberG.coerceIn(0.0, 200.0)
    )
}

@Keep
@IgnoreExtraProperties
data class LoggedMeal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val mealType: String = MealType.LUNCH.name,
    val dateKey: String = DateKeyUtils.todayKey(),
    val timeLabel: String = DateKeyUtils.currentTimeLabel(),
    val loggedAtEpochMs: Long = System.currentTimeMillis(),
    val totalCalories: Int = 0,
    val totalProteinG: Double = 0.0,
    val totalCarbsG: Double = 0.0,
    val totalFatG: Double = 0.0,
    val totalFiberG: Double = 0.0,
    val localPhotoUri: String? = null,
    val confidenceNote: String? = null,
    val items: List<Map<String, Any?>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun mealTypeEnum(): MealType = MealType.fromRaw(mealType)

    fun parsedItems(): List<MealItemLine> = items.map { raw ->
        MealItemLine(
            name = (raw["name"] as? String).orEmpty(),
            grams = (raw["grams"] as? Number)?.toInt() ?: 100,
            calories = (raw["calories"] as? Number)?.toInt() ?: 0,
            proteinG = (raw["proteinG"] as? Number)?.toDouble() ?: 0.0,
            carbsG = (raw["carbsG"] as? Number)?.toDouble() ?: 0.0,
            fatG = (raw["fatG"] as? Number)?.toDouble() ?: 0.0,
            fiberG = (raw["fiberG"] as? Number)?.toDouble() ?: 0.0
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FoodScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mealId: String? = null,
    val dateKey: String = DateKeyUtils.todayKey(),
    val overallConfidence: String = "MEDIUM",
    val uncertaintyNotes: String = "",
    val detectedItemsCount: Int = 0,
    val estimatedCalories: Int = 0,
    val modelUsed: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecipeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = MealType.LUNCH.name,
    val african: Boolean = false,
    val vegetarian: Boolean = false,
    val highProtein: Boolean = false,
    val lowCalorie: Boolean = false,
    val prepTimeMinutes: Int = 25,
    val difficulty: String = DifficultyLevel.EASY.name,
    val calories: Int = 400,
    val proteinG: Double = 25.0,
    val carbsG: Double = 40.0,
    val fatG: Double = 14.0,
    val ingredients: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val imageKey: String? = null,
    val aiGenerated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MealType = MealType.fromRaw(category)
    fun difficultyEnum(): DifficultyLevel = DifficultyLevel.fromRaw(difficulty)
}

@Keep
@IgnoreExtraProperties
data class WeightEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weightKg: Double = 0.0,
    val dateKey: String = DateKeyUtils.todayKey(),
    val note: String? = null,
    val recordedAtEpochMs: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyStatistic(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = DateKeyUtils.todayKey(),
    val caloriesConsumed: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val waterMl: Int = 0,
    val mealsCount: Int = 0,
    val calorieTarget: Int = 2000,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mealRemindersEnabled: Boolean = true,
    val weightRemindersEnabled: Boolean = true,
    val waterRemindersEnabled: Boolean = true,
    val dailySummaryEnabled: Boolean = false,
    val encouragementEnabled: Boolean = true,
    val breakfastHour: Int = 8,
    val lunchHour: Int = 13,
    val dinnerHour: Int = 20,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CalculatedTargets(
    val dailyCalories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val waterMl: Int
)

object NutritionCalculator {
    /**
     * Estimates daily calorie and macronutrient targets using the Mifflin-St Jeor equation.
     */
    fun calculateTargets(
        gender: Gender,
        age: Int,
        weightKg: Double,
        heightCm: Int,
        activityLevel: ActivityLevel,
        goal: NutritionGoal
    ): CalculatedTargets {
        val genderOffset = when (gender) {
            Gender.MALE -> 5.0
            Gender.FEMALE -> -161.0
            Gender.OTHER -> -78.0
        }
        val bmr = (10.0 * weightKg) + (6.25 * heightCm) - (5.0 * age) + genderOffset
        val tdee = bmr * activityLevel.multiplier
        val targetCalories = (tdee + goal.calorieDelta).roundToInt().coerceIn(1200, 4800)

        val proteinFactorPerKg = when (goal) {
            NutritionGoal.BUILD_MUSCLE -> 1.9
            NutritionGoal.LOSE_WEIGHT -> 1.7
            NutritionGoal.GAIN_WEIGHT -> 1.6
            NutritionGoal.MAINTAIN, NutritionGoal.BALANCED_EATING -> 1.4
        }
        val proteinG = (weightKg * proteinFactorPerKg).roundToInt().coerceIn(45, 280)
        val fatRatio = when (goal) {
            NutritionGoal.LOSE_WEIGHT -> 0.27
            NutritionGoal.BALANCED_EATING -> 0.30
            else -> 0.28
        }
        val fatG = ((targetCalories * fatRatio) / 9.0).roundToInt().coerceIn(30, 180)
        val remainingCalories = (targetCalories - (proteinG * 4) - (fatG * 9)).coerceAtLeast(160)
        val carbsG = (remainingCalories / 4.0).roundToInt().coerceIn(40, 600)
        val waterMl = ((weightKg * 32.0).roundToInt()).coerceIn(1500, 4000)

        return CalculatedTargets(
            dailyCalories = targetCalories,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            waterMl = waterMl
        )
    }
}

object DateKeyUtils {
    private val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.FRANCE)
    private val frenchDayFormat = SimpleDateFormat("EEEE d MMMM", Locale.FRANCE)
    private val frenchShortFormat = SimpleDateFormat("d MMM", Locale.FRANCE)

    fun todayKey(): String = keyFormat.format(Date())

    fun currentTimeLabel(): String = timeFormat.format(Date())

    fun dateKeyDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return keyFormat.format(cal.time)
    }

    fun formatTodayHeader(): String {
        val raw = frenchDayFormat.format(Date())
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRANCE) else it.toString() }
    }

    fun formatKeyToShortFr(dateKey: String): String {
        return try {
            val parsed = keyFormat.parse(dateKey) ?: return dateKey
            frenchShortFormat.format(parsed)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun lastNDaysKeys(days: Int): List<String> {
        return (days - 1 downTo 0).map { dateKeyDaysAgo(it) }
    }
}
