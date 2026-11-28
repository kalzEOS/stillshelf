# Theme architecture: foundation

This is the first implementation milestone of `THEME_ARCHITECTURE_PLAN.md`. The current UI still exposes its existing controls. Midnight, Nord, Warm Vintage, custom colors, and the selection page follow in later milestones.

## Resolution

1. `SessionPreferences` resolves an `AppThemeSelection` independently for ABS and Navidrome.
2. `AppAppearanceViewModel` exposes both selections; `StillShelfApp` selects the active backend's appearance.
3. `AppThemeRegistry` supplies a complete preset definition: light/dark palettes, typography, Material shapes, semantic geometry, and surface treatment.
4. `StillShelfTheme` resolves display mode and color source, then provides standard Material roles and `LocalAppThemeDefinition` to components.

Wallpaper colors replace the palette only, preserving preset geometry, typography, and surface treatment. If unavailable, the preset palette is used. Theme colors always ignore wallpaper colors. The platform-independent color resolver is shared with future previews and tests.

## Preference compatibility

New keys are `app_theme_preset` / `app_theme_color_source` and their `navidrome_` equivalents. Existing light/dark/system keys remain unchanged.

Missing or unknown new values fall back to the existing backend's Material flag: off means Classic + Theme colors; on means Material + Wallpaper colors. Migration is read-through and does not rewrite storage at startup. Old Android versions still fall back to the original palette.

Existing Material switches write the legacy flag and both new choices atomically. The new selection setter also updates the legacy style flag, keeping current Settings controls consistent. The switch deliberately retains its old combined behavior until replaced by the new page.

## Adding presets

- Add a stable storage ID to `AppThemePreset` and register one complete definition.
- Supply coordinated light/dark colors, typography, semantic shapes, and surface treatment. Registry coverage tests require one definition per preset.
- Reference roles such as `geometry.miniPlayer` and `geometry.navigation` from components; do not compare preset IDs inside screens.
- Introduce limited reusable presentation variants if a design cannot be expressed through existing roles. Preserve callbacks, navigation destinations, playback state, and accessible hit targets.
- Extend tests and previews alongside each new definition.

## Current migration coverage

Both backends' mini-player outlines/shapes and home navigation controls now consume shared geometry with exactly their previous defaults. Standard Material colors, typography, and shapes come from the definition. Other explicitly styled cards, artwork, settings groups, and full-player components still need migration before distinctive presets are exposed. Semantic roles for cards, settings groups, and artwork are provided as the starting contract; this milestone does not claim complete screen coverage.

Custom accent/background/surface colors require a later validated palette resolver, foreground contrast handling, persistence, and controls. No unavailable preset or unfinished color source is exposed to users.

## Validation

Preference tests cover legacy state, separate backend selections, reopening storage, fallback values, and compatibility switches. Resolver tests cover palette-source independence, unavailable wallpaper colors, registry completeness, and current Classic palette preservation.

Foundation checks completed on 2026-11-28:

- Full GitHub debug unit suite: 735 tests passed.
- Targeted F-Droid theme preference/resolution suite: 7 tests passed.
- Both debug Kotlin variants compiled; GitHub debug APK assembled and installed as an update preserving app data.
- Pixel 10: Navidrome Material/light Settings matched the previous installed build pixel-for-pixel outside system bars.
- Navidrome Classic/dark preference survived a cold restart; ABS retained its independent Material/light selection.
- ABS Classic/dark switching worked while a separate test audiobook continued playing; returning to Material/light worked.
- Switching from ABS to Navidrome stopped audiobook playback and left both media sessions inactive.
- Both backends' original Material/light settings were restored; playback was left stopped.

These checks cover the foundation, not future preset screens, all devices, older Android wallpaper fallbacks on hardware, or long-duration background playback.
