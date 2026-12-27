# MGS2 from the HD Collection, recompiled with ReXGlue.
cmake_minimum_required(VERSION 3.25)
project(mgs2 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 23)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(rexglue 0.16.0 REQUIRED CONFIG)
rexglue_project(mgs2 OUTPUT_DIR generated/mgs2)
include(../common/recomp.cmake)
recomp_game(mgs2 LABEL "MGS2 HD Recomp" VERSION 0.17 VERSION_CODE 17)
