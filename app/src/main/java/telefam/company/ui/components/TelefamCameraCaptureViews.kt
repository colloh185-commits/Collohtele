package telefam.company.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.telefam.company.app.R
import telefam.company.moderation.LivenessPoseTarget
import telefam.company.moderation.LivenessStepSpec
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamPureWhite
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.math.abs

private val OvalClipShape = GenericShape { size, _ ->
  addOval(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
}

@Composable
private fun CameraPermissionGate(
  darkMode: Boolean,
  onBack: () -> Unit,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  var hasPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
    )
  }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    hasPermission = granted
  }
  LaunchedEffect(Unit) {
    if (!hasPermission) {
      launcher.launch(Manifest.permission.CAMERA)
    }
  }
  if (hasPermission) {
    content()
  } else {
    val bg = if (darkMode) Color(0xFF1F222A) else Color(0xFFF8F9FB)
    val fg = if (darkMode) TelefamPureWhite else Color(0xFF15171C)
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(bg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = stringResource(R.string.mod_camera_permission_title),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = fg,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(20.dp))
      Button(
        onClick = { launcher.launch(Manifest.permission.CAMERA) },
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson, contentColor = TelefamPureWhite),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("mod_allow_camera_button"),
      ) {
        Text(text = stringResource(R.string.mod_allow_camera), fontWeight = FontWeight.SemiBold)
      }
      Spacer(modifier = Modifier.height(12.dp))
      OutlinedButton(
        onClick = {
          runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
              data = Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("mod_open_camera_settings_button"),
      ) {
        Text(text = stringResource(R.string.mod_open_settings), color = fg)
      }
      Spacer(modifier = Modifier.height(8.dp))
      TextButton(
        onClick = onBack,
        modifier = Modifier
          .height(48.dp)
          .testTag("mod_camera_permission_back"),
      ) {
        Text(text = stringResource(R.string.cd_back), color = fg)
      }
    }
  }
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun LiveSelfieLivenessCamera(
  activeStep: LivenessStepSpec?,
  completedSteps: Int,
  totalSteps: Int,
  isUploading: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onStepCaptured: (
    faceCount: Int,
    yawDeg: Float,
    pitchDeg: Float,
    rollDeg: Float,
    holdMs: Long,
    motionDeltaDeg: Float,
    leftEyeOpenProb: Float,
    rightEyeOpenProb: Float,
    brightness: Float,
    jpegBytes: ByteArray,
  ) -> Unit,
) {
  CameraPermissionGate(darkMode = true, onBack = onBack) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val faceDetector = remember {
      FaceDetection.getClient(
        FaceDetectorOptions.Builder()
          .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
          .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
          .setMinFaceSize(0.24f)
          .build(),
      )
    }

    var faceCount by remember { mutableIntStateOf(0) }
    var lastYaw by remember { mutableFloatStateOf(0f) }
    var lastPitch by remember { mutableFloatStateOf(0f) }
    var prevFrameYaw by remember { mutableFloatStateOf(0f) }
    var prevFramePitch by remember { mutableFloatStateOf(0f) }
    var cumulativeMotionDeg by remember { mutableFloatStateOf(0f) }
    var holdStartedAtMs by remember(activeStep?.stepIndex) { mutableLongStateOf(0L) }
    var currentHoldProgress by remember(activeStep?.stepIndex) { mutableFloatStateOf(0f) }
    var captureTriggeredForStep by remember(activeStep?.stepIndex) { mutableStateOf(false) }
    var cameraHardwareError by remember { mutableStateOf<String?>(null) }
    val cameraUnavailableMsg = stringResource(R.string.mod_camera_unavailable)

    val imageCapture = remember {
      ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .build()
    }
    val previewView = remember {
      PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      }
    }

    DisposableEffect(Unit) {
      onDispose {
        runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
        runCatching { faceDetector.close() }
        cameraExecutor.shutdown()
      }
    }

    LaunchedEffect(lifecycleOwner) {
      val future = ProcessCameraProvider.getInstance(context)
      future.addListener({
        val provider = runCatching { future.get() }.getOrNull() ?: return@addListener
        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val analysis = ImageAnalysis.Builder()
          .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
          .build()

        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
          val mediaImage = imageProxy.image
          if (mediaImage == null) {
            imageProxy.close()
            return@setAnalyzer
          }
          val brightness = estimateLuma(imageProxy)
          val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
          faceDetector.process(inputImage)
            .addOnSuccessListener { faces ->
              val count = faces.size
              faceCount = count
              val step = activeStep
              if (count == 1 && step != null && !captureTriggeredForStep && !isUploading) {
                val face = faces[0]
                val yaw = face.headEulerAngleY
                val pitch = face.headEulerAngleX
                val roll = face.headEulerAngleZ
                val delta = abs(yaw - prevFrameYaw) + abs(pitch - prevFramePitch)
                if (prevFrameYaw != 0f || prevFramePitch != 0f) {
                  cumulativeMotionDeg = (cumulativeMotionDeg + delta).coerceAtMost(180f)
                }
                prevFrameYaw = yaw
                prevFramePitch = pitch
                lastYaw = yaw
                lastPitch = pitch

                val requiredYaw = maxOf(step.minYawDeg, 19.0f)
                val requiredPitch = maxOf(step.minPitchDeg, 13.0f)
                val matched = when (step.pose) {
                  LivenessPoseTarget.TURN_RIGHT -> yaw <= -requiredYaw
                  LivenessPoseTarget.TURN_LEFT -> yaw >= requiredYaw
                  LivenessPoseTarget.LOOK_UP -> pitch >= requiredPitch
                }
                val nowMs = System.currentTimeMillis()
                if (matched) {
                  if (holdStartedAtMs == 0L) holdStartedAtMs = nowMs
                  val elapsed = nowMs - holdStartedAtMs
                  val targetHold = maxOf(step.minHoldMs, 600L)
                  currentHoldProgress = (elapsed.toFloat() / targetHold.toFloat()).coerceIn(0f, 1f)
                  if (elapsed >= targetHold && cumulativeMotionDeg >= 4.0f) {
                    captureTriggeredForStep = true
                    val leftEye = face.leftEyeOpenProbability ?: 0.9f
                    val rightEye = face.rightEyeOpenProbability ?: 0.9f
                    captureInMemoryJpeg(
                      imageCapture = imageCapture,
                      executor = cameraExecutor,
                      maxDim = 720,
                    ) { bytes ->
                      if (bytes != null) {
                        // Normalize ML Kit front-camera Euler Y sign (+=left, -=right) to server canonical yaw (+=right, -=left)
                        val canonicalYaw = -yaw
                        onStepCaptured(
                          count,
                          canonicalYaw,
                          pitch,
                          roll,
                          elapsed,
                          cumulativeMotionDeg,
                          leftEye,
                          rightEye,
                          brightness,
                          bytes,
                        )
                      } else {
                        captureTriggeredForStep = false
                      }
                    }
                  }
                } else {
                  holdStartedAtMs = 0L
                  currentHoldProgress = 0f
                }
              } else if (count != 1) {
                holdStartedAtMs = 0L
                currentHoldProgress = 0f
              }
            }
            .addOnCompleteListener {
              imageProxy.close()
            }
        }

        val selector = when {
          runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) ->
            CameraSelector.DEFAULT_FRONT_CAMERA
          runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false) ->
            CameraSelector.DEFAULT_BACK_CAMERA
          else -> null
        }
        if (selector == null) {
          cameraHardwareError = cameraUnavailableMsg
          return@addListener
        }
        runCatching {
          provider.unbindAll()
          provider.bindToLifecycle(
            lifecycleOwner,
            selector,
            preview,
            imageCapture,
            analysis,
          )
        }.onFailure {
          cameraHardwareError = cameraUnavailableMsg
        }
      }, ContextCompat.getMainExecutor(context))
    }

    val totalSweepTarget = remember(completedSteps, totalSteps, currentHoldProgress) {
      val safeTotal = totalSteps.coerceAtLeast(1)
      ((completedSteps.toFloat() + currentHoldProgress) / safeTotal.toFloat()).coerceIn(0.06f, 1f)
    }
    val animatedSweep by animateFloatAsState(
      targetValue = totalSweepTarget * 360f,
      animationSpec = tween(durationMillis = 220),
      label = "liveness_ring_sweep",
    )

    val promptText = when {
      isUploading -> stringResource(R.string.mod_liveness_verifying)
      faceCount != 1 -> stringResource(R.string.mod_liveness_center_face)
      currentHoldProgress > 0.1f -> stringResource(R.string.mod_liveness_hold_steady)
      activeStep?.pose == LivenessPoseTarget.TURN_RIGHT -> stringResource(R.string.mod_liveness_pose_right)
      activeStep?.pose == LivenessPoseTarget.TURN_LEFT -> stringResource(R.string.mod_liveness_pose_left)
      activeStep?.pose == LivenessPoseTarget.LOOK_UP -> stringResource(R.string.mod_liveness_pose_up)
      else -> stringResource(R.string.mod_liveness_center_face)
    }

    // Charcoal background matching the video selfie reference
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFF282B33))
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(12.dp)
          .size(48.dp)
          .testTag("liveness_camera_back"),
      ) {
        Text("<", color = TelefamPureWhite, fontSize = 22.sp, fontWeight = FontWeight.Medium)
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier = Modifier
            .size(width = 250.dp, height = 328.dp),
          contentAlignment = Alignment.Center,
        ) {
          AndroidView(
            factory = { previewView },
            modifier = Modifier
              .fillMaxSize()
              .padding(8.dp)
              .clip(OvalClipShape),
          )
          Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 5.dp.toPx()
            drawOval(
              color = Color.White.copy(alpha = 0.25f),
              topLeft = Offset(strokeW / 2f, strokeW / 2f),
              size = Size(size.width - strokeW, size.height - strokeW),
              style = Stroke(width = strokeW),
            )
            drawArc(
              color = Color(0xFF34C759),
              startAngle = -90f,
              sweepAngle = animatedSweep,
              useCenter = false,
              topLeft = Offset(strokeW / 2f, strokeW / 2f),
              size = Size(size.width - strokeW, size.height - strokeW),
              style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
          }
          if (isUploading) {
            CircularProgressIndicator(color = Color(0xFF34C759))
          }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
          text = promptText,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = TelefamPureWhite,
          textAlign = TextAlign.Center,
        )
        val activeErr = cameraHardwareError ?: errorMessage
        if (!activeErr.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = activeErr,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFCA5A5),
            textAlign = TextAlign.Center,
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = "${(completedSteps + 1).coerceAtMost(totalSteps.coerceAtLeast(1))} / ${totalSteps.coerceAtLeast(1)}",
          style = MaterialTheme.typography.labelMedium,
          color = Color(0xFFD1D5DB),
        )
      }
    }
  }
}

@Composable
fun IdentityDocumentScannerCamera(
  title: String,
  subtitle: String,
  capturedBytes: ByteArray?,
  isLastSide: Boolean,
  isFlashEnabled: Boolean,
  useFrontCamera: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onClose: () -> Unit,
  onToggleFlash: () -> Unit,
  onFlipCamera: () -> Unit,
  onCapturedBytes: (ByteArray) -> Unit,
  onRetake: () -> Unit,
  onConfirmSend: () -> Unit,
) {
  CameraPermissionGate(darkMode = false, onBack = onBack) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    val imageCapture = remember {
      ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .build()
    }
    val previewView = remember {
      PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      }
    }

    LaunchedEffect(isFlashEnabled, boundCamera) {
      boundCamera?.cameraControl?.enableTorch(isFlashEnabled && !useFrontCamera)
    }

    DisposableEffect(Unit) {
      onDispose {
        runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
        cameraExecutor.shutdown()
      }
    }

    var cameraHardwareError by remember { mutableStateOf<String?>(null) }
    val cameraUnavailableMsg = stringResource(R.string.mod_camera_unavailable)

    LaunchedEffect(lifecycleOwner, useFrontCamera, capturedBytes == null) {
      if (capturedBytes != null) return@LaunchedEffect
      val future = ProcessCameraProvider.getInstance(context)
      future.addListener({
        val provider = runCatching { future.get() }.getOrNull()
        if (provider == null) {
          cameraHardwareError = cameraUnavailableMsg
          return@addListener
        }
        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val preferred = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val fallback = if (useFrontCamera) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        val selector = when {
          runCatching { provider.hasCamera(preferred) }.getOrDefault(false) -> preferred
          runCatching { provider.hasCamera(fallback) }.getOrDefault(false) -> fallback
          else -> null
        }
        if (selector == null) {
          cameraHardwareError = cameraUnavailableMsg
          return@addListener
        }
        runCatching {
          provider.unbindAll()
          boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
          boundCamera?.cameraControl?.enableTorch(isFlashEnabled && !useFrontCamera)
        }.onFailure {
          cameraHardwareError = cameraUnavailableMsg
        }
      }, ContextCompat.getMainExecutor(context))
    }

    val previewBitmap = remember(capturedBytes) {
      capturedBytes?.let { bytes ->
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
      }
    }

    val bg = MaterialTheme.colorScheme.background
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(bg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.size(48.dp).testTag("id_scanner_back"),
        ) {
          Text("←", color = onBg, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.size(48.dp).testTag("id_scanner_close"),
        ) {
          Text("✕", color = onBg, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = Color(0xFF103554).let { if (MaterialTheme.colorScheme.background.red < 0.2f) onBg else it },
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = muted,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.weight(1f))

      // Corner-bracketed ID Card Frame
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1.56f)
          .padding(6.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF101217)),
        ) {
          if (previewBitmap != null) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            AndroidView(
              factory = { previewView },
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
        // Crisp corner L-brackets matching reference
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val len = 22.dp.toPx()
          val sw = 2.6.dp.toPx()
          val bracketColor = onBg
          // Top-left
          drawLine(bracketColor, Offset(0f, 0f), Offset(len, 0f), sw, cap = StrokeCap.Square)
          drawLine(bracketColor, Offset(0f, 0f), Offset(0f, len), sw, cap = StrokeCap.Square)
          // Top-right
          drawLine(bracketColor, Offset(w, 0f), Offset(w - len, 0f), sw, cap = StrokeCap.Square)
          drawLine(bracketColor, Offset(w, 0f), Offset(w, len), sw, cap = StrokeCap.Square)
          // Bottom-left
          drawLine(bracketColor, Offset(0f, h), Offset(len, h), sw, cap = StrokeCap.Square)
          drawLine(bracketColor, Offset(0f, h), Offset(0f, h - len), sw, cap = StrokeCap.Square)
          // Bottom-right
          drawLine(bracketColor, Offset(w, h), Offset(w - len, h), sw, cap = StrokeCap.Square)
          drawLine(bracketColor, Offset(w, h), Offset(w, h - len), sw, cap = StrokeCap.Square)
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = stringResource(R.string.mod_scan_whole_id_warning),
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = TelefamCrimson,
        textAlign = TextAlign.Center,
      )
      val activeErr = cameraHardwareError ?: errorMessage
      if (!activeErr.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = activeErr,
          style = MaterialTheme.typography.bodySmall,
          color = TelefamCrimson,
          textAlign = TextAlign.Center,
        )
      }

      Spacer(modifier = Modifier.weight(1f))

      // Flash - Shutter - Flip controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onToggleFlash,
          modifier = Modifier.size(48.dp).testTag("id_scanner_flash"),
        ) {
          LucideZapIcon(
            tint = if (isFlashEnabled) TelefamCrimson else onBg,
            size = 24.dp,
          )
        }

        Box(
          modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .border(3.5.dp, Color(0xFF0A3236), CircleShape)
            .padding(5.dp)
            .clip(CircleShape)
            .background(Color(0xFF0EA98C))
            .clickable(enabled = !isCapturing && capturedBytes == null) {
              isCapturing = true
              captureInMemoryJpeg(imageCapture, cameraExecutor, maxDim = 1400) { bytes ->
                isCapturing = false
                if (bytes != null) onCapturedBytes(bytes)
              }
            }
            .testTag("id_scanner_shutter"),
          contentAlignment = Alignment.Center,
        ) {
          if (isCapturing) {
            CircularProgressIndicator(
              modifier = Modifier.size(24.dp),
              color = TelefamPureWhite,
              strokeWidth = 2.5.dp,
            )
          }
        }

        IconButton(
          onClick = onFlipCamera,
          modifier = Modifier.size(48.dp).testTag("id_scanner_flip"),
        ) {
          LucideRefreshCwIcon(tint = onBg, size = 24.dp)
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      // Try again & Send buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Button(
          onClick = onRetake,
          enabled = capturedBytes != null,
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = if (capturedBytes != null) Color(0xFFE5E7EB) else Color(0xFFD1D5DB),
            contentColor = Color(0xFF1F2937),
            disabledContainerColor = Color(0xFFD1D5DB),
            disabledContentColor = Color(0xFF6B7280),
          ),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("id_scanner_try_again"),
        ) {
          Text(text = stringResource(R.string.mod_try_again), fontWeight = FontWeight.SemiBold)
        }

        Button(
          onClick = onConfirmSend,
          enabled = capturedBytes != null,
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF0B4635),
            contentColor = TelefamPureWhite,
            disabledContainerColor = Color(0xFF0B4635).copy(alpha = 0.45f),
            disabledContentColor = TelefamPureWhite.copy(alpha = 0.7f),
          ),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("id_scanner_send"),
        ) {
          Text(
            text = stringResource(if (isLastSide) R.string.mod_send else R.string.mod_next_side),
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

private fun captureInMemoryJpeg(
  imageCapture: ImageCapture,
  executor: java.util.concurrent.Executor,
  maxDim: Int,
  onResult: (ByteArray?) -> Unit,
) {
  imageCapture.takePicture(
    executor,
    object : ImageCapture.OnImageCapturedCallback() {
      override fun onCaptureSuccess(image: ImageProxy) {
        try {
          val bmp = imageProxyToRotatedBitmap(image, maxDim)
          if (bmp == null) {
            onResult(null)
            return
          }
          val out = ByteArrayOutputStream()
          bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
          bmp.recycle()
          onResult(out.toByteArray())
        } finally {
          image.close()
        }
      }

      override fun onError(exception: ImageCaptureException) {
        onResult(null)
      }
    },
  )
}

private fun imageProxyToRotatedBitmap(image: ImageProxy, maxDim: Int): Bitmap? {
  val plane = image.planes.firstOrNull() ?: return null
  val buffer = plane.buffer
  val bytes = ByteArray(buffer.remaining())
  buffer.get(bytes)
  val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
  bytes.fill(0)

  val rot = image.imageInfo.rotationDegrees
  val scale = minOf(maxDim.toFloat() / raw.width.coerceAtLeast(1), maxDim.toFloat() / raw.height.coerceAtLeast(1), 1f)
  val matrix = Matrix().apply {
    if (rot != 0) postRotate(rot.toFloat())
    if (scale < 1f) postScale(scale, scale)
  }
  val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
  if (transformed != raw) raw.recycle()
  return transformed
}

private fun estimateLuma(image: ImageProxy): Float {
  val yPlane = image.planes.firstOrNull() ?: return 0.5f
  val buf = yPlane.buffer
  val size = buf.remaining()
  if (size <= 0) return 0.5f
  val step = (size / 64).coerceAtLeast(1)
  var sum = 0L
  var count = 0
  var i = 0
  while (i < size) {
    sum += (buf.get(i).toInt() and 0xFF)
    count++
    i += step
  }
  return if (count == 0) 0.5f else (sum.toFloat() / count.toFloat()) / 255f
}
