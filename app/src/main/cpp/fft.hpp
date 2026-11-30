#pragma once
#include <algorithm>
#include <cmath>
#include <cstddef>
#include <vector>

namespace pocketlab {
inline constexpr std::size_t max_fft = 16384;
inline bool valid_size(std::size_t n) noexcept {
    return n >= 2 && n <= max_fft && (n & (n-1)) == 0;
}
inline bool fft(std::vector<double>& re, std::vector<double>& im, bool inverse) {
    const std::size_t n = re.size();
    if (!valid_size(n) || im.size() != n) return false;
    for (std::size_t i=0;i<n;++i) {
        if (!std::isfinite(re[i]) || !std::isfinite(im[i]) ||
            std::abs(re[i])>1e100 || std::abs(im[i])>1e100) return false;
    }
    for (std::size_t i=1,j=0;i<n;++i) {
        std::size_t bit=n>>1;
        while (bit != 0 && (j&bit)!=0) { j^=bit; bit>>=1; }
        j^=bit;
        if (i<j) { std::swap(re[i],re[j]); std::swap(im[i],im[j]); }
    }
    constexpr double pi=3.141592653589793238462643383279502884;
    const double sign=inverse?1.0:-1.0;
    std::vector<double> c(n/2),s(n/2);
    for (std::size_t k=0;k<n/2;++k) {
        const double theta=sign*2*pi*static_cast<double>(k)/static_cast<double>(n);
        c[k]=std::cos(theta); s[k]=std::sin(theta);
    }
    for (std::size_t len=2;len<=n;len*=2) {
        const auto half=len/2, stride=n/len;
        for (std::size_t base=0;base<n;base+=len) {
            for (std::size_t j=0;j<half;++j) {
                const auto k=j*stride, u=base+j, v=u+half;
                const double r=c[k]*re[v]-s[k]*im[v], q=c[k]*im[v]+s[k]*re[v];
                re[v]=re[u]-r; im[v]=im[u]-q; re[u]+=r; im[u]+=q;
            }
        }
        if (len==n) break; // prevents overflow even if the configured bound changes
    }
    if (inverse) for (std::size_t i=0;i<n;++i) {
        re[i]/=static_cast<double>(n); im[i]/=static_cast<double>(n);
    }
    for (std::size_t i=0;i<n;++i)
        if (!std::isfinite(re[i]) || !std::isfinite(im[i])) return false;
    return true;
}
}
