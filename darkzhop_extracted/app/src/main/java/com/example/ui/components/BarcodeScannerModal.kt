package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.hardware.BarcodeFeedbackManager
import com.example.data.hardware.BarcodeScanStateMachine
import com.example.data.hardware.ScanFrameDecision
import com.example.data.model.CartItem
import com.example.data.model.ProductEntity
import com.example.ui.viewmodel.BarcodeScanOutcome
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/**
 * Scanner operating mode:
 * - [BILLING]: Resolves active products, updates cart atomically, keeps camera ready for next item.
 * - [CAPTURE_ONLY]: Captures a single barcode for Add/Edit Product without mutating billing cart.
 */
enum class BarcodeScannerMode {
    BILLING,
    CAPTURE_ONLY
}

/**
 * Production CameraX + ML Kit Barcode Scanner with:
 * - Absence-aware [BarcodeScanStateMachine] eliminating runaway stationary increments (POS-001)
 * - Accurate local beep & optional haptic feedback via [BarcodeFeedbackManager] (POS-008)
 * - Live cart quantity synchronization for `-` and `+` buttons inside result sheet
 * - Dedicated [BarcodeScannerMode.CAPTURE_ONLY] for Add/Edit Product
 */
@SuppressLint("UnsafeOptInUsageError")
@Composable
fun BarcodeScannerModal(
    availableProducts: List<ProductEntity>,
    cartItems: List<CartItem> = emptyList(),
    cartItemCount: Int = cartItems.sumOf { it.quantity },
    mode: BarcodeScannerMode = BarcodeScannerMode.BILLING,
    enableSound: Boolean = true,
    enableVibration: Boolean = true,
    currencySymbol: String = "₹",
    onBarcodeScanned: (String) -> Unit,
    onBillingBarcodeScan: ((String) -> BarcodeScanOutcome)? = null,
    onAdjustCartQuantity: ((Long, Int) -> Unit)? = null,
    onDismiss: () -> Unit,
    onViewCart: () -> Unit = onDismiss
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var isFlashOn by remember { mutableStateOf(false) }
    var localSoundEnabled by remember(enableSound) { mutableStateOf(enableSound) }
    var showManualInput by remember { mutableStateOf(false) }
    var manualBarcodeText by remember { mutableStateOf("") }

    // Last scan visual feedback state
    var lastScanOutcome by remember { mutableStateOf<BarcodeScanOutcome?>(null) }
    var lastScannedCode by remember { mutableStateOf<String?>(null) }
    var hasDeliveredCapture by remember { mutableStateOf(false) }

    // POS-001 state machine & POS-008 feedback manager
    val scanStateMachine = remember { BarcodeScanStateMachine() }
    val feedbackManager = remember { BarcodeFeedbackManager(context.applicationContext) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            scanStateMachine.reset()
            feedbackManager.release()
            cameraExecutor.shutdown()
        }
    }

    // Laser animation
    val infiniteTransition = rememberInfiniteTransition(label = "laser_scanner")
    val laserPosition by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_pos"
    )

    fun processAcceptedCode(cleanCode: String) {
        try {
            if (mode == BarcodeScannerMode.CAPTURE_ONLY) {
                if (hasDeliveredCapture) return
                hasDeliveredCapture = true
                lastScannedCode = cleanCode
                feedbackManager.playAcceptedScan(
                    enableSound = localSoundEnabled,
                    enableVibration = enableVibration
                )
                onBarcodeScanned(cleanCode)
                return
            }

            // BILLING mode
            lastScannedCode = cleanCode
            val outcome = if (onBillingBarcodeScan != null) {
                onBillingBarcodeScan(cleanCode)
            } else {
                val matched = availableProducts.firstOrNull {
                    it.barcode.equals(cleanCode, ignoreCase = true) ||
                        it.sku.equals(cleanCode, ignoreCase = true)
                }
                when {
                    matched == null -> BarcodeScanOutcome.NotFound(cleanCode)
                    !matched.isActive -> BarcodeScanOutcome.Inactive(matched)
                    matched.stockQuantity <= 0 && !matched.useRawMaterials ->
                        BarcodeScanOutcome.OutOfStock(matched, "${matched.name} is out of stock")
                    else -> {
                        onBarcodeScanned(cleanCode)
                        BarcodeScanOutcome.Added(matched, 1)
                    }
                }
            }

            lastScanOutcome = outcome
            when (outcome) {
                is BarcodeScanOutcome.Added -> {
                    feedbackManager.playAcceptedScan(
                        enableSound = localSoundEnabled,
                        enableVibration = enableVibration
                    )
                }
                is BarcodeScanOutcome.NotFound,
                is BarcodeScanOutcome.OutOfStock,
                is BarcodeScanOutcome.Inactive,
                is BarcodeScanOutcome.Invalid -> {
                    feedbackManager.playErrorScan(
                        enableSound = localSoundEnabled,
                        enableVibration = enableVibration
                    )
                }
            }
        } finally {
            scanStateMachine.onProcessingFinished(cleanCode)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F172A))
                .testTag("barcode_scanner_modal")
        ) {
            if (hasCameraPermission) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }

                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }

                                val barcodeScanner = BarcodeScanning.getClient()
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null) {
                                        val inputImage = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )
                                        barcodeScanner.process(inputImage)
                                            .addOnSuccessListener { barcodes ->
                                                val rawCodes = barcodes.mapNotNull { b ->
                                                    (b.rawValue ?: b.displayValue)?.trim()?.takeIf { it.isNotEmpty() }
                                                }
                                                val decision = scanStateMachine.onFrame(
                                                    detectedRawCodes = rawCodes,
                                                    timestampMs = System.currentTimeMillis()
                                                )
                                                if (decision is ScanFrameDecision.Accept) {
                                                    previewView.post {
                                                        processAcceptedCode(decision.normalizedCode)
                                                    }
                                                }
                                            }
                                            .addOnFailureListener { e ->
                                                Log.w("BarcodeScanner", "Barcode analysis error: ${e.message}")
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    } else {
                                        imageProxy.close()
                                    }
                                }

                                cameraProvider.unbindAll()
                                val camera = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageAnalysis
                                )
                                cameraInstance = camera
                            } catch (e: Exception) {
                                Log.e("BarcodeScanner", "Camera bind failed: ${e.message}")
                            }
                        }, ContextCompat.getMainExecutor(ctx))

                        previewView
                    }
                )
            } else {
                // Permission Request Fallback
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = "Camera Required",
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Camera Access Needed",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (mode == BarcodeScannerMode.CAPTURE_ONLY)
                            "Allow camera permission to scan a product barcode."
                        else
                            "To scan physical product barcodes directly into the billing cart, allow camera permission.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(48.dp)
                            .testTag("btn_grant_camera")
                    ) {
                        Text("Grant Camera Permission", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            // Viewfinder Reticle & Laser
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 280.dp, height = 190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(BorderStroke(2.dp, Color(0xFF22C55E)), RoundedCornerShape(16.dp))
                        .testTag("barcode_viewfinder")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val y = size.height * laserPosition
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFEF4444),
                                    Color(0xFFFF0000),
                                    Color(0xFFEF4444),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 3f
                        )
                    }
                }

                Text(
                    text = if (mode == BarcodeScannerMode.CAPTURE_ONLY)
                        "Align barcode to capture code"
                    else
                        "Align barcode — move item away to rescan same item",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 235.dp, start = 24.dp, end = 24.dp)
                        .background(Color(0x99000000), RoundedCornerShape(100.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Top App Bar: Back, Title, Sound Toggle, Flash Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x80000000))
                        .testTag("close_barcode_scanner")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Text(
                    text = if (mode == BarcodeScannerMode.CAPTURE_ONLY) "Capture Barcode" else "Barcode Scanner",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                    color = Color.White
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { localSoundEnabled = !localSoundEnabled },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x80000000))
                            .testTag("toggle_scan_sound")
                    ) {
                        Icon(
                            imageVector = if (localSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = if (localSoundEnabled) "Mute Scan Beep" else "Enable Scan Beep",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            isFlashOn = !isFlashOn
                            cameraInstance?.cameraControl?.enableTorch(isFlashOn)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isFlashOn) Color(0xFFF59E0B) else Color(0x80000000))
                            .testTag("toggle_flash")
                    ) {
                        Icon(
                            imageVector = if (isFlashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle Torch",
                            tint = if (isFlashOn) Color(0xFF0F172A) else Color.White
                        )
                    }
                }
            }

            // Bottom Floating Manual Entry Button when result card is hidden
            if (lastScanOutcome == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 36.dp, start = 24.dp, end = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = { showManualInput = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 440.dp)
                            .height(50.dp)
                            .testTag("btn_manual_barcode_entry"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Manual Entry", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            // Bottom Scanned Product Confirmation Card (Billing mode only)
            AnimatedVisibility(
                visible = mode == BarcodeScannerMode.BILLING && lastScanOutcome != null,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val outcome = lastScanOutcome
                val matchedProduct: ProductEntity? = when (outcome) {
                    is BarcodeScanOutcome.Added -> outcome.product
                    is BarcodeScanOutcome.OutOfStock -> outcome.product
                    is BarcodeScanOutcome.Inactive -> outcome.product
                    else -> null
                }
                val isSuccess = outcome is BarcodeScanOutcome.Added
                val liveCartQty = matchedProduct?.let { prod ->
                    cartItems.find { it.product.id == prod.id }?.quantity
                } ?: (outcome as? BarcodeScanOutcome.Added)?.newQuantity ?: 0

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(16.dp)
                        .testTag("card_scanned_product_result"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Status Pill
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSuccess) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (isSuccess) Color(0xFF16A34A) else Color(0xFFDC2626),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = when (outcome) {
                                        is BarcodeScanOutcome.Added -> "Product added to cart (Qty: $liveCartQty)"
                                        is BarcodeScanOutcome.OutOfStock -> outcome.message
                                        is BarcodeScanOutcome.Inactive -> "${outcome.product.name} is inactive/archived"
                                        is BarcodeScanOutcome.NotFound -> "Barcode not found (${outcome.code})"
                                        is BarcodeScanOutcome.Invalid -> "Invalid barcode"
                                        null -> ""
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSuccess) Color(0xFF15803D) else Color(0xFFB91C1C)
                                )
                            }
                        }

                        if (matchedProduct != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFEEF2FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (matchedProduct.imageUrl.isNotBlank()) {
                                        val imageModel: Any = remember(matchedProduct.imageUrl) {
                                            val file = java.io.File(matchedProduct.imageUrl)
                                            if (file.exists()) file else matchedProduct.imageUrl
                                        }
                                        coil.compose.AsyncImage(
                                            model = imageModel,
                                            contentDescription = matchedProduct.name,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.ShoppingBag,
                                            contentDescription = null,
                                            tint = Color(0xFF4F46E5),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = matchedProduct.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF0F172A)
                                    )
                                    Text(
                                        text = "SKU: ${matchedProduct.sku}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF64748B)
                                    )
                                    Text(
                                        text = "$currencySymbol%.2f".format(matchedProduct.sellingPrice),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF0F172A)
                                    )
                                }

                                if (isSuccess && onAdjustCartQuantity != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFF1F5F9))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (liveCartQty > 0) {
                                                    onAdjustCartQuantity(matchedProduct.id, -1)
                                                }
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
                                        }

                                        Text(
                                            text = "$liveCartQty",
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )

                                        IconButton(
                                            onClick = {
                                                onAdjustCartQuantity(matchedProduct.id, 1)
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Code '$lastScannedCode' is not linked to an active product. Add it in Catalogue or try manual entry.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF64748B)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    lastScanOutcome = null
                                    lastScannedCode = null
                                    scanStateMachine.reset()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("btn_scan_more"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                            ) {
                                Text("Scan Next", color = Color(0xFF0F172A), fontWeight = FontWeight.SemiBold)
                            }

                            Button(
                                onClick = {
                                    onDismiss()
                                    onViewCart()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("btn_view_cart_from_scanner"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                            ) {
                                Text(
                                    text = if (cartItemCount > 0) "View Cart ($cartItemCount)" else "View Cart",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Manual Entry Modal
            if (showManualInput) {
                Dialog(onDismissRequest = { showManualInput = false }) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Manual Barcode / SKU",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF0F172A)
                                )
                                IconButton(
                                    onClick = { showManualInput = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close")
                                }
                            }

                            OutlinedTextField(
                                value = manualBarcodeText,
                                onValueChange = { manualBarcodeText = it },
                                placeholder = { Text("e.g. 890123451001 or SKU-001") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_manual_barcode"),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val accepted = scanStateMachine.acceptManualInput(manualBarcodeText)
                                        if (accepted != null) {
                                            manualBarcodeText = ""
                                            showManualInput = false
                                            processAcceptedCode(accepted)
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF4F46E5),
                                    unfocusedBorderColor = Color(0xFFCBD5E1)
                                )
                            )

                            Button(
                                onClick = {
                                    val accepted = scanStateMachine.acceptManualInput(manualBarcodeText)
                                    if (accepted != null) {
                                        manualBarcodeText = ""
                                        showManualInput = false
                                        processAcceptedCode(accepted)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("btn_submit_manual_barcode"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                            ) {
                                Text(
                                    text = if (mode == BarcodeScannerMode.CAPTURE_ONLY) "Use Barcode" else "Add Product",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
