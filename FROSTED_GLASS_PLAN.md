# StillShelf frosted glass plan

Status: isolated foundation prototype in progress, 2026-11-30, explicitly authorized by the user's continuation request. This document alone does not authorize later release gates. Applies equally to Audiobookshelf and Navidrome, in both GitHub and F-Droid flavors. Development and testing remain on beta-derived branches; stable main stays untouched.

## Current checkpoint: A1 — isolated native reference

- [x] Preserve the original local plan and unrelated untracked flavor release artifacts.
- [x] Fetch and verify beta equals origin/beta; branch `feat/glass-foundation` from `8599786`.
- [x] Record baseline: AGP 9.0.0, Kotlin 2.2.10, Compose BOM 2024.09.00, minSdk 24, compile/target SDK 36. No app dependency, version, signing, packaging or flavor changes.
- [x] Add opt-in `glass-lab` module with its own package, no dependency on the app, no media/session/account/storage connections and synthetic content only. Normal builds exclude it.
- [x] Native reference: one source, bounded RenderEffect panel, rounded final clip, blur margin, sharp foreground and coordinated light/dark opaque fallback. Discard render nodes on fallback/detach; no idle animation.
- [x] Eligibility boundary and independent override cases tested for API, hardware, reduced transparency, power saver and source readiness.
- [x] Pixel 10 / API 37 instrumentation passed: palettes, fallback, movement, recreation and diagnostic frame collection. Final evidence copied to `/tmp/stillshelf-glass-final/` (four PNGs and two frame sample files).
- [x] Both app flavor Kotlin compilation checks passed. Targeted `*Theme*` tests passed in both flavors with JDK 17.
- [x] Final phone rerun passed (2 tests) after inset and host-theme corrections. Pixel checks verify opaque coverage and source contribution to frost. Screenshot review confirms sharp text, rounded clipping and correct light/dark colors. The original light Android host theme was automatically darkening the synthetic canvas; the lab now uses a dark host theme with explicitly drawn light/dark scene palettes. No device display setting was changed.
- [x] Lab lint passed with zero errors. Remaining prototype warnings: old-API profiling attribute, private TargetApi helper, lazy node allocation, backup metadata, missing icon and fixed English fixture text. These do not establish production/accessibility readiness.
- [x] Save the reviewed native checkpoint as signed local commit `5b0c511` on `feat/glass-foundation`. This plan remains untracked.
- [ ] Haze comparison, Compose source integration, real sheets, profileable traces, minimum/API31 device coverage and production renderer decision. **Stage A is not complete; no selectable glass preset.**

Final diagnostic sample (debug, synthetic scene, 180 movement requests per mode, includes warmup): opaque 177 frames, p50 4.50 ms / p95 6.12 ms; native frost 177 frames, p50 6.72 ms / p95 8.20 ms. Both had zero listener drops (not a dropped-frame/jank count). These are preliminary TOTAL_DURATION observations, not acceptance thresholds or production performance claims. Earlier diagnostic samples were superseded after correcting the host theme.

Tooling note: an initial broader app test invocation used an incompatible newer JDK; Robolectric reported unsupported class-file version 69. Rerunning the intended targeted theme suites under `/usr/lib/jvm/java-17-openjdk` passed. No app source workaround was introduced.

Dependency research: Maven Central lists Haze 2.1.0 as the current stable release. Its published Android POM requires Kotlin 2.4.21 and Compose Multiplatform UI/animation 1.12.2; do not force it into the current stack. Even historical Haze 1.0.2 declares Android Compose 1.7.5 and additional multiplatform/runtime dependencies. Neither is added. Compatibility and transitive dependency resolution remain a separate measured gate. Sources: [metadata](https://repo.maven.apache.org/maven2/dev/chrisbanes/haze/haze/maven-metadata.xml), [2.1.0 POM](https://repo.maven.apache.org/maven2/dev/chrisbanes/haze/haze-android/2.1.0/haze-android-2.1.0.pom), [1.0.2 POM](https://repo.maven.apache.org/maven2/dev/chrisbanes/haze/haze-android/1.0.2/haze-android-1.0.2.pom), [Android RenderEffect](https://developer.android.com/reference/android/graphics/RenderEffect), [RenderNode](https://developer.android.com/reference/android/graphics/RenderNode).

## Where the original theme plan stands

### Stage A Compose comparison

- [x] Resolve Haze 1.0.2 in the opt-in lab. It requires Compose UI 1.7.5. The GitHub app runtime resolves 1.7.1 with its current BOM. Haze is a lab dependency only.
- [x] Compare Compose backdrop capture and opaque fallback over synthetic moving content. All three lab instrumentation tests passed on Pixel 10 / API 37. The Compose test checks pixel contribution and opaque coverage, palette/source controls, and an opaque Material modal sheet.
- [x] Compare renderer frame cost in one full-window host with matched source motion, geometry, palette and nominal blur radius. Pixel 10 / API 37, two debug runs per mode, 30 warmup and 300 requested updates per run. Opaque Compose p50 5.91–5.98 ms / p95 9.12–9.46 ms (165–166 drawn frames), native p50 6.70–6.80 ms / p95 8.96–9.20 ms (297 frames), Haze p50 7.05–7.43 ms / p95 9.92–11.22 ms (164–170 frames). Zero listener drops. Native View and Compose coalesced different numbers of updates. Per-drawn-frame totals do not establish throughput or production performance.
- [x] Check that moving the synthetic source changes the sampled Haze pixels on the Pixel 10.
- [x] Capture a 40-second Perfetto trace of the synthetic comparison on the Pixel 10 at `/tmp/stillshelf-glass-lab.pftrace`. The trace covers the lab workload. The representative StillShelf surface trace and release performance gate remain open.
- [x] Verify the lab on dedicated API 24 and 31 emulators plus Pixel 10 / API 37. On API 24 both renderers used opaque fallbacks. On API 31 the native fixture rendered and Haze stayed opaque. API 24 used an offscreen View bitmap for the opaque pixel assertion. The timing test ran only on API 37.
- [ ] Choose the production live renderer after profileable traces on representative StillShelf surfaces. Haze currently demonstrates capturing Compose content. The native benchmark only records a source it draws itself. Start the palette and opaque fallback foundation independently.

### Stage B foundation in progress

- [x] Register a stable `frosted_glass` key, light and dark opaque palettes, and shared geometry through the existing appearance pipeline. Keep it out of the picker during Stage A. Both flavor theme suites passed (28 tests per flavor), including stored-key resolution and picker exclusion.
- [x] Save signed local checkpoints `1fd47c5` (timings and Android fallback checks) and `84ab6dc` (opaque app foundation). Nothing pushed.
- [x] Add a preview-only entry under Themes & styles. It uses the resolved palette, sample library covers, a frosted mini-player fixture and a user-toggleable opaque fallback. The dialog applies blur to a bounded sample backdrop beneath the sharp foreground.
- [x] Verify the settings entry on Pixel 10 in an isolated app package. The test opened and closed the dialog and verified that it did not select a preset. A separate preview launcher is installed as StillShelf Glass Preview. Screenshot and APK are in `/tmp/stillshelf-frosted-glass-preview.png` and `/tmp/StillShelf-Glass-Preview.apk`.
- [x] Integrate live capture behind the actual audiobook and Navidrome mini-player components. The audiobook phone fixture proves that changing the underlying content changes the bar pixels. Haze 1.0.2 is the experimental live path on API 32 and up with hardware acceleration. The rest use opaque treatment.
- [ ] Profile the mini-player and floating navigation with representative scrolling before exposing the preset for selection.
- [x] Wire the floating Home controls for both backends to the same backdrop as their mini-players. Keep the existing shapes, borders and click handlers. The renderer now drops its source when Android battery saver turns on and restores it when battery saver turns off.
- [x] API 36 emulator passed the expanded audiobook Home and mini-player pixel check and Home click assertion. Both flavor theme suites passed.
- [x] API 36 emulator checked the music mini-player with a mocked track and proved that changing the backdrop changes its pixels while tapping still opens the player. It also confirmed battery saver removes and restores the shared frost source at runtime.
- [x] Add an opt-in debug build (`-PglassPresetPreview=true`) that exposes Frosted Glass in Themes & styles under the isolated `com.stillshelf.app.glasspreview` package. Emulator checked that choosing the tile calls the backend preset setter. APK: `/tmp/StillShelf-Frosted-Glass-Button-Test.apk`.
- [ ] Validate the music Home and mini-player together on the Pixel using representative scrolling. The debug build has separate app data and needs its own server setup for normal app use.
- [x] Pixel 10 passed the isolated preset picker, audiobook Home and mini-player, and mocked music mini-player checks. Both standard flavor theme suites also passed. Saved as local commit `af7aa9c`.
- [x] Work on the dedicated Pixel in place. Installed an F-Droid debug build of version 0.9.4 with Frosted Glass enabled after verifying the existing package, version code 149 and matching debug signing certificate. Used `adb install -r` and reopened the existing app. The opt-in was applied from a temporary Gradle init script. No app-data reset or release publication.
- [x] Extend the slider from 44 dp to 64 dp based on the user's test feedback. Preserve the response through the midpoint and use the same contrast guard. F-Droid build and targeted color tests passed. APK: `/tmp/StillShelf-0.9.4-Glass-64dp-fdroid.apk`.
- [x] Install the 64 dp build in place and reopen StillShelf. The user authorized interrupting playback on the dedicated test phone.
- [ ] Measure real scrolling at maximum strength.
- [x] First full-player checkpoint. Navidrome's title, progress and transport panel and Audiobookshelf's transport row now share a bounded cover-art backdrop, the Clear-to-Frosted strength curve and opaque mode. The effect leaves the main artwork and legacy layouts intact. Both flavors compiled and passed targeted theme tests. Verified the Navidrome full player on the Pixel using the standard F-Droid debug APK.
- [x] Limit Frosted Glass full-player treatments to the standard player on both backends. Immersive Player retains its existing artwork, contrast, color and control treatments.
- [x] Visually verify the Audiobookshelf standard full player with mocked playback. The control spacing was restored to its established layout; Immersive Player remains unchanged.
- [x] Match the ABS bottom tool styles to their existing forms: Flat stays clear, Buttons has individually frosted buttons, and Dock has one continuous frosted surface. A mocked-device screenshot and contrast test cover all styles and opposing palettes.
- [x] Apply cover frost to the ABS bottom tool popups: Speed and its Soft/Boost dialogs, Timer and its custom time dialog, Phone/output, Download confirmation, More menu and reset-progress confirmation. Chapter/bookmark tabs, rows and their menus follow the saved surface choice.
- [x] Focused Pixel instrumentation test used a mocked player and sample artwork; it checked chapter/bookmark navigation, tool popup open/dismiss, cancel paths, contrast and that playback was not started. No listening-progress or server state was used by the fixture.
- [ ] Continue ABS/NV visual verification on Desperation or mocked playback, including immersive parity and remaining player overlays.
- [x] Use the standard player's shared glass panel treatment for Navidrome Phone and Queue/Hide Queue buttons. Verified output sheet opening and queue dismissal on the Pixel. Immersive Player keeps its dedicated controls.
- [x] Add a debug-only Navidrome queue comparison. Blur background uses the current cover behind solid rows and controls. Blur rows & controls keeps the page background solid and uses bounded cover blur on the rows, now-playing header, transport bar and buttons. Verified both modes on the Pixel. Immersive Player bypasses the trial.
- [x] Keep both queue treatments per device feedback. Navidrome saves the selected mode with its appearance preferences, and both choices remain in the standard Frosted Glass queue.
- [ ] Check performance with long queues before release.
- [x] In Blur rows & controls, capture the current cover once under a solid mask. Each row, header, transport bar and button samples its own position in that source. Verified continuous color across the queue on the Pixel.
- [x] Reveal the sharp cover between the controls in Blur rows & controls. Keep the system insets and queue labels readable. Navidrome player, header and queue row overflow menus plus Phone output follow the current mode. Popup windows draw a local cover backdrop to keep their dismissal, placement and gestures. Verified the standard player menu and both queue Output treatments on the Pixel.
- [x] Set the slider direction based on device feedback. The left end uses 1 dp blur and the clearest tint that preserves text contrast. The right end uses 64 dp blur with a frost rim. A separate opaque switch disables capture and preserves the stored strength and the theme palette. Save the switch independently for each backend.
- [x] Make the upper end of the slider more visually distinct. Above 70%, increase backdrop contribution subject to the contrast guard and ramp in a brighter top rim. Both mini-players, the floating Home controls and the preview use the treatment. The radius remains capped at 64 dp.
- [x] Switch to one normal app APK for device testing. Standard `:app:assembleFdroidDebug` now exposes Frosted Glass without extra flags or a separate app ID. Release builds still default to a hidden preset. Installed the standard debug APK in place and verified the actual Navidrome Themes & styles screen shows the Frosted Glass tile and strength slider.
- [x] Add the requested Frost strength control to the preview. It increases blur radius and reveals more of the sample backdrop within a 4.5:1 text-contrast bound. The opaque fallback disables the slider. The preview uses temporary state.
- [x] Save Frost strength independently for each backend. The slider ranges from 1 dp to 64 dp with the shared text contrast guard. Unit tests cover preference round trips; the picker still hides Frosted Glass in releases.

### Next-beta companion feature: add music from the queue (Navidrome)

- [ ] Add an **Add songs** action to the expanded queue, including its empty state and a compact action when songs are already queued.
- [ ] Open a bottom sheet using the existing Phone/output sheet interaction pattern, offering **Artists, Albums, Songs, Playlists and Favorite songs**.
- [ ] Each option opens its full-library tab in **Add to queue selection mode**, reusing existing browsing and theme components. Albums means all albums, not albums restricted to an artist; Songs means the entire song library. Provide search for each destination.
- [ ] Allow drilling into artists, albums and playlists; support individual track selection and Select all within an album or playlist. Preserve pending selections across picker navigation and categories.
- [ ] Show **Add to queue (N)** with the selected track count. Confirming appends tracks after the existing queue and returns to the expanded queue without changing the playing track or interrupting playback.
- [ ] Back navigates within the picker; closing the selection flow discards unsubmitted selections. Browsing in selection mode must not accidentally start playback or replace the queue.
- [ ] Define deterministic insertion order and handling of repeated selections across categories before implementation; avoid accidental duplicate additions from selecting the same track twice.
- [ ] Handle loading, search, empty libraries/results, unavailable tracks and network failures gracefully. Respect queue edits made while the picker is open and coordinate with continuous playback.
- [ ] Verify single-song empty queue, populated queue, multi-category selection, cancellation, background playback and theme compliance on the dev phone. Include the sheet and picker in the Frosted Glass coverage register.
- [ ] Ship with the next beta work; this checklist authorizes planning only, not immediate implementation or a separate release.

### Small companion task: rename Midnight to Mono

Scheduling update: Mono and its typography fixes are completed and released in v0.9.4. The user confirmed this at continuation; historical scheduling instructions below are superseded.

- [x] Rename the shared user-visible Midnight preset to **Mono** for both ABS and NV picker/previews. Historical references in the original plan retain the old name.
- [x] Preserve its existing persisted preset ID and saved preferences. Also apply monospace to body text, alongside the existing monospace headings and labels.
- [ ] Verify existing Midnight selections reopen as Mono without resetting colors or display mode.
- [x] Rename and typography fixes released in v0.9.4; no further rename implementation is part of glass work.

- [x] Shared extensible theme definitions, semantic surfaces, geometry and typography.
- [x] Classic, Material, Midnight, Nord and Warm Vintage.
- [x] Shared Themes & styles page, independent display modes and color sources.
- [x] Custom accent/background/surface colors with derived foregrounds, saved separately per backend.
- [x] Initial shared card/player/menu/dialog migration and representative device tests.
- [ ] Continue the exhaustive ABS/NV visual consistency inventory in section 6.1 of `THEME_ARCHITECTURE_PLAN.md`. Existing migration does not mean every screen has passed visual acceptance.
- [ ] Finish broader accessibility and performance acceptance, including TalkBack and large-text traversal.
- [ ] Implement frosted glass through the staged gates below.
- [ ] Decide stable promotion separately after beta testing. Bigger layout redesigns and additional future presets remain optional, not unfinished commitments.

## 1. Agree on the visual direction

Proposed personality: calm translucent layers, soft continuous corners, crisp foreground text, a restrained edge highlight and shallow depth. This is frosted glass, rather than a simulation of liquid refraction. Keep album/book artwork and all foreground controls sharp.

- [ ] Produce light/dark examples for ABS and NV: Home with mini-player, full player, settings and one sheet.
- [ ] Compare against the same palette in other presets: glass must remain recognizable through surface treatment and geometry.
- [ ] Start with a static, softly varied theme backdrop so glass has something meaningful to reveal. Avoid animated backgrounds initially.
- [ ] Use live backdrop frost selectively on mini-player, floating navigation/header and appropriate overlay panels.
- [ ] Keep dense list rows primarily opaque or lightly tinted; do not allocate an independent live blur for every row.
- [ ] Define light mode as milky translucent surfaces and dark mode as smoky translucent surfaces. Avoid washed-out text and excessively dark stacked panels.
- [ ] Keep subtle highlights/noise optional and inexpensive. Avoid bright double borders, deep shadows, lens distortion and decorative motion in the initial release.
- [ ] Review examples with the user before expanding screen coverage.

### Coordinated background and main palette

The background is part of the preset, not an unrelated canvas behind glass panels. Establish it alongside the first glass prototype so ordinary pages, opaque cards and floating glass surfaces feel like one theme.

- [ ] Define coordinated light and dark palettes covering the main page background, ordinary surfaces, glass tint, accent and readable foregrounds. Start with a restrained cool slate/blue-gray direction; finalize colors through device previews rather than treating this suggestion as fixed.
- [ ] Use a subtle static tonal gradient or similarly inexpensive variation to give frost something to reveal. Avoid a flat backdrop that makes blur invisible, busy textures that compete with artwork, or animated backgrounds in the first version.
- [ ] Derive glass tint and opaque fallback surfaces from the same palette. Match transitions between Home, lists, settings, full player and popups; avoid isolated glass panels that look pasted onto another theme.
- [ ] Support Theme, Wallpaper and Custom color sources through the existing color engine. Custom background controls the base canvas, custom surface controls coordinated panel tint/fallback, and custom accent controls emphasis; derive any tonal variation without overriding those choices.
- [ ] Keep artwork-dependent color changes optional and out of the initial baseline; opening a different book or song should not unexpectedly replace the user's selected main palette.
- [ ] Preview light/dark backgrounds with glass and ordinary surfaces together on both ABS and NV, including saturated custom colors and missing artwork. Verify contrast against the final composited result.

### Android design contract

Google documents blur mechanisms and Android component behavior; it does not prescribe a complete frosted-glass theme. The visual personality below is our design choice, constrained by those platform recommendations. Haze demos are effect references, not an Android UI specification.

- [ ] Keep existing Android/Material dialogs, bottom sheets, menus, navigation, focus, pressed feedback, accessibility semantics, Back handling and window insets. Change their surface treatment through shared theme adapters.
- [ ] Reuse existing layouts and component lifecycles. Do not introduce a separate overlay framework, new gestures, desktop window chrome or liquid-lens animations for this theme.
- [ ] Pair blur with a translucent color layer and readable foregrounds. Provide an opaque coordinated fallback whenever blur is unavailable, disabled or too expensive. Android window-blur availability is separate from an in-app renderer's capabilities.
- [ ] Preserve modal scrims and focus containment; translucency must not allow interaction with obscured controls. Verify keyboard/IME placement, dismissal and nested sheet transitions.
- [ ] Frost the visible panel shell once. Avoid stacking blur on every child row, button and nested card; retain clear control states and destructive-action contrast.
- [ ] Treat all app-owned popup families as part of the design, including Phone/output, Timer and Speed. Separate rendering roots require a proven sampling approach or a documented coordinated fallback, never an accidentally unstyled window.
- [ ] Leave Android-owned permission dialogs, system output/device interfaces, notifications and other system UI under platform control.

Platform references: [Android window blur guidance](https://source.android.com/docs/core/display/window-blurs), [Compose Material bottom sheets and lifecycle](https://developer.android.com/develop/ui/compose/components/bottom-sheets), and [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).

## 2. Research findings and implementation decision

Confirmed distinctions:

- Compose `Modifier.blur` blurs a composable's own content. Applying it to a card would blur its text and icons; it is not sufficient for live backdrop glass. Uniform Compose blur requires Android 12/API 31 or newer. [Android Compose blur documentation](https://developer.android.com/develop/ui/compose/graphics/blur/overview).
- Android window background blur and blur-behind are cross-window effects, useful for floating windows but different from blurring content behind an individual in-app card. Support can vary and availability can change at runtime; apps need a readable fallback. Do not translate platform pixel-radius examples directly into Compose dp defaults. [Android window blur documentation](https://source.android.com/docs/core/display/window-blurs).
- Haze is an Apache-2.0 Compose effects library with separate Blur and Glass modules. Its current documentation lists Android support, but library support alone does not guarantee identical rendering or performance on every OS/device. [Haze documentation](https://chrisbanes.github.io/haze/latest/), [source repository](https://github.com/chrisbanes/haze).

Recommendation, subject to a prototype: evaluate Haze's backdrop-blur path first against a small native RenderEffect-based prototype. Avoid building a custom general-purpose capture/blur engine without measured justification. Refraction/Glass effects are outside the first release.

- [x] Record current Compose BOM, Kotlin, AGP, minSdk and rendering APIs from the actual branch (A1 above).
- [ ] Check the exact stable Haze artifact/version, Compose/Kotlin compatibility, transitive dependencies, license and behavior on our supported API range. Pin the chosen version; do not adopt a new beta Compose API just because current documentation mentions it.
- [ ] Read the chosen version's source/effect/fallback/performance documentation; verify actual supported paths rather than assuming the latest web examples match our dependencies.
- [ ] Prototype one source and one small frosted panel with scrolling content behind it.
- [ ] Verify sharp text, rounded clipping, moving artwork, popup placement and no self-capture feedback.
- [ ] Compare render cost, integration complexity and APK impact. Choose the approach only after inspecting device traces.
- [ ] Establish an explicit go/no-go checkpoint: use a styled opaque fallback if the effect is unreliable or too costly.

## 3. Extend the shared architecture

- [ ] Add a stable Frosted Glass preset ID and registry entry, with safe handling by older/unknown-preset preference paths.
- [ ] Introduce semantic glass roles and tokens: backdrop source, tint, opacity, blur strength, corner treatment, edge highlight, fallback surface and foreground policy.
- [ ] Keep blur implementation behind shared adapters/CompositionLocals. Screens select a semantic role; they must not branch on the preset name.
- [ ] Make the opaque fallback a first-class renderer using the same geometry and color identity.
- [ ] Define a source per appropriate rendering root, shared by nearby effects. Do not capture the whole app independently for each card.
- [ ] Map ABS RootScaffold, NV root, mini-players, full players and lyrics windows before wiring effects.
- [ ] Treat dialogs, popup windows and modal sheets as separate rendering roots. Prove cross-root behavior; use local sources or fallback where content cannot be sampled safely.
- [ ] Preserve platform focus, Back, drag handles, predictive Back, insets and existing sheet animations. Never draw a frame on the unpositioned outer sheet modifier.
- [ ] Ensure theme switching disposes effects and releases retained layers; non-glass presets must incur no blur work.

## 4. Color and accessibility policy

- [ ] Retain Theme colors, Wallpaper colors and Custom colors, independently for each backend.
- [ ] Derive glass tint from the resolved palette; define how user-selected surface color maps to tint and fallback.
- [ ] Compute foregrounds against the final composited surface, not merely the uncomposited tint. Add a sufficiently opaque text-bearing layer when the backdrop is unpredictable.
- [ ] Verify readable text/icons over black, white, saturated, patterned, missing and changing artwork. Target at least 4.5:1 for normal text and 3:1 for large text/essential graphics where applicable.
- [ ] Provide a simple Reduce transparency setting, including explanatory fallback behavior. Decide its scope explicitly; proposed default is per backend to match existing appearance preferences.
- [ ] Adapt to supported system accessibility/power signals where available without assuming all Android versions expose a standard Reduce transparency API.
- [ ] Preserve 48 dp touch targets, visible selection/focus, TalkBack labels and large font behavior.
- [ ] Handle light/dark/system changes and system-bar contrast without briefly displaying unreadable surfaces.

## 5. Compatibility and performance gates

- [ ] Define the initial baseline: real blur on a verified supported hardware path, styled opaque frost elsewhere. API 31 alone is not a performance guarantee.
- [ ] Test the app's minimum supported Android version, an API 31 device/emulator and a recent physical device. Include a modest GPU when available.
- [ ] Test battery saver and runtime blur loss. Window blur availability must not be used as a proxy for an unrelated in-app renderer's capability.
- [ ] Profile repeated scrolling, opening/closing player/sheets, artwork changes and rapid theme switching with Perfetto/frame timing. Compare a release/profileable baseline with identical content.
- [ ] Set and record frame-time/jank, memory and energy acceptance thresholds before expanding coverage; report measurements instead of inventing universal limits.
- [ ] Bound blur regions and quality; avoid excessive radii, layered full-screen blurs and repeated captures in lazy lists.
- [ ] Confirm static paused screens do not continuously invalidate. Dispose all visual work when the UI is offscreen/backgrounded; playback services must not depend on a rendering effect.
- [ ] Stress long queues, large libraries, nested overlays and repeated navigation for memory growth or retained artwork.
- [ ] Keep both flavors equivalent visually without changing app IDs, certificates, signing, release packaging or updater permissions.

## 6. Staged implementation and beta checkpoints

- [ ] A: isolated rendering prototype and measured renderer choice. No selectable unfinished preset.
- [ ] B: theme definition, preference persistence, light/dark palettes, fallback and accurate preview.
- [ ] C: shared mini-player and navigation treatment on ABS and NV, preserving all gestures/actions.
- [ ] D: full-player panels, queue/chapters/bookmarks and immersive-player interaction. Decide when existing immersive artwork remains authoritative.
- [ ] E: settings groups, menus/dialogs/sheets and relevant detail panels through shared adapters. Audit dense lists for accidental redundant frosting.
- [ ] F: complete the coverage matrix and user testing on the dedicated beta device.
- [ ] Commit focused checkpoints; publish beta only when a usable, coherent stage passes its checks. Keep existing selections unchanged until the user chooses glass.
- [ ] Stable promotion requires a separate review and explicit release instruction.

## 7. Acceptance checklist

| Area | ABS | NV |
| --- | --- | --- |
| Picker, preview, immediate switching, reset and restart persistence | [ ] | [ ] |
| Home shelves, list/grid rows, portraits and artwork | [ ] | [ ] |
| Mini-player, navigation, scrolling headers and search | [ ] | [ ] |
| Full player and immersive/non-immersive variants | [ ] | [ ] |
| Chapters/bookmarks or queue/lyrics | [ ] | [ ] |
| Collections/playlists, downloads and empty/error states | [ ] | [ ] |
| Podcasts or music/internet radio | [ ] | [ ] |
| Menus, warnings, dialogs and nested Speed/Timer/Output sheets | [ ] | [ ] |
| Opposing custom colors, wallpaper colors, light/dark/system | [ ] | [ ] |
| Reduced transparency, older-device fallback and large text/TalkBack | [ ] | [ ] |
| Playback, output routing, notification/media session and backgrounding | [ ] | [ ] |

Tested slice on 2026-12-01: Audiobookshelf's standard player and chapter/bookmark sheet were exercised on the connected Pixel with mocked playback. The tool styles retain their intended shape: Flat stays clear, Buttons frost each button, and Dock frosts one shared bar. Speed/Soft, Timer/custom time, Output, cancelled Download, More/reset confirmation, and chapter/bookmark navigation were exercised. An Immersive Player fixture check confirmed its light labels and independent presentation. The table remains unchecked because this does not complete each backend's full-surface, accessibility, fallback and live-user coverage.

- [ ] Add meaningful regression tests for source/effect lifecycle, fallback selection, preference round trips and real overlay interactions. Keep deterministic test applications and avoid real file I/O in view-model fixtures.
- [x] Run both flavor debug Kotlin compilation and unit suites plus safe mock-only device tests without clearing/uninstalling app data; replace-installed only the single F-Droid debug APK on the Pixel.
- [ ] Use a disposable book or _Desperation_ for playback testing; never alter _It_'s progress.
- [ ] Preserve recent request ordering fixes and existing theme behavior.
- [ ] Review the final diff and unresolved limitations before each release. Bump version name/code once before the shipment commit; build signed release artifacts from beta and verify the F-Droid ZIP.

## 8. Surface coverage register — required before declaring completion

Implementation update (2026-12-01): the shared `AppDropdownMenu` path captures the actual host-window pixels behind anchored and standard popup menus when live frost is available. App-owned `ActionConfirmation`, shared `ThemedAlertDialog`, and `ThemedBottomSheet` use the same bounded popup surface; player overlays continue to use player artwork through `LocalPlayerPopupArtwork`. Capture failure and unsupported devices retain the coordinated opaque treatment. A Pixel crash on menu open traced to recycling a bitmap while Compose still held its draw reference; popup snapshots are now left to GC after the UI drops them. The Pixel 10 synthetic menu sampling test passed after this fix with no fatal bitmap entry in the device log. Warning-dialog cancel/confirm and bottom-sheet Back dismissal tests passed. Both flavor Kotlin compilation and both debug unit suites passed under JDK 17. New dialog/sheet pixel sampling, nested player popups, fallback and the wider coverage matrix remain open.

Menu transition update: the user confirmed global menu backdrop blur is visible on both ABS and NV but initially flashed and then felt less fluid than player menus. The shared adapter now captures the host window before composing the popup, then crops that frame to the measured menu bounds. This removes the blur callback from the popup entrance animation. The Pixel synthetic menu capture test passed; the latest F-Droid debug APK is installed in place with app data preserved. Verify entrance smoothness on both backends.

Picker-sheet update (2026-12-01): the ABS Add to Collection and NV Add to Playlist sheets use the shared themed bottom-sheet adapter. They keep the sheet shell and section labels frosted while grouped playlist/collection rows remain opaque for readable artwork and text. To avoid the opaque-to-frost flash seen in the user screenshots, the shared adapter captures the host activity before enabling its blur layer and supplies the captured frame to the sheet surface; per-surface capture waits for this pre-capture rather than racing it. The ABS book picker and NV song/album/playlist picker now also pass their selected cover art as a reliable frost source, falling back to host-window capture when artwork is unavailable. Both flavor debug unit suites passed under JDK 17 and the F-Droid debug APK assembled. Visual confirmation remains pending; no install was performed after the user reported lost account state.

Book-detail update (2026-12-02): the shared ABS book detail route has the persisted “Blur background” / “Blur rows & controls” choice on its Chapters and Bookmarks tabs. Books opened from author, series and subseries lists use the same route, so the two frosted text cards cover all of those entry points. In “Blur rows & controls,” the cover stays clear and title/author/metadata and About/details/genres sit in separate frosted cards; those cards are absent in “Blur background.” This replaces the experimental per-text cover sampling. Cross-backend audit: NV queue rows and its now-playing panel already use frost in the corresponding mode; NV album, artist and playlist detail screens keep artwork separate from text and do not expose that clear-cover backdrop, so the contrast cards are not applicable there. The ABS Podcasts settings header uses standard-sized shared Back and Home controls. Both flavor unit suites passed and the F-Droid debug APK assembled under JDK 17 after this card regrouping. Visual review remains pending; the APK was not installed, so phone data and sign-ins were untouched.

Artwork-backed list update (2026-12-02): shared `ThemedCardRow` now follows the saved “Blur rows & controls” choice across both backends and uses the same persisted slider strength. Rows with artwork sample and blur their own current thumbnail while leaving row content sharp; rows without artwork still receive the frosted surface tint. Wired book rows in author/series/subseries, collection, playlist, genre/narrator facets and search; author/narrator portraits; Navidrome album, artist, playlist, track and download rows; and podcast show/episode rows. Moved row content padding inside the sharp content layer so the artwork and frost fill the complete rounded card, including the previous inset margin. Existing Flat, “Blur background,” and opaque-fallback behavior remains gated by the same preference checks. Both flavor unit suites passed and both debug APKs assembled under JDK 17. Installed the F-Droid debug APK in place with `adb install -r`; `firstInstallTime` and `dataDir` remained unchanged. No listening was triggered. Visual confirmation of the full-card coverage remains pending; this is not a claim that every hand-built list or screen-family coverage audit is complete.

### User-reported list coverage gaps (2026-12-02)

These screenshot-confirmed Navidrome surfaces still need individual implementation and visual review. Keep their row artwork sharp, place the row's artwork behind its full card, and use the saved blur strength and “Blur rows & controls” selection. Mark each item only after implementation and a device check.

Source/device audit (2026-12-02): `ArtistRow`, `AlbumRow`, `TrackRow`, and `PlaylistRow` already pass their artwork into `ThemedCardRow`; the browse, detail, downloaded, favorite, and playlist-content screens reuse those row components. `PlayerQueueRow` already follows the shared row/background choice. The queue screenshot showed “Blur background” selected, which intentionally leaves the queue rows opaque; the rows were then checked with “Blur rows & controls” active. Internet-radio rows use their station placeholder as the row backdrop. Music Radio rows now fall back to the currently playing cover because they have no cover thumbnail. The checklist below records completed source and device checks separately.

- [x] Artists browse rows — device checked with “Blur rows & controls” active.
- [x] Artist detail album rows — device checked; album cover remains sharp over the blurred row.
- [x] Album detail track rows — device checked; shared track row frosts with the selected mode.
- [x] Albums browse rows — shares the device-checked `AlbumRow` backdrop treatment.
- [ ] Music Radio rows, including library and genre cards — icon-only rows now fall back to the currently playing cover; device confirmation in “Blur rows & controls” remains pending.
- [x] Internet Radio station rows — device checked; the local station image now fills the frosted backdrop.
- [x] Newest Albums rows — shares the device-checked `AlbumRow` backdrop treatment.
- [x] Songs browse rows — shares the device-checked `TrackRow` backdrop treatment.
- [x] Downloaded album/track rows — shares the device-checked album and track rows.
- [x] Favorite Songs rows — shares the device-checked `TrackRow` backdrop treatment.
- [x] Playlists browse rows — device checked with the playlist art mosaic behind each row.
- [x] Playlist detail song rows — shares the device-checked `TrackRow` backdrop treatment.
- [x] Queue “Up Next” song rows — device checked; shared cover continuity, sharp row text and artwork.

- [x] ABS narrator rows — summaries now retain a representative book cover and pass it to the shared frosted row; both flavor builds and unit suites passed. Visual check on the ABS library remains pending.
- [x] ABS genre rows — summaries now retain a representative book cover and pass it to the shared frosted row; both flavor builds and unit suites passed. Visual check on the ABS library remains pending.
- [ ] Continue investigating the ABS-only report of books stuck at 0% without starting, canceling, or removing any download. The badge is download progress. Device logcat has earlier Android DownloadManager timeouts to the saved ABS endpoint `192.168.86.35:13378`; those requests retried before receiving bytes. Later, the phone could open a TCP connection to that host/port, and a read-only HTTP HEAD from the development host returned 200 for the ABS base URL. No newer DownloadManager failure entry was present in the captured log buffer. This points to intermittent behavior or a DownloadManager-specific audio request issue, but the cause is not established. The user reports NV downloads work normally. Do not change existing download records or listening progress while diagnosing.

### Browse layout and Music Radio follow-up (2026-12-02)

- [x] Add independent, persisted Grid/List controls to ABS Collections and Playlists browse pages. Both modes keep existing create/rename/delete actions; List mode uses the collection/playlist artwork behind the full frosted row. Both F-Droid and GitHub debug Kotlin compilation and APK assembly passed.
- [ ] Verify both ABS browse layouts on the phone after the user opens the pages.
- [x] Use the current playback cover as the Music Radio row backdrop, since the rows have no cover art; both flavor Kotlin compilation and APK assembly passed.
- [ ] Verify Music Radio rows on the phone in “Blur rows & controls” mode.
- [x] Replace-installed the F-Droid debug APK on the existing app. `dataDir` and `firstInstallTime` stayed unchanged; no download entry or listening progress was modified.

### Home, customization, settings and navigation frost (2026-12-02)

The user asked to extend the same slider-controlled Frosted Glass treatment across the library navigation panels, Customize screens, settings cards, and top navigation controls in both backends. These items are intentionally tracked separately by backend; shared components may satisfy both entries. A launch crash revealed that an inline `hazeChild` reused the app-wide Haze source while drawing its content. Recovery now gives inline surfaces a separate Haze state and sibling source; the existing player source and Frosted Glass preset remain intact. The shared inline source now draws the active mini-player's cover once across the full viewport, so all eligible cards sample one continuous image rather than repeating individual thumbnails. A theme-colored canvas masks the image everywhere outside those glass surfaces. The shared backdrop is independent of “Blur rows & controls”; that choice remains limited to the row/control effects it already owns. With no playback artwork, inline surfaces fall back to the flat themed backdrop. Visual behavior and performance still need verification before these items can be marked done. Do not change download behavior in this slice.

| Surface | ABS | NV | Notes |
| --- | --- | --- | --- |
| Home/library destination panel and its surrounding card | [ ] | [ ] | Sibling source is in place; verify live behavior and cost. |
| Home search and overflow actions above the destination panel | [ ] | [ ] | Same sibling source; verify live behavior and cost. |
| Customize tabs and tab content container | [ ] | [ ] | Includes Lists/Personalized tabs and their content cards. |
| Customize row toggles/check circles, reorder affordances, and confirmation action | [ ] | [ ] | Check glyph now uses theme `onSurface` ink in both backends (dark ink on light, light ink on dark); verify after build. Preserve interactions, reorder behavior, and layout. |
| Customize Back and Home controls | [ ] | [ ] | Shared navigation treatment; verify live source and layout. |
| Settings root groups and controls | [ ] | [ ] | Product mode, appearance, playback, player controls, downloads, etc. |
| Settings sub-pages | [ ] | [ ] | Themes & styles, equalizer, advanced/diagnostics, servers, lyrics, podcast settings, statistics, and About where applicable. |
| Top navigation actions across browse, detail, search, and settings pages | [ ] | [ ] | Shared navigation button; verify live source and spacing. |
| Listening Statistics home summary and detail cards | [x] | [x] | ABS summary/detail cards and NV summary/metric/detail cards use the shared slider-controlled frosted panel treatment; device verification remains open. |
| Empty-state messages on clear/unblurred artwork backgrounds | [ ] | [ ] | In “Blur rows & controls” mode, give messages such as “No bookmarks yet” the same readable frosted card as About. |
| Opaque fallback and non-Frosted presets | [x] | [x] | No blur outside Frosted Glass; opaque toggle stays opaque. |
| Device verification for this surface family | [ ] | [ ] | Check light/dark, slider endpoints, and opaque fallback without clearing app data. |

- [x] Provide a separate sibling Haze source for inline frost while preserving the player source. It currently draws the app background color; verify real backdrop behavior, render cost and opaque fallback before expanding.
- [ ] Implement shared top-navigation frost through `ThemedNavigationButton`; preserve existing sizes and handlers. ABS `BackTitle` has a 12 dp Back/Home gap; NV shared pinned/detail headers now have an 8 dp gap.
- [ ] Frost the ABS and NV home/library destination panels and toolbar actions in “Blur rows & controls” mode.
- [ ] Frost both Customize screens, including tabs, content containers, visibility check circles and navigation actions. Reorder handles remain sharp.
- [ ] Frost ABS settings groups and applicable sub-pages: Settings, About, Advanced diagnostic logging, Themes & styles, Podcast settings, Listening Statistics settings and server management.
- [ ] Frost NV settings groups and applicable sub-pages: Settings, About, Advanced/diagnostics, Equalizer, Listening settings, Lyrics Sources and server management.
- [ ] Put empty-state messages on clear artwork backgrounds into a shared slider-controlled frosted card in both ABS and NV.
- [ ] Audit remaining custom top bars and settings cards outside the shared components.
- [x] Compile and assemble both F-Droid and GitHub debug flavors. APKs: `app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk` and `app/build/outputs/apk/github/debug/app-github-debug.apk`.
- [x] Replace-install the F-Droid debug APK with `adb install -r` on the connected Pixel 10. The package data directory remained `/data/user/0/com.stillshelf.app`, and `firstInstallTime` remained `2026-12-01 23:16:23`; no app data was cleared.
- [ ] Visually verify this surface family on the phone in Frosted Glass / “Blur rows & controls”, including light/dark, slider endpoints and opaque fallback. No playback/download state was changed during install.

Expand this register during the code inventory, linking each actual component/file and shared adapter. It complements section 6.1 of [the original theme plan](THEME_ARCHITECTURE_PLAN.md); it does not replace the remaining existing-theme compliance sweep. These are planning targets, not claims that the implementation has already been audited.

Treatment key: **Frost** = live backdrop blur plus tint when supported; **Tint** = coordinated ordinary surface without live blur; **System** = platform-owned appearance. Every Frost target must also have a tested opaque fallback. Record intentional exceptions with a reason.

| Surface family to enumerate | ABS | NV | Planned treatment |
| --- | --- | --- | --- |
| Mini-player, adjacent Home control and floating navigation shell | [ ] | [ ] | Frost shell; sharp artwork, text and controls |
| App bars, collapsing headers and search overlay | [ ] | [ ] | Selective Frost where content scrolls underneath; otherwise Tint |
| Full player, immersive/non-immersive controls and bottom tool variants | [ ] | [ ] | Selective Frost panels; preserve Flat/Buttons/Dock semantics |
| Phone/output picker and any app-owned device-selection sheets | [ ] | [ ] | Frost shell |
| Speed, Timer, custom timer and related nested sheets | [ ] | [ ] | Frost shell wherever present |
| Queue, chapters, bookmarks, lyrics and player overflow panels | [ ] | [ ] | Frost floating shell; Tint dense rows |
| Overflow/context menus, including Home, item, download and player menus | [ ] | [ ] | Frost shell; shared menu adapter |
| Warnings, destructive confirmations, errors and informational dialogs | [ ] | [ ] | Frost shell with sufficient tint for reliable readability |
| Collection/playlist pickers, creation/edit dialogs and bookmark editors | [ ] | [ ] | Frost shell wherever present |
| Sort/filter, server/library selectors and customization panels | [ ] | [ ] | Frost floating shell; Tint inline controls |
| Theme/color pickers, settings groups and statistics panels | [ ] | [ ] | Frost floating pickers; Tint ordinary page groups |
| Home shelves, book/album/song lists, grids and author/artist portraits | [ ] | [ ] | Slider-controlled artwork frost in “Blur rows & controls”; palette tint otherwise |
| Collection, playlist, downloaded and favorites pages | [ ] | [ ] | Tint content; Frost their floating menus/dialogs |
| Podcasts and episodes / music radio and genre radio | [ ] | [ ] | Tint content; Frost their floating menus/dialogs |
| Loading, empty, offline and failure states | [ ] | [ ] | Match the containing surface and maintain legibility |
| System permission dialogs, system routing UI and media notifications | [ ] | [ ] | System; verify integration without custom restyling |

For each row, mark unavailable backend features N/A with a reason rather than inventing new functionality. Add newly discovered popup families to the register before implementation is considered complete.

- [x] Inventory shared menu/dialog/sheet component ownership, separate popup window boundaries and theme hooks before this slice. Reuse `FrostedPopupSurface` so future app-owned overlays inherit the treatment; the broader screen-family inventory remains open.
- [ ] Prototype the mini-player and a real player sheet on both backends first; prove sharp text, source sampling, clipping, transitions and fallback before expanding the effect.
- [ ] Verify every popup family opening and closing from the full player: no ghost outlines on underlying roots, detached borders, stale captures or doubled scrims.
- [ ] Keep edge highlights clipped to the actual visible shape during drag/animation. Flat rows stay flat; individual buttons and panel shells keep distinct ownership.
- [ ] Capture actual Android device evidence for each applicable family in light, dark and opaque fallback modes, including custom colors. Browser demos and mockups do not count as acceptance evidence.
- [ ] Check motion/scrolling as well as still screenshots, plus large text, TalkBack, keyboard and Back dismissal on representative overlays.
- [ ] Review any intentional opaque exceptions together and document them. Do not equate consistent theme coverage with live blur on every surface.
- [ ] Complete the register and performance/accessibility gates before calling the theme finished; release through beta first for dedicated-device feedback.

## Decisions for the prototype

Proposed defaults: selective live frost, static palette-derived background, clear ordinary cards for dense lists, no refraction, automatic supported-device fallback plus a manual Reduce transparency setting. Exact opacity/radius values and renderer/library choice remain intentionally unset until the prototype is measured. No implementation begins merely because this plan exists.

## User-reported visual fix queue (2026-12-02)

- [ ] Status bar backdrop on ABS and NV: code now paints the themed background through the transparent system-bar inset; verify it no longer turns black in the installed debug build.
- [ ] Listening Statistics summary/detail cards on ABS and NV: cards use the shared slider-controlled frost surface. NV Trends cards now inset content 12 dp horizontally on card-based presets, preserving Classic and Material spacing; verify text clearance and cover sampling on device.
- [ ] Nord preset, ABS full-screen player, Buttons tool style: remove the continuous shadow visible behind the whole row. The parent row now has zero elevation, controls have 8 dp separation, and no new per-button shadow was added; verify the row shadow is gone.
- [ ] Classic, Mono, Warm Vintage, Nord and Frosted Glass presets, Podcasts list and show detail: reserve 56 dp slots around Search, Filter, Refresh and overflow controls (48 dp buttons centered in each slot) so the buttons retain visible gaps in every preset. Keep the existing Back/title spacing and match the Original Material reference. Device verification remains open.
- [ ] Navidrome Playlists header: keep the overflow and Add actions at the shared 8 dp spacing. Removed the extra 10 dp spacer that combined with the shared header gap; verify in the app.
- [ ] Audiobookshelf Playlists header: add the shared 8 dp gap between the grid/list toggle and Create Playlist controls across all theme presets; verify in the app.
- [ ] Audiobookshelf Collection and Playlist contents headers: Back and grid/list controls now use the shared playback-cover artwork frost, independent of the queue-row blur setting. Verify against the current cover in Frosted Glass; the app canvas remains theme-colored.
- [ ] Audiobookshelf Listening Statistics: Activity tab/range chips, library/year dropdown triggers and History's Load more action each use their own clipped playback-cover frost; Listening Patterns metric cards use the shared slider-controlled frosted surface. Classic and Material retain their no-panel layout; verify blur bounds and spacing on device.

### Playback action artwork frost and shared list navigation follow-up (2026-12-03)

- [x] NV Albums browse, list and grid: Play and Shuffle have separate clipped surfaces backed by the currently playing cover; visual device check remains open.
- [x] NV Songs browse: Play and Shuffle have separate clipped cover-backed surfaces; visual device check remains open.
- [x] NV artist detail: Play Artist Radio uses the same cover-backed action treatment; visual device check remains open.
- [x] NV album and playlist details: Play and Shuffle have separate clipped cover-backed surfaces; visual device check remains open.
- [x] NV Music Radio: All Library Radio and genre action rows fall back to the currently playing cover instead of a placeholder backdrop; visual device check remains open.
- [x] ABS browse audit: no bulk Play/Shuffle controls were found in tab/list screens; thumbnail-backed item rows remain covered by the shared row artwork rule.
- [ ] Device check these Play/Shuffle and Music Radio surfaces in Frosted Glass with playback art present, then confirm they stay theme-matched in other presets.
- [x] Add the shared themed scroll-to-top control across ABS and NV lists, including browsing grids/lists, book detail content, podcast and player lists, statistics, settings, customization, and auth pickers. It follows each screen's list state and selected theme. Device verification confirms the NV Songs and ABS Books lists return to the top; the ABS book detail page uses a scroll-offset trigger because its long content is composed within one lazy item.

### Empty-state artwork frost coverage (2026-12-03)

Use a contextual cover when that screen has one; otherwise use the current playback cover. Keep the Frosted Glass page background unchanged, clip the artwork blur to the empty-state surface, and keep non-frost presets' existing appearance. This treatment is independent of the fullscreen player's “Blur rows & controls” switch.

- [x] NV fullscreen player queue: “Nothing up next” panel uses the current track artwork.
- [x] ABS book/player detail: chapter and bookmark empty states; player sheet chapter, bookmark, and description empty states use book artwork when available.
- [x] Podcast episode/show detail: no-chapters and no-episodes states use show artwork; chapter message remains “No chapters available”.
- [x] NV shared `EmptyCard` and no-artist/download panels: playlist, song, radio, favorite, album, artist, search, picker, and download empty states use local artwork when available, otherwise current playback artwork.
- [x] ABS and NV inline empty messages across Home, browse/facet lists, Podcasts, servers/library selection, diagnostics, output selection, and no-data statistics use the shared empty-state surface.
- [ ] Device check empty states in Frosted Glass with and without playback art, and confirm other presets retain their prior appearance.
