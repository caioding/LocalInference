package com.example.localinference.cloud

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CloudCallResult(
    val results: JSONArray,
    val roundtripMs: Long,
    val error: String? = null,
)

class CloudClient(private val endpoint: String) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    fun infer(imageId: String, jpegBytes: ByteArray, model: String? = null): CloudCallResult {
        val url = endpoint.trimEnd('/') + "/infer"
        val builder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image_id", imageId)
            .addFormDataPart(
                "image",
                imageId,
                jpegBytes.toRequestBody("image/jpeg".toMediaType()),
            )
        if (model != null) builder.addFormDataPart("model", model)
        val body = builder.build()
        val req = Request.Builder().url(url).post(body).build()
        val t0 = System.currentTimeMillis()
        return try {
            http.newCall(req).execute().use { resp ->
                val rtt = System.currentTimeMillis() - t0
                if (!resp.isSuccessful) {
                    CloudCallResult(JSONArray(), rtt, "HTTP ${resp.code}")
                } else {
                    val text = resp.body?.string().orEmpty()
                    val parsed = JSONObject(text).optJSONArray("results") ?: JSONArray()
                    CloudCallResult(parsed, rtt)
                }
            }
        } catch (t: Throwable) {
            CloudCallResult(JSONArray(), System.currentTimeMillis() - t0, t.message)
        }
    }
}
