package com.pocketlab.domain

import java.math.BigInteger

/** Exact sign evaluation with rational and isolated quadratic irrational boundaries.
 * Intersections are evaluated on a shared partition, never by sampling a floating-point root. */
object RationalRelations {
    private val zero=SymbolicPolynomial.Q.ZERO
    private val one=SymbolicPolynomial.Q.ONE
    private val two=SymbolicPolynomial.Q.of(2)
    private fun compare(a:SymbolicPolynomial.Q,b:SymbolicPolynomial.Q)=(a.n*b.d).compareTo(b.n*a.d)
    private fun floorSqrt(n:BigInteger):BigInteger{
        require(n.signum()>=0)
        if(n.signum()==0)return n
        var x=BigInteger.ONE.shiftLeft((n.bitLength()+1)/2)
        repeat(4096){val next=(x+n/x).shiftRight(1);if(next>=x)return x;x=next}
        error("square root budget")
    }
    private data class Point(val key:String,val label:String,val lo:SymbolicPolynomial.Q,val hi:SymbolicPolynomial.Q)
    private fun rational(q:SymbolicPolynomial.Q)=Point("R:$q",q.toString(),q,q)
    private fun roots(source:SymbolicPolynomial.P,check:()->Unit):List<Point>{
        var p=source;val result=mutableListOf<Point>()
        while(p.coefficients.size>3){
            check()
            val root=(-32..32).asSequence().map{SymbolicPolynomial.Q.of(it.toLong())}.firstOrNull{p.value(it)==zero}
                ?:throw IllegalArgumentException("unsupported polynomial factor")
            result.add(rational(root));p=p.divide(SymbolicPolynomial.P.of(listOf(-root,one))).quotient
        }
        val c=p.coefficients
        if(c.size==2)result.add(rational(-c[0]/c[1]))
        if(c.size==3){
            // Monic normalization gives identical keys for the same irrational roots.
            val b=c[1]/c[2];val a=c[0]/c[2];val delta=b*b-SymbolicPolynomial.Q.of(4)*a
            if(delta.n.signum()>=0){
                val n=floorSqrt(delta.n);val d=floorSqrt(delta.d)
                if(n*n==delta.n&&d*d==delta.d){
                    val s=SymbolicPolynomial.Q.make(n,d)
                    result.add(rational((-b-s)/two));result.add(rational((-b+s)/two))
                }else{
                    val scale=BigInteger.ONE.shiftLeft(160)
                    val lower=floorSqrt(delta.n*scale*scale/delta.d)
                    val l=SymbolicPolynomial.Q.make(lower,scale);val h=SymbolicPolynomial.Q.make(lower+BigInteger.ONE,scale)
                    result.add(Point("Q:$a:$b:-","("+(-b)+" − √("+delta+"))/2",(-b-h)/two,(-b-l)/two))
                    result.add(Point("Q:$a:$b:+","("+(-b)+" + √("+delta+"))/2",(-b+l)/two,(-b+h)/two))
                }
            }
        }
        return result.distinctBy{it.key}
    }
    data class Result(val normalized:String,val exclusions:List<String>,val solution:String,val steps:List<String>)
    private data class Relation(val expression:String,val op:String,val a:SymbolicPolynomial.P,val b:SymbolicPolynomial.P,val exclusions:List<String>,val forbidden:List<Point>,val zeros:List<Point>,val identicallyZero:Boolean)
    private fun parse(source:String,check:()->Unit):Relation{
        require(source.length in 1..1024)
        val text=source.replace("≤","<=").replace("≥",">=").replace("≠","!=")
        val matches=Regex("<=|>=|!=|=|<|>").findAll(text).toList();require(matches.size==1)
        val op=matches.single();val left=text.substring(0,op.range.first);val right=text.substring(op.range.last+1)
        require(left.isNotBlank()&&right.isNotBlank())
        val reduced=AdvancedMath.simplifyRational("($left)-($right)")
        val a=AdvancedMath.exactPolynomial(reduced.numerator);val b=AdvancedMath.exactPolynomial(reduced.denominator)
        val forbidden=(roots(b,check)+reduced.exclusions.flatMap{roots(AdvancedMath.exactPolynomial(it),check)}).distinctBy{it.key}
        val z=a.coefficients.size==1&&a.coefficients[0]==zero
        return Relation(reduced.expression,op.value,a,b,reduced.exclusions,forbidden,if(z)emptyList()else roots(a,check),z)
    }
    private fun accepts(op:String,sign:Int)=when(op){"="->sign==0;"!="->sign!=0;"<"->sign<0;">"->sign>0;"<="->sign<=0;">="->sign>=0;else->false}
    fun solve(source:String,check:()->Unit={}):Result{
        val lines=source.lines().filter{it.isNotBlank()};require(lines.size in 1..12)
        val relations=lines.map{parse(it,check)}
        val points=relations.flatMap{it.forbidden+it.zeros}.distinctBy{it.key}.sortedWith(Comparator{a,b->compare(a.lo,b.lo)})
        require(points.size<=128)
        for(i in 0 until points.lastIndex)require(compare(points[i].hi,points[i+1].lo)<0){"critical points too close to isolate"}
        fun sign(r:Relation,q:SymbolicPolynomial.Q)=r.a.value(q).n.signum()*r.b.value(q).n.signum()
        val cells=BooleanArray(2*points.size+1)
        val steps=relations.map{it.expression+" "+it.op+" 0"}.toMutableList()
        val forbidden=relations.flatMap{it.forbidden}.distinctBy{it.key}
        steps.add("Excluded: "+forbidden.joinToString(", "){it.label}.ifEmpty{"∅"})
        for(i in 0..points.size){
            check();val l=points.getOrNull(i-1);val r=points.getOrNull(i)
            val sample=when{l==null&&r==null->zero;l==null->r!!.lo-one;r==null->l.hi+one;else->(l.hi+r.lo)/two}
            cells[2*i]=relations.all{accepts(it.op,sign(it,sample))}
            if(r!=null)cells[2*i+1]=relations.all{rel->
                if(rel.forbidden.any{it.key==r.key})false
                else if(rel.identicallyZero||rel.zeros.any{it.key==r.key})accepts(rel.op,0)
                else accepts(rel.op,sign(rel,r.lo))
            }
            steps.add("("+(l?.label?:"−∞")+", "+(r?.label?:"+∞")+") : "+if(cells[2*i])"✓" else "×")
        }
        val pieces=mutableListOf<String>();var i=0
        while(i<cells.size){
            if(!cells[i]){i++;continue}
            val start=i;while(i+1<cells.size&&cells[i+1])i++
            val end=i
            if(start==end&&start%2==1)pieces.add("{"+points[start/2].label+"}")
            else {
                val l=if(start==0)"−∞" else points[(start-1)/2].label
                val r=if(end==cells.lastIndex)"+∞" else points[end/2].label
                pieces.add((if(start%2==1)"[" else "(")+l+", "+r+(if(end%2==1)"]" else ")"))
            }
            i++
        }
        return Result(relations.joinToString("; "){it.expression},relations.flatMap{it.exclusions},pieces.joinToString(" ∪ ").ifEmpty{"∅"},steps)
    }
}
