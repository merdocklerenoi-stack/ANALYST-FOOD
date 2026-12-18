package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiMealAnalysis
import com.example.data.model.DetectedFoodItem
import com.example.data.model.DifficultyLevel
import com.example.data.model.MealType
import com.example.data.model.RecipeRecord
import com.example.data.model.ScanConfidence
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val AI_TAG = "AiNutritionRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiNutritionRepository {

    private val mealAnalysisSchema = Schema.obj(
        properties = mapOf(
            "suggestedMealTitle" to Schema.string("Nom court du repas en français"),
            "mealType" to Schema.enumeration(listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK"), "Moment de repas probable"),
            "overallConfidence" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH"), "Niveau de confiance visuel global"),
            "uncertaintyNotes" to Schema.string("Explication claire en français des incertitudes : taille des portions, huiles ou sauces cachées, mode de cuisson"),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("Nom de l'aliment identifié en français"),
                        "estimatedGrams" to Schema.integer("Portion estimée en grammes"),
                        "calories" to Schema.integer("Calories estimées en kcal pour cette portion"),
                        "proteinG" to Schema.double("Protéines estimées en grammes"),
                        "carbsG" to Schema.double("Glucides estimés en grammes"),
                        "fatG" to Schema.double("Lipides estimés en grammes"),
                        "fiberG" to Schema.double("Fibres estimées en grammes"),
                        "preparationNote" to Schema.string("Méthode de cuisson ou remarque courte")
                    ),
                    optionalProperties = listOf("preparationNote")
                ),
                description = "Liste des aliments visibles dans l'assiette"
            )
        )
    )

    private val recipeSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Titre appétissant de la recette en français"),
            "description" to Schema.string("Description concise en 1 à 2 phrases"),
            "category" to Schema.enumeration(listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK")),
            "african" to Schema.boolean("true si recette d'inspiration africaine"),
            "vegetarian" to Schema.boolean("true si végétarienne"),
            "highProtein" to Schema.boolean("true si riche en protéines"),
            "lowCalorie" to Schema.boolean("true si faible en calories (<450 kcal)"),
            "prepTimeMinutes" to Schema.integer("Temps de préparation en minutes"),
            "difficulty" to Schema.enumeration(listOf("EASY", "MEDIUM", "HARD")),
            "calories" to Schema.integer("Calories estimées par portion"),
            "proteinG" to Schema.double("Protéines en grammes"),
            "carbsG" to Schema.double("Glucides en grammes"),
            "fatG" to Schema.double("Lipides en grammes"),
            "ingredients" to Schema.array(Schema.string("Ingrédient avec quantité")),
            "steps" to Schema.array(Schema.string("Étape de préparation numérotée"))
        )
    )

    private fun buildMealAnalysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mealAnalysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildRecipeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = recipeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val mealSystemInstruction = content {
        text(
            "Tu es un expert en nutrition et reconnaissance alimentaire internationale et ouest-africaine (notamment ivoirienne : attiéké, alloco, foutou, placali, garba, kedjenou, sauce graine, sauce arachide, poisson/poulet braisé, riz gras, igname, plantain). " +
                "Analyse fidèlement les aliments visibles sur la photo. " +
                "RÈGLE CRITIQUE : présente toujours les résultats comme des estimations visuelles approximatives, jamais comme des mesures exactes. " +
                "Signale explicitement dans uncertaintyNotes les limites liées aux portions (profondeur du bol), aux ingrédients cachés (huile de friture, sucre, beurre, sauces) et aux méthodes de préparation. " +
                "Si l'image ne contient pas d'aliment identifiable, retourne items vide et overallConfidence = LOW avec une explication claire."
        )
    }

    private val primaryMealModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildMealAnalysisConfig(ThinkingLevel.LOW),
            systemInstruction = mealSystemInstruction
        )
    }

    private val fallbackMealModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildMealAnalysisConfig(ThinkingLevel.MINIMAL),
            systemInstruction = mealSystemInstruction
        )
    }

    private val primaryRecipeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildRecipeConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackRecipeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildRecipeConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun analyzeMealPhoto(
        bitmap: Bitmap,
        userContextNote: String = ""
    ): Result<AiMealAnalysis> {
        return try {
            val scaledBitmap = scaleBitmapSafely(bitmap, maxDim = 1280)
            val promptContent = content {
                image(scaledBitmap)
                text(
                    buildString {
                        append("Identifie les aliments visibles sur cette photo, estime leur masse en grammes et leurs valeurs nutritionnelles approximatives (calories, protéines, glucides, lipides, fibres). ")
                        if (userContextNote.isNotBlank()) {
                            append("Précision de l'utilisateur : $userContextNote")
                        }
                    }
                )
            }

            val (jsonString, usedModel) = runWithFallback(
                primary = primaryMealModel,
                fallback = fallbackMealModel,
                prompt = promptContent
            )

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("L'IA n'a renvoyé aucune réponse."))
            }

            val json = JSONObject(jsonString)
            val title = json.optString("suggestedMealTitle", "Repas analysé").ifBlank { "Repas analysé" }
            val mealType = MealType.fromRaw(json.optString("mealType", "LUNCH"))
            val confidence = ScanConfidence.fromRaw(json.optString("overallConfidence", "MEDIUM"))
            val uncertainty = json.optString(
                "uncertaintyNotes",
                "Estimation visuelle approximative : l'épaisseur réelle, les huiles de cuisson et les sauces peuvent modifier les apports."
            )

            val itemsArray = json.optJSONArray("items")
            val parsedItems = mutableListOf<DetectedFoodItem>()
            if (itemsArray != null) {
                for (i in 0 until itemsArray.length()) {
                    val obj = itemsArray.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    parsedItems.add(
                        DetectedFoodItem(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            estimatedGrams = obj.optInt("estimatedGrams", 100).coerceIn(5, 2500),
                            calories = obj.optInt("calories", 0).coerceIn(0, 5000),
                            proteinG = roundOneDecimal(obj.optDouble("proteinG", 0.0).coerceIn(0.0, 500.0)),
                            carbsG = roundOneDecimal(obj.optDouble("carbsG", 0.0).coerceIn(0.0, 500.0)),
                            fatG = roundOneDecimal(obj.optDouble("fatG", 0.0).coerceIn(0.0, 500.0)),
                            fiberG = roundOneDecimal(obj.optDouble("fiberG", 0.0).coerceIn(0.0, 200.0)),
                            preparationNote = obj.optString("preparationNote", "")
                        )
                    )
                }
            }

            Result.success(
                AiMealAnalysis(
                    suggestedMealTitle = title,
                    mealType = mealType,
                    overallConfidence = confidence,
                    uncertaintyNotes = uncertainty,
                    items = parsedItems,
                    modelUsed = usedModel
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Meal analysis timed out", e)
            Result.failure(Exception("L'analyse IA a expiré. Vérifiez votre connexion et réessayez."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Meal analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Impossible d'analyser cette photo."))
        }
    }

    suspend fun generatePersonalizedRecipe(
        profile: UserProfile?,
        userId: String,
        preferredCategory: MealType?,
        african: Boolean,
        vegetarian: Boolean,
        highProtein: Boolean,
        lowCalorie: Boolean,
        customRequest: String = ""
    ): Result<RecipeRecord> {
        return try {
            val promptText = buildString {
                append("Crée une recette saine, réaliste et savoureuse en français. ")
                profile?.let {
                    append("Objectif de l'utilisateur : ${it.goalEnum().labelFr}, objectif calorique quotidien : ${it.dailyCalorieTarget} kcal (${it.proteinTargetG} g protéines/j). ")
                }
                preferredCategory?.let { append("Moment de repas souhaité : ${it.labelFr}. ") }
                if (african) append("Cuisine africaine / ouest-africaine ou ivoirienne privilégiée. ")
                if (vegetarian) append("Strictement végétarienne. ")
                if (highProtein) append("Riche en protéines (>= 25 g par portion). ")
                if (lowCalorie) append("Faible en calories (<= 430 kcal par portion). ")
                if (customRequest.isNotBlank()) append("Envie ou ingrédients disponibles : $customRequest. ")
                append("Indique des quantités précises en grammes et des valeurs nutritionnelles estimées réalistes.")
            }

            val (jsonString, _) = runWithFallback(
                primary = primaryRecipeModel,
                fallback = fallbackRecipeModel,
                prompt = content { text(promptText) }
            )

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Réponse vide du générateur de recettes."))
            }

            val json = JSONObject(jsonString)
            val ingArray = json.optJSONArray("ingredients")
            val ingredients = buildList {
                if (ingArray != null) {
                    for (i in 0 until ingArray.length()) {
                        ingArray.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }.ifEmpty { listOf("Ingrédients de saison") }

            val stepsArray = json.optJSONArray("steps")
            val steps = buildList {
                if (stepsArray != null) {
                    for (i in 0 until stepsArray.length()) {
                        stepsArray.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }.ifEmpty { listOf("Préparer les ingrédients et cuire doucement.") }

            val isAfrican = json.optBoolean("african", african)
            val recipe = RecipeRecord(
                userId = userId,
                title = json.optString("title", "Recette équilibrée").take(120),
                description = json.optString("description", "Recette adaptée à vos objectifs nutritionnels.").take(600),
                category = MealType.fromRaw(json.optString("category", preferredCategory?.name ?: "LUNCH")).name,
                african = isAfrican,
                vegetarian = json.optBoolean("vegetarian", vegetarian),
                highProtein = json.optBoolean("highProtein", highProtein),
                lowCalorie = json.optBoolean("lowCalorie", lowCalorie),
                prepTimeMinutes = json.optInt("prepTimeMinutes", 25).coerceIn(5, 180),
                difficulty = DifficultyLevel.fromRaw(json.optString("difficulty", "EASY")).name,
                calories = json.optInt("calories", 420).coerceIn(50, 2000),
                proteinG = roundOneDecimal(json.optDouble("proteinG", 25.0).coerceIn(0.0, 200.0)),
                carbsG = roundOneDecimal(json.optDouble("carbsG", 40.0).coerceIn(0.0, 300.0)),
                fatG = roundOneDecimal(json.optDouble("fatG", 14.0).coerceIn(0.0, 150.0)),
                ingredients = ingredients,
                steps = steps,
                imageKey = if (isAfrican) "img_recipe_kedjenou" else "img_recipe_bowl",
                aiGenerated = true
            )
            Result.success(recipe)
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Recipe generation timed out", e)
            Result.failure(Exception("La génération de recette a expiré. Réessayez."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Recipe generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Échec de la génération de recette."))
        }
    }

    private suspend fun runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: Content
    ): Pair<String, String> {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                streamToText(primary, prompt)
            }
            return text to PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; failing over", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            streamToText(fallback, prompt)
        }
        return fallbackText to FALLBACK_MODEL
    }

    private suspend fun streamToText(model: GenerativeModel, prompt: Content): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun roundOneDecimal(value: Double): Double =
        (value * 10.0).toInt() / 10.0
}
