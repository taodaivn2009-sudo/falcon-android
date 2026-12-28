#!/usr/bin/env bash
# Build selected upstream translation units independently. No game linking or launch.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
ndk="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/bin"
dest="$PWD/build/arm64-check"
mkdir -p "$dest"/{inc/GLFW,inc/nlohmann,obj,logs,out}
cd "$dest"
"$here/openssl-android.sh" >openssl-build.log 2>&1 & tls=$!
revision=7df41e7cf7db014c9df53ad88a99277b74470c1e
curl -fsSL --retry 3 "https://codeload.github.com/itarqos5/Falcon/tar.gz/$revision" -o upstream.tgz
echo 'dd942e1fd76c7cd23cbd4b283d91d31fabd9ca006e57969f5bdc69f9f2acf006  upstream.tgz' | sha256sum -c -
tar xzf upstream.tgz
(
 cd inc
 base=https://raw.githubusercontent.com
 curl -fsSL --retry 3 "$base/glfw/glfw/3.4/include/GLFW/glfw3.h" -o GLFW/glfw3.h
 curl -fsSL --retry 3 "$base/nlohmann/json/v3.11.3/single_include/nlohmann/json.hpp" -o nlohmann/json.hpp
 curl -fsSL --retry 3 "$base/nlohmann/json/v3.11.3/single_include/nlohmann/json_fwd.hpp" -o nlohmann/json_fwd.hpp
 for h in stb_image.h stb_image_write.h stb_vorbis.c; do
   curl -fsSL --retry 3 "$base/nothings/stb/9600522de53973336fa033a289858a4354cbb04c/$h" -o "$h"
 done
 curl -fsSL --retry 3 "$base/mackron/miniaudio/0.11.22/miniaudio.h" -o miniaudio.h
 sha256sum -c "$here/headers.sha256"
 mkdir -p falcon
 sed 's/@PROJECT_VERSION_MAJOR@/1/g;s/@PROJECT_VERSION_MINOR@/5/g;s/@PROJECT_VERSION_PATCH@/0/g;s/@PROJECT_VERSION@/1.5.0/g' ../Falcon-*/include/falcon/version.hpp.in > falcon/version.hpp
)
cd "Falcon-$revision"
export cxx="$ndk/aarch64-linux-android28-clang++" cc="$ndk/aarch64-linux-android28-clang"
"$cxx" --version
# Pinned upstream source list: base with Vulkan and Linux HTTP, UI and selected core directories.
sed -n '274,346p;359,372p;442,451p' CMakeLists.txt | awk '/^ +src\//{print $1}' > ../list
printf '%s\n' src/platform/{tls_http,http1}.cpp src/{audio,packs,render}/*.cpp src/audio/vorbis_impl.c src/client*.cpp src/resource_reloader.cpp >> ../list
sort -u ../list -o ../list
compile_unit(){
  local src="$1" name="${1//\//_}"
  local -a cmd=("$cxx" -std=c++20)
  if [[ $src == *.c ]]; then cmd=("$cc" -std=c11); fi
  if "${cmd[@]}" -fPIC -Iinclude -I../inc -DGLFW_INCLUDE_NONE -DFALCON_HAS_VULKAN=1 -DVK_NO_PROTOTYPES -c "$src" -o "../obj/$name.o" >"../logs/$name" 2>&1; then
    printf 'PASS %s\n' "$src"
  else
    printf 'FAIL %s %s\n' "$src" "$(grep -m1 'error:' "../logs/$name" || head -1 "../logs/$name")"
  fi
}
export -f compile_unit
xargs -n1 -P4 bash -c 'compile_unit "$1"' _ < ../list | sort -k2 | tee ../out/units.txt
tar czf ../out/diagnostics.tar.gz -C .. logs
# Independent checks, outside the unmodified unit count.
flags=(-std=c++20 -Iinclude -I../inc -ffunction-sections -fdata-sections -Wl,--gc-sections -static-libstdc++ -Wl,-z,max-page-size=16384)
"$cxx" "${flags[@]}" tests/test_vulkan_shaders.cpp src/vulkan/{spirv_data,spirv_reflect,shader_registry}.cpp -o ../out/shaders
patch -p1 < "$here/memory.patch"
patch -p1 < "$here/android-api28.patch"
wait "$tls" || { tail -50 ../openssl-build.log; exit 1; }
cp ../openssl/LICENSE.txt ../out/OpenSSL-LICENSE.txt
for src in src/platform/{memory,tls_http}.cpp src/util/log.cpp src/software/sw_present.cpp; do
  "$cxx" -std=c++20 -fPIC -Iinclude -I../inc -I"$here" -Isrc/software -I../openssl/include -DGLFW_INCLUDE_NONE -DFALCON_HAS_VULKAN=1 -DVK_NO_PROTOTYPES -c "$src" -o "../obj/${src//\//_}.o"
  echo "PASS $src" >> ../out/ported.txt
done
test "$(wc -l < ../list)" = 127
test "$(grep -c '^PASS ' ../out/units.txt)" = 123
"$cxx" "${flags[@]}" tests/test_log.cpp src/util/log.cpp src/platform/{dirs,memory,system_info}.cpp -o ../out/log-test
"$cxx" -std=c++20 -Iinclude -Isrc/software -I../inc -I../openssl/include -static-libstdc++ -Wl,-z,max-page-size=16384,--no-undefined "$here/../tests/platform_link.cpp" \
  ../obj/src_platform_{memory,system_info,dirs,http1,tls_http,mapped_file}.cpp.o \
  ../obj/src_util_{log,math,text_util,options_file}.cpp.o ../obj/src_software_sw_present.cpp.o \
  ../openssl/libssl.a ../openssl/libcrypto.a -landroid -lmediandk -ldl -o ../out/platform-link
