#include <android/log.h>
#include <opencv2/core.hpp>
#include <opencv2/imgproc.hpp>

#define LOG_TAG "FlamEdgeDetector"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

uint8_t* flam_edgedetector_process_frame(const uint8_t* inputData, int width, int height) {
    // Wrap input RGBA bytes into OpenCV Mat
    cv::Mat inputMat(height, width, CV_8UC4, const_cast<uint8_t*>(inputData));
    cv::Mat grayMat, edges, outputMat;

    // Convert to grayscale
    cv::cvtColor(inputMat, grayMat, cv::COLOR_RGBA2GRAY);

    // Apply Canny edge detector
    cv::Canny(grayMat, edges, 50, 150);

    // Convert edges to RGBA so Android can display it directly
    cv::cvtColor(edges, outputMat, cv::COLOR_GRAY2RGBA);

    // Allocate buffer for output data
    int size = outputMat.total() * outputMat.elemSize();
    uint8_t* outputBuffer = new uint8_t[size];
    memcpy(outputBuffer, outputMat.data, size);

    return outputBuffer;
}
