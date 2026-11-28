# DevPages screenshots

Captured 2026-11-27 on a Galaxy Tab S9 FE (SM-X510, Android 16), app v1.0.0 debug.

| Folder | What |
|---|---|
| `tablet/<theme>/` | Native 2304×1440 landscape, list/detail layout. Themes: dark/light × teal (Brand) / dynamic (full 18-screen tour), dark/light high-contrast (6 screens) |
| `tablet-7in-portrait/dark-teal/` | 1080×1920 @ 280 dpi (617×1097 dp), nav rail |
| `phone/dark-teal/` | 1080×1920 @ 420 dpi (411×731 dp), bottom bar |
| `playstore/` | Upload-ready sets, 8 each, 24-bit PNG (no alpha) |

## Play Store sets

| Folder | Size | Play requirement |
|---|---|---|
| `playstore/phone/` | 1080×1920 (9:16) | 2–8, 320–3840 px; ≥4 at ≥1080 px 9:16/16:9 to be eligible for promotion |
| `playstore/tablet-7in/` | 1080×1920 (9:16) | up to 8, 320–3840 px, 9:16 or 16:9 |
| `playstore/tablet-10in/` | 2560×1440 (16:9) | up to 8, 1080–7680 px, 9:16 or 16:9 |
| `playstore/chromebook/` | 2560×1440 (16:9) | 4–8, 1080–7680 px, 16:9 or 9:16 (same images as 10-inch) |

Still needed in Play Console, not generated here: feature graphic 1024×500 (JPEG or 24-bit PNG)
and the 512×512 app icon (32-bit PNG).

Sizes were produced with a temporary `adb shell wm size` / `wm density` override on the
tablet (reset afterwards). Status bar shows the real clock; Samsung ignores SystemUI demo mode.
