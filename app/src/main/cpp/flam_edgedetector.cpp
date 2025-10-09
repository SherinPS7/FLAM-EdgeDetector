#include "flam_edgedetector.h"
#include <android/log.h>
#include <opencv2/core.hpp>
#include <opencv2/imgproc.hpp>
#include <cstring>

#define LOG_TAG "FlamEdgeDetector"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

uint8_t* flam_edgedetector_process_frame(const uint8_t* inputData, int width, int height) {
    cv::Mat inputMat(height, width, CV_8UC4, const_cast<uint8_t*>(inputData));
    cv::Mat grayMat, edges, outputMat;

    cv::cvtColor(inputMat, grayMat, cv::COLOR_RGBA2GRAY);
    cv::Canny(grayMat, edges, 50, 150);
    cv::cvtColor(edges, outputMat, cv::COLOR_GRAY2RGBA);

    int size = outputMat.total() * outputMat.elemSize();
    uint8_t* outputBuffer = new uint8_t[size];
    std::memcpy(outputBuffer, outputMat.data, size);
    return outputBuffer;
}
