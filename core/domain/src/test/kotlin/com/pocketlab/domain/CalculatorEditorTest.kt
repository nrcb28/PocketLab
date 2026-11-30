package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class CalculatorEditorTest{
    @Test fun insertionAtCursorAndSelection(){
        assertEquals(CalculatorEditor.Edit("2+3i",3),CalculatorEditor.key("2+i",2,2,"3"))
        assertEquals(CalculatorEditor.Edit("2+4",3),CalculatorEditor.key("2+123",5,2,"4"))
    }
    @Test fun deletionAndClear(){
        assertEquals(CalculatorEditor.Edit("2+3",3),CalculatorEditor.key("2+3i",4,4,"⌫"))
        assertEquals(CalculatorEditor.Edit("2",1),CalculatorEditor.key("2+3",1,3,"⌫"))
        assertEquals(CalculatorEditor.Edit("",0),CalculatorEditor.key("2+3",2,2,"AC"))
    }
    @Test fun atomicTokenLimit(){
        assertEquals(CalculatorEditor.Edit("123",3),CalculatorEditor.key("123",3,3,"sqrt(",4))
        assertEquals(CalculatorEditor.Edit("x",1),CalculatorEditor.key("123",0,3,"x",4))
    }
}
