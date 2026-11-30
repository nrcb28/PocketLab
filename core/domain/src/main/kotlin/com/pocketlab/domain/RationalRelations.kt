package com.pocketlab.domain

import java.math.BigInteger

/** Exact real sign charts for rational expressions with rational critical points.
 * Unsupported irrational/higher-degree factors are rejected rather than approximated. */
object RationalRelations {
    private val zero=SymbolicPolynomial.Q.ZERO
    private val one=SymbolicPolynomial.Q.ONE
    private fun compare(a:SymbolicPolynomial.Q,b:SymbolicPolynomial.Q)=(a.n*b.d).compareTo(b.n*a.d)
    private fun sqrt(n:BigInteger):BigInteger?{
        if(n.signum()<0)return null
        if(n.signum()==0)return n
        var x=BigInteger.ONE.shiftLeft((n.bitLength()+1)/2)
        repeat(4096){
            val next=(x+n/x).shiftRight(1)
            if(next>=x)return x.takeIf{it*it==n}
            x=next
        }
        error("square root budget")
    }
    private fun roots(source:SymbolicPolynomial.P,check:()->Unit):List<SymbolicPolynomial.Q>{
        var p=source;val result=mutableListOf<SymbolicPolynomial.Q>()
        while(p.coefficients.size>3){
            check()
            val root=(-32..32).asSequence().map{SymbolicPolynomial.Q.of(it.toLong())}.firstOrNull{p.value(it)==zero}
                ?:throw IllegalArgumentException("unsupported polynomial factor")
            result.add(root);p=p.divide(SymbolicPolynomial.P.of(listOf(-root,one))).quotient
        }
        val c=p.coefficients
        if(c.size==2)result.add(-c[0]/c[1])
        if(c.size==3){
            val delta=c[1]*c[1]-SymbolicPolynomial.Q.of(4)*c[2]*c[0]
            if(delta.n.signum()>=0){
                val n=sqrt(delta.n)?:throw IllegalArgumentException("irrational critical point")
                val d=sqrt(delta.d)?:throw IllegalArgumentException("irrational critical point")
                val s=SymbolicPolynomial.Q.make(n,d);val den=SymbolicPolynomial.Q.of(2)*c[2]
                result.add((-c[1]+s)/den);result.add((-c[1]-s)/den)
            }
        }
        return result.distinct()
    }
    data class Result(val normalized:String,val exclusions:List<String>,val solution:String,val steps:List<String>)
    fun solve(source:String,check:()->Unit={}):Result{
        require(source.length in 1..1024)
        val text=source.replace("≤","<=").replace("≥",">=").replace("≠","!=")
        val matches=Regex("<=|>=|!=|=|<|>").findAll(text).toList()
        require(matches.size==1)
        val op=matches.single();val left=text.substring(0,op.range.first);val right=text.substring(op.range.last+1)
        require(left.isNotBlank()&&right.isNotBlank())
        val reduced=AdvancedMath.simplifyRational("($left)-($right)")
        val a=AdvancedMath.exactPolynomial(reduced.numerator)
        val b=AdvancedMath.exactPolynomial(reduced.denominator)
        val domain=reduced.exclusions.map(AdvancedMath::exactPolynomial)
        val forbidden=(roots(b,check)+domain.flatMap{roots(it,check)}).toSet()
        val numeratorZero=a.coefficients.size==1&&a.coefficients[0]==zero
        val points=(forbidden+if(numeratorZero)emptyList()else roots(a,check)).sortedWith(Comparator(::compare))
        require(points.size<=128)
        fun accept(q:SymbolicPolynomial.Q):Boolean{
            if(q in forbidden)return false
            val sign=a.value(q).n.signum()*b.value(q).n.signum()
            return when(op.value){"="->sign==0;"!="->sign!=0;"<"->sign<0;">"->sign>0;"<="->sign<=0;">="->sign>=0;else->false}
        }
        val pieces=mutableListOf<String>();val steps=mutableListOf(reduced.expression+" "+op.value+" 0")
        steps.add("Excluded: "+forbidden.sortedWith(Comparator(::compare)).joinToString(", ").ifEmpty{"∅"})
        // Alternating open intervals and individual boundary points. Merge adjacent accepted cells.
        val cells=BooleanArray(2*points.size+1)
        for(i in 0..points.size){
            check()
            val l=points.getOrNull(i-1);val r=points.getOrNull(i)
            val sample=when{l==null&&r==null->zero;l==null->r!!-one;r==null->l+one;else->(l+r)/SymbolicPolynomial.Q.of(2)}
            cells[2*i]=accept(sample)
            if(r!=null)cells[2*i+1]=accept(r)
            steps.add("("+ (l?.toString()?:"−∞")+", "+(r?.toString()?:"+∞")+") : "+if(cells[2*i])"✓" else "×")
        }
        var i=0
        while(i<cells.size){
            if(!cells[i]){i++;continue}
            val start=i;while(i+1<cells.size&&cells[i+1])i++
            val end=i
            if(start==end&&start%2==1)pieces.add("{"+points[start/2]+"}")
            else {
                val l=if(start==0)"−∞" else points[(start-1)/2].toString()
                val r=if(end==cells.lastIndex)"+∞" else points[end/2].toString()
                pieces.add((if(start%2==1)"[" else "(")+l+", "+r+(if(end%2==1)"]" else ")"))
            }
            i++
        }
        return Result(reduced.expression,reduced.exclusions,pieces.joinToString(" ∪ ").ifEmpty{"∅"},steps)
    }
}
