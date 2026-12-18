package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.ActivityLevel
import com.example.data.model.Gender
import com.example.data.model.NutritionCalculator
import com.example.data.model.NutritionGoal
import com.example.data.model.UserProfile
import com.example.ui.components.AnalystCard
import com.example.ui.components.MacroPill
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.theme.MacroCarbs
import com.example.ui.theme.MacroFat
import com.example.ui.theme.MacroProtein

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    userId: String,
    initialProfile: UserProfile?,
    isSaving: Boolean,
    isEditingExisting: Boolean = false,
    onSaveProfile: (UserProfile) -> Unit
) {
    var gender by remember(initialProfile) { mutableStateOf(initialProfile?.genderEnum() ?: Gender.FEMALE) }
    var ageText by remember(initialProfile) { mutableStateOf((initialProfile?.age ?: 28).toString()) }
    var weightText by remember(initialProfile) { mutableStateOf((initialProfile?.currentWeightKg ?: 68.0).toString()) }
    var heightText by remember(initialProfile) { mutableStateOf((initialProfile?.heightCm ?: 168).toString()) }
    var targetWeightText by remember(initialProfile) { mutableStateOf((initialProfile?.targetWeightKg ?: 64.0).toString()) }
    var activityLevel by remember(initialProfile) { mutableStateOf(initialProfile?.activityEnum() ?: ActivityLevel.MODERATE) }
    var goal by remember(initialProfile) { mutableStateOf(initialProfile?.goalEnum() ?: NutritionGoal.BALANCED_EATING) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedAge = ageText.toIntOrNull()?.coerceIn(13, 120) ?: 28
    val parsedWeight = weightText.replace(",", ".").toDoubleOrNull()?.coerceIn(25.0, 350.0) ?: 68.0
    val parsedHeight = heightText.toIntOrNull()?.coerceIn(100, 250) ?: 168
    val parsedTarget = targetWeightText.replace(",", ".").toDoubleOrNull()?.coerceIn(25.0, 350.0) ?: 64.0

    val previewTargets = remember(gender, parsedAge, parsedWeight, parsedHeight, activityLevel, goal) {
        NutritionCalculator.calculateTargets(
            gender = gender,
            age = parsedAge,
            weightKg = parsedWeight,
            heightCm = parsedHeight,
            activityLevel = activityLevel,
            goal = goal
        )
    }

    Box(
        modifier = Modifier
            .then(if (isEditingExisting) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
            .background(MaterialTheme.colorScheme.background)
            .then(
                if (!isEditingExisting) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .then(
                    if (isEditingExisting) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column {
                Text(
                    text = if (isEditingExisting) "Modifier mes objectifs" else "Personnalisons votre suivi",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Ces informations permettent d'estimer vos besoins caloriques et macronutriments quotidiens.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Sexe
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sexe", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gender.entries.forEach { item ->
                        FilterChip(
                            selected = gender == item,
                            onClick = { gender = item },
                            label = { Text(item.labelFr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandOrangeSoft,
                                selectedLabelColor = BrandOrange
                            )
                        )
                    }
                }
            }

            // Mesures
            AnalystCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Vos mesures",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Âge (ans)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_age_input")
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Taille (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_height_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it.take(6) },
                            label = { Text("Poids actuel (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_weight_input")
                        )
                        OutlinedTextField(
                            value = targetWeightText,
                            onValueChange = { targetWeightText = it.take(6) },
                            label = { Text("Poids souhaité (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("onboarding_target_weight_input")
                        )
                    }
                }
            }

            // Activité physique
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Niveau d'activité physique", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                ActivityLevel.entries.forEach { level ->
                    val selected = activityLevel == level
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) BrandOrangeSoft else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) BrandOrange else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activityLevel = level }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = level.labelFr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) BrandOrange else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = level.subtitleFr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = BrandOrange
                                )
                            }
                        }
                    }
                }
            }

            // Objectif personnel
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Objectif personnel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                NutritionGoal.entries.forEach { item ->
                    val selected = goal == item
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) BrandOrangeSoft else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) BrandOrange else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { goal = item }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.labelFr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) BrandOrange else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = item.subtitleFr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = BrandOrange
                                )
                            }
                        }
                    }
                }
            }

            // Live estimated targets preview
            AnalystCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = BrandOrangeSoft.copy(alpha = 0.55f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Estimation de vos besoins quotidiens",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${previewTargets.dailyCalories} kcal / jour",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BrandOrange,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MacroPill("Protéines", "${previewTargets.proteinG} g", MacroProtein)
                        MacroPill("Glucides", "${previewTargets.carbsG} g", MacroCarbs)
                        MacroPill("Lipides", "${previewTargets.fatG} g", MacroFat)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Hydratation recommandée : ${previewTargets.waterMl} ml / jour. Estimation indicative modifiable à tout moment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val ageInt = ageText.toIntOrNull()
                    val weightD = weightText.replace(",", ".").toDoubleOrNull()
                    val heightInt = heightText.toIntOrNull()
                    val targetD = targetWeightText.replace(",", ".").toDoubleOrNull()

                    if (ageInt == null || ageInt !in 13..120) {
                        validationError = "Veuillez saisir un âge valide (13 à 120 ans)."
                        return@Button
                    }
                    if (heightInt == null || heightInt !in 100..250) {
                        validationError = "Veuillez saisir une taille valide (100 à 250 cm)."
                        return@Button
                    }
                    if (weightD == null || weightD !in 25.0..350.0 || targetD == null || targetD !in 25.0..350.0) {
                        validationError = "Veuillez saisir des poids valides (25 à 350 kg)."
                        return@Button
                    }
                    validationError = null
                    onSaveProfile(
                        UserProfile(
                            userId = userId,
                            gender = gender.name,
                            age = ageInt,
                            currentWeightKg = weightD,
                            heightCm = heightInt,
                            targetWeightKg = targetD,
                            activityLevel = activityLevel.name,
                            goal = goal.name,
                            dailyCalorieTarget = previewTargets.dailyCalories,
                            proteinTargetG = previewTargets.proteinG,
                            carbsTargetG = previewTargets.carbsG,
                            fatTargetG = previewTargets.fatG,
                            waterTargetMl = previewTargets.waterMl,
                            onboardingCompleted = true
                        )
                    )
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_profile_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandOrange,
                    contentColor = Color.White
                )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (isEditingExisting) "Mettre à jour mes objectifs" else "Démarrer Analyst Food",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
