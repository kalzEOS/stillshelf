package com.stillshelf.app.core.model

/** Stable storage IDs for registered theme definitions. */
enum class AppThemePreset(val key: String) {
    Classic("classic"),
    Material("material"),
    Midnight("midnight"),
    Nord("nord"),
    WarmVintage("warm_vintage"),
    FrostedGlass("frosted_glass");

    companion object {
        fun fromKey(key: String?): AppThemePreset? = entries.firstOrNull { it.key == key }
    }
}

enum class AppThemeColorSource(val key: String) {
    Theme("theme"),
    Wallpaper("wallpaper"),
    Custom("custom");

    companion object {
        fun fromKey(key: String?): AppThemeColorSource? = entries.firstOrNull { it.key == key }
    }
}

/** Preset styling and palette source are deliberately independent. */
data class AppThemeSelection(
    val preset: AppThemePreset = AppThemePreset.Classic,
    val colorSource: AppThemeColorSource = AppThemeColorSource.Theme,
    val customColors: AppThemeCustomColors = AppThemeCustomColors(),
    val frostStrength: Float = DEFAULT_FROST_STRENGTH,
    val opaqueFrost: Boolean = false,
    val frostQueueSurfaces: Boolean = false
) {
    companion object {
        const val DEFAULT_FROST_STRENGTH = .5f

        fun normalizeFrostStrength(value: Float?): Float =
            value?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: DEFAULT_FROST_STRENGTH
        fun legacy(materialEnabled: Boolean) = if (materialEnabled) {
            AppThemeSelection(AppThemePreset.Material, AppThemeColorSource.Wallpaper)
        } else {
            AppThemeSelection()
        }

        /** Read-through migration preserves old keys until a user explicitly changes selection. */
        fun fromPreferences(
            presetKey: String?, colorSourceKey: String?, materialEnabled: Boolean,
            customColors: String? = null, frostStrength: Float? = null, opaqueFrost: Boolean = false,
            frostQueueSurfaces: Boolean = false
        ): AppThemeSelection {
            val fallback = legacy(materialEnabled)
            return AppThemeSelection(
                preset = AppThemePreset.fromKey(presetKey) ?: fallback.preset,
                colorSource = AppThemeColorSource.fromKey(colorSourceKey) ?: fallback.colorSource,
                customColors = AppThemeCustomColors.fromStorage(customColors),
                frostStrength = normalizeFrostStrength(frostStrength),
                opaqueFrost = opaqueFrost,
                frostQueueSurfaces = frostQueueSurfaces
            )
        }
    }
}

/** Opaque RGB only: missing or malformed values inherit the selected preset's palette. */
data class AppThemeCustomColors(
    val accent: String? = null,
    val background: String? = null,
    val surface: String? = null
) {
    fun toStorage(): String = listOf(accent, background, surface).joinToString("|") { normalize(it).orEmpty() }

    companion object {
        fun normalize(value: String?): String? = value?.trim()?.removePrefix("#")
            ?.takeIf { it.matches(Regex("[a-fA-F0-9]{6}")) }?.uppercase()?.let { "#$it" }

        fun fromStorage(raw: String?): AppThemeCustomColors {
            val parts = raw?.split('|')?.takeIf { it.size == 3 } ?: return AppThemeCustomColors()
            return AppThemeCustomColors(normalize(parts[0]), normalize(parts[1]), normalize(parts[2]))
        }
    }
}
