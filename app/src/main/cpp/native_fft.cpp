#include "fft.hpp"
#include <jni.h>
#include <new>
#include "memory_budget.hpp"
#include "scratch_pool.hpp"
static pocketlab::ScratchPool scratchPool;
static pocketlab::MemoryBudget mathBudget;
#if defined(POCKETLAB_RUST)
#include "rust_math_abi.hpp"
#endif
static jboolean transform(JNIEnv* env,jdoubleArray real,jdoubleArray imaginary,jdoubleArray outRe,jdoubleArray outIm,jboolean inverse,bool rust) noexcept {
    if (!real || !imaginary || !outRe || !outIm || env->IsSameObject(outRe,outIm) || env->IsSameObject(real,outRe) || env->IsSameObject(real,outIm) || env->IsSameObject(imaginary,outRe) || env->IsSameObject(imaginary,outIm)) return JNI_FALSE;
    const jsize n=env->GetArrayLength(real);
    if (n<0 || !pocketlab::valid_size(static_cast<std::size_t>(n)) ||
        env->GetArrayLength(imaginary)!=n || env->GetArrayLength(outRe)!=n || env->GetArrayLength(outIm)!=n) return JNI_FALSE;
    try {
        pocketlab::MemoryBudget::Lease lease(mathBudget,static_cast<std::size_t>(n)*sizeof(double)*(rust?2u:3u));
        if(!lease)return JNI_FALSE;
        // Per-call ownership; no retained native heap on arbitrary JVM threads.
        std::vector<double> re(static_cast<std::size_t>(n)),im(static_cast<std::size_t>(n));
        env->GetDoubleArrayRegion(real,0,n,re.data());
        if (env->ExceptionCheck()) return JNI_FALSE;
        env->GetDoubleArrayRegion(imaginary,0,n,im.data());
        if (env->ExceptionCheck()) return JNI_FALSE;
        if(rust){
#if defined(POCKETLAB_RUST)
            if(pocketlab_rust_fft(re.data(),re.size(),im.data(),im.size(),inverse==JNI_TRUE)!=0)return JNI_FALSE;
#else
            return JNI_FALSE;
#endif
        }else if (!pocketlab::fft(re,im,inverse==JNI_TRUE)) return JNI_FALSE;
        env->SetDoubleArrayRegion(outRe,0,n,re.data());
        if(env->ExceptionCheck())return JNI_FALSE;
        env->SetDoubleArrayRegion(outIm,0,n,im.data());
        return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
    } catch (const std::bad_alloc&) {
        return JNI_FALSE;
    } catch (...) {
        return JNI_FALSE;
    }
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_pocketlab_android_NativeFft_nativeTransform(JNIEnv* env,jobject,jdoubleArray real,jdoubleArray imaginary,jdoubleArray outRe,jdoubleArray outIm,jboolean inverse) noexcept {
    return transform(env,real,imaginary,outRe,outIm,inverse,false);
}
extern "C" JNIEXPORT jboolean JNICALL
Java_com_pocketlab_android_NativeFft_nativeRustTransform(JNIEnv* env,jobject,jdoubleArray real,jdoubleArray imaginary,jdoubleArray outRe,jdoubleArray outIm,jboolean inverse) noexcept {
    return transform(env,real,imaginary,outRe,outIm,inverse,true);
}


// Status in element zero; data follows only on success.
static jdoubleArray linearResult(JNIEnv* env,int status,const double* values,std::size_t size) {
    if(size>128u*128u || status<0 || status>3) return nullptr;
    const jsize count=status==0?static_cast<jsize>(size):0;
    jdoubleArray result=env->NewDoubleArray(count+1);
    if(!result||env->ExceptionCheck())return nullptr;
    const jdouble code=static_cast<jdouble>(status);
    env->SetDoubleArrayRegion(result,0,1,&code);
    if(!env->ExceptionCheck()&&count>0)env->SetDoubleArrayRegion(result,1,count,values);
    return env->ExceptionCheck()?nullptr:result;
}
extern "C" JNIEXPORT jdoubleArray JNICALL
Java_com_pocketlab_android_NativeLinearAlgebra_nativeOperation(JNIEnv* env,jobject,jdoubleArray left,jdoubleArray right,jint m,jint k,jint n,jboolean solve) noexcept {
#if defined(POCKETLAB_RUST)
    if(!left||!right||m<1||m>128||k<1||k>128||n<1||n>128)return nullptr;
    if(solve==JNI_TRUE&&(m!=k||n!=1))return nullptr;
    if(env->GetArrayLength(left)!=m*k||env->GetArrayLength(right)!=k*n)return nullptr;
    try{
        const auto count=static_cast<std::size_t>(m*k+k*n+(solve==JNI_TRUE?0:m*n));
        const bool pooled=count>=16384u;
        pocketlab::MemoryBudget::Lease lease(mathBudget,pooled?sizeof(pocketlab::ScratchPool::Block):count*sizeof(double));
        if(!lease)return nullptr;
        pocketlab::ScratchPool::Lease scratch(scratchPool,pooled);
        auto* block=scratch.get();
        const auto al=static_cast<std::size_t>(m*k),bl=static_cast<std::size_t>(k*n),ol=static_cast<std::size_t>(m*n);
        std::vector<double> av(pooled?0:al),bv(pooled?0:bl);
        double* a=pooled?block->a.data():av.data();
        double* b=pooled?block->b.data():bv.data();
        env->GetDoubleArrayRegion(left,0,m*k,a);
        if(env->ExceptionCheck())return nullptr;
        env->GetDoubleArrayRegion(right,0,k*n,b);
        if(env->ExceptionCheck())return nullptr;
        if(solve==JNI_TRUE){
            const int status=pocketlab_rust_solve(a,al,b,bl,static_cast<std::size_t>(m));
            return linearResult(env,status,b,bl);
        }
        std::vector<double> ov(pooled?0:ol);
        double* out=pooled?block->c.data():ov.data();
        const int status=pocketlab_rust_matmul(a,al,b,bl,out,ol,static_cast<std::size_t>(m),static_cast<std::size_t>(k),static_cast<std::size_t>(n));
        return linearResult(env,status,out,ol);
    }catch(...){return nullptr;}
#else
    (void)env;(void)left;(void)right;(void)m;(void)k;(void)n;(void)solve;
    return nullptr;
#endif
}

extern "C" JNIEXPORT void JNICALL
Java_com_pocketlab_android_NativeMemoryMonitor_nativeSetPressure(JNIEnv*,jobject,jboolean low) noexcept {
    mathBudget.pressure(low==JNI_TRUE);
    scratchPool.pressure(low==JNI_TRUE);
}
extern "C" JNIEXPORT jlongArray JNICALL
Java_com_pocketlab_android_NativeMemoryMonitor_nativeStats(JNIEnv* env,jobject) noexcept {
    const auto s=mathBudget.stats();
    const jlong values[5]={static_cast<jlong>(s.active),static_cast<jlong>(s.peak),static_cast<jlong>(s.limit),static_cast<jlong>(s.admitted),static_cast<jlong>(s.rejected)};
    auto result=env->NewLongArray(5);
    if(!result||env->ExceptionCheck())return nullptr;
    env->SetLongArrayRegion(result,0,5,values);
    return env->ExceptionCheck()?nullptr:result;
}

extern "C" JNIEXPORT jlongArray JNICALL
Java_com_pocketlab_android_NativeMemoryMonitor_nativePoolStats(JNIEnv* env,jobject) noexcept {
    const auto s=scratchPool.stats();
    const jlong values[3]={static_cast<jlong>(s.idleBytes),static_cast<jlong>(s.allocations),static_cast<jlong>(s.reuses)};
    auto result=env->NewLongArray(3);
    if(!result||env->ExceptionCheck())return nullptr;
    env->SetLongArrayRegion(result,0,3,values);
    return env->ExceptionCheck()?nullptr:result;
}

extern "C" JNIEXPORT jdoubleArray JNICALL
Java_com_pocketlab_android_NativeSparseMath_nativeMultiply(JNIEnv* env,jobject,jintArray offsets,jintArray indices,jdoubleArray values,jdoubleArray x) noexcept {
#if defined(POCKETLAB_RUST)
    if(!offsets||!indices||!values||!x)return nullptr;
    const auto ol=env->GetArrayLength(offsets),il=env->GetArrayLength(indices),vl=env->GetArrayLength(values),xl=env->GetArrayLength(x);
    if(ol<2||ol>1000001||il<0||il>1000000||il!=vl||xl<1||xl>1000000)return nullptr;
    const auto yl=ol-1;
    const auto bytes=(static_cast<std::size_t>(ol)+static_cast<std::size_t>(il))*sizeof(jint)+(static_cast<std::size_t>(vl)+static_cast<std::size_t>(xl)+static_cast<std::size_t>(yl))*sizeof(double);
    try{
        pocketlab::MemoryBudget::Lease lease(mathBudget,bytes);
        if(!lease)return nullptr;
        static_assert(sizeof(jint)==sizeof(std::int32_t));
        std::vector<jint> o(static_cast<std::size_t>(ol)),i(static_cast<std::size_t>(il));
        std::vector<double> a(static_cast<std::size_t>(vl)),v(static_cast<std::size_t>(xl)),y(static_cast<std::size_t>(yl));
        env->GetIntArrayRegion(offsets,0,ol,o.data());if(env->ExceptionCheck())return nullptr;
        if(il){env->GetIntArrayRegion(indices,0,il,i.data());if(env->ExceptionCheck())return nullptr;}
        if(vl){env->GetDoubleArrayRegion(values,0,vl,a.data());if(env->ExceptionCheck())return nullptr;}
        env->GetDoubleArrayRegion(x,0,xl,v.data());if(env->ExceptionCheck())return nullptr;
        if(pocketlab_rust_csr(o.data(),o.size(),i.data(),i.size(),a.data(),a.size(),v.data(),v.size(),y.data(),y.size())!=0)return nullptr;
        auto out=env->NewDoubleArray(yl);if(!out||env->ExceptionCheck())return nullptr;
        env->SetDoubleArrayRegion(out,0,yl,y.data());return env->ExceptionCheck()?nullptr:out;
    }catch(...){return nullptr;}
#else
    (void)env;(void)offsets;(void)indices;(void)values;(void)x;return nullptr;
#endif
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_pocketlab_android_PhotoContrast_nativeStretch(JNIEnv* env,jobject,jintArray pixels) noexcept {
#if defined(POCKETLAB_RUST)
    if(!pixels)return JNI_FALSE;
    const auto n=env->GetArrayLength(pixels);
    if(n<1||n>262144)return JNI_FALSE;
    try{
        const auto count=static_cast<std::size_t>(n);
        pocketlab::MemoryBudget::Lease lease(mathBudget,count*sizeof(jint));
        if(!lease)return JNI_FALSE;
        std::vector<jint> data(count);
        env->GetIntArrayRegion(pixels,0,n,data.data());if(env->ExceptionCheck())return JNI_FALSE;
        static_assert(sizeof(jint)==sizeof(std::uint32_t));
        if(pocketlab_rust_photo_contrast(reinterpret_cast<std::uint32_t*>(data.data()),count)!=0)return JNI_FALSE;
        env->SetIntArrayRegion(pixels,0,n,data.data());return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
    }catch(...){return JNI_FALSE;}
#else
    (void)env;(void)pixels;return JNI_FALSE;
#endif
}
