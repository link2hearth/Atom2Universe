# Banc du coin pusher (exécutable pour adb shell, hors APK). Construit à la main :
# voir l'en-tête de coinpusher_bench.cpp.
cmake_minimum_required(VERSION 3.18)
project(coinpusher_bench CXX)
set(PHYSICS_REPO_ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../jolt)
include(${PHYSICS_REPO_ROOT}/Jolt/Jolt.cmake)
if(MSVC)
    # Construction sur le PC (tas de départ « bake ») : Visual Studio Build Tools, génération « Visual Studio 17 2022 ».
    target_compile_options(Jolt PRIVATE /O2 /w)
    set(BENCH_OPT /O2 /w)
else()
    target_compile_options(Jolt PRIVATE -O2 -Wno-everything)
    set(BENCH_OPT -O2)
endif()
add_executable(coinpusher_bench coinpusher_bench.cpp)
target_link_libraries(coinpusher_bench PRIVATE Jolt)
target_compile_options(coinpusher_bench PRIVATE ${BENCH_OPT})
