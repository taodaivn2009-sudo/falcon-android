#include "falcon/assets/zip_archive.hpp"
#include <jni.h>
extern "C" JNIEXPORT jbyteArray JNICALL
Java_org_community_falcon_Main_nativeMetadata(JNIEnv *env, jclass,
                                              jstring path) {
  if (!path)
    return nullptr;
  auto chars = env->GetStringUTFChars(path, nullptr);
  if (!chars)
    return nullptr;
  std::string file;
  try {
    file = chars;
  } catch (...) {
    env->ReleaseStringUTFChars(path, chars);
    return nullptr;
  }
  env->ReleaseStringUTFChars(path, chars);
  try {
    auto zip = falcon::ZipArchive::open(file);
    if (!zip)
      return nullptr;
    auto bytes = zip->read("version.json");
    if (!bytes || bytes->empty() || bytes->size() > 65536)
      return nullptr;
    auto out = env->NewByteArray(bytes->size());
    if (out)
      env->SetByteArrayRegion(out, 0, bytes->size(),
                              reinterpret_cast<const jbyte *>(bytes->data()));
    return out;
  } catch (...) {
    return nullptr;
  }
}
