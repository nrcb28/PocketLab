#pragma once
#include <array>
#include <cstddef>
#include <memory>
#include <mutex>
#include <utility>
namespace pocketlab {
// Fixed-capacity, 64-byte-aligned buffers, exclusively owned by a lease.
// At most one idle block is retained; no thread-local storage.
class ScratchPool {
public:
    static constexpr std::size_t capacity=16384;
    struct alignas(64) Block {
        alignas(64) std::array<double,capacity> a;
        alignas(64) std::array<double,capacity> b;
        alignas(64) std::array<double,capacity> c;
    };
    static_assert(sizeof(Block)==3*capacity*sizeof(double));
    struct Stats {std::size_t idleBytes,allocations,reuses;};
private:
    std::mutex mutex_;
    std::unique_ptr<Block> idle_;
    bool low_=false;
    std::size_t allocations_=0,reuses_=0;
    std::unique_ptr<Block> take(){
        {
            std::lock_guard<std::mutex> lock(mutex_);
            if(idle_){++reuses_;return std::move(idle_);}
        }
        // Value initialization avoids exposing uninitialized values to Rust slices.
        auto p=std::make_unique<Block>();
        {std::lock_guard<std::mutex> lock(mutex_);++allocations_;}
        return p;
    }
    void put(std::unique_ptr<Block> p) noexcept {
        std::lock_guard<std::mutex> lock(mutex_);
        if(!low_&&!idle_)idle_=std::move(p);
    }
public:
    class Lease {
        ScratchPool& owner_;
        std::unique_ptr<Block> block_;
    public:
        Lease(ScratchPool& owner,bool enabled):owner_(owner),block_(enabled?owner.take():nullptr){}
        ~Lease(){if(block_)owner_.put(std::move(block_));}
        Lease(const Lease&)=delete;
        Lease& operator=(const Lease&)=delete;
        Block* get() const noexcept{return block_.get();}
    };
    void pressure(bool low){
        std::lock_guard<std::mutex> lock(mutex_);
        low_=low;
        if(low_)idle_.reset();
    }
    Stats stats(){
        std::lock_guard<std::mutex> lock(mutex_);
        return {idle_?sizeof(Block):0,allocations_,reuses_};
    }
};
}
