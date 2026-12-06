cmake_minimum_required(VERSION 3.22.1)
project("telefam_core" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
set(CMAKE_CXX_VISIBILITY_PRESET hidden)
set(CMAKE_VISIBILITY_INLINES_HIDDEN ON)

option(TELEFAM_ALLOW_SIMULATION "Allow debug-only auth simulation" OFF)

add_library(
    telefam_core
    SHARED
    telefam_crypto.cpp
    telefam_fingerprint.cpp
    telefam_ratelimit.cpp
    telefam_storage.cpp
    telefam_profile.cpp
    telefam_contacts.cpp
    telefam_settings.cpp
    telefam_chat.cpp
    telefam_auth_engine.cpp
    telefam_jni.cpp
)

target_compile_options(
    telefam_core
    PRIVATE
    -Wall
    -Wextra
    -Werror=return-type
    -fvisibility=hidden
    -fvisibility-inlines-hidden
    -ffunction-sections
    -fdata-sections
    -fstack-protector-strong
    $<$<CONFIG:Release>:-O3>
    $<$<CONFIG:Release>:-DNDEBUG>
    $<$<CONFIG:Release>:-D_FORTIFY_SOURCE=2>
)

target_link_options(
    telefam_core
    PRIVATE
    -Wl,--gc-sections
    -Wl,-z,relro,-z,now
    $<$<CONFIG:Release>:-Wl,--strip-all>
)

if(TELEFAM_ALLOW_SIMULATION)
    target_compile_definitions(telefam_core PRIVATE TELEFAM_DEBUG_SIMULATION=1)
endif()

find_library(log-lib log)

target_link_libraries(
    telefam_core
    ${log-lib}
)
