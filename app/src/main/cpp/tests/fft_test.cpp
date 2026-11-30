#include "fft.hpp"
#include <cassert>
#include <cmath>
#include <limits>
int main() {
    std::vector<double> a(64),b(64,0);
    for (std::size_t i=0;i<a.size();++i) a[i]=std::sin(static_cast<double>(i)*.2);
    const auto expected=a;
    assert(pocketlab::fft(a,b,false));
    assert(pocketlab::fft(a,b,true));
    for(std::size_t i=0;i<a.size();++i) {
        assert(std::abs(a[i]-expected[i])<1e-10);
        assert(std::abs(b[i])<1e-10);
    }
    std::vector<double> re{1,2,3}, im(3,0);
    assert(!pocketlab::fft(re,im,false));
    re={1,std::numeric_limits<double>::infinity(),1,1}; im.resize(4);
    assert(!pocketlab::fft(re,im,false));
    re.assign(16384,1);im.assign(16384,0);
    assert(pocketlab::fft(re,im,false));assert(std::abs(re[0]-16384)<1e-8);
    assert(pocketlab::fft(re,im,true));assert(std::abs(re.back()-1)<1e-8);
    re.assign(4,1);im.resize(2);assert(!pocketlab::fft(re,im,false));
}
