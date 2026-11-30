#include "scratch_pool.hpp"
#include <cassert>
#include <cstdint>
#include <thread>
#include <atomic>
int main(){
    pocketlab::ScratchPool p;
    {
        pocketlab::ScratchPool::Lease a(p,true);
        assert(a.get());
        assert(reinterpret_cast<std::uintptr_t>(a.get()->a.data())%64==0);
        assert(reinterpret_cast<std::uintptr_t>(a.get()->b.data())%64==0);
        assert(reinterpret_cast<std::uintptr_t>(a.get()->c.data())%64==0);
        a.get()->a[0]=42;
    }
    assert(p.stats().idleBytes==sizeof(pocketlab::ScratchPool::Block));
    {
        pocketlab::ScratchPool::Lease a(p,true),b(p,true);
        assert(a.get()!=b.get());assert(a.get()->a[0]==42);
    }
    assert(p.stats().reuses==1);
    p.pressure(true);assert(p.stats().idleBytes==0);
    {pocketlab::ScratchPool::Lease a(p,true);assert(a.get());}
    assert(p.stats().idleBytes==0);
    p.pressure(false);
    auto worker=[&]{for(int i=0;i<200;++i){
        pocketlab::ScratchPool::Lease a(p,true);
        a.get()->a.fill(static_cast<double>(i));
        std::this_thread::yield();
        assert(a.get()->a.front()==i&&a.get()->a.back()==i);
    }};
    std::thread a(worker),b(worker),c(worker);
    for(int i=0;i<200;++i)p.pressure(i%2==0);
    a.join();b.join();c.join();
    p.pressure(true);assert(p.stats().idleBytes==0);
}
