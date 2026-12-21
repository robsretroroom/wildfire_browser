package app.hearth.wildfire

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.Autocomplete
import org.mozilla.geckoview.GeckoResult
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One saved sign-in. */
data class Login(val guid: String, val origin: String, val formAction: String?, val realm: String?, val username: String, val password: String) {
    val host get() = host(origin).ifEmpty { origin }

    fun entry(): Autocomplete.LoginEntry {
        val b = Autocomplete.LoginEntry.Builder().guid(guid).origin(origin).username(username).password(password)
        if (formAction != null) b.formActionOrigin(formAction)
        if (realm != null) b.httpRealm(realm)
        return b.build()
    }
}

/**
 * Wildfire's own password store. The sign-ins are kept in one file inside the app, encrypted with a key that Android's
 * keystore holds and never hands out, so the file is useless anywhere else. Nothing leaves the device.
 */
object Passwords : Autocomplete.StorageDelegate {
    private const val KEY = "wildfire-passwords"
    private lateinit var file: File
    val items = mutableStateListOf<Login>()
    /** Whether Wildfire fills in and offers to save passwords. */
    var enabled = true

    fun load(ctx: Context, prefs: Prefs) {
        file = File(ctx.filesDir, "logins.bin")
        enabled = prefs.savePasswords
        items.clear()
        if (!file.exists()) return
        runCatching {
            val raw = file.readText()
            val iv = Base64.decode(raw.substringBefore(':'), Base64.NO_WRAP)
            val data = Base64.decode(raw.substringAfter(':'), Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            val arr = JSONArray(String(c.doFinal(data)))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items += Login(
                    o.getString("guid"), o.getString("origin"), o.optString("action").ifEmpty { null }, o.optString("realm").ifEmpty { null },
                    o.getString("username"), o.getString("password"),
                )
            }
        }.onFailure { Log.w("Wildfire", "The saved passwords could not be read", it) }
    }

    private fun save() {
        runCatching {
            val arr = JSONArray()
            items.forEach { l ->
                arr.put(JSONObject().put("guid", l.guid).put("origin", l.origin).put("action", l.formAction ?: "").put("realm", l.realm ?: "")
                    .put("username", l.username).put("password", l.password))
            }
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key())
            val data = c.doFinal(arr.toString().toByteArray())
            val tmp = File(file.parentFile, "logins.tmp")
            tmp.writeText(Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP))
            tmp.renameTo(file)
        }.onFailure { Log.w("Wildfire", "The passwords could not be saved", it) }
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
        )
        return g.generateKey()
    }

    /** The sign-ins of [domain] and of its subdomains, as Firefox asks for them ("example.com"). */
    private fun forDomain(domain: String): List<Login> = items.filter {
        val h = Uri.parse(it.origin).host.orEmpty()
        h == domain || h.endsWith(".$domain") || domain.endsWith(".$h")
    }

    fun remove(l: Login) { items.remove(l); save() }

    fun clear() { items.clear(); save() }

    // ---- what Firefox's engine asks ----

    override fun onLoginFetch(domain: String): GeckoResult<Array<Autocomplete.LoginEntry>>? =
        if (!enabled) null else GeckoResult.fromValue(forDomain(domain).map { it.entry() }.toTypedArray())

    override fun onLoginFetch(): GeckoResult<Array<Autocomplete.LoginEntry>>? =
        if (!enabled) null else GeckoResult.fromValue(items.map { it.entry() }.toTypedArray())

    /** Called after the person agreed to save or update a sign-in (see Prompts.onLoginSave). */
    override fun onLoginSave(login: Autocomplete.LoginEntry) {
        if (!enabled) return
        val i = items.indexOfFirst { (login.guid != null && it.guid == login.guid) || (it.origin == login.origin && it.username == login.username) }
        val l = Login(
            login.guid ?: items.getOrNull(i)?.guid ?: UUID.randomUUID().toString(),
            login.origin, login.formActionOrigin, login.httpRealm, login.username, login.password,
        )
        if (i >= 0) items[i] = l else items += l
        save()
    }
}
