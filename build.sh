#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME}"
: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME}"
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
cc="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android28-clang++"
mkdir -p build/lib/arm64-v8a build/classes build/assets
javac --release 8 -d build/unit src/org/community/falcon/Java264.java src/org/community/falcon/Course.java src/org/community/falcon/JarInfo.java tests/CourseTest.java tests/JarInfoTest.java
java -ea -cp build/unit org.community.falcon.CourseTest
java -ea -cp build/unit org.community.falcon.JarInfoTest
cp LICENSE NOTICE build/assets/
cp packs/*.json build/assets/
javac --release 8 -d build/unit src/org/community/falcon/Region.java tests/RegionTest.java tests/DemoAsset.java
java -cp build/unit org.community.falcon.DemoAsset build/assets/demo.mca.gz
glslangValidator -V shaders/sky.vert --vn vertex -o build/vertex.h
glslangValidator -V shaders/sky.frag --vn fragment -o build/fragment.h
glslangValidator -V shaders/relief.vert --vn reliefVertex -o build/relief_vertex.h
glslangValidator -V shaders/relief.frag --vn reliefFragment -o build/relief_fragment.h
"$cc" -std=c++20 -O2 -fPIC -shared -static-libstdc++ -Ibuild -Inative/upstream \
    -DVK_USE_PLATFORM_ANDROID_KHR -DVK_NO_PROTOTYPES \
    native/*.cpp native/falcon/*.cpp native/upstream/*.cpp -landroid -lvulkan -lz \
    -Wl,-z,max-page-size=16384,-soname,libfalcon.so,--no-undefined -s \
    -o build/lib/arm64-v8a/libfalcon.so
"$cc" -std=c++20 tests/smoke.cpp -Lbuild/lib/arm64-v8a -lfalcon -lmediandk -static-libstdc++ -o build/smoke
"$cc" -std=c++20 tests/bench.cpp -Lbuild/lib/arm64-v8a -lfalcon -lmediandk -static-libstdc++ -o build/bench
"$cc" -std=c++20 -DVK_NO_PROTOTYPES tests/orientation.cpp -Lbuild/lib/arm64-v8a -lfalcon -lmediandk -static-libstdc++ -o build/orientation
aapt2 compile --dir res -o build/res.zip
aapt2 link -I "$sdk" --manifest AndroidManifest.xml -A build/assets -o build/base.apk build/res.zip
javac --release 8 -encoding UTF-8 -classpath "$sdk" -d build/classes src/org/community/falcon/*.java
d8 --min-api 28 --lib "$sdk" --output build build/classes/org/community/falcon/*.class
(cd build && zip -q base.apk classes.dex lib/arm64-v8a/libfalcon.so)
zipalign -f 4 build/base.apk build/falcon-unsigned.apk
