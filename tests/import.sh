#!/usr/bin/env bash
set -eu
mkdir -p build/install85
jar=build/import-json.jar
if [ ! -f "$jar" ]; then
  curl --retry 3 -fsSL https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o "$jar"
fi
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $jar" | sha256sum -c -
jdk="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
"${CXX:-c++}" -std=c++20 -fPIC -shared -Inative/upstream -I"$jdk/include" -I"$jdk/include/linux" \
 native/metadata.cpp native/inspect.cpp native/terrain.cpp native/upstream/{zip_archive,mapped_file,resource_source,nbt}.cpp -lz -o build/metadata.so
javac --release 8 -cp "$jar" -d build/install85 src/org/community/falcon/{LocalInstall,JarInfo,Region,Java264}.java tests/JadeTest.java tests/ProfileTest.java tests/InstallTest.java tests/RegionTest.java tests/WorldSampleTest.java tests/jni/Main.java
java -ea -cp "build/install85:$jar" org.community.falcon.InstallTest native
java -ea -cp "build/install85:$jar" org.community.falcon.WorldSampleTest
java -ea -cp "build/install85:$jar" org.community.falcon.RegionTest
java -ea -cp "build/install85:$jar" org.community.falcon.ProfileTest
"${CXX:-c++}" -std=c++20 tests/walk.cpp -o build/walktest
build/walktest
python3 scripts/sample_valley.py
java -ea -cp "build/install85:$jar" org.community.falcon.JadeTest
