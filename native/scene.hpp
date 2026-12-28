#pragma once
#include <cstdint>
#include <string>
struct ANativeWindow;
namespace sky {
std::string open(ANativeWindow *);
void render(float time, float pan, float night, float x = 0, float z = 0,
            float pitch = -0.28f, float world = 0, float altitude = 8,
            const std::int32_t *pack = nullptr);
void close();
} // namespace sky
