#include "fft.hpp"
#include <jni.h>
#include <new>
#if defined(POCKETLAB_RUST)
extern "C" int pocketlab_rust_fft(double*,double*,std::size_t,bool) noexcept;
#endif
static jdoubleArray transform(JNIEnv* env,jdoubleArray real,jdoubleArray imaginary,jboolean inverse,bool rust) noexcept {
    if (!real || !imaginary) return nullptr;
    const jsize n=env->GetArrayLength(real);
    if (n<0 || !pocketlab::valid_size(static_cast<std::size_t>(n)) ||
        env->GetArrayLength(imaginary)!=n) return nullptr;
    try {
        thread_local std::vector<double> re,im;
        re.resize(static_cast<std::size_t>(n));im.resize(static_cast<std::size_t>(n));
        env->GetDoubleArrayRegion(real,0,n,re.data());
        if (env->ExceptionCheck()) return nullptr;
        env->GetDoubleArrayRegion(imaginary,0,n,im.data());
        if (env->ExceptionCheck()) return nullptr;
        if(rust){
#if defined(POCKETLAB_RUST)
            if(pocketlab_rust_fft(re.data(),im.data(),re.size(),inverse==JNI_TRUE)!=0)return nullptr;
#else
            return nullptr;
#endif
        }else if (!pocketlab::fft(re,im,inverse==JNI_TRUE)) return nullptr;
        // n <= 16384, so doubling cannot overflow jsize.
        jdoubleArray result=env->NewDoubleArray(n*2);
        if (!result || env->ExceptionCheck()) return nullptr;
        env->SetDoubleArrayRegion(result,0,n,re.data());
        if (env->ExceptionCheck()) return nullptr;
        env->SetDoubleArrayRegion(result,n,n,im.data());
        if (env->ExceptionCheck()) return nullptr;
        return result;
    } catch (const std::bad_alloc&) {
        return nullptr;
    } catch (...) {
        return nullptr;
    }
}

extern "C" JNIEXPORT jdoubleArray JNICALL
Java_com_pocketlab_android_NativeFft_nativeTransform(JNIEnv* env,jobject,jdoubleArray real,jdoubleArray imaginary,jboolean inverse) noexcept {
    return transform(env,real,imaginary,inverse,false);
}
extern "C" JNIEXPORT jdoubleArray JNICALL
Java_com_pocketlab_android_NativeFft_nativeRustTransform(JNIEnv* env,jobject,jdoubleArray real,jdoubleArray imaginary,jboolean inverse) noexcept {
    return transform(env,real,imaginary,inverse,true);
}
