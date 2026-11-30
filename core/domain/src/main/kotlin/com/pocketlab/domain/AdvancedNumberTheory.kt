package com.pocketlab.domain

import java.math.BigInteger

/** Exact bounded integer operations. Deterministic primality for positive signed 64-bit inputs. */
object AdvancedNumberTheory {
    private val one=BigInteger.ONE
    private val zero=BigInteger.ZERO
    fun isPrime(n:Long):Boolean{
        if(n<2)return false
        for(p in longArrayOf(2,3,5,7,11,13,17,19,23,29,31,37)){
            if(n==p)return true
            if(n%p==0L)return false
        }
        val mod=BigInteger.valueOf(n)
        val minus=mod-one
        val s=minus.lowestSetBit
        val d=minus.shiftRight(s)
        for(base in longArrayOf(2,325,9375,28178,450775,9780504,1795265022)){
            val a=BigInteger.valueOf(base).mod(mod)
            if(a==zero)continue
            var x=a.modPow(d,mod)
            if(x==one||x==minus)continue
            var pass=false
            for(r in 1 until s){
                x=x.multiply(x).mod(mod)
                if(x==minus){pass=true;break}
            }
            if(!pass)return false
        }
        return true
    }
    data class Factorization(val primes:List<Long>,val remainder:Long,val complete:Boolean)
    fun factor(n:Long,budget:Int=100000):Factorization{
        require(n>=1&&budget in 1..1000000)
        var r=n;val primes=mutableListOf<Long>();var d=2L;var attempts=0
        while(r>1&&d<=r/d&&attempts<budget){
            while(r%d==0L){primes.add(d);r/=d}
            d=if(d==2L)3L else d+2L;attempts++
        }
        if(r>1&&isPrime(r)){primes.add(r);r=1}
        return Factorization(primes,r,r==1L)
    }
    data class Bezout(val gcd:BigInteger,val x:BigInteger,val y:BigInteger)
    fun bezout(a:BigInteger,b:BigInteger):Bezout{
        require(a.bitLength()<=512&&b.bitLength()<=512&&(a!=zero||b!=zero))
        var r=a.abs();var s=b.abs();var x=one;var u=zero;var y=zero;var v=one
        while(s!=zero){
            val q=r.divide(s)
            val nr=r-q*s;r=s;s=nr
            val nx=x-q*u;x=u;u=nx
            val ny=y-q*v;y=v;v=ny
        }
        return Bezout(r,if(a.signum()<0)-x else x,if(b.signum()<0)-y else y)
    }
    fun inverse(a:BigInteger,m:BigInteger):BigInteger{
        require(m>one&&m.bitLength()<=512&&a.bitLength()<=512)
        val r=bezout(a,m);require(r.gcd==one){"not invertible"};return r.x.mod(m)
    }
    data class Congruence(val residue:BigInteger,val modulus:BigInteger)
    /** Generalized CRT, supports compatible non-coprime moduli. */
    fun crt(items:List<Congruence>):Congruence{
        require(items.size in 1..16&&items.all{it.modulus>one&&it.modulus.bitLength()<=128&&it.residue.bitLength()<=512})
        var a=zero;var m=one
        for(item in items){
            val n=item.modulus;val b=item.residue.mod(n);val g=m.gcd(n);val diff=b-a
            require(diff.mod(g)==zero){"inconsistent congruences"}
            val reduced=n/g
            val k=if(reduced==one)zero else (diff/g).mod(reduced)*(m/g).modInverse(reduced)%reduced
            val next=m*reduced
            require(next.bitLength()<=2048)
            a=(a+m*k).mod(next);m=next
        }
        return Congruence(a,m)
    }
}
