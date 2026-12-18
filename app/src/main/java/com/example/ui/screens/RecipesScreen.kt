package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.local.CuratedNutritionCatalog
import com.example.data.model.MealType
import com.example.data.model.RecipeRecord
import com.example.ui.components.AnalystCard
import com.example.ui.components.MacroPill
import com.example.ui.components.resolveRecipeDrawable
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.theme.MacroCarbs
import com.example.ui.theme.MacroFat
import com.example.ui.theme.MacroProtein
import com.example.ui.viewmodel.RecipeAiUiState

enum class RecipeFilter(val labelFr: String) {
    ALL("Toutes"),
    BREAKFAST("Petit-déjeuner"),
    LUNCH("Déjeuner"),
    DINNER("Dîner"),
    SNACK("Collation"),
    AFRICAN("Recettes africaines"),
    VEGETARIAN("Végétariennes"),
    HIGH_PROTEIN("Riches en protéines"),
    LOW_CALORIE("Faibles en calories")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecipesScreen(
    savedRecipes: List<RecipeRecord>,
    recipeAiState: RecipeAiUiState,
    onGenerateRecipe: (MealType?, Boolean, Boolean, Boolean, Boolean, String) -> Unit,
    onSaveRecipe: (RecipeRecord) -> Unit,
    onDeleteRecipe: (RecipeRecord) -> Unit,
    onLogRecipeAsMeal: (RecipeRecord) -> Unit,
    onDismissGenerated: () -> Unit
) {
    var activeFilters by remember { mutableStateOf(setOf(RecipeFilter.ALL)) }
    var customCraving by remember { mutableStateOf("") }
    var selectedRecipe by remember { mutableStateOf<RecipeRecord?>(null) }

    val allRecipes = remember(savedRecipes) {
        savedRecipes + CuratedNutritionCatalog.curatedRecipes
    }

    val filteredRecipes = remember(allRecipes, activeFilters) {
        if (RecipeFilter.ALL in activeFilters || activeFilters.isEmpty()) {
            allRecipes
        } else {
            allRecipes.filter { r ->
                activeFilters.all { f ->
                    when (f) {
                        RecipeFilter.ALL -> true
                        RecipeFilter.BREAKFAST -> r.categoryEnum() == MealType.BREAKFAST
                        RecipeFilter.LUNCH -> r.categoryEnum() == MealType.LUNCH
                        RecipeFilter.DINNER -> r.categoryEnum() == MealType.DINNER
                        RecipeFilter.SNACK -> r.categoryEnum() == MealType.SNACK
                        RecipeFilter.AFRICAN -> r.african
                        RecipeFilter.VEGETARIAN -> r.vegetarian
                        RecipeFilter.HIGH_PROTEIN -> r.highProtein
                        RecipeFilter.LOW_CALORIE -> r.lowCalorie
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Recettes intelligentes",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Adaptées à vos objectifs nutritionnels",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecipeFilter.entries.forEach { filter ->
                    val selected = filter in activeFilters
                    FilterChip(
                        selected = selected,
                        onClick = {
                            activeFilters = if (filter == RecipeFilter.ALL) {
                                setOf(RecipeFilter.ALL)
                            } else {
                                val next = (activeFilters - RecipeFilter.ALL).toMutableSet()
                                if (selected) next.remove(filter) else next.add(filter)
                                if (next.isEmpty()) setOf(RecipeFilter.ALL) else next
                            }
                        },
                        label = { Text(filter.labelFr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandOrange,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // AI Recipe Generator Card
        item {
            AnalystCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = BrandOrangeSoft.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = BrandOrange
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Créer une recette IA sur mesure",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = customCraving,
                        onValueChange = { customCraving = it.take(100) },
                        placeholder = { Text("Ex : poisson, igname, rapide le soir...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val cat = when {
                                RecipeFilter.BREAKFAST in activeFilters -> MealType.BREAKFAST
                                RecipeFilter.LUNCH in activeFilters -> MealType.LUNCH
                                RecipeFilter.DINNER in activeFilters -> MealType.DINNER
                                RecipeFilter.SNACK in activeFilters -> MealType.SNACK
                                else -> null
                            }
                            onGenerateRecipe(
                                cat,
                                RecipeFilter.AFRICAN in activeFilters,
                                RecipeFilter.VEGETARIAN in activeFilters,
                                RecipeFilter.HIGH_PROTEIN in activeFilters,
                                RecipeFilter.LOW_CALORIE in activeFilters,
                                customCraving
                            )
                        },
                        enabled = recipeAiState !is RecipeAiUiState.Generating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_ai_recipe_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                    ) {
                        if (recipeAiState is RecipeAiUiState.Generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Création en cours...")
                        } else {
                            Text("Générer avec l'IA", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (recipeAiState is RecipeAiUiState.Error) {
                        Text(
                            text = recipeAiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (filteredRecipes.isEmpty()) {
            item {
                AnalystCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = BrandOrange)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Aucune recette ne correspond à tous ces filtres",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Générez-en une sur mesure avec l'IA ci-dessus !",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredRecipes, key = { it.id }) { recipe ->
                RecipeCard(
                    recipe = recipe,
                    isUserSaved = recipe.userId != "system",
                    onClick = { selectedRecipe = recipe },
                    onDelete = if (recipe.userId != "system") {
                        { onDeleteRecipe(recipe) }
                    } else null
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    val generated = (recipeAiState as? RecipeAiUiState.Generated)?.recipe
    val detailRecipe = selectedRecipe ?: generated
    if (detailRecipe != null) {
        val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isFromAiPreview = selectedRecipe == null && generated != null
        ModalBottomSheet(
            onDismissRequest = {
                selectedRecipe = null
                if (isFromAiPreview) onDismissGenerated()
            },
            sheetState = detailSheetState,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = resolveRecipeDrawable(detailRecipe.imageKey)),
                    contentDescription = detailRecipe.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(MaterialTheme.shapes.large),
                    contentScale = ContentScale.Crop
                )
                Text(
                    text = detailRecipe.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = detailRecipe.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroPill("Calories", "${detailRecipe.calories} kcal", BrandOrange)
                    MacroPill("P", "${detailRecipe.proteinG.toInt()}g", MacroProtein)
                    MacroPill("G", "${detailRecipe.carbsG.toInt()}g", MacroCarbs)
                    MacroPill("L", "${detailRecipe.fatG.toInt()}g", MacroFat)
                    MacroPill("Temps", "${detailRecipe.prepTimeMinutes} min", MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Text(
                    text = "Ingrédients",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                detailRecipe.ingredients.forEach { ing ->
                    Text(text = "• $ing", style = MaterialTheme.typography.bodyMedium)
                }

                Text(
                    text = "Préparation",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                detailRecipe.steps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (detailRecipe.userId == "system" || isFromAiPreview) {
                        OutlinedButton(
                            onClick = {
                                onSaveRecipe(detailRecipe)
                                if (isFromAiPreview) onDismissGenerated()
                                selectedRecipe = null
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sauvegarder")
                        }
                    }
                    Button(
                        onClick = {
                            onLogRecipeAsMeal(detailRecipe)
                            if (isFromAiPreview) onDismissGenerated()
                            selectedRecipe = null
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                    ) {
                        Text("Ajouter au journal")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeCard(
    recipe: RecipeRecord,
    isUserSaved: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    AnalystCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column {
            Box {
                Image(
                    painter = painterResource(id = resolveRecipeDrawable(recipe.imageKey)),
                    contentDescription = recipe.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentScale = ContentScale.Crop
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${recipe.prepTimeMinutes} min • ${recipe.difficultyEnum().labelFr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    if (recipe.aiGenerated) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BrandOrange
                        ) {
                            Text(
                                text = "IA",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = recipe.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = recipe.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    if (isUserSaved && onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Supprimer la recette",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroPill("${recipe.calories}", "kcal", BrandOrange)
                    MacroPill("P", "${recipe.proteinG.toInt()}g", MacroProtein)
                    MacroPill("G", "${recipe.carbsG.toInt()}g", MacroCarbs)
                    MacroPill("L", "${recipe.fatG.toInt()}g", MacroFat)
                }
            }
        }
    }
}
