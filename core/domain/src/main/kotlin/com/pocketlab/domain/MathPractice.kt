package com.pocketlab.domain

import kotlin.random.Random
import java.math.BigDecimal
import java.math.BigInteger

/** Deterministic, bounded offline exercises. No generative model or network required. */
object MathPractice {
    enum class Topic { ARITHMETIC, FRACTIONS, LINEAR, QUADRATIC, DERIVATIVE, INTEGRAL, MATRIX, PROBABILITY, LIMIT, TAYLOR, SYSTEM, GRAPH, SERIES, VECTOR }
    enum class Level { BASIC, INTERMEDIATE, ADVANCED }
    enum class Verdict { CORRECT, INCORRECT, INVALID }
    data class Rational private constructor(val numerator: BigInteger, val denominator: BigInteger) {
        override fun toString() = if (denominator == BigInteger.ONE) numerator.toString() else "$numerator/$denominator"
        companion object {
            fun of(n: BigInteger, d: BigInteger): Rational {
                require(d.signum()!=0)
                val gcd=n.gcd(d)
                val sign=if(d.signum()<0) BigInteger.valueOf(-1) else BigInteger.ONE
                return Rational(n.divide(gcd).multiply(sign),d.divide(gcd).multiply(sign))
            }
            fun of(n: Long,d: Long=1): Rational=of(BigInteger.valueOf(n),BigInteger.valueOf(d))
            fun parse(raw:String): Rational? {
                val s=raw.trim().replace('−','-').replace(',','.')
                if(s.length !in 1..96)return null
                return try {
                    if(s.contains('/')){
                        val parts=s.split('/')
                        if(parts.size!=2||parts.any{!it.trim().matches(Regex("[+-]?[0-9]{1,40}"))})return null
                        of(parts[0].trim().toBigInteger(),parts[1].trim().toBigInteger())
                    }else{
                        if(!s.matches(Regex("[+-]?(?:[0-9]{1,40}(?:\\.[0-9]{0,40})?|\\.[0-9]{1,40})")))return null
                        val decimal=BigDecimal(s)
                        of(decimal.unscaledValue(),BigInteger.TEN.pow(decimal.scale()))
                    }
                }catch(e:IllegalArgumentException){null}catch(e:ArithmeticException){null}
            }
        }
    }
    data class LineGraph(val slope:Long,val intercept:Long,val target:Long)
    data class Exercise(val topic:Topic,val expression:String,val hint:String,val steps:List<String>,val answer:Rational,val graph:LineGraph?=null)
    data class ExamQuestion(val exercise:Exercise,val seed:Long)
    fun exam(topics:Set<Topic>,level:Level,count:Int,seed:Long):List<ExamQuestion>{
        require(topics.isNotEmpty()&&count in 5..20)
        val random=Random(seed)
        val ordered=Topic.entries.filter{it in topics}
        var cycle=emptyList<Topic>()
        return List(count){i->
            if(i%ordered.size==0)cycle=ordered.shuffled(random)
            val nextSeed=random.nextLong()
            ExamQuestion(generate(cycle[i%ordered.size],level,nextSeed),nextSeed)
        }
    }
    fun check(exercise:Exercise,input:String):Verdict{
        val candidate=Rational.parse(input)?:return Verdict.INVALID
        return if(candidate==exercise.answer)Verdict.CORRECT else Verdict.INCORRECT
    }
    fun generate(topic:Topic,level:Level,seed:Long):Exercise {
        val r=Random(seed)
        val max=when(level){Level.BASIC->5;Level.INTERMEDIATE->12;Level.ADVANCED->25}
        fun pos()=r.nextInt(1,max+1).toLong()
        fun signed()=r.nextInt(-max,max+1).toLong()
        fun ex(q:String,h:String,s:List<String>,n:Long,d:Long=1)=Exercise(topic,q,h,s,Rational.of(n,d))
        return when(topic){
            Topic.ARITHMETIC->{
                val a=signed();val b=pos();val c=signed()
                ex("($a) + $b × ($c)","$b × ($c)",listOf("$b × ($c) = ${b*c}","($a) + (${b*c}) = ${a+b*c}"),a+b*c)
            }
            Topic.FRACTIONS->{
                val a=signed();val b=pos()+1;val c=signed();val d=pos()+1
                ex("$a/$b + $c/$d","$b × $d = ${b*d}",listOf("($a × $d + $c × $b)/($b × $d)","${a*d+c*b}/${b*d} = ${Rational.of(a*d+c*b,b*d)}"),a*d+c*b,b*d)
            }
            Topic.LINEAR->{
                val a=pos();val x=signed();val b=signed();val c=a*x+b
                ex("${a}x + ($b) = $c","$a x = $c − ($b)",listOf("$a x = ${c-b}","x = ${c-b}/$a = $x"),x)
            }
            Topic.QUADRATIC->{
                val x=pos();val y= -pos();val b=-(x+y);val c=x*y
                ex("x² + ($b)x + ($c) = 0, x > 0","Δ = ($b)² − 4 × ($c)",listOf("Δ = ${b*b-4*c}","x = (−($b) ± ${x-y})/2","x > 0 ⇒ x = $x"),x)
            }
            Topic.DERIVATIVE->{
                val a=pos();val b=signed();val c=signed();val x=signed()
                ex("f(x) = ${a}x² + ($b)x + ($c); f′($x) = ?","f′(x) = ${2*a}x + ($b)",listOf("f′($x) = ${2*a} × ($x) + ($b)","= ${2*a*x+b}"),2*a*x+b)
            }
            Topic.INTEGRAL->{
                val a=pos();val b=signed();val k=pos()
                ex("∫₀^$k (${a}x + ($b)) dx","F(x) = $a x²/2 + ($b)x",listOf("F($k) − F(0) = $a × $k²/2 + ($b) × $k","= ${Rational.of(a*k*k+2*b*k,2)}"),a*k*k+2*b*k,2)
            }
            Topic.MATRIX->{
                val a=signed();val b=signed();val c=signed();val d=signed()
                ex("det([[$a, $b], [$c, $d]])","det(A) = ad − bc",listOf("($a) × ($d) − ($b) × ($c)","= ${a*d-b*c}"),a*d-b*c)
            }
            Topic.PROBABILITY->{
                val a=pos();val b=pos()
                ex("P(A) = $a/($a + $b)","$a + $b = ${a+b}",listOf("P(A) = $a/${a+b}","= ${Rational.of(a,a+b)}"),a,a+b)
            }
            Topic.LIMIT->{
                val a=signed();val b=signed()
                ex("lim (x → $a)  [(x − ($a))(x + ($b))]/(x − ($a))","x ≠ $a ⇒ x + ($b)",listOf("((x − ($a))(x + ($b)))/(x − ($a)) = x + ($b)","lim (x → $a) (x + ($b)) = ${a+b}"),a+b)
            }
            Topic.TAYLOR->{
                val degree=when(level){Level.BASIC->2;Level.INTERMEDIATE->3;Level.ADVANCED->5}
                val a=pos();val factorial=(1..degree).fold(1L){p,n->p*n}
                val power=(1..degree).fold(1L){p,_->p*a}
                ex("f(x) = exp(${a}x); [x^$degree] P$degree(x), x₀ = 0","f⁽ⁿ⁾(0)/n! = aⁿ/n!",listOf("f⁽$degree⁾(0) = $a^$degree = $power","$power/$degree! = ${Rational.of(power,factorial)}"),power,factorial)
            }
            Topic.SYSTEM->{
                val x=signed();val y=signed();val a=pos();val b=a+pos()
                val c=a*x+y;val d=b*x+y
                ex("${a}x + y = $c\n${b}x + y = $d\nx = ?","(${b} − ${a})x = $d − ($c)",listOf("${b-a}x = ${d-c}","x = ${d-c}/${b-a} = $x","y = $c − $a × ($x) = $y"),x)
            }
            Topic.GRAPH->{
                val a=pos();val b=signed();val x=signed()
                ex("f(x) = ${a}x + ($b); f($x) = ?","f($x) = $a × ($x) + ($b)",listOf("f($x) = ${a*x} + ($b)","= ${a*x+b}"),a*x+b).copy(graph=LineGraph(a,b,x))
            }
            Topic.SERIES->{
                val a=signed();val d=pos();val n=pos()+2
                ex("a₁ = $a; d = $d; S$n = ?","Sₙ = n(2a₁ + (n−1)d)/2",listOf("a$n = $a + (${n-1}) × $d = ${a+(n-1)*d}","S$n = $n × ($a + ${a+(n-1)*d})/2 = ${Rational.of(n*(2*a+(n-1)*d),2)}"),n*(2*a+(n-1)*d),2)
            }
            Topic.VECTOR->{
                val a=signed();val b=signed();val c=signed();val d=signed()
                ex("u = ($a, $b); v = ($c, $d); u · v = ?","u · v = u₁v₁ + u₂v₂",listOf("($a) × ($c) + ($b) × ($d)","${a*c} + (${b*d}) = ${a*c+b*d}"),a*c+b*d)
            }
        }
    }
}
