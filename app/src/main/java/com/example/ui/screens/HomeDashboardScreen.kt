package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DailyStatistic
import com.example.data.model.DateKeyUtils
import com.example.data.model.FoodDatabaseItem
import com.example.data.model.LoggedMeal
import com.example.data.model.MealType
import com.example.data.model.UserAccount
import com.example.data.model.UserProfile
import com.example.ui.components.AnalystCard
import com.example.ui.components.CalorieProgressRing
import com.example.ui.components.MacroPill
import com.example.ui.components.MacroProgressColumn
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.theme.HydrationBlue
import com.example.ui.theme.MacroCarbs
import com.example.ui.theme.MacroFat
import com.example.ui.theme.MacroProtein
import com.example.ui.viewmodel.UiState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    userAccount: UserAccount?,
    userProfile: UserProfile?,
    mealsState: UiState<List<LoggedMeal>>,
    dailyStatsState: UiState<List<DailyStatistic>>,
    foodCatalog: List<FoodDatabaseItem>,
    onNavigateToScanner: () -> Unit,
    onQuickAddFood: (FoodDatabaseItem, Int, MealType) -> Unit,
    onCreateCustomFood: (FoodDatabaseItem) -> Unit,
    onDeleteCustomFood: (FoodDatabaseItem) -> Unit,
    onDeleteMeal: (LoggedMeal) -> Unit,
    onAddWater: (Int) -> Unit
) {
    val todayKey = DateKeyUtils.todayKey()
    var showFoodDbSheet by remember { mutableStateOf(false) }
    var sheetInitialMealType by remember { mutableStateOf(MealType.LUNCH) }

    val targetCalories = userProfile?.dailyCalorieTarget ?: 2000
    val targetProtein = userProfile?.proteinTargetG ?: 120
    val targetCarbs = userProfile?.carbsTargetG ?: 220
    val targetFat = userProfile?.fatTargetG ?: 65
    val targetWater = userProfile?.waterTargetMl ?: 2200

    val allMeals = (mealsState as? UiState.Success)?.data.orEmpty()
    val todayMeals = remember(allMeals, todayKey) {
        allMeals.filter { it.dateKey == todayKey }
    }
    val todayStat = ((dailyStatsState as? UiState.Success)?.data.orEmpty())
        .firstOrNull { it.dateKey == todayKey }

    val consumedCalories = todayMeals.sumOf { it.totalCalories }
    val consumedProtein = todayMeals.sumOf { it.totalProteinG }
    val consumedCarbs = todayMeals.sumOf { it.totalCarbsG }
    val consumedFat = todayMeals.sumOf { it.totalFatG }
    val waterMl = todayStat?.waterMl ?: 0

    val greetingName = userAccount?.firstName?.takeIf { it.isNotBlank() }
        ?: userAccount?.displayName?.takeIf { it.isNotBlank() }
        ?: "Bonjour"

    val usedScans = if (userAccount?.aiScansDateKey == todayKey) userAccount.aiScansUsedToday else 0
    val maxScans = userAccount?.dailyScanLimit ?: 5

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Greeting + Date Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DateKeyUtils.formatTodayHeader(),
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandOrange,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Bonjour $greetingName",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = BrandOrangeSoft
            ) {
                Text(
                    text = "${(maxScans - usedScans).coerceAtLeast(0)} scans IA",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandOrange,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Calorie Ring & Macro Summary Card
        AnalystCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CalorieProgressRing(
                    consumed = consumedCalories,
                    target = targetCalories
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MacroProgressColumn(
                        label = "Protéines",
                        consumedG = consumedProtein,
                        targetG = targetProtein,
                        accentColor = MacroProtein,
                        modifier = Modifier.weight(1f)
                    )
                    MacroProgressColumn(
                        label = "Glucides",
                        consumedG = consumedCarbs,
                        targetG = targetCarbs,
                        accentColor = MacroCarbs,
                        modifier = Modifier.weight(1f)
                    )
                    MacroProgressColumn(
                        label = "Lipides",
                        consumedG = consumedFat,
                        targetG = targetFat,
                        accentColor = MacroFat,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onNavigateToScanner,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("dashboard_scan_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandOrange,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Scanner IA", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = {
                    sheetInitialMealType = MealType.LUNCH
                    showFoodDbSheet = true
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("dashboard_add_food_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ajouter aliment")
            }
        }

        // Hydration Tracker Card
        AnalystCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = HydrationBlue.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.LocalDrink,
                            contentDescription = "Hydratation",
                            tint = HydrationBlue
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Hydratation",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$waterMl / $targetWater ml",
                            style = MaterialTheme.typography.labelMedium,
                            color = HydrationBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (waterMl.toFloat() / targetWater.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = HydrationBlue,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(
                    onClick = { onAddWater(250) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_water_button")
                ) {
                    Text("+250 ml")
                }
            }
        }

        // Today's Meals Grouped by Category
        Text(
            text = "Repas d'aujourd'hui",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        when (mealsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = BrandOrange)
                }
            }

            is UiState.Error -> {
                AnalystCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = mealsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            is UiState.Success -> {
                MealType.entries.forEach { type ->
                    val mealsForType = todayMeals.filter { it.mealTypeEnum() == type }
                    val typeCalories = mealsForType.sumOf { it.totalCalories }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = type.labelFr,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (typeCalories > 0) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "$typeCalories kcal",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandOrange,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    sheetInitialMealType = type
                                    showFoodDbSheet = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Ajouter à ${type.labelFr}",
                                    tint = BrandOrange
                                )
                            }
                        }

                        if (mealsForType.isEmpty()) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        sheetInitialMealType = type
                                        showFoodDbSheet = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restaurant,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Aucun aliment enregistré • Appuyez pour ajouter",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            mealsForType.forEach { meal ->
                                MealSummaryCard(
                                    meal = meal,
                                    onDelete = { onDeleteMeal(meal) }
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showFoodDbSheet) {
        FoodDatabaseSheet(
            foods = foodCatalog,
            initialMealType = sheetInitialMealType,
            showMealTypeSelector = true,
            onDismiss = { showFoodDbSheet = false },
            onSelectFood = { food, grams, mealType ->
                showFoodDbSheet = false
                onQuickAddFood(food, grams, mealType)
            },
            onCreateCustomFood = onCreateCustomFood,
            onDeleteCustomFood = onDeleteCustomFood
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealSummaryCard(
    meal: LoggedMeal,
    onDelete: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    AnalystCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val photoFile = meal.localPhotoUri?.let { File(it) }?.takeIf { it.exists() }
            if (photoFile != null) {
                AsyncImage(
                    model = photoFile,
                    contentDescription = meal.name,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(MaterialTheme.shapes.small),
                    contentScale = ContentScale.Crop
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_scanner_guide),
                    contentDescription = meal.name,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(MaterialTheme.shapes.small),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = meal.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = meal.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${meal.totalCalories} kcal • ${meal.mealTypeEnum().labelFr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandOrange,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MacroPill("P", "${meal.totalProteinG.toInt()}g", MacroProtein)
                    MacroPill("G", "${meal.totalCarbsG.toInt()}g", MacroCarbs)
                    MacroPill("L", "${meal.totalFatG.toInt()}g", MacroFat)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Supprimer ${meal.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
