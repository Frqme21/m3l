# ---------------------------------------------------------------------------
# M3L release rules
# ---------------------------------------------------------------------------
# Home-screen state (apps, dock, wallpapers, widgets, system widgets) is stored
# as JSON inside the `m3l_settings` SharedPreferences. The current code uses
# org.json explicitly, but keep the models intact so a future reflective
# serializer or a renamed field can never silently break saved layouts.
-keepattributes *Annotation*, InnerClasses, Signature
-keep class frqme.isa.m3l.SystemWidgetPlacement { *; }
-keep class frqme.isa.m3l.AppInfo { *; }
-keep class frqme.isa.m3l.HomeWallpaper { *; }
-keep class frqme.isa.m3l.WallpaperTheme { *; }
-keep class frqme.isa.m3l.WeatherNow { *; }
-keep class frqme.isa.m3l.AgendaEntry { *; }
-keep class frqme.isa.m3l.BatteryInfo { *; }
-keep class frqme.isa.m3l.NowPlaying { *; }
-keep class frqme.isa.m3l.WidgetScale { *; }
-keep enum frqme.isa.m3l.** { *; }

# Launcher entry point (intent filters live in the manifest).
-keep class frqme.isa.m3l.MainActivity { *; }

# AccessibilityService and NotificationListenerService are bound by the system
# through the manifest; keep their entry points and overrides.
-keep public class * extends android.accessibilityservice.AccessibilityService { *; }
-keep public class * extends android.service.notification.NotificationListenerService { *; }

# Hosted app widgets cross the process boundary through AppWidgetHost.
-keep class android.appwidget.AppWidgetHostView { *; }
-dontwarn android.appwidget.**

# R8 full mode: keep line numbers for readable release crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
