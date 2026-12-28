#!/usr/bin/env bash
# A static dependency of the offline integration test only.
set -euo pipefail
export ANDROID_NDK_ROOT="${ANDROID_NDK_HOME:?}"
export PATH="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
version=3.5.10
curl --retry 3 -fsSL "https://github.com/openssl/openssl/releases/download/openssl-$version/openssl-$version.tar.gz" -o openssl.tar.gz
echo '809c73022dfbda5dc7c6c6908cb838d59cbbace61c02f4e6b5cbf0b3c456ca03  openssl.tar.gz' | sha256sum -c -
mkdir -p openssl
tar xzf openssl.tar.gz --strip-components=1 -C openssl
cd openssl
./Configure android-arm64 -D__ANDROID_API__=28 no-shared no-tests no-module
make -s -j4 build_libs
