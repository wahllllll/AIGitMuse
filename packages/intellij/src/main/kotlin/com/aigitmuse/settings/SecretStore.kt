package com.aigitmuse.settings

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.credentialStore.generateServiceName
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.application.ApplicationManager
import java.util.concurrent.ConcurrentHashMap

object SecretStore {
    private const val SUBSYSTEM = "AIGitMuse"
    private val apiKeyCache = ConcurrentHashMap<String, String>()
    private val proxyPassCache = ConcurrentHashMap<String, String>()

    private fun attrs(key: String): CredentialAttributes =
        CredentialAttributes(generateServiceName(SUBSYSTEM, key))

    fun getApiKeyCached(providerId: String): String? = apiKeyCache[providerId]

    fun getApiKey(providerId: String): String {
        apiKeyCache[providerId]?.let { return it }
        val loaded = runCatching { PasswordSafe.instance.getPassword(attrs("apiKey.$providerId")).orEmpty() }.getOrDefault("")
        apiKeyCache[providerId] = loaded
        return loaded
    }

    /** Preload keys off-EDT so Settings UI never stalls on open. */
    fun preloadAsync(providerIds: Collection<String>, proxyIds: Collection<String>, onDone: () -> Unit = {}) {
        ApplicationManager.getApplication().executeOnPooledThread {
            providerIds.forEach { id -> if (!apiKeyCache.containsKey(id)) getApiKey(id) }
            proxyIds.forEach { id -> if (!proxyPassCache.containsKey(id)) getProxyPassword(id) }
            onDone()
        }
    }

    /** Updates memory cache immediately and persists to PasswordSafe asynchronously (0ms EDT block on Apply). */
    fun setApiKeyAsync(providerId: String, value: String) {
        apiKeyCache[providerId] = value
        ApplicationManager.getApplication().executeOnPooledThread {
            runCatching {
                val a = attrs("apiKey.$providerId")
                if (value.isBlank()) PasswordSafe.instance.set(a, null)
                else PasswordSafe.instance.set(a, Credentials(providerId, value))
            }
        }
    }

    fun setApiKey(providerId: String, value: String) = setApiKeyAsync(providerId, value)

    fun getProxyPassword(proxyId: String): String {
        proxyPassCache[proxyId]?.let { return it }
        val loaded = runCatching { PasswordSafe.instance.getPassword(attrs("proxyPass.$proxyId")).orEmpty() }.getOrDefault("")
        proxyPassCache[proxyId] = loaded
        return loaded
    }

    fun setProxyPasswordAsync(proxyId: String, value: String) {
        proxyPassCache[proxyId] = value
        ApplicationManager.getApplication().executeOnPooledThread {
            runCatching {
                val a = attrs("proxyPass.$proxyId")
                if (value.isBlank()) PasswordSafe.instance.set(a, null)
                else PasswordSafe.instance.set(a, Credentials(proxyId, value))
            }
        }
    }

    fun setProxyPassword(proxyId: String, value: String) = setProxyPasswordAsync(proxyId, value)
}
