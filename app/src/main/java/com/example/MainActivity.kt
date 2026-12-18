package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.AiNutritionRepository
import com.example.data.repository.NutritionRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutUser
import com.example.notifications.ReminderChannels
import com.example.notifications.ReminderScheduler
import com.example.security.configureAppCheck
import com.example.ui.components.AnalystCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RecipesScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.theme.AnalystFoodTheme
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.viewmodel.AnalystFoodViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class AppDestination(
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, "nav_tab_home"),
    HISTORY(R.string.nav_history, Icons.Rounded.History, "nav_tab_history"),
    SCANNER(R.string.nav_scanner, Icons.Rounded.CameraAlt, "nav_tab_scanner"),
    RECIPES(R.string.nav_recipes, Icons.Rounded.RestaurantMenu, "nav_tab_recipes"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, "nav_tab_profile")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        ReminderChannels.ensureChannels(this)
        enableEdgeToEdge()
        setContent {
            AnalystFoodTheme {
                AnalystFoodRoot()
            }
        }
    }
}

@Composable
private fun AnalystFoodRoot() {
    val authStateFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authStateFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: AnalystFoodViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                            ?: error("Application context missing")
                        AnalystFoodViewModel(
                            repository = NutritionRepository(app),
                            aiRepository = AiNutritionRepository(),
                            currentUserId = user.uid
                        )
                    }
                }
            )
            AuthenticatedAppGate(viewModel = viewModel)
        }
    }
}

@Composable
private fun AuthenticatedAppGate(viewModel: AnalystFoodViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val userAccountState by viewModel.userAccountState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val mealsState by viewModel.mealsState.collectAsStateWithLifecycle()
    val dailyStatsState by viewModel.dailyStatsState.collectAsStateWithLifecycle()
    val weightHistoryState by viewModel.weightHistoryState.collectAsStateWithLifecycle()
    val foodCatalog by viewModel.foodCatalog.collectAsStateWithLifecycle()
    val userRecipes by viewModel.userRecipes.collectAsStateWithLifecycle()
    val notificationPrefs by viewModel.notificationPrefs.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val recipeAiState by viewModel.recipeAiState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    LaunchedEffect(notificationPrefs) {
        notificationPrefs?.let { prefs ->
            ReminderScheduler.syncReminders(context, prefs)
        }
    }

    when (val profileState = userProfileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = BrandOrange)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Chargement de votre espace nutrition...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                AnalystCard(modifier = Modifier.widthIn(max = 460.dp)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Connexion interrompue",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = profileState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { signOutUser(credentialManager, scope) },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                        ) {
                            Text("Se reconnecter")
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = profileState.data
            if (profile == null || !profile.onboardingCompleted) {
                OnboardingScreen(
                    userId = viewModel.currentUserId,
                    initialProfile = profile,
                    isSaving = isSaving,
                    isEditingExisting = false,
                    onSaveProfile = { updated ->
                        viewModel.saveProfile(updated, logInitialWeight = true)
                    }
                )
            } else {
                val account = (userAccountState as? UiState.Success)?.data
                val snackbarHostState = remember { SnackbarHostState() }
                var currentTab by rememberSaveable { mutableStateOf(AppDestination.HOME) }

                LaunchedEffect(statusMessage) {
                    val msg = statusMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearStatusMessage()
                    }
                }

                BackHandler(enabled = currentTab != AppDestination.HOME) {
                    currentTab = AppDestination.HOME
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    val useNavigationRail = maxWidth >= 840.dp

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (!useNavigationRail) {
                                AnalystBottomNavigationBar(
                                    currentTab = currentTab,
                                    onSelectTab = { currentTab = it }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavigationRail) {
                                AnalystNavigationRail(
                                    currentTab = currentTab,
                                    onSelectTab = { currentTab = it }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 760.dp)
                                        .fillMaxSize()
                                ) {
                                    when (currentTab) {
                                        AppDestination.HOME -> HomeDashboardScreen(
                                            userAccount = account,
                                            userProfile = profile,
                                            mealsState = mealsState,
                                            dailyStatsState = dailyStatsState,
                                            foodCatalog = foodCatalog,
                                            onNavigateToScanner = { currentTab = AppDestination.SCANNER },
                                            onQuickAddFood = { food, grams, mealType ->
                                                viewModel.logQuickFoodMeal(
                                                    food = food,
                                                    grams = grams,
                                                    mealType = mealType,
                                                    calorieTarget = profile.dailyCalorieTarget
                                                )
                                            },
                                            onCreateCustomFood = { viewModel.addCustomFood(it) },
                                            onDeleteCustomFood = { viewModel.deleteCustomFood(it) },
                                            onDeleteMeal = { meal ->
                                                viewModel.deleteMeal(meal, profile.dailyCalorieTarget)
                                            },
                                            onAddWater = { delta ->
                                                viewModel.addWaterIntake(delta, profile.dailyCalorieTarget)
                                            }
                                        )

                                        AppDestination.HISTORY -> HistoryScreen(
                                            mealsState = mealsState,
                                            onUpdateMeal = { meal, newName, newType, newItems ->
                                                viewModel.updateMeal(
                                                    meal = meal,
                                                    newName = newName,
                                                    newMealType = newType,
                                                    newItems = newItems,
                                                    calorieTarget = profile.dailyCalorieTarget
                                                )
                                            },
                                            onDeleteMeal = { meal ->
                                                viewModel.deleteMeal(meal, profile.dailyCalorieTarget)
                                            }
                                        )

                                        AppDestination.SCANNER -> ScannerScreen(
                                            scannerState = scannerState,
                                            userAccount = account,
                                            foodCatalog = foodCatalog,
                                            calorieTarget = profile.dailyCalorieTarget,
                                            isSaving = isSaving,
                                            onAnalyzeBitmap = { bmp, hint ->
                                                viewModel.analyzeBitmap(context, bmp, account, hint)
                                            },
                                            onRetryLastAnalysis = { hint ->
                                                viewModel.retryLastAnalysis(context, account, hint)
                                            },
                                            onUpdateTitle = viewModel::updateScannedTitle,
                                            onUpdateMealType = viewModel::updateScannedMealType,
                                            onUpdateItemGrams = viewModel::updateScannedItemGrams,
                                            onUpdateItemName = viewModel::updateScannedItemName,
                                            onRemoveItem = viewModel::removeScannedItem,
                                            onAddItemToScan = viewModel::addItemToScannedMeal,
                                            onConfirmSave = {
                                                viewModel.confirmAndSaveScannedMeal(profile.dailyCalorieTarget) {
                                                    currentTab = AppDestination.HOME
                                                }
                                            },
                                            onResetScanner = viewModel::resetScanner,
                                            onCreateCustomFood = { viewModel.addCustomFood(it) },
                                            onDeleteCustomFood = { viewModel.deleteCustomFood(it) }
                                        )

                                        AppDestination.RECIPES -> RecipesScreen(
                                            savedRecipes = userRecipes,
                                            recipeAiState = recipeAiState,
                                            onGenerateRecipe = { cat, african, veg, highProt, lowCal, custom ->
                                                viewModel.generateSmartRecipe(
                                                    profile = profile,
                                                    preferredCategory = cat,
                                                    african = african,
                                                    vegetarian = veg,
                                                    highProtein = highProt,
                                                    lowCalorie = lowCal,
                                                    customRequest = custom
                                                )
                                            },
                                            onSaveRecipe = viewModel::saveRecipeToFavorites,
                                            onDeleteRecipe = viewModel::deleteSavedRecipe,
                                            onLogRecipeAsMeal = { recipe ->
                                                viewModel.logRecipeAsMeal(recipe, profile.dailyCalorieTarget)
                                            },
                                            onDismissGenerated = viewModel::dismissGeneratedRecipe
                                        )

                                        AppDestination.PROFILE -> ProfileScreen(
                                            userAccount = account,
                                            userProfile = profile,
                                            dailyStatsState = dailyStatsState,
                                            weightHistoryState = weightHistoryState,
                                            notificationPrefs = notificationPrefs,
                                            isSaving = isSaving,
                                            onSaveProfile = { updated ->
                                                viewModel.saveProfile(updated, logInitialWeight = false)
                                            },
                                            onUpdateName = viewModel::updateUserName,
                                            onLogWeight = viewModel::logWeight,
                                            onSaveNotificationPrefs = viewModel::saveNotificationPreferences,
                                            onSignOut = { signOutUser(credentialManager, scope) },
                                            onDeleteAccount = {
                                                viewModel.deleteAccountAndData {
                                                    signOutUser(credentialManager, scope)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalystBottomNavigationBar(
    currentTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit
) {
    Surface(
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            AppDestination.entries.forEach { destination ->
                val selected = currentTab == destination
                val label = stringResource(destination.labelRes)
                val isScanner = destination == AppDestination.SCANNER

                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(destination) },
                    modifier = Modifier.testTag(destination.testTag),
                    icon = {
                        if (isScanner) {
                            Surface(
                                shape = CircleShape,
                                color = if (selected) BrandOrange else BrandOrangeSoft,
                                shadowElevation = if (selected) 4.dp else 1.dp,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = label,
                                        tint = if (selected) Color.White else BrandOrange,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        } else {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = label
                            )
                        }
                    },
                    label = {
                        Text(
                            text = if (isScanner) "Scanner" else label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (selected || isScanner) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = BrandOrange,
                        selectedTextColor = BrandOrange,
                        indicatorColor = if (isScanner) Color.Transparent else BrandOrangeSoft,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
private fun AnalystNavigationRail(
    currentTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Spacer(Modifier.height(12.dp))
        AppDestination.entries.forEach { destination ->
            val selected = currentTab == destination
            val label = stringResource(destination.labelRes)
            val isScanner = destination == AppDestination.SCANNER

            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(destination) },
                modifier = Modifier.testTag(destination.testTag),
                icon = {
                    if (isScanner) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) BrandOrange else BrandOrangeSoft,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = label,
                                    tint = if (selected) Color.White else BrandOrange
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = label
                        )
                    }
                },
                label = {
                    Text(
                        text = if (isScanner) "Scanner" else label,
                        maxLines = 1
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = BrandOrange,
                    selectedTextColor = BrandOrange,
                    indicatorColor = BrandOrangeSoft
                )
            )
        }
    }
}
