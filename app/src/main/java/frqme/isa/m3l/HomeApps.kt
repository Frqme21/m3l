package frqme.isa.m3l

import android.content.Context

internal const val HOME_SLOTS = 16

private const val PREFS_NAME = "m3l_settings"
private const val KEY_HOME_APPS = "home_apps"

internal fun loadHomeApps(context: Context): List<String> {
    val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_HOME_APPS, "")
        .orEmpty()
    if (stored.isEmpty()) return List(HOME_SLOTS) { "" }

    return stored.split('|')
        .take(HOME_SLOTS)
        .toMutableList()
        .also { while (it.size < HOME_SLOTS) it += "" }
}

internal fun saveHomeApps(context: Context, slots: List<String>) {
    val normalized = slots.take(HOME_SLOTS).toMutableList()
    while (normalized.size < HOME_SLOTS) normalized += ""
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_HOME_APPS, normalized.joinToString("|"))
        .apply()
}
