package com.vgleadsheets.remaster.home

import net.sigmabeta.sage.home.HomeModule

interface HomeModuleProvider {
    val modules: List<HomeModule>
}
