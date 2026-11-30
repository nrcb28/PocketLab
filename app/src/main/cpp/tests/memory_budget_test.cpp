#include "memory_budget.hpp"
#include "fft.hpp"
#include <cassert>
#include <thread>
#include <atomic>
int main(){
    pocketlab::MemoryBudget budget;
    {
        pocketlab::MemoryBudget::Lease a(budget,400u*1024u);
        assert(a);
        budget.pressure(true);
        pocketlab::MemoryBudget::Lease b(budget,128u*1024u);
        assert(!b);
        assert(budget.stats().active==400u*1024u);
    }
    assert(budget.stats().active==0);
    budget.pressure(false);
    std::atomic<int> completed{0};
    auto worker=[&]{
        for(int i=0;i<500;++i){
            const auto n=std::size_t{1}<<(1+i%14);
            pocketlab::MemoryBudget::Lease lease(budget,n*3*sizeof(double));
            if(!lease)continue;
            std::vector<double> a(n,1.0),b(n,0.0);
            assert(pocketlab::fft(a,b,false));assert(a[0]==static_cast<double>(n));
            assert(pocketlab::fft(a,b,true));assert(std::abs(a.back()-1.0)<1e-9);
            ++completed;
        }
    };
    std::thread a(worker),b(worker),c(worker),d(worker);
    for(int i=0;i<1000;++i){budget.pressure(i%2==0);std::this_thread::yield();}
    a.join();b.join();c.join();d.join();
    const auto s=budget.stats();
    assert(s.active==0&&s.peak<=2u*1024u*1024u&&completed>0);
    assert(s.admitted==static_cast<std::uint64_t>(completed.load())+1);
}
