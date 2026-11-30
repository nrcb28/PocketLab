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


#if defined(POCKETLAB_RUST)
extern "C" int pocketlab_rust_matmul(const double*,const double*,double*,std::size_t,std::size_t,std::size_t) noexcept;
extern "C" int pocketlab_rust_solve(double*,double*,std::size_t) noexcept;
#endif
// Status in element zero; data follows only on success.
static jdoubleArray linearResult(JNIEnv* env,int status,const std::vector<double>& values) {
    const jsize count=status==0?static_cast<jsize>(values.size()):0;
    jdoubleArray result=env->NewDoubleArray(count+1);
    if(!result||env->ExceptionCheck())return nullptr;
    const jdouble code=static_cast<jdouble>(status);
    env->SetDoubleArrayRegion(result,0,1,&code);
    if(!env->ExceptionCheck()&&count>0)env->SetDoubleArrayRegion(result,1,count,values.data());
    return env->ExceptionCheck()?nullptr:result;
}
extern "C" JNIEXPORT jdoubleArray JNICALL
Java_com_pocketlab_android_NativeLinearAlgebra_nativeOperation(JNIEnv* env,jobject,jdoubleArray left,jdoubleArray right,jint m,jint k,jint n,jboolean solve) noexcept {
#if defined(POCKETLAB_RUST)
    if(!left||!right||m<1||m>128||k<1||k>128||n<1||n>128)return nullptr;
    if(solve==JNI_TRUE&&(m!=k||n!=1))return nullptr;
    if(env->GetArrayLength(left)!=m*k||env->GetArrayLength(right)!=k*n)return nullptr;
    try{
        std::vector<double> a(static_cast<std::size_t>(m*k));
        std::vector<double> b(static_cast<std::size_t>(k*n));
        env->GetDoubleArrayRegion(left,0,m*k,a.data());
        if(env->ExceptionCheck())return nullptr;
        env->GetDoubleArrayRegion(right,0,k*n,b.data());
        if(env->ExceptionCheck())return nullptr;
        if(solve==JNI_TRUE){
            const int status=pocketlab_rust_solve(a.data(),b.data(),static_cast<std::size_t>(m));
            return linearResult(env,status,b);
        }
        std::vector<double> out(static_cast<std::size_t>(m*n));
        const int status=pocketlab_rust_matmul(a.data(),b.data(),out.data(),static_cast<std::size_t>(m),static_cast<std::size_t>(k),static_cast<std::size_t>(n));
        return linearResult(env,status,out);
    }catch(...){return nullptr;}
#else
    (void)env;(void)left;(void)right;(void)m;(void)k;(void)n;(void)solve;
    return nullptr;
#endif
}
