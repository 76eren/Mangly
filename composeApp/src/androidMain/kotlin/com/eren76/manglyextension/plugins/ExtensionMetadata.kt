package com.eren76.manglyextension.plugins

import androidx.compose.ui.graphics.painter.BitmapPainter

/**
 * Archive metadata and availability for the UI, also retained for disabled extensions.
 * Executable source instances are held separately in [LoadedSource].
 */
data class ExtensionMetadata(
    val entryClass: String,
    val name: String,
    val version: String,
    val icon: BitmapPainter,
    val dexFile: ByteArray,
    val extensionId: String,

    /** An extension does not need to provide this, in which case we use required-method compatibility only. */
    val targetApiVersion: Int? = null,

    /**
     * The source implements all required methods and its [targetApiVersion],
     * if present, is at least [Source.API_VERSION].
     * Set by the loader together with [ExtensionLoadResult.loadedSource].
     */
    val canSourceBeLoaded: Boolean
)
