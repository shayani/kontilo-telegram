#!/usr/bin/env bash
set -euo pipefail

IMAGE="kontilo-telegram-builder"
PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
OUTPUT_DIR="${PROJECT_DIR}/apk-output"

mkdir -p "${OUTPUT_DIR}"

echo "=== Construindo kontilo-telegram APK ==="

# Extrai versionName do app/build.gradle.kts
VERSION=$(grep 'versionName' "${PROJECT_DIR}/app/build.gradle.kts" | sed 's/.*"\(.*\)".*/\1/')
echo "Versão: ${VERSION}"
echo "Projeto: ${PROJECT_DIR}"
echo "Saída:   ${OUTPUT_DIR}"
echo ""

if ! docker image inspect "${IMAGE}" >/dev/null 2>&1; then
    echo "[1/2] Buildando imagem Docker (primeira vez — pode levar vários minutos)..."
    docker build -t "${IMAGE}" "${PROJECT_DIR}"
else
    echo "[1/2] Imagem já existe, pulando build."
fi

echo "[2/2] Executando Gradle assembleDebug no container..."

docker run --rm \
    -v "${PROJECT_DIR}:/workspace" \
    -v "${PROJECT_DIR}/.gradle-cache:/root/.gradle" \
    -w /workspace \
    "${IMAGE}" \
    bash -c "./gradlew assembleDebug"

echo ""
echo "=== Build concluído! ==="

APK_SRC="${PROJECT_DIR}/app/build/outputs/apk/debug/app-debug.apk"
if [ -f "${APK_SRC}" ]; then
    cp "${APK_SRC}" "${OUTPUT_DIR}/kontilo-telegram-v${VERSION}-$(date +%Y%m%d-%H%M%S).apk"
    cp "${APK_SRC}" "${OUTPUT_DIR}/kontilo-telegram-v${VERSION}.apk"
    ls -lh "${OUTPUT_DIR}/"*.apk
    echo ""
    echo "APK pronto: ${OUTPUT_DIR}/kontilo-telegram-v${VERSION}.apk"
else
    echo "ERRO: APK não foi gerado. Verifique os logs acima."
    exit 1
fi
