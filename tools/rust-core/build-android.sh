#!/usr/bin/env bash
# Builds libridge_core.so for Android (arm64-v8a + armeabi-v7a) and copies it
# into app/src/main/jniLibs so CI needs no NDK/Rust toolchain.
# Usage: NDK=/path/to/android-ndk-r25c tools/rust-core/build-android.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CORE="$ROOT/tools/rust-core"
NDK="${NDK:?Set NDK to an Android NDK r25+ root}"
HOST="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
OUT="$ROOT/app/src/main/jniLibs"

build_abi() {
  local triple="$1" abi="$2" cc_abi="$3"
  local cc="$HOST/bin/${cc_abi}-clang"
  local ar="$HOST/bin/llvm-ar"
  local target_env="$(echo "$triple" | tr '-' '_' | tr '[:lower:]' '[:upper:]')"
  export "CARGO_TARGET_${target_env}_LINKER=$cc"
  export "CARGO_TARGET_${target_env}_AR=$ar"
  export "CC_${triple//-/_}=$cc"
  export "AR_${triple//-/_}=$ar"
  (cd "$CORE" && cargo build --release --target "$triple" --offline)
  mkdir -p "$OUT/$abi"
  "$cc" -shared -fPIC -O2 -Wl,--gc-sections -Wl,--exclude-libs,ALL \
    -I"$HOST/sysroot/usr/include" \
    "$CORE/jni/jni_bridge.c" \
    -Wl,--whole-archive "$CORE/target/$triple/release/libridge_core.a" -Wl,--no-whole-archive \
    -lm -ldl -o "$OUT/$abi/libridge_core.so"
  "$HOST/bin/llvm-strip" --strip-unneeded "$OUT/$abi/libridge_core.so"
  ls -l "$OUT/$abi/libridge_core.so"
}

build_abi aarch64-linux-android arm64-v8a aarch64-linux-android21
build_abi armv7-linux-androideabi armeabi-v7a armv7a-linux-androideabi21
