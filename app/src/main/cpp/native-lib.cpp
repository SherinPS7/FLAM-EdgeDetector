#include <jni.h>
#include <string>
#include <android/log.h>

// Forward declaration of native processing function in flam_edgedetector.cpp
void flam_edgedetector_process_frame(uint8_t* data, int width, int height);

#define LOG_TAG "NativeLib"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

extern "C"
JNIEXPORT jstring JNICALL
Java_com_example_flam_1edgedetector_MainActivity_stringFromJNI(JNIEnv* env, jobject /* this */) {
    std::string hello = "Hello from C++";
    return env->NewStringUTF(hello.c_str());
}

extern "C"
JNIEXPORT void JNICALL
Java_com_example_flam_1edgedetector_MainActivity_processFrame(JNIEnv* env, jobject /* this */,
                                                              jbyteArray frameBytes,
                                                              jint width, jint height) {
    LOGI("JNI processFrame called. Frame size: %d x %d", width, height);

    if (!frameBytes) {
        LOGI("frameBytes is null");
        return;
    }

    jbyte* framePtr = env->GetByteArrayElements(frameBytes, nullptr);
    if (!framePtr) {
        LOGI("Failed to get framePtr");
        return;
    }

    // Call native processing function implemented elsewhere
    flam_edgedetector_process_frame(reinterpret_cast<uint8_t*>(framePtr), width, height);

    env->ReleaseByteArrayElements(frameBytes, framePtr, 0);
}
