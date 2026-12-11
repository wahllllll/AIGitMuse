package com.aigitmuse.llm

import com.aigitmuse.model.ApiProtocol
import com.aigitmuse.model.ProviderConfig
import com.aigitmuse.model.ProxyConfig
import com.aigitmuse.model.ThinkingEffort
import com.aigitmuse.net.ProxyHttpClientFactory
import com.google.gson.Gson
import com.google.gson.JsonParser
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

data class DiscoveredModel(val id: String, val name: String)
data class DiscoveryResult(val ok: Boolean, val models: List<DiscoveredModel>, val ms: Long, val error: String? = null)
data class TestChatResult(val ok: Boolean, val ms: Long, val reply: String? = null, val error: String? = null)

object LlmClient {
    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun applyAuth(builder: Request.Builder, protocol: ApiProtocol, apiKey: String) {
        builder.header("User-Agent", "AIGitMuse/0.1.5")
        val trimmed = apiKey.trim()
        if (protocol == ApiProtocol.ANTHROPIC_MESSAGES) {
            if (trimmed.isNotEmpty()) builder.header("x-api-key", trimmed)
            builder.header("anthropic-version", ProtocolEndpoints.ANTHROPIC_VERSION)
        } else {
            if (trimmed.isNotEmpty()) builder.header("Authorization", "Bearer $trimmed")
        }
    }

    fun discoverModels(
        protocol: ApiProtocol,
        baseUrl: String,
        apiKey: String,
        proxyId: String,
        proxies: List<ProxyConfig>,
        proxyPassResolver: (String) -> String
    ): DiscoveryResult {
        if (apiKey.isBlank() && !ProtocolEndpoints.isLocalBaseUrl(baseUrl)) return DiscoveryResult(false, emptyList(), 0, "缺少 API Key，无法拉取模型列表")
        val t0 = System.currentTimeMillis()
        return try {
            val client = ProxyHttpClientFactory.buildClient(proxyId, proxies, proxyPassResolver, readTimeoutSec = 25)
            val url = ProtocolEndpoints.computeModelsEndpoint(protocol, baseUrl)
            val req = Request.Builder().url(url).get().also { applyAuth(it, protocol, apiKey) }.build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val ms = System.currentTimeMillis() - t0
                if (!resp.isSuccessful) {
                    return DiscoveryResult(false, emptyList(), ms, "HTTP ${resp.code}: ${body.take(160)}")
                }
                val root = JsonParser.parseString(body)
                val arr = when {
                    root.isJsonArray -> root.asJsonArray
                    root.isJsonObject && root.asJsonObject.has("data") -> root.asJsonObject.getAsJsonArray("data")
                    root.isJsonObject && root.asJsonObject.has("models") && root.asJsonObject.get("models").isJsonArray ->
                        root.asJsonObject.getAsJsonArray("models")
                    else -> null
                }
                val models = mutableListOf<DiscoveredModel>()
                arr?.forEach { el ->
                    if (el.isJsonObject) {
                        val obj = el.asJsonObject
                        val id = obj.get("id")?.asString ?: obj.get("model")?.asString ?: obj.get("name")?.asString ?: ""
                        if (id.isNotBlank()) {
                            val name = obj.get("display_name")?.asString ?: obj.get("displayName")?.asString ?: obj.get("name")?.asString ?: id
                            models.add(DiscoveredModel(id.trim(), name.trim()))
                        }
                    }
                }
                DiscoveryResult(true, models, ms)
            }
        } catch (e: Exception) {
            DiscoveryResult(false, emptyList(), System.currentTimeMillis() - t0, e.message ?: e.javaClass.simpleName)
        }
    }

    fun testModelChat(
        provider: ProviderConfig,
        apiKey: String,
        modelId: String,
        effort: ThinkingEffort,
        proxies: List<ProxyConfig>,
        proxyPassResolver: (String) -> String
    ): TestChatResult {
        if (apiKey.isBlank() && !ProtocolEndpoints.isLocalBaseUrl(provider.baseUrl)) return TestChatResult(false, 0, error = "缺少 API Key")
        val protocol = ApiProtocol.fromWire(provider.protocol)
        val t0 = System.currentTimeMillis()
        return try {
            val client = ProxyHttpClientFactory.buildClient(provider.proxyId, proxies, proxyPassResolver, readTimeoutSec = 30)
            val url = ProtocolEndpoints.computeChatEndpoint(protocol, provider.baseUrl)
            val bodyJson = ProtocolEndpoints.buildChatBody(protocol, modelId, "Reply OK", effort, stream = false, maxTokens = 64)
            val req = Request.Builder()
                .url(url)
                .post(gson.toJson(bodyJson).toRequestBody(jsonMedia))
                .header("Accept", "application/json")
                .also { applyAuth(it, protocol, apiKey) }
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val ms = System.currentTimeMillis() - t0
                if (!resp.isSuccessful) {
                    val hint = when (resp.code) {
                        401, 403 -> "API Key 无效或无该模型权限"
                        404 -> "接口 404，请检查 API 协议与 /v1 路径"
                        else -> body.take(160)
                    }
                    return TestChatResult(false, ms, error = "HTTP ${resp.code}：$hint")
                }
                val parsed = JsonParser.parseString(body).asJsonObject
                val reply = ProtocolEndpoints.extractNonStreamText(protocol, parsed).trim().ifEmpty { "OK" }
                TestChatResult(true, ms, reply = reply.take(80))
            }
        } catch (e: Exception) {
            TestChatResult(false, System.currentTimeMillis() - t0, error = e.message ?: e.javaClass.simpleName)
        }
    }

    fun createStreamCall(
        provider: ProviderConfig,
        apiKey: String,
        modelId: String,
        effort: ThinkingEffort,
        prompt: String,
        proxies: List<ProxyConfig>,
        proxyPassResolver: (String) -> String
    ): Pair<ApiProtocol, Call> {
        require(apiKey.isNotBlank() || ProtocolEndpoints.isLocalBaseUrl(provider.baseUrl)) { "站点「${provider.name}」未配置 API Key，请先在 Settings -> Tools -> AIGitMuse 中填写。" }
        val protocol = ApiProtocol.fromWire(provider.protocol)
        val client = ProxyHttpClientFactory.buildClient(provider.proxyId, proxies, proxyPassResolver, readTimeoutSec = 120)
        val url = ProtocolEndpoints.computeChatEndpoint(protocol, provider.baseUrl)
        val bodyJson = ProtocolEndpoints.buildChatBody(protocol, modelId, prompt, effort, stream = true, maxTokens = 1024)
        val req = Request.Builder()
            .url(url)
            .post(gson.toJson(bodyJson).toRequestBody(jsonMedia))
            .header("Accept", "text/event-stream")
            .also { applyAuth(it, protocol, apiKey) }
            .build()
        return protocol to client.newCall(req)
    }

    fun executeStream(protocol: ApiProtocol, call: Call, onUpdate: (String) -> Unit): String {
        call.execute().use { resp ->
            if (!resp.isSuccessful) {
                val err = resp.body?.string().orEmpty()
                throw IllegalStateException("模型请求失败 HTTP ${resp.code}: ${err.take(200)}")
            }
            val body = resp.body ?: throw IllegalStateException("模型返回空响应体")
            val contentType = resp.header("Content-Type").orEmpty()
            if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                val parsed = JsonParser.parseString(body.string()).asJsonObject
                val clean = ProtocolEndpoints.cleanCommitMessage(ProtocolEndpoints.extractNonStreamText(protocol, parsed))
                onUpdate(clean)
                return clean
            }

            val acc = StringBuilder()
            var lastEmit = 0L
            BufferedReader(InputStreamReader(body.byteStream(), StandardCharsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val data = trimmed.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    try {
                        val delta = ProtocolEndpoints.extractSseDelta(protocol, JsonParser.parseString(data).asJsonObject)
                        if (delta.isNotEmpty()) {
                            acc.append(delta)
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 50) {
                                lastEmit = now
                                onUpdate(ProtocolEndpoints.cleanCommitMessage(acc.toString()))
                            }
                        }
                    } catch (_: Exception) {
                        // skip keepalive or non-JSON SSE lines
                    }
                }
            }
            val finalClean = ProtocolEndpoints.cleanCommitMessage(acc.toString())
            onUpdate(finalClean)
            return finalClean
        }
    }
}
