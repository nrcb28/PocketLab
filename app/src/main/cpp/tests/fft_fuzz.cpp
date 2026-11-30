#include "fft.hpp"
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <limits>
extern "C" int LLVMFuzzerTestOneInput(const std::uint8_t* data,std::size_t size) {
    if(size<2)return 0;
    const auto n=std::size_t{1}<<(1+(data[0]%10));
    std::vector<double> re(n),im(n);
    for(std::size_t i=0;i<n;++i){
        re[i]=(static_cast<int>(data[(i+2)%size])-128)/16.0;
        im[i]=(static_cast<int>(data[(i+3)%size])-128)/16.0;
    }
    const auto a=re,b=im;
    if(data[1]%7==0){im.pop_back();if(pocketlab::fft(re,im,false))std::abort();return 0;}
    if(data[1]%7==1){re[0]=std::numeric_limits<double>::quiet_NaN();if(pocketlab::fft(re,im,false))std::abort();return 0;}
    if(!pocketlab::fft(re,im,false)||!pocketlab::fft(re,im,true))std::abort();
    for(std::size_t i=0;i<n;++i)if(std::abs(a[i]-re[i])>1e-8||std::abs(b[i]-im[i])>1e-8)std::abort();
    return 0;
}
