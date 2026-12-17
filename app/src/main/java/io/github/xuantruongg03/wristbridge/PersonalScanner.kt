@file:Suppress("DEPRECATION")
package io.github.xuantruongg03.wristbridge

import android.content.Context
import android.graphics.*
import android.hardware.Camera
import android.net.Uri
import android.view.SurfaceView
import android.view.SurfaceHolder
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal fun qrText(source: LuminanceSource): String? = try {
    QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)),
        mapOf(DecodeHintType.TRY_HARDER to true)).text
} catch (_: ReaderException) { null }

internal fun readQr(context: Context, uri: Uri): String {
    require(uri.scheme == "content")
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
    fun read() = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    read()
    require(opts.outWidth in 1..32000 && opts.outHeight in 1..32000)
    opts.inJustDecodeBounds = false
    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 1800) opts.inSampleSize *= 2
    val image = checkNotNull(read())
    try {
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        return checkNotNull(qrText(RGBLuminanceSource(image.width, image.height, pixels)))
    } finally { image.recycle() }
}

internal fun renderQr(value: String): Bitmap {
    val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, 512, 512,
        mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"))
    val pixels = IntArray(512 * 512) { if (matrix[it % 512, it / 512]) Color.BLACK else Color.WHITE }
    return Bitmap.createBitmap(pixels, 512, 512, Bitmap.Config.ARGB_8888)
}

// Decode only the luminance plane in RAM. One outstanding frame, no files or external camera app.
private class Scanner(private val surface: SurfaceView, val result: (String?) -> Unit) : SurfaceHolder.Callback {
    private var camera: Camera? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val processing = AtomicBoolean()
    fun start() {
        surface.holder.addCallback(this)
        if (surface.holder.surface.isValid) surfaceCreated(surface.holder)
    }
    fun stop() {
        surface.holder.removeCallback(this)
        release()
        worker.shutdownNow()
    }
    private fun release() {
        val old = camera
        camera = null
        runCatching { old?.setPreviewCallback(null); old?.stopPreview() }
        old?.release()
    }
    override fun surfaceDestroyed(holder: SurfaceHolder) = release()
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
    override fun surfaceCreated(holder: SurfaceHolder) {
        if (camera != null || worker.isShutdown) return
        try {
            val id = (0 until Camera.getNumberOfCameras()).first {
                val info = Camera.CameraInfo()
                Camera.getCameraInfo(it, info)
                info.facing == Camera.CameraInfo.CAMERA_FACING_BACK
            }
            val info = Camera.CameraInfo()
            Camera.getCameraInfo(id, info)
            val cam = Camera.open(id)
            camera = cam
            cam.parameters = cam.parameters.apply {
                val size = supportedPreviewSizes.minBy { kotlin.math.abs(it.width - 1280) }
                setPreviewSize(size.width, size.height)
                previewFormat = ImageFormat.NV21
                if (Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE in supportedFocusModes)
                    focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            }
            val size = cam.parameters.previewSize
            cam.setDisplayOrientation((info.orientation - (surface.display?.rotation ?: 0) * 90 + 360) % 360)
            cam.setPreviewDisplay(holder)
            cam.setPreviewCallback { data, owner ->
                if (owner === camera && data != null && processing.compareAndSet(false, true)) {
                    val copy = data.copyOf(size.width * size.height)
                    worker.execute {
                        val text = runCatching {
                            qrText(PlanarYUVLuminanceSource(copy, size.width, size.height, 0, 0, size.width, size.height, false))
                        }.getOrNull()
                        copy.fill(0)
                        surface.post {
                            processing.set(false)
                            if (owner === camera && text != null) { release(); result(text) }
                        }
                    }
                }
            }
            cam.startPreview()
        } catch (_: Exception) { release(); result(null) }
    }
}

@Composable
internal fun LiveScanner(modifier: Modifier, result: (String?) -> Unit) {
    val current by rememberUpdatedState(result)
    val context = androidx.compose.ui.platform.LocalContext.current
    val surface = remember(context) { SurfaceView(context) }
    AndroidView(factory = { surface }, modifier = modifier)
    LifecycleResumeEffect(surface) {
        val scanner = Scanner(surface) { current(it) }
        scanner.start()
        onPauseOrDispose { scanner.stop() }
    }
}
