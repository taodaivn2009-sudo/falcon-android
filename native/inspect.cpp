#include "falcon/assets/nbt.hpp"
#include "falcon/assets/resource_source.hpp"
#include <algorithm>
#include <jni.h>

namespace {
using Tag = falcon::NbtTag;
jbyteArray text(JNIEnv *env, const std::string &str) {
  auto out = env->NewByteArray(str.size());
  if (out)
    env->SetByteArrayRegion(out, 0, str.size(),
                            reinterpret_cast<const jbyte *>(str.data()));
  return out;
}
std::string label(const Tag *tag) {
  if (!tag)
    return "—";
  if (tag->isInteger())
    return std::to_string(tag->integer);
  if (tag->type != Tag::Type::String || tag->text.empty() ||
      tag->text.size() > 512)
    return "—";
  auto s = tag->text;
  for (auto &c : s)
    if (static_cast<unsigned char>(c) < 32)
      c = ' ';
  return s;
}
} // namespace
extern "C" JNIEXPORT jbyteArray JNICALL
Java_org_community_falcon_Main_worldInfo(JNIEnv *env, jclass,
                                         jbyteArray input) {
  if (!input)
    return nullptr;
  try {
    auto n = env->GetArrayLength(input);
    if (n < 4 || n > (8 << 20))
      return nullptr;
    std::vector<unsigned char> bytes(n);
    env->GetByteArrayRegion(input, 0, n,
                            reinterpret_cast<jbyte *>(bytes.data()));
    if (env->ExceptionCheck())
      return nullptr;
    auto root = falcon::parseNbt(bytes);
    if (!root)
      return nullptr;
    auto d = root->get("Data");
    if (!d || d->type != Tag::Type::Compound ||
        (!d->contains("LevelName") && !d->contains("DataVersion")))
      return nullptr;
    auto v = d->get("Version");
    auto gen = d->get("WorldGenSettings");
    auto seed = gen ? gen->get("seed") : nullptr;
    if (!seed)
      seed = d->get("RandomSeed");
    auto mode = d->get("GameType");
    const char *modes[] = {"Sinh tồn", "Sáng tạo", "Phiêu lưu", "Khán giả"};
    std::string game =
        mode && mode->isInteger() && mode->integer >= 0 && mode->integer < 4
            ? modes[mode->integer]
            : label(mode);
    return text(env, "Thế giới · " + label(d->get("LevelName")) +
                         "\nPhiên bản · " +
                         label(v ? v->get("Name") : nullptr) +
                         "\nDataVersion · " + label(d->get("DataVersion")) +
                         "\nChế độ · " + game + "\nSeed · " + label(seed));
  } catch (...) {
    return nullptr;
  }
}

extern "C" JNIEXPORT jint JNICALL Java_org_community_falcon_Main_probeResources(
    JNIEnv *env, jclass, jstring path) {
  if (!path)
    return -1;
  auto chars = env->GetStringUTFChars(path, nullptr);
  if (!chars)
    return -1;
  int result = -1;
  try {
    auto pack = falcon::makeDirectoryPack(chars);
    const char *paths[] = {"lang/en_us.json", "lang/vi_vn.json", "sounds.json"};
    result = 0;
    for (int i = 0; i < 3; i++) {
      falcon::ResourceLocation id("minecraft", paths[i]);
      if (!pack->contains(id))
        continue;
      auto file = std::filesystem::path(chars) / "assets" / id.ns / id.path;
      if (std::filesystem::file_size(file) > (8u << 20))
        continue;
      auto bytes = pack->read(id);
      if (bytes && !bytes->empty())
        result |= 1 << i;
    }
  } catch (...) {
    result = -1;
  }
  env->ReleaseStringUTFChars(path, chars);
  return result;
}
