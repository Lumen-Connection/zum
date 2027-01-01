#!/usr/bin/env bash
# Compila o leitor de CBR para os processadores de celular. Só precisa rodar de novo se nativo/ ou unrar/ mudar.
set -euo pipefail
cd "$(dirname "$0")"
NDK=$(ls -d "$(cygpath -m "$ANDROID_HOME")"/ndk/* | tail -1); CC=$NDK/toolchains/llvm/prebuilt/windows-x86_64/bin/clang++.exe
F="strlist strfn pathfn smallfn global file filefn filcreat archive arcread unicode system crypt crc rawread encname resource match timefn rdwrfn consio options errhnd rarvm secpassword rijndael getbits sha1 sha256 blake2s hash extinfo extract volume list find unpack headers threadpool rs16 cmddata ui largepage filestr scantree dll qopen rar"
rm -f lib/*/libzum.so; T=$(mktemp -d)
for A in arm64-v8a:aarch64-linux-android26 armeabi-v7a:armv7a-linux-androideabi26 x86_64:x86_64-linux-android26; do
  abi=${A%%:*}; mkdir -p lib/$abi $T/$abi
  O="--target=${A##*:} -Os -std=c++17 -fPIC -fvisibility=hidden -ffunction-sections -fdata-sections -w -D_FILE_OFFSET_BITS=64 -D_LARGEFILE_SOURCE -DRARDLL -DSILENT -D_UNIX -Iunrar"
  for f in $F; do echo "unrar/$f.cpp $f"; done | xargs -P 5 -L 1 bash -c '"$0" '"$O"' -c "$1" -o "'"$(cygpath -m $T)/$abi"'/$2.o"' "$CC"
  "$CC" $O -shared -static-libstdc++ -Wl,--gc-sections -Wl,-z,max-page-size=16384 -s nativo/cbr.cpp $(cygpath -m $T)/$abi/*.o -o lib/$abi/libzum.so
done
rm -rf "$T"; ls -l lib/*/*
