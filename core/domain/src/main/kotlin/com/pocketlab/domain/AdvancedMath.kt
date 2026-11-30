package com.pocketlab.domain

import kotlin.math.*

/** Bounded, offline expression evaluator. No reflection, scripting, network or file access. */
object AdvancedMath {
    data class Z(val re:Double,val im:Double=0.0){
        init{require(re.isFinite()&&im.isFinite())}
        operator fun plus(b:Z)=Z(re+b.re,im+b.im)
        operator fun minus(b:Z)=Z(re-b.re,im-b.im)
        operator fun unaryMinus()=Z(-re,-im)
        operator fun times(b:Z)=Z(re*b.re-im*b.im,re*b.im+im*b.re)
        operator fun div(b:Z):Z{
            require(b.re!=0.0||b.im!=0.0)
            val s=max(abs(b.re),abs(b.im))
            val c=b.re/s;val d=b.im/s;val q=c*c+d*d
            return Z((re/s*c+im/s*d)/q,(im/s*c-re/s*d)/q)
        }
        fun real():Double{require(abs(im)<=1e-10*max(1.0,abs(re)));return re}
        fun log():Z=Z(ln(hypot(re,im)),atan2(if(im==0.0)0.0 else im,re))
        fun exp():Z{val r=exp(re);return Z(r*cos(im),r*sin(im))}
        fun pow(b:Z):Z{
            if(b.im==0.0&&b.re==0.0){require(re!=0.0||im!=0.0);return Z(1.0)}
            if(re==0.0&&im==0.0){require(b.im==0.0&&b.re>0);return Z(0.0)}
            if(im==0.0&&b.im==0.0&&(re>0||b.re%1.0==0.0))return Z(re.pow(b.re))
            return (log()*b).exp()
        }
        fun sin()=Z(sin(re)*cosh(im),cos(re)*sinh(im))
        fun cos()=Z(cos(re)*cosh(im),-sin(re)*sinh(im))
    }
    private sealed interface Node{fun eval(x:Double):Z}
    private data class Literal(val n:Z):Node{override fun eval(x:Double)=n}
    private data class Variable(val second:Boolean=false):Node{override fun eval(x:Double)=Z(if(second)secondVariable.get() else x)}
    private val secondVariable=ThreadLocal.withInitial{0.0}
    private data class Neg(val a:Node):Node{override fun eval(x:Double)=-a.eval(x)}
    private data class Binary(val op:Char,val a:Node,val b:Node):Node{
        override fun eval(x:Double):Z{val l=a.eval(x);val r=b.eval(x);return when(op){'+'->l+r;'-'->l-r;'*'->l*r;'/'->l/r;'^'->l.pow(r);else->error("operator")}}
    }
    private data class Call(val name:String,val a:Node):Node{
        override fun eval(x:Double):Z{
            val z=a.eval(x)
            return when(name){
                "sin"->z.sin();"cos"->z.cos();"tan"->z.sin()/z.cos()
                "exp"->z.exp();"ln"->z.log();"log"->z.log()/Z(ln(10.0))
                "sqrt"->z.pow(Z(.5));"abs"->Z(hypot(z.re,z.im));"arg"->{require(z.re!=0.0||z.im!=0.0);Z(atan2(z.im,z.re))}
                "re"->Z(z.re);"im"->Z(z.im);"conj"->Z(z.re,-z.im)
                "asin"->Z(asin(z.real()));"acos"->Z(acos(z.real()));"atan"->Z(atan(z.real()))
                "floor"->Z(floor(z.real()));"ceil"->Z(ceil(z.real()))
                "fact"->{val v=z.real();require(v in 0.0..170.0&&v%1.0==0.0);Z((2..v.toInt()).fold(1.0){acc,n->acc*n})}
                else->error("function")
            }
        }
    }
    class Expression private constructor(private val evaluate:(Double)->Z){
        fun complex(x:Double=0.0):Z{require(x.isFinite());return evaluate(x)}
        fun real(x:Double):Double=complex(x).real()
        fun real(x:Double,y:Double):Double{require(y.isFinite());val old=secondVariable.get();return try{secondVariable.set(y);real(x)}finally{secondVariable.set(old)}}
        companion object{fun parse(source:String):Expression{
            val node=Parser(source).parse();return Expression{node.eval(it)}
        }}
    }
    private class Parser(source:String){
        private val s=source.replace('−','-').replace('×','*').replace('÷','/').replace("π","pi").lowercase(java.util.Locale.ROOT)
        private var p=0;private var nodes=0
        init{require(s.length in 1..240)}
        fun parse():Node{val n=expr(0);skip();require(p==s.length);return n}
        private fun skip(){while(p<s.length&&s[p].isWhitespace())p++}
        private fun take(c:Char):Boolean{skip();if(p<s.length&&s[p]==c){p++;return true};return false}
        private fun add(n:Node):Node{require(++nodes<=160);return n}
        private fun expr(depth:Int):Node{
            require(depth<=32);var n=product(depth+1)
            while(true)n=when{take('+')->add(Binary('+',n,product(depth+1)));take('-')->add(Binary('-',n,product(depth+1)));else->return n}
        }
        private fun product(depth:Int):Node{
            var n=unary(depth+1)
            while(true)n=when{take('*')->add(Binary('*',n,unary(depth+1)));take('/')->add(Binary('/',n,unary(depth+1)));else->return n}
        }
        private fun unary(depth:Int):Node{
            require(depth<=64)
            if(take('+'))return unary(depth+1)
            if(take('-'))return add(Neg(unary(depth+1)))
            val n=atom(depth+1)
            return if(take('^'))add(Binary('^',n,unary(depth+1)))else n
        }
        private fun atom(depth:Int):Node{
            skip();require(p<s.length)
            if(take('(')){val n=expr(depth+1);require(take(')'));return n}
            val start=p
            if(s[p].isDigit()||s[p]=='.'){
                while(p<s.length&&(s[p].isDigit()||s[p]=='.'))p++
                if(p<s.length&&s[p]=='e'){
                    p++;if(p<s.length&&s[p] in "+-")p++
                    while(p<s.length&&s[p].isDigit())p++
                }
                return add(Literal(Z(s.substring(start,p).toDouble())))
            }
            require(s[p] in 'a'..'z')
            while(p<s.length&&s[p] in 'a'..'z')p++
            val name=s.substring(start,p)
            return when(name){
                "x"->add(Variable());"y"->add(Variable(true));"pi"->add(Literal(Z(PI)));"e"->add(Literal(Z(E)));"i"->add(Literal(Z(0.0,1.0)))
                else->{require(name in setOf("sin","cos","tan","exp","ln","log","sqrt","abs","arg","re","im","conj","asin","acos","atan","floor","ceil","fact"));require(take('('));val a=expr(depth+1);require(take(')'));add(Call(name,a))}
            }
        }
    }
    data class Point(val x:Double,val y:Double?)
    fun plot(f:Expression,a:Double,b:Double,n:Int=401):List<Point>{
        require(a.isFinite()&&b.isFinite()&&a<b&&abs(a)<=1e6&&abs(b)<=1e6&&n in 2..2001)
        return List(n){i->val x=a+(b-a)*i/(n-1);Point(x,runCatching{f.real(x)}.getOrNull()?.takeIf{it.isFinite()})}
    }
    fun derivative(f:Expression,x:Double):Double{
        require(x.isFinite()&&abs(x)<=1e6)
        val h=1e-5*max(1.0,abs(x));val a=f.real(x-h);val b=f.real(x+h);val c=f.real(x)
        val left=(c-a)/h;val right=(b-c)/h
        require(abs(left-right)<=1e-2*max(1.0,max(abs(left),abs(right)))){"non-smooth"}
        return ((b-a)/(2*h)).also{require(it.isFinite())}
    }
    data class Integral(val value:Double,val difference:Double)
    fun integrate(f:Expression,a:Double,b:Double):Integral{
        require(a.isFinite()&&b.isFinite()&&abs(a)<=1e6&&abs(b)<=1e6)
        fun simpson(n:Int):Double{val h=(b-a)/n;var sum=f.real(a)+f.real(b)
            for(i in 1 until n)sum+=(if(i%2==0)2 else 4)*f.real(a+i*h)
            return (sum*h/3).also{require(it.isFinite())}
        }
        val coarse=simpson(512);val fine=simpson(1024)
        return Integral(fine,abs(fine-coarse)/15)
    }
    fun root(f:Expression,a:Double,b:Double):Double{
        require(a.isFinite()&&b.isFinite()&&a<b&&abs(a)<=1e6&&abs(b)<=1e6)
        var lo=a;var hi=b;var fl=f.real(lo);val fh=f.real(hi)
        if(abs(fl)<=1e-10)return lo
        if(abs(fh)<=1e-10)return hi
        require(fl.sign!=fh.sign)
        repeat(100){val m=lo+(hi-lo)/2;val fm=f.real(m)
            if(abs(fm)<=1e-9)return m
            if(m==lo||m==hi)return@repeat
            if(fm.sign==fl.sign){lo=m;fl=fm}else hi=m
        }
        val x=lo+(hi-lo)/2;require(abs(f.real(x))<=1e-7){"not a verified root"};return x
    }
}
