package com.eren76.mangly.composables.screens.extensiondetails

import com.eren76.manglyextension.plugins.Source

/** Groups settings connected by enables/disables links in either direction, preserving their order. */
internal fun groupExtensionSettings(settings: List<Source.SettingGen>): List<List<Source.SettingGen>> {
    val neighbors: MutableMap<String, MutableSet<String>> = mutableMapOf()
    for (setting: Source.SettingGen in settings) {
        for (relatedKey: String in setting.disables.orEmpty() + setting.enables.orEmpty()) {
            neighbors.getOrPut(setting.key) { mutableSetOf() }.add(relatedKey)
            neighbors.getOrPut(relatedKey) { mutableSetOf() }.add(setting.key)
        }
    }

    val visited: MutableSet<String> = mutableSetOf()
    return buildList {
        for (setting: Source.SettingGen in settings) {
            if (setting.key in visited) continue
            val groupKeys: MutableSet<String> = mutableSetOf()
            val pending: ArrayDeque<String> = ArrayDeque()
            pending.add(setting.key)
            while (pending.isNotEmpty()) {
                val key: String = pending.removeLast()
                if (!visited.add(key)) continue
                groupKeys.add(key)
                pending.addAll(neighbors[key].orEmpty())
            }
            add(settings.filter { setting: Source.SettingGen -> setting.key in groupKeys })
        }
    }
}
