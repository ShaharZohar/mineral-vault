package com.mineralvault.platform

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.mineralvault.data.IdGenerator
import com.mineralvault.model.MediaRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
actual fun rememberGalleryPhotoPicker(
    onPhotosPicked: (List<CapturedPhotoResult>) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestCallback by rememberUpdatedState(onPhotosPicked)

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val results = withContext(Dispatchers.IO) {
                val origDir = File(context.filesDir, "media/orig").apply { mkdirs() }
                uris.mapNotNull { uri ->
                    runCatching {
                        val photoId = IdGenerator.nextId()
                        val origFile = File(origDir, "$photoId.jpg")
                        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(origFile).use { output ->
                                input.copyTo(output)
                            }
                            true
                        } ?: false
                        if (!copied || !origFile.exists() || origFile.length() == 0L) {
                            origFile.delete()
                            return@runCatching null
                        }
                        generateDerivatives(context, photoId, MediaRole.DAYLIGHT, origFile)
                    }.getOrNull()
                }
            }
            if (results.isNotEmpty()) {
                latestCallback(results)
            }
        }
    }

    return remember(launcher) {
        {
            launcher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }
}

@Composable
actual fun CameraCaptureScreen(
    onPhotosConfirmed: (List<CapturedPhotoResult>) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!hasPermission) {
        CameraPermissionFallback(
            title = "Camera access needed to photograph specimens",
            onGrant = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onClose = onClose
        )
        return
    }

    var selectedRole by remember { mutableStateOf(MediaRole.DAYLIGHT) }
    var isCapturing by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    val captured = remember { mutableStateListOf<CapturedPhotoResult>() }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var evSlider by remember { mutableFloatStateOf(0f) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    val provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    runCatching {
                        provider.unbindAll()
                        boundCamera = provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageCapture
                        )
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        // Top Bar: Close + Photo Role Pills (gradient scrim + glassmorphic controls)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(top = 6.dp, bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onClose,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close camera",
                        tint = Color.White,
                        modifier = Modifier.padding(10.dp).size(20.dp)
                    )
                }
                Text(
                    text = "Specimen Capture",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (captured.isNotEmpty()) {
                    Button(
                        onClick = { onPhotosConfirmed(captured.toList()) },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Done (${captured.size})", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Spacer(Modifier.width(40.dp))
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MediaRole.entries) { role ->
                    val isSelected = selectedRole == role
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedRole = role },
                        label = { Text(role.displayName, style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Black.copy(alpha = 0.42f),
                            labelColor = Color.White,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color.White.copy(alpha = 0.35f),
                            selectedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }

        // Bottom Controls: Exposure slider with live EV readout, Filmstrip, Tactile Dual-Ring Shutter
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.9f))
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val expState = boundCamera?.cameraInfo?.exposureState
            if (expState != null && expState.isExposureCompensationSupported) {
                val range = expState.exposureCompensationRange
                val step = expState.exposureCompensationStep.toFloat()
                val evValue = evSlider.roundToInt() * step
                val evFormatted = if (evValue >= 0f) "+%.1f".format(evValue) else "%.1f".format(evValue)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "EV $evFormatted",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Slider(
                        value = evSlider,
                        onValueChange = { v ->
                            evSlider = v
                            val idx = v.roundToInt().coerceIn(range.lower, range.upper)
                            boundCamera?.cameraControl?.setExposureCompensationIndex(idx)
                        },
                        valueRange = range.lower.toFloat()..range.upper.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier.weight(1f).padding(start = 10.dp)
                    )
                }
            }

            if (captured.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(captured, key = { it.id }) { shot ->
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.5.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                        ) {
                            LocalPhotoImage(
                                path = shot.localThumb,
                                contentDescription = shot.role.displayName,
                                modifier = Modifier.fillMaxSize()
                            )
                            Text(
                                text = shot.role.displayName,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            if (statusText != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Text(
                        text = statusText!!,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Dual-Ring Shutter Button
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color.White, CircleShape)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(if (isCapturing) Color.White.copy(alpha = 0.45f) else Color.White)
                    .clickable(enabled = !isCapturing) {
                        isCapturing = true
                        statusText = "Saving ${selectedRole.displayName}..."
                        val photoId = IdGenerator.nextId()
                        val origDir = File(context.filesDir, "media/orig").apply { mkdirs() }
                        val origFile = File(origDir, "$photoId.jpg")
                        val outputOptions = ImageCapture.OutputFileOptions.Builder(origFile).build()
                        val roleForShot = selectedRole

                        imageCapture.takePicture(
                            outputOptions,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            generateDerivatives(context, photoId, roleForShot, origFile)
                                        }
                                        captured.add(result)
                                        statusText = null
                                        isCapturing = false
                                    }
                                }

                                override fun onError(exc: ImageCaptureException) {
                                    statusText = "Capture failed: ${exc.message}"
                                    isCapturing = false
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.CameraAlt,
                    contentDescription = "Take photo",
                    tint = Color.Black.copy(alpha = 0.85f),
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
actual fun QrScannerScreen(
    onQrScanned: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!hasPermission) {
        CameraPermissionFallback(
            title = "Camera access needed to scan specimen & box QR codes",
            onGrant = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onClose = onClose
        )
        return
    }

    var handled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            scanner.close()
            executor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    val provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analyzer ->
                            analyzer.setAnalyzer(executor) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (mediaImage != null && !handled) {
                                    val input = InputImage.fromMediaImage(
                                        mediaImage,
                                        imageProxy.imageInfo.rotationDegrees
                                    )
                                    scanner.process(input)
                                        .addOnSuccessListener { barcodes ->
                                            val code = barcodes.firstOrNull()?.rawValue
                                            if (!code.isNullOrBlank() && !handled) {
                                                handled = true
                                                onQrScanned(code)
                                            }
                                        }
                                        .addOnCompleteListener { imageProxy.close() }
                                } else {
                                    imageProxy.close()
                                }
                            }
                        }
                    runCatching {
                        provider.unbindAll()
                        boundCamera = provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        // Corner-Bracket Viewfinder Reticle
        val bracketColor = MaterialTheme.colorScheme.primary
        Canvas(
            modifier = Modifier
                .size(248.dp)
                .align(Alignment.Center)
        ) {
            val stroke = 4.dp.toPx()
            val len = 34.dp.toPx()
            val w = size.width
            val h = size.height
            // Top-left
            drawLine(bracketColor, Offset(0f, len), Offset(0f, 0f), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, 0f), Offset(len, 0f), stroke, StrokeCap.Round)
            // Top-right
            drawLine(bracketColor, Offset(w - len, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(w, 0f), Offset(w, len), stroke, StrokeCap.Round)
            // Bottom-left
            drawLine(bracketColor, Offset(0f, h - len), Offset(0f, h), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, h), Offset(len, h), stroke, StrokeCap.Round)
            // Bottom-right
            drawLine(bracketColor, Offset(w - len, h), Offset(w, h), stroke, StrokeCap.Round)
            drawLine(bracketColor, Offset(w, h), Offset(w, h - len), stroke, StrokeCap.Round)
        }

        // Top Bar with Close + Torch Toggle
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = onClose,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Close scanner",
                    tint = Color.White,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Text(
                text = "Scan QR Label",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
            if (hasFlash) {
                Surface(
                    onClick = {
                        torchEnabled = !torchEnabled
                        boundCamera?.cameraControl?.enableTorch(torchEnabled)
                    },
                    shape = CircleShape,
                    color = if (torchEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = "Toggle flashlight",
                        tint = Color.White,
                        modifier = Modifier.padding(10.dp).size(20.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(40.dp))
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.68f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp, start = 20.dp, end = 20.dp)
        ) {
            Text(
                text = "Point at a MineralVault QR label (mv:i:... or mv:l:...)",
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
actual fun QrCodeImage(
    payload: String,
    modifier: Modifier
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = payload) {
        value = withContext(Dispatchers.Default) {
            generateQrBitmap(payload, 512)?.asImageBitmap()
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = "QR code for $payload",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .background(Color.White, RoundedCornerShape(8.dp))
                .padding(6.dp)
        )
    } else {
        Box(modifier = modifier.background(Color.White, RoundedCornerShape(8.dp)))
    }
}

@Composable
actual fun LocalPhotoImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = withContext(Dispatchers.IO) {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

actual class LabelShareHelper(private val context: Context) {
    actual fun shareQrLabelPdf(title: String, subtitle: String?, payload: String) {
        val qrBitmap = generateQrBitmap(payload, 360) ?: return
        val pdf = PdfDocument()
        // 300pt x 180pt (~4.1 x 2.5 in) crisp specimen card / label
        val pageInfo = PdfDocument.PageInfo.Builder(300, 180, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        canvas.drawColor(AndroidColor.WHITE)

        val borderPaint = Paint().apply {
            color = AndroidColor.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        canvas.drawRect(6f, 6f, 294f, 174f, borderPaint)

        val scaledQr = Bitmap.createScaledBitmap(qrBitmap, 128, 128, false)
        canvas.drawBitmap(scaledQr, 16f, 26f, null)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.BLACK
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.DKGRAY
            textSize = 10f
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.GRAY
            textSize = 8f
            typeface = Typeface.MONOSPACE
        }

        val safeTitle = if (title.length > 22) title.take(21) + "…" else title
        canvas.drawText(safeTitle, 154f, 54f, titlePaint)
        if (!subtitle.isNullOrBlank()) {
            val safeSub = if (subtitle.length > 26) subtitle.take(25) + "…" else subtitle
            canvas.drawText(safeSub, 154f, 76f, subPaint)
        }
        canvas.drawText("MineralVault", 154f, 118f, subPaint)
        canvas.drawText(payload.take(24), 154f, 136f, monoPaint)

        pdf.finishPage(page)

        val labelsDir = File(context.cacheDir, "labels").apply { mkdirs() }
        val safeName = payload.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val pdfFile = File(labelsDir, "$safeName.pdf")
        FileOutputStream(pdfFile).use { pdf.writeTo(it) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "com.mineralvault.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "MineralVault Label - $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Print or Share QR Label").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

@Composable
private fun CameraPermissionFallback(
    title: String,
    onGrant: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onGrant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant Camera Permission")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onClose,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel")
            }
        }
    }
}

private fun generateQrBitmap(payload: String, sizePx: Int): Bitmap? = runCatching {
    val hints = mapOf(EncodeHintType.MARGIN to 1)
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
        val offset = y * sizePx
        for (x in 0 until sizePx) {
            pixels[offset + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    }
}.getOrNull()

private fun generateDerivatives(
    context: Context,
    photoId: String,
    role: MediaRole,
    origFile: File
): CapturedPhotoResult {
    val thumbDir = File(context.filesDir, "media/thumb").apply { mkdirs() }
    val prevDir = File(context.filesDir, "media/prev").apply { mkdirs() }
    val thumbFile = File(thumbDir, "$photoId.jpg")
    val prevFile = File(prevDir, "$photoId.jpg")

    val decoded = decodeOrientedBitmap(origFile)
    if (decoded != null) {
        saveScaled(decoded, 1600, prevFile, 88)
        saveScaled(decoded, 320, thumbFile, 82)
        decoded.recycle()
    } else {
        origFile.copyTo(prevFile, overwrite = true)
        origFile.copyTo(thumbFile, overwrite = true)
    }

    val digest = MessageDigest.getInstance("SHA-256")
    val hash = origFile.inputStream().use { input ->
        val buf = ByteArray(8192)
        var n: Int
        while (input.read(buf).also { n = it } > 0) digest.update(buf, 0, n)
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    return CapturedPhotoResult(
        id = photoId,
        role = role,
        localOrig = origFile.absolutePath,
        localThumb = thumbFile.absolutePath,
        localPrev = prevFile.absolutePath,
        sha256 = hash
    )
}

private fun decodeOrientedBitmap(file: File): Bitmap? {
    val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
    val orientation = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees == 0f) return raw
    val matrix = Matrix().apply { postRotate(degrees) }
    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    raw.recycle()
    return rotated
}

private fun saveScaled(src: Bitmap, maxEdge: Int, outFile: File, quality: Int) {
    val scale = minOf(1f, maxEdge.toFloat() / maxOf(src.width, src.height).toFloat())
    val target = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            src,
            (src.width * scale).roundToInt().coerceAtLeast(1),
            (src.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    } else {
        src
    }
    FileOutputStream(outFile).use { out ->
        target.compress(Bitmap.CompressFormat.JPEG, quality, out)
    }
    if (target !== src) target.recycle()
}
