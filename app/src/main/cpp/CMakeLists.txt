cmake_minimum_required(VERSION 3.22.1)
project("lyrics_dsp")

add_library(
    lyrics_dsp
    SHARED
    mel_spectrogram.cpp
)

find_library(log-lib log)

target_link_libraries(
    lyrics_dsp
    ${log-lib}
)
