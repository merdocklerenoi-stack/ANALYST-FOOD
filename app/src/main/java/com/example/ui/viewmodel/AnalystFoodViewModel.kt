package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CuratedNutritionCatalog
import com.example.data.model.AiMealAnalysis
import com.example.data.model.DateKeyUtils
import com.example.data.model.DetectedFoodItem
import com.example.data.model.FoodDatabaseItem
import com.example.data.model.LoggedMeal
import com.example.data.model.MealItemLine
import com.example.data.model.MealType
import com.example.data.model.NotificationPreferences
import com.example.data.model.RecipeRecord
import com.example.data.model.ScanConfidence
import com.example.data.model.UserAccount
import com.example.data.model.UserProfile
import com.example.data.model.WeightEntry
import com.example.data.model.DailyStatistic
import com.example.data.repository.AiNutritionRepository
import com.example.data.repository.NutritionRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ScannerUiState {
    data object Idle : ScannerUiState
    data class Analyzing(val localPhotoUri: String?) : ScannerUiState
    data class Ready(
        val analysis: AiMealAnalysis,
        val localPhotoUri: String?,
        val editableTitle: String,
        val selectedMealType: MealType,
        val editableItems: List<DetectedFoodItem>
    ) : ScannerUiState
    data class Error(val message: String, val localPhotoUri: String?) : ScannerUiState
}

sealed interface RecipeAiUiState {
    data object Idle : RecipeAiUiState
    data object Generating : RecipeAiUiState
    data class Generated(val recipe: RecipeRecord) : RecipeAiUiState
    data class Error(val message: String) : RecipeAiUiState
}

class AnalystFoodViewModel(
    private val repository: NutritionRepository,
    private val aiRepository: AiNutritionRepository,
    val currentUserId: String
) : ViewModel() {

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _scannerState = MutableStateFlow<ScannerUiState>(ScannerUiState.Idle)
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _recipeAiState = MutableStateFlow<RecipeAiUiState>(RecipeAiUiState.Idle)
    val recipeAiState: StateFlow<RecipeAiUiState> = _recipeAiState.asStateFlow()

    private var lastAnalyzedBitmap: Bitmap? = null
    private var lastPhotoUri: String? = null

    val userAccountState: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId)
            .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
            .catch { emit(UiState.Error(unwrapErrorMessage(it, "Impossible de charger le compte."))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { emit(UiState.Error(unwrapErrorMessage(it, "Impossible de charger votre profil."))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val mealsState: StateFlow<UiState<List<LoggedMeal>>> =
        repository.observeMeals(currentUserId)
            .map<List<LoggedMeal>, UiState<List<LoggedMeal>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(unwrapErrorMessage(it, "Impossible de charger vos repas."))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val dailyStatsState: StateFlow<UiState<List<DailyStatistic>>> =
        repository.observeDailyStatistics(currentUserId)
            .map<List<DailyStatistic>, UiState<List<DailyStatistic>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(unwrapErrorMessage(it, "Impossible de charger vos statistiques."))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val weightHistoryState: StateFlow<UiState<List<WeightEntry>>> =
        repository.observeWeightHistory(currentUserId)
            .map<List<WeightEntry>, UiState<List<WeightEntry>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(unwrapErrorMessage(it, "Impossible de charger votre historique de poids."))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val foodCatalog: StateFlow<List<FoodDatabaseItem>> =
        repository.observeFoodCatalog(currentUserId)
            .catch { emit(CuratedNutritionCatalog.systemFoods) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CuratedNutritionCatalog.systemFoods)

    val userRecipes: StateFlow<List<RecipeRecord>> =
        repository.observeUserRecipes(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notificationPrefs: StateFlow<NotificationPreferences?> =
        repository.observeNotificationPreferences(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        viewModelScope.launch {
            try {
                repository.ensureLocalCatalogSeeded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Local catalog seed warning", e)
            }
            val res = repository.ensureUserInitialized(currentUserId)
            if (res.isFailure) {
                _initError.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Erreur de synchronisation initiale."
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveProfile(profile: UserProfile, logInitialWeight: Boolean, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveUserProfile(profile, logInitialWeight)
            _isSaving.value = false
            if (res.isSuccess) {
                _statusMessage.value = "Profil et objectifs enregistrés."
                onSuccess()
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Impossible d'enregistrer le profil."
            }
        }
    }

    fun updateUserName(firstName: String, lastName: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateAccountName(currentUserId, firstName, lastName)
            _isSaving.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Nom mis à jour."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Échec de la mise à jour."
            }
        }
    }

    fun addWaterIntake(deltaMl: Int, calorieTarget: Int) {
        viewModelScope.launch {
            val res = repository.addWaterIntake(DateKeyUtils.todayKey(), deltaMl, calorieTarget)
            if (res.isFailure) {
                _statusMessage.value = "Impossible d'enregistrer l'hydratation."
            }
        }
    }

    fun logQuickFoodMeal(
        food: FoodDatabaseItem,
        grams: Int,
        mealType: MealType,
        calorieTarget: Int
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val ratio = grams.coerceIn(1, 3000) / 100.0
            val itemLine = MealItemLine(
                name = food.name,
                grams = grams.coerceIn(1, 3000),
                calories = (food.caloriesPer100g * ratio).toInt(),
                proteinG = roundOne(food.proteinPer100g * ratio),
                carbsG = roundOne(food.carbsPer100g * ratio),
                fatG = roundOne(food.fatPer100g * ratio),
                fiberG = roundOne(food.fiberPer100g * ratio)
            )
            val res = repository.logMeal(
                name = food.name,
                mealType = mealType,
                items = listOf(itemLine),
                calorieTarget = calorieTarget
            )
            _isSaving.value = false
            _statusMessage.value = if (res.isSuccess) {
                "${food.name} ajouté à ${mealType.labelFr}."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Erreur lors de l'ajout."
            }
        }
    }

    fun logRecipeAsMeal(recipe: RecipeRecord, calorieTarget: Int) {
        viewModelScope.launch {
            _isSaving.value = true
            val itemLine = MealItemLine(
                name = recipe.title,
                grams = 300,
                calories = recipe.calories,
                proteinG = recipe.proteinG,
                carbsG = recipe.carbsG,
                fatG = recipe.fatG,
                fiberG = 4.0
            )
            val res = repository.logMeal(
                name = recipe.title,
                mealType = recipe.categoryEnum(),
                items = listOf(itemLine),
                confidenceNote = "Valeurs nutritionnelles estimées d'après la recette.",
                calorieTarget = calorieTarget
            )
            _isSaving.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Recette ajoutée au journal du jour."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Erreur lors de l'enregistrement."
            }
        }
    }

    fun updateMeal(
        meal: LoggedMeal,
        newName: String,
        newMealType: MealType,
        newItems: List<MealItemLine>,
        calorieTarget: Int
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateMeal(meal, newName, newMealType, newItems, calorieTarget)
            _isSaving.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Repas modifié."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Impossible de modifier le repas."
            }
        }
    }

    fun deleteMeal(meal: LoggedMeal, calorieTarget: Int) {
        viewModelScope.launch {
            val res = repository.deleteMeal(meal, calorieTarget)
            _statusMessage.value = if (res.isSuccess) {
                "Repas supprimé."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Erreur lors de la suppression."
            }
        }
    }

    fun addCustomFood(food: FoodDatabaseItem) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addCustomFood(food)
            _isSaving.value = false
            _statusMessage.value = if (res.isSuccess) {
                "${food.name} ajouté à votre base."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Erreur lors de la création."
            }
        }
    }

    fun deleteCustomFood(food: FoodDatabaseItem) {
        viewModelScope.launch {
            val res = repository.deleteCustomFood(food)
            if (res.isFailure) {
                _statusMessage.value = "Suppression impossible."
            }
        }
    }

    fun logWeight(weightKg: Double, note: String?) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.logWeightEntry(weightKg, note, updateProfileWeight = true)
            _isSaving.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Poids enregistré ($weightKg kg)."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Impossible d'enregistrer le poids."
            }
        }
    }

    fun saveNotificationPreferences(prefs: NotificationPreferences) {
        viewModelScope.launch {
            val res = repository.saveNotificationPreferences(prefs)
            if (res.isFailure) {
                _statusMessage.value = "Impossible d'enregistrer vos préférences."
            }
        }
    }

    // --- AI Food Scanner ---

    fun analyzeBitmap(
        context: Context,
        bitmap: Bitmap,
        account: UserAccount?,
        userHint: String = ""
    ) {
        val today = DateKeyUtils.todayKey()
        val usedToday = if (account?.aiScansDateKey == today) account.aiScansUsedToday else 0
        val limit = account?.dailyScanLimit ?: 5
        if (usedToday >= limit) {
            _scannerState.value = ScannerUiState.Error(
                message = "Limite quotidienne atteinte ($limit/$limit scans IA gratuits aujourd'hui). Ajoutez un aliment manuellement ou passez à Premium prochainement.",
                localPhotoUri = null
            )
            return
        }

        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                persistMealBitmap(context, bitmap)
            }
            lastAnalyzedBitmap = bitmap
            lastPhotoUri = savedPath
            _scannerState.value = ScannerUiState.Analyzing(savedPath)

            val result = aiRepository.analyzeMealPhoto(bitmap, userHint)
            if (result.isSuccess) {
                val analysis = result.getOrThrow()
                repository.incrementScanCounterOnly()
                _scannerState.value = ScannerUiState.Ready(
                    analysis = analysis,
                    localPhotoUri = savedPath,
                    editableTitle = analysis.suggestedMealTitle,
                    selectedMealType = analysis.mealType,
                    editableItems = analysis.items
                )
            } else {
                _scannerState.value = ScannerUiState.Error(
                    message = result.exceptionOrNull()?.localizedMessage
                        ?: "Erreur lors de l'analyse IA.",
                    localPhotoUri = savedPath
                )
            }
        }
    }

    fun retryLastAnalysis(context: Context, account: UserAccount?, userHint: String = "") {
        val bmp = lastAnalyzedBitmap ?: return
        analyzeBitmap(context, bmp, account, userHint)
    }

    fun updateScannedTitle(newTitle: String) {
        val current = _scannerState.value as? ScannerUiState.Ready ?: return
        _scannerState.value = current.copy(editableTitle = newTitle)
    }

    fun updateScannedMealType(type: MealType) {
        val current = _scannerState.value as? ScannerUiState.Ready ?: return
        _scannerState.value = current.copy(selectedMealType = type)
    }

    fun updateScannedItemGrams(itemId: String, newGrams: Int) {
        val current = _scannerState.value as? ScannerUiState.Ready ?: return
        val updated = current.editableItems.map { item ->
            if (item.id == itemId) item.scaledToGrams(newGrams) else item
        }
        _scannerState.value = current.copy(editableItems = updated)
    }

    fun updateScannedItemName(itemId: String, newName: String) {
        val current = _scannerState.value as? ScannerUiState.Ready ?: return
        val updated = current.editableItems.map { item ->
            if (item.id == itemId) item.copy(name = newName) else item
        }
        _scannerState.value = current.copy(editableItems = updated)
    }

    fun removeScannedItem(itemId: String) {
        val current = _scannerState.value as? ScannerUiState.Ready ?: return
        _scannerState.value = current.copy(
            editableItems = current.editableItems.filterNot { it.id == itemId }
        )
    }

    fun addItemToScannedMeal(item: DetectedFoodItem) {
        val current = _scannerState.value as? ScannerUiState.Ready ?: return
        _scannerState.value = current.copy(
            editableItems = current.editableItems + item
        )
    }

    fun confirmAndSaveScannedMeal(calorieTarget: Int, onSaved: () -> Unit) {
        val current = _scannerState.value as? ScannerUiState.Ready ?: return
        if (current.editableItems.isEmpty()) {
            _statusMessage.value = "Ajoutez au moins un aliment avant d'enregistrer."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val lines = current.editableItems.map { it.toMealItemLine() }
            val mealRes = repository.logMeal(
                name = current.editableTitle.ifBlank { current.selectedMealType.labelFr },
                mealType = current.selectedMealType,
                items = lines,
                localPhotoUri = current.localPhotoUri,
                confidenceNote = "${current.analysis.overallConfidence.labelFr} — ${current.analysis.uncertaintyNotes}",
                calorieTarget = calorieTarget
            )
            if (mealRes.isSuccess) {
                val mealId = mealRes.getOrNull()
                repository.recordAiScanUsageAndAudit(
                    mealId = mealId,
                    confidence = current.analysis.overallConfidence,
                    uncertaintyNotes = current.analysis.uncertaintyNotes,
                    detectedItemsCount = lines.size,
                    estimatedCalories = lines.sumOf { it.calories },
                    modelUsed = current.analysis.modelUsed
                )
                _isSaving.value = false
                _scannerState.value = ScannerUiState.Idle
                lastAnalyzedBitmap = null
                _statusMessage.value = "Repas enregistré dans votre journal !"
                onSaved()
            } else {
                _isSaving.value = false
                _statusMessage.value = mealRes.exceptionOrNull()?.localizedMessage
                    ?: "Impossible d'enregistrer le repas."
            }
        }
    }

    fun resetScanner() {
        _scannerState.value = ScannerUiState.Idle
        lastAnalyzedBitmap = null
        lastPhotoUri = null
    }

    // --- Smart Recipes ---

    fun generateSmartRecipe(
        profile: UserProfile?,
        preferredCategory: MealType?,
        african: Boolean,
        vegetarian: Boolean,
        highProtein: Boolean,
        lowCalorie: Boolean,
        customRequest: String
    ) {
        viewModelScope.launch {
            _recipeAiState.value = RecipeAiUiState.Generating
            val res = aiRepository.generatePersonalizedRecipe(
                profile = profile,
                userId = currentUserId,
                preferredCategory = preferredCategory,
                african = african,
                vegetarian = vegetarian,
                highProtein = highProtein,
                lowCalorie = lowCalorie,
                customRequest = customRequest
            )
            _recipeAiState.value = if (res.isSuccess) {
                RecipeAiUiState.Generated(res.getOrThrow())
            } else {
                RecipeAiUiState.Error(
                    res.exceptionOrNull()?.localizedMessage ?: "Erreur lors de la génération."
                )
            }
        }
    }

    fun saveRecipeToFavorites(recipe: RecipeRecord) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveRecipe(recipe)
            _isSaving.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Recette enregistrée dans vos favoris."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Impossible d'enregistrer la recette."
            }
        }
    }

    fun deleteSavedRecipe(recipe: RecipeRecord) {
        viewModelScope.launch {
            val res = repository.deleteRecipe(recipe)
            if (res.isFailure) {
                _statusMessage.value = "Suppression impossible."
            }
        }
    }

    fun dismissGeneratedRecipe() {
        _recipeAiState.value = RecipeAiUiState.Idle
    }

    fun deleteAccountAndData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteAllUserDataAndAccount()
            _isSaving.value = false
            if (res.isSuccess) {
                onDeleted()
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Impossible de supprimer le compte. Reconnectez-vous récemment puis réessayez."
            }
        }
    }

    private fun persistMealBitmap(context: Context, bitmap: Bitmap): String? {
        return try {
            val dir = File(context.filesDir, "meal_photos").apply { mkdirs() }
            val file = File(dir, "meal_${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            Log.w(TAG, "Could not save meal photo locally", e)
            null
        }
    }

    private fun unwrapErrorMessage(error: Throwable, fallback: String): String {
        val firestoreErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreErr == null && error is CancellationException) {
            throw error
        }
        return (firestoreErr ?: error).localizedMessage ?: fallback
    }

    private fun roundOne(value: Double): Double = (value * 10.0).toInt() / 10.0

    private companion object {
        const val TAG = "AnalystFoodVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
