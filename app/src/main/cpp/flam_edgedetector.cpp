#include <android/log.h>
#include <opencv2/core.hpp>
#include <opencv2/imgproc.hpp>

#define LOG_TAG "FlamEdgeDetector"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

void flam_edgedetector_process_frame(uint8_t* data, int width, int height) {
    // Wrap raw data in an OpenCV matrix assuming RGBA input format
    cv::Mat inputMat(height, width, CV_8UC4, data);
    cv::Mat grayMat;

    // Convert RGBA to grayscale
    cv::cvtColor(inputMat, grayMat, cv::COLOR_RGBA2GRAY);

    // Log first pixel grayscale value as a simple example
    uint8_t firstPixelGray = grayMat.at<uint8_t>(0, 0);
    LOGI("First pixel grayscale: %d", firstPixelGray);

    // TODO: Add further processing here (edge detection, filtering, etc.)
}
//