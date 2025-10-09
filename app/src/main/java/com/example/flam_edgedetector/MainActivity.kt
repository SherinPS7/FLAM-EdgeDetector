package com.example.flam_edgedetector

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.util.Log
import java.nio.ByteBuffer
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private var lastFrameBytes: ByteArray? = null
    private var lastFrameWidth = 0
    private var lastFrameHeight = 0
    private var cameraId: String = ""

    private lateinit var textureView: TextureView
    private lateinit var sampleText: TextView
    private lateinit var fpsText: TextView
    private lateinit var btnGray: Button
    private lateinit var btnEdge: Button
    private lateinit var btnToggleRaw: Button
    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var renderer: GLSurfaceViewRenderer

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null

    private val CAMERA_PERMISSION_REQUEST = 200

    private var showRawFeed = false
    private var effectType = 1

    private var frameCount = 0
    private var lastTime = System.currentTimeMillis()

    private val processingExecutor = Executors.newSingleThreadExecutor()
    private var isProcessingFrame = false
    private var pendingFrameBytes: ByteArray? = null
    private val frameLock = Object()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        textureView = findViewById(R.id.texture_view)
        sampleText = findViewById(R.id.sample_text)
        fpsText = findViewById(R.id.fps_text)
        btnGray = findViewById(R.id.btn_gray)
        btnEdge = findViewById(R.id.btn_edge)
        btnToggleRaw = findViewById(R.id.btn_toggle_raw)
        glSurfaceView = findViewById(R.id.gl_surface_view)

        sampleText.text = stringFromJNI()

        renderer = GLSurfaceViewRenderer()
        glSurfaceView.setEGLContextClientVersion(2)
        glSurfaceView.setRenderer(renderer)
        glSurfaceView.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY

        showRawFeedVisible(showRawFeed)

        btnToggleRaw.setOnClickListener {
            showRawFeed = !showRawFeed
            showRawFeedVisible(showRawFeed)
            Toast.makeText(this, if (showRawFeed) "Showing Raw Camera Feed" else "Showing Filtered Feed", Toast.LENGTH_SHORT).show()
            lastFrameBytes?.let { bytes ->
                if (!showRawFeed) {
                    processFrameAsync(bytes, lastFrameWidth, lastFrameHeight)
                } else {
                    runOnUiThread {
                        renderer.updateTexture(bytes, lastFrameWidth, lastFrameHeight)
                        glSurfaceView.requestRender()
                        updateFps()
                    }
                }
            }
        }

        btnGray.setOnClickListener {
            effectType = 1
            if (showRawFeed) {
                showRawFeed = false
                showRawFeedVisible(showRawFeed)
            }
            Toast.makeText(this, "Grayscale effect applied", Toast.LENGTH_SHORT).show()
            reprocessCurrentFrame()
        }

        btnEdge.setOnClickListener {
            effectType = 2
            if (showRawFeed) {
                showRawFeed = false
                showRawFeedVisible(showRawFeed)
            }
            Toast.makeText(this, "Edge detection effect applied", Toast.LENGTH_SHORT).show()
            reprocessCurrentFrame()
        }

        textureView.surfaceTextureListener = surfaceTextureListener
    }

    private fun showRawFeedVisible(isRaw: Boolean) {
        textureView.visibility = if (isRaw) View.VISIBLE else View.GONE
        glSurfaceView.visibility = if (isRaw) View.GONE else View.VISIBLE
    }

    private val surfaceTextureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            setupCamera()
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
            val bitmap = textureView.bitmap ?: return
            val downscaled = Bitmap.createScaledBitmap(bitmap, 320, 240, false)
            val buffer = ByteBuffer.allocate(downscaled.byteCount)
            downscaled.copyPixelsToBuffer(buffer)
            val frameBytes = buffer.array()

            lastFrameBytes = frameBytes
            lastFrameWidth = downscaled.width
            lastFrameHeight = downscaled.height

            if (showRawFeed) {
                runOnUiThread {
                    renderer.updateTexture(frameBytes, lastFrameWidth, lastFrameHeight)
                    glSurfaceView.requestRender()
                    updateFps()
                }
            } else {
                synchronized(frameLock) {
                    if (isProcessingFrame) {
                        pendingFrameBytes = frameBytes
                    } else {
                        processFrameAsync(frameBytes, lastFrameWidth, lastFrameHeight)
                    }
                }
            }
        }
    }

    fun reprocessCurrentFrame() {
        lastFrameBytes?.let { bytes ->
            processFrameAsync(bytes, lastFrameWidth, lastFrameHeight)
        }
    }

    private fun processFrameAsync(frameBytes: ByteArray, width: Int, height: Int) {
        isProcessingFrame = true
        processingExecutor.execute {
            try {
                val processedBytes = processFrame(frameBytes, width, height, effectType)
                if (processedBytes != null) {
                    runOnUiThread {
                        renderer.updateTexture(processedBytes, width, height)
                        glSurfaceView.requestRender()
                        updateFps()
                    }
                }
            } finally {
                isProcessingFrame = false
                synchronized(frameLock) {
                    pendingFrameBytes?.let {
                        val copy = it
                        pendingFrameBytes = null
                        processFrameAsync(copy, width, height)
                    }
                }
            }
        }
    }

    private fun updateFps() {
        frameCount++
        val now = System.currentTimeMillis()
        if (now - lastTime >= 1000) {
            val fps = frameCount * 1000 / (now - lastTime)
            runOnUiThread { fpsText.text = "FPS: $fps" }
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
        cameraId = cameraManager.cameraIdList.firstOrNull {
            cameraManager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: ""
        if (cameraId.isEmpty()) {
            Toast.makeText(this, "No back camera found", Toast.LENGTH_LONG).show()
            return
        }
        cameraManager.openCamera(cameraId, cameraStateCallback, backgroundHandler)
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
            val builder = cameraDevice?.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            builder?.addTarget(surface)
            cameraDevice?.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    captureSession = session
                    builder?.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                    captureSession?.setRepeatingRequest(builder!!.build(), null, backgroundHandler)
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    Toast.makeText(this@MainActivity, "Camera configuration failed", Toast.LENGTH_SHORT).show()
                }
            }, backgroundHandler)
        } catch (e: CameraAccessException) {
            e.printStackTrace()
        }
    }

    private fun startBackgroundThread() {
        backgroundThread = HandlerThread("CameraBackground")
        backgroundThread?.start()
        backgroundHandler = Handler(backgroundThread?.looper!!)
    }

    private fun stopBackgroundThread() {
        backgroundThread?.quitSafely()
        backgroundThread?.join()
        backgroundThread = null
        backgroundHandler = null
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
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
