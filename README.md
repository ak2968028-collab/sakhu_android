# Sakhu Wood — Native Kotlin Android App (Jetpack Compose)

Professional, single-screen interactive **AutoCAD-style real-scale wood frame planner** and **quotation PDF / WhatsApp sharing** Android app built in **100% Kotlin + Jetpack Compose (Material 3)**.

> Previous Flutter version is preserved in git history (`git show be9cd73`).

## Key Features

- **Full-Page AutoCAD-Style Real-Scale Drawing Plane**
  - True architectural coordinate space in **real inches** (`12" = 1'-0"`), origin `(0', 0')` at the floor baseline.
  - Dynamic **top & left architectural rulers** with zoom-adaptive ticks (`1"`, `3"`, `6"`, `1'`, `2'`, …).
  - **Two-finger pinch-to-zoom & pan** in every tool mode; smooth thumb-clear drawing cursor.
  - **AutoCAD Object Snap (OSNAP)**:
    - `END □` (Green) — exact endpoint snap
    - `MID △` (Cyan) — exact midpoint snap for center mullions/bars
    - `INT ✕` (Teal) — bar intersection snap
    - `TEE ◇` (Amber) — on-bar T-joint snap
  - **OTRACK dashed alignment guides**, **90° Ortho Lock**, configurable **grid snap** (`1"`, `3"`, `6"`, `12"`), **Chain / Polyline draw mode**, and **direct exact length entry (`Type Len`)**.
  - **Connected Line & Joint Indicators**:
    - Corner / L-Joint (emerald halo node)
    - T-Junction / Cross-Joint (teal double-ring node)
    - Open / Unconnected End (amber hollow ring)
    - Enclosed frame panels shaded automatically
  - **Real-Scale Timber Cross-Section Rendering** (toggle proportional thickness vs. wireframe)
  - **Parametric Resize with Connected Stretch** — tap any bar to edit exact Feet/Inches with connected corners staying locked & real-scaled; drag AutoCAD grips in `Select` mode.
  - **Undo / Redo** stack + 7 ready real-scale templates (`Blank`, `U-Door`, `Full Box`, `Double Door`, `Win 1-Bar`, `Win 2-Bar`, `Vent Grid`).
- **Mobile UI** with a code-drawn wood-grain theme; scrollable `Home` with frame templates, shop tools and a shareable rate card.
- **Quotation options**: discount %, GST %, labour, transport, advance, notes, and switches for the PDF sections.
- **Engineering-style A4 PDF & WhatsApp sharing**
  - Ruled item table, totals with amount in words, to-scale elevations with dimension lines, cutting list, bank details and signatory.
  - **One-tap WhatsApp PDF sharing** via `FileProvider` (targets the customer's chat when a phone number is filled).
  - Built-in zoomable A4 `PdfRenderer` preview + Android `PrintManager` + WhatsApp text + clipboard copy.

## Build & Test

Toolchain in `~/development` (JDK 21, Android SDK 34/35/36):

```bash
export JAVA_HOME=~/development/jdk21
export ANDROID_HOME=~/development/android-sdk
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew testDebugUnitTest assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`
