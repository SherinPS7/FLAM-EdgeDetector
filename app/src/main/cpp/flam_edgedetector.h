#ifndef FLAM_EDGEDETECTOR_H
#define FLAM_EDGEDETECTOR_H

#include <cstdint>

uint8_t* flam_edgedetector_process_frame(const uint8_t* inputData, int width, int height);
uint8_t* flam_edgedetector_grayscale(const uint8_t* inputData, int width, int height);
uint8_t* flam_edgedetector_canny(const uint8_t* inputData, int width, int height);

#endif
