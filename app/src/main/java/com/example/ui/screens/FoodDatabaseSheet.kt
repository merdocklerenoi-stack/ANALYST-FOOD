package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FoodDatabaseItem
import com.example.data.model.MealType
import com.example.ui.components.MacroPill
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.theme.MacroCarbs
import com.example.ui.theme.MacroFat
import com.example.ui.theme.MacroProtein

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodDatabaseSheet(
    foods: List<FoodDatabaseItem>,
    initialMealType: MealType = MealType.LUNCH,
    showMealTypeSelector: Boolean = true,
    onDismiss: () -> Unit,
    onSelectFood: (FoodDatabaseItem, Int, MealType) -> Unit,
    onCreateCustomFood: (FoodDatabaseItem) -> Unit,
    onDeleteCustomFood: (FoodDatabaseItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Tout") }
    var selectedMealType by remember { mutableStateOf(initialMealType) }
    var foodToConfigure by remember { mutableStateOf<FoodDatabaseItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val categories = listOf(
        "Tout",
        "Plat ivoirien / africain",
        "Protéines",
        "Féculents",
        "Légumes & Fruits",
        "Mes ajouts"
    )

    val filteredFoods = remember(foods, searchQuery, selectedCategory) {
        foods.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.name.contains(searchQuery, ignoreCase = true) ||
                item.origin.contains(searchQuery, ignoreCase = true) ||
                item.category.contains(searchQuery, ignoreCase = true)
            val matchesCategory = when (selectedCategory) {
                "Tout" -> true
                "Mes ajouts" -> item.custom
                else -> item.category.equals(selectedCategory, ignoreCase = true)
            }
            matchesQuery && matchesCategory
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Base alimentaire",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Aliments internationaux, ivoiriens et vos ajouts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Créer")
                }
            }

            Spacer(Modifier.height(12.dp))

            if (showMealTypeSelector) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MealType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedMealType == type,
                            onClick = { selectedMealType = type },
                            label = { Text(type.labelFr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandOrangeSoft,
                                selectedLabelColor = BrandOrange
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Rechercher (ex : attiéké, alloco, poulet, riz...)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("food_search_input")
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandOrange,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (filteredFoods.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Aucun aliment trouvé",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ajoutez-le manuellement à la base pour le réutiliser à tout moment.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                        ) {
                            Text("Créer un aliment")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredFoods, key = { it.id }) { food ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { foodToConfigure = food }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = food.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (food.estimated) {
                                            Spacer(Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Info,
                                                contentDescription = "Valeur estimée selon recette",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${food.origin} • ${food.caloriesPer100g} kcal / 100g",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MacroPill("P", "${food.proteinPer100g}g", MacroProtein)
                                        MacroPill("G", "${food.carbsPer100g}g", MacroCarbs)
                                        MacroPill("L", "${food.fatPer100g}g", MacroFat)
                                    }
                                }
                                if (food.custom) {
                                    IconButton(onClick = { onDeleteCustomFood(food) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Supprimer cet aliment personnalisé",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                IconButton(onClick = { foodToConfigure = food }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Ajouter ${food.name}",
                                        tint = BrandOrange
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    foodToConfigure?.let { chosen ->
        PortionConfirmDialog(
            food = chosen,
            onDismiss = { foodToConfigure = null },
            onConfirm = { grams ->
                foodToConfigure = null
                onSelectFood(chosen, grams, selectedMealType)
            }
        )
    }

    if (showCreateDialog) {
        CreateCustomFoodDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { newFood ->
                showCreateDialog = false
                onCreateCustomFood(newFood)
            }
        )
    }
}

@Composable
private fun PortionConfirmDialog(
    food: FoodDatabaseItem,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var gramsText by remember(food) { mutableStateOf(food.defaultServingG.toString()) }
    val grams = gramsText.toIntOrNull()?.coerceIn(1, 3000) ?: food.defaultServingG
    val factor = grams / 100.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(food.name, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Portion suggérée : ${food.servingDescription}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (food.estimated) {
                    Text(
                        text = "Note : les valeurs nutritionnelles peuvent varier selon le mode de préparation et l'ajout d'huile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandOrange
                    )
                }
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { gramsText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Quantité (grammes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Apport estimé : ${(food.caloriesPer100g * factor).toInt()} kcal • " +
                        "P ${(food.proteinPer100g * factor).toInt()}g • " +
                        "G ${(food.carbsPer100g * factor).toInt()}g • " +
                        "L ${(food.fatPer100g * factor).toInt()}g",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(grams) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
            ) {
                Text("Ajouter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun CreateCustomFoodDialog(
    onDismiss: () -> Unit,
    onCreate: (FoodDatabaseItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Plat ivoirien / africain") }
    var origin by remember { mutableStateOf("Côte d'Ivoire") }
    var calories by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("0") }
    var servingG by remember { mutableStateOf("150") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvel aliment (pour 100 g)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Nom de l'aliment") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = origin,
                        onValueChange = { origin = it.take(40) },
                        label = { Text("Origine") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = servingG,
                        onValueChange = { servingG = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Portion (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = calories,
                        onValueChange = { calories = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Kcal / 100g") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it.take(5) },
                        label = { Text("Protéines (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it.take(5) },
                        label = { Text("Glucides (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it.take(5) },
                        label = { Text("Lipides (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = fiber,
                    onValueChange = { fiber = it.take(5) },
                    label = { Text("Fibres (g / 100g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val calVal = calories.toIntOrNull()
                    if (name.isBlank() || calVal == null || calVal > 1200) {
                        errorText = "Nom requis et calories valides (0–1200 kcal)."
                        return@Button
                    }
                    val pVal = protein.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                    val cVal = carbs.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                    val fVal = fat.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                    val fibVal = fiber.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                    val serv = servingG.toIntOrNull()?.coerceIn(1, 2000) ?: 100
                    onCreate(
                        FoodDatabaseItem(
                            name = name.trim(),
                            category = category,
                            origin = origin.ifBlank { "Personnel" },
                            caloriesPer100g = calVal,
                            proteinPer100g = pVal,
                            carbsPer100g = cVal,
                            fatPer100g = fVal,
                            fiberPer100g = fibVal,
                            defaultServingG = serv,
                            servingDescription = "1 portion ($serv g)",
                            estimated = true,
                            custom = true
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
