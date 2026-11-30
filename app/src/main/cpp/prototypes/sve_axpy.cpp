#include <arm_sve.h>
#include <cstddef>
// Standalone SVE evaluation kernel. Not linked into production Android or Rust.
// Run only on a device with SVE enabled by the OS.
extern "C" void pocketlab_sve_axpy(double* dst,const double* src,std::size_t n,double v){
    const auto vv=svdup_f64(v);
    for(std::size_t i=0;i<n;i+=svcntd()){
        const auto pg=svwhilelt_b64(i,n);
        const auto a=svld1(pg,src+i);
        const auto b=svld1(pg,dst+i);
        svst1(pg,dst+i,svadd_x(pg,b,svmul_x(pg,a,vv)));
    }
}
