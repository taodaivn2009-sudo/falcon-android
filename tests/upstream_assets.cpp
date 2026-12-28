#include "falcon/assets/nbt.hpp"
#include "falcon/assets/zip_archive.hpp"
#include <cstdio>
using namespace falcon;
int main(int argc, char **argv) {
  if (argc != 2)
    return 1;
  auto zip = ZipArchive::open(argv[1]);
  if (!zip)
    return 2;
  auto text = zip->readText("falcon.json");
  if (!text || text->find("Đảo tuyết") == std::string::npos)
    return 3;
  puts("PASS upstream ZipArchive with Falcon-Snow-Island.zip");
  auto root = NbtTag::compound();
  root.put("name", NbtTag::ofString("Đảo tuyết 🏔"));
  root.put("value", NbtTag::ofInteger(NbtTag::Type::Int, 123456));
  auto raw = serializeNbt(root);
  for (const auto &bytes : {raw, gzipStored(raw)}) {
    auto r = parseNbt(bytes);
    if (!r || r->getString("name") != "Đảo tuyết 🏔" ||
        r->getInt("value") != 123456)
      return 4;
  }
  puts("PASS upstream NBT raw and gzip: generated UTF-8 string and integer");
}
