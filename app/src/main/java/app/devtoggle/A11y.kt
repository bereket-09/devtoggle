package app.devtoggle

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityManager

/**
 * Turns accessibility services off in Normal mode and back on in Dev mode.
 *
 * Some banking apps refuse to open while any accessibility service is on, because
 * malware uses them to read the screen. Android keeps the list of enabled services in
 * Settings.Secure, which WRITE_SECURE_SETTINGS lets us write.
 *
 * The services we turned off are kept in prefs ("held") until Dev mode puts them back,
 * so the list survives restarts and is never lost. Services in "keep" are left alone.
 */
object A11y {
    private const val TAG = "DevToggle"
    const val KEY_SERVICES = "enabled_accessibility_services"   // Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    const val KEY_ENABLED = "accessibility_enabled"             // Settings.Secure.ACCESSIBILITY_ENABLED

    private const val PREFS = "a11y"
    private const val P_ON = "on"
    private const val P_KEEP = "keep"
    private const val P_HELD = "held"

    /** An installed accessibility service, for the picker. */
    data class Svc(val component: String, val label: String, val appLabel: String, val pkg: String, val icon: Drawable?)

    fun isOn(ctx: Context) = prefs(ctx).getBoolean(P_ON, true)

    /** Turning the feature off gives back anything still held. */
    fun setOn(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean(P_ON, on).apply()
        if (!on) restore(ctx)
    }

    /** Services the user wants left on in Normal mode. */
    fun keep(ctx: Context): Set<String> = prefs(ctx).getStringSet(P_KEEP, emptySet())!!.toSet()

    /** Marking a held service "keep" turns it back on now, not at the next Dev mode. */
    fun setKeep(ctx: Context, keep: Set<String>) {
        prefs(ctx).edit().putStringSet(P_KEEP, keep).apply()
        val back = held(ctx).intersect(keep)
        if (back.isNotEmpty()) restore(ctx, only = back)
    }

    /** Services we turned off and owe back. */
    fun held(ctx: Context): Set<String> = prefs(ctx).getStringSet(P_HELD, emptySet())!!.toSet()

    /** Services on right now, as flattened component names. */
    fun enabled(ctx: Context): LinkedHashSet<String> {
        val raw = Settings.Secure.getString(ctx.contentResolver, KEY_SERVICES).orEmpty()
        return raw.split(':').mapNotNull { norm(it) }.toCollection(LinkedHashSet())
    }

    fun installed(ctx: Context): List<Svc> {
        val pm = ctx.packageManager
        val am = ctx.getSystemService(AccessibilityManager::class.java) ?: return emptyList()
        return am.installedAccessibilityServiceList
            .mapNotNull { info: AccessibilityServiceInfo ->
                val si = info.resolveInfo?.serviceInfo ?: return@mapNotNull null
                if (si.packageName == ctx.packageName) return@mapNotNull null
                val app = si.applicationInfo
                Svc(
                    component = ComponentName(si.packageName, si.name).flattenToString(),
                    label = info.resolveInfo.loadLabel(pm).toString(),
                    appLabel = app.loadLabel(pm).toString(),
                    pkg = si.packageName,
                    icon = runCatching { app.loadIcon(pm) }.getOrNull(),
                )
            }
            .sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
    }

    /** Normal mode: turn off every enabled service that isn't kept. */
    fun turnOff(ctx: Context) {
        if (!isOn(ctx)) return
        val now = enabled(ctx)
        val keep = keep(ctx)
        val drop = now.filter { it !in keep && !it.startsWith(ctx.packageName + "/") }
        if (drop.isEmpty()) return
        // Merge: a service turned on by hand while in Normal mode is added, never replaces the list.
        prefs(ctx).edit().putStringSet(P_HELD, held(ctx) + drop).apply()
        val left = now - drop.toSet()
        write(ctx, left)
        Log.i(TAG, "accessibility off: ${drop.size} service(s)")
    }

    /**
     * Dev mode: put held services back, plus whatever is on now. Services that were
     * uninstalled meanwhile are dropped. [only] restores just those.
     */
    fun restore(ctx: Context, only: Set<String>? = null) {
        val held = held(ctx)
        val back = if (only == null) held else held.intersect(only)
        if (back.isEmpty()) return
        val installed = installed(ctx).map { it.component }.toSet()
        // If the list can't be read, don't drop anything.
        val valid = if (installed.isEmpty()) back else back.filter { it in installed }
        val result = LinkedHashSet(enabled(ctx)).apply { addAll(valid) }
        write(ctx, result)
        prefs(ctx).edit().putStringSet(P_HELD, held - back).apply()
        Log.i(TAG, "accessibility restored: ${valid.size} service(s)")
    }

    /**
     * List first, then the master flag: some OEM builds (Samsung, Xiaomi) only rebind
     * services when accessibility_enabled changes after the list is written.
     */
    private fun write(ctx: Context, services: Collection<String>) {
        val cr = ctx.contentResolver
        Settings.Secure.putString(cr, KEY_SERVICES, services.joinToString(":"))
        Settings.Secure.putInt(cr, KEY_ENABLED, if (services.isEmpty()) 0 else 1)
    }

    private fun norm(s: String): String? =
        s.trim().takeIf { it.isNotEmpty() }?.let { ComponentName.unflattenFromString(it)?.flattenToString() }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
