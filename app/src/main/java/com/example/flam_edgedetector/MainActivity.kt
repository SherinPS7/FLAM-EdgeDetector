package com.example.flam_edgedetector

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.nio.ByteBuffer
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var textureView: TextureView
    private lateinit var imageView: ImageView
    private lateinit var sampleText: TextView
    private lateinit var fpsText: TextView
    private lateinit var btnGray: Button
    private lateinit var btnEdge: Button

    private var cameraId: String = ""
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null

    private val CAMERA_PERMISSION_REQUEST = 200

    private var frameCount = 0
    private var lastTime = System.currentTimeMillis()

    private val processingExecutor = Executors.newSingleThreadExecutor()

    // Effect type: 1 = grayscale, 2 = edge detection
    private var effectType = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        textureView = findViewById(R.id.texture_view)
        imageView = findViewById(R.id.image_view)
        sampleText = findViewById(R.id.sample_text)
        fpsText = findViewById(R.id.fps_text)
        btnGray = findViewById(R.id.btn_gray)
        btnEdge = findViewById(R.id.btn_edge)

        sampleText.text = stringFromJNI()

        btnGray.setOnClickListener {
            effectType = 1
        }

        btnEdge.setOnClickListener {
            effectType = 2
        }

        textureView.surfaceTextureListener = surfaceTextureListener
    }

    override fun onResume() {
        super.onResume()
        startBackgroundThread()

        if (textureView.isAvailable) {
            setupCamera()
        }
    }

    override fun onPause() {
        closeCamera()
        stopBackgroundThread()
        super.onPause()
    }

    private val surfaceTextureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            setupCamera()
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
            val bitmap = textureView.bitmap
            if (bitmap != null) {
                val downscaled = Bitmap.createScaledBitmap(bitmap, 320, 240, false)
                val buffer = ByteBuffer.allocate(downscaled.byteCount)
                downscaled.copyPixelsToBuffer(buffer)
                val frameBytes = buffer.array()
                processFrameAsync(frameBytes, downscaled.width, downscaled.height)
            }
        }
    }

    private var isProcessingFrame = false

    private fun processFrameAsync(frameBytes: ByteArray, width: Int, height: Int) {
        if (isProcessingFrame) return
        isProcessingFrame = true

        processingExecutor.execute {
            try {
                val processedBytes = processFrame(frameBytes, width, height, effectType)
                if (processedBytes != null) {
                    val processedBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    processedBitmap.copyPixelsFromBuffer(ByteBuffer.wrap(processedBytes))

                    runOnUiThread {
                        imageView.setImageBitmap(processedBitmap)
                        updateFps()
                    }
                }
            } finally {
                isProcessingFrame = false
            }
        }
    }

    private fun updateFps() {
        frameCount++
        val now = System.currentTimeMillis()
        if (now - lastTime >= 1000) {
            val fps = frameCount * 1000 / (now - lastTime)
            runOnUiThread {
                fpsText.text = "FPS: $fps"
            }
            frameCount = 0
            lastTime = now
        }
    }

    private fun setupCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
            return
        }

        val cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        cameraId = ""

        try {
            for (id in cameraManager.cameraIdList) {
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id
                    break
                }
            }
            if (cameraId.isEmpty()) {
                Toast.makeText(this, "No back camera found on this device.", Toast.LENGTH_LONG).show()
                return
            }
            cameraManager.openCamera(cameraId, cameraStateCallback, backgroundHandler)
        } catch (e: CameraAccessException) {
            e.printStackTrace()
            Toast.makeText(this, "Camera access exception: ${e.message}", Toast.LENGTH_LONG).show()
        } catch (e: SecurityException) {
            e.printStackTrace()
            Toast.makeText(this, "Camera permission is required.", Toast.LENGTH_LONG).show()
        }
    }

    private val cameraStateCallback = object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            cameraDevice = camera
            createCameraPreviewSession()
        }

        override fun onDisconnected(camera: CameraDevice) {
            camera.close()
            cameraDevice = null
        }

        override fun onError(camera: CameraDevice, error: Int) {
            camera.close()
            cameraDevice = null
        }
    }

    private fun createCameraPreviewSession() {
        try {
            val surface = Surface(textureView.surfaceTexture)
            val captureRequestBuilder = cameraDevice?.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            captureRequestBuilder?.addTarget(surface)

            cameraDevice?.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        captureSession = session

                        captureRequestBuilder?.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        val captureRequest = captureRequestBuilder?.build()

                        try {
                            captureSession?.setRepeatingRequest(captureRequest!!, null, backgroundHandler)
                        } catch (e: CameraAccessException) {
                            e.printStackTrace()
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Toast.makeText(this@MainActivity, "Camera configuration failed", Toast.LENGTH_SHORT).show()
                    }
                },
                backgroundHandler
            )
        } catch (e: CameraAccessException) {
            e.printStackTrace()
        }
    }


    private fun closeCamera() {
        captureSession?.close()
        captureSession = null
        cameraDevice?.close()
        cameraDevice = null
    }

    private fun startBackgroundThread() {
        backgroundThread = HandlerThread("CameraBackground")
        backgroundThread?.start()
        backgroundHandler = Handler(backgroundThread?.looper!!)
    }

    private fun stopBackgroundThread() {
        backgroundThread?.quitSafely()
        try {
            backgroundThread?.join()
            backgroundThread = null
            backgroundHandler = null
        } catch (e: InterruptedException) {
            e.printStackTrace()
        }
    }


    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                setupCamera()
            } else {
                Toast.makeText(this, "Camera permission is required", Toast.LENGTH_LONG).show()
            }
        }
    }

    external fun processFrame(frameBytes: ByteArray, width: Int, height: Int, effectType: Int): ByteArray?

    external fun stringFromJNI(): String

    companion object {
        init {
            System.loadLibrary("flam_edgedetector")
        }
    }
}
