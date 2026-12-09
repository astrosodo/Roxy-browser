cmake_minimum_required(VERSION 3.25)
project(roxy_music C)

set(CMAKE_C_STANDARD 17)
set(CMAKE_C_EXTENSIONS ON)

add_executable(roxy_music main.c)
target_compile_options(roxy_music PRIVATE -Wall -Wextra -Wno-unused-parameter -Wno-sign-compare)

# Title ID, dashboard name and version, so saves and logs are our own.
xsdk_add_xex(roxy_music
    TITLE_ID 0x524F5859
    NAME "Roxy Music 360"
    VERSION 0.1.0.0
)
