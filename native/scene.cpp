#include "scene.hpp"
#include "falcon/vk_swapchain.hpp"
#include "fragment.h"
#include "vertex.h"
#include <algorithm>
#include <stdexcept>
namespace sky {
using namespace falcon::vulkan;
namespace {
VkPipeline pipeline{};
VkPipelineLayout layout{};
VkShaderModule modules[2]{};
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
void makePipeline() {
  auto dev = core().device;
  VkPushConstantRange range{VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(Params)};
  VkPipelineLayoutCreateInfo li{VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO};
  li.pushConstantRangeCount = 1;
  li.pPushConstantRanges = &range;
  check(api::vkCreatePipelineLayout(dev, &li, nullptr, &layout), "layout");
  VkPipelineShaderStageCreateInfo stages[2]{};
  for (int i = 0; i < 2; ++i) {
    VkShaderModuleCreateInfo mi{VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO};
    mi.codeSize = i ? sizeof(fragment) : sizeof(vertex);
    mi.pCode = i ? fragment : vertex;
    check(api::vkCreateShaderModule(dev, &mi, nullptr, modules + i), "shader");
    stages[i].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
    stages[i].module = modules[i];
    stages[i].pName = "main";
    stages[i].stage =
        i ? VK_SHADER_STAGE_FRAGMENT_BIT : VK_SHADER_STAGE_VERTEX_BIT;
  }
  VkPipelineVertexInputStateCreateInfo vi{
      VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO};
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
                                       nullptr, &pipeline),
        "pipeline");
}
} // namespace
std::string open(ANativeWindow *window) {
  std::string reason;
  if (!window)
    throw std::runtime_error("Missing Android surface");
  if (!createCore(window, true, reason))
    throw std::runtime_error(reason);
  makePipeline();
  return core().deviceName + "  /  Vulkan " + core().versionText;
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
  api::vkCmdPushConstants(cb, layout, VK_SHADER_STAGE_FRAGMENT_BIT, 0,
                          sizeof(p), &p);
  api::vkCmdDraw(cb, 3, 1, 0, 0);
  api::vkCmdEndRendering(cb);
  bb.colorValid = true;
  presentBackbuffer();
}
void close() {
  auto d = core().device;
  if (d && api::vkDeviceWaitIdle) {
    api::vkDeviceWaitIdle(d);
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
