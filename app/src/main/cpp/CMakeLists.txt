# CMakeLists.txt for FluidSynth JNI wrapper
# Uses dlopen/dlsym to load FluidSynth at runtime
# libfluidsynth.so is included via jniLibs folder

cmake_minimum_required(VERSION 3.18.1)

project("fluidsynth_jni")

# FluidSynth headers (downloaded from official repo)
set(FLUIDSYNTH_INCLUDE_DIR ${CMAKE_CURRENT_SOURCE_DIR}/include)

# Create our JNI wrapper library
add_library(fluidsynth_jni SHARED
    fluidsynth_jni.cpp
)

# Add FluidSynth headers to include path
target_include_directories(fluidsynth_jni PRIVATE
    ${FLUIDSYNTH_INCLUDE_DIR}
)

# Find the log library for Android logging
find_library(log-lib log)

# We use dlopen/dlsym to load FluidSynth at runtime
# libfluidsynth.so is packaged via jniLibs/arm64-v8a/
target_link_libraries(fluidsynth_jni
    ${log-lib}
    dl  # For dlopen/dlsym
)

# C++17 standard
set_target_properties(fluidsynth_jni PROPERTIES
    CXX_STANDARD 17
    CXX_STANDARD_REQUIRED ON
)

# Compiler flags
target_compile_options(fluidsynth_jni PRIVATE
    -Wall
    -Wextra
    -Wno-unused-parameter  # JNI functions have unused env/clazz params
    -Werror=return-type
    -fvisibility=hidden  # Hide internal symbols
)

# Export JNI functions
target_compile_definitions(fluidsynth_jni PRIVATE
    FLUIDSYNTH_NOT_A_DLL  # Prevent DLL import/export macros on Android
)

# 16KB page alignment for newer Android devices
target_link_options(fluidsynth_jni PRIVATE
    -Wl,-z,max-page-size=16384
)

# emu2413 1.6.2 (2e4f6f9752f43cc33572c6636ca31a647600732c).
# The upstream MIT notice ships in assets/studio/EMU2413-LICENSE.txt.
add_library(ym2413_studio SHARED ym2413_studio_jni.c emu2413/emu2413.c)
target_link_libraries(ym2413_studio PRIVATE m)
target_link_options(ym2413_studio PRIVATE -Wl,-z,max-page-size=16384)

# Clé des images chiffrées de l'APK, brouillée dans le binaire (voir assetkey_jni.cpp).
add_library(a2u_assetkey SHARED assetkey_jni.cpp)
target_link_options(a2u_assetkey PRIVATE -Wl,-z,max-page-size=16384)

# Coin pusher : Jolt Physics 5.7.0 (MIT, jolt/LICENSE), compilé optimisé même en debug.
set(PHYSICS_REPO_ROOT ${CMAKE_CURRENT_SOURCE_DIR}/jolt)
include(${PHYSICS_REPO_ROOT}/Jolt/Jolt.cmake)
# -UJPH_DEBUG : en debug, Jolt définirait JPH_DEBUG (donc toutes ses assertions et validations internes, très lourdes) ;
# le jeu doit tourner à la même vitesse qu'en release. Les deux cibles doivent s'accorder (structures en-tête).
target_compile_options(Jolt PRIVATE -O2 -Wno-everything -UJPH_DEBUG)
add_library(coinpusher SHARED coinpusher_jni.cpp)
target_link_libraries(coinpusher PRIVATE Jolt)
target_compile_options(coinpusher PRIVATE -O2 -UJPH_DEBUG)
target_link_options(coinpusher PRIVATE -Wl,-z,max-page-size=16384)
