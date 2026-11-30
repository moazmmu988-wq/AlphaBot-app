cmake_minimum_required(VERSION 3.22.1)

# أهم سطر: بناء سريع (Release) بدل Debug البطيء
set(CMAKE_BUILD_TYPE Release CACHE STRING "" FORCE)

project("alphabot_native")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# إعدادات llama.cpp
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

# تسريع المعالج (أغلب موبايلات 2018 وبعدها بتدعمه)
set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod" CACHE STRING "" FORCE)

add_subdirectory(llama.cpp ${CMAKE_BINARY_DIR}/llama-build)

add_library(alphabot_native SHARED native-lib.cpp)
target_link_libraries(alphabot_native llama android log)
