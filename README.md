<p align="center">
  <img src="art/icon-512.png" width="132" alt="Silicon app icon" />
</p>

<h1 align="center">Silicon</h1>

<p align="center">
  <strong>See what your phone is really doing.</strong><br/>
  A live hardware and process monitor for Android — built with Jetpack Compose.
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/artinteymouri0-web/silicon?style=flat-square&color=FF7A45" /></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-6FE0A6?style=flat-square" />
  <img alt="Kotlin 2.1" src="https://img.shields.io/badge/Kotlin-2.1-4FD6E8?style=flat-square" />
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-8EA6FF?style=flat-square" />
</p>

---

## Why Silicon

Most "phone optimizer" apps show invented numbers and a big green "boost" button.
Silicon does the opposite: it reads the kernel and Android system APIs directly,
shows the real numbers, and tells you honestly when a value is unavailable.

- **First-launch guided tour** — a self-advancing, four-part introduction to Live,
  Processes, Hardware and privacy. Each chapter has its own living hero illustration
  (heartbeat trace, task packets, circuit pulses, containment arcs), a slowly tilting
  glass tile, orbiting icon badges with trails, drifting aurora glows, liquid progress
  segments, a breathing call-to-action and layered parallax text, then a smooth
  hand-off into the dashboard. Replay it anytime from the Hardware tab.
- **Live telemetry, once per second** — CPU load with a 60-second history, per-core
  usage and clock, memory breakdown (used / cached / free), battery and temperatures.
  Network throughput is measured four times a second so the download/upload readouts
  and their scrolling graphs move smoothly instead of stepping once per second.
- **Exact hardware identity** — reads `ro.soc.model` / `Build.SOC_MODEL` and matches it
  against a curated SoC database (Snapdragon, Dimensity, Exynos, Tensor, Kirin) for the
  marketing name, GPU, process node and launch year. Unknown platforms keep their raw
  identifiers instead of guessing.
- **A real 3D chip** — the Hardware tab draws the SoC package and die entirely in Compose
  Canvas: etched brand/model/node, travelling pin pulses, orbiting sparks and a light sweep.
  Drag the die to tilt it; release and it springs back.
- **Process control** — lists processes with app icons, PID, threads, RSS, CPU%, CPU time
  and start time. Search, filter (All / Apps / System), sort and stop apps. Core system
  processes are locked. Tap any process for RAM share; with root/Shizuku the detail sheet
  also lists its bound services and wake locks. On wide screens the list and detail pane
  sit side by side.
- **Live insights** — battery drain/charge rate per hour with time-to-empty/full estimates
  (measured trend, fuel-gauge fallback), thermal level and frequency-cap (throttling)
  detection, Wi-Fi RSSI and local IP. Core clusters are grouped by performance tier and
  open into per-core detail.
- **Stability lab** — saturates every online core for 30 s to 3 minutes while charting
  real load, average clock and peak temperature twice per second, then scores sustained
  clock (how much of the peak frequency the chip held before thermal limits stepped in).
- **Home-screen widget, Quick Settings tile & launcher shortcuts** — a medium 4×2 widget
  with live CPU, thermal, battery, RAM and clock readings; a Quick Settings tile with live
  CPU/temperature/battery subtitle; long-press shortcuts for Live, Processes, Hardware
  and replaying the tour. A guided preview after the tour (and in Settings) pins the widget
  with one tap on launchers that support pinning.
- **Share & export** — renders an offline 1080×1350 spec card (PNG via a local
  FileProvider) and full text/JSON system reports that include hardware, telemetry and
  the latest stability result.
- **Themes & accessibility** — dark **Obsidian lab** (optional true-black AMOLED),
  light **titanium**, system theme mode and optional Material You dynamic color. Space
  Grotesk for display, Inter for copy, JetBrains Mono for data. Information surfaces use
  flat graphite panels, hairline rules, data strips and restrained copper accents instead
  of decorative badges and gradients. Tab roles, content descriptions, 48 dp touch targets,
  edge-to-edge insets and a baseline profile for faster startup.
- **Optional local thermal alert** — opt-in notification when the peak sensor crosses your
  chosen threshold (default 48 °C, latched with hysteresis and a 5-minute cooldown).
- **No ads, no analytics, no network calls of its own.** Everything is measured on-device.

## Screens

| Tab | What it shows |
| --- | --- |
| **Live** | CPU hero gauge with flanking temperature and average clock, utilisation sparkline, per-core tiles, memory segments, thermal sensors, battery, and a 4 Hz network panel with smoothly scrolling download/upload traces. |
| **Processes** | Searchable, sortable process table with access-tier pill (Root / Shizuku / Limited), process detail sheet and stop confirmation. The supervisor process loop only runs while this tab is visible. |
| **Hardware** | Interactive live-linked 3D chip (drag to tilt; glow follows load and heat), quick specs, Stability lab, Processor (clusters + governors + ISA extensions), Graphics, Memory & Storage, Display, Software, Battery & power, plus Share & export actions. Missing values show `—`. |

### Beyond the app

- **Widget (4×2)** — live CPU load, peak temperature, battery/charging, RAM and top clock.
  Refreshes every few seconds while Silicon is open, every 15 minutes in the background
  (inexact alarm), and on tap of the refresh button. Tap the widget to open Live.
- **Quick Settings tile** — add from Settings (Android 13+ prompt) or Quick Settings edit
  mode. Shows CPU load · temperature · battery while the shade is open; tap opens Live.
- **Launcher shortcuts** — static long-press shortcuts for Live, Processes, Hardware and
  Replay tour. Debug builds use the `.debug` package so both can be installed together.
- **Settings** — open from the sliders button on the Live header: theme mode, AMOLED
  black, dynamic color, weather-free thermal alerts and threshold, widget preview, tile.

### Privacy model

Silicon requests **no `INTERNET` permission**. The widget, tile, notifications, spec card
and reports are generated locally. Sharing uses Android's share sheet with a temporary
cache file exposed through a non-exported `FileProvider`.

## Install

Grab the latest APK from the [Releases](../../releases/latest) page.

| File | Install ID | Notes |
| --- | --- | --- |
| `Silicon-vX.Y.Z.apk` | `dev.artin.silicon` | Release build, signed. |
| `Silicon-vX.Y.Z-debug.apk` | `dev.artin.silicon.debug` | Debug build, installs alongside release. |

**Requires Android 8.0 (API 26) or newer.** The APK is universal (single APK, all ABIs).

> The build is signed with a project keystore kept in this private repository so that
> GitHub Actions can produce installable release APKs without external secrets.

## Process visibility: root, Shizuku, or limited

Android does not let a normal app enumerate other apps' processes. Silicon adapts:

| Access tier | How to get it | Process list | Stopping a process |
| --- | --- | --- | --- |
| **Root** | Grant `su` when prompted (Magisk, KernelSU, …) | Every process in `/proc` | `am force-stop` for apps, `kill -9` for native processes |
| **Shizuku** | Install [Shizuku](https://shizuku.rikka.app/) and start it over wireless ADB debugging, then grant Silicon access | Every process via shell-level `/proc` | `am force-stop` for apps; Shizuku cannot kill arbitrary native processes |

> Shizuku commands are waited on with `ShizukuRemoteProcess.waitForTimeout` (the default
> `Process.waitFor(timeout)` aborts immediately on remote processes). If a scan ever
> fails, the Processes tab now shows the shell's own error message instead of a generic
> failure.
| **Limited** | Nothing to install | Only what Android exposes to unprivileged apps | `killBackgroundProcesses` for background apps, best-effort |

In Limited mode the Processes tab explains the restriction and offers *Grant access* when
Shizuku is running, or *Recheck access* otherwise. The Live and Hardware tabs are never
restricted by root/Shizuku, though some OEM kernels hide specific thermal zones or GPU
clock nodes; Silicon shows `—` for those.

## Build from source

Requirements: JDK 17 and the Android SDK with **platform 35** and **build-tools 35.0.0**.

```bash
git clone https://github.com/artinteymouri0-web/silicon.git
cd silicon
./gradlew testDebugUnitTest assembleDebug
# release APK (signed with keystore/signing.properties):
./gradlew assembleRelease
```

The CI workflow in `.github/workflows/android.yml` runs unit tests, builds both APKs, runs
lint, uploads APK artifacts for every push, and publishes a GitHub Release for any `v*` tag.

| Toolchain | Version |
| --- | --- |
| Gradle | 8.9 (wrapper) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin + Compose compiler plugin | 2.1.0 |
| Compose BOM | 2025.01.00 |
| compileSdk / targetSdk / minSdk | 35 / 35 / 26 |
| Java | 17 |

## Project layout

```
app/src/main/java/dev/artin/silicon/
├── MainActivity.kt            single-activity entry point, edge-to-edge, splash screen
├── MonitorViewModel.kt        StateFlows + polling loops (telemetry 1 s, processes 2.6 s)
├── core/
│   ├── Formatter.kt           locale-stable number formatting (Fmt)
│   ├── AppPrefs.kt            reactive SharedPreferences (theme, alerts)
│   ├── ShareExport.kt         spec-card renderer + text/JSON reports
│   ├── SoC.kt                 SoC database and GPU renderer string parsing
│   ├── Shell.kt               root → Shizuku → limited command bridge
│   └── AppIconCache.kt        process label / launcher icon cache
├── widget/
│   ├── WidgetUpdater.kt       4×2 RemoteViews widget + sampler + provider
│   └── SiliconTileService.kt  Quick Settings tile with live subtitle
├── data/
│   ├── CpuReader.kt            /proc/stat delta, per-core cpufreq
│   ├── MemoryReader.kt         /proc/meminfo parser
│   ├── ThermalReader.kt        /sys/class/thermal zones and normalisation
│   ├── BatteryReader.kt        sticky battery intent
│   ├── NetworkReader.kt        traffic stats, Wi-Fi link info
│   ├── GpuReader.kt            KGSL / devfreq nodes + GL renderer
│   ├── StorageReader.kt        StatFs
│   ├── HardwareCollector.kt    static hardware facts
│   ├── ProcessReader.kt        /proc enumeration, protection rules, kill logic
│   └── MonitorRepository.kt    wires readers into snapshots
└── ui/
    ├── SiliconApp.kt           pager + floating dock + toast overlay
    ├── Atmosphere.kt           background glows, lattice and circuit traces
    ├── theme/                  colour tokens, typography, spacing, metric palette
    ├── components/             panels, gauges, charts, 3D chip, dock, settings,
    │                           stress lab and widget preview dialogs
    ├── icons/SiIcons.kt        generated stroke icon set
    └── screens/                Live, Processes, Hardware
```

Unit tests cover `Fmt`, the SoC resolver, the meminfo parser, thermal normalisation,
history accumulation, battery drain/charge estimation and thermal throttling insights.

## Permissions

| Permission | Why |
| --- | --- |
| `QUERY_ALL_PACKAGES` | Resolve labels and icons for every process. Silicon is a sideloaded system tool, not a Play Store app. |
| `KILL_BACKGROUND_PROCESSES` | Best-effort stop on unprivileged devices. |
| `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Network type, Wi-Fi standard, link speed, RSSI and traffic stats. |
| `POST_NOTIFICATIONS` (Android 13+) | Optional local thermal alert notifications. Requested only when you turn alerts on. |
| `moe.shizuku.manager.permission.API_V23` | Optional shell-level access through Shizuku when the user grants it. |

Root access is requested with `su -c id` when the app starts; nothing runs without the grant.

## Known limitations

- Kernel threads are hidden from the process list on purpose.
- Process CPU% is a delta between samples; the first sample after opening the tab reads 0%.
- `kill -9` on native processes is only available with root.
- Some devices expose no readable thermal zones, no GPU frequency nodes, or no HDR / peak
  luminance metadata. Those rows show `—` / "Not reported" instead of fallback numbers.
- The SoC database lists well-documented chips only; unrecognised hardware falls back to
  the raw platform identifiers from the device.
- One-tap widget pinning depends on the launcher supporting `requestPinAppWidget`;
  otherwise the preview shows instructions for the launcher's widget picker.
- Background widget refreshes use an inexact 15-minute alarm (Android may batch or defer
  them under Doze); opening Silicon refreshes the widget every 5 seconds.
- Quick Settings tile subtitle requires Android 10+; adding the tile programmatically
  uses the Android 13+ prompt, while older versions fall back to edit-mode instructions.
- Thermal alerts are strictly local and opt-in; no alert fires without notification
  permission and a readable temperature sensor.

## Credits & licenses

Silicon's source is released under the [MIT License](LICENSE).

| Asset | Source | License |
| --- | --- | --- |
| Launcher icon | Adapted from *“microprocessor-computer-chip-overheat”* in **Streamline Freehand Color** by [Streamline](https://github.com/webalys-hq/streamline-vectors), via [Iconify](https://iconify.design/). Recoloured to the obsidian/ivory/copper palette and recomposed for the adaptive icon. | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| In-app 3D chip | Original artwork drawn with Jetpack Compose `Canvas` (`ui/components/Chip3D.kt`). | MIT |
| Icons | [Lucide](https://lucide.dev/) v0.469.0, path data converted to `ui/icons/SiIcons.kt`. | [ISC](https://github.com/lucide-icons/lucide/blob/main/LICENSE) |
| Space Grotesk | Florian Karsten | [SIL OFL 1.1](https://openfontlicense.org/) |
| Inter | Rasmus Andersson | [SIL OFL 1.1](https://openfontlicense.org/) |
| JetBrains Mono | JetBrains | [SIL OFL 1.1](https://openfontlicense.org/) |
| Shizuku API & provider | [RikkaApps/Shizuku-API](https://github.com/RikkaApps/Shizuku-API) | [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| AndroidX ProfileInstaller | [androidx](https://developer.android.com/jetpack/androidx/releases/profileinstaller) | [Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0) |

The icon attribution above satisfies the CC BY 4.0 requirement to credit the original
author and indicate changes.
