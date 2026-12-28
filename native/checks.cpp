#include "falcon/assets/nbt.hpp"
#include "falcon/assets/resource_location.hpp"
#include "falcon/assets/zip_archive.hpp"
#include "falcon/util/math.hpp"
#include "falcon/util/options_file.hpp"
#include "falcon/util/text_util.hpp"
#include "fragment.h"
#include "upstream/spirv_reflect.hpp"
#include "vertex.h"
#include <iterator>
#include <jni.h>

// Isolated from the Vulkan singleton. Bits correspond to the rows in Main.
extern "C" int falcon_component_checks() noexcept {
  using namespace falcon;
  int result = 0;
  try {
    float x = 0, y = 0;
    Pose2D{}.translate(4, 7).scale(2).apply(3, 4, x, y);
    if (x == 10 && y == 15 && wrapDegrees(181) == -179 &&
        wrapDegrees(-181) == 179)
      result |= 1;
  } catch (...) {
  }
  try {
    const std::string title = "Đảo tuyết 🏔";
    auto points = decodeUtf8(title);
    if (!points.empty() && points.back() == 0x1f3d4 &&
        encodeUtf8(std::u32string(points.begin(), points.end())) == title &&
        utf8FromPath(pathFromUtf8(title)) == title)
      result |= 2;
  } catch (...) {
  }
  try {
    auto opts = OptionsFile::parse(
        "cap:60\r\nsmooth:true\npack:demo:ice\ninvalid:2px\n");
    opts.set("cap", 30);
    auto saved = OptionsFile::parse(opts.toString());
    if (saved.getInt("cap", 0) == 30 && saved.getBool("smooth", false) &&
        saved.getString("pack") == "demo:ice" &&
        saved.getInt("invalid", 7) == 7)
      result |= 4;
  } catch (...) {
  }
  try {
    auto id = ResourceLocation::parse("demo:aurora");
    if (id.ns == "demo" &&
        id.decorated("packs/", ".json").toString() == "demo:packs/aurora.json")
      result |= 8;
  } catch (...) {
  }
  try {
    vulkan::SpirvInfo v, f;
    std::string error;
    if (vulkan::reflectSpirv(vertex, std::size(vertex), v, error) &&
        vulkan::reflectSpirv(fragment, std::size(fragment), f, error) &&
        v.inputs.empty() && f.samplers.empty() &&
        !vulkan::reflectSpirv(vertex, 2, v, error))
      result |= 16;
  } catch (...) {
  }
  try {
    auto root = NbtTag::compound();
    root.put("id", NbtTag::ofString("Đảo"));
    auto raw = serializeNbt(root);
    auto gzip = gzipStored(raw);
    auto parsed = parseNbt(gzip);
    gzip[gzip.size() - 8] ^= 1;
    if (parsed && parsed->getString("id") == "Đảo" && !parseNbt(gzip))
      result |= 32;
  } catch (...) {
  }
  try {
    // Single deflated version.json fixture.
    auto zip = ZipArchive::fromBytes(
        {80,  75,  3,   4,   20,  0,   0,   0,   8,   0,   0,   0,   33,  92,
         67,  92,  136, 116, 15,  0,   0,   0,   13,  0,   0,   0,   12,  0,
         0,   0,   118, 101, 114, 115, 105, 111, 110, 46,  106, 115, 111, 110,
         171, 86,  202, 76,  81,  178, 82,  74,  73,  205, 205, 87,  170, 5,
         0,   80,  75,  1,   2,   20,  3,   20,  0,   0,   0,   8,   0,   0,
         0,   33,  92,  67,  92,  136, 116, 15,  0,   0,   0,   13,  0,   0,
         0,   12,  0,   0,   0,   0,   0,   0,   0,   0,   0,   0,   0,   128,
         1,   0,   0,   0,   0,   118, 101, 114, 115, 105, 111, 110, 46,  106,
         115, 111, 110, 80,  75,  5,   6,   0,   0,   0,   0,   1,   0,   1,
         0,   58,  0,   0,   0,   57,  0,   0,   0,   0,   0});
    if (zip && zip->readText("version.json") == R"({"id":"demo"})")
      result |= 64;
  } catch (...) {
  }
  return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_org_community_falcon_Main_checkComponents(JNIEnv *, jclass) {
  return falcon_component_checks();
}
