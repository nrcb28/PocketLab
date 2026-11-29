package com.pocketlab.domain

/** A reusable plan, not measured evidence or an automatic acquisition. */
data class UserProtocol(val id:String,val title:String,val instruments:Set<Instrument>,val plan:ExperimentPlan){
    init{
        require(id.isNotBlank()&&id.length<=80)
        require(title.isNotBlank()&&title.length<=160)
        require(instruments.isNotEmpty())
    }
    fun missing(available:Set<Instrument>)=instruments-available
}
