#!/bin/sh
set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
IMAGE_NAME=tacta-counter-android:local
OUTPUT_DIR="$ROOT_DIR/build-output"
GRADLE_CACHE_DIR="$ROOT_DIR/.gradle-docker-cache"

mkdir -p "$OUTPUT_DIR" "$GRADLE_CACHE_DIR"
docker build --tag "$IMAGE_NAME" --file "$ROOT_DIR/Dockerfile" "$ROOT_DIR"

docker run --rm \
  --user "$(id -u):$(id -g)" \
  --volume "$ROOT_DIR:/workspace" \
  --volume "$OUTPUT_DIR:/output" \
  --volume "$GRADLE_CACHE_DIR:/gradle-cache" \
  --env HOME=/tmp \
  --env GRADLE_USER_HOME=/gradle-cache \
  --workdir /workspace \
  --entrypoint /bin/sh \
  "$IMAGE_NAME" \
  -c 'gradle --no-daemon assembleDebug && cp app/build/outputs/apk/debug/app-debug.apk /output/tacta-counter-debug.apk'

printf 'APK written to %s\n' "$OUTPUT_DIR/tacta-counter-debug.apk"
