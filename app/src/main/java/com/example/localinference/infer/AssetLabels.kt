package com.example.localinference.infer

import android.content.Context

object AssetLabels {
    @Volatile private var personIndices: Set<Int>? = null

    fun imagenetPersonIndices(context: Context): Set<Int> {
        personIndices?.let { return it }
        val out = context.assets.open("labels/imagenet_person_indices.txt")
            .bufferedReader().useLines { lines ->
                lines.mapNotNull { raw ->
                    raw.substringBefore('#').trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                }.toSet()
            }
        personIndices = out
        return out
    }
}
