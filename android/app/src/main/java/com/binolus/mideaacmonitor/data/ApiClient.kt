package com.binolus.mideaacmonitor.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class ApiCallResult<T>(
    val data: T,
    val route: String // "LAN" or "Tailscale"
)

class ApiClient(
    private var primaryUrl: String,
    private var fallbackUrl: String
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }

    @Volatile
    private var preferFallback = false

    fun updateUrls(primary: String, fallback: String) {
        val cleanP = normalizeUrl(primary)
        val cleanF = normalizeUrl(fallback)
        if (cleanP != primaryUrl || cleanF != fallbackUrl) {
            primaryUrl = cleanP
            fallbackUrl = cleanF
            preferFallback = false
        }
    }

    private fun normalizeUrl(raw: String): String {
        val t = raw.trim().trimEnd('/')
        if (t.isBlank()) return ""
        return if (t.startsWith("http://") || t.startsWith("https://")) t else "http://$t"
    }

    private fun orderedCandidates(): List<Pair<String, String>> {
        val p = primaryUrl
        val f = fallbackUrl
        val list = mutableListOf<Pair<String, String>>()
        if (preferFallback && f.isNotBlank()) {
            list += "Tailscale" to f
            if (p.isNotBlank()) list += "LAN" to p
        } else {
            if (p.isNotBlank()) list += "LAN" to p
            if (f.isNotBlank()) list += "Tailscale" to f
        }
        return list
    }

    private suspend fun requestRaw(
        method: String,
        path: String,
        body: String? = null,
        maxAttempts: Int = 2
    ): ApiCallResult<String> = withContext(Dispatchers.IO) {
        val candidates = orderedCandidates()
        if (candidates.isEmpty()) error("Router URL is not configured")

        var lastErr: Exception? = null
        val attempts = maxAttempts.coerceAtLeast(1)

        for (attempt in 1..attempts) {
            for ((routeName, base) in candidates) {
                try {
                    val conn = (URL(base + path).openConnection() as HttpURLConnection).apply {
                        requestMethod = method
                        connectTimeout = if (routeName == "LAN" && candidates.size > 1) 2200 else 5000
                        readTimeout = 8000
                        useCaches = false
                        setRequestProperty("Accept", "application/json")
                        // Prevent reusing dead keep-alive sockets after Android app backgrounding
                        setRequestProperty("Connection", "close")
                        if (body != null) {
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        }
                    }
                    try {
                        if (body != null) {
                            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                        }
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val text = stream?.let { s ->
                            BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
                        }.orEmpty()
                        if (code !in 200..299) {
                            val errMsg = runCatching { json.decodeFromString<ApiError>(text).error }
                                .getOrNull()?.ifBlank { null } ?: "HTTP $code"
                            // Server responded with application error; do not retry or fall back.
                            throw IllegalStateException(errMsg)
                        }
                        preferFallback = (routeName == "Tailscale")
                        return@withContext ApiCallResult(text, routeName)
                    } finally {
                        conn.disconnect()
                    }
                } catch (e: IllegalStateException) {
                    throw e
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            if (attempt < attempts) {
                delay(350L)
            }
        }
        throw (lastErr ?: RuntimeException("Connection failed"))
    }

    suspend fun getStatus(): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("GET", "/api/status", maxAttempts = 2)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun getHistory(): ApiCallResult<HistoryResponse> {
        val res = requestRaw("GET", "/api/history", maxAttempts = 2)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun refresh(): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("POST", "/api/refresh", "{}", maxAttempts = 2)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun sendControl(req: ControlRequest): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("POST", "/api/control", json.encodeToString(req), maxAttempts = 1)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun toggleDisplay(): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("POST", "/api/display", "{}", maxAttempts = 1)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun setTimer(minutes: Int): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("POST", "/api/timer", json.encodeToString(TimerRequest(minutes)), maxAttempts = 1)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun setAutomation(req: AutomationRequest): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("POST", "/api/automation", json.encodeToString(req), maxAttempts = 1)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun setFollowMe(req: FollowMeRequest): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("POST", "/api/follow-me", json.encodeToString(req), maxAttempts = 1)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }

    suspend fun updateSettings(req: SettingsRequest): ApiCallResult<StatusSnapshot> {
        val res = requestRaw("POST", "/api/settings", json.encodeToString(req), maxAttempts = 1)
        return ApiCallResult(json.decodeFromString(res.data), res.route)
    }
}
