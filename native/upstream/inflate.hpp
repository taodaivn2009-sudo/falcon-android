#pragma once
#include <array>
#include <optional>
#include <vector>
#include <zlib.h>
namespace falcon {
// Android zlib, bounded output for local archive metadata.
inline std::optional<std::vector<unsigned char>>
decodeStream(const unsigned char *bytes, size_t size, int bits, size_t limit) {
  if (size > 0xffffffffu)
    return std::nullopt;
  z_stream stream{};
  stream.next_in = const_cast<Bytef *>(bytes);
  stream.avail_in = static_cast<uInt>(size);
  if (inflateInit2(&stream, bits) != Z_OK)
    return std::nullopt;
  struct Guard {
    z_stream *s;
    ~Guard() { inflateEnd(s); }
  } guard{&stream};
  std::array<unsigned char, 16384> chunk;
  std::vector<unsigned char> out;
  for (;;) {
    stream.next_out = chunk.data();
    stream.avail_out = chunk.size();
    int rc = inflate(&stream, Z_NO_FLUSH);
    if (rc != Z_OK && rc != Z_STREAM_END)
      return std::nullopt;
    size_t n = chunk.size() - stream.avail_out;
    if (n > limit - out.size())
      return std::nullopt;
    out.insert(out.end(), chunk.begin(), chunk.begin() + n);
    if (rc == Z_STREAM_END)
      return out;
    if (!n && !stream.avail_in)
      return std::nullopt;
  }
}
} // namespace falcon
