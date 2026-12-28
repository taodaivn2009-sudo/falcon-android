#include "falcon/assets/nbt.hpp"
#include "upstream/inflate.hpp"
#include <jni.h>

// A single inline region record. Return the chunk coordinates and 256
// surface Y values, omitting columns with no non-air block.
extern "C" JNIEXPORT jintArray JNICALL Java_org_community_falcon_Region_chunk(
    JNIEnv *env, jclass, jbyteArray input, jint codec) {
  if (!input)
    return nullptr;
  try {
    auto n = env->GetArrayLength(input);
    if (n < 1 || n > 1044480)
      return nullptr;
    std::vector<unsigned char> bytes(n);
    env->GetByteArrayRegion(input, 0, n,
                            reinterpret_cast<jbyte *>(bytes.data()));
    if (env->ExceptionCheck())
      return nullptr;
    if (codec == 1 || codec == 2) {
      auto raw = falcon::decodeStream(bytes.data(), bytes.size(),
                                      codec == 1 ? MAX_WBITS + 16 : MAX_WBITS,
                                      4u << 20);
      if (!raw)
        return nullptr;
      bytes = std::move(*raw);
    } else if (codec != 3)
      return nullptr;
    if (bytes.empty() || bytes[0] != 10)
      return nullptr;
    auto root = falcon::parseNbt(bytes);
    if (!root)
      return nullptr;
    for (auto key : {"xPos", "yPos", "zPos"}) {
      auto t = root->get(key);
      if (!t || !t->isInteger() || t->integer < -2000000 ||
          t->integer > 2000000)
        return nullptr;
    }
    auto maps = root->get("Heightmaps");
    auto h = maps ? maps->get("WORLD_SURFACE") : nullptr;
    if (!h || h->type != falcon::NbtTag::Type::LongArray ||
        h->numbers.size() != 37)
      return nullptr;
    jint heights[258];
    heights[0] = root->getInt("xPos");
    heights[1] = root->getInt("zPos");
    int floor = root->getInt("yPos") * 16;
    for (int i = 0; i < 256; i++) {
      auto word = static_cast<uint64_t>(h->numbers[i / 7]);
      int relative = (word >> (9 * (i % 7))) & 511;
      heights[i + 2] = relative ? floor + relative - 1 : INT32_MIN;
    }
    auto result = env->NewIntArray(258);
    if (result)
      env->SetIntArrayRegion(result, 0, 258, heights);
    return result;
  } catch (...) {
    return nullptr;
  }
}
