#include "falcon/platform/memory.hpp"
#include "falcon/platform/tls_http.hpp"
#include "sw_state.hpp"
#include <cassert>
#include <cstdio>
#include <cstring>
#include <media/NdkImageReader.h>
#include <openssl/ssl.h>
#include <unistd.h>
int main() {
  falcon::HttpsUrl url;
  assert(falcon::parseHttpsUrl("https://example.org/test", url));
  SSL_CTX *ctx = SSL_CTX_new(TLS_client_method());
  assert(ctx);
  SSL_CTX_free(ctx);
  printf("Offline TLS context OK, RSS %zu bytes\n",
         falcon::processWorkingSetBytes());
  AImageReader *reader = nullptr;
  assert(!AImageReader_newWithUsage(64, 32, AIMAGE_FORMAT_RGBA_8888, 3, 4,
                                    &reader));
  ANativeWindow *window = nullptr;
  assert(!AImageReader_getWindow(reader, &window));
  std::string reason;
  using namespace falcon::software;
  assert(openPresenter(window, reason));
  const uint32_t pixels[] = {0xff0000ff, 0xff00ff00, 0xffff0000, 0xffffffff};
  presentImage(pixels, 2, 2, 64, 32);
  AImage *image = nullptr;
  for (int i = 0; i < 100 && !image; i++) {
    AImageReader_acquireNextImage(reader, &image);
    if (!image)
      usleep(5000);
  }
  assert(image);
  uint8_t *data;
  int len, stride;
  assert(!AImage_getPlaneData(image, 0, &data, &len));
  assert(!AImage_getPlaneRowStride(image, 0, &stride));
  assert(stride >= 256 && len >= 31 * stride + 256);
  for (int y = 0; y < 32; y++)
    for (int x = 0; x < 64; x++)
      assert(!memcmp(data + y * stride + 4 * x, &pixels[(y < 16) * 2 + x / 32],
                     4));
  AImage_delete(image);
  closePresenter();
  AImageReader_delete(reader);
  puts("Android CPU presenter: 2048 pixels OK");
}
