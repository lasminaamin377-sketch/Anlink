#!/usr/bin/env bash
# Build biner native (arm64) pakai NDK + sumber tinyalsa, hasil ke assets/bin
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_ROOT:-}}}"
if [ -z "$NDK" ] || [ ! -d "$NDK" ]; then
  NDK="$(ls -d "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"/ndk/* | sort -V | tail -1)"
fi
echo "NDK: $NDK"
CC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android29-clang"
STRIP="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
W="$(mktemp -d)"
git clone --depth 1 --branch v1.1.1 https://github.com/tinyalsa/tinyalsa "$W/ta" \
  || git clone --depth 1 https://github.com/tinyalsa/tinyalsa "$W/ta"
TA="$W/ta"
mkdir -p "$W/src" "$W/obj" "$ROOT/app/src/main/assets/bin"
cp "$ROOT"/native/*.c "$W/src/"
# sesuaikan field pcm_config yang tidak ada di versi tinyalsa ini
for f in silence_size avail_min silence_threshold; do
  if ! grep -rq "$f" "$TA/include"; then sed -i "/\.$f/d" "$W/src/"*.c; fi
done
CFLAGS="-O2 -Wno-everything -I$TA/include -I$ROOT/native/shim"
for c in "$TA"/src/*.c; do $CC $CFLAGS -c "$c" -o "$W/obj/$(basename "$c").o"; done
for p in androlink_engine router monitor_mixer androlink_test; do
  $CC $CFLAGS "$W/src/$p.c" "$W/obj/"*.o -o "$ROOT/app/src/main/assets/bin/$p" -lm -ldl
  "$STRIP" "$ROOT/app/src/main/assets/bin/$p" || true
  echo "OK $p"
done
