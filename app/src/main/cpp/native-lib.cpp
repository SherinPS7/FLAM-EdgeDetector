#include <jni.h>
#include <string>
#include <android/log.h>
#include "flam_edgedetector.h"  // Include header defining processing functions

#define LOG_TAG "NativeLib"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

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

    uint8_t* processedData = flam_edgedetector_process_frame(reinterpret_cast<uint8_t*>(inputPtr), width, height);

    env->ReleaseByteArrayElements(frameBytes, inputPtr, 0);

    if (!processedData) return nullptr;

    int size = width * height * 4;

    jbyteArray outputBytes = env->NewByteArray(size);
    env->SetByteArrayRegion(outputBytes, 0, size, reinterpret_cast<jbyte*>(processedData));

    delete[] processedData;

    return outputBytes;
}
