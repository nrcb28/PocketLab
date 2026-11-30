package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class NeuralTaskProposalTest{
 @Test fun onlyAllowedReviewedMath(){
    assertEquals(PhotoTaskRouter.Tool.EQUATION,NeuralTaskProposal.parse("TASK:\n2*x=6")?.tool)
    assertEquals(PhotoTaskRouter.Tool.DEFINITE,NeuralTaskProposal.parse("TASK:\nIntegral [0,pi]: sin(x)")?.tool)
    assertNull(NeuralTaskProposal.parse("TASK:\nx+?=3"))
    assertNull(NeuralTaskProposal.parse("TASK:\nlatex: \\input{file}"))
    assertNull(NeuralTaskProposal.parse("UNKNOWN"))
    assertNull(NeuralTaskProposal.parse("2+2"))
 }
}
