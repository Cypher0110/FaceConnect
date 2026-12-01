@file:OptIn(ExperimentalMaterial3Api::class)

package com.faceconnect.app.presentation.facecapture

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size as CameraSize
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.faceconnect.app.camera.CaptureStep
import com.faceconnect.app.camera.EngineState
import com.faceconnect.app.camera.FaceCameraPreview
import com.faceconnect.app.camera.ScanMode

private val ProgressGreen = Color(0xFF2ECC71)

@Composable
fun FaceCaptureScreen(
    onDone: () -> Unit,
    onBack: () -> Unit,
    viewModel: FaceCaptureViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    fun cameraGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    var hasPermission by remember { mutableStateOf(cameraGranted()) }
    var askedOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        askedOnce = true
    }
    // Re-check when returning from system Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasPermission = cameraGranted() }
    // Lens search: go back to the home list as soon as results are ready.
    LaunchedEffect(state.searchDone) { if (state.searchDone) onDone() }
    val isSearch = viewModel.mode == ScanMode.SEARCH

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isSearch) "Find by face" else "Face scan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                !hasPermission -> CameraPermissionContent(
                    deniedBefore = askedOnce,
                    onAllow = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenSettings = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    }
                )
                state.searching || state.searchDone -> SearchingContent()
                state.completed -> CompletedContent(onDone = onDone, onRescan = viewModel::restart)
                state.cameraError != null -> CameraErrorContent(state.cameraError!!, onBack)
                else -> CaptureContent(state.engine, viewModel)
            }
        }
    }
}

@Composable
private fun CameraPermissionContent(deniedBefore: Boolean, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Outlined.CameraAlt, contentDescription = null,
            modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text("Allow camera access", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "FaceConnect uses your front camera to scan a face and check that it's a live person " +
                "(head position and blinks). Photos are processed on this phone and are never saved.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAllow, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Allow camera") }
        if (deniedBefore) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Camera access was denied. If no prompt appears, enable it in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onOpenSettings) { Text("Open app settings") }
        }
    }
}

@Composable
private fun CaptureContent(engine: EngineState, viewModel: FaceCaptureViewModel) {
    // Sign-up uses the front (selfie) camera; the lens starts with the rear camera.
    var useFrontCamera by rememberSaveable { mutableStateOf(viewModel.mode == ScanMode.ENROLL) }
    Box(Modifier.fillMaxSize()) {
        FaceCameraPreview(
            analyzer = viewModel.engine,
            analysisExecutor = viewModel.analysisExecutor,
            useFrontCamera = useFrontCamera,
            // Higher resolution for the lens so faces 5–6 ft away still have enough detail.
            analysisSize = if (viewModel.mode == ScanMode.SEARCH) CameraSize(1920, 1080) else CameraSize(1280, 720),
            onError = viewModel::onCameraError,
            modifier = Modifier.fillMaxSize()
        )
        if (viewModel.mode == ScanMode.ENROLL) {
            OvalOverlay(progress = engine.holdProgress, modifier = Modifier.fillMaxSize())
        }

        if (viewModel.mode.steps.size > 1) {
            StepIndicator(
                current = engine.step,
                steps = viewModel.mode.steps,
                modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
            )
        }

        if (viewModel.mode == ScanMode.SEARCH) {
            IconButton(
                onClick = {
                    useFrontCamera = !useFrontCamera
                    viewModel.restart()
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    Icons.Outlined.Cameraswitch,
                    contentDescription = if (useFrontCamera) "Switch to rear camera" else "Switch to front camera",
                    tint = Color.White
                )
            }
        }

        Card(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    engine.step.instruction,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    engine.hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (viewModel.mode == ScanMode.SEARCH) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { engine.holdProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (engine.step == CaptureStep.BLINK) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(engine.requiredBlinks) { i ->
                            Box(
                                Modifier.size(14.dp).clip(CircleShape).background(
                                    if (i < engine.blinkCount) ProgressGreen
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            )
                        }
                    }
                }
                engine.message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center
                    )
                }
                TextButton(onClick = viewModel::restart) { Text("Start over") }
            }
        }
    }
}

@Composable
private fun StepIndicator(current: CaptureStep, steps: List<CaptureStep>, modifier: Modifier = Modifier) {
    val currentIndex = steps.indexOf(current).let { if (it < 0) steps.size else it }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { index, step ->
            val done = index < currentIndex
            val active = index == currentIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(
                        when {
                            done -> ProgressGreen
                            active -> Color.White
                            else -> Color.White.copy(alpha = 0.3f)
                        }
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    if (done) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    else Text("${index + 1}", color = Color.Black, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    step.label,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

/** Dims everything outside a face-shaped oval and draws a progress ring while holding still. */
@Composable
private fun OvalOverlay(progress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val ovalWidth = size.width * 0.68f
        val ovalHeight = ovalWidth * 1.3f
        val topLeft = Offset((size.width - ovalWidth) / 2f, size.height * 0.42f - ovalHeight / 2f)
        val ovalRect = Rect(topLeft, Size(ovalWidth, ovalHeight))

        val scrim = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addOval(ovalRect)
        }
        drawPath(scrim, Color.Black.copy(alpha = 0.55f))
        drawOval(Color.White, topLeft, ovalRect.size, style = Stroke(width = 3.dp.toPx()))
        if (progress > 0f) {
            drawArc(
                color = ProgressGreen,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = ovalRect.size,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun CompletedContent(onDone: () -> Unit, onRescan: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Outlined.CheckCircle, contentDescription = null,
            modifier = Modifier.size(88.dp), tint = ProgressGreen
        )
        Spacer(Modifier.height(16.dp))
        Text("Face scan complete", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Front, right and left captured, and the blink check passed. " +
                "Your 3D face template will be encrypted and saved when you finish signing up. " +
                "The front-view picture becomes your profile photo; other images are discarded.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Continue sign-up") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onRescan, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Scan again") }
    }
}

@Composable
private fun SearchingContent() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Searching registered faces…", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun CameraErrorContent(message: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBack) { Text("Go back") }
    }
}
