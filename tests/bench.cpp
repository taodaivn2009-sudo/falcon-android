#include "../native/scene.hpp"
#include <algorithm>
#include <chrono>
#include <cstdio>
#include <media/NdkImageReader.h>
#include <unistd.h>
#define TRY(x)                                                                 \
  if ((x) != 0) {                                                              \
    puts(#x);                                                                  \
    return 1;                                                                  \
  }
int main() {
  using Clock = std::chrono::steady_clock;
  AImageReader *reader = nullptr;
  TRY(AImageReader_newWithUsage(1280, 720, AIMAGE_FORMAT_RGBA_8888, 3, 4,
                                &reader))
  ANativeWindow *window;
  TRY(AImageReader_getWindow(reader, &window))
  printf("%s 1280x720\n", sky::open(window).c_str());
  double ms[100];
  for (int i = -20; i < 100; ++i) {
    auto start = Clock::now();
    sky::render(i / 30.f, i * .013f, 0, i * .06f, 0, -.28f, 1);
    AImage *im = nullptr;
    for (int poll = 0; poll < 5000; poll++) {
      int code = AImageReader_acquireNextImage(reader, &im);
      if (!code)
        break;
      if (code != AMEDIA_IMGREADER_NO_BUFFER_AVAILABLE)
        return 2;
      usleep(200);
    }
    if (!im)
      return 3;
    uint8_t *data;
    int len;
    TRY(AImage_getPlaneData(im, 0, &data, &len))
    if (len < 4 || data[3] != 255)
      return 4;
    AImage_delete(im);
    if (i >= 0)
      ms[i] = std::chrono::duration<double, std::milli>(Clock::now() - start)
                  .count();
  }
  std::sort(ms, ms + 100);
  printf("100 frames after 20 warm-up, submit to CPU readback: median %.2f ms, "
         "p95 %.2f ms\n",
         (ms[49] + ms[50]) / 2, ms[94]);
  sky::close();
  AImageReader_delete(reader);
}
