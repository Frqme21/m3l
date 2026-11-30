package frqme.isa.m3l

import android.content.Context

private const val USAGE_PREFS = "m3l_usage"
private const val KEY_APP_USAGE = "app_usage"

internal data class AppUsage(
    val launches: Int,
    val lastUsed: Long,
)

internal fun loadAppUsage(context: Context): Map<String, AppUsage> {
    val stored = context.getSharedPreferences(USAGE_PREFS, Context.MODE_PRIVATE)
        .getString(KEY_APP_USAGE, "")
        .orEmpty()
    if (stored.isEmpty()) return emptyMap()

    return stored.split(';').mapNotNull { entry ->
        val parts = entry.split('|')
        if (parts.size != 3) return@mapNotNull null
        val packageName = parts[0]
        val launches = parts[1].toIntOrNull() ?: return@mapNotNull null
        val lastUsed = parts[2].toLongOrNull() ?: return@mapNotNull null
        if (packageName.isEmpty()) null else packageName to AppUsage(launches, lastUsed)
    }.toMap()
}

internal fun recordAppLaunch(context: Context, packageName: String) {
    val usage = loadAppUsage(context).toMutableMap()
    val previous = usage[packageName]
    usage[packageName] = AppUsage(
        launches = (previous?.launches ?: 0) + 1,
        lastUsed = System.currentTimeMillis(),
    )
    val encoded = usage.entries.joinToString(";") { (pkg, value) ->
        "$pkg|${value.launches}|${value.lastUsed}"
    }
    context.getSharedPreferences(USAGE_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_APP_USAGE, encoded)
        .apply()
}
