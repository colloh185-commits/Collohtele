package telefam.company.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size as AndroidSize
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val ScannerCrimson = Color(0xFFE60023)

@Composable
fun TelefamQrScannerScreen(
  isSubmitting: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onEnterCodeInstead: () -> Unit,
  onQrScanned: (String) -> Unit,
) {
  BackHandler(enabled = true, onBack = onBack)

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val haptics = LocalHapticFeedback.current

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED,
    )
  }
  var torchEnabled by remember { mutableStateOf(false) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var cameraError by remember { mutableStateOf<String?>(null) }
  val detectedLock = remember { AtomicBoolean(false) }

  LaunchedEffect(isSubmitting, errorMessage) {
    if (!isSubmitting && errorMessage != null) {
      detectedLock.set(false)
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasCameraPermission = granted
  }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val scanTransition = rememberInfiniteTransition(label = "qr_scan_beam")
  val beamProgress by scanTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2000, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "beam_y",
  )

  val executor = remember { Executors.newSingleThreadExecutor() }
  val barcodeScanner = remember {
    BarcodeScanning.getClient(
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .build(),
    )
  }

  DisposableEffect(Unit) {
    onDispose {
      runCatching { barcodeScanner.close() }
      runCatching { executor.shutdown() }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .testTag("qr_scanner_screen"),
  ) {
    if (hasCameraPermission && cameraError == null) {
      AndroidView(
        factory = { ctx ->
          PreviewView(ctx).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
          }
        },
        modifier = Modifier.fillMaxSize(),
        update = { previewView ->
          if (boundCamera == null) {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener(
              {
                runCatching {
                  val provider = providerFuture.get()
                  val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                  }
                  val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(AndroidSize(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                  analysis.setAnalyzer(executor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null && !detectedLock.get()) {
                      val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                      barcodeScanner.process(input)
                        .addOnSuccessListener { barcodes ->
                          val match = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                          if (!match.isNullOrBlank() && detectedLock.compareAndSet(false, true)) {
                            previewView.post {
                              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                              onQrScanned(match)
                            }
                          }
                        }
                        .addOnCompleteListener {
                          imageProxy.close()
                        }
                    } else {
                      imageProxy.close()
                    }
                  }

                  provider.unbindAll()
                  boundCamera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                  )
                }.onFailure {
                  cameraError = "Camera unavailable on this device."
                }
              },
              ContextCompat.getMainExecutor(context),
            )
          }
        },
      )

      // Dark Vignette + Rounded Square Cutout + Crimson Corner Brackets + Sweeping Beam
      Canvas(modifier = Modifier.fillMaxSize()) {
        val boxSide = size.minDimension * 0.68f
        val left = (size.width - boxSide) / 2f
        val top = (size.height - boxSide) / 2f - size.height * 0.04f
        val cutoutRect = RoundRect(
          rect = Rect(left, top, left + boxSide, top + boxSide),
          cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
        )
        val cutoutPath = Path().apply { addRoundRect(cutoutRect) }

        clipPath(cutoutPath, clipOp = ClipOp.Difference) {
          drawRect(color = Color.Black.copy(alpha = 0.62f))
        }

        // Subtle outer border
        drawRoundRect(
          color = Color.White.copy(alpha = 0.25f),
          topLeft = Offset(left, top),
          size = Size(boxSide, boxSide),
          cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
          style = Stroke(width = 1.2.dp.toPx()),
        )

        // Glowing crimson corner brackets
        val strokeW = 4.dp.toPx()
        val arm = 30.dp.toPx()
        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val tl = Path().apply {
          moveTo(left, top + arm)
          lineTo(left, top + 12.dp.toPx())
          quadraticTo(left, top, left + 12.dp.toPx(), top)
          lineTo(left + arm, top)
        }
        val tr = Path().apply {
          moveTo(left + boxSide - arm, top)
          lineTo(left + boxSide - 12.dp.toPx(), top)
          quadraticTo(left + boxSide, top, left + boxSide, top + 12.dp.toPx())
          lineTo(left + boxSide, top + arm)
        }
        val bl = Path().apply {
          moveTo(left, top + boxSide - arm)
          lineTo(left, top + boxSide - 12.dp.toPx())
          quadraticTo(left, top + boxSide, left + 12.dp.toPx(), top + boxSide)
          lineTo(left + arm, top + boxSide)
        }
        val br = Path().apply {
          moveTo(left + boxSide - arm, top + boxSide)
          lineTo(left + boxSide - 12.dp.toPx(), top + boxSide)
          quadraticTo(left + boxSide, top + boxSide, left + boxSide, top + boxSide - 12.dp.toPx())
          lineTo(left + boxSide, top + boxSide - arm)
        }
        listOf(tl, tr, bl, br).forEach { drawPath(it, ScannerCrimson, style = stroke) }

        // Sweeping crimson laser line
        val pad = 16.dp.toPx()
        val y = top + pad + (boxSide - pad * 2f) * beamProgress
        drawLine(
          brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, ScannerCrimson, Color(0xFFFF4D67), ScannerCrimson, Color.Transparent),
            startX = left + pad,
            endX = left + boxSide - pad,
          ),
          start = Offset(left + pad, y),
          end = Offset(left + boxSide - pad, y),
          strokeWidth = 3.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    } else {
      // Permission denied or camera unavailable fallback
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0xFF1A1A1F),
          modifier = Modifier.size(68.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            LinkScanIcon(color = ScannerCrimson, modifier = Modifier.size(32.dp))
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = cameraError ?: "Camera access required",
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        if (cameraError == null) {
          Button(
            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScannerCrimson, contentColor = Color.White),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("qr_scanner_grant_permission_button"),
          ) {
            Text("Enable Camera", fontWeight = FontWeight.Bold)
          }
          Spacer(modifier = Modifier.height(10.dp))
        }
        OutlinedButton(
          onClick = onEnterCodeInstead,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.2.dp, ScannerCrimson),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        ) {
          LinkKeyboardIcon(color = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Enter Code Instead", color = Color.White, fontWeight = FontWeight.Bold)
        }
      }
    }

    // Top Chrome Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .align(Alignment.TopCenter),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.52f),
        modifier = Modifier
          .size(48.dp)
          .clickable(onClick = onBack)
          .testTag("qr_scanner_back_button")
          .semantics { contentDescription = "Close scanner" },
      ) {
        Box(contentAlignment = Alignment.Center) {
          LinkArrowLeftIcon(color = Color.White, modifier = Modifier.size(22.dp))
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Scan QR Code",
        color = Color.White,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f),
      )
      if (hasCameraPermission && cameraError == null) {
        Surface(
          shape = CircleShape,
          color = if (torchEnabled) ScannerCrimson else Color.Black.copy(alpha = 0.52f),
          modifier = Modifier
            .size(48.dp)
            .clickable {
              torchEnabled = !torchEnabled
              runCatching { boundCamera?.cameraControl?.enableTorch(torchEnabled) }
            }
            .testTag("qr_scanner_torch_button")
            .semantics { contentDescription = "Toggle flashlight" },
        ) {
          Box(contentAlignment = Alignment.Center) {
            TorchIcon(color = Color.White, modifier = Modifier.size(20.dp))
          }
        }
      }
    }

    // Bottom Action Overlay
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (isSubmitting) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color.Black.copy(alpha = 0.72f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ScannerCrimson)
            Text("Verifying QR code", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      } else if (!errorMessage.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = ScannerCrimson.copy(alpha = 0.90f),
        ) {
          Text(
            text = errorMessage,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
          )
        }
      }

      if (hasCameraPermission && cameraError == null) {
        Surface(
          onClick = onEnterCodeInstead,
          shape = RoundedCornerShape(26.dp),
          color = Color.Black.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          modifier = Modifier
            .height(48.dp)
            .testTag("qr_scanner_enter_code_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            LinkKeyboardIcon(color = Color.White, modifier = Modifier.size(18.dp))
            Text("Enter Code Instead", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun TorchIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val bolt = Path().apply {
      moveTo(w * 0.56f, h * 0.10f)
      lineTo(w * 0.20f, h * 0.55f)
      lineTo(w * 0.48f, h * 0.55f)
      lineTo(w * 0.42f, h * 0.90f)
      lineTo(w * 0.80f, h * 0.45f)
      lineTo(w * 0.52f, h * 0.45f)
      close()
    }
    drawPath(bolt, color)
  }
}
