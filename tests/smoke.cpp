#include "../native/scene.hpp"
#include "../native/walk.hpp"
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
#include <cassert>
#include <cmath>
#include <cstdlib>
#include <string>
#include <vector>
extern "C" bool falcon_flight(const char *, float *, bool) noexcept;
static void testFlight() {
  char dir[] = "./flight-XXXXXX";
  assert(mkdtemp(dir));
  std::string path = std::string(dir) + "/pose";
  auto file = path.c_str();
  float point[] = {12.3456f, -7, 16, 2, -1.42f}, read[5] = {};
  assert(!falcon_flight(file, read, false));
  assert(falcon_flight(file, point, true));
  point[2] = 17;
  assert(!falcon_flight(file, point, true));
  point[2] = 16;
  assert(falcon_flight(file, read, false));
  for (int i = 0; i < 5; i++)
    assert(fabs(read[i] - point[i]) < .0001);
  point[2] = 6.5f;
  assert(falcon_flight(file, point, true));
  assert(falcon_flight(file, read, false) && read[2] == 6.5f);
  auto out = fopen(file, "w");
  assert(out);
  fputs("x:nan\nz:0\naltitude:8\nyaw:0\npitch:0\n", out);
  fclose(out);
  assert(!falcon_flight(file, read, false) && read[0] == point[0]);
  unlink(file);
  rmdir(dir);
  puts("Flight save, restore, overwrite and invalid data OK");
}
int main(int argc, char **argv) {
  std::int32_t pack[16]{};
  if (argc > 1) {
    FILE *input = fopen(argv[1], "rb");
    if (!input || fread(pack, sizeof(pack), 1, input) != 1)
      return 6;
    fclose(input);
  }
  setbuf(stdout, nullptr);
  testFlight();
  const int checks = falcon_component_checks();
  printf("Falcon component checks: 0x%x (expected 0x7f)\n", checks);
  if (checks != 127)
    return 7;
  for (int cycle = 0; cycle < 2; ++cycle) {
    int w = cycle ? 1280 : 640, h = cycle ? 720 : 360;
    AImageReader *reader;
    CHECK(AImageReader_newWithUsage(w, h, AIMAGE_FORMAT_RGBA_8888, 3, 4,
                                    &reader));
    ANativeWindow *window;
    CHECK(AImageReader_getWindow(reader, &window));
    printf("%s / %dx%d\n", sky::open(window).c_str(), w, h);
    uint64_t day = 0, baseline = 0;
    for (int i = 0; i < 24; ++i) {
      if (i >= 3 && i <= 5) {
        if (i == 4) {
          std::vector<int32_t> values(512 * 512);
          if (argc > 2) {
            FILE *grid = fopen(argv[2], "rb");
            assert(grid && fread(values.data(), 4, values.size(), grid) ==
                               values.size());
            fclose(grid);
          } else
            for (int n = 0; n < 512 * 512; n++)
              values[n] =
                  int(50 * sin(n % 512 * .037) + 50 * cos((n / 512) * .04));
          assert(sky::loadTerrain(values.data()) == 522242);
        }
        sky::render(0, i == 5 ? .65f : 0, 0, 256, 21, -.365f, 2, 125);
      } else if (i == 6 || i == 7) {
        walk::Field demo;
        demo.demo();
        if (i == 6)
          assert(sky::loadVoxels(demo.cells.data()) > 0);
        auto p = demo.spawn();
        sky::render(0, 0, 0, p.x, p.z, -.12f, 3, p.y + 1.6f, nullptr,
                    i == 7 ? 1 : 0);
      } else if (i == 1 || i == 2)
        sky::render(0, 0, 0, 0, 0, 0, 1, 10, argc > 1 ? pack : nullptr, 0,
                    i == 2 ? 10 : 0, 15);
      else
        sky::render(i / 30.f, i / 200.f, i >= 12 ? 1.f : 0.f, i * .05f, 0,
                    -.28f, cycle, i == 0 ? 8.f : (i % 2 ? 6.5f : 14.f),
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
      if (i == 1 || i == 2) {
        uint64_t sum = 0;
        for (int y = 0; y < h; y++)
          for (int x = 0; x < w; x++) {
            auto p = pixels + y * stride + 4 * x;
            sum += p[0] + p[1] + p[2];
          }
        if (i == 1)
          baseline = sum;
        else {
          assert(sum != baseline);
          puts("PASS: ring visible in GPU readback");
          FILE *f = fopen("gate.ppm", "wb");
          assert(f);
          fprintf(f, "P6\n%d %d\n255\n", w, h);
          for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
              fwrite(pixels + y * stride + 4 * x, 1, 3, f);
          fclose(f);
        }
      }
      if (i >= 3 && i <= 5) {
        uint64_t sum = 0;
        FILE *f = i == 4 ? fopen("relief.ppm", "wb") : nullptr;
        if (f)
          fprintf(f, "P6\n%d %d\n255\n", w, h);
        for (int y = 0; y < h; y++)
          for (int x = 0; x < w; x++) {
            auto p = pixels + y * stride + x * 4;
            sum += p[0] + p[1] + p[2];
            if (f)
              fwrite(p, 1, 3, f);
          }
        if (f)
          fclose(f);
        if (i > 3)
          assert(sum != baseline);
        baseline = sum;
        if (i == 5)
          puts("PASS 522242 triangles, GPU terrain and yaw change");
      }
      if (i == 6 || i == 7) {
        uint64_t sum = 0;
        FILE *f = i == 6 ? fopen("valley.ppm", "wb") : nullptr;
        if (f)
          fprintf(f, "P6\n%d %d\n255\n", w, h);
        for (int y = 0; y < h; y++)
          for (int x = 0; x < w; x++) {
            auto p = pixels + y * stride + 4 * x;
            sum += p[0] + p[1] + p[2];
            if (f)
              fwrite(p, 1, 3, f);
          }
        if (f)
          fclose(f);
        if (i == 7) {
          assert(sum > baseline);
          puts("PASS first-person voxel terrain and light");
        }
        baseline = sum;
      }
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
