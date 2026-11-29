package com.ashok.routertunes

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class RouterTunesProfile(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val password: String,
    val root: String
)

/** Encrypts connection passwords with an AES-GCM key held by Android Keystore. */
private object RouterTunesCredentialCrypto {
    private const val KEY_ALIAS = "routertunes.profile.credentials.v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(value: String): String {
        if (value.isEmpty()) return ""
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    fun decrypt(value: String): String {
        if (value.isEmpty()) return ""
        return runCatching {
            val bytes = Base64.decode(value, Base64.NO_WRAP)
            require(bytes.size > 12) { "Invalid encrypted credential" }
            val iv = bytes.copyOfRange(0, 12)
            val ciphertext = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrDefault("")
    }
}

object RouterTunesProfileStore {
    private const val PROFILES_KEY = "ftpProfilesV2"
    private const val MIGRATED_KEY = "ftpProfilesMigratedV2"

    @Synchronized
    fun load(prefs: SharedPreferences): List<RouterTunesProfile> {
        migrateLegacyProfiles(prefs)
        val array = runCatching { JSONArray(prefs.getString(PROFILES_KEY, "[]") ?: "[]") }.getOrDefault(JSONArray())
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                val host = item.optString("host").trim()
                val port = item.optInt("port", 21)
                if (name.isBlank() || host.isBlank() || port !in 1..65535) continue
                add(
                    RouterTunesProfile(
                        id = item.optString("id").ifBlank { name },
                        name = name,
                        host = host,
                        port = port,
                        username = item.optString("username"),
                        password = RouterTunesCredentialCrypto.decrypt(item.optString("passwordEncrypted")),
                        root = item.optString("root").ifBlank { "/" }
                    )
                )
            }
        }
    }

    @Synchronized
    fun save(prefs: SharedPreferences, profiles: List<RouterTunesProfile>) {
        val array = JSONArray()
        profiles.forEach { profile ->
            array.put(
                JSONObject()
                    .put("id", profile.id)
                    .put("name", profile.name)
                    .put("host", profile.host)
                    .put("port", profile.port)
                    .put("username", profile.username)
                    .put("passwordEncrypted", RouterTunesCredentialCrypto.encrypt(profile.password))
                    .put("root", profile.root)
            )
        }
        prefs.edit().putString(PROFILES_KEY, array.toString()).apply()
    }

    private fun migrateLegacyProfiles(prefs: SharedPreferences) {
        if (prefs.getBoolean(MIGRATED_KEY, false)) return
        val keys = prefs.all.keys.toList()
        val names = keys.filter { it.startsWith("p_") && it.endsWith("_host") }
            .map { it.removePrefix("p_").removeSuffix("_host") }
            .distinct()
        val profiles = mutableListOf<RouterTunesProfile>()
        names.forEach { name ->
            val host = prefs.getString("p_${name}_host", null).orEmpty().trim()
            val port = prefs.getString("p_${name}_port", "21")?.toIntOrNull() ?: 21
            if (host.isNotBlank() && port in 1..65535) {
                profiles += RouterTunesProfile(
                    id = name,
                    name = name,
                    host = host,
                    port = port,
                    username = prefs.getString("p_${name}_username", "").orEmpty(),
                    password = prefs.getString("p_${name}_password", "").orEmpty(),
                    root = prefs.getString("p_${name}_root", "/")?.ifBlank { "/" } ?: "/"
                )
            }
        }
        if (profiles.isNotEmpty()) save(prefs, profiles)
        val editor = prefs.edit()
        names.forEach { name ->
            listOf("host", "port", "username", "password", "root").forEach { key ->
                editor.remove("p_${name}_$key")
            }
        }
        // Older builds also duplicated the last connection in unencrypted global keys.
        listOf("host", "port", "username", "password", "root").forEach { key -> editor.remove(key) }
        editor.putBoolean(MIGRATED_KEY, true).apply()
    }

}
