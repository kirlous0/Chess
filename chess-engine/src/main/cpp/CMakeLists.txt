cmake_minimum_required(VERSION 3.22.1)
project("rukn_stockfish_jni" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Optional Stockfish upstream C++ sources (if placed under src/main/cpp/stockfish/)
file(GLOB STOCKFISH_SOURCES "${CMAKE_CURRENT_SOURCE_DIR}/stockfish/*.cpp")

add_library(rukn_stockfish_jni SHARED
    uci_bridge.cpp
    stockfish_jni.cpp
    ${STOCKFISH_SOURCES}
)

if(STOCKFISH_SOURCES)
    target_compile_definitions(rukn_stockfish_jni PRIVATE HAS_EMBEDDED_STOCKFISH=1)
    target_include_directories(rukn_stockfish_jni PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/stockfish")
endif()

find_library(log-lib log)
target_link_libraries(rukn_stockfish_jni PRIVATE ${log-lib} pthread)
