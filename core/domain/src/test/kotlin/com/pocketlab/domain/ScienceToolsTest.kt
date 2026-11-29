package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class ScienceToolsTest{
    @Test fun calculator(){
        assertEquals(8.0,ScienceOperation.POWER.calculate(2.0,3.0),1e-9)
        assertEquals(0.5,ScienceOperation.SIN.calculate(30.0),1e-9)
        assertEquals(2.0,ScienceOperation.LOG10.calculate(100.0),1e-9)
        assertThrows(IllegalArgumentException::class.java){ScienceOperation.DIVIDE.calculate(1.0,0.0)}
        assertThrows(IllegalArgumentException::class.java){ScienceOperation.SQRT.calculate(-1.0)}
        assertThrows(IllegalArgumentException::class.java){ScienceOperation.TAN.calculate(90.0)}
    }
    @Test fun units(){
        assertEquals(32.0,PhysicalUnit.C.convert(0.0,PhysicalUnit.F),1e-9)
        assertEquals(0.0,PhysicalUnit.C.convert(-273.15,PhysicalUnit.K),1e-9)
        assertEquals(10.0,PhysicalUnit.KPH.convert(36.0,PhysicalUnit.MPS),1e-9)
        assertEquals(101325.0,PhysicalUnit.ATM.convert(1.0,PhysicalUnit.PA),1e-9)
        assertEquals(3600000.0,PhysicalUnit.KWH.convert(1.0,PhysicalUnit.J),1e-9)
        assertThrows(IllegalArgumentException::class.java){PhysicalUnit.K.convert(-1.0,PhysicalUnit.C)}
        assertThrows(IllegalArgumentException::class.java){PhysicalUnit.M.convert(1.0,PhysicalUnit.KG)}
        for(from in PhysicalUnit.entries)for(to in PhysicalUnit.entries.filter{it.group==from.group}){
            assertEquals(300.0,to.convert(from.convert(300.0,to),from),1e-8)
        }
    }
    @Test fun formulas(){
        assertEquals(50.0,ScienceFormula.ENERGY.calculate(4.0,5.0),1e-9)
        assertEquals(12.0,ScienceFormula.OHM.calculate(2.0,6.0),1e-9)
        assertThrows(IllegalArgumentException::class.java){ScienceFormula.DENSITY.calculate(1.0,0.0)}
    }
}
