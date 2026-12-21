cmake_minimum_required(VERSION 3.22.1)
project(axt_qwen LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
# Same upstream build as the Termux package previously tested on Tín's device.
set(A06_LLAMA_SHA "d2462f8f7ac6d80070a587ffebf6cd73730f4280")
if(NOT EXISTS "${A06_LLAMA_DIR}/include/llama.h")
    message(FATAL_ERROR "Prepare pinned llama.cpp source (see docs/A06_NATIVE_QWEN.md)")
endif()
find_package(Git REQUIRED)
execute_process(COMMAND "${GIT_EXECUTABLE}" -C "${A06_LLAMA_DIR}" rev-parse HEAD
    OUTPUT_VARIABLE SOURCE_REV OUTPUT_STRIP_TRAILING_WHITESPACE RESULT_VARIABLE SOURCE_RESULT)
if(NOT SOURCE_RESULT EQUAL 0 OR NOT SOURCE_REV STREQUAL A06_LLAMA_SHA)
    message(FATAL_ERROR "Unexpected llama.cpp revision")
endif()
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
foreach(option LLAMA_BUILD_COMMON LLAMA_BUILD_TESTS LLAMA_BUILD_TOOLS LLAMA_BUILD_EXAMPLES
    LLAMA_BUILD_SERVER LLAMA_BUILD_APP LLAMA_BUILD_UI LLAMA_OPENSSL GGML_NATIVE GGML_OPENMP
    GGML_LLAMAFILE GGML_VULKAN GGML_OPENCL GGML_BACKEND_DL GGML_CPU_ALL_VARIANTS GGML_RPC GGML_BLAS)
    set(${option} OFF CACHE BOOL "" FORCE)
endforeach()
add_subdirectory("${A06_LLAMA_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/llama")
add_library(axt_qwen SHARED qwen_jni.cpp)
target_link_libraries(axt_qwen PRIVATE llama log android)
# A05.55: the model file is read as it is used, not all at once (see __wrap_mmap in qwen_jni.cpp).
target_link_options(axt_qwen PRIVATE "-Wl,--wrap=mmap" "-Wl,--wrap=posix_madvise")
