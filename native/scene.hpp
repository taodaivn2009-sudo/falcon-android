#pragma once
#include <cstdint>
#include <string>
struct ANativeWindow;
namespace sky {
std::uint32_t loadTerrain(const std::int32_t *heights);
std::uint32_t loadVoxels(const std::uint8_t *field);
std::string open(ANativeWindow *);
void render(float time, float pan, float night, float x = 0, float z = 0,
            float pitch = -0.28f, float world = 0, float altitude = 8,
            const std::int32_t *pack = nullptr, float gx = 0, float gy = 0,
            float gz = 0);
void close();
} // namespace sky
