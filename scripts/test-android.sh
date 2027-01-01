#!/bin/sh
set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
IMAGE_NAME=tacta-counter-android:local
GRADLE_CACHE_DIR="$ROOT_DIR/.gradle-docker-cache"

mkdir -p "$GRADLE_CACHE_DIR"
docker build --tag "$IMAGE_NAME" --file "$ROOT_DIR/Dockerfile" "$ROOT_DIR"

docker run --rm \
  --user "$(id -u):$(id -g)" \
  --volume "$ROOT_DIR:/workspace" \
  --volume "$GRADLE_CACHE_DIR:/gradle-cache" \
  --env HOME=/tmp \
  --env GRADLE_USER_HOME=/gradle-cache \
  --workdir /workspace \
  --entrypoint gradle \
  "$IMAGE_NAME" \
  --no-daemon :app:testDebugUnitTest
