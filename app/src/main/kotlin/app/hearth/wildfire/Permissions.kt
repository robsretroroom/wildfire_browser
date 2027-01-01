package app.hearth.wildfire

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import org.mozilla.geckoview.GeckoSession

// ---- what only Android can allow ----

/**
 * Wildfire's own window says first why, then Android asks; in the setup the step itself says it. [noun] is what it is in a sentence, [label] and
 * [sub] its row in Settings, [about] the text beside the row. [permissions] are Android's names; the browser role and Do not disturb have none.
 */
enum class Ask(
    val key: String, val noun: String, val label: String, val sub: String, val about: String, vararg val permissions: String,
) {
    CAMERA("camera", "the camera", "Camera", "For websites that ask for it", "Lets a website use the camera. Every website still asks you on its own.", Manifest.permission.CAMERA),
    MICROPHONE("microphone", "the microphone", "Microphone", "For websites that ask for it", "Lets a website use the microphone. Every website still asks you on its own.", Manifest.permission.RECORD_AUDIO),
    PLACE(
        "place", "your location", "Location", "For websites that ask for it", "Lets a website know where you are. Every website still asks you on its own.",
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
    ),
    NOTES("notes", "notifications", "Notifications", "Show how far a download is", "Downloads show how far they are in a notification, and websites you allow can send some.", "android.permission.POST_NOTIFICATIONS"),
    BROWSER("browser", "links", "Default browser", "Opens links from other apps", "Links from your other apps open in Wildfire."),
    QUIET("quiet", "Do not disturb", "Do not disturb", "For the tile in the quick menu", "Lets the quick menu switch Do not disturb on and off."),
}

/** Whether Android allows it now. */
fun MainActivity.allowed(what: Ask): Boolean = when (what) {
    Ask.BROWSER -> runCatching { getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_BROWSER) == true }.getOrDefault(false)
    Ask.QUIET -> getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true
    // before Android 13 nobody has to ask for notifications
    Ask.NOTES -> Build.VERSION.SDK_INT < 33 || has(what)
    else -> has(what)
}

private fun MainActivity.has(what: Ask) = what.permissions.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

/** Android asked for it, and the answer was no (or Android has taken it back since). */
fun MainActivity.refused(what: Ask): Boolean = what.key in prefs.asked && !allowed(what)

/** After a no Android asks once more at most; then its own question stays away, and only its settings help. */
private fun MainActivity.silent(what: Ask): Boolean = refused(what) && what.permissions.none { shouldShowRequestPermissionRationale(it) }

/** Android is about to ask: from now on a missing permission counts as a no. */
internal fun MainActivity.asking(vararg what: Ask) { prefs.asked = prefs.asked + what.map { it.key }; settingsVersion++ }

/** "the camera and the microphone". */
private fun words(what: List<Ask>) = what.joinToString(" and ") { it.noun }

/**
 * Asks Android for [what], from Settings, the quick menu or ([window] false) the setup, whose step says already what it is for. After a no it
 * opens Android's settings, which is what its row says then.
 */
fun MainActivity.askFor(what: Ask, window: Boolean = true) {
    if (allowed(what)) { if (what == Ask.BROWSER) toast("Wildfire is already the default browser") else openAndroid(what); return }
    if (what.permissions.isNotEmpty() && silent(what) || what == Ask.BROWSER && refused(what)) { openAndroid(what); return }
    val go = { asking(what); askAndroid(what) }
    if (!window) { go(); return }
    val (title, text) = when (what) {
        Ask.BROWSER -> "Open links in Wildfire?" to "Links from your other apps open in Wildfire then. Android asks you next."
        Ask.QUIET -> "Allow Do not disturb?" to "The quick menu can switch it on and off then. Android shows a list next: turn on Wildfire there."
        else -> "Allow ${what.noun}?" to "${what.about} Android asks you next."
    }
    dialog = Dlg.Confirm(title, text, "Continue", "Not now", safe = false) { go() }
}

private fun MainActivity.askAndroid(what: Ask) {
    when (what) {
        Ask.BROWSER -> {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
                @Suppress("DEPRECATION") runCatching { startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER), 7) }.onSuccess { return }
            }
            openAndroid(what)
        }
        Ask.QUIET -> openAndroid(what)
        else -> askPermissions.launch(arrayOf(*what.permissions))
    }
}

/** The page of Android's settings where it can be changed. */
private fun MainActivity.openAndroid(what: Ask) = startSafe(
    when (what) {
        Ask.BROWSER -> Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        Ask.QUIET -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        Ask.NOTES -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
    },
)

/** A website needs something Android has not allowed Wildfire yet. [free]: nothing else is open, so a window may come now. */
internal fun MainActivity.askForPage(permissions: Array<String>, callback: GeckoSession.PermissionDelegate.Callback, free: Boolean) {
    val missing = Ask.entries.filter { a -> a.permissions.any { it in permissions } && !allowed(a) }
    if (missing.isEmpty()) {
        // one Wildfire has no words for is Android's to answer; what is allowed already needs nobody
        if (permissions.all { p -> Ask.entries.any { p in it.permissions } }) callback.grant() else launchForPage(permissions, callback)
        return
    }
    if (!free) { callback.reject(); return }
    val it = if (missing.size > 1) "them" else "it"
    if (missing.any { a -> silent(a) }) {
        callback.reject()
        dialog = Dlg.Confirm("Wildfire may not use ${words(missing)}", "A website asked for $it. Allow $it in Android settings, then try again on the page.", "Open settings", "Not now") { openAndroid(missing.first { a -> silent(a) }) }
        return
    }
    dialog = Dlg.Confirm(
        "Allow ${words(missing)}?", "A website wants to use $it. Android asks you next. Every website still asks you on its own.", "Continue", "Not now", onNo = { callback.reject() },
    ) { asking(*missing.toTypedArray()); launchForPage(permissions, callback) }
}
