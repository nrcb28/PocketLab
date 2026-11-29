package com.pocketlab.domain

import kotlin.math.*

/** Finite results only; trigonometry uses degrees and logarithms require positive arguments. */
enum class ScienceOperation(val symbol:String,val binary:Boolean){
    ADD("+",true), SUBTRACT("−",true), MULTIPLY("×",true), DIVIDE("÷",true),
    POWER("xʸ",true), SQRT("√x",false), SIN("sin °",false), COS("cos °",false),
    TAN("tan °",false), LN("ln",false), LOG10("log₁₀",false), ABS("|x|",false);
    fun calculate(a:Double,b:Double=0.0):Double{
        require(a.isFinite()&&(!binary||b.isFinite()))
        val result=when(this){
            ADD->a+b; SUBTRACT->a-b; MULTIPLY->a*b; DIVIDE->{require(b!=0.0);a/b}
            POWER->a.pow(b); SQRT->sqrt(a); SIN->sin(Math.toRadians(a)); COS->cos(Math.toRadians(a))
            TAN->{val r=Math.toRadians(a);require(abs(cos(r))>1e-12);tan(r)}
            LN->ln(a); LOG10->log10(a); ABS->abs(a)
        }
        require(result.isFinite())
        return result
    }
}
enum class PhysicalUnit(val symbol:String,val group:Int,val scale:Double,val offset:Double=0.0){
    M("m",0,1.0), CM("cm",0,0.01), MM("mm",0,0.001), KM("km",0,1000.0), IN("in",0,0.0254), FT("ft",0,0.3048),
    KG("kg",1,1.0), G("g",1,0.001), LB("lb",1,0.45359237),
    S("s",2,1.0), MIN("min",2,60.0), H("h",2,3600.0),
    MPS("m/s",3,1.0), KPH("km/h",3,1.0/3.6), MPH("mph",3,0.44704),
    PA("Pa",4,1.0), HPA("hPa",4,100.0), KPA("kPa",4,1000.0), BAR("bar",4,100000.0), ATM("atm",4,101325.0),
    K("K",5,1.0), C("°C",5,1.0,273.15), F("°F",5,5.0/9.0,273.15-32.0*5.0/9.0),
    HZ("Hz",6,1.0), KHZ("kHz",6,1000.0), MHZ("MHz",6,1000000.0),
    RAD("rad",7,1.0), DEG("°",7,PI/180.0),
    J("J",8,1.0), KJ("kJ",8,1000.0), WH("Wh",8,3600.0), KWH("kWh",8,3600000.0);
    fun convert(value:Double,to:PhysicalUnit):Double{
        require(group==to.group&&value.isFinite())
        val base=value*scale+offset
        require(base.isFinite()&&(group!=5||base>=-1e-10))
        val answer=(base-to.offset)/to.scale
        require(answer.isFinite())
        return answer
    }
}
/** SI inputs and outputs, idealized elementary formulas. */
enum class ScienceFormula(val equation:String,val aUnit:String,val bUnit:String,val output:String){
    SPEED("v = d/t","d [m]","t [s]","m/s"),
    FORCE("F = ma","m [kg]","a [m/s²]","N"),
    ENERGY("E = ½mv²","m [kg]","v [m/s]","J"),
    OHM("V = IR","I [A]","R [Ω]","V"),
    POWER("P = VI","V [V]","I [A]","W"),
    DENSITY("ρ = m/V","m [kg]","V [m³]","kg/m³"),
    PRESSURE("p = F/A","F [N]","A [m²]","Pa");
    fun calculate(a:Double,b:Double):Double{
        require(a.isFinite()&&b.isFinite())
        val result=when(this){
            SPEED->{require(a>=0&&b>0);a/b}
            FORCE->{require(a>=0);a*b}
            ENERGY->{require(a>=0);0.5*a*b*b}
            OHM->{require(b>=0);a*b}
            POWER->a*b
            DENSITY->{require(a>=0&&b>0);a/b}
            PRESSURE->{require(a>=0&&b>0);a/b}
        }
        require(result.isFinite())
        return result
    }
}
