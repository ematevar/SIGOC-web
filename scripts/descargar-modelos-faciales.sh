#!/bin/sh
# Descarga los modelos YuNet y SFace de OpenCV Zoo y verifica su SHA-256.
# Uso: sh scripts/descargar-modelos-faciales.sh [directorio-destino]
set -eu

DESTINO="${1:-$(dirname "$0")/../models/face}"
BASE="https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models"

verificar() {
    echo "$2  $1" | sha256sum -c - >/dev/null 2>&1
}

descargar() {
    archivo="$DESTINO/$2"
    if [ -f "$archivo" ] && verificar "$archivo" "$3"; then
        echo "OK (ya existe): $2"
        return 0
    fi
    echo "Descargando $2..."
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL --retry 3 -o "$archivo.part" "$BASE/$1/$2"
    else
        wget -q -O "$archivo.part" "$BASE/$1/$2"
    fi
    if ! verificar "$archivo.part" "$3"; then
        rm -f "$archivo.part"
        echo "ERROR: SHA-256 inesperado para $2" >&2
        exit 1
    fi
    mv "$archivo.part" "$archivo"
    echo "OK: $2"
}

mkdir -p "$DESTINO"
descargar face_detection_yunet face_detection_yunet_2023mar.onnx \
    8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4
descargar face_recognition_sface face_recognition_sface_2021dec.onnx \
    0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79
