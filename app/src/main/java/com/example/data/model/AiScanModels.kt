package com.example.data.model

enum class ScanConfidence(val labelFr: String) {
    LOW("Incertitude élevée"),
    MEDIUM("Estimation modérée"),
    HIGH("Bonne visibilité");

    companion object {
        fun fromRaw(raw: String?): ScanConfidence =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

data class DetectedFoodItem(
    val id: String,
    val name: String,
    val estimatedGrams: Int,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double,
    val preparationNote: String = ""
) {
    /**
     * Scales calories and macronutrients proportionally when the user edits the portion size in grams.
     */
    fun scaledToGrams(newGrams: Int): DetectedFoodItem {
        val safeNew = newGrams.coerceIn(5, 2500)
        val safeOld = estimatedGrams.coerceAtLeast(1)
        val ratio = safeNew.toDouble() / safeOld.toDouble()
        return copy(
            estimatedGrams = safeNew,
            calories = (calories * ratio).toInt().coerceAtLeast(0),
            proteinG = ((proteinG * ratio) * 10.0).toInt() / 10.0,
            carbsG = ((carbsG * ratio) * 10.0).toInt() / 10.0,
            fatG = ((fatG * ratio) * 10.0).toInt() / 10.0,
            fiberG = ((fiberG * ratio) * 10.0).toInt() / 10.0
        )
    }

    fun toMealItemLine(): MealItemLine = MealItemLine(
        name = name,
        grams = estimatedGrams,
        calories = calories,
        proteinG = proteinG,
        carbsG = carbsG,
        fatG = fatG,
        fiberG = fiberG
    )
}

data class AiMealAnalysis(
    val suggestedMealTitle: String,
    val mealType: MealType,
    val overallConfidence: ScanConfidence,
    val uncertaintyNotes: String,
    val items: List<DetectedFoodItem>,
    val modelUsed: String
) {
    val totalCalories: Int get() = items.sumOf { it.calories }
    val totalProteinG: Double get() = items.sumOf { it.proteinG }
    val totalCarbsG: Double get() = items.sumOf { it.carbsG }
    val totalFatG: Double get() = items.sumOf { it.fatG }
    val totalFiberG: Double get() = items.sumOf { it.fiberG }
}
