package com.example.visionavi

import androidx.activity.compose.BackHandler
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JnanetraMainDashboard(viewModel: VisionViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val feedbackManager = remember { FeedbackManager(context) }
    var showFaceDialog by remember { mutableStateOf(false) }
    var personName by remember { mutableStateOf("") }

    // Intercept system back button to return to list instead of closing app
    if (uiState.activeMode != null) {
        BackHandler {
            viewModel.setMode(null)
        }
    }

    // This is the single purple page. It never changes to another page.
    Scaffold(
        containerColor = Color(0xFFF3E5F5) // Constant Light Purple Background
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            
            // Background Camera Layer - Only active when a mode is selected
            if (uiState.activeMode != null) {
                Box(modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        onClick = { if (uiState.activeMode == DetectionMode.FACE_DETECTION) showFaceDialog = true },
                        onDoubleClick = { /* Handled elsewhere if needed */ }
                    )
                ) {
                    CameraLayer(viewModel)
                    DetectionOverlay(uiState)
                }
            }

            // The Dashboard Content (Header + Feature List)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Hide header when a feature is active
                if (uiState.activeMode == null) {
                    Spacer(modifier = Modifier.height(32.dp))
                    Text(
                        text = "Jnanetra",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF673AB7) // Deep Purple Title
                    )
                    Text(
                        text = "AI-Powered Assistive Vision",
                        fontSize = 16.sp,
                        color = Color(0xFF9575CD)
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                }

                val modes = listOf(
                    Triple(DetectionMode.OBJECT_DETECTION, "Object Navigation", Icons.Default.Search),
                    Triple(DetectionMode.FULL_ASSISTANCE, "Path Navigation", Icons.Default.LocationOn),
                    Triple(DetectionMode.FACE_DETECTION, "Face Analysis", Icons.Default.Face),
                    Triple(DetectionMode.ENVIRONMENTAL_ANALYSIS, "Environmental Analysis", Icons.Default.Search)
                )

                if (uiState.activeMode == null) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(modes) { (mode, title, icon) ->
                            FeatureCard(
                                mode = mode,
                                title = title,
                                icon = icon,
                                isActive = false,
                                feedbackManager = feedbackManager
                            ) {
                                viewModel.setMode(mode)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFaceDialog) {
        AlertDialog(
            onDismissRequest = { showFaceDialog = false },
            title = { Text("Name this Person") },
            text = {
                TextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Enter Name") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (personName.isNotBlank()) {
                        viewModel.saveCurrentFace(personName)
                        showFaceDialog = false
                        personName = ""
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFaceDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeatureCard(
    mode: DetectionMode?,
    title: String,
    icon: ImageVector,
    isActive: Boolean,
    feedbackManager: FeedbackManager,
    onOpen: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { feedbackManager.speak(title) },
                onDoubleClick = { onOpen() }
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) Color(0xFFD1C4E9) else Color(0xFFEDE7F6) // Darker purple if active
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActive) 8.dp else 2.dp),
        border = if (isActive) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(Color(0xFF673AB7))) else null
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = Color(0xFF673AB7)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = title, 
                    fontWeight = FontWeight.Bold, 
                    fontSize = 18.sp, 
                    color = Color(0xFF311B92)
                )
                Text(
                    text = if (isActive) "Functionality Active - Double tap to change" else "Tap to hear, Double tap to start", 
                    fontSize = 12.sp, 
                    color = Color(0xFF7E57C2)
                )
            }
        }
    }
}

@Composable
fun CameraLayer(viewModel: VisionViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val analyzer = ImageAnalysis.Analyzer { imageProxy ->
                val bitmap = imageProxy.toBitmap()
                val rotation = imageProxy.imageInfo.rotationDegrees
                val rotatedBitmap = if (rotation != 0) {
                    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                } else bitmap
                
                viewModel.processImage(rotatedBitmap)
                imageProxy.close()
            }
            CameraManager(ctx, lifecycleOwner, previewView, analyzer).startCamera()
            previewView
        }
    )
}

@Composable
fun DetectionOverlay(state: VisionUiState) {
    val textPaint = remember {
        android.graphics.Paint().apply {
            textSize = 40f
            isFakeBoldText = true
        }
    }
    
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scaleX = size.width / state.frameWidth
        val scaleY = size.height / state.frameHeight

        state.results.forEach { result ->
            val rect = result.boundingBox
            val left = rect.left * scaleX
            val top = rect.top * scaleY
            val right = rect.right * scaleX
            val bottom = rect.bottom * scaleY
            
            drawRect(
                color = Color.Green,
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                style = Stroke(width = 8f)
            )

            drawContext.canvas.nativeCanvas.drawText(
                "${result.className} ${(result.score * 100).toInt()}%",
                left,
                top - 10f,
                textPaint.apply {
                    color = android.graphics.Color.GREEN
                }
            )
        }
    }
}
