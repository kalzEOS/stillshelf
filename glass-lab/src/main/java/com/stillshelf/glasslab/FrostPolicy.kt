package com.stillshelf.glasslab

/** Experimental eligibility only. A supported API does not establish acceptable GPU cost. */
internal fun canRenderFrost(
    api: Int,
    hardwareAccelerated: Boolean,
    reduceTransparency: Boolean,
    powerSave: Boolean,
    sourceReady: Boolean
): Boolean = api >= 31 && hardwareAccelerated && !reduceTransparency && !powerSave && sourceReady
