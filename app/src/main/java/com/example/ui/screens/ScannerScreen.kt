package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DateKeyUtils
import com.example.data.model.DetectedFoodItem
import com.example.data.model.FoodDatabaseItem
import com.example.data.model.MealType
import com.example.data.model.ScanConfidence
import com.example.data.model.UserAccount
import com.example.ui.components.AnalystCard
import com.example.ui.components.MacroPill
import com.example.ui.theme.BrandCharcoal
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandOrangeSoft
import com.example.ui.theme.MacroCarbs
import com.example.ui.theme.MacroFat
import com.example.ui.theme.MacroFiber
import com.example.ui.theme.MacroProtein
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.ScannerUiState
import java.io.File
import java.util.UUID

private const val SCAN_TAG = "ScannerScreen"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(
    scannerState: ScannerUiState,
    userAccount: UserAccount?,
    foodCatalog: List<FoodDatabaseItem>,
    calorieTarget: Int,
    isSaving: Boolean,
    onAnalyzeBitmap: (Bitmap, String) -> Unit,
    onRetryLastAnalysis: (String) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateMealType: (MealType) -> Unit,
    onUpdateItemGrams: (String, Int) -> Unit,
    onUpdateItemName: (String, String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onAddItemToScan: (DetectedFoodItem) -> Unit,
    onConfirmSave: () -> Unit,
    onResetScanner: () -> Unit,
    onCreateCustomFood: (FoodDatabaseItem) -> Unit,
    onDeleteCustomFood: (FoodDatabaseItem) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var userHint by remember { mutableStateOf("") }
    var showFoodDbPicker by remember { mutableStateOf(false) }
    var showManualItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<DetectedFoodItem?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val bmp = decodeBitmapSafely(context, uri)
                if (bmp != null) {
                    onAnalyzeBitmap(bmp, userHint)
                }
            }
        }
    )

    val today = DateKeyUtils.todayKey()
    val usedToday = if (userAccount?.aiScansDateKey == today) userAccount.aiScansUsedToday else 0
    val scanLimit = userAccount?.dailyScanLimit ?: 5
    val scansRemaining = (scanLimit - usedToday).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Freemium Scan Counter
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Scanner IA",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Estimation nutritionnelle par photo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (scansRemaining > 0) BrandOrangeSoft else MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
            ) {
                Text(
                    text = "$scansRemaining / $scanLimit scans",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (scansRemaining > 0) BrandOrange else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        when (scannerState) {
            is ScannerUiState.Idle -> {
                OutlinedTextField(
                    value = userHint,
                    onValueChange = { userHint = it.take(120) },
                    label = { Text("Précision optionnelle (ex : sauce graine, sans sucre)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (hasCameraPermission) {
                    CameraCapturePreviewCard(
                        onBitmapCaptured = { bmp -> onAnalyzeBitmap(bmp, userHint) },
                        onOpenGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                } else {
                    AnalystCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_scanner_guide),
                                contentDescription = "Exemple de plat à analyser",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(175.dp)
                                    .clip(MaterialTheme.shapes.medium),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                text = "Photographiez votre assiette ou importez une photo",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "L'intelligence artificielle identifie chaque aliment, estime les portions en grammes et calcule les apports approximatifs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("scanner_enable_camera_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Caméra")
                                }
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("scanner_gallery_button")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Galerie")
                                }
                            }
                        }
                    }
                }
            }

            is ScannerUiState.Analyzing -> {
                AnalystCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        scannerState.localPhotoUri?.let { path ->
                            AsyncImage(
                                model = File(path),
                                contentDescription = "Photo du repas en cours d'analyse",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(MaterialTheme.shapes.medium),
                                contentScale = ContentScale.Crop
                            )
                        }
                        CircularProgressIndicator(color = BrandOrange)
                        Text(
                            text = "Analyse nutritionnelle en cours...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Identification des aliments, estimation des portions et calcul des macronutriments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            is ScannerUiState.Error -> {
                AnalystCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Analyse interrompue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = scannerState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onResetScanner,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Nouvelle photo")
                            }
                            if (scannerState.localPhotoUri != null) {
                                Button(
                                    onClick = { onRetryLastAnalysis(userHint) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Réessayer")
                                }
                            }
                        }
                    }
                }
            }

            is ScannerUiState.Ready -> {
                // Photo thumbnail + Retake/Reanalyze row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    scannerState.localPhotoUri?.let { path ->
                        AsyncImage(
                            model = File(path),
                            contentDescription = "Photo du repas analysé",
                            modifier = Modifier
                                .size(88.dp)
                                .clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onRetryLastAnalysis(userHint) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Relancer")
                            }
                            OutlinedButton(
                                onClick = onResetScanner,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Changer")
                            }
                        }
                    }
                }

                // Mandatory Estimation & Uncertainty Transparency Banner
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = StatusWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Avertissement estimation",
                                tint = StatusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Estimation IA (${scannerState.analysis.overallConfidence.labelFr})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BrandCharcoal
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = scannerState.analysis.uncertaintyNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandCharcoal.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Ces valeurs sont approximatives : ajustez les quantités ci-dessous si besoin.",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandCharcoal.copy(alpha = 0.7f)
                        )
                    }
                }

                // Editable Meal Title & Meal Type
                OutlinedTextField(
                    value = scannerState.editableTitle,
                    onValueChange = onUpdateTitle,
                    label = { Text("Nom du repas") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealType.entries.forEach { type ->
                        FilterChip(
                            selected = scannerState.selectedMealType == type,
                            onClick = { onUpdateMealType(type) },
                            label = { Text(type.labelFr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandOrangeSoft,
                                selectedLabelColor = BrandOrange
                            )
                        )
                    }
                }

                // Totals summary card
                val items = scannerState.editableItems
                val totalCals = items.sumOf { it.calories }
                val totalP = items.sumOf { it.proteinG }
                val totalC = items.sumOf { it.carbsG }
                val totalF = items.sumOf { it.fatG }
                val totalFib = items.sumOf { it.fiberG }

                AnalystCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = BrandOrangeSoft.copy(alpha = 0.45f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Total estimé : ~$totalCals kcal",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = BrandOrange
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MacroPill("Protéines", "${totalP.toInt()} g", MacroProtein)
                            MacroPill("Glucides", "${totalC.toInt()} g", MacroCarbs)
                            MacroPill("Lipides", "${totalF.toInt()} g", MacroFat)
                            MacroPill("Fibres", "${totalFib.toInt()} g", MacroFiber)
                        }
                    }
                }

                // Editable detected items list
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Aliments identifiés (${items.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row {
                        TextButton(onClick = { showFoodDbPicker = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Base")
                        }
                        TextButton(onClick = { showManualItemDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manuel")
                        }
                    }
                }

                if (items.isEmpty()) {
                    AnalystCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = BrandOrange)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Aucun aliment détecté automatiquement. Ajoutez-en depuis la base ou manuellement.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items.forEach { item ->
                        AnalystCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${item.estimatedGrams} g • ~${item.calories} kcal",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BrandOrange,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (item.preparationNote.isNotBlank()) {
                                            Text(
                                                text = item.preparationNote,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { editingItem = item }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Modifier ${item.name}"
                                        )
                                    }
                                    IconButton(onClick = { onRemoveItem(item.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Supprimer ${item.name}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    MacroPill("P", "${item.proteinG}g", MacroProtein)
                                    MacroPill("G", "${item.carbsG}g", MacroCarbs)
                                    MacroPill("L", "${item.fatG}g", MacroFat)
                                    MacroPill("Fib", "${item.fiberG}g", MacroFiber)
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onConfirmSave,
                    enabled = !isSaving && items.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("scanner_validate_save_button"),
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
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Valider et enregistrer le repas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showFoodDbPicker) {
        FoodDatabaseSheet(
            foods = foodCatalog,
            showMealTypeSelector = false,
            onDismiss = { showFoodDbPicker = false },
            onSelectFood = { food, grams, _ ->
                showFoodDbPicker = false
                val ratio = grams / 100.0
                onAddItemToScan(
                    DetectedFoodItem(
                        id = UUID.randomUUID().toString(),
                        name = food.name,
                        estimatedGrams = grams,
                        calories = (food.caloriesPer100g * ratio).toInt(),
                        proteinG = ((food.proteinPer100g * ratio) * 10).toInt() / 10.0,
                        carbsG = ((food.carbsPer100g * ratio) * 10).toInt() / 10.0,
                        fatG = ((food.fatPer100g * ratio) * 10).toInt() / 10.0,
                        fiberG = ((food.fiberPer100g * ratio) * 10).toInt() / 10.0
                    )
                )
            },
            onCreateCustomFood = onCreateCustomFood,
            onDeleteCustomFood = onDeleteCustomFood
        )
    }

    editingItem?.let { item ->
        EditScannedItemDialog(
            item = item,
            onDismiss = { editingItem = null },
            onSave = { newName, newGrams ->
                onUpdateItemName(item.id, newName)
                onUpdateItemGrams(item.id, newGrams)
                editingItem = null
            }
        )
    }

    if (showManualItemDialog) {
        AddManualFoodItemDialog(
            onDismiss = { showManualItemDialog = false },
            onAdd = { newItem ->
                showManualItemDialog = false
                onAddItemToScan(newItem)
            }
        )
    }
}

@Composable
private fun CameraCapturePreviewCard(
    onBitmapCaptured: (Bitmap) -> Unit,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            } catch (e: Exception) {
                Log.w(SCAN_TAG, "CameraX bind failed (emulator or no rear camera)", e)
                cameraError = "Aperçu caméra indisponible sur cet appareil. Utilisez la galerie ci-dessous."
            }
        }, executor)
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AnalystCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(BrandCharcoal),
                contentAlignment = Alignment.Center
            ) {
                if (cameraError == null) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = BrandCharcoal.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = BrandOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Cadrez votre assiette",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Text(
                        text = cameraError.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("scanner_gallery_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Galerie")
                }

                Button(
                    onClick = {
                        if (cameraError != null || isCapturing) return@Button
                        isCapturing = true
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    isCapturing = false
                                    val bmp = imageProxyToRotatedBitmap(image)
                                    image.close()
                                    if (bmp != null) {
                                        onBitmapCaptured(bmp)
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    isCapturing = false
                                    Log.e(SCAN_TAG, "Photo capture failed", exception)
                                    cameraError = "Capture impossible : utilisez l'import depuis la galerie."
                                }
                            }
                        )
                    },
                    enabled = cameraError == null && !isCapturing,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
                        .testTag("scanner_capture_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandOrange,
                        contentColor = Color.White
                    )
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Analyser le repas", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditScannedItemDialog(
    item: DetectedFoodItem,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    var name by remember(item) { mutableStateOf(item.name) }
    var gramsText by remember(item) { mutableStateOf(item.estimatedGrams.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajuster l'aliment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Nom de l'aliment") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { gramsText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Portion estimée (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Les calories et macronutriments seront recalculés proportionnellement.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val g = gramsText.toIntOrNull()?.coerceIn(5, 2500) ?: item.estimatedGrams
                    onSave(name.ifBlank { item.name }, g)
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandOrange)
            ) {
                Text("Appliquer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun AddManualFoodItemDialog(
    onDismiss: () -> Unit,
    onAdd: (DetectedFoodItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var grams by remember { mutableStateOf("150") }
    var calories by remember { mutableStateOf("200") }
    var protein by remember { mutableStateOf("8") }
    var carbs by remember { mutableStateOf("25") }
    var fat by remember { mutableStateOf("6") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter un aliment manuellement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Nom de l'aliment") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = grams,
                        onValueChange = { grams = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Grammes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = calories,
                        onValueChange = { calories = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Calories") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it.take(5) },
                        label = { Text("Prot (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it.take(5) },
                        label = { Text("Gluc (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it.take(5) },
                        label = { Text("Lip (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    onAdd(
                        DetectedFoodItem(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            estimatedGrams = grams.toIntOrNull()?.coerceIn(5, 2500) ?: 100,
                            calories = calories.toIntOrNull()?.coerceIn(0, 5000) ?: 0,
                            proteinG = protein.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 500.0) ?: 0.0,
                            carbsG = carbs.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 500.0) ?: 0.0,
                            fatG = fat.replace(",", ".").toDoubleOrNull()?.coerceIn(0.0, 500.0) ?: 0.0,
                            fiberG = 0.0
                        )
                    )
                },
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

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap? {
    return try {
        val raw = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees
        if (rotation == 0) {
            raw
        } else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        }
    } catch (e: Exception) {
        Log.e(SCAN_TAG, "Failed converting ImageProxy to Bitmap", e)
        null
    }
}

private fun decodeBitmapSafely(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (e: Exception) {
        Log.e(SCAN_TAG, "Failed decoding photo picker bitmap", e)
        null
    }
}
