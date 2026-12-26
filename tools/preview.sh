#!/bin/sh
# 사용: tools/preview.sh <JOML 클래스 폴더나 jar> [all|model|first]
cd "$(dirname "$0")/.." && mkdir -p build/preview && javac -nowarn -d build/preview -cp "$1" src/client/java/kr/hwando/client/render/HwandoMesh.java src/client/java/kr/hwando/client/render/HwandoPose.java src/client/java/kr/hwando/client/hud/StaminaGauge.java tools/Preview.java && java -Djava.awt.headless=true -cp "build/preview:$1" Preview "$2"
