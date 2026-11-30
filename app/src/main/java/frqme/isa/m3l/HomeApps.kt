package frqme.isa.m3l

import android.content.Context
import android.net.Uri

internal const val HOME_SLOTS = 16
internal const val DEFAULT_FOLDER_NAME = "Folder"

private const val PREFS_NAME = "m3l_settings"
private const val KEY_HOME_APPS = "home_apps"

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
