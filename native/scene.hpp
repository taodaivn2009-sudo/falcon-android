#pragma once
#include <string>
struct ANativeWindow;
namespace sky {
std::string open(ANativeWindow *);
void render(float time, float pan, float night);
void close();
} // namespace sky
