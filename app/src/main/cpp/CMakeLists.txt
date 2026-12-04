cmake_minimum_required(VERSION 3.22.1)
project(kixgb C)

add_library(kixgb SHARED native_emulator.c minigb_apu.c)
target_include_directories(kixgb PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${CMAKE_CURRENT_SOURCE_DIR}/peanut
)
target_compile_features(kixgb PRIVATE c_std_99)
target_compile_options(kixgb PRIVATE -O3 -fvisibility=hidden -Wall -Wextra)
