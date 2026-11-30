#pragma once
#include <cstddef>
// Every declared count must match the shape. Caller owns live initialized buffers;
// Rust cannot validate the actual allocation behind an arbitrary raw pointer.
extern "C" int pocketlab_rust_fft(double*,std::size_t,double*,std::size_t,bool) noexcept;
extern "C" int pocketlab_rust_matmul(const double*,std::size_t,const double*,std::size_t,double*,std::size_t,std::size_t,std::size_t,std::size_t) noexcept;
extern "C" int pocketlab_rust_solve(double*,std::size_t,double*,std::size_t,std::size_t) noexcept;
#include <cstdint>
extern "C" int pocketlab_rust_csr(const std::int32_t*,std::size_t,const std::int32_t*,std::size_t,const double*,std::size_t,const double*,std::size_t,double*,std::size_t) noexcept;

extern "C" int pocketlab_rust_photo_contrast(std::uint32_t*,std::size_t) noexcept;
