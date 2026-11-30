package com.eren76.manglyextension.plugins

data class PluginMetadata(
    val entryClass: String,
    val name: String,
    val version: String,
    val targetApiVersion: Int? = null
)
