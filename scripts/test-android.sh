#!/bin/sh
set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
IMAGE_NAME=tacta-counter-android:test
# Robolectric's native runtime has no Linux arm64 build, so tests always run as x86_64.
PLATFORM=linux/amd64
GRADLE_CACHE_DIR="$ROOT_DIR/.gradle-docker-cache"
# Robolectric downloads its Android runtime here; keeping it avoids refetching on every run.
ROBOLECTRIC_M2_DIR="$GRADLE_CACHE_DIR/robolectric-m2"

mkdir -p "$GRADLE_CACHE_DIR" "$ROBOLECTRIC_M2_DIR"
docker build --platform "$PLATFORM" --tag "$IMAGE_NAME" --file "$ROOT_DIR/Dockerfile" "$ROOT_DIR"

docker run --rm \
  --platform "$PLATFORM" \
  --user "$(id -u):$(id -g)" \
  --volume "$ROOT_DIR:/workspace" \
  --volume "$GRADLE_CACHE_DIR:/gradle-cache" \
  --volume "$ROBOLECTRIC_M2_DIR:/tmp/.m2" \
  --env HOME=/tmp \
  --env GRADLE_USER_HOME=/gradle-cache \
  --workdir /workspace \
  --entrypoint gradle \
  "$IMAGE_NAME" \
  --no-daemon :app:testDebugUnitTest
