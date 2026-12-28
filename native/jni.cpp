#include "scene.hpp"
#include <android/native_window_jni.h>
namespace {
ANativeWindow *window = nullptr;
}
extern "C" JNIEXPORT void JNICALL Java_org_community_falcon_Main_stop(JNIEnv *,
                                                                      jclass) {
  sky::close();
  if (window)
    ANativeWindow_release(window);
  window = nullptr;
}
extern "C" JNIEXPORT jstring JNICALL
Java_org_community_falcon_Main_start(JNIEnv *env, jclass, jobject surface) {
  try {
    window = ANativeWindow_fromSurface(env, surface);
    auto info = sky::open(window);
    return env->NewStringUTF(info.c_str());
  } catch (const std::exception &e) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
    return nullptr;
  }
}
extern "C" JNIEXPORT void JNICALL Java_org_community_falcon_Main_frame(
    JNIEnv *env, jclass, jfloat time, jfloat pan, jfloat night, jfloat x,
    jfloat z, jfloat pitch, jboolean world, jfloat altitude, jintArray pack,
    jfloat gx, jfloat gy, jfloat gz) {
  try {
    jint words[16];
    if (pack) {
      if (env->GetArrayLength(pack) != 16) {
        env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"),
                      "Invalid palette");
        return;
      }
      env->GetIntArrayRegion(pack, 0, 16, words);
      if (env->ExceptionCheck())
        return;
    }
    sky::render(time, pan, night, x, z, pitch, world, altitude,
                pack ? words : nullptr, gx, gy, gz);
  } catch (const std::exception &e) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
  }
}
