#include "fft.hpp"
#include <cassert>
#include <cmath>
#include <limits>
#include <thread>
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
    assert(!pocketlab::fft(re,re,false));
    auto worker=[]{
        for(int pass=0;pass<4;++pass){
            for(std::size_t n=2;n<=pocketlab::max_fft;n*=2){
                std::vector<double> x(n,0),y(n,0);x[n/2]=1;
                assert(pocketlab::fft(x,y,false));
                assert(pocketlab::fft(x,y,true));
                for(std::size_t i=0;i<n;++i){
                    assert(std::abs(x[i]-(i==n/2?1.0:0.0))<1e-9);
                    assert(std::abs(y[i])<1e-9);
                }
            }
        }
    };
    std::thread t1(worker),t2(worker);t1.join();t2.join();
}
