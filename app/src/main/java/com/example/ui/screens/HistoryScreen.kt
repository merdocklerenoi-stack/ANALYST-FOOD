package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DateKeyUtils
import com.example.data.model.LoggedMeal
import com.example.data.model.MealItemLine
import com.example.data.model.MealType
import com.example.ui.components.AnalystCard
import com.example.ui.components.MacroPill
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.theme.MacroCarbs
import com.example.ui.theme.MacroFat
import com.example.ui.theme.MacroProtein
import com.example.ui.viewmodel.UiState

enum class HistoryPeriod(val labelFr: String, val days: Int) {
    DAY("Jour", 1),
    WEEK("Semaine", 7),
    MONTH("Mois", 30)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    mealsState: UiState<List<LoggedMeal>>,
    onUpdateMeal: (LoggedMeal, String, MealType, List<MealItemLine>) -> Unit,
    onDeleteMeal: (LoggedMeal) -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(HistoryPeriod.WEEK) }
    var mealToEdit by remember { mutableStateOf<LoggedMeal?>(null) }

    val allMeals = (mealsState as? UiState.Success)?.data.orEmpty()
    val allowedKeys = remember(selectedPeriod) {
        DateKeyUtils.lastNDaysKeys(selectedPeriod.days).toSet()
    }
    val filteredMeals = remember(allMeals, allowedKeys) {
        allMeals.filter { it.dateKey in allowedKeys }
    }

    val totalCalories = filteredMeals.sumOf { it.totalCalories }
    val totalProtein = filteredMeals.sumOf { it.totalProteinG }
    val totalCarbs = filteredMeals.sumOf { it.totalCarbsG }
    val totalFat = filteredMeals.sumOf { it.totalFatG }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Journal alimentaire",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistoryPeriod.entries.forEach { period ->
                FilterChip(
                    selected = selectedPeriod == period,
                    onClick = { selectedPeriod = period },
                    label = { Text(period.labelFr) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandOrange,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        AnalystCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = BrandOrangeSoft.copy(alpha = 0.5f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Bilan sur ${selectedPeriod.labelFr.lowercase()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$totalCalories kcal • ${filteredMeals.size} repas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = BrandOrange
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroPill("Protéines", "${totalProtein.toInt()} g", MacroProtein)
                    MacroPill("Glucides", "${totalCarbs.toInt()} g", MacroCarbs)
                    MacroPill("Lipides", "${totalFat.toInt()} g", MacroFat)
                }
            }
        }

        when (mealsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BrandOrange)
                }
            }
            is UiState.Error -> {
                AnalystCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = mealsState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (filteredMeals.isEmpty()) {
                    AnalystCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = BrandOrange
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Aucun repas enregistré sur cette période",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Utilisez le Scanner IA ou la base alimentaire pour démarrer votre suivi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val groupedByDate = filteredMeals.groupBy { it.dateKey }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        groupedByDate.forEach { (dateKey, dayMeals) ->
                            item(key = "header_$dateKey") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (dateKey == DateKeyUtils.todayKey()) "Aujourd'hui" else DateKeyUtils.formatKeyToShortFr(dateKey),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${dayMeals.sumOf { it.totalCalories }} kcal",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandOrange,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            items(dayMeals, key = { it.id }) { meal ->
                                MealSummaryCard(
                                    meal = meal,
                                    onDelete = { onDeleteMeal(meal) },
                                    onClick = { mealToEdit = meal }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    mealToEdit?.let { meal ->
        EditLoggedMealDialog(
            meal = meal,
            onDismiss = { mealToEdit = null },
            onSave = { newName, newType, newItems ->
                mealToEdit = null
                onUpdateMeal(meal, newName, newType, newItems)
            },
            onDelete = {
                mealToEdit = null
                onDeleteMeal(meal)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditLoggedMealDialog(
    meal: LoggedMeal,
    onDismiss: () -> Unit,
    onSave: (String, MealType, List<MealItemLine>) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember(meal) { mutableStateOf(meal.name) }
    var mealType by remember(meal) { mutableStateOf(meal.mealTypeEnum()) }
    var scalePercent by remember(meal) { mutableStateOf(100) }
    val baseItems = remember(meal) { meal.parsedItems() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier le repas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Nom du repas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealType.entries.forEach { type ->
                        FilterChip(
                            selected = mealType == type,
                            onClick = { mealType = type },
                            label = { Text(type.labelFr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandOrangeSoft,
                                selectedLabelColor = BrandOrange
                            )
                        )
                    }
                }
                Text(
                    text = "Ajuster la portion globale : $scalePercent%",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(75, 100, 125, 150).forEach { pct ->
                        OutlinedButton(
                            onClick = { scalePercent = pct },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("$pct%")
                        }
                    }
                }
                if (!meal.confidenceNote.isNullOrBlank()) {
                    Text(
                        text = meal.confidenceNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val factor = scalePercent / 100.0
                    val adjusted = baseItems.map { line ->
                        line.copy(
                            grams = (line.grams * factor).toInt().coerceAtLeast(1),
                            calories = (line.calories * factor).toInt().coerceAtLeast(0),
                            proteinG = ((line.proteinG * factor) * 10).toInt() / 10.0,
                            carbsG = ((line.carbsG * factor) * 10).toInt() / 10.0,
                            fatG = ((line.fatG * factor) * 10).toInt() / 10.0,
                            fiberG = ((line.fiberG * factor) * 10).toInt() / 10.0
                        )
                    }.ifEmpty {
                        listOf(
                            MealItemLine(
                                name = name.ifBlank { meal.name },
                                grams = 200,
                                calories = (meal.totalCalories * factor).toInt(),
                                proteinG = meal.totalProteinG * factor,
                                carbsG = meal.totalCarbsG * factor,
                                fatG = meal.totalFatG * factor,
                                fiberG = meal.totalFiberG * factor
                            )
                        )
                    }
                    onSave(name.ifBlank { meal.name }, mealType, adjusted)
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) {
                    Text("Fermer")
                }
            }
        }
    )
}
