package com.pocketlab.domain

/** Accept a model proposal only through deterministic routing and an allowlist. */
object NeuralTaskProposal {
    private val allowed=setOf(
        PhotoTaskRouter.Tool.EXPRESSION,PhotoTaskRouter.Tool.EQUATION,PhotoTaskRouter.Tool.RELATION,
        PhotoTaskRouter.Tool.DEFINITE,PhotoTaskRouter.Tool.SYMBOLIC,PhotoTaskRouter.Tool.LIMIT,
        PhotoTaskRouter.Tool.TRANSCENDENTAL,PhotoTaskRouter.Tool.PHYSICS,PhotoTaskRouter.Tool.INVERSE,
        PhotoTaskRouter.Tool.PINV,PhotoTaskRouter.Tool.CHOLESKY,PhotoTaskRouter.Tool.SVD,PhotoTaskRouter.Tool.PCA
    )
    fun parse(output:String):PhotoTaskRouter.Route?{
        if(output.length !in 1..3000)return null
        val normalized=output.trim()
        if(!normalized.startsWith("TASK:\n")||normalized.contains('?')||normalized.contains(96.toChar()))return null
        val body=normalized.removePrefix("TASK:\n").trim()
        return runCatching{PhotoTaskRouter.detect(body)}.getOrNull()?.takeIf{it.tool in allowed}
    }
}
