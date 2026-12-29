#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
set -euo pipefail
export PATH="$ANDROID_HOME/ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
U="$PWD/vendor/ux/lib"
out="$PWD/../app/src/main/jniLibs"
for pair in arm64-v8a:aarch64-linux-android armeabi-v7a:armv7a-linux-androideabi x86_64:x86_64-linux-android; do
 abi=${pair%:*}; cc=${pair#*:}26-clang
 if [ "$abi" != "$1" ];then continue;fi
 dir="$PWD/vendor/$abi"
 mkdir -p "$out/$abi"
 "$cc" -std=gnu11 -fPIC -ffunction-sections -fdata-sections -fvisibility=hidden -O2 -DNDEBUG -D_GNU_SOURCE -DNOHOLD -DPLIST_210 -DPLIST_230 -DOPENSSL_API_COMPAT=0x10101000L -DSTANDALONE -DTARGET_POSIX -D_LINUX -D_REENTRANT -D_FILE_OFFSET_BITS=64 \
  -I"$U" -I"$U/llhttp" -I"$U/playfair" -I"$U/fairplay_v2" -I"$dir/include" \
  "$U"/*.c "$U"/llhttp/*.c "$U"/playfair/*.c "$U"/fairplay_v2/*.c receiver.c \
  -shared -Wl,-z,max-page-size=16384,--gc-sections,--no-undefined,--exclude-libs,ALL -L"$dir/lib" -lavcodec -lavutil -lplist-2.0 -lcrypto -ldl -lz -lm -latomic -llog -o "$out/$abi/libhapair.so"
 llvm-strip --strip-unneeded "$out/$abi/libhapair.so"
 llvm-readelf -d "$out/$abi/libhapair.so" | grep NEEDED
done
