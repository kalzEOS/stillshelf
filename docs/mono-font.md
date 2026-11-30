# Mono font

Mono bundles Droid Sans Mono from the Android Open Source Project instead of relying on the device's generic `monospace` alias. This keeps its Latin typography consistent across device font configurations. Unsupported scripts still use Android's glyph fallback; this font does not promise monospace Arabic or other unsupported scripts.

Source: https://github.com/aosp-mirror/platform_frameworks_base/blob/android-4.4_r1/data/fonts/DroidSansMono.ttf

The unmodified font is distributed under Apache License 2.0. The upstream copyright notice and full license are packaged in `app/src/main/res/raw/droid_sans_mono_license.txt`.

Only Mono uses this bundled family. The persisted `midnight` key, other themes, theme colors, and playback behavior remain unchanged. No runtime font downloads or Google Play services are required in either distribution flavor.

## Device verification

On the connected OnePlus CPH2583, `Typeface.MONOSPACE` measured eight `i` characters at 40 px and eight `W` characters at 192 px with a 24 px paint size. Thus the generic alias was not monospaced under the tested device configuration, despite `fonts.xml` listing Droid Sans Mono. The precise OEM substitution hook was not identified; this is not evidence that OnePlus blocks all custom fonts.

The bundled face passed a Compose device test comparing the widths of these strings for heading, label and body text. A captured screenshot also showed the intended monospace typography. Focused theme unit tests passed for both distribution flavors.
