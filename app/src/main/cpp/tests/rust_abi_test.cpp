#include "rust_math_abi.hpp"
#include <cassert>
#include <cmath>
#include <cstddef>
#include <limits>
#include <thread>
#include <vector>

static void exercise() {
    for(std::size_t n=2;n<=16384;n*=2) {
        std::vector<double> re(n+2,91.0),im(n+2,-91.0);
        for(std::size_t i=0;i<n;++i){re[i+1]=std::sin(static_cast<double>(i)*.13);im[i+1]=0.0;}
        const auto expected=re;
        assert(pocketlab_rust_fft(re.data()+1,n,im.data()+1,n,false)==0);
        assert(pocketlab_rust_fft(re.data()+1,n,im.data()+1,n,true)==0);
        for(std::size_t i=1;i<=n;++i){assert(std::abs(re[i]-expected[i])<1e-9);assert(std::abs(im[i])<1e-9);}
        assert(re.front()==91.0&&re.back()==91.0&&im.front()==-91.0&&im.back()==-91.0);
    }
    for(std::size_t n=1;n<=128;++n) {
        std::vector<double> a(n,2),b(n,3),out(n+2,42);
        if(n>1) assert(pocketlab_rust_matmul(a.data(),n,b.data(),n,out.data()+1,n,1,1,n)==1);
        // Valid 1 x 1 times 1 x n; output canaries must survive.
        assert(pocketlab_rust_matmul(a.data(),1,b.data(),n,out.data()+1,n,1,1,n)==0);
        assert(out.front()==42&&out.back()==42);
        for(std::size_t j=1;j<=n;++j) assert(out[j]==6);
    }
}
int main() {
    double a[8]={1,2,3,4,5,6,7,8};
    double b[4]={1,0,0,1};
    double out[4]={17,17,17,17};
    assert(pocketlab_rust_fft(a,4,a+1,4,false)==1);
    assert(pocketlab_rust_fft(a,4,b,2,false)==1);
    assert(pocketlab_rust_fft(nullptr,4,b,4,false)==1);
    assert(pocketlab_rust_matmul(a,3,b,4,out,4,2,2,2)==1);
    assert(pocketlab_rust_matmul(a,4,b,4,out,3,2,2,2)==1);
    assert(pocketlab_rust_matmul(a,4,b,4,a+1,4,2,2,2)==1);
    assert(pocketlab_rust_matmul(a,4,b,4,out,4,std::numeric_limits<std::size_t>::max(),2,2)==1);
    assert(pocketlab_rust_solve(a,4,a+3,2,2)==1);
    assert(out[0]==17&&out[3]==17&&a[0]==1&&a[7]==8);
    assert(pocketlab_rust_solve(b,4,a,2,2)==0);
    assert(a[0]==1&&a[1]==2);
    std::thread first(exercise),second(exercise);
    first.join();second.join();
}
