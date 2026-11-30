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
            // Normalize numerator and denominator separately, then restore their exponent.
            val ascale=max(abs(re),abs(im));if(ascale==0.0)return Z(0.0)
            val bscale=max(abs(b.re),abs(b.im))
            val ae=Math.getExponent(ascale);val be=Math.getExponent(bscale)
            val a=Math.scalb(re,-ae);val t=Math.scalb(im,-ae)
            val c=Math.scalb(b.re,-be);val d=Math.scalb(b.im,-be);val q=c*c+d*d
            return Z(Math.scalb((a*c+t*d)/q,ae-be),Math.scalb((t*c-a*d)/q,ae-be))
        }
        fun real():Double{require(abs(im)<=1e-10*max(1.0,abs(re)));return re}
        fun log():Z{
            val m=max(abs(re),abs(im));require(m>0.0)
            return Z(ln(m)+ln(hypot(re/m,im/m)),atan2(if(im==0.0)0.0 else im,re))
        }
        fun sqrt():Z{
            if(re==0.0&&im==0.0)return Z(0.0)
            val m=max(abs(re),abs(im));val a=re/m;val b=im/m
            val t=kotlin.math.sqrt(m)*kotlin.math.sqrt((hypot(a,b)+abs(a))/2)
            return if(re>=0)Z(t,im/(2*t))else Z(abs(im)/(2*t),if(im<0)-t else t)
        }
        fun conjugate()=Z(re,-im)
        fun sinh()=Z(kotlin.math.sinh(re)*cos(im),kotlin.math.cosh(re)*sin(im))
        fun cosh()=Z(kotlin.math.cosh(re)*cos(im),kotlin.math.sinh(re)*sin(im))
        fun tan():Z{
            if(abs(im)>20){
                val e=kotlin.math.exp(-2*abs(im));val c=cos(re);val s=sin(re);val den=1+2*(c*c-s*s)*e+e*e
                return Z(4*s*c*e/den,im.sign*(1-e*e)/den)
            }
            return sin()/cos()
        }
        fun tanh():Z{
            if(abs(re)>20){
                val e=kotlin.math.exp(-2*abs(re));val c=cos(im);val s=sin(im);val den=1+2*(c*c-s*s)*e+e*e
                return Z(re.sign*(1-e*e)/den,4*s*c*e/den)
            }
            return sinh()/cosh()
        }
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
    private sealed interface Node{fun eval(x:Z,y:Z):Z;fun eval(x:Double):Z=eval(Z(x),Z(0.0))}
    private data class Literal(val n:Z,val token:String?=null):Node{override fun eval(x:Z,y:Z)=n}
    private data class Variable(val second:Boolean=false):Node{override fun eval(x:Z,y:Z)=if(second)y else x}
    private data class Neg(val a:Node):Node{override fun eval(x:Z,y:Z)=-a.eval(x,y)}
    private data class Binary(val op:Char,val a:Node,val b:Node):Node{
        override fun eval(x:Z,y:Z):Z{val l=a.eval(x,y);val r=b.eval(x,y);return when(op){'+'->l+r;'-'->l-r;'*'->l*r;'/'->l/r;'^'->l.pow(r);else->error("operator")}}
    }
    private data class Call(val name:String,val a:Node):Node{
        override fun eval(x:Z,y:Z):Z{
            val z=a.eval(x,y)
            return when(name){
                "sin"->z.sin();"cos"->z.cos();"tan"->z.tan(); "sinh"->z.sinh();"cosh"->z.cosh();"tanh"->z.tanh()
                "exp"->z.exp();"ln"->z.log();"log"->z.log()/Z(ln(10.0))
                "sqrt"->z.sqrt();"abs"->Z(hypot(z.re,z.im));"arg"->{require(z.re!=0.0||z.im!=0.0);Z(atan2(z.im,z.re))}
                "re"->Z(z.re);"im"->Z(z.im);"conj"->Z(z.re,-z.im)
                "asin"->Z(asin(z.real()));"acos"->Z(acos(z.real()));"atan"->Z(atan(z.real()))
                "floor"->Z(floor(z.real()));"ceil"->Z(ceil(z.real()))
                "fact"->{val v=z.real();require(v in 0.0..170.0&&v%1.0==0.0);Z((2..v.toInt()).fold(1.0){acc,n->acc*n})}
                else->error("function")
            }
        }
    }
    class Expression private constructor(private val evaluate:(Z,Z)->Z){
        fun complex(x:Double=0.0):Z=complexAt(Z(x))
        fun complexAt(x:Z,y:Z=Z(0.0)):Z=evaluate(x,y)
        fun real(x:Double):Double=complex(x).real()
        fun real(x:Double,y:Double):Double=complexAt(Z(x),Z(y)).real()
        companion object{fun parse(source:String):Expression{
            val node=Parser(source).parse();return Expression{ x,y->node.eval(x,y) }
        }}
    }
    /** Exact polynomial AST conversion; rejects variable denominators and non-polynomial calls. */
    fun exactPolynomial(source:String):SymbolicPolynomial.P{
        val zero=SymbolicPolynomial.Q.ZERO;val one=SymbolicPolynomial.Q.ONE
        fun c(q:SymbolicPolynomial.Q)=SymbolicPolynomial.P.of(listOf(q))
        fun number(n:Literal):SymbolicPolynomial.Q{
            require(n.n.im==0.0&&n.token!=null&&n.token !in setOf("pi","e"))
            val v=java.math.BigDecimal(n.token).stripTrailingZeros()
            require(v.scale() in -128..128)
            val ten=java.math.BigInteger.TEN
            return if(v.scale()>=0)SymbolicPolynomial.Q.make(v.unscaledValue(),ten.pow(v.scale()))
            else SymbolicPolynomial.Q.make(v.unscaledValue()*ten.pow(-v.scale()),java.math.BigInteger.ONE)
        }
        fun eval(n:Node):SymbolicPolynomial.P=when(n){
            is Literal->c(number(n))
            is Variable->{require(!n.second);SymbolicPolynomial.P.of(listOf(zero,one))}
            is Neg->c(-one)*eval(n.a)
            is Call->throw IllegalArgumentException("non-polynomial")
            is Binary->{
                val a=eval(n.a);val b=eval(n.b)
                when(n.op){
                    '+'->a+b;'-'->a-b;'*'->a*b
                    '/'->{require(b.coefficients.size==1&&b.coefficients[0]!=zero);SymbolicPolynomial.P.of(a.coefficients.map{it/b.coefficients[0]})}
                    '^'->{
                        require(b.coefficients.size==1)
                        val q=b.coefficients[0];require(q.d==java.math.BigInteger.ONE&&q.n.bitLength()<=5)
                        val k=q.n.toInt();require(k in 1..16 || (k==0&&a.coefficients.size==1&&a.coefficients[0]!=zero))
                        var result=c(one);repeat(k){result=result*a};result
                    }
                    else->error("operator")
                }
            }
        }
        return eval(Parser(source).parse())
    }
    fun freeVariables(source:String):Set<Char>{
        val variables=mutableSetOf<Char>()
        fun visit(n:Node){
            when(n){
                is Literal->Unit
                is Variable->{variables.add(if(n.second)'y' else 'x')}
                is Neg->visit(n.a)
                is Binary->{visit(n.a);visit(n.b)}
                is Call->visit(n.a)
            }
        }
        visit(Parser(source).parse())
        return variables
    }
    private class Parser(source:String){
        private val s=source.replace('−','-').replace('×','*').replace('÷','/').replace("π","pi").lowercase(java.util.Locale.ROOT)
        private var p=0;private var nodes=0
        init{require(s.length in 1..4096)}
        fun parse():Node{val n=expr(0);skip();require(p==s.length);return n}
        private fun skip(){while(p<s.length&&s[p].isWhitespace())p++}
        private fun take(c:Char):Boolean{skip();if(p<s.length&&s[p]==c){p++;return true};return false}
        private fun add(n:Node):Node{require(++nodes<=1024);return n}
        private fun expr(depth:Int):Node{
            require(depth<=96);var n=product(depth+1)
            while(true)n=when{take('+')->add(Binary('+',n,product(depth+1)));take('-')->add(Binary('-',n,product(depth+1)));else->return n}
        }
        private fun product(depth:Int):Node{
            var n=unary(depth+1)
            while(true)n=when{
                take('*')->add(Binary('*',n,unary(depth+1)))
                take('/')->add(Binary('/',n,unary(depth+1)))
                implicitFactor()->add(Binary('*',n,unary(depth+1)))
                else->return n
            }
        }
        private fun implicitFactor():Boolean{
            skip();return p<s.length&&(s[p]=='('||s[p] in 'a'..'z')
        }
        private fun unary(depth:Int):Node{
            require(depth<=128)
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
                if(p<s.length&&s[p]=='e'&&p+1<s.length&&(s[p+1].isDigit()||(s[p+1] in "+-"&&p+2<s.length&&s[p+2].isDigit()))){
                    p++;if(p<s.length&&s[p] in "+-")p++
                    while(p<s.length&&s[p].isDigit())p++
                }
                val token=s.substring(start,p)
                return add(Literal(Z(token.toDouble()),token))
            }
            require(s[p] in 'a'..'z')
            while(p<s.length&&s[p] in 'a'..'z')p++
            val name=s.substring(start,p)
            return when(name){
                "x"->add(Variable());"y"->add(Variable(true));"pi"->add(Literal(Z(PI),"pi"));"e"->add(Literal(Z(E),"e"));"i"->add(Literal(Z(0.0,1.0)))
                else->{require(name in setOf("sin","cos","tan","exp","ln","log","sqrt","abs","arg","re","im","conj","asin","acos","atan","floor","ceil","fact","sinh","cosh","tanh"));require(take('('));val a=expr(depth+1);require(take(')'));add(Call(name,a))}
            }
        }
    }

    data class SymbolicResult(val expression:String,val steps:List<String>)
    private fun Node.literal():Double?=when(this){is Literal->n.takeIf{it.im==0.0}?.re;is Neg->a.literal()?.let{-it};else->null}
    private fun Node.constant():Boolean=when(this){is Literal->true;is Variable->false;is Neg->a.constant();is Binary->a.constant()&&b.constant();is Call->a.constant()}
    private fun Node.render(allowSecond:Boolean=false):String=when(this){
        is Literal->{require(n.im==0.0);token?:n.re.toString()}
        is Variable->{require(allowSecond||!second);if(second)"y" else "x"}
        is Neg->"(-"+a.render(allowSecond)+")"
        is Binary->"("+a.render(allowSecond)+op+b.render(allowSecond)+")"
        is Call->name+"("+a.render(allowSecond)+")"
    }
    private fun combine(op:Char,a:String,b:String):String{
        val out=when{
            op=='+'&&a=="0"->b;op=='+'&&b=="0"->a
            op=='-'&&b=="0"->a
            op=='*'&&(a=="0"||b=="0")->"0"
            op=='*'&&a=="1"->b;op=='*'&&b=="1"->a
            op=='/'&&b=="1"->a
            op=='^'&&b=="1"->a
            else->"($a$op$b)"
        }
        require(out.length<=8000);return out
    }
    fun symbolicDerivative(source:String):SymbolicResult=symbolicPartial(source,'x',false)
    fun symbolicPartial(source:String,variable:Char,allowSecond:Boolean=true):SymbolicResult{
        require(variable=='x'||variable=='y')
        require(allowSecond||variable=='x')
        val root=Parser(source).parse();val steps=mutableListOf<String>()
        fun diff(n:Node):String{
            val a:String;val b:String
            val out=when(n){
                is Literal->{require(n.n.im==0.0);"0"}
                is Variable->{require(allowSecond||!n.second);if(n.second==(variable=='y'))"1" else "0"}
                is Neg->"(-"+diff(n.a)+")"
                is Binary->{a=n.a.render(allowSecond);b=n.b.render(allowSecond);val da=diff(n.a);val db=diff(n.b)
                    when(n.op){
                        '+'->combine('+',da,db);'-'->combine('-',da,db)
                        '*'->combine('+',combine('*',da,b),combine('*',a,db))
                        '/'->combine('/',combine('-',combine('*',da,b),combine('*',a,db)),combine('^',b,"2"))
                        '^'->{val p=n.b.literal();if(p==null)combine('*',combine('^',a,b),combine('+',combine('*',db,"ln($a)"),combine('*',b,combine('/',da,a)))) else if(p==0.0)"0" else if(p==1.0)da else combine('*',combine('*',p.toString(),combine('^',a,(p-1).toString())),da)}
                        else->error("operator")
                    }
                }
                is Call->{a=n.a.render(allowSecond);val outer=when(n.name){
                    "sin"->"cos($a)";"cos"->"(-sin($a))";"tan"->"(1/(cos($a)^2))";"exp"->"exp($a)";"ln"->"(1/$a)";"log"->"(1/($a*ln(10)))";"sqrt"->"(1/(2*sqrt($a)))"
                    "asin"->"(1/sqrt(1-$a^2))";"acos"->"(-1/sqrt(1-$a^2))";"atan"->"(1/(1+$a^2))";"sinh"->"cosh($a)";"cosh"->"sinh($a)";"tanh"->"(1/(cosh($a)^2))"
                    else->error("unsupported symbolic function")
                };combine('*',outer,diff(n.a))}
            }
            require(out.length<=8000&&steps.size<160)
            steps.add("d/d"+variable+" "+n.render(allowSecond)+" = "+out)
            return out
        }
        val result=diff(root);return SymbolicResult(result,steps.takeLast(30))
    }
    /** Elementary primitives, on real intervals where the original expression and primitive are defined. */
    fun symbolicIntegral(source:String):SymbolicResult{
        val root=Parser(source).parse();val steps=mutableListOf<String>()
        fun isX(n:Node)=n is Variable&&!n.second
        fun affine(n:Node):Pair<Double,Double>?{
            if(n.constant())return runCatching{0.0 to n.eval(0.0).real()}.getOrNull()
            return when(n){
                is Variable->if(n.second)null else 1.0 to 0.0
                is Neg->affine(n.a)?.let{-it.first to -it.second}
                is Binary->{
                    val l=affine(n.a)?:return null;val r=affine(n.b)?:return null
                    when(n.op){
                        '+'->(l.first+r.first) to (l.second+r.second)
                        '-'->(l.first-r.first) to (l.second-r.second)
                        '*'->when{l.first==0.0->(l.second*r.first) to (l.second*r.second);r.first==0.0->(r.second*l.first) to (r.second*l.second);else->null}
                        '/'->if(r.first==0.0&&r.second!=0.0)(l.first/r.second) to (l.second/r.second)else null
                        else->null
                    }
                }
                else->null
            }
        }
        // Recognize a bounded polynomial factor times an affine exponential or trig function.
        fun parts(p:Node,f:Node):String?{
            if(f !is Call||f.name !in setOf("exp","sin","cos"))return null
            val slope=affine(f.a)?.first?:return null
            if(!slope.isFinite()||slope==0.0)return null
            val degree=when{
                isX(p)->1
                p is Binary&&p.op=='^'&&isX(p.a)->{
                    val d=p.b.literal()?:return null
                    if(d !in 1.0..12.0||d%1!=0.0)return null
                    d.toInt()
                }
                else->return null
            }
            val arg=f.a.render()
            var result="0";var coefficient=1.0
            // Repeated integration by parts: sum (-1)^j P^(j) G_(j+1).
            for(j in 0..degree){
                coefficient/=slope
                if(j>0)coefficient*=-(degree-j+1)
                require(coefficient.isFinite())
                val g=when(f.name){
                    "exp"->"exp($arg)"
                    "sin"->listOf("(-cos($arg))","(-sin($arg))","cos($arg)","sin($arg)")[j%4]
                    else->listOf("sin($arg)","(-cos($arg))","(-sin($arg))","cos($arg)")[j%4]
                }
                val power=degree-j
                val term=combine('*',coefficient.toString(),combine('*',when(power){0->"1";1->"x";else->"(x^$power)"},g))
                result=combine('+',result,term)
            }
            steps.add("integration by parts: "+p.render()+"*"+f.render()+" = "+result)
            return result
        }
        fun integrate(n:Node):String{
            val out=when(n){
                is Literal->{require(n.n.im==0.0);combine('*',n.render(),"x")}
                is Variable->{require(!n.second);"(x^2/2)"}
                is Neg->"(-"+integrate(n.a)+")"
                is Binary->when(n.op){
                    '+','-'->combine(n.op,integrate(n.a),integrate(n.b))
                    '*'->when{n.a.constant()->combine('*',n.a.render(),integrate(n.b));n.b.constant()->combine('*',n.b.render(),integrate(n.a));else->parts(n.a,n.b)?:parts(n.b,n.a)?:error("unsupported integral")}
                    '/'->when{n.b.constant()->{require(n.b.eval(0.0).real()!=0.0);combine('/',integrate(n.a),n.b.render())};n.a.constant()&&affine(n.b)?.first?.let{it.isFinite()&&it!=0.0}==true->{
                        val slope=requireNotNull(affine(n.b)).first
                        combine('/',combine('*',n.a.render(),"ln(abs("+n.b.render()+"))"),slope.toString())
                    };else->error("unsupported integral")}
                    '^'->{
                        val slope=affine(n.a)?.first?:throw IllegalArgumentException("non-affine power")
                        require(slope.isFinite()&&slope!=0.0)
                        val p=n.b.literal()?:error("power");require(p.isFinite()&&abs(p)<=1e6)
                        val arg=n.a.render()
                        val primitive=if(p== -1.0)"ln(abs($arg))" else "(($arg)^("+(p+1)+")/("+(p+1)+"))"
                        combine('/',primitive,slope.toString())
                    }
                    else->error("operator")
                }
                is Call->{
                    val slope=affine(n.a)?.first?:throw IllegalArgumentException("non-affine argument")
                    require(slope.isFinite()&&slope!=0.0)
                    val a=n.a.render()
                    val primitive=when(n.name){
                        "sin"->"(-cos($a))";"cos"->"sin($a)";"exp"->"exp($a)";"ln"->"($a*ln($a)-$a)";"log"->"(($a*ln($a)-$a)/ln(10))";"sqrt"->"(2*($a)^1.5/3)";"tan"->"(-ln(abs(cos($a))))";"sinh"->"cosh($a)";"cosh"->"sinh($a)";"tanh"->"ln(cosh($a))";"atan"->"($a*atan($a)-ln(1+($a)^2)/2)";else->error("unsupported integral")
                    }
                    combine('/',primitive,if(slope==1.0)"1" else slope.toString())
                }
            }
            require(out.length<=8000&&steps.size<160);steps.add("integral "+n.render()+" = "+out);return out
        }
        val result=integrate(root);return SymbolicResult(result,steps.takeLast(30))
    }


    /** Exact truncated power series at a rational center, for expressions with rational coefficients.
     * Elementary function expansion points are restricted to values with rational known coefficients.
     */
    fun exactTaylor(source:String,center:SymbolicPolynomial.Q,degree:Int):List<SymbolicPolynomial.Q>{
        require(degree in 0..16)
        val q0=SymbolicPolynomial.Q.ZERO;val q1=SymbolicPolynomial.Q.ONE
        fun q(v:Int)=SymbolicPolynomial.Q.of(v.toLong())
        fun constant(v:SymbolicPolynomial.Q)=List(degree+1){if(it==0)v else q0}
        fun add(a:List<SymbolicPolynomial.Q>,b:List<SymbolicPolynomial.Q>)=a.zip(b){x,y->x+y}
        fun scale(a:List<SymbolicPolynomial.Q>,v:SymbolicPolynomial.Q)=a.map{it*v}
        fun mul(a:List<SymbolicPolynomial.Q>,b:List<SymbolicPolynomial.Q>)=List(degree+1){k->(0..k).fold(q0){s,i->s+a[i]*b[k-i]}}
        fun inverse(a:List<SymbolicPolynomial.Q>):List<SymbolicPolynomial.Q>{
            require(a[0]!=q0){"series denominator vanishes"}
            val result=mutableListOf(q1/a[0])
            for(k in 1..degree)result.add(-((1..k).fold(q0){s,i->s+a[i]*result[k-i]})/a[0])
            return result
        }
        fun power(a:List<SymbolicPolynomial.Q>,n:Int):List<SymbolicPolynomial.Q>{
            require(n in -32..32)
            val base=if(n<0)inverse(a)else a
            var result=constant(q1)
            repeat(abs(n)){result=mul(result,base)}
            return result
        }
        fun exactLiteral(n:Literal):SymbolicPolynomial.Q{
            require(n.n.im==0.0&&n.token!=null&&n.token !in setOf("pi","e"))
            val v=java.math.BigDecimal(n.token).stripTrailingZeros()
            require(abs(v.scale())<=128)
            return if(v.scale()>=0)SymbolicPolynomial.Q.make(v.unscaledValue(),java.math.BigInteger.TEN.pow(v.scale())) else SymbolicPolynomial.Q.make(v.unscaledValue()*java.math.BigInteger.TEN.pow(-v.scale()),java.math.BigInteger.ONE)
        }
        fun evaluate(n:Node):List<SymbolicPolynomial.Q> = when(n){
            is Literal->constant(exactLiteral(n))
            is Variable->{require(!n.second);List(degree+1){i->when(i){0->center;1->q1;else->q0}}}
            is Neg->scale(evaluate(n.a),-q1)
            is Binary->{val a=evaluate(n.a);val b=evaluate(n.b);when(n.op){
                '+'->add(a,b);'-'->add(a,scale(b,-q1));'*'->mul(a,b);'/'->mul(a,inverse(b))
                '^'->{require(n.b.constant()&&b[0].d==java.math.BigInteger.ONE&&b[0].n.bitLength()<7);power(a,b[0].n.toInt())}
                else->error("operator")
            }}
            is Call->{
                val a=evaluate(n.a)
                val u=when(n.name){"ln","sqrt"->{require(a[0]==q1);add(a,constant(-q1))};"sin","cos","exp"->{require(a[0]==q0);a};else->error("unsupported series function")}
                var result=constant(q0);var p=constant(q1);var factorial=q1;var binomial=q1
                for(k in 0..degree){
                    if(k>0){factorial=factorial*q(k);binomial=binomial*(SymbolicPolynomial.Q.of(1,2)+q(1-k))/q(k)}
                    val c=when(n.name){
                        "exp"->q1/factorial
                        "sin"->if(k%2==0)q0 else q(if(k%4==1)1 else -1)/factorial
                        "cos"->if(k%2!=0)q0 else q(if(k%4==0)1 else -1)/factorial
                        "ln"->if(k==0)q0 else q(if(k%2==1)1 else -1)/q(k)
                        else->binomial
                    }
                    if(c!=q0)result=add(result,scale(p,c))
                    if(k<degree)p=mul(p,u)
                };result
            }
        }
        return evaluate(Parser(source).parse())
    }


    /** Exact univariate rational expressions; excludes elementary/transcendental functions.
     * Restrictions are carried from the original syntax even after cancellation.
     */
    data class RationalSimplification(val numerator:String,val denominator:String,val exclusions:List<String>,val factoredNumerator:String,val factoredDenominator:String){
        val expression:String get()=if(denominator=="1")numerator else "($numerator)/($denominator)"
    }
    fun simplifyRational(source:String):RationalSimplification {
        val zero=SymbolicPolynomial.Q.ZERO;val one=SymbolicPolynomial.Q.ONE
        fun c(v:SymbolicPolynomial.Q)=SymbolicPolynomial.P.of(listOf(v))
        val unit=c(one)
        fun isZero(p:SymbolicPolynomial.P)=p.coefficients.size==1&&p.coefficients[0]==zero
        fun scale(p:SymbolicPolynomial.P,q:SymbolicPolynomial.Q)=SymbolicPolynomial.P.of(p.coefficients.map{it*q})
        fun monic(p:SymbolicPolynomial.P)=if(isZero(p))p else scale(p,one/p.coefficients.last())
        fun gcd(a:SymbolicPolynomial.P,b:SymbolicPolynomial.P):SymbolicPolynomial.P{
            var l=a;var r=b
            repeat(34){
                if(isZero(r))return monic(l)
                val rem=l.divide(r).remainder;l=r;r=rem
            }
            error("polynomial GCD budget")
        }
        data class R(val a:SymbolicPolynomial.P,val b:SymbolicPolynomial.P)
        val exclusions=linkedMapOf<List<SymbolicPolynomial.Q>,SymbolicPolynomial.P>()
        fun exclude(p:SymbolicPolynomial.P){
            require(!isZero(p)){"expression undefined everywhere"}
            if(p.coefficients.size>1){
                val q=monic(p);exclusions[q.coefficients]=q
                require(exclusions.size<=64){"domain constraint budget"}
            }
        }
        fun reduce(a:SymbolicPolynomial.P,b:SymbolicPolynomial.P):R{
            require(!isZero(b))
            val d=gcd(a,b)
            val aa=a.divide(d).quotient;val bb=b.divide(d).quotient
            val q=one/bb.coefficients.last()
            return R(scale(aa,q),scale(bb,q))
        }
        fun mul(a:R,b:R):R=reduce(a.a*b.a,a.b*b.b)
        fun power(a:R,n:Int):R{
            require(n in -32..32)
            if(n<=0)exclude(a.a) // evaluator rejects 0^0 as well as negative powers of zero
            var b=if(n<0)R(a.b,a.a)else a
            var result=R(unit,unit);var exp=abs(n)
            while(exp>0){
                if(exp%2==1)result=mul(result,b)
                exp/=2
                if(exp>0)b=mul(b,b)
            }
            return result
        }
        fun literal(n:Literal):SymbolicPolynomial.Q{
            require(n.n.im==0.0&&n.token!=null&&n.token !in setOf("pi","e"))
            val v=java.math.BigDecimal(n.token).stripTrailingZeros()
            require(v.scale() in -128..128)
            val ten=java.math.BigInteger.TEN
            return if(v.scale()>=0)SymbolicPolynomial.Q.make(v.unscaledValue(),ten.pow(v.scale()))
            else SymbolicPolynomial.Q.make(v.unscaledValue()*ten.pow(-v.scale()),java.math.BigInteger.ONE)
        }
        fun eval(n:Node):R=when(n){
            is Literal->R(c(literal(n)),unit)
            is Variable->{require(!n.second);R(SymbolicPolynomial.P.of(listOf(zero,one)),unit)}
            is Neg->{val a=eval(n.a);R(scale(a.a,-one),a.b)}
            is Call->throw IllegalArgumentException("Only rational algebra in x is supported")
            is Binary->{
                val a=eval(n.a);val b=eval(n.b)
                when(n.op){
                    '+'->reduce(a.a*b.b+b.a*a.b,a.b*b.b)
                    '-'->reduce(a.a*b.b-b.a*a.b,a.b*b.b)
                    '*'->mul(a,b)
                    '/'->{exclude(b.a);reduce(a.a*b.b,a.b*b.a)}
                    '^'->{
                        require(n.b.constant()&&b.a.coefficients.size==1&&b.b.coefficients.size==1)
                        val q=b.a.coefficients[0]/b.b.coefficients[0]
                        require(q.d==java.math.BigInteger.ONE&&q.n.bitLength()<=6)
                        power(a,q.n.toInt())
                    }
                    else->error("operator")
                }
            }
        }
        // Bounded exact integer-root extraction; remaining irreducibility is not claimed.
        fun factor(p:SymbolicPolynomial.P):String{
            if(p.coefficients.size<=1)return p.text()
            var rest=p;val factors=mutableListOf<String>()
            for(root in listOf(0)+(1..32).flatMap{listOf(it,-it)}){
                val q=SymbolicPolynomial.Q.of(root.toLong())
                val linear=SymbolicPolynomial.P.of(listOf(-q,one))
                while(rest.coefficients.size>1&&rest.value(q)==zero){
                    rest=rest.divide(linear).quotient
                    factors.add("("+linear.text()+")")
                }
                if(rest.coefficients.size==1)break
            }
            if(factors.isEmpty())return p.text()
            if(rest.coefficients!=unit.coefficients)factors.add("("+rest.text()+")")
            return factors.joinToString("*")
        }
        val r=eval(Parser(source).parse())
        return RationalSimplification(r.a.text(),r.b.text(),exclusions.values.map{it.text()},factor(r.a),factor(r.b))
    }


    /** Forward-mode automatic differentiation on the real differentiable subset. */
    data class AutomaticGradient(val value:Double,val dx:Double,val dy:Double)
    fun automaticGradient(source:String,x:Double,y:Double=0.0):AutomaticGradient {
        require(x.isFinite()&&y.isFinite())
        fun dual(v:Double,dx:Double,dy:Double):AutomaticGradient {
            require(v.isFinite()&&dx.isFinite()&&dy.isFinite()){"nonfinite derivative"}
            return AutomaticGradient(v,dx,dy)
        }
        fun chain(a:AutomaticGradient,v:Double,d:Double)=dual(v,d*a.dx,d*a.dy)
        fun eval(n:Node):AutomaticGradient=when(n){
            is Literal->{require(n.n.im==0.0);dual(n.n.re,0.0,0.0)}
            is Variable->if(n.second)dual(y,0.0,1.0)else dual(x,1.0,0.0)
            is Neg->{val a=eval(n.a);chain(a,-a.value,-1.0)}
            is Binary->{
                val a=eval(n.a);val b=eval(n.b);val u=a.value;val v=b.value
                when(n.op){
                    '+'->dual(u+v,a.dx+b.dx,a.dy+b.dy)
                    '-'->dual(u-v,a.dx-b.dx,a.dy-b.dy)
                    '*'->dual(u*v,a.dx*v+u*b.dx,a.dy*v+u*b.dy)
                    '/'->{require(v!=0.0);val q=u/v;dual(q,(a.dx-q*b.dx)/v,(a.dy-q*b.dy)/v)}
                    '^'->{
                        if(n.b.constant()){
                            require(u>0.0||(v%1.0==0.0&&(u!=0.0||v>=1.0)))
                            if(v==0.0)dual(1.0,0.0,0.0)
                            else if(v==1.0)a else chain(a,u.pow(v),v*u.pow(v-1.0))
                        }else{
                            require(u>0.0)
                            val p=u.pow(v)
                            dual(p,p*(b.dx*ln(u)+v*a.dx/u),p*(b.dy*ln(u)+v*a.dy/u))
                        }
                    }
                    else->error("operator")
                }
            }
            is Call->{
                val a=eval(n.a);val v=a.value
                when(n.name){
                    "sin"->chain(a,sin(v),cos(v))
                    "cos"->chain(a,cos(v),-sin(v))
                    "tan"->{val c=cos(v);require(abs(c)>1e-14);chain(a,tan(v),1/(c*c))}
                    "exp"->{val e=exp(v);chain(a,e,e)}
                    "ln"->{require(v>0);chain(a,ln(v),1/v)}
                    "log"->{require(v>0);chain(a,log10(v),1/v/ln(10.0))}
                    "sqrt"->{require(v>0);val s=sqrt(v);chain(a,s,0.5/s)}
                    "abs"->{require(v!=0.0);chain(a,abs(v),v.sign)}
                    "asin"->{require(abs(v)<1);chain(a,asin(v),1/sqrt(1-v*v))}
                    "acos"->{require(abs(v)<1);chain(a,acos(v),-1/sqrt(1-v*v))}
                    "atan"->chain(a,atan(v),1/(1+v*v))
                    else->throw IllegalArgumentException("unsupported derivative function")
                }
            }
        }
        return eval(Parser(source).parse())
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
