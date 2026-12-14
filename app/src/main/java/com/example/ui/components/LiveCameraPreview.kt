package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface as AndroidSurface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.MistGray
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PulseCoral

@Composable
fun LiveCameraStagePreview(
    useFrontCamera: Boolean,
    accentColor: Color = PulseCoral,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cameraAvailable by remember { mutableStateOf(true) }

    if (!cameraAvailable) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(accentColor.copy(alpha = 0.35f), ObsidianBlack, Color(0xFF101828))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = "Camera unavailable",
                    tint = MistGray
                )
                Text(
                    text = "Audio LIVE stage active",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGray
                )
            }
        }
        return
    }

    val controller = remember { LiveCamera2Controller(context) { cameraAvailable = false } }
    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        controller.start(surface, useFrontCamera)
                    }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        controller.release()
                        return true
                    }
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        update = { view ->
            val st = view.surfaceTexture
            if (st != null) {
                controller.switchFacingIfNeeded(st, useFrontCamera)
            }
        },
        modifier = modifier
    )
}

private class LiveCamera2Controller(
    private val context: Context,
    private val onError: () -> Unit
) {
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var currentFront: Boolean? = null

    fun switchFacingIfNeeded(surfaceTexture: SurfaceTexture, useFront: Boolean) {
        if (currentFront != useFront) {
            release()
            start(surfaceTexture, useFront)
        }
    }

    @SuppressLint("MissingPermission")
    fun start(surfaceTexture: SurfaceTexture, useFront: Boolean) {
        currentFront = useFront
        runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val desiredFacing = if (useFront) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredFacing
            } ?: manager.cameraIdList.firstOrNull() ?: run {
                onError()
                return
            }
            if (bgThread == null) {
                bgThread = HandlerThread("VibeReelLiveCam").also { it.start() }
                bgHandler = Handler(bgThread!!.looper)
            }
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        cameraDevice = camera
                        runCatching {
                            surfaceTexture.setDefaultBufferSize(1280, 720)
                            val previewSurface = AndroidSurface(surfaceTexture)
                            val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(previewSurface)
                            }
                            @Suppress("DEPRECATION")
                            camera.createCaptureSession(
                                listOf(previewSurface),
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(session: CameraCaptureSession) {
                                        captureSession = session
                                        runCatching { session.setRepeatingRequest(req.build(), null, bgHandler) }
                                    }
                                    override fun onConfigureFailed(session: CameraCaptureSession) {
                                        onError()
                                    }
                                },
                                bgHandler
                            )
                        }.onFailure { onError() }
                    }
                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        cameraDevice = null
                    }
                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        cameraDevice = null
                        onError()
                    }
                },
                bgHandler
            )
        }.onFailure { onError() }
    }

    fun release() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { bgThread?.quitSafely() }
        bgThread = null
        bgHandler = null
        currentFront = null
    }
}
