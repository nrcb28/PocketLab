#include <vulkan/vulkan.h>
#include <array>
#include <jni.h>
#include <cmath>
#include <mutex>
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
    bool submitted{};
    ~Resources(){
        if(device){
            // Wait before releasing in-flight resources on exceptional/timeout paths only.
            if(submitted)vkDeviceWaitIdle(device);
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
extern "C" JNIEXPORT jintArray JNICALL
Java_com_pocketlab_android_VulkanFractal_nativeRender(JNIEnv* env,jobject,jintArray shaderCode,jint size,jint iterations,jboolean julia,jfloat cx,jfloat cy,jfloat span,jfloat re,jfloat im) noexcept{
    static std::mutex gate;
    try{
        std::unique_lock<std::mutex> guard(gate,std::try_to_lock);
        if(!guard.owns_lock())return nullptr;
        if(!shaderCode||size<64||size>512||iterations<16||iterations>512||!std::isfinite(cx)||!std::isfinite(cy)||!std::isfinite(span)||!std::isfinite(re)||!std::isfinite(im)||span<0.01f||span>8.f||std::abs(cx)>4.f||std::abs(cy)>4.f||std::abs(re)>4.f||std::abs(im)>4.f)return nullptr;
        const auto length=env->GetArrayLength(shaderCode);
        if(length<5||length>262144)return nullptr;
        std::vector<uint32_t> code(static_cast<size_t>(length));
        env->GetIntArrayRegion(shaderCode,0,length,reinterpret_cast<jint*>(code.data()));
        if(env->ExceptionCheck()||code[0]!=0x07230203u)return nullptr;
        Resources r;
        VkInstanceCreateInfo ci{VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO};
        check(vkCreateInstance(&ci,nullptr,&r.instance));
        uint32_t count=0;check(vkEnumeratePhysicalDevices(r.instance,&count,nullptr));
        if(count==0||count>32)return nullptr;
        std::vector<VkPhysicalDevice> devices(count);check(vkEnumeratePhysicalDevices(r.instance,&count,devices.data()));
        VkPhysicalDevice physical{};uint32_t family=0;
        for(auto d:devices){
            VkPhysicalDeviceProperties props{};vkGetPhysicalDeviceProperties(d,&props);
            if(props.deviceType!=VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU&&props.deviceType!=VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU&&props.deviceType!=VK_PHYSICAL_DEVICE_TYPE_VIRTUAL_GPU)continue;
            if(props.limits.maxComputeWorkGroupInvocations<64||props.limits.maxComputeWorkGroupSize[0]<64||props.limits.maxComputeWorkGroupCount[0]<4096||props.limits.maxStorageBufferRange<1048576||props.limits.maxPushConstantsSize<32)continue;
            uint32_t qn=0;vkGetPhysicalDeviceQueueFamilyProperties(d,&qn,nullptr);
            if(qn==0||qn>128)continue;
            std::vector<VkQueueFamilyProperties> qs(qn);vkGetPhysicalDeviceQueueFamilyProperties(d,&qn,qs.data());
            for(uint32_t q=0;q<qn;++q)if(qs[q].queueCount&&(qs[q].queueFlags&VK_QUEUE_COMPUTE_BIT)){physical=d;family=q;break;}
            if(physical)break;
        }
        if(!physical)return nullptr;
        float priority=1.0f;
        VkDeviceQueueCreateInfo qi{VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO};
        qi.queueFamilyIndex=family;qi.queueCount=1;qi.pQueuePriorities=&priority;
        VkPhysicalDeviceFeatures enabled{};
        VkDeviceCreateInfo di{VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO};
        di.queueCreateInfoCount=1;di.pQueueCreateInfos=&qi;di.pEnabledFeatures=&enabled;
        check(vkCreateDevice(physical,&di,nullptr,&r.device));
        VkQueue queue{};vkGetDeviceQueue(r.device,family,0,&queue);
        const size_t n=static_cast<size_t>(size)*static_cast<size_t>(size),bytes=n*sizeof(uint32_t);
        VkBufferCreateInfo bi{VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO};bi.size=bytes;bi.usage=VK_BUFFER_USAGE_STORAGE_BUFFER_BIT;bi.sharingMode=VK_SHARING_MODE_EXCLUSIVE;
        check(vkCreateBuffer(r.device,&bi,nullptr,&r.buffer));
        VkMemoryRequirements req{};vkGetBufferMemoryRequirements(r.device,r.buffer,&req);
        if(req.size>4u*1024u*1024u)return nullptr;
        VkPhysicalDeviceMemoryProperties mp{};vkGetPhysicalDeviceMemoryProperties(physical,&mp);
        uint32_t mt=mp.memoryTypeCount;
        const auto flags=VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT|VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
        for(uint32_t i=0;i<mp.memoryTypeCount;++i)if((req.memoryTypeBits&(1u<<i))&&(mp.memoryTypes[i].propertyFlags&flags)==flags){mt=i;break;}
        if(mt==mp.memoryTypeCount)return nullptr;
        VkMemoryAllocateInfo ai{VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO};ai.allocationSize=req.size;ai.memoryTypeIndex=mt;
        check(vkAllocateMemory(r.device,&ai,nullptr,&r.memory));check(vkBindBufferMemory(r.device,r.buffer,r.memory,0));
        check(vkMapMemory(r.device,r.memory,0,bytes,0,&r.mapped));
        std::memset(r.mapped,0xff,bytes);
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
        struct Params { uint32_t size,iterations,julia; float cx,cy,span,re,im; };
        static_assert(sizeof(Params)==32);
        const Params params{static_cast<uint32_t>(size),static_cast<uint32_t>(iterations),julia?1u:0u,cx,cy,span,re,im};
        VkPushConstantRange pc{VK_SHADER_STAGE_COMPUTE_BIT,0,sizeof(Params)};
        VkPipelineLayoutCreateInfo pli{VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO};pli.setLayoutCount=1;pli.pSetLayouts=&r.layout;pli.pushConstantRangeCount=1;pli.pPushConstantRanges=&pc;
        check(vkCreatePipelineLayout(r.device,&pli,nullptr,&r.pipelineLayout));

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
        vkCmdPushConstants(cmd,r.pipelineLayout,VK_SHADER_STAGE_COMPUTE_BIT,0,sizeof(params),&params);
        vkCmdDispatch(cmd,static_cast<uint32_t>((n+63)/64),1,1);
        VkMemoryBarrier barrier{VK_STRUCTURE_TYPE_MEMORY_BARRIER};barrier.srcAccessMask=VK_ACCESS_SHADER_WRITE_BIT;barrier.dstAccessMask=VK_ACCESS_HOST_READ_BIT;
        vkCmdPipelineBarrier(cmd,VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,VK_PIPELINE_STAGE_HOST_BIT,0,1,&barrier,0,nullptr,0,nullptr);
        check(vkEndCommandBuffer(cmd));
        VkFenceCreateInfo fi{VK_STRUCTURE_TYPE_FENCE_CREATE_INFO};check(vkCreateFence(r.device,&fi,nullptr,&r.fence));
        VkSubmitInfo submit{VK_STRUCTURE_TYPE_SUBMIT_INFO};submit.commandBufferCount=1;submit.pCommandBuffers=&cmd;
        check(vkQueueSubmit(queue,1,&submit,r.fence));
        r.submitted=true;
        check(vkWaitForFences(r.device,1,&r.fence,VK_TRUE,10000000000ULL));
        r.submitted=false; // Successful fence proves this one-shot submission is complete.
        std::vector<jint> steps(n);std::memcpy(steps.data(),r.mapped,bytes);
        for(auto step:steps)if(step<0||step>iterations)return nullptr;
        auto out=env->NewIntArray(static_cast<jsize>(n));if(!out)return nullptr;
        env->SetIntArrayRegion(out,0,static_cast<jsize>(n),steps.data());return env->ExceptionCheck()?nullptr:out;
    }catch(...){return nullptr;}
}
