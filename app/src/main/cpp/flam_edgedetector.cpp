//
// Created by Sherin P S on 08-10-2025.
//
#include <jni.h>
#include <android/log.h>

extern "C"
JNIEXPORT void JNICALL
Java_com_example_flam_1edgedetector_MainActivity_processFrame(JNIEnv* env, jobject thiz,
                                                              jbyteArray frameBytes,
                                                              jint width, jint height)
 {
    jsize length = env->GetArrayLength(frameBytes);

    __android_log_print(ANDROID_LOG_DEBUG, "FlamEdgeDetector",
                        "Received frame size: %d, width: %d, height: %d", length, width, height);

    // Simple stub processing - do nothing or invert bytes if needed here
}
