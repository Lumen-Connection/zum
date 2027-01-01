#!/usr/bin/env bash
# Testa e compila o motor em Rust para os processadores de celular. Precisa do Rust, dos alvos Android e do NDK.
set -euo pipefail
cd "$(dirname "$0")/motor"
NDK=$(ls -d "$(cygpath -m "$ANDROID_HOME")"/ndk/* | tail -1); CC=$NDK/toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe
cargo test --quiet
ABIS="arm64-v8a:aarch64-linux-android:aarch64-linux-android26 armeabi-v7a:armv7-linux-androideabi:armv7a-linux-androideabi26 x86_64:x86_64-linux-android:x86_64-linux-android26"; ALVOS=()
for A in $ABIS; do
  IFS=: read -r abi alvo clang <<< "$A"; V=$(echo "$alvo" | tr a-z- A-Z_)
  export "CARGO_TARGET_${V}_LINKER=$CC" "CARGO_TARGET_${V}_RUSTFLAGS=-Clink-arg=--target=$clang -Clink-arg=-Wl,-z,max-page-size=16384"; ALVOS+=(--target "$alvo")
done
cargo build --quiet --release "${ALVOS[@]}"
for A in $ABIS; do IFS=: read -r abi alvo clang <<< "$A"; mkdir -p "../lib/$abi"; cp "target/$alvo/release/libmotor.so" "../lib/$abi/"; done
ls -l ../lib/*/libmotor.so
