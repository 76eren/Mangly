package com.eren76.mangly.composables.screens.extensiondetails

import android.content.SharedPreferences
import com.eren76.manglyextension.plugins.LoadedSource
import com.eren76.manglyextension.plugins.PreferenceImplementation
import com.eren76.manglyextension.plugins.Source

internal fun seedExtensionSettings(source: LoadedSource): List<Source.SettingGen>? {
    try {
        val rawSettings: List<Source.SettingGen> = source.source.generateSettings()
        val preferences: PreferenceImplementation =
            source.source.preferences as PreferenceImplementation
        val storedSettings: SharedPreferences = preferences.settings as SharedPreferences

        // If the UI settings aren't present yet, we initialize them
        for (setting: Source.SettingGen in rawSettings) {
            if (!storedSettings.contains(setting.key)) {
                when (val settingUnknownType: Any = setting.defaultValue) {
                    is Boolean -> preferences.setBoolean(
                        key = setting.key,
                        value = settingUnknownType,
                        uiElement = setting.uiElement
                    )

                    is String -> preferences.setString(
                        key = setting.key,
                        value = settingUnknownType,
                        uiElement = setting.uiElement
                    )

                    is Int -> preferences.setInt(
                        key = setting.key,
                        value = settingUnknownType,
                        uiElement = setting.uiElement
                    )

                    else -> throw IllegalArgumentException("Unsupported type for setting: ${settingUnknownType::class.java}")
                }
            }
        }

        return rawSettings
    } catch (e: NoSuchMethodError) {
        // Capture ABI/linkage issues between app and plugin versions.
        return null
    } catch (t: Throwable) {
        // Catch all throwables (including Errors) to keep UI stable.
        return null
    }

}
