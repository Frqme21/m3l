package frqme.isa.m3l

import android.content.Context
import android.net.Uri

internal const val HOME_PAGE_COLUMNS = 4
internal const val HOME_PAGE_ROWS = 4
internal const val HOME_PAGE_SLOTS = HOME_PAGE_COLUMNS * HOME_PAGE_ROWS
internal const val HOME_PAGE_COUNT = 2
internal const val HOME_SLOTS = HOME_PAGE_SLOTS * HOME_PAGE_COUNT
internal const val DEFAULT_FOLDER_NAME = "Folder"
internal const val DOCK_SLOTS = 5

private const val PREFS_NAME = "m3l_settings"
private const val KEY_HOME_APPS = "home_apps"
private const val KEY_DOCK_APPS = "dock_apps"
private const val KEY_DOCK_INITIALIZED = "dock_initialized"

internal sealed interface HomeItem {
    data object Empty : HomeItem

    data class App(val packageName: String) : HomeItem

    data class Folder(
        val name: String,
        val packageNames: List<String>,
    ) : HomeItem
}

internal fun loadHomeItems(context: Context): List<HomeItem> {
    val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_HOME_APPS, "")
        .orEmpty()
    if (stored.isEmpty()) return List(HOME_SLOTS) { HomeItem.Empty }

    val items = stored.split('|')
        .take(HOME_SLOTS)
        .map { decodeHomeItem(it) }
        .toMutableList()
    while (items.size < HOME_SLOTS) items += HomeItem.Empty
    return items
}

internal fun saveHomeItems(context: Context, items: List<HomeItem>) {
    val normalized = items.take(HOME_SLOTS).toMutableList()
    while (normalized.size < HOME_SLOTS) normalized += HomeItem.Empty
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_HOME_APPS, normalized.joinToString("|") { encodeHomeItem(it) })
        .apply()
}

internal fun loadDockItems(context: Context): List<String?> {
    val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_DOCK_APPS, "")
        .orEmpty()
    val slots = if (stored.isEmpty()) emptyList() else stored.split('|')
    return List(DOCK_SLOTS) { index ->
        slots.getOrNull(index)?.takeIf { it.isNotEmpty() }
    }
}

internal fun saveDockItems(context: Context, items: List<String?>) {
    val normalized = List(DOCK_SLOTS) { items.getOrNull(it) }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_DOCK_APPS, normalized.joinToString("|") { it.orEmpty() })
        .apply()
}

internal fun isDockInitialized(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_DOCK_INITIALIZED, false)

internal fun markDockInitialized(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_DOCK_INITIALIZED, true)
        .apply()
}

// Pixel-style first run: the usual five essentials when they are installed.
internal fun defaultDockItems(apps: List<AppInfo>): List<String?> {
    val installed = apps.map { it.packageName }.toSet()
    val preferred = listOf(
        listOf("com.google.android.dialer", "com.android.dialer"),
        listOf("com.google.android.apps.messaging", "com.android.messaging"),
        listOf("com.android.chrome", "com.google.android.browser"),
        listOf("com.google.android.GoogleCamera", "com.nothing.camera", "com.android.camera"),
        listOf("com.android.vending"),
    )
    val labelHints = listOf("Phone", "Messages", "Chrome", "Camera", "Play Store")
    return List(DOCK_SLOTS) { index ->
        preferred.getOrNull(index)?.firstOrNull { it in installed }
            ?: apps.firstOrNull { app ->
                app.label.equals(labelHints.getOrNull(index), ignoreCase = true)
            }?.packageName
    }
}

internal fun HomeItem.Folder.adding(packageName: String): HomeItem.Folder =
    if (packageName in packageNames) this else copy(packageNames = packageNames + packageName)

private fun encodeHomeItem(item: HomeItem): String = when (item) {
    HomeItem.Empty -> ""
    is HomeItem.App -> "a:${item.packageName}"
    is HomeItem.Folder ->
        "f:${Uri.encode(item.name)}:${item.packageNames.joinToString(",")}"
}

private fun decodeHomeItem(raw: String): HomeItem {
    if (raw.isEmpty()) return HomeItem.Empty
    if (raw.startsWith("a:")) return HomeItem.App(raw.substring(2))
    if (raw.startsWith("f:")) {
        val rest = raw.substring(2)
        val separator = rest.indexOf(':')
        if (separator >= 0) {
            val name = Uri.decode(rest.substring(0, separator))
                .ifEmpty { DEFAULT_FOLDER_NAME }
            val packageNames = rest.substring(separator + 1)
                .split(',')
                .filter { it.isNotEmpty() }
            if (packageNames.isNotEmpty()) return HomeItem.Folder(name, packageNames)
        }
        return HomeItem.Empty
    }
    // Layout saved by an earlier version: a bare package name.
    return HomeItem.App(raw)
}
