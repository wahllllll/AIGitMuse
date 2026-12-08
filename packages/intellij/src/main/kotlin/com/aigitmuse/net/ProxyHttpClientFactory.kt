package com.aigitmuse.net

import com.aigitmuse.model.ProxyConfig
import com.aigitmuse.model.ProxyType
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.util.concurrent.TimeUnit

object ProxyHttpClientFactory {
    fun buildClient(
        proxyId: String,
        proxies: List<ProxyConfig>,
        passwordResolver: (String) -> String = { "" },
        readTimeoutSec: Long = 120
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)

        when {
            proxyId.isBlank() || proxyId == "direct" -> {
                builder.proxy(Proxy.NO_PROXY)
            }
            proxyId == "system" -> {
                // Uses JVM/IDE default ProxySelector
            }
            else -> {
                val cfg = proxies.firstOrNull { it.id == proxyId }
                    ?: throw IllegalStateException("未找到绑定的代理配置 ($proxyId)，已拒绝静默回退直连，请检查代理设置。")
                val type = ProxyType.fromWire(cfg.type)
                val addr = InetSocketAddress.createUnresolved(cfg.host.trim(), cfg.port)
                when (type) {
                    ProxyType.HTTP, ProxyType.HTTPS -> {
                        builder.proxy(Proxy(Proxy.Type.HTTP, addr))
                        if (cfg.username.isNotBlank()) {
                            val pass = passwordResolver(cfg.id)
                            val cred = Credentials.basic(cfg.username, pass)
                            builder.proxyAuthenticator { _, response ->
                                response.request.newBuilder().header("Proxy-Authorization", cred).build()
                            }
                        }
                    }
                    ProxyType.SOCKS5, ProxyType.SOCKS5h -> {
                        builder.proxy(Proxy(Proxy.Type.SOCKS, addr))
                        if (type == ProxyType.SOCKS5h) {
                            // Defer DNS resolution to SOCKS5 proxy when possible
                            builder.dns(object : Dns {
                                override fun lookup(hostname: String): List<InetAddress> = try {
                                    Dns.SYSTEM.lookup(hostname)
                                } catch (_: Exception) {
                                    listOf(InetAddress.getByAddress(hostname, byteArrayOf(0, 0, 0, 0)))
                                }
                            })
                        }
                    }
                }
            }
        }
        return builder.build()
    }

    fun testTcp(host: String, port: Int, timeoutMs: Int = 4000): Pair<Boolean, String> {
        val t0 = System.currentTimeMillis()
        return try {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(host.trim(), port), timeoutMs)
            }
            true to "TCP 握手成功 (${System.currentTimeMillis() - t0}ms)"
        } catch (e: Exception) {
            false to "连接失败：${e.message ?: e.javaClass.simpleName}"
        }
    }
}
