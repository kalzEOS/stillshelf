package com.stillshelf.app.core.model

/** Stable storage IDs. Add presets here only when their complete definition is available. */
enum class AppThemePreset(val key: String) {
    Classic("classic"),
    Material("material");

    companion object {
        fun fromKey(key: String?): AppThemePreset? = entries.firstOrNull { it.key == key }
    }
}

enum class AppThemeColorSource(val key: String) {
    Theme("theme"),
    Wallpaper("wallpaper");

    companion object {
        fun fromKey(key: String?): AppThemeColorSource? = entries.firstOrNull { it.key == key }
    }
}

/** Preset styling and palette source are deliberately independent. */
data class AppThemeSelection(
    val preset: AppThemePreset = AppThemePreset.Classic,
    val colorSource: AppThemeColorSource = AppThemeColorSource.Theme
) {
    companion object {
        fun legacy(materialEnabled: Boolean) = if (materialEnabled) {
            AppThemeSelection(AppThemePreset.Material, AppThemeColorSource.Wallpaper)
        } else {
            AppThemeSelection()
        }

        /** Read-through migration preserves old keys until a user explicitly changes selection. */
        fun fromPreferences(presetKey: String?, colorSourceKey: String?, materialEnabled: Boolean): AppThemeSelection {
            val fallback = legacy(materialEnabled)
            return AppThemeSelection(
                preset = AppThemePreset.fromKey(presetKey) ?: fallback.preset,
                colorSource = AppThemeColorSource.fromKey(colorSourceKey) ?: fallback.colorSource
            )
        }
    }
}
