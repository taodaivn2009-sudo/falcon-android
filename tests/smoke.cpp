#include "../native/scene.hpp"
#include <cstdio>
#include <media/NdkImageReader.h>
#include <unistd.h>
#define CHECK(call)                                                            \
  do {                                                                         \
    int r = (call);                                                            \
    if (r) {                                                                   \
      fprintf(stderr, "%s: %d\n", #call, r);                                   \
      return 1;                                                                \
    }                                                                          \
  } while (0)
extern "C" int falcon_component_checks();
int main(int argc, char **argv) {
  std::int32_t pack[16]{};
  if (argc > 1) {
    FILE *input = fopen(argv[1], "rb");
    if (!input || fread(pack, sizeof(pack), 1, input) != 1)
      return 6;
    fclose(input);
  }
  setbuf(stdout, nullptr);
  const int checks = falcon_component_checks();
  printf("Falcon component checks: 0x%x (expected 0x1f)\n", checks);
  if (checks != 31) return 7;
  for (int cycle = 0; cycle < 2; ++cycle) {
    int w = cycle ? 1280 : 640, h = cycle ? 720 : 360;
    AImageReader *reader;
    CHECK(AImageReader_newWithUsage(w, h, AIMAGE_FORMAT_RGBA_8888, 3, 4,
                                    &reader));
    ANativeWindow *window;
    CHECK(AImageReader_getWindow(reader, &window));
    printf("%s / %dx%d\n", sky::open(window).c_str(), w, h);
    uint64_t day = 0;
    for (int i = 0; i < 24; ++i) {
      sky::render(i / 30.f, i / 200.f, i >= 12 ? 1.f : 0.f, i * .05f, 0, -.28f,
                  cycle, i == 0 ? 8.f : (i % 2 ? 6.5f : 14.f),
                  argc > 1 ? pack : nullptr);
      AImage *image = nullptr;
      int status = -1;
      for (int t = 0; t < 100 && status; ++t) {
        usleep(5000);
        status = AImageReader_acquireNextImage(reader, &image);
      }
      CHECK(status);
      uint8_t *pixels;
      int length, stride;
      CHECK(AImage_getPlaneData(image, 0, &pixels, &length));
      CHECK(AImage_getPlaneRowStride(image, 0, &stride));
      if (length < (h - 1) * stride + w * 4)
        return 2;
      if (i == 0 || i == 12) {
        FILE *fp = fopen(cycle ? (i ? "dusk.ppm" : "world.ppm")
                               : (i ? "night.ppm" : "day.ppm"),
                         "wb");
        if (!fp)
          return 3;
        fprintf(fp, "P6\n%d %d\n255\n", w, h);
        uint64_t sum = 0;
        for (int y = 0; y < h; y++)
          for (int x = 0; x < w; x++) {
            auto p = pixels + stride * y + 4 * x;
            fwrite(p, 1, 3, fp);
            sum += p[0] + p[1] + p[2];
          }
        fclose(fp);
        printf("frame %d RGB sum %llu\n", i, (unsigned long long)sum);
        if (!sum || (i && sum >= day))
          return 4;
        day = sum;
      }
      AImage_delete(image);
    }
    sky::close();
    AImageReader_delete(reader);
  }
  puts("PASS: 48 frames, two surfaces, teardown + restart");
}
