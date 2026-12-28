// Supply simulated compositor hints to the real swapchain creation path.
// The AImageReader still receives actual frames from the device GPU.
#include "../native/falcon/vk_api.hpp"
#include "../native/scene.hpp"
#include <cstdio>
#include <media/NdkImageReader.h>
#include <unistd.h>
#include <vector>

namespace api = falcon::vulkan::api;
namespace {
PFN_vkGetPhysicalDeviceSurfaceCapabilitiesKHR query;
PFN_vkCreateSwapchainKHR create;
VkSurfaceTransformFlagBitsKHR hint;
constexpr int w = 1280, h = 590;
bool valid = true;
int creations = 0;
PFN_vkQueuePresentKHR present;
VkResult VKAPI_CALL rotatedPresent(VkQueue queue,
                                   const VkPresentInfoKHR *info) {
  auto result = present(queue, info);
  if (result == VK_SUCCESS && hint != VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR)
    return VK_SUBOPTIMAL_KHR;
  return result;
}
VkResult VKAPI_CALL simulate(VkPhysicalDevice gpu, VkSurfaceKHR surface,
                             VkSurfaceCapabilitiesKHR *caps) {
  auto result = query(gpu, surface, caps);
  if (result == VK_SUCCESS)
    caps->currentTransform = hint;
  return result;
}
VkResult VKAPI_CALL inspect(VkDevice dev, const VkSwapchainCreateInfoKHR *info,
                            const VkAllocationCallbacks *alloc,
                            VkSwapchainKHR *swap) {
  ++creations;
  printf("hint=%u preTransform=%u extent=%ux%u\n", hint, info->preTransform,
         info->imageExtent.width, info->imageExtent.height);
  if (info->preTransform != VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR ||
      info->imageExtent.width != w || info->imageExtent.height != h)
    valid = false;
  return create(dev, info, alloc, swap);
}
} // namespace
int main() {
  std::vector<uint8_t> reference[2];
  for (auto rotation : {VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR,
                        VK_SURFACE_TRANSFORM_ROTATE_90_BIT_KHR,
                        VK_SURFACE_TRANSFORM_ROTATE_270_BIT_KHR,
                        VK_SURFACE_TRANSFORM_ROTATE_180_BIT_KHR}) {
    hint = rotation;
    creations = 0;
    AImageReader *reader = nullptr;
    if (AImageReader_newWithUsage(w, h, AIMAGE_FORMAT_RGBA_8888, 3, 4, &reader))
      return 1;
    ANativeWindow *window = nullptr;
    if (AImageReader_getWindow(reader, &window))
      return 2;
    sky::open(window);
    query = api::vkGetPhysicalDeviceSurfaceCapabilitiesKHR;
    create = api::vkCreateSwapchainKHR;
    present = api::vkQueuePresentKHR;
    api::vkQueuePresentKHR = rotatedPresent;
    api::vkGetPhysicalDeviceSurfaceCapabilitiesKHR = simulate;
    api::vkCreateSwapchainKHR = inspect;
    for (int scene = 0; scene < 2; ++scene) {
      sky::render(0, 0, 0, 0, 0, -.28f, scene);
      AImage *img = nullptr;
      for (int n = 0; n < 200 && !img; n++) {
        usleep(5000);
        AImageReader_acquireNextImage(reader, &img);
      }
      if (!img)
        return 3;
      int stride, len;
      uint8_t *data = nullptr;
      if (AImage_getPlaneData(img, 0, &data, &len) ||
          AImage_getPlaneRowStride(img, 0, &stride) || stride < w * 4 ||
          len < (h - 1) * stride + w * 4)
        return 4;
      std::vector<uint8_t> pixels;
      for (int row = 0; row < h; row++)
        pixels.insert(pixels.end(), data + row * stride,
                      data + row * stride + w * 4);
      if (rotation == VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR)
        reference[scene] = pixels;
      else if (pixels != reference[scene])
        valid = false;
      AImage_delete(img);
    }
    api::vkGetPhysicalDeviceSurfaceCapabilitiesKHR = query;
    api::vkCreateSwapchainKHR = create;
    api::vkQueuePresentKHR = present;
    sky::close();
    AImageReader_delete(reader);
    if (creations != 1)
      valid = false;
  }
  if (!valid || reference[0] == reference[1])
    return 6;
  puts("PASS: four simulated transforms, menu and flight match upright "
       "reference");
}
