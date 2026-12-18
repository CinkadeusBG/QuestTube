package com.questtube

import com.meta.spatial.castinputforward.CastInputForwardFeature
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.datamodelinspector.DataModelInspectorFeature
import com.meta.spatial.debugtools.HotReloadFeature
import com.meta.spatial.core.SpatialInterface
import com.meta.spatial.toolkit.AppSystemActivity

/**
 * The Spatial SDK's debug features: cast input forwarding, hot reload and the data model inspector.
 * Debug builds only. Their libraries are `debugImplementation`, so the release build has an empty
 * twin in `src/release` and none of this code or its native library ships (P7-5).
 */
object DebugFeatures {
    fun create(activity: AppSystemActivity, spatial: SpatialInterface): List<SpatialFeature> = listOf(
        CastInputForwardFeature(activity),
        HotReloadFeature(activity),
        DataModelInspectorFeature(spatial, activity.componentManager),
    )
}
