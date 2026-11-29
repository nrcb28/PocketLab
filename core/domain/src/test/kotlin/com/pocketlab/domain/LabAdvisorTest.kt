package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test

class LabAdvisorTest {
    private val good=LabAdvisor.Snapshot(100,listOf(1f,2f),SampleQuality.HIGH,0,false,10.0)
    @Test fun noSamples(){assertEquals(listOf(LabAdvisor.Finding.NO_DATA),LabAdvisor.assess(null));assertEquals(listOf(LabAdvisor.Finding.NO_DATA),LabAdvisor.assess(good.copy(count=0)))}
    @Test fun noFlagsDoesNotCertify(){assertEquals(listOf(LabAdvisor.Finding.NO_FLAGS),LabAdvisor.assess(good))}
    @Test fun multipleFlags(){val result=LabAdvisor.assess(good.copy(values=listOf(Float.NaN),quality=SampleQuality.LOW,gaps=3,clipped=true,rateHz=null,count=2));assertEquals(setOf(LabAdvisor.Finding.NON_FINITE,LabAdvisor.Finding.LOW_QUALITY,LabAdvisor.Finding.SEQUENCE_GAPS,LabAdvisor.Finding.CLIPPING,LabAdvisor.Finding.NO_RATE,LabAdvisor.Finding.LIMITED_SAMPLE),result.toSet())}
    @Test fun unknownQualityAndRate(){assertEquals(setOf(LabAdvisor.Finding.UNKNOWN_QUALITY,LabAdvisor.Finding.NO_RATE),LabAdvisor.assess(good.copy(quality=SampleQuality.UNKNOWN,rateHz=Double.NaN)).toSet())}
    @Test fun noHardwareNoRecommendation(){assertTrue(LabAdvisor.recommend(emptySet(),includePartial=true).isEmpty())}
    @Test fun completeOnlyByDefault(){assertEquals(listOf(ExperimentPreset.LIGHT_COMPARISON),LabAdvisor.recommend(setOf(Instrument.LIGHT)).map{it.preset})}
    @Test fun partialClearlyIdentified(){val items=LabAdvisor.recommend(setOf(Instrument.ACCELEROMETER),includePartial=true);assertEquals(1,items.size);assertFalse(items.single().complete);assertEquals(setOf(Instrument.GYROSCOPE,Instrument.VIBRATION),items.single().missing)}
    @Test fun difficultyFilter(){assertTrue(LabAdvisor.recommend(Instrument.entries.toSet(),LabAdvisor.Difficulty.ADVANCED).all{LabAdvisor.difficulty(it.preset)==LabAdvisor.Difficulty.ADVANCED})}
    @Test fun cursorBounds(){val v=listOf(1f,2f,3f);assertEquals(0 to 1f,LabAdvisor.sampleAt(v,-1f));assertEquals(1 to 2f,LabAdvisor.sampleAt(v,.5f));assertEquals(2 to 3f,LabAdvisor.sampleAt(v,2f))}
    @Test fun cursorInvalid(){assertNull(LabAdvisor.sampleAt(emptyList(),0f));assertNull(LabAdvisor.sampleAt(listOf(Float.NaN),0f));assertNull(LabAdvisor.sampleAt(listOf(1f),Float.NaN))}
}
