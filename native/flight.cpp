#include "falcon/platform/memory.hpp"
#include "falcon/util/options_file.hpp"
#include <algorithm>
#include <cmath>
#include <jni.h>

extern "C" bool falcon_flight(const char *path, float *values,
                              bool save) noexcept {
  try {
    const char *keys[] = {"x", "z", "altitude", "yaw", "pitch"};
    auto f = save ? falcon::OptionsFile{} : falcon::OptionsFile::load(path);
    float point[5];
    for (int i = 0; i < 5; i++) {
      point[i] = save ? values[i] : f.getDouble(keys[i], NAN);
      if (!std::isfinite(point[i]) || std::abs(point[i]) > 1e7f)
        return false;
    }
    if (point[2] < 6.5f || point[2] > 16 || point[4] < -1.42f || point[4] > .8f)
      return false;
    if (save) {
      for (int i = 0; i < 5; i++)
        f.set(keys[i], double(point[i]));
      return f.save(path);
    }
    std::copy_n(point, 5, values);
    return true;
  } catch (...) {
    return false;
  }
}

extern "C" JNIEXPORT jboolean JNICALL Java_org_community_falcon_Main_flight(
    JNIEnv *env, jclass, jstring path, jfloatArray state, jboolean save) {
  if (!state || !path || env->GetArrayLength(state) != 5)
    return false;
  float point[5];
  if (save)
    env->GetFloatArrayRegion(state, 0, 5, point);
  if (env->ExceptionCheck())
    return false;
  auto file = env->GetStringUTFChars(path, nullptr);
  if (!file)
    return false;
  bool ok = falcon_flight(file, point, save);
  env->ReleaseStringUTFChars(path, file);
  if (ok && !save)
    env->SetFloatArrayRegion(state, 0, 5, point);
  return ok;
}
extern "C" JNIEXPORT jlong JNICALL
Java_org_community_falcon_Main_residentBytes(JNIEnv *, jclass) {
  try {
    return falcon::processWorkingSetBytes();
  } catch (...) {
    return 0;
  }
}
