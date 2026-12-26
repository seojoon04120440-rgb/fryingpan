#!/bin/sh
# 필요: gcc, ffmpeg, python3 (numpy, scipy, pillow)
set -e
cd "$(dirname "$0")"
gcc -O3 -march=native -ffast-math -shared -fPIC core.c -o core.so -lm
python3 texture.py && python3 p3.py && python3 packit.py && python3 anims.py && python3 fmt.py
