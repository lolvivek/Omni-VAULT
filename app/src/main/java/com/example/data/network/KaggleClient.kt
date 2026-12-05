package com.example.data.network

import com.example.domain.model.KaggleQuota
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.round

class KaggleException(val code: String, override val message: String) : Exception(message)

/**
 * Queries Kaggle's official GetAcceleratorQuotaStatistics endpoint using the
 * user's API token, ported from worker/app.ts.
 */
class KaggleClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(false)
        .build(),
) {
    companion object {
        private const val KAGGLE_QUOTA_URL =
            "https://api.kaggle.com/v1/kernels.KernelsApiService/GetAcceleratorQuotaStatistics"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val DURATION_PART = Regex("""(-?\d+(?:\.\d+)?)(ns|us|µs|ms|s|m|h)""")
        private val SCALES = mapOf(
            "ns" to 1e-9,
            "us" to 1e-6,
            "µs" to 1e-6,
            "ms" to 1e-3,
            "s" to 1.0,
            "m" to 60.0,
            "h" to 3600.0,
        )
    }

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchQuota(apiToken: String): KaggleQuota = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(KAGGLE_QUOTA_URL)
            .post("{}".toRequestBody(JSON_MEDIA))
            .header("Authorization", "Bearer $apiToken")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("User-Agent", "OmniVault/0.4")
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (_: Exception) {
            throw KaggleException("kaggle_quota_unavailable", "Could not verify the Kaggle token right now.")
        }

        response.use { res ->
            if (!res.isSuccessful) {
                if (res.code == 401 || res.code == 403) {
                    throw KaggleException("kaggle_auth_failed", "Kaggle rejected this API token.")
                }
                throw KaggleException("kaggle_quota_unavailable", "Kaggle quota could not be read right now (${res.code}).")
            }

            val body = res.body?.string().orEmpty()
            val payload = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                ?: throw KaggleException("kaggle_quota_unavailable", "Unexpected response from Kaggle.")

            val gpuQuota = payload["gpuQuota"] as? JsonObject
            val used = durationSeconds(gpuQuota?.get("timeUsed") as? JsonPrimitive)
            val reserved = durationSeconds(gpuQuota?.get("timeReserved") as? JsonPrimitive) ?: 0.0
            val total = durationSeconds(gpuQuota?.get("totalTimeAllowed") as? JsonPrimitive)

            if (used == null || total == null) {
                throw KaggleException("kaggle_quota_unavailable", "Kaggle quota fields were missing.")
            }

            val refreshAt = (payload["quotaRefreshTime"] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.content

            KaggleQuota(
                gpuUsedHours = round2(used / 3600.0),
                gpuReservedHours = round2(reserved / 3600.0),
                gpuTotalHours = round2(total / 3600.0),
                gpuRemainingHours = round2(max(0.0, total - used - reserved) / 3600.0),
                refreshAt = refreshAt,
                fetchedAt = Instant.now().toString(),
            )
        }
    }

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    fun durationSeconds(primitive: JsonPrimitive?): Double? {
        if (primitive == null) return null
        if (!primitive.isString) return primitive.doubleOrNull
        val text = primitive.content
        val matches = DURATION_PART.findAll(text).toList()
        if (matches.isEmpty()) return null
        return matches.sumOf { match ->
            val num = match.groupValues[1].toDoubleOrNull() ?: 0.0
            val scale = SCALES[match.groupValues[2]] ?: 1.0
            num * scale
        }
    }
}
