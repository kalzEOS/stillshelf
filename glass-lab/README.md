# Isolated glass reference

Opt-in native RenderNode/RenderEffect experiment. The package is
`com.stillshelf.glasslab`, independent of StillShelf. It has no app dependency,
permissions, playback, accounts or persisted state. Normal builds do not include
this module. Enable it with `-PglassLab=true`. Open **Compose frost comparison**
in the lab to try Haze 1.0.2 with the synthetic backdrop and a Material modal
sheet. The sheet uses the opaque palette. The Haze panel also uses opaque
fallback on API 31 and below, in power saver at launch, and when toggled.

```sh
rtk err ./gradlew -PglassLab=true :glass-lab:testDebugUnitTest :glass-lab:connectedDebugAndroidTest
```

The synthetic scene records one source. A bounded effect samples that source,
with a blur margin and a rounded output clip. Text is drawn afterwards and never
captured. Unsupported APIs, software rendering, power saver and reduced
transparency use the same opaque panel geometry. Detaching or entering fallback
discards display lists. No animation runs on idle screens. This is a reference
experiment, not a proposed production capture engine or finished theme.

The device test covers both palettes, opaque pixel coverage, a sampled frost
pixel, movement, recreation and diagnostic frame costs. It saves screenshots and
frame samples to the lab's external files `evidence/` directory. Gradle may remove
the test packages afterwards; to retain evidence, install both lab debug APKs,
run the instrumentation runner directly, then pull that directory. Never install,
clear or uninstall the StillShelf package to run this experiment.

FrameMetrics TOTAL_DURATION samples include warmup and use a debug build. They
are diagnostics, not GPU-time measurements or evidence of production jank,
energy, accessibility or release performance acceptance. Compare Haze and a
Compose-hosted source, real modal roots, lower APIs and profileable builds before
choosing the production renderer. The lab intentionally has no selectable theme.
