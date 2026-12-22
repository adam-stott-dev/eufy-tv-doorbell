cmake_minimum_required(VERSION 3.22.1)
project(node32 CXX)

add_library(node32 SHARED node32.cpp)
target_link_libraries(node32 log dl)
