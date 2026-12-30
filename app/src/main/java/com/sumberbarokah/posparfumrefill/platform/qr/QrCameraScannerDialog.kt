package com.sumberbarokah.posparfumrefill.platform.qr

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.sumberbarokah.posparfumrefill.presentation.theme.PosAccentLight
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

@Composable
internal fun QrCameraScannerDialog(
    onQrScanned: (String) -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentOnQrScanned by rememberUpdatedState(onQrScanned)
    var cameraError by remember { mutableStateOf<String?>(null) }
    var surfaceTextureRef by remember { mutableStateOf<SurfaceTexture?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 480.dp)
                .testTag("qr_camera_scanner_dialog"),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pindai QR Balasan",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("qr_scanner_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup pemindai QR",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = "Arahkan kamera ke kode QR pada Aplikasi Administrator.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (cameraError == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(
                                            surface: SurfaceTexture,
                                            width: Int,
                                            height: Int
                                        ) {
                                            surfaceTextureRef = surface
                                        }

                                        override fun onSurfaceTextureSizeChanged(
                                            surface: SurfaceTexture,
                                            width: Int,
                                            height: Int
                                        ) = Unit

                                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                            surfaceTextureRef = null
                                            return true
                                        }

                                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                                    }
                                }
                            }
                        )

                        ScannerViewfinderOverlay(
                            modifier = Modifier.fillMaxSize(),
                            cornerColor = PosAccentLight
                        )
                    }
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = cameraError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPickFromGallery()
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("qr_scanner_pick_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Pilih Gambar QR dari Perangkat",
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }

    val activeSurface = surfaceTextureRef
    if (activeSurface != null) {
        DisposableEffect(activeSurface) {
            val sessionHandle = Camera2QrSessionController(
                context = context,
                surfaceTexture = activeSurface,
                onQrDetected = { text ->
                    currentOnQrScanned(text)
                },
                onError = { msg ->
                    cameraError = msg
                }
            )
            sessionHandle.start()
            onDispose {
                sessionHandle.stop()
            }
        }
    }
}

@Composable
private fun ScannerViewfinderOverlay(
    cornerColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val boxSide = minOf(size.width, size.height) * 0.68f
        val left = (size.width - boxSide) / 2f
        val top = (size.height - boxSide) / 2f
        val right = left + boxSide
        val bottom = top + boxSide
        val cornerLen = boxSide * 0.16f
        val stroke = 4.dp.toPx()

        // Top-left
        drawLine(cornerColor, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
        drawLine(cornerColor, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
        // Top-right
        drawLine(cornerColor, Offset(right - cornerLen, top), Offset(right, top), stroke, StrokeCap.Round)
        drawLine(cornerColor, Offset(right, top), Offset(right, top + cornerLen), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(cornerColor, Offset(left, bottom - cornerLen), Offset(left, bottom), stroke, StrokeCap.Round)
        drawLine(cornerColor, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(cornerColor, Offset(right - cornerLen, bottom), Offset(right, bottom), stroke, StrokeCap.Round)
        drawLine(cornerColor, Offset(right, bottom - cornerLen), Offset(right, bottom), stroke, StrokeCap.Round)
    }
}

private class Camera2QrSessionController(
    private val context: Context,
    private val surfaceTexture: SurfaceTexture,
    private val onQrDetected: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewSurface: Surface? = null
    private val isProcessingFrame = AtomicBoolean(false)
    private val hasFoundQr = AtomicBoolean(false)
    private val isStopped = AtomicBoolean(false)

    @SuppressLint("MissingPermission")
    fun start() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            postError("Izin kamera diperlukan untuk memindai QR. Anda dapat memilih gambar QR atau menempelkan kode secara manual.")
            return
        }

        val cameraManager = context.getSystemService(CameraManager::class.java)
        if (cameraManager == null) {
            postError("Layanan kamera tidak tersedia di perangkat ini.")
            return
        }

        val cameraId = selectCameraId(cameraManager)
        if (cameraId == null) {
            postError("Kamera belakang tidak ditemukan pada perangkat ini. Pilih gambar QR dari perangkat.")
            return
        }

        val thread = HandlerThread("QrScannerThread").apply { start() }
        backgroundThread = thread
        val bgHandler = Handler(thread.looper)
        backgroundHandler = bgHandler

        try {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val streamMap = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val previewSize = pickOptimalSize(
                streamMap?.getOutputSizes(SurfaceTexture::class.java),
                targetWidth = 1280,
                targetHeight = 720
            )
            val yuvSize = pickOptimalSize(
                streamMap?.getOutputSizes(ImageFormat.YUV_420_888),
                targetWidth = 1280,
                targetHeight = 720
            )

            surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
            previewSurface = Surface(surfaceTexture)

            val reader = ImageReader.newInstance(
                yuvSize.width,
                yuvSize.height,
                ImageFormat.YUV_420_888,
                2
            )
            reader.setOnImageAvailableListener({ r ->
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    if (isStopped.get() || hasFoundQr.get() || !isProcessingFrame.compareAndSet(false, true)) {
                        return@setOnImageAvailableListener
                    }
                    val plane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                    val yBytes = extractCompactYPlane(
                        planeBuffer = plane.buffer,
                        rowStride = plane.rowStride,
                        pixelStride = plane.pixelStride,
                        width = image.width,
                        height = image.height
                    )
                    val decoded = QrCodeDecoder.decodeYuvLuminance(
                        yPlane = yBytes,
                        width = image.width,
                        height = image.height
                    )
                    if (decoded != null && hasFoundQr.compareAndSet(false, true)) {
                        mainHandler.post {
                            if (!isStopped.get()) {
                                onQrDetected(decoded)
                            }
                        }
                    }
                } finally {
                    image.close()
                    isProcessingFrame.set(false)
                }
            }, bgHandler)
            imageReader = reader

            cameraManager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (isStopped.get()) {
                            camera.close()
                            return
                        }
                        cameraDevice = camera
                        createCaptureSession(camera, bgHandler)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        cameraDevice = null
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        cameraDevice = null
                        postError("Kamera gagal dibuka (kode $error). Silakan pilih gambar QR dari perangkat.")
                    }
                },
                bgHandler
            )
        } catch (_: SecurityException) {
            postError("Izin kamera tidak tersedia. Silakan izinkan kamera atau pilih gambar QR.")
        } catch (_: Exception) {
            postError("Pemindai kamera gagal dijalankan. Silakan pilih gambar QR atau tempelkan kode balasan.")
        }
    }

    private fun createCaptureSession(camera: CameraDevice, bgHandler: Handler) {
        val pSurface = previewSurface ?: return
        val rSurface = imageReader?.surface ?: return
        try {
            @Suppress("DEPRECATION")
            camera.createCaptureSession(
                listOf(pSurface, rSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (isStopped.get()) {
                            session.close()
                            return
                        }
                        captureSession = session
                        try {
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(pSurface)
                                addTarget(rSurface)
                                set(
                                    CaptureRequest.CONTROL_AF_MODE,
                                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                                )
                            }.build()
                            session.setRepeatingRequest(request, null, bgHandler)
                        } catch (_: Exception) {
                            postError("Pratinjau kamera tidak dapat dimulai.")
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        postError("Konfigurasi sesi kamera gagal. Gunakan opsi pilih gambar QR.")
                    }
                },
                bgHandler
            )
        } catch (_: Exception) {
            postError("Sesi kamera gagal disiapkan.")
        }
    }

    fun stop() {
        if (!isStopped.compareAndSet(false, true)) return
        try {
            captureSession?.close()
        } catch (_: Exception) {
        }
        captureSession = null
        try {
            cameraDevice?.close()
        } catch (_: Exception) {
        }
        cameraDevice = null
        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null
        try {
            previewSurface?.release()
        } catch (_: Exception) {
        }
        previewSurface = null
        backgroundThread?.quitSafely()
        backgroundThread = null
        backgroundHandler = null
    }

    private fun postError(message: String) {
        mainHandler.post {
            if (!isStopped.get()) {
                onError(message)
            }
        }
    }

    private fun selectCameraId(manager: CameraManager): String? {
        val ids = manager.cameraIdList
        if (ids.isEmpty()) return null
        return ids.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: ids.firstOrNull()
    }

    private fun pickOptimalSize(
        choices: Array<Size>?,
        targetWidth: Int,
        targetHeight: Int
    ): Size {
        if (choices.isNullOrEmpty()) return Size(targetWidth, targetHeight)
        return choices.minByOrNull { size ->
            abs(size.width - targetWidth) + abs(size.height - targetHeight)
        } ?: Size(targetWidth, targetHeight)
    }

    private fun extractCompactYPlane(
        planeBuffer: java.nio.ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        width: Int,
        height: Int
    ): ByteArray {
        val out = ByteArray(width * height)
        planeBuffer.rewind()
        if (pixelStride == 1 && rowStride == width) {
            val copyLen = minOf(out.size, planeBuffer.remaining())
            planeBuffer.get(out, 0, copyLen)
            return out
        }
        val rowBytes = ByteArray(rowStride)
        for (row in 0 until height) {
            val available = planeBuffer.remaining()
            if (available <= 0) break
            val readLen = minOf(rowStride, available)
            planeBuffer.get(rowBytes, 0, readLen)
            var dst = row * width
            if (pixelStride == 1) {
                System.arraycopy(rowBytes, 0, out, dst, minOf(width, readLen))
            } else {
                var col = 0
                var src = 0
                while (col < width && src < readLen) {
                    out[dst++] = rowBytes[src]
                    col++
                    src += pixelStride
                }
            }
        }
        return out
    }
}
