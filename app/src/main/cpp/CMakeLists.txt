cmake_minimum_required(VERSION 3.22.1)

project("flam_edgedetector")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS ON)
add_definitions(-DCV_DNN_DONT_ADD_INLINE_NS)

include_directories(include)

add_library(${PROJECT_NAME} SHARED
        native-lib.cpp
        flam_edgedetector.cpp)

add_library(opencv_java4 SHARED IMPORTED)
set_target_properties(opencv_java4 PROPERTIES IMPORTED_LOCATION
        ${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libopencv_java4.so)

target_link_libraries(${PROJECT_NAME}
        android
        log
        opencv_java4
)
