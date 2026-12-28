#include "scene.hpp"
#include <algorithm>
#include <android/native_window_jni.h>
#include <cmath>
#include <stdexcept>
#include <vector>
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

extern "C" JNIEXPORT void JNICALL Java_org_community_falcon_Main_reliefFrame(
    JNIEnv *env, jclass, jintArray grid, jfloat t, jfloat night, jfloat yaw,
    jfloat pitch, jfloat dt, jfloat side, jfloat ahead, jint keys,
    jfloatArray pose) {
  try {
    if (grid) {
      if (env->GetArrayLength(grid) != 512 * 512)
        throw std::runtime_error("Grid size");
      std::vector<jint> values(512 * 512);
      env->GetIntArrayRegion(grid, 0, values.size(), values.data());
      if (env->ExceptionCheck())
        return;
      sky::loadTerrain(values.data());
    }
    float p[3];
    env->GetFloatArrayRegion(pose, 0, 3, p);
    if (env->ExceptionCheck())
      return;
    const float step = dt * ((keys & 8) ? 125.f : 48.f) /
                       std::max(1.f, std::hypot(side, ahead));
    const float c = std::cos(yaw), s = std::sin(yaw);
    p[0] = std::clamp(p[0] + step * (side * c + ahead * s), -80.f, 591.f);
    p[2] = std::clamp(p[2] + step * (ahead * c - side * s), -80.f, 591.f);
    p[1] = std::clamp(p[1] + dt * 55.f * ((keys >> 1 & 1) - (keys >> 2 & 1)),
                      83.f, 420.f);
    env->SetFloatArrayRegion(pose, 0, 3, p);
    sky::render(t, yaw, night, p[0], p[2], pitch, 2, p[1]);
  } catch (const std::exception &e) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
  }
}

#include "walk.hpp"
extern "C" JNIEXPORT void JNICALL Java_org_community_falcon_Main_walkFrame(
    JNIEnv *env, jclass, jbyteArray map, jfloat time, jfloat night, jfloat yaw,
    jfloat pitch, jfloat dt, jfloat side, jfloat forward, jint keys,
    jboolean reset) {
  static walk::Field world;
  static walk::Player player;
  static bool lamp = false, held = false;
  try {
    if (map) {
      auto n = env->GetArrayLength(map);
      if (n == 0)
        world.demo();
      else {
        if (n != walk::total)
          throw std::runtime_error("Invalid volume");
        env->GetByteArrayRegion(map, 0, n,
                                reinterpret_cast<jbyte *>(world.cells.data()));
        if (env->ExceptionCheck())
          return;
      }
      sky::loadVoxels(world.cells.data());
      reset = true;
    }
    if (reset) {
      player = world.spawn();
      lamp = false;
      held = false;
    }
    if ((keys & 4) && !held)
      lamp = !lamp;
    held = (keys & 4) != 0;
    world.step(player, dt, yaw, side, forward, keys & ~4);
    sky::render(time, yaw, night, player.x, player.z, pitch, 3, player.y + 1.6f,
                nullptr, lamp ? 1 : 0);
  } catch (const std::exception &e) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
  }
}
