#include "scene.hpp"
#include "falcon/vk_swapchain.hpp"
#include "fragment.h"
#include "relief_fragment.h"
#include "relief_vertex.h"
#include "vertex.h"
#include <algorithm>
#include <cmath>
#include <limits>
#include <stdexcept>
namespace sky {
using namespace falcon::vulkan;
namespace {
VkPipeline pipeline{};
VkPipelineLayout layout{};
VkShaderModule modules[4]{};
VkPipeline relief{};
DeviceBuffer vertices{}, indices{};
uint32_t indexCount = 0;
constexpr auto shaderStages =
    VK_SHADER_STAGE_VERTEX_BIT | VK_SHADER_STAGE_FRAGMENT_BIT;
struct Vertex {
  float x, y, z, h;
};
struct Params {
  float width, height, time, pan, night, x, z, pitch, world, altitude;
  std::int32_t materials[16];
  std::int32_t custom;
  float gx, gy, gz;
};
static_assert(sizeof(Params) == 120);
void check(VkResult value, const char *label) {
  if (value != VK_SUCCESS)
    throw std::runtime_error(std::string(label) + " / " +
                             api::resultName(value));
}
void makePipeline(bool terrain) {
  auto dev = core().device;
  VkPushConstantRange range{shaderStages, 0, sizeof(Params)};
  VkPipelineLayoutCreateInfo li{VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO};
  li.pushConstantRangeCount = 1;
  li.pPushConstantRanges = &range;
  if (!terrain)
    check(api::vkCreatePipelineLayout(dev, &li, nullptr, &layout), "layout");
  VkPipelineShaderStageCreateInfo stages[2]{};
  for (int i = 0; i < 2; ++i) {
    VkShaderModuleCreateInfo mi{VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO};
    mi.codeSize = i ? sizeof(fragment) : sizeof(vertex);
    mi.pCode = i ? fragment : vertex;
    if (terrain) {
      mi.codeSize = i ? sizeof(reliefFragment) : sizeof(reliefVertex);
      mi.pCode = i ? reliefFragment : reliefVertex;
    }
    int slot = i + (terrain ? 2 : 0);
    check(api::vkCreateShaderModule(dev, &mi, nullptr, modules + slot),
          "shader");
    stages[i].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
    stages[i].module = modules[slot];
    stages[i].pName = "main";
    stages[i].stage =
        i ? VK_SHADER_STAGE_FRAGMENT_BIT : VK_SHADER_STAGE_VERTEX_BIT;
  }
  VkPipelineVertexInputStateCreateInfo vi{
      VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO};
  VkVertexInputBindingDescription binding{0, sizeof(Vertex),
                                          VK_VERTEX_INPUT_RATE_VERTEX};
  VkVertexInputAttributeDescription attrib{0, 0, VK_FORMAT_R32G32B32A32_SFLOAT,
                                           0};
  if (terrain) {
    vi.vertexBindingDescriptionCount = vi.vertexAttributeDescriptionCount = 1;
    vi.pVertexBindingDescriptions = &binding;
    vi.pVertexAttributeDescriptions = &attrib;
  }
  VkPipelineInputAssemblyStateCreateInfo ia{
      VK_STRUCTURE_TYPE_PIPELINE_INPUT_ASSEMBLY_STATE_CREATE_INFO};
  ia.topology = VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
  VkPipelineViewportStateCreateInfo vp{
      VK_STRUCTURE_TYPE_PIPELINE_VIEWPORT_STATE_CREATE_INFO};
  vp.viewportCount = vp.scissorCount = 1;
  VkPipelineRasterizationStateCreateInfo rs{
      VK_STRUCTURE_TYPE_PIPELINE_RASTERIZATION_STATE_CREATE_INFO};
  rs.lineWidth = 1;
  VkPipelineMultisampleStateCreateInfo ms{
      VK_STRUCTURE_TYPE_PIPELINE_MULTISAMPLE_STATE_CREATE_INFO};
  ms.rasterizationSamples = VK_SAMPLE_COUNT_1_BIT;
  VkPipelineColorBlendAttachmentState output{};
  output.colorWriteMask = 15;
  VkPipelineColorBlendStateCreateInfo blend{
      VK_STRUCTURE_TYPE_PIPELINE_COLOR_BLEND_STATE_CREATE_INFO};
  blend.attachmentCount = 1;
  blend.pAttachments = &output;
  VkDynamicState states[] = {VK_DYNAMIC_STATE_VIEWPORT,
                             VK_DYNAMIC_STATE_SCISSOR};
  VkPipelineDynamicStateCreateInfo dynamic{
      VK_STRUCTURE_TYPE_PIPELINE_DYNAMIC_STATE_CREATE_INFO};
  dynamic.dynamicStateCount = 2;
  dynamic.pDynamicStates = states;
  VkFormat format = VK_FORMAT_R8G8B8A8_UNORM;
  VkPipelineRenderingCreateInfo rendering{
      VK_STRUCTURE_TYPE_PIPELINE_RENDERING_CREATE_INFO};
  rendering.colorAttachmentCount = 1;
  rendering.pColorAttachmentFormats = &format;
  VkGraphicsPipelineCreateInfo pi{
      VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO, &rendering};
  rendering.depthAttachmentFormat = core().depthFormat;
  VkPipelineDepthStencilStateCreateInfo depth{
      VK_STRUCTURE_TYPE_PIPELINE_DEPTH_STENCIL_STATE_CREATE_INFO};
  depth.depthTestEnable = depth.depthWriteEnable = terrain;
  depth.depthCompareOp = VK_COMPARE_OP_LESS;
  pi.pDepthStencilState = &depth;
  pi.pStages = stages;
  pi.stageCount = 2;
  pi.pVertexInputState = &vi;
  pi.pInputAssemblyState = &ia;
  pi.pViewportState = &vp;
  pi.pRasterizationState = &rs;
  pi.pMultisampleState = &ms;
  pi.pColorBlendState = &blend;
  pi.pDynamicState = &dynamic;
  pi.layout = layout;
  check(api::vkCreateGraphicsPipelines(dev, core().pipelineCache, 1, &pi,
                                       nullptr, terrain ? &relief : &pipeline),
        "pipeline");
}
} // namespace
std::string open(ANativeWindow *window) {
  std::string reason;
  if (!window)
    throw std::runtime_error("Missing Android surface");
  if (!createCore(window, true, reason))
    throw std::runtime_error(reason);
  makePipeline(false);
  makePipeline(true);
  return core().deviceName + "  /  Vulkan " + core().versionText;
}
uint32_t loadTerrain(const int32_t *heights) {
  int32_t low = INT32_MAX, high = INT32_MIN;
  constexpr int size = 512 * 512;
  for (int i = 0; i < size; i++)
    if (heights[i] != INT32_MIN) {
      low = std::min(low, heights[i]);
      high = std::max(high, heights[i]);
    }
  if (high == INT32_MIN)
    throw std::runtime_error("Empty terrain");
  check(api::vkDeviceWaitIdle(core().device), "terrain wait");
  destroyBuffer(vertices);
  destroyBuffer(indices);
  indexCount = 0;
  if (!createBuffer(size * sizeof(Vertex), VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,
                    true, vertices) ||
      !createBuffer(511 * 511 * 6 * sizeof(uint32_t),
                    VK_BUFFER_USAGE_INDEX_BUFFER_BIT, true, indices))
    throw std::runtime_error("Terrain memory");
  auto *points = static_cast<Vertex *>(vertices.memory.mapped);
  auto *ids = static_cast<uint32_t *>(indices.memory.mapped);
  for (int i = 0; i < size; i++) {
    bool present = heights[i] != INT32_MIN;
    float h = present
                  ? (float(heights[i]) - low) / std::max(1.f, float(high) - low)
                  : 0;
    points[i] = {float(i % 512), h * 80.f, float(i / 512), h};
    if (!present || i % 512 == 511 || i / 512 == 511 ||
        heights[i + 513] == INT32_MIN)
      continue;
    for (int other : {i + 1, i + 512})
      if (heights[other] != INT32_MIN) {
        ids[indexCount++] = i;
        ids[indexCount++] = other;
        ids[indexCount++] = i + 513;
      }
  }
  if (!indexCount)
    throw std::runtime_error("No adjacent terrain samples");
  return indexCount / 3;
}
uint32_t loadVoxels(const uint8_t *field) {
  constexpr int N = 48;
  auto occupied = [&](int x, int y, int z) {
    return x >= 0 && x < N && y >= 0 && y < N && z >= 0 && z < N &&
           field[(y * N + z) * N + x] != 0;
  };
  uint32_t faces = 0;
  for (int pass = 0; pass < 2; pass++) {
    if (pass) {
      if (!faces)
        throw std::runtime_error("Empty volume");
      check(api::vkDeviceWaitIdle(core().device), "voxel wait");
      destroyBuffer(vertices);
      destroyBuffer(indices);
      indexCount = 0;
      if (!createBuffer(faces * 4 * sizeof(Vertex),
                        VK_BUFFER_USAGE_VERTEX_BUFFER_BIT, true, vertices) ||
          !createBuffer(faces * 6 * sizeof(uint32_t),
                        VK_BUFFER_USAGE_INDEX_BUFFER_BIT, true, indices))
        throw std::runtime_error("Voxel memory");
    }
    auto *v = static_cast<Vertex *>(vertices.memory.mapped);
    auto *ids = static_cast<uint32_t *>(indices.memory.mapped);
    uint32_t offset = 0;
    for (int y = 0; y < N; y++)
      for (int z = 0; z < N; z++)
        for (int x = 0; x < N; x++) {
          if (!occupied(x, y, z))
            continue;
          for (int axis = 0; axis < 3; axis++)
            for (int sign : {-1, 1}) {
              int a[3] = {x, y, z};
              a[axis] += sign;
              if (occupied(a[0], a[1], a[2]))
                continue;
              if (!pass) {
                faces++;
                continue;
              }
              float tone = field[(y * N + z) * N + x] == 2
                               ? 1.3f
                               : std::clamp(.34f + y * .013f +
                                                ((x * 7 + z * 17) % 11) * .006f,
                                            .35f, .94f);
              for (int i = 0; i < 4; i++) {
                float p[3] = {float(x), float(y), float(z)};
                p[axis] += sign > 0;
                p[(axis + 1) % 3] += i & 1;
                p[(axis + 2) % 3] += i >> 1;
                v[offset + i] = {p[0], p[1], p[2], tone};
              }
              for (int j : {0, 1, 2, 2, 1, 3})
                ids[indexCount++] = offset + j;
              offset += 4;
            }
        }
  }
  return indexCount / 3;
}
void render(float time, float pan, float night, float x, float z, float pitch,
            float world, float altitude, const std::int32_t *pack, float gx,
            float gy, float gz) {
  ensureBackbuffer();
  auto &bb = backbuffer();
  auto cb = cmd();
  transitionImage(cb, bb.color.image, VK_IMAGE_ASPECT_COLOR_BIT, bb.colorLayout,
                  VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
  bb.colorLayout = VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL;
  VkRenderingAttachmentInfo color{VK_STRUCTURE_TYPE_RENDERING_ATTACHMENT_INFO};
  color.imageView = bb.colorView;
  color.imageLayout = bb.colorLayout;
  color.loadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;
  color.storeOp = VK_ATTACHMENT_STORE_OP_STORE;
  VkRenderingInfo ri{VK_STRUCTURE_TYPE_RENDERING_INFO};
  ri.layerCount = 1;
  ri.renderArea.extent = {bb.width, bb.height};
  ri.colorAttachmentCount = 1;
  ri.pColorAttachments = &color;
  transitionImage(cb, bb.depth.image, core().depthAspect, bb.depthLayout,
                  VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
  bb.depthLayout = VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL;
  VkRenderingAttachmentInfo depth{VK_STRUCTURE_TYPE_RENDERING_ATTACHMENT_INFO};
  depth.imageView = bb.depthView;
  depth.imageLayout = bb.depthLayout;
  depth.loadOp = VK_ATTACHMENT_LOAD_OP_CLEAR;
  depth.storeOp = VK_ATTACHMENT_STORE_OP_DONT_CARE;
  depth.clearValue.depthStencil = {1.f, 0};
  ri.pDepthAttachment = &depth;
  Params p{float(bb.width), float(bb.height), time, pan, night, x, z, pitch,
           world,           altitude};
  p.gx = gx;
  p.gy = gy;
  p.gz = gz;
  if (pack) {
    std::copy_n(pack, 16, p.materials);
    p.custom = 1;
  }
  VkViewport viewport{0, 0, p.width, p.height, 0, 1};
  api::vkCmdBeginRendering(cb, &ri);
  api::vkCmdSetViewport(cb, 0, 1, &viewport);
  api::vkCmdSetScissor(cb, 0, 1, &ri.renderArea);
  api::vkCmdBindPipeline(cb, VK_PIPELINE_BIND_POINT_GRAPHICS, pipeline);
  api::vkCmdPushConstants(cb, layout, shaderStages, 0, sizeof(p), &p);
  api::vkCmdDraw(cb, 3, 1, 0, 0);
  if (world > 1.5f && indexCount) {
    VkDeviceSize offset = 0;
    api::vkCmdBindPipeline(cb, VK_PIPELINE_BIND_POINT_GRAPHICS, relief);
    api::vkCmdBindVertexBuffers(cb, 0, 1, &vertices.buffer, &offset);
    api::vkCmdBindIndexBuffer(cb, indices.buffer, 0, VK_INDEX_TYPE_UINT32);
    api::vkCmdDrawIndexed(cb, indexCount, 1, 0, 0, 0);
  }
  api::vkCmdEndRendering(cb);
  bb.colorValid = true;
  presentBackbuffer();
}
void close() {
  auto d = core().device;
  if (d && api::vkDeviceWaitIdle) {
    api::vkDeviceWaitIdle(d);
    destroyBuffer(vertices);
    destroyBuffer(indices);
    indexCount = 0;
    if (relief)
      api::vkDestroyPipeline(d, relief, nullptr);
    relief = {};
    if (pipeline)
      api::vkDestroyPipeline(d, pipeline, nullptr);
    if (layout)
      api::vkDestroyPipelineLayout(d, layout, nullptr);
    for (auto &module : modules) {
      if (module)
        api::vkDestroyShaderModule(d, module, nullptr);
      module = {};
    }
    pipeline = {};
    layout = {};
    destroySwapchain();
    destroyBackbuffer();
  }
  destroyCore();
}
} // namespace sky
