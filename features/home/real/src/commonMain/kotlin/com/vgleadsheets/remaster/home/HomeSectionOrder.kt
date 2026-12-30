package com.vgleadsheets.remaster.home

/**
 * Breaks ties between Home sections of equal priority. Modules load concurrently, so without a policy
 * the order of equal-priority sections is whichever module happened to report first. The leading section
 * stays first; ranks order the sections after it.
 */
interface HomeSectionOrder {
    /**
     * The rank of the section of the module named [id]. Lower ranks come first among later sections of the
     * same priority; equal ranks keep their arrival order.
     */
    fun rankOf(id: String): Int
}

/** Today's behaviour: equal-priority sections stay in the order their modules first reported. */
object ArrivalHomeSectionOrder : HomeSectionOrder {
    override fun rankOf(id: String): Int = 0
}

/** Equal-priority sections follow [moduleIds], whatever order their modules finish loading in. */
data class ProviderHomeSectionOrder(private val moduleIds: List<String>) : HomeSectionOrder {
    override fun rankOf(id: String): Int {
        val index = moduleIds.indexOf(id)
        return if (index >= 0) index else moduleIds.size
    }

    companion object {
        fun of(provider: HomeModuleProvider) = ProviderHomeSectionOrder(
            provider.modules.map { it.id }
        )
    }
}
