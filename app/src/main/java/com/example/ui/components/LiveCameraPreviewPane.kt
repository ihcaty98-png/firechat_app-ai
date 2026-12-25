package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

fun checkDeviceConcurrentCameraSupport(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    return runCatching {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        cm.concurrentCameraIds.any { set -> set.size >= 2 }
    }.getOrDefault(false)
}

@Composable
fun LiveCameraPreviewPane(
    lensFacingFront: Boolean,
    supportsConcurrentDual: Boolean,
    dualPipEnabled: Boolean,
    isInspecting: Boolean,
    lastInspectedSummary: String,
    onFlipCamera: () -> Unit,
    onToggleDualPip: () -> Unit,
    onInspectBitmap: (Bitmap) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var bindError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, lensFacingFront) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null

        val listener = Runnable {
            runCatching {
                val p = cameraProviderFuture.get()
                provider = p
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val selector = CameraSelector.Builder()
                    .requireLensFacing(
                        if (lensFacingFront) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                    )
                    .build()
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                imageCaptureRef = capture
                bindError = null
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Unable to open device camera."
                bindError = msg
                onCameraError(msg)
            }
        }
        cameraProviderFuture.addListener(listener, executor)

        onDispose {
            runCatching { provider?.unbindAll() }
            imageCaptureRef = null
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0E131D),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_camera_preview_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Color(0xFF07090E))
            ) {
                if (bindError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = bindError ?: "Camera unavailable",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFCA5A5)
                        )
                    }
                } else {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Active lens + dual camera status badges
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xCC0B0F17),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = if (lensFacingFront) "Front Lens" else "Rear Lens",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xCC0B0F17),
                        border = BorderStroke(
                            0.8.dp,
                            if (supportsConcurrentDual && dualPipEnabled) Color(0xFF10B981).copy(alpha = 0.6f)
                            else Color.White.copy(alpha = 0.16f)
                        )
                    ) {
                        Text(
                            text = when {
                                !supportsConcurrentDual -> "Dual unsupported"
                                dualPipEnabled -> "Dual Ready"
                                else -> "Single Cam"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (supportsConcurrentDual && dualPipEnabled) Color(0xFF6EE7B7) else Color(0xFFCBD5E1),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (supportsConcurrentDual && dualPipEnabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xDD111827),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = if (lensFacingFront) "Rear Standby · Flip to switch" else "Front Standby · Flip to switch",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA7F3D0),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (lastInspectedSummary.isNotBlank()) {
                Text(
                    text = lastInspectedSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onFlipCamera,
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF1A2232),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("live_camera_flip_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Flip Camera",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Flip",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                if (supportsConcurrentDual) {
                    Surface(
                        onClick = onToggleDualPip,
                        shape = RoundedCornerShape(999.dp),
                        color = if (dualPipEnabled) Color(0xFF10B981).copy(alpha = 0.22f) else Color(0xFF1A2232),
                        border = BorderStroke(
                            0.8.dp,
                            if (dualPipEnabled) Color(0xFF10B981).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("live_camera_dual_pip_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Toggle Dual PiP",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Dual",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val cap = imageCaptureRef
                        if (cap == null) {
                            onCameraError("Camera preview is still warming up.")
                            return@Button
                        }
                        val mainExecutor = ContextCompat.getMainExecutor(context)
                        cap.takePicture(
                            mainExecutor,
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bmp = runCatching { imageProxyToRotatedBitmap(image) }.getOrNull()
                                    image.close()
                                    if (bmp != null) {
                                        onInspectBitmap(bmp)
                                    } else {
                                        onCameraError("Could not decode captured camera frame.")
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    onCameraError(exception.localizedMessage ?: "Frame capture failed.")
                                }
                            }
                        )
                    },
                    enabled = !isInspecting,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF38BDF8),
                        contentColor = Color(0xFF04101A)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("live_camera_inspect_button")
                ) {
                    if (isInspecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF04101A)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Inspecting…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = "Inspect View",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Inspect View", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap {
    val raw = image.toBitmap()
    val rot = image.imageInfo.rotationDegrees
    val rotated = if (rot != 0) {
        val m = Matrix().apply { postRotate(rot.toFloat()) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    } else {
        raw
    }
    val maxSide = maxOf(rotated.width, rotated.height)
    return if (maxSide > 1024) {
        val scale = 1024f / maxSide.toFloat()
        Bitmap.createScaledBitmap(
            rotated,
            (rotated.width * scale).toInt().coerceAtLeast(1),
            (rotated.height * scale).toInt().coerceAtLeast(1),
            true
        )
    } else {
        rotated
    }
}
