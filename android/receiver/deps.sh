#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
set -euo pipefail
export ANDROID_NDK_ROOT="$ANDROID_HOME/ndk/28.2.13676358"
export PATH="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
root="$PWD"
fetch_project() {
  curl -fsSL --retry 4 "https://codeload.github.com/$1/tar.gz/$2" -o "$3.tgz"
  mkdir -p "$3"
  tar xzf "$3.tgz" --strip-components=1 -C "$3"
}
mkdir -p vendor
cd vendor
fetch_project FDH2/UxPlay 026f9ba0a59d41002958e32f594c50d4be12c687 ux
fetch_project libimobiledevice/libplist cf5897a71ea412ea2aeb1e2f6b5ea74d4fabfd8c plist
fetch_project openssl/openssl 286ddeaac037533bbdce65b3c689e3f7ffebf0f6 ssl
fetch_project FFmpeg/FFmpeg 1c28c14f778a167936fe5e026e07b17223db39e5 ff
(cd plist && autoreconf -fi)
build_abi(){
  abi=$1; arch=$2; host=$3; target=$4; sslarch=$5
  dst="$root/vendor/$abi"
  mkdir -p "$dst" && cd "$dst"
  cc="${target}26-clang"
  mkdir sslbuild && cd sslbuild
  perl ../../ssl/Configure "android-$sslarch" -D__ANDROID_API__=26 no-shared no-tests no-ui-console no-apps no-engine no-module no-dso no-asm --prefix="$dst" --libdir=lib
  make -s -j3 build_libs
  mkdir -p ../lib ../include
  cp libcrypto.a ../lib/
  cp -r ../../ssl/include/openssl ../include/
  cp -r include/openssl/. ../include/openssl/
  cd "$dst" && mkdir plistbuild && cd plistbuild
  CC="$cc" CXX="${target}26-clang++" AR=llvm-ar RANLIB=llvm-ranlib CFLAGS="-O2 -fPIC" CXXFLAGS="-O2 -fPIC" ../../plist/configure --host="$host" --prefix="$dst" --without-cython --without-tools --without-tests --disable-shared --enable-static
  make -s -j3 -C src libplist-2.0.la
  cp src/.libs/libplist-2.0.a ../lib/
  cp -r ../../plist/include/plist ../include/
  cd "$dst" && mkdir ffbuild && cd ffbuild
  ../../ff/configure --enable-cross-compile --target-os=android --arch="$arch" --cc="$cc" --cxx="${target}26-clang++" --ar=llvm-ar --nm=llvm-nm --ranlib=llvm-ranlib --strip=llvm-strip --enable-pic --disable-asm --disable-everything --disable-autodetect --disable-debug --disable-doc --disable-programs --disable-avformat --disable-avdevice --disable-avfilter --disable-swresample --disable-swscale --disable-network --enable-decoder=alac --prefix="$dst"
  make -s -j3 install-libs install-headers
  cd "$dst"
  rm -rf sslbuild ffbuild plistbuild
}
build_abi arm64-v8a aarch64 aarch64-linux-android aarch64-linux-android arm64 >arm64.log 2>&1 & a=$!
build_abi armeabi-v7a arm arm-linux-androideabi armv7a-linux-androideabi arm >arm.log 2>&1 & b=$!
build_abi x86_64 x86_64 x86_64-linux-android x86_64-linux-android x86_64 >intel.log 2>&1 & c=$!
bad=0
wait $a || { tail -38 arm64.log;bad=1; }
wait $b || { tail -16 arm.log;bad=1; }
wait $c || { tail -16 intel.log;bad=1; }
exit $bad
