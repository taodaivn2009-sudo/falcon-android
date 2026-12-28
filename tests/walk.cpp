#include "../native/walk.hpp"
#include <cassert>
#include <cstdio>
int main() {
  walk::Field level;
  level.demo();
  for (int rate : {30, 60, 120}) {
    auto p = level.spawn();
    assert(p.grounded && p.y == 9);
    level.step(p, 1.f / rate, 0, 0, 0, 2);
    float highest = p.y;
    for (int i = 1; i < rate * 2; i++) {
      level.step(p, 1.f / rate, 0, 0, 0, 2);
      highest = std::max(p.y, highest);
    }
    assert(highest > 10.4f && highest < 10.7f && p.grounded && p.y == 9);
    for (int i = 0; i < rate; i++)
      level.step(p, 1.f / rate, 0, 0, 1, 0);
    assert(std::abs(p.z - 22.7f) < .01f);
  }
  for (int y = 9; y < 14; y++)
    level.cells[level.at(24, y, 21)] = 1;
  auto p = level.spawn();
  for (int i = 0; i < 60; i++)
    level.step(p, 1.f / 60, 0, 0, 1, 8);
  assert(p.z > 20.5 && p.z < 20.72);
  p.y = -5;
  level.step(p, 1.f / 30, 0, 0, 0, 0);
  assert(p.grounded && p.y == 9 && p.z == 18.5);
  puts("PASS walk 30/60/120 Hz, jump, gravity, landing, wall collision, fall "
       "recovery");
}
