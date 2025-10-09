#include <jni.h>
#include <string>
#include <android/log.h>

// Make sure OpenCV headers are available for image processing
#include <opencv2/core.hpp>
#include <opencv2/imgproc.hpp>

#define LOG_TAG "NativeLib"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

// Forward declaration: Returns pointer to newly allocated processed data
uint8_t* flam_edgedetector_process_frame(const uint8_t* inputData, int width, int height);

extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_flam_1edgedetector_MainActivity_stringFromJNI(JNIEnv* env, jobject /* this */) {
    std::string hello = "Hello from C++";
    return env->NewStringUTF(hello.c_str());
}

extern "C"
JNIEXPORT jbyteArray JNICALL
Java_com_example_flam_1edgedetector_MainActivity_processFrame(JNIEnv* env, jobject /* this */,
                                                              jbyteArray frameBytes,
                                                              jint width, jint height) {
    jbyte* inputPtr = env->GetByteArrayElements(frameBytes, nullptr);
    if (!inputPtr) return nullptr;

    // Call processing function, which should return new RGBA byte array
    uint8_t* processedData = flam_edgedetector_process_frame(reinterpret_cast<uint8_t*>(inputPtr), width, height);

    env->ReleaseByteArrayElements(frameBytes, inputPtr, 0);

    if (!processedData) return nullptr;

    int size = width * height * 4;  // RGBA bytes count

    jbyteArray outputBytes = env->NewByteArray(size);
    env->SetByteArrayRegion(outputBytes, 0, size, reinterpret_cast<jbyte*>(processedData));

    // Free processedData if allocated from heap in flam_edgedetector_process_frame
    delete[] processedData;

    return outputBytes;
}

// Example ref for flam_edgedetector_process_frame implementation
uint8_t* flam_edgedetector_process_frame(const uint8_t* inputData, int width, int height); // declaration ONLY
