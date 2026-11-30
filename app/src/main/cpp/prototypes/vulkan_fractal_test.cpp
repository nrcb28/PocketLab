#include <vulkan/vulkan.h>
#include <array>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <iostream>
#include <stdexcept>
#include <vector>

static void check(VkResult r){if(r!=VK_SUCCESS)throw std::runtime_error("Vulkan error "+std::to_string(r));}
struct Resources {
    VkInstance instance{}; VkDevice device{}; VkBuffer buffer{}; VkDeviceMemory memory{};
    VkDescriptorSetLayout layout{}; VkDescriptorPool descriptors{}; VkPipelineLayout pipelineLayout{};
    VkShaderModule shader{}; VkPipeline pipeline{}; VkCommandPool commands{}; VkFence fence{};
    void* mapped{};
    ~Resources(){
        if(device){
            vkDeviceWaitIdle(device);
            if(mapped)vkUnmapMemory(device,memory);
            if(fence)vkDestroyFence(device,fence,nullptr);
            if(commands)vkDestroyCommandPool(device,commands,nullptr);
            if(pipeline)vkDestroyPipeline(device,pipeline,nullptr);
            if(shader)vkDestroyShaderModule(device,shader,nullptr);
            if(pipelineLayout)vkDestroyPipelineLayout(device,pipelineLayout,nullptr);
            if(descriptors)vkDestroyDescriptorPool(device,descriptors,nullptr);
            if(layout)vkDestroyDescriptorSetLayout(device,layout,nullptr);
            if(buffer)vkDestroyBuffer(device,buffer,nullptr);
            if(memory)vkFreeMemory(device,memory,nullptr);
            vkDestroyDevice(device,nullptr);
        }
        if(instance)vkDestroyInstance(instance,nullptr);
    }
};
int main(int argc,char** argv){
    try{
        if(argc!=2)throw std::runtime_error("Usage: vulkan-test shader.spv");
        Resources r;
        VkInstanceCreateInfo ci{VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO};
        check(vkCreateInstance(&ci,nullptr,&r.instance));
        uint32_t count=0;check(vkEnumeratePhysicalDevices(r.instance,&count,nullptr));
        std::vector<VkPhysicalDevice> devices(count);check(vkEnumeratePhysicalDevices(r.instance,&count,devices.data()));
        VkPhysicalDevice physical{};uint32_t family=0;
        for(auto d:devices){
            VkPhysicalDeviceFeatures f{};vkGetPhysicalDeviceFeatures(d,&f);
            if(!f.shaderFloat64)continue;
            uint32_t qn=0;vkGetPhysicalDeviceQueueFamilyProperties(d,&qn,nullptr);
            std::vector<VkQueueFamilyProperties> qs(qn);vkGetPhysicalDeviceQueueFamilyProperties(d,&qn,qs.data());
            for(uint32_t q=0;q<qn;++q)if(qs[q].queueCount&&(qs[q].queueFlags&VK_QUEUE_COMPUTE_BIT)){physical=d;family=q;break;}
            if(physical)break;
        }
        if(!physical){std::cout<<"SKIP: no float64 compute device\n";return 77;}
        VkPhysicalDeviceProperties props{};vkGetPhysicalDeviceProperties(physical,&props);
        float priority=1.0f;
        VkDeviceQueueCreateInfo qi{VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO};
        qi.queueFamilyIndex=family;qi.queueCount=1;qi.pQueuePriorities=&priority;
        VkPhysicalDeviceFeatures enabled{};enabled.shaderFloat64=VK_TRUE;
        VkDeviceCreateInfo di{VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO};
        di.queueCreateInfoCount=1;di.pQueueCreateInfos=&qi;di.pEnabledFeatures=&enabled;
        check(vkCreateDevice(physical,&di,nullptr,&r.device));
        VkQueue queue{};vkGetDeviceQueue(r.device,family,0,&queue);
        constexpr size_t n=4096,bytes=3*n*sizeof(double);
        VkBufferCreateInfo bi{VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO};bi.size=bytes;bi.usage=VK_BUFFER_USAGE_STORAGE_BUFFER_BIT;bi.sharingMode=VK_SHARING_MODE_EXCLUSIVE;
        check(vkCreateBuffer(r.device,&bi,nullptr,&r.buffer));
        VkMemoryRequirements req{};vkGetBufferMemoryRequirements(r.device,r.buffer,&req);
        VkPhysicalDeviceMemoryProperties mp{};vkGetPhysicalDeviceMemoryProperties(physical,&mp);
        uint32_t mt=mp.memoryTypeCount;
        const auto flags=VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
        for(uint32_t i=0;i<mp.memoryTypeCount;++i)if((req.memoryTypeBits&(1u<<i))&&(mp.memoryTypes[i].propertyFlags&flags)==flags){mt=i;break;}
        if(mt==mp.memoryTypeCount){std::cout<<"SKIP: no coherent host memory\n";return 77;}
        VkMemoryAllocateInfo ai{VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO};ai.allocationSize=req.size;ai.memoryTypeIndex=mt;
        check(vkAllocateMemory(r.device,&ai,nullptr,&r.memory));check(vkBindBufferMemory(r.device,r.buffer,r.memory,0));
        check(vkMapMemory(r.device,r.memory,0,bytes,0,&r.mapped));
        std::array<double,3*n> data{};
        for(size_t i=0;i<n;++i){data[i]=-2.0+static_cast<double>(i%64)/16.0;data[n+i]=-2.0+static_cast<double>(i/64)/16.0;data[2*n+i]=-999.0;}
        std::memcpy(r.mapped,data.data(),bytes);
        VkDescriptorSetLayoutBinding binding{};binding.binding=0;binding.descriptorType=VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;binding.descriptorCount=1;binding.stageFlags=VK_SHADER_STAGE_COMPUTE_BIT;
        VkDescriptorSetLayoutCreateInfo li{VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO};li.bindingCount=1;li.pBindings=&binding;
        check(vkCreateDescriptorSetLayout(r.device,&li,nullptr,&r.layout));
        VkDescriptorPoolSize ps{VK_DESCRIPTOR_TYPE_STORAGE_BUFFER,1};
        VkDescriptorPoolCreateInfo pi{VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO};pi.maxSets=1;pi.poolSizeCount=1;pi.pPoolSizes=&ps;
        check(vkCreateDescriptorPool(r.device,&pi,nullptr,&r.descriptors));
        VkDescriptorSetAllocateInfo si{VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO};si.descriptorPool=r.descriptors;si.descriptorSetCount=1;si.pSetLayouts=&r.layout;
        VkDescriptorSet set{};check(vkAllocateDescriptorSets(r.device,&si,&set));
        VkDescriptorBufferInfo db{r.buffer,0,bytes};
        VkWriteDescriptorSet write{VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET};write.dstSet=set;write.descriptorCount=1;write.descriptorType=VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;write.pBufferInfo=&db;
        vkUpdateDescriptorSets(r.device,1,&write,0,nullptr);
        VkPushConstantRange pc{VK_SHADER_STAGE_COMPUTE_BIT,0,sizeof(uint32_t)};
        VkPipelineLayoutCreateInfo pli{VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO};pli.setLayoutCount=1;pli.pSetLayouts=&r.layout;pli.pushConstantRangeCount=1;pli.pPushConstantRanges=&pc;
        check(vkCreatePipelineLayout(r.device,&pli,nullptr,&r.pipelineLayout));
        std::ifstream file(argv[1],std::ios::binary|std::ios::ate);
        const auto length=file.tellg();
        if(length<=0||length>1048576||static_cast<std::streamoff>(length)%4)throw std::runtime_error("invalid SPIR-V size");
        std::vector<uint32_t> code(static_cast<size_t>(length)/4);file.seekg(0);
        if(!file.read(reinterpret_cast<char*>(code.data()),static_cast<std::streamsize>(length)))throw std::runtime_error("read SPIR-V");
        VkShaderModuleCreateInfo mi{VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO};mi.codeSize=code.size()*4;mi.pCode=code.data();
        check(vkCreateShaderModule(r.device,&mi,nullptr,&r.shader));
        VkComputePipelineCreateInfo cp{VK_STRUCTURE_TYPE_COMPUTE_PIPELINE_CREATE_INFO};cp.stage.sType=VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;cp.stage.stage=VK_SHADER_STAGE_COMPUTE_BIT;cp.stage.module=r.shader;cp.stage.pName="main";cp.layout=r.pipelineLayout;
        check(vkCreateComputePipelines(r.device,VK_NULL_HANDLE,1,&cp,nullptr,&r.pipeline));
        VkCommandPoolCreateInfo cpi{VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO};cpi.queueFamilyIndex=family;
        check(vkCreateCommandPool(r.device,&cpi,nullptr,&r.commands));
        VkCommandBufferAllocateInfo cai{VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO};cai.commandPool=r.commands;cai.level=VK_COMMAND_BUFFER_LEVEL_PRIMARY;cai.commandBufferCount=1;
        VkCommandBuffer cmd{};check(vkAllocateCommandBuffers(r.device,&cai,&cmd));
        VkCommandBufferBeginInfo begin{VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO};check(vkBeginCommandBuffer(cmd,&begin));
        vkCmdBindPipeline(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,r.pipeline);
        vkCmdBindDescriptorSets(cmd,VK_PIPELINE_BIND_POINT_COMPUTE,r.pipelineLayout,0,1,&set,0,nullptr);
        uint32_t work=4095;vkCmdPushConstants(cmd,r.pipelineLayout,VK_SHADER_STAGE_COMPUTE_BIT,0,sizeof(work),&work);
        vkCmdDispatch(cmd,128,1,1);
        VkMemoryBarrier barrier{VK_STRUCTURE_TYPE_MEMORY_BARRIER};barrier.srcAccessMask=VK_ACCESS_SHADER_WRITE_BIT;barrier.dstAccessMask=VK_ACCESS_HOST_READ_BIT;
        vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,1,&barrier,0,nullptr,0,nullptr);
        check(vkEndCommandBuffer(cmd));
        VkFenceCreateInfo fi{VK_STRUCTURE_TYPE_FENCE_CREATE_INFO};check(vkCreateFence(r.device,&fi,nullptr,&r.fence));
        VkSubmitInfo submit{VK_STRUCTURE_TYPE_SUBMIT_INFO};submit.commandBufferCount=1;submit.pCommandBuffers=&cmd;
        check(vkQueueSubmit(queue,1,&submit,r.fence));check(vkWaitForFences(r.device,1,&r.fence,VK_TRUE,10000000000ULL));
        std::array<double,3*n> actual{};std::memcpy(actual.data(),r.mapped,bytes);
        for(size_t i=0;i<n;++i){
            double u=0.0,v=0.0;unsigned steps=0;while(steps<64&&u*u+v*v<=4.0){const double next=u*u-v*v+data[i];v=2.0*u*v+data[n+i];u=next;++steps;}
            if(actual[i]!=data[i]||actual[n+i]!=data[n+i]||actual[2*n+i]!=(i<work?static_cast<double>(steps):-999.0))throw std::runtime_error("fractal reference or canary mismatch");
        }
        std::cout<<"PASS: "<<props.deviceName<<" type="<<props.deviceType<<" FP64 Mandelbrot escape raster, 4095 pixels plus guard\n";
        return 0;
    }catch(const std::exception& e){std::cerr<<e.what()<<'\n';return 1;}
}
