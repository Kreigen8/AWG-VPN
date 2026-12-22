#!/usr/bin/env bash
# Build the JNI bridge with upstream's checksum-pinned Go + CLOCK_BOOTTIME patch.
set -euo pipefail
cd "$(dirname "$0")/.."
ndk=${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to an Android NDK for Linux x86_64}
tools="$ndk/toolchains/llvm/prebuilt/linux-x86_64"
work=$(mktemp -d)
out="$PWD/build/engine"
export GOFLAGS=-mod=readonly
for pair in arm64-v8a:arm64:aarch64 armeabi-v7a:arm:armv7a x86:x86:i686 x86_64:x86_64:x86_64; do
    IFS=: read -r abi arch cpu <<< "$pair"
    target="$cpu-linux-android"
    if [[ $arch == arm ]]; then target+=eabi; fi
    dest="$out/$abi"
    mkdir -p "$dest" "$work/$abi"
    make -C vendor/tunnel/tools/libwg-go \
        GRADLE_USER_HOME="$work" BUILDDIR="$work/toolchain" DESTDIR="$work/$abi" \
        ANDROID_ARCH_NAME="$arch" ANDROID_PACKAGE_NAME=ru.routevpn.app \
        CC="$tools/bin/clang" SYSROOT="$tools/sysroot" \
        TARGET="${target}29" \
        CFLAGS="-O2 -fPIC" LDFLAGS="-Wl,-z,max-page-size=16384 -Wl,--build-id=none"
    so="$work/$abi/libwg-go.so"
    "$work/toolchain/go-1.25.0/bin/go" version -m "$so" | grep -F 'v3.1.20261221'
    "$tools/bin/llvm-strip" --strip-unneeded -o "$dest/libwg-go.so" "$so"
    "$tools/bin/llvm-readelf" -lW "$dest/libwg-go.so" | awk '$1=="LOAD" {n++; if ($NF!="0x4000" && $NF!="0x10000") exit 1} END {if(!n) exit 1}'
    "$tools/bin/llvm-nm" -D "$dest/libwg-go.so" | grep 'Java_org_amnezia_awg_GoBackend_'
    sha256sum "$dest/libwg-go.so"
done
