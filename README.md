# M3L

**M3L** replaces your default home screen with a clean, themable surface - double-tap to lock, swipe down for notifications, and live At a Glance context (Now Playing, next alarm, weather) - all without bloating your device.

[![GitHub release](https://img.shields.io/github/v/release/Frqme21/m3l?include_prereleases&label=Latest&color=498aed)](https://github.com/Frqme21/m3l/releases)  
[![Download APK](https://img.shields.io/badge/Download-M3L%20v1.0.0.apk-498aed?logo=android)](https://github.com/Frqme21/m3l/releases/download/v1.0.0/m3l-v1.0.0.apk)  
[![Android](https://img.shields.io/badge/Android-35+-498aed?logo=android)](https://developer.android.com/)  
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin)](https://kotlinlang.org/)  
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-42A5F5?logo=android)](https://developer.android.com/compose)  
[![License: CC BY-NC-SA 4.0](https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-blue.svg)](LICENSE)

---

## What it does

M3L is a personal launcher built for speed and calm. It keeps the essentials - apps, dock, widgets, wallpaper - and adds native-feeling gestures Android doesn't give you out of the box.

### Home screen
- 2 pages x 4x4 grid with swipe paging and page indicator
- Drag & drop to reorder apps, move across pages, drop onto the dock
- Folders - create, rename, open, add/remove apps
- 5-slot dock with optional background toggle
- Hold menu on empty space: wallpapers, widgets, settings, add apps
- App long-press menu: App info, Uninstall, Add to home, Dock action

### Gestures (accessibility service)
- Double-tap empty home space to lock the screen
- Swipe down on empty home space to expand the notification shade
- Swipe up / drag up to open the app drawer

### Wallpapers & style
- Wallpaper manager: import, delete, drag onto hold-menu slots, select active
- Palette extraction per wallpaper (surface / ink / accent)
- Theme modes: System / Light / Dark
- Accent colors, fonts, icon shapes, themed / monochrome icon toggle
- Neutral search bar (dark launcher surface in dark mode, white in light)

### App drawer
- Blurred, wallpaper-tinted drawer (Haze)
- Google-style search filtering
- "Most used" row driven by launch counts

### Built-in widgets
- Digital (Pixel stacked) and Analog clock styles
- Floating canvas: At a Glance, Weather, Battery, Audio visualizer, Search pill
- Free positioning, per-axis resizing (0.7-1.7x), Width/Height presets, reset
- Widget picker with toggles + widget search

### At a Glance (smart context)
- Now Playing: current track + artist with a play/pause tap control
- Next alarm highlighted with an alarm icon
- Weather and next calendar event

### Real Android system widgets
- Host app widgets (Clock, Calendar, Music, etc) on the home screen
- Picker with icons/names and one-tap Add
- Long-press to edit, drag to move, corner-handle resize (10 dp snap), X to remove
- Persisted placement, size, provider

---

## Demo

A demonstration video would showcase the gesture-first workflow:

- Double-tap empty home space to lock the screen
- Swipe down on empty home space to expand notifications  
- Drag & drop apps and widgets
- Widget search & placement

If you'd like to add a demo video:

1. Upload `M3L.mp4` to Cloudflare R2:
   ```bash
   wrangler r2 object put your-bucket/m3l-demo.mp4 --file /home/frqme/Downloads/M3L.mp4
   ```
   Then make public:
   ```bash
   wrangler r2 bucket bind your-bucket --binding M3L_BUCKET
   ```

2. Replace the placeholder below with your actual video embed/link

```markdown
[![M3L Demo](https://your-cdn.example.com/m3l-thumb.jpg)](https://your-account.your-r2-bucket.r2.cloudflarestorage.com/m3l-demo.mp4)
```

---

## Install

1. **Download** the latest APK from the [Releases page](https://github.com/Frqme21/m3l/releases), or directly:
   <https://github.com/Frqme21/m3l/releases/download/v1.0.0/m3l-v1.0.0.apk>
2. On your device, enable **Install unknown apps** for your browser/file manager, then open the APK.
3. **Set M3L as the default home app** when prompted (Android only grants shortcut-host access to the default launcher).
4. Open M3L and grant the **accessibility service** when asked so double-tap-to-lock and swipe-down-notifications work.

> The release APK is signed with its own key. If a debug build is already installed, uninstall it first, then install the release APK.

**SHA-256:** `8d13bae44aad7284bd3a66628b1f30db7cd7e7392dc3796d78c49e9b53db1ae8`

<details>
<summary>Verify the download</summary>

```bash
sha256sum m3l-v1.0.0.apk
# 8d13bae44aad7284bd3a66628b1f30db7cd7e7392dc3796d78c49e9b53db1ae8  m3l-v1.0.0.apk
```

</details>

---

## Demo

A demonstration video would showcase the gesture-first workflow:

- Double-tap empty home space to lock the screen
- Swipe down on empty home space to expand notifications  
- Drag & drop apps and widgets
- Widget search & placement

If you'd like to add a demo video:

1. Upload `M3L.mp4` to a video host (YouTube, Vimeo, or GitHub Releases)
2. Replace the placeholder below with your actual video embed/link

```markdown
[![M3L Demo](https://img.youtube.com/vi/YOUR_VIDEO_ID/0.jpg)](https://youtu.be/YOUR_VIDEO_ID)
```

---

## Tech stack

| Layer | |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3 |
| Graphics | Compose UI graphics, Haze (blur) |
| JSON state | `org.json` (manual - no Kotlinx Serialization / Gson) |
| Widgets | `AppWidgetHost`, `LauncherApps` |
| Accessibility | `AccessibilityService` + `NotificationListenerService` |
| Build | AGP 9.4.1, R8 minification + resource shrinking |
| Min SDK | 35 | Target SDK 37 |

---

## Permissions

| Permission | Why |
|---|---|
| `android.permission.BIND_ACCESSIBILITY_SERVICE` | Double-tap lock + swipe-down notification shade |
| `android.permission.BIND_NOTIFICATION_LISTENER_SERVICE` | Now Playing media-session polling |
| `android.permission.BIND_APPWIDGET` | Hosting real Android system widgets |
| `android.permission.SET_WALLPAPER` | Applying home wallpapers |
| `android.permission.REQUEST_INSTALL_PACKAGES` | Sideloading widgets/apps |

M3L never reads screen content - the accessibility service only uses system-level lock/shade globals.

---

## Contributing

PRs welcome. Fork the branch, make your change, and open a pull request against `main`.

```
git checkout -b feature/your-idea
# ... hack ...
git commit -m "feat: your idea"
git push origin feature/your-idea
```

Please keep release signing material (`keystore.properties`, `*.jks`, `*.keystore`) out of commits - it's git-ignored.

---

## License

Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (CC BY-NC-SA 4.0) - see [LICENSE](LICENSE).

> **NonCommercial:** You may use, modify, and share M3L freely for non-commercial purposes. If you redistribute or adapt it, you must give attribution and license your contributions under the same terms.

---

Made with Compose.  
Frqme21 - 2026