package com.example.flam_edgedetector

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GLSurfaceViewRenderer : GLSurfaceView.Renderer {

    private val TAG = "GLSurfaceViewRenderer"

    // OpenGL texture ID
    private var textureId = 0

    // Frame pixel data buffer
    private var frameBuffer: ByteBuffer? = null
    private var frameWidth = 0
    private var frameHeight = 0

    // Lock for synchronized access to frameBuffer
    private val lock = ReentrantLock()

    // Vertex coordinates for fullscreen quad (two triangles)
    private val vertexCoords = floatArrayOf(
        -1f, 1f,   // top-left
        -1f, -1f,  // bottom-left
        1f, 1f,    // top-right
        1f, -1f    // bottom-right
    )

    // Texture coordinates
    private val textureCoords = floatArrayOf(
        0f, 0f,    // top-left
        0f, 1f,    // bottom-left
        1f, 0f,    // top-right
        1f, 1f     // bottom-right
    )

    private lateinit var vertexBuffer: FloatBuffer
    private lateinit var textureBuffer: FloatBuffer

    private var program = 0
    private var positionHandle = 0
    private var textureCoordHandle = 0
    private var textureUniformHandle = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)

        // Prepare buffers
        vertexBuffer = ByteBuffer.allocateDirect(vertexCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        vertexBuffer.put(vertexCoords)
        vertexBuffer.position(0)

        textureBuffer = ByteBuffer.allocateDirect(textureCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        textureBuffer.put(textureCoords)
        textureBuffer.position(0)

        // Compile and link program
        val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)

        // Generate texture object
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        Log.d(TAG, "OpenGL Surface created and texture initialized")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
    }
    override fun onDrawFrame(gl: GL10?) {
        Log.d(TAG, "onDrawFrame called")   // Log render call for debug

        // Clear entire surface with solid green for debug
        GLES20.glClearColor(0f, 1f, 0f, 1f)  // green color with full alpha
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(program)

        // Pass vertex position attributes
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        // Pass texture coordinate attributes
        textureCoordHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
        GLES20.glEnableVertexAttribArray(textureCoordHandle)
        GLES20.glVertexAttribPointer(textureCoordHandle, 2, GLES20.GL_FLOAT, false, 0, textureBuffer)

        // Bind texture and upload frameBuffer content if exists
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        textureUniformHandle = GLES20.glGetUniformLocation(program, "uTexture")
        GLES20.glUniform1i(textureUniformHandle, 0)

        lock.withLock {
            if (frameBuffer != null && frameWidth > 0 && frameHeight > 0) {
                frameBuffer!!.position(0)
                GLES20.glTexImage2D(
                    GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                    frameWidth, frameHeight, 0,
                    GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, frameBuffer
                )
            }
        }

        // Draw the textured quad
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        // Disable vertex arrays
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(textureCoordHandle)
    }

    fun updateTexture(frameBytes: ByteArray, width: Int, height: Int) {
        lock.withLock {
            Log.d(TAG, "updateTexture called with frame size=${frameBytes.size}, w=$width, h=$height")
            frameWidth = width
            frameHeight = height

            if (frameBuffer == null || frameBuffer!!.capacity() < frameBytes.size) {
                frameBuffer = ByteBuffer.allocateDirect(frameBytes.size)
                frameBuffer!!.order(ByteOrder.nativeOrder())
            } else {
                frameBuffer!!.clear()
            }

            frameBuffer!!.put(frameBytes)
            frameBuffer!!.position(0)
        }
    }

//
//    override fun onDrawFrame(gl: GL10?) {
//        Log.d(TAG, "onDrawFrame called")   // Log render call for debug
//
//        // Clear entire surface with solid green
//        GLES20.glClearColor(0f, 1f, 0f, 1f)
//        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
//        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
//
//        GLES20.glUseProgram(program)
//
//        // Pass vertex position attributes
//        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
//        GLES20.glEnableVertexAttribArray(positionHandle)
//        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
//
//        // Pass texture coordinate attributes
//        textureCoordHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
//        GLES20.glEnableVertexAttribArray(textureCoordHandle)
//        GLES20.glVertexAttribPointer(textureCoordHandle, 2, GLES20.GL_FLOAT, false, 0, textureBuffer)
//
//        // Bind texture and upload frameBuffer content if exists
//        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
//        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
//        textureUniformHandle = GLES20.glGetUniformLocation(program, "uTexture")
//        GLES20.glUniform1i(textureUniformHandle, 0)
//
//        lock.withLock {
//            if (frameBuffer != null && frameWidth > 0 && frameHeight > 0) {
//                frameBuffer!!.position(0)
//                GLES20.glTexImage2D(
//                    GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
//                    frameWidth, frameHeight, 0,
//                    GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, frameBuffer
//                )
//            }
//        }
//
//        // Draw the textured quad
//        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
//
//        // Disable vertex arrays
//        GLES20.glDisableVertexAttribArray(positionHandle)
//        GLES20.glDisableVertexAttribArray(textureCoordHandle)
//    }
//
//    // Called from MainActivity to update texture with processed frame byte data
//    fun updateTexture(frameBytes: ByteArray, width: Int, height: Int) {
//        lock.withLock {
//            Log.d(TAG, "updateTexture called with frame size=${frameBytes.size}, w=$width, h=$height")
//
//            frameWidth = width
//            frameHeight = height
//
//            if (frameBuffer == null || frameBuffer!!.capacity() < frameBytes.size) {
//                frameBuffer = ByteBuffer.allocateDirect(frameBytes.size)
//                frameBuffer!!.order(ByteOrder.nativeOrder())
//            } else {
//                frameBuffer!!.clear()
//            }
//
//            frameBuffer!!.put(frameBytes)
//            frameBuffer!!.position(0)
//        }
//    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, shaderCode)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val error = GLES20.glGetShaderInfoLog(shader)
            Log.e(TAG, "Could not compile shader $type: $error")
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compilation failed: $error")
        }
        return shader
    }

    companion object {
        private const val vertexShaderCode = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord;
            }
        """

        private const val fragmentShaderCode = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
        """
    }
}
