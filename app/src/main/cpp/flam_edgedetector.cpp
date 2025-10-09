#include "flam_edgedetector.h"
#include <android/log.h>
#include <opencv2/core.hpp>
#include <opencv2/imgproc.hpp>
#include <cstring>

#define LOG_TAG "FlamEdgeDetector"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

// Helper function to log Mat info
void logMatInfo(const cv::Mat& mat, const char* name) {
    LOGI("%s - rows: %d cols: %d channels: %d depth: %d total bytes: %lu",
         name, mat.rows, mat.cols, mat.channels(), mat.depth(), mat.total() * mat.elemSize());
}

uint8_t* flam_edgedetector_invert(const uint8_t* inputData, int width, int height) {
    LOGI("Invert filter started");

    // Create Mat with explicit stride, OpenCV expects step=width*4 for CV_8UC4
    cv::Mat inputMat(height, width, CV_8UC4, const_cast<uint8_t*>(inputData), width * 4);
    logMatInfo(inputMat, "InputMat");

    // Invert colors for clear visual test
    cv::Mat outputMat;
    cv::bitwise_not(inputMat, outputMat);
    logMatInfo(outputMat, "OutputMat");

    int size = outputMat.total() * outputMat.elemSize();
    uint8_t* outputBuffer = new uint8_t[size];
    std::memcpy(outputBuffer, outputMat.data, size);

    LOGI("Invert filter done, output size: %d", size);
    return outputBuffer;
}

//uint8_t* flam_edgedetector_grayscale(const uint8_t* inputData, int width, int height) {
//    LOGI("Grayscale processing started");
//    cv::Mat inputMat(height, width, CV_8UC4, const_cast<uint8_t*>(inputData), width * 4);
//    logMatInfo(inputMat, "InputMat");
//
//    cv::Mat grayMat, outputMat;
//    cv::cvtColor(inputMat, grayMat, cv::COLOR_RGBA2GRAY);
//    cv::equalizeHist(grayMat, grayMat);
//    cv::cvtColor(grayMat, outputMat, cv::COLOR_GRAY2RGBA);
//    logMatInfo(outputMat, "OutputMat");
//
//    int size = outputMat.total() * outputMat.elemSize();
//    uint8_t* outputBuffer = new uint8_t[size];
//    std::memcpy(outputBuffer, outputMat.data, size);
//    LOGI("Grayscale processing done, output size: %d", size);
//    return outputBuffer;
//}

uint8_t* flam_edgedetector_grayscale(const uint8_t* inputData, int width, int height) {
    LOGI("Grayscale processing started");
    cv::Mat inputMat(height, width, CV_8UC4, const_cast<uint8_t*>(inputData), width * 4);
    logMatInfo(inputMat, "InputMat");

    // Convert RGBA to GRAY
    cv::Mat grayMat;
    cv::cvtColor(inputMat, grayMat, cv::COLOR_RGBA2GRAY);

    // Instead of converting back to RGBA, keep it as 1-channel grayscale for debug
    // Fill only the R channel, set G/B/A to zero for visual debug
    cv::Mat debugMat(height, width, CV_8UC4, cv::Scalar(0, 0, 0, 255));
    // Copy gray value to all channels
    std::vector<cv::Mat> channels;
    for (int i = 0; i < 4; ++i)
        channels.push_back(grayMat);
    cv::merge(channels, debugMat);

    logMatInfo(debugMat, "DebugGrayOutput");

    int size = debugMat.total() * debugMat.elemSize();
    uint8_t* outputBuffer = new uint8_t[size];
    std::memcpy(outputBuffer, debugMat.data, size);
    LOGI("Grayscale processing done, output size: %d", size);
    return outputBuffer;
}

uint8_t* flam_edgedetector_canny(const uint8_t* inputData, int width, int height) {
    LOGI("Edge detection processing started");
    cv::Mat inputMat(height, width, CV_8UC4, const_cast<uint8_t*>(inputData), width * 4);
    logMatInfo(inputMat, "InputMat");

    cv::Mat grayMat, edges, outputMat;
    cv::cvtColor(inputMat, grayMat, cv::COLOR_RGBA2GRAY);
    cv::GaussianBlur(grayMat, grayMat, cv::Size(5,5), 1.5);
    cv::Canny(grayMat, edges, 100, 200);
    cv::cvtColor(edges, outputMat, cv::COLOR_GRAY2RGBA);
    logMatInfo(outputMat, "OutputMat");

    int size = outputMat.total() * outputMat.elemSize();
    uint8_t* outputBuffer = new uint8_t[size];
    std::memcpy(outputBuffer, outputMat.data, size);
    LOGI("Edge detection processing done, output size: %d", size);
    return outputBuffer;
}
