// Android implementation of the software output interface. No GLFW backend
// registration here: the caller passes an ANativeWindow, not a GLFWwindow.
#include "sw_state.hpp"
#include <android/native_window.h>

namespace falcon::software {
namespace {
ANativeWindow *output = nullptr;
}
void closePresenter() {
  if (output)
    ANativeWindow_release(output);
  output = nullptr;
}

bool openPresenter(void *handle, std::string &reason) {
  auto *window = static_cast<ANativeWindow *>(handle);
  if (!window ||
      ANativeWindow_setBuffersGeometry(window, 0, 0, WINDOW_FORMAT_RGBA_8888)) {
    reason = "Cannot configure RGBA8888 output";
    return false;
  }
  ANativeWindow_acquire(window);
  closePresenter();
  output = window;
  return true;
}

void presentImage(const std::uint32_t *pixels, int width, int height, int,
                  int) {
  if (!pixels || !output || width < 1 || height < 1)
    return;
  ANativeWindow_Buffer b{};
  if (ANativeWindow_lock(output, &b, nullptr))
    return;
  if (b.bits && b.format == WINDOW_FORMAT_RGBA_8888 && b.stride >= b.width) {
    // Falcon produces bottom-up, red in the low byte. Respect row padding.
    for (int y = 0; y < b.height; ++y) {
      auto sy = height - 1 - static_cast<std::int64_t>(y) * height / b.height;
      auto *row =
          static_cast<std::uint32_t *>(b.bits) + std::size_t(y) * b.stride;
      for (int x = 0; x < b.width; ++x)
        row[x] =
            pixels[sy * width + static_cast<std::int64_t>(x) * width / b.width];
    }
  }
  ANativeWindow_unlockAndPost(output);
}
} // namespace falcon::software
