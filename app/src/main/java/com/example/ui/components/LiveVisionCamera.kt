package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

@Composable
fun LiveVisionCamera(
    modifier: Modifier = Modifier,
    onFrameCaptured: (ByteArray) -> Unit,
    useFrontCamera: Boolean = true,
    hdCaptureTrigger: Int = 0
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val latestOnFrame by rememberUpdatedState(onFrameCaptured)
    val latestHdTrigger by rememberUpdatedState(hdCaptureTrigger)
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            cameraExecutor.shutdown()
        }
    }

    // Re-vincula únicamente cuando cambia la cámara (frontal/trasera) o la vista, evitando reinicios al mover/recomponer
    LaunchedEffect(previewViewRef, useFrontCamera, lifecycleOwner) {
        val previewView = previewViewRef ?: return@LaunchedEffect
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener

            val preview = androidx.camera.core.Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            var lastFrameTime = 0L
            var lastHandledHdTrigger = latestHdTrigger

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analyzer ->
                    analyzer.setAnalyzer(cameraExecutor) { imageProxy ->
                        val currentTime = System.currentTimeMillis()
                        val isHdRequest = latestHdTrigger != lastHandledHdTrigger
                        if (isHdRequest || currentTime - lastFrameTime >= 1400) {
                            if (isHdRequest) lastHandledHdTrigger = latestHdTrigger
                            lastFrameTime = currentTime
                            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
                            val jpegBytes = imageProxy.toJpegBytes()
                            if (jpegBytes != null) {
                                val rawBitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                                if (rawBitmap != null) {
                                    // Endereza la imagen según el sensor (0/90/180/270°) para que la IA nunca vea la cámara al revés
                                    val uprightBitmap = if (rotationDegrees != 0) {
                                        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                                        Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                                    } else {
                                        rawBitmap
                                    }
                                    val maxSide = if (isHdRequest) 1440f else 768f
                                    val jpegQuality = if (isHdRequest) 85 else 72
                                    val smallScale = kotlin.math.min(1f, kotlin.math.min(maxSide / uprightBitmap.width, maxSide / uprightBitmap.height))
                                    val w = (uprightBitmap.width * smallScale).toInt().coerceAtLeast(1)
                                    val h = (uprightBitmap.height * smallScale).toInt().coerceAtLeast(1)
                                    val smallBitmap = if (smallScale < 0.99f) {
                                        Bitmap.createScaledBitmap(uprightBitmap, w, h, true)
                                    } else {
                                        uprightBitmap
                                    }
                                    val out = ByteArrayOutputStream()
                                    smallBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                                    latestOnFrame(out.toByteArray())
                                    if (smallBitmap !== uprightBitmap) smallBitmap.recycle()
                                    if (uprightBitmap !== rawBitmap) uprightBitmap.recycle()
                                    rawBitmap.recycle()
                                }
                            }
                        }
                        imageProxy.close()
                    }
                }

            val cameraSelector = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalyzer
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }.also { previewViewRef = it }
        },
        modifier = modifier
    )
}

// Helper to convert ImageProxy to JPEG ByteArray
fun ImageProxy.toJpegBytes(): ByteArray? {
    if (format == ImageFormat.YUV_420_888) {
        val yBuffer = planes[0].buffer
        val uBuffer = planes[1].buffer
        val vBuffer = planes[2].buffer

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)

        val yuvImage = YuvImage(nv21, ImageFormat.NV21, this.width, this.height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, yuvImage.width, yuvImage.height), 92, out)
        return out.toByteArray()
    }
    return null
}
