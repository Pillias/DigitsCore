package com.digitscore.app.data.benchmark

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** 서버와 주고받는 세 가지 요청. 시험에서는 가짜 구현을 씁니다. */
interface BenchmarkTransport {
    fun postDaily(body: JSONObject): UploadResult
    fun delete(ids: List<String>): Boolean
    /** 304면 [TableResponse.notModified]. 실패면 null. */
    fun fetchTable(etag: String?): TableResponse?

    data class TableResponse(val body: String?, val etag: String?, val notModified: Boolean)

    /** SENT: 저장됨. REJECTED: 서버가 이 요약을 받지 않음(다시 보내도 같음). FAILED: 네트워크·서버 문제로 나중에 다시. */
    enum class UploadResult { SENT, REJECTED, FAILED }
}

/**
 * 표준 라이브러리 HttpURLConnection만 씁니다(분석·광고 SDK 없음). HTTPS 주소만 받고,
 * 쿠키·계정 헤더를 보내지 않습니다.
 */
class HttpBenchmarkTransport(baseUrl: String) : BenchmarkTransport {
    private val base = baseUrl.trimEnd('/')

    init {
        require(base.startsWith("https://")) { "Benchmark endpoint must use HTTPS" }
    }

    override fun postDaily(body: JSONObject): BenchmarkTransport.UploadResult {
        val code = post("$base/v1/daily", body.toString()) ?: return BenchmarkTransport.UploadResult.FAILED
        return when {
            code in 200..299 -> BenchmarkTransport.UploadResult.SENT
            // 408·429는 잠시 뒤 다시. 그 밖의 4xx(형식·날짜 범위)는 다시 보내도 같으므로 건너뜁니다.
            code == 408 || code == 429 -> BenchmarkTransport.UploadResult.FAILED
            code in 400..499 -> BenchmarkTransport.UploadResult.REJECTED
            else -> BenchmarkTransport.UploadResult.FAILED
        }
    }

    override fun delete(ids: List<String>): Boolean =
        ids.isEmpty() || post("$base/v1/delete", JSONObject().put("pids", JSONArray(ids)).toString()) in 200..299

    override fun fetchTable(etag: String?): BenchmarkTransport.TableResponse? = runCatching {
        val conn = open("$base/v1/benchmark_v1.json", "GET")
        try {
            etag?.let { conn.setRequestProperty("If-None-Match", it) }
            when (conn.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> BenchmarkTransport.TableResponse(null, etag, true)
                HttpURLConnection.HTTP_OK -> {
                    val text = conn.inputStream.use { input ->
                        val bytes = input.readNBytesCompat(MAX_TABLE_BYTES + 1)
                        if (bytes.size > MAX_TABLE_BYTES) return null
                        String(bytes, Charsets.UTF_8)
                    }
                    BenchmarkTransport.TableResponse(text, conn.getHeaderField("ETag"), false)
                }
                else -> null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /** 응답 코드. 연결 실패면 null. */
    private fun post(url: String, json: String): Int? = runCatching {
        val conn = open(url, "POST")
        try {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun open(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MILLIS
            readTimeout = TIMEOUT_MILLIS
            useCaches = false
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "DigitsCore")
        }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (out.size() < limit) {
            val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    companion object {
        private const val TIMEOUT_MILLIS = 15_000
        /** 평균표는 수 KB입니다. 이보다 크면 받지 않습니다. */
        const val MAX_TABLE_BYTES = 256 * 1024
    }
}
