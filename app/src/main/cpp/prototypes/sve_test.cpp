#include <sys/auxv.h>
#include <asm/hwcap.h>
#include <cassert>
#include <cstddef>
#include <cstdio>
#include <vector>
extern "C" void pocketlab_sve_axpy(double*,const double*,std::size_t,double);
int main(){
    if(!(getauxval(AT_HWCAP)&HWCAP_SVE)){std::puts("SKIP: SVE not available");return 77;}
    for(std::size_t n=1;n<=128;++n){
        std::vector<double> a(n+2,91.0),b(n+2,3.0);
        pocketlab_sve_axpy(a.data()+1,b.data()+1,n,-2.0);
        assert(a.front()==91.0&&a.back()==91.0);
        for(std::size_t i=1;i<=n;++i)assert(a[i]==85.0);
    }
}
