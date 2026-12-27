# MGS2 from the HD Collection, recompiled with ReXGlue.
cmake_minimum_required(VERSION 3.25)
project(mgs2 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 23)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(rexglue 0.16.0 REQUIRED CONFIG)
rexglue_project(mgs2 OUTPUT_DIR generated/mgs2)
# Nothing calls it, and its 50000 calls in one function take a compiler 10 to 20 minutes.
set_source_files_properties(generated/mgs2/mgs2_register.cpp PROPERTIES HEADER_FILE_ONLY ON)

# OBJECT and never STATIC: an archive would silently drop the hooks.
add_library(mgs2_common OBJECT src/mgs2_hooks.cpp src/perf.cpp src/pause.cpp src/blackbox.cpp)
rexglue_setup_host_library(mgs2_common)

if (ANDROID)
  add_library(mgs2 SHARED src/main.cpp)
else ()
  add_executable(mgs2 src/main.cpp)
endif ()
rexglue_setup_target(mgs2)
target_link_libraries(mgs2 PRIVATE mgs2_common)

if (ANDROID)
  # Without this every call between game functions goes through the PLT.
  target_link_options(mgs2 PRIVATE -Wl,-Bsymbolic-functions)
  target_compile_options(mgs2_recompiled PRIVATE -fno-stack-protector)

  # Custom GPU drivers (Turnip). The hook libraries go into the APK.
  add_subdirectory(third_party/libadrenotools)
  target_link_libraries(mgs2 PRIVATE adrenotools)

  # Needs patches/rexglue-0.16.0-android-drivers-and-launcher.patch in the SDK.
  set(MGS2_VERSION 0.14)
  set(MGS2_VERSION_CODE 14)
  file(GLOB REXGLUE_ANDROID_JAVA_SOURCES CONFIGURE_DEPENDS
       "${CMAKE_CURRENT_SOURCE_DIR}/android/java/com/mgshd/recomp/*.java")
  set(REXGLUE_ANDROID_RESOURCES "${CMAKE_CURRENT_SOURCE_DIR}/android/res")
  set(REXGLUE_ANDROID_ASSETS "${CMAKE_CURRENT_SOURCE_DIR}/android/assets")
  set(REXGLUE_ANDROID_MANIFEST "${CMAKE_CURRENT_SOURCE_DIR}/android/AndroidManifest.xml.in")
  rexglue_add_android_apk(
    mgs2_android
    TARGET mgs2
    PACKAGE com.mgshd.recomp.mgs2
    LABEL "MGS2 HD Recomp"
    LIBRARIES main_hook hook_impl file_redirect_hook gsl_alloc_hook
  )
endif ()
if (MGS2_AUDIO_DUMP)
  target_compile_definitions(mgs2_common PRIVATE MGS2_AUDIO_DUMP)
endif ()
