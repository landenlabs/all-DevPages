# all-DevPages — Design Proposal

Rebrand and rewrite of legacy **all-DevTool** (v7.11.29, Java, XML Views, 21 tabs in one
ViewPager2, ~17K LOC) as **all-DevPages**: a modern Android OS explorer with live hardware demos.

---

## 1. Legacy inventory → new information architecture

Legacy has 21 flat tabs (Build, Prop, Proc, Disk, Netstat, Network, System, Packages, Files,
Console, Sensor, Theme, Light, Clock, GPS, Screen, Text, IconDraw, IconAttr, MiscAttr, NumDimen).
Swiping through 21 tabs is the main UX problem. The new app groups them into 6 sections:

| Section        | Pages (legacy source)                                                     | Kind      |
|----------------|---------------------------------------------------------------------------|-----------|
| **Device**     | Overview *(new)*, Build, System, Properties (Prop), Display (Screen)      | Data      |
| **Hardware**   | Sensors, Location/GPS, Battery *(new)*, Camera & Flash (Light), Audio     | Live      |
| **Network**    | Connectivity (Network), Connections (Netstat)                             | Data/Live |
| **Apps & Storage** | Packages, Processes (Proc), Storage (Disk), Files                     | Data      |
| **Resources**  | Fonts & Text, Themes, Drawables (IconDraw), Attributes (IconAttr+MiscAttr), Dimensions (NumDimen) | Catalog |
| **Lab**        | Touch, Timers (Clock + stopwatch + alarm), Sensor scope, GPS tracker, Vibration, Monitor (Console) | Demo |

"Data" pages are searchable key/value trees. "Live" pages stream values. "Lab" pages are
the hands-on demos (GPS, timers, touch, sensors, ...).

---

## 2. Visual direction — three options

### Option A — "Material You Dashboard" (recommended)
Material 3 with dynamic color (wallpaper-tinted on Android 12+, a teal/indigo brand
palette below that), rounded cards, large titles that collapse as you scroll. The home
screen shows live tiles, so the app is useful before you tap anything.

```
┌──────────────────────────────┐
│ DevPages              🔍  ⋮  │
│ Pixel 9 · Android 16 · API 36│
│ ┌──────────┐ ┌──────────┐    │
│ │ 🔋 87%   │ │ 🧠 5.1/12│    │  ← live tiles (tap = page)
│ │ ▁▂▃▅▆ 31°│ │  GB RAM  │    │
│ └──────────┘ └──────────┘    │
│ ┌──────────┐ ┌──────────┐    │
│ │ 📡 Wi-Fi │ │ 📍 Fix 4m│    │
│ │ -52 dBm  │ │ 12 sats  │    │
│ └──────────┘ └──────────┘    │
│ DEVICE                    ›  │
│  Build · System · Props · …  │
│ HARDWARE                  ›  │
│ LAB                       ›  │
├──────────────────────────────┤
│ 🏠Home 📱Device ⚙HW 🌐Net 🧪Lab│  ← bottom nav (Apps/Resources under Device/More)
└──────────────────────────────┘
```
+ Familiar and polished, works in light and dark, scales to tablets (nav rail).
− Less "hacker" feel; dense data pages need careful spacing.

### Option B — "Inspector" (developer-console look)
Always dark, monospace values, high density, neon accent per section (green = device,
amber = hardware, cyan = network). A **command palette** (⌘K style) is the main navigation:
type "gps", "ro.build", or "wifi" to jump to a page or a single value anywhere in the app.

```
┌──────────────────────────────┐
│ > devpages_          [⌘ find]│
│ ── build ─────────────── 42 ─│
│ MANUFACTURER      Google     │
│ MODEL             Pixel 9    │
│ SDK_INT           36         │
│ ▸ SUPPORTED_ABIS  [3]        │  ← tap to expand
│ ── system ────────────── 118 ┤
│ ▸ memory                     │
│ ▾ display                    │
│   density         420 dpi    │
│   refresh         120.0 Hz   │
│ ┌ palette ──────────────────┐│
│ │ wif█                      ││
│ │  Network › Wi-Fi › RSSI   ││
│ │  Network › Wi-Fi › SSID   ││
│ └───────────────────────────┘│
└──────────────────────────────┘
```
+ Very fast for power users, packs the most data per screen, has a distinct identity.
− Niche look; weaker for casual users; light mode is an afterthought.

### Option C — "Sections + Tabs" (modernized legacy flow)
The closest to today's flow. Bottom nav with the 6 sections, and swipeable top tabs inside
each section (3–5 pages instead of 21). Material 3 styling, no dashboard.

```
┌──────────────────────────────┐
│ Hardware                 🔍 ⋮│
│ Sensors │ GPS │ Battery │ Cam│  ← scrollable tabs
│ ─────────                    │
│ ▾ Accelerometer   BMI260     │
│   x  0.12  y 9.79  z 0.31    │
│   ▁▂▁▃▂▁▂▃▅▃▂ (sparkline)    │
│ ▸ Gyroscope       BMI260     │
│ ▸ Magnetometer    MMC5603    │
│ ▸ Light           TCS3701    │
├──────────────────────────────┤
│ Device  HW  Net  Apps  Res Lab│
└──────────────────────────────┘
```
+ Lowest migration risk, and existing users will feel at home.
− Six bottom items is over Material's limit of five (would need "More"); no overview screen.

**Recommendation:** use A as the shell and borrow B's **global search palette** and its
monospace value style (values only, labels stay proportional). This gives a fresh
look with power-user speed.

---

## 3. Behavior and flow

### Navigation
- Home dashboard → section list → page. Back works through the predictive-back gesture.
- Tablets/foldables: nav rail + list/detail two-pane (`ListDetailPaneScaffold`).
- Pin favorite pages to Home; remember the last page opened.
- Launcher app shortcuts (legacy had 8): GPS, Network, Packages, System, Files.

### Search (shared by every Data/Catalog page)
- The search icon in the top bar expands into an inline `SearchBar` with a match count `3 / 17`,
  ▲▼ next/prev buttons, and toggles for **Aa** (case) and **.*** (regex).
- Matches are **highlighted** in both labels and values (AnnotatedString background span).
- Collapsed groups that contain a match **auto-expand**, and non-matching rows can either
  dim or hide (a "Filter" toggle).
- **Global search** (palette) searches a combined index of all Data pages, and a result
  deep-links to the page, scrolls to the row, and flashes it.

### Simple → detailed (progressive disclosure)
- Level 1: `KeyValueRow`, a single line with a truncated value.
- Level 2: tap expands inline (full value, children, units, the API name it came from).
- Level 3: "ⓘ" opens a bottom sheet with raw data, docs link, copy and share.
- Long-press any row to copy `label: value`. The overflow menu can share a whole page as text,
  JSON, or a screenshot (the legacy app had image share).

### Live data and demos
- Live values are collected only while the page is visible (`collectAsStateWithLifecycle`),
  which saves battery. A Pause/Resume button is shown on every live page.
- Permissions use a `PermissionGate` card that explains why the permission is needed, shows a Grant button,
  and handles the "denied forever" case with a link to Settings. No permission is requested at launch.
- Lab demos:
  - **Touch**: multi-touch traces with pointer ids, pressure/size, velocity, and a history readout.
  - **Timers**: world clock and UTC, stopwatch with laps, countdown with notification, exact alarm.
  - **Sensor scope**: pick any sensor and see a real-time 3-axis graph with min/max/rate.
  - **GPS tracker**: fix quality, satellite sky plot (GnssStatus), speed/bearing, track log.
  - **Vibration**: waveform/effect presets (VibrationEffect.Composition).
  - **Monitor**: CPU/RAM/net throughput graphs (legacy Console).

---

## 4. Shared UI component library (`:core:ui`)

The key reuse idea: **most Data pages are just data providers**. One generic screen renders
any provider, so adding a page means writing one Kotlin class with no UI code.

```kotlin
data class InfoNode(
    val id: String,
    val label: String,
    val value: String? = null,
    val detail: String? = null,          // shown in Level 3 sheet
    val children: List<InfoNode> = emptyList(),
    val badge: String? = null,           // e.g. child count, "LIVE"
)

interface InfoProvider {
    val title: String
    suspend fun load(context: Context): List<InfoNode>   // or Flow<List<InfoNode>> for live
}
```

| Component            | Purpose                                                            |
|----------------------|--------------------------------------------------------------------|
| `DevScaffold`        | Top bar (title, search toggle, share, overflow), snackbar, live/pause action |
| `InfoTreeScreen`     | Generic searchable, expandable list for any `InfoProvider`         |
| `PageSearchBar` + `SearchState` | Query, case/regex flags, match list, current index, next/prev |
| `HighlightedText`    | Renders text with match spans (shared by every row type)           |
| `InfoSection`        | Collapsible sticky group header with count badge                   |
| `KeyValueRow`        | Label/value, expand, copy, highlight                               |
| `ExpandableCard`     | Card with animated expand/collapse for richer content              |
| `DetailSheet`        | Bottom sheet showing raw detail, copy, and share                   |
| `LiveTile`           | Dashboard tile: icon, big value, sub-label, sparkline              |
| `Sparkline` / `LineChart` | Canvas graphs (replace androidplot dependency)                |
| `MeterBar`           | Used/total bar (RAM, storage, battery)                             |
| `PermissionGate`     | Rationale/request/denied-forever flow wrapper                      |
| `StatusChip`         | ON/OFF/WARN state pills                                            |
| `EmptyState` / `ErrorState` | Consistent placeholders                                     |
| `ShareExporter`      | Page → text / JSON / image                                         |

---

## 5. Tech stack

- **Kotlin 2.x + Jetpack Compose + Material 3** (with `material3-adaptive` for tablets)
- Navigation Compose with type-safe routes. ViewModel + StateFlow. Coroutines/`callbackFlow`
  for sensors, GNSS, battery, and connectivity callbacks.
- Gradle version catalog (`libs.versions.toml`), minSdk 26, target/compile 36, AGP 9.x.
- Modules: `:app`, `:core:ui`, `:core:data` (providers), optionally `:feature:*` later.
- New applicationId `com.landenlabs.all_devpages` (a separate Play listing). New launcher icon.

### Dependency cleanup vs legacy
| Legacy                         | New                                  |
|--------------------------------|--------------------------------------|
| androidplot                    | Compose Canvas charts                |
| joda-time                      | `java.time`                          |
| Google Drive API / play-services-auth | drop (share sheet instead)    |
| Firebase analytics             | drop or optional                     |
| LocalBroadcastManager          | Flows                                |
| ViewPager2 + 21 Fragments      | Compose screens                      |

### Permissions to drop (no-ops or blocked on modern Android)
`KILL_BACKGROUND_PROCESSES` (limited effect), `DUMP` and `DEVICE_POWER` (signature-only), `GET_TASKS`
(deprecated), `INSTALL_SHORTCUT` (use ShortcutManager), duplicate `POST_NOTIFICATIONS` ×3,
`GET_ACCOUNTS`, `ACCESS_BACKGROUND_LOCATION` (not needed for foreground demos and triggers Play review).
Note: `/proc/net` (Netstat) and other apps' `/proc` entries are restricted on Android 10+, so the
Connections and Processes pages will show reduced data and say so in the UI.

---

## 6. Phased delivery

1. **Skeleton**: project, theme, nav shell, `:core:ui` components, and the Build + System pages on `InfoTreeScreen` with search.
2. **Data pages**: Properties, Display, Packages, Processes, Storage, Network, Resources.
3. **Live and Lab**: Sensors, GPS, Battery, Touch, Timers, Monitor, Vibration, Camera/Flash.
4. **Polish**: dashboard tiles, global search palette, share/export, shortcuts, tablet layout, icon.
