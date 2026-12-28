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

// Read a 16 x 48 x 16 slice from a modern chunk. Only occupancy is retained.
extern "C" JNIEXPORT jbyteArray JNICALL Java_org_community_falcon_Region_slice(
    JNIEnv *env, jclass, jbyteArray input, jint codec, jint base) {
  using Tag = falcon::NbtTag;
  try {
    int n = env->GetArrayLength(input);
    if (n < 1 || n > 1044480 || base < -33000000 || base > 33000000)
      return nullptr;
    std::vector<unsigned char> bytes(n);
    env->GetByteArrayRegion(input, 0, n,
                            reinterpret_cast<jbyte *>(bytes.data()));
    if (env->ExceptionCheck())
      return nullptr;
    if (codec == 1 || codec == 2) {
      auto raw =
          falcon::decodeStream(bytes.data(), n, codec == 1 ? 31 : 15, 4u << 20);
      if (!raw)
        return nullptr;
      bytes = std::move(*raw);
    } else if (codec != 3)
      return nullptr;
    if (bytes.empty() || bytes.front() != 10)
      return nullptr;
    auto root = falcon::parseNbt(bytes);
    auto sections = root ? root->get("sections") : nullptr;
    if (!sections || sections->items.size() > 128)
      return nullptr;
    jbyte grid[48 * 256]{};
    bool found = false;
    for (const auto &section : sections->items) {
      auto sy = section.get("Y");
      if (!sy || !sy->isInteger() || sy->integer < -2000000 ||
          sy->integer > 2000000)
        continue;
      int start = int(sy->integer) * 16 - base;
      if (start >= 48 || start <= -16)
        continue;
      auto states = section.get("block_states");
      auto pal = states ? states->get("palette") : nullptr;
      if (!pal || pal->items.empty() || pal->items.size() > 4096)
        continue;
      std::vector<jbyte> filled;
      for (const auto &entry : pal->items) {
        auto name = entry.getString("Name");
        if (name.empty())
          return nullptr;
        filled.push_back(name != "minecraft:air" &&
                         name != "minecraft:void_air" &&
                         name != "minecraft:cave_air");
      }
      int bits = 4;
      while ((1u << bits) < filled.size())
        bits++;
      int per = 64 / bits;
      auto packed = states->get("data");
      if (filled.size() > 1 &&
          (!packed || packed->type != Tag::Type::LongArray ||
           packed->numbers.size() != size_t((4096 + per - 1) / per)))
        return nullptr;
      found = true;
      for (int i = 0; i < 4096; i++) {
        int offset = start * 256 + i;
        if (offset < 0 || offset >= 48 * 256)
          continue;
        size_t index =
            filled.size() == 1
                ? 0
                : (uint64_t(packed->numbers[i / per]) >> (bits * (i % per))) &
                      ((1u << bits) - 1);
        if (index >= filled.size())
          return nullptr;
        grid[offset] = filled[index];
      }
    }
    if (!found)
      return nullptr;
    auto result = env->NewByteArray(sizeof(grid));
    if (result)
      env->SetByteArrayRegion(result, 0, sizeof(grid), grid);
    return result;
  } catch (...) {
    return nullptr;
  }
}
