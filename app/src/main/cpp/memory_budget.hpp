#pragma once
#include <cstddef>
#include <mutex>
#include <algorithm>
#include <cstdint>
namespace pocketlab {
struct BudgetStats { std::size_t active,peak,limit; std::uint64_t admitted,rejected; };
class MemoryBudget {
    std::mutex mutex_;
    std::size_t active_=0,peak_=0,limit_=2u*1024u*1024u;
    std::uint64_t admitted_=0,rejected_=0;
public:
    bool acquire(std::size_t bytes) {
        std::lock_guard<std::mutex> lock(mutex_);
        if(bytes==0 || active_>limit_ || bytes>limit_-active_){++rejected_;return false;}
        active_+=bytes;peak_=std::max(peak_,active_);++admitted_;return true;
    }
    void release(std::size_t bytes) noexcept {
        std::lock_guard<std::mutex> lock(mutex_);
        active_-=bytes; // only an acquired, noncopyable Lease can release
    }
    void pressure(bool low) {
        std::lock_guard<std::mutex> lock(mutex_);
        limit_=low?512u*1024u:2u*1024u*1024u;
    }
    BudgetStats stats(){
        std::lock_guard<std::mutex> lock(mutex_);
        return {active_,peak_,limit_,admitted_,rejected_};
    }
    class Lease {
        MemoryBudget& budget_;
        std::size_t bytes_;
        bool owned_;
    public:
        Lease(MemoryBudget& budget,std::size_t bytes):budget_(budget),bytes_(bytes),owned_(budget.acquire(bytes)){}
        ~Lease(){if(owned_)budget_.release(bytes_);}
        Lease(const Lease&)=delete;
        Lease& operator=(const Lease&)=delete;
        explicit operator bool() const noexcept {return owned_;}
    };
};
}
