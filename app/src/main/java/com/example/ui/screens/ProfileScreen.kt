package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.DailyStatistic
import com.example.data.model.DateKeyUtils
import com.example.data.model.NotificationPreferences
import com.example.data.model.UserAccount
import com.example.data.model.UserProfile
import com.example.data.model.WeightEntry
import com.example.ui.components.AnalystCard
import com.example.ui.components.MacroPill
import com.example.ui.theme.BrandLightGrey
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.theme.MacroCarbs
import com.example.ui.theme.MacroFat
import com.example.ui.theme.MacroProtein
import com.example.ui.viewmodel.UiState
import kotlin.math.abs

enum class ProfileTab(val labelFr: String) {
    STATS("Statistiques"),
    GOALS("Objectifs"),
    NOTIFICATIONS("Rappels"),
    ACCOUNT("Compte & Offre")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    userAccount: UserAccount?,
    userProfile: UserProfile?,
    dailyStatsState: UiState<List<DailyStatistic>>,
    weightHistoryState: UiState<List<WeightEntry>>,
    notificationPrefs: NotificationPreferences?,
    isSaving: Boolean,
    onSaveProfile: (UserProfile) -> Unit,
    onUpdateName: (String, String) -> Unit,
    onLogWeight: (Double, String?) -> Unit,
    onSaveNotificationPrefs: (NotificationPreferences) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(ProfileTab.STATS) }
    var showWeightDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // User Profile Header Card
        AnalystCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = BrandOrangeSoft,
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = BrandOrange,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userAccount?.displayName?.ifBlank { "Utilisateur" } ?: "Profil",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = userAccount?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BrandOrangeSoft
                    ) {
                        Text(
                            text = if (userAccount?.isPremium == true) "Offre Premium" else "Version Gratuite",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandOrange,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showEditNameDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Modifier le nom", modifier = Modifier.size(16.dp))
                }
            }
        }

        // Section Switcher
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProfileTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.labelFr) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandOrange,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        when (selectedTab) {
            ProfileTab.STATS -> {
                StatsAndProgressSection(
                    userProfile = userProfile,
                    dailyStats = (dailyStatsState as? UiState.Success)?.data.orEmpty(),
                    weightEntries = (weightHistoryState as? UiState.Success)?.data.orEmpty(),
                    onOpenWeightDialog = { showWeightDialog = true }
                )
            }

            ProfileTab.GOALS -> {
                if (userProfile != null) {
                    OnboardingScreen(
                        userId = userProfile.userId,
                        initialProfile = userProfile,
                        isSaving = isSaving,
                        isEditingExisting = true,
                        onSaveProfile = onSaveProfile
                    )
                }
            }

            ProfileTab.NOTIFICATIONS -> {
                NotificationsSection(
                    prefs = notificationPrefs ?: NotificationPreferences(userId = userAccount?.userId.orEmpty()),
                    onSavePrefs = onSaveNotificationPrefs
                )
            }

            ProfileTab.ACCOUNT -> {
                AccountAndFreemiumSection(
                    isPremium = userAccount?.isPremium == true,
                    onSignOut = onSignOut,
                    onRequestDelete = { showDeleteConfirm = true }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showWeightDialog) {
        LogWeightDialog(
            initialWeight = userProfile?.currentWeightKg ?: 68.0,
            onDismiss = { showWeightDialog = false },
            onConfirm = { weight, note ->
                showWeightDialog = false
                onLogWeight(weight, note)
            }
        )
    }

    if (showEditNameDialog) {
        EditNameDialog(
            initialFirst = userAccount?.firstName.orEmpty(),
            initialLast = userAccount?.lastName.orEmpty(),
            onDismiss = { showEditNameDialog = false },
            onSave = { f, l ->
                showEditNameDialog = false
                onUpdateName(f, l)
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Supprimer votre compte ?") },
            text = {
                Text(
                    "Cette action supprime définitivement votre compte, vos repas, votre historique de poids et vos préférences."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Annuler") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsAndProgressSection(
    userProfile: UserProfile?,
    dailyStats: List<DailyStatistic>,
    weightEntries: List<WeightEntry>,
    onOpenWeightDialog: () -> Unit
) {
    val last7Keys = remember { DateKeyUtils.lastNDaysKeys(7) }
    val statsByKey = remember(dailyStats) { dailyStats.associateBy { it.dateKey } }
    val weekValues = last7Keys.map { key -> statsByKey[key]?.caloriesConsumed ?: 0 }
    val loggedDays = weekValues.count { it > 0 }.coerceAtLeast(1)
    val weeklyAvgCalories = weekValues.sum() / loggedDays
    val avgProtein = last7Keys.mapNotNull { statsByKey[it]?.proteinG }.average().takeIf { !it.isNaN() } ?: 0.0
    val avgCarbs = last7Keys.mapNotNull { statsByKey[it]?.carbsG }.average().takeIf { !it.isNaN() } ?: 0.0
    val avgFat = last7Keys.mapNotNull { statsByKey[it]?.fatG }.average().takeIf { !it.isNaN() } ?: 0.0

    val currentWeight = weightEntries.lastOrNull()?.weightKg ?: userProfile?.currentWeightKg ?: 0.0
    val startWeight = weightEntries.firstOrNull()?.weightKg ?: currentWeight
    val targetWeight = userProfile?.targetWeightKg ?: currentWeight

    val goalProgress = remember(startWeight, currentWeight, targetWeight) {
        val totalSpan = abs(targetWeight - startWeight)
        if (totalSpan < 0.2) 1f
        else (1f - (abs(targetWeight - currentWeight) / totalSpan).toFloat()).coerceIn(0f, 1f)
    }

    // Weight Progress Card + Chart
    AnalystCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Évolution du poids",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Actuel : $currentWeight kg • Objectif : $targetWeight kg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenWeightDialog,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandOrange),
                    modifier = Modifier.testTag("log_weight_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pesée")
                }
            }

            LinearProgressIndicator(
                progress = { goalProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = BrandOrange,
                trackColor = BrandLightGrey
            )

            if (weightEntries.size >= 2) {
                WeightLineChart(
                    entries = weightEntries.takeLast(10),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )
            } else {
                Text(
                    text = "Enregistrez au moins 2 pesées pour afficher votre courbe de progression.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // Weekly Calories Bar Chart
    AnalystCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Calories quotidiennes (7 jours)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Moyenne hebdomadaire : $weeklyAvgCalories kcal / jour",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandOrange,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            WeeklyCaloriesBarChart(
                keys = last7Keys,
                values = weekValues,
                target = userProfile?.dailyCalorieTarget ?: 2000,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MacroPill("Moy. Prot", "${avgProtein.toInt()} g", MacroProtein)
                MacroPill("Moy. Gluc", "${avgCarbs.toInt()} g", MacroCarbs)
                MacroPill("Moy. Lip", "${avgFat.toInt()} g", MacroFat)
            }
        }
    }
}

@Composable
private fun WeightLineChart(
    entries: List<WeightEntry>,
    modifier: Modifier = Modifier
) {
    val minW = (entries.minOf { it.weightKg } - 1.5).toFloat()
    val maxW = (entries.maxOf { it.weightKg } + 1.5).toFloat()
    val range = (maxW - minW).coerceAtLeast(1f)

    Canvas(modifier = modifier.padding(vertical = 8.dp, horizontal = 8.dp)) {
        val stepX = if (entries.size > 1) size.width / (entries.size - 1) else size.width
        val path = Path()
        entries.forEachIndexed { idx, entry ->
            val x = idx * stepX
            val yRatio = ((entry.weightKg.toFloat() - minW) / range).coerceIn(0f, 1f)
            val y = size.height - (yRatio * size.height)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = BrandOrange,
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )
        entries.forEachIndexed { idx, entry ->
            val x = idx * stepX
            val yRatio = ((entry.weightKg.toFloat() - minW) / range).coerceIn(0f, 1f)
            val y = size.height - (yRatio * size.height)
            drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(x, y))
            drawCircle(color = BrandOrange, radius = 4.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
private fun WeeklyCaloriesBarChart(
    keys: List<String>,
    values: List<Int>,
    target: Int,
    modifier: Modifier = Modifier
) {
    val maxVal = maxOf(values.maxOrNull() ?: target, target, 500).toFloat()
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val barCount = values.size.coerceAtLeast(1)
            val slotWidth = size.width / barCount
            val barWidth = slotWidth * 0.52f

            // Target dashed/subtle line
            val targetY = size.height - ((target / maxVal) * size.height)
            drawLine(
                color = BrandOrange.copy(alpha = 0.45f),
                start = Offset(0f, targetY),
                end = Offset(size.width, targetY),
                strokeWidth = 2.dp.toPx()
            )

            values.forEachIndexed { idx, kcal ->
                val barHeight = ((kcal / maxVal) * size.height).coerceAtLeast(4.dp.toPx())
                val left = (idx * slotWidth) + ((slotWidth - barWidth) / 2f)
                val top = size.height - barHeight
                drawRoundRect(
                    color = if (kcal > 0) BrandOrange else BrandLightGrey,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            keys.forEach { key ->
                Text(
                    text = DateKeyUtils.formatKeyToShortFr(key).take(5),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NotificationsSection(
    prefs: NotificationPreferences,
    onSavePrefs: (NotificationPreferences) -> Unit
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotifPermission = granted }
    )

    fun updateWithPermissionCheck(updated: NotificationPreferences) {
        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onSavePrefs(updated)
    }

    AnalystCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BrandOrange)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Rappels & Notifications",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(
                    onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Autoriser les notifications Android")
                }
            }

            ReminderToggleRow(
                title = "Rappel des repas",
                subtitle = "Petit-déjeuner, déjeuner et dîner",
                checked = prefs.mealRemindersEnabled,
                onCheckedChange = { updateWithPermissionCheck(prefs.copy(mealRemindersEnabled = it)) }
            )
            HorizontalDivider(color = BrandLightGrey)
            ReminderToggleRow(
                title = "Rappel d'hydratation",
                subtitle = "Boire régulièrement au cours de la journée",
                checked = prefs.waterRemindersEnabled,
                onCheckedChange = { updateWithPermissionCheck(prefs.copy(waterRemindersEnabled = it)) }
            )
            HorizontalDivider(color = BrandLightGrey)
            ReminderToggleRow(
                title = "Rappel de suivi du poids",
                subtitle = "Pesée quotidienne ou hebdomadaire",
                checked = prefs.weightRemindersEnabled,
                onCheckedChange = { updateWithPermissionCheck(prefs.copy(weightRemindersEnabled = it)) }
            )
            HorizontalDivider(color = BrandLightGrey)
            ReminderToggleRow(
                title = "Résumé quotidien",
                subtitle = "Bilan calorique et macros en fin de journée",
                checked = prefs.dailySummaryEnabled,
                onCheckedChange = { updateWithPermissionCheck(prefs.copy(dailySummaryEnabled = it)) }
            )
            HorizontalDivider(color = BrandLightGrey)
            ReminderToggleRow(
                title = "Encouragements personnalisés",
                subtitle = "Messages de motivation selon votre rythme",
                checked = prefs.encouragementEnabled,
                onCheckedChange = { updateWithPermissionCheck(prefs.copy(encouragementEnabled = it)) }
            )
        }
    }
}

@Composable
private fun ReminderToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = BrandOrange)
        )
    }
}

@Composable
private fun AccountAndFreemiumSection(
    isPremium: Boolean,
    onSignOut: () -> Unit,
    onRequestDelete: () -> Unit
) {
    AnalystCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = BrandOrangeSoft.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = BrandOrange)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isPremium) "Analyst Food Premium" else "Offre Freemium — Plan Gratuit actif",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Inclus gratuitement : journal alimentaire, base d'aliments internationaux & africains, suivi des calories et 5 scans IA par jour.",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Architecture Premium prête : scans IA étendus, rapports de progression détaillés et recommandations nutritionnelles avancées.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    AnalystCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.disclaimer_medical),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Se déconnecter")
            }

            OutlinedButton(
                onClick = onRequestDelete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_account_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Supprimer mon compte et mes données")
            }
        }
    }
}

@Composable
private fun LogWeightDialog(
    initialWeight: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double, String?) -> Unit
) {
    var weightText by remember { mutableStateOf(initialWeight.toString()) }
    var noteText by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enregistrer votre poids") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it.take(6) },
                    label = { Text("Poids (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(120) },
                    label = { Text("Remarque optionnelle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = weightText.replace(",", ".").toDoubleOrNull()
                    if (parsed == null || parsed !in 25.0..350.0) {
                        err = "Poids invalide (25 à 350 kg)."
                        return@Button
                    }
                    onConfirm(parsed, noteText.ifBlank { null })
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

@Composable
private fun EditNameDialog(
    initialFirst: String,
    initialLast: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var first by remember { mutableStateOf(initialFirst) }
    var last by remember { mutableStateOf(initialLast) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier votre nom") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = first,
                    onValueChange = { first = it.take(50) },
                    label = { Text("Prénom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = last,
                    onValueChange = { last = it.take(50) },
                    label = { Text("Nom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(first, last) },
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
