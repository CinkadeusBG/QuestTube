package com.questtube

import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.SpatialInterface
import com.meta.spatial.toolkit.AppSystemActivity

/** Release builds carry no debug features. The debug twin is in `src/debug`. */
object DebugFeatures {
    @Suppress("UNUSED_PARAMETER")
    fun create(activity: AppSystemActivity, spatial: SpatialInterface): List<SpatialFeature> = emptyList()
}
