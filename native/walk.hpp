#pragma once
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <stdexcept>
namespace walk {
constexpr int N = 48, total = N * N * N;
struct Player {
  float x = 0, y = 0, z = 0, velocity = 0;
  bool grounded = false, jumpHeld = false;
};
struct Field {
  std::array<uint8_t, total> cells{};
  static int at(int x, int y, int z) { return (y * N + z) * N + x; }
  bool solid(int x, int y, int z) const {
    return x >= 0 && x < N && y >= 0 && y < N && z >= 0 && z < N &&
           cells[at(x, y, z)] != 0;
  }
  void demo() {
    cells.fill(0);
    for (int z = 0; z < N; z++)
      for (int x = 0; x < N; x++) {
        int h = 9 + int(2 * std::sin(x * .28) + 2 * std::cos(z * .3));
        if (std::abs(x - 24) <= 3 || std::abs(z - 29) <= 2)
          h = 9;
        for (int y = 0; y < h; y++)
          cells[at(x, y, z)] = 1;
        if ((x == 17 || x == 31) && (z == 24 || z == 36))
          for (int y = h; y < h + 6; y++)
            cells[at(x, y, z)] = 2;
      }
  }
  bool blocked(float x, float y, float z) const {
    if (x < .3f || z < .3f || x > N - .3f || z > N - .3f)
      return true;
    for (int j = int(std::floor(y)); j <= int(std::floor(y + 1.79f)); j++)
      for (int k = int(z - .29f); k <= int(z + .29f); k++)
        for (int i = int(x - .29f); i <= int(x + .29f); i++)
          if (solid(i, j, k))
            return true;
    return false;
  }
  Player spawn() const {
    int best = 1000000;
    Player p;
    for (int z = 1; z < N - 1; z++)
      for (int x = 1; x < N - 1; x++) {
        int score = (x - 24) * (x - 24) + (z - 18) * (z - 18);
        if (score >= best)
          continue;
        for (int y = N - 1; y >= 0; y--)
          if (solid(x, y, z)) {
            if (y < N - 3) {
              p = {x + .5f, float(y + 1), z + .5f, 0, true, false};
              best = score;
            }
            break;
          }
      }
    if (best == 1000000)
      throw std::runtime_error("Không tìm thấy điểm đứng");
    return p;
  }
  void step(Player &p, float dt, float yaw, float side, float ahead,
            int keys) const {
    if (dt <= 0)
      return;
    if ((keys & 2) && !p.jumpHeld && p.grounded) {
      p.velocity = 8.5f;
      p.grounded = false;
    }
    p.jumpHeld = (keys & 2) != 0;
    float rate = ((keys & 8)   ? 7.f
                  : (keys & 4) ? 1.8f
                               : 4.2f) /
                 std::max(1.f, std::hypot(side, ahead));
    float vx = (side * std::cos(yaw) + ahead * std::sin(yaw)) * rate;
    float vz = (ahead * std::cos(yaw) - side * std::sin(yaw)) * rate;
    int steps = std::max(1, int(std::ceil(dt * 120)));
    float h = dt / steps;
    for (int step = 0; step < steps; step++) {
      if (!blocked(p.x + h * vx, p.y, p.z))
        p.x += h * vx;
      if (!blocked(p.x, p.y, p.z + h * vz))
        p.z += h * vz;
      p.velocity = std::max(-32.f, p.velocity - 23 * h);
      float next = p.y + p.velocity * h;
      p.grounded = false;
      if (blocked(p.x, next, p.z)) {
        if (p.velocity < 0) {
          p.y = std::round(p.y);
          p.grounded = true;
        }
        p.velocity = 0;
      } else
        p.y = next;
      if (p.y < -4) {
        p = spawn();
        break;
      }
    }
  }
};
} // namespace walk
