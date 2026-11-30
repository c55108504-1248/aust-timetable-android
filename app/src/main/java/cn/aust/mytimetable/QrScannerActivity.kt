package cn.aust.mytimetable

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class QrScannerActivity : ComponentActivity() {
    companion object {
        const val EXTRA_SCAN_RESULT = "scan_result"
    }

    private val delivered = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            QrScannerScreen(
                onResult = { value -> deliverAndFinish(value) },
                onCancel = {
                    setResult(RESULT_CANCELED)
                    finish()
                },
            )
        }
    }

    private fun deliverAndFinish(value: String) {
        if (delivered.compareAndSet(false, true)) {
            setResult(RESULT_OK, Intent().putExtra(EXTRA_SCAN_RESULT, value))
            finish()
        }
    }
}

@Composable
private fun QrScannerScreen(
    onResult: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var currentZoom by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(5f) }
    var hasFlash by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var hintMessage by remember { mutableStateOf<String?>(null) }
    val closed = remember { AtomicBoolean(false) }
    var providerRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var analysisRef by remember { mutableStateOf<ImageAnalysis?>(null) }

    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build(),
        )
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            closed.set(true)
            analysisRef?.clearAnalyzer()
            runCatching { providerRef?.unbindAll() }
            analysisExecutor.execute {
                runCatching { scanner.close() }
            }
            analysisExecutor.shutdown()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val albumLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null || closed.get()) return@rememberLauncherForActivityResult
        hintMessage = "正在识别相册图片…"
        try {
            val image = InputImage.fromFilePath(context, uri)
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val found = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                    if (found != null) {
                        onResult(found)
                    } else {
                        hintMessage = "未在所选图片中识别到二维码"
                    }
                }
                .addOnFailureListener {
                    hintMessage = "图片识别失败，请换一张清晰的二维码图片"
                }
        } catch (_: Exception) {
            hintMessage = "无法读取所选图片"
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun applyZoom(target: Float) {
        val low = minOf(minZoom, maxZoom)
        val high = maxOf(minZoom, maxZoom)
        val clamped = target.coerceIn(low, high)
        cameraRef?.cameraControl?.setZoomRatio(clamped)
        currentZoom = clamped
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener({
                        if (closed.get()) return@addListener
                        val provider = try {
                            providerFuture.get()
                        } catch (_: Exception) {
                            hintMessage = "无法初始化相机，请重试或从相册识图"
                            return@addListener
                        }
                        providerRef = provider
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val resolutionSelector = ResolutionSelector.Builder()
                            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                            .build()
                        val analysis = ImageAnalysis.Builder()
                            .setResolutionSelector(resolutionSelector)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysisRef = analysis
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            processCameraImage(imageProxy, scanner, closed, onResult)
                        }
                        try {
                            val selector = when {
                                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                                else -> null
                            }
                            if (selector == null) {
                                hintMessage = "未检测到可用摄像头，请使用下方「相册识图」"
                                return@addListener
                            }
                            provider.unbindAll()
                            val bound = provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                            cameraRef = bound
                            hasFlash = bound.cameraInfo.hasFlashUnit()
                            bound.cameraInfo.zoomState.observe(lifecycleOwner) { zoomState ->
                                if (zoomState != null) {
                                    minZoom = zoomState.minZoomRatio
                                    maxZoom = zoomState.maxZoomRatio
                                    currentZoom = zoomState.zoomRatio
                                }
                            }
                        } catch (_: Exception) {
                            hintMessage = "相机启动失败，请重试或从相册识图"
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(minZoom, maxZoom) {
                        detectTransformGestures { _, _, zoomChange, _ ->
                            if (zoomChange != 1f) {
                                applyZoom(currentZoom * zoomChange)
                            }
                        }
                    },
            )

            ScannerViewfinderOverlay(Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        "需要相机权限以进行原生扫码签到",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        "支持 1x / 2x / 5x 变焦远距离扫码，也可直接从相册选取二维码。",
                        color = Color(0xFF94A3B8),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A63EB)),
                    ) {
                        Text("授予相机权限", color = Color.White)
                    }
                    OutlinedButton(onClick = { albumLauncher.launch("image/*") }) {
                        Text("从相册识别二维码", color = Color.White)
                    }
                }
            }
        }

        // Top toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.background(Color(0x66000000), CircleShape),
            ) {
                Icon(AppIcons.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("原生扫码签到", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("支持 1x / 2x / 5x 变焦与双指缩放", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            }
        }

        // Bottom controls (Zoom presets + Torch + Album)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            hintMessage?.let { msg ->
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xB30F172A)) {
                    Text(
                        msg,
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            if (hasCameraPermission) {
                Text(
                    String.format(Locale.US, "当前变焦 %.1fx", currentZoom),
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp,
                )

                val highPreset = if (maxZoom >= 5f) 5f else maxZoom.coerceAtLeast(2f)
                val presets = buildList {
                    add(1f to "1x")
                    if (maxZoom >= 1.8f) add(2f.coerceAtMost(maxZoom) to "2x")
                    if (highPreset > 2.2f) {
                        val label = if (highPreset >= 5f) "5x" else String.format(Locale.US, "%.1fx", highPreset)
                        add(highPreset to label)
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    presets.forEach { (ratio, label) ->
                        val active = kotlin.math.abs(currentZoom - ratio) < 0.25f
                        Surface(
                            onClick = { applyZoom(ratio) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (active) Color(0xFF1A63EB) else Color(0x881E293B),
                            border = BorderStroke(1.dp, if (active) Color(0xFF93C5FD) else Color(0x55FFFFFF)),
                        ) {
                            Text(
                                label,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasCameraPermission && hasFlash) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = {
                                val next = !torchOn
                                torchOn = next
                                cameraRef?.cameraControl?.enableTorch(next)
                            },
                            modifier = Modifier
                                .size(50.dp)
                                .background(if (torchOn) Color(0xFF1A63EB) else Color(0x881E293B), CircleShape),
                        ) {
                            Icon(
                                if (torchOn) AppIcons.FlashOn else AppIcons.FlashOff,
                                contentDescription = "手电筒",
                                tint = Color.White,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(if (torchOn) "关闭照明" else "手电筒", color = Color(0xFFE2E8F0), fontSize = 11.sp)
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { albumLauncher.launch("image/*") },
                        modifier = Modifier
                            .size(50.dp)
                            .background(Color(0x881E293B), CircleShape),
                    ) {
                        Icon(AppIcons.PhotoLibrary, contentDescription = "相册识图", tint = Color.White)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("相册识图", color = Color(0xFFE2E8F0), fontSize = 11.sp)
                }
            }
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun processCameraImage(
    imageProxy: androidx.camera.core.ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    closed: AtomicBoolean,
    onResult: (String) -> Unit,
) {
    if (closed.get()) {
        imageProxy.close()
        return
    }
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    try {
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                if (raw != null) {
                    onResult(raw)
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    } catch (_: Exception) {
        imageProxy.close()
    }
}

@Composable
private fun ScannerViewfinderOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scanLine")
    val lineProgress by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scanProgress",
    )

    BoxWithConstraints(modifier) {
        val frameSizeDp = if (maxWidth >= 600.dp) 300.dp else 252.dp
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            val framePx = frameSizeDp.toPx().coerceAtMost(minOf(size.width, size.height) * 0.72f)
            val left = (size.width - framePx) / 2f
            val top = (size.height - framePx) / 2f - 24.dp.toPx()
            val radius = 16.dp.toPx()

            // Dark scrim
            drawRect(Color(0x8A000000))
            // Transparent cutout
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset(left, top),
                size = Size(framePx, framePx),
                cornerRadius = CornerRadius(radius, radius),
                blendMode = BlendMode.Clear,
            )

            // Corner brackets
            val cornerLen = 26.dp.toPx()
            val stroke = 3.5.dp.toPx()
            val accent = Color(0xFF4F8CFF)
            // Top-left
            drawLine(accent, Offset(left, top + cornerLen), Offset(left, top), stroke, StrokeCap.Round)
            drawLine(accent, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
            // Top-right
            drawLine(accent, Offset(left + framePx - cornerLen, top), Offset(left + framePx, top), stroke, StrokeCap.Round)
            drawLine(accent, Offset(left + framePx, top), Offset(left + framePx, top + cornerLen), stroke, StrokeCap.Round)
            // Bottom-left
            drawLine(accent, Offset(left, top + framePx - cornerLen), Offset(left, top + framePx), stroke, StrokeCap.Round)
            drawLine(accent, Offset(left, top + framePx), Offset(left + cornerLen, top + framePx), stroke, StrokeCap.Round)
            // Bottom-right
            drawLine(accent, Offset(left + framePx - cornerLen, top + framePx), Offset(left + framePx, top + framePx), stroke, StrokeCap.Round)
            drawLine(accent, Offset(left + framePx, top + framePx - cornerLen), Offset(left + framePx, top + framePx), stroke, StrokeCap.Round)

            // Animated horizontal laser line
            val lineY = top + framePx * lineProgress
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color(0xFF60A5FA), Color(0xFF93C5FD), Color(0xFF60A5FA), Color.Transparent),
                    startX = left + 12.dp.toPx(),
                    endX = left + framePx - 12.dp.toPx(),
                ),
                start = Offset(left + 12.dp.toPx(), lineY),
                end = Offset(left + framePx - 12.dp.toPx(), lineY),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
