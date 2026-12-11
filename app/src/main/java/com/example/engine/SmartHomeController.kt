package com.example.engine

import com.example.data.SmartHomeDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class SmartHomeExecutionResult(
    val success: Boolean,
    val statusCode: Int,
    val message: String
)

class SmartHomeController {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun triggerDevice(
        device: SmartHomeDevice,
        targetOn: Boolean
    ): SmartHomeExecutionResult = withContext(Dispatchers.IO) {
        val url = device.endpointUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext SmartHomeExecutionResult(
                success = false,
                statusCode = 0,
                message = "Invalid endpoint URL. Must begin with http:// or https://"
            )
        }

        val payload = if (targetOn) device.payloadOn else device.payloadOff
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()
        val requestBuilder = Request.Builder().url(url)

        if (device.apiKey.isNotBlank()) {
            val headerName = device.authHeaderName.trim().ifBlank { "Authorization" }
            val headerValue = if (headerName.equals("Authorization", ignoreCase = true) &&
                !device.apiKey.startsWith("Bearer ", ignoreCase = true) &&
                !device.apiKey.startsWith("Basic ", ignoreCase = true)
            ) {
                "Bearer ${device.apiKey.trim()}"
            } else {
                device.apiKey.trim()
            }
            requestBuilder.addHeader(headerName, headerValue)
        }

        when (device.httpMethod.uppercase()) {
            "GET" -> requestBuilder.get()
            "PUT" -> requestBuilder.put(payload.toRequestBody(jsonMediaType))
            else -> requestBuilder.post(payload.toRequestBody(jsonMediaType))
        }

        return@withContext try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val bodyPreview = response.body?.string()?.take(120).orEmpty()
                if (response.isSuccessful) {
                    SmartHomeExecutionResult(
                        success = true,
                        statusCode = response.code,
                        message = "HTTP ${response.code} OK${if (bodyPreview.isNotBlank()) " — $bodyPreview" else ""}"
                    )
                } else {
                    SmartHomeExecutionResult(
                        success = false,
                        statusCode = response.code,
                        message = "HTTP ${response.code}: ${response.message}"
                    )
                }
            }
        } catch (e: Exception) {
            SmartHomeExecutionResult(
                success = false,
                statusCode = -1,
                message = e.localizedMessage ?: "Network request failed"
            )
        }
    }
}
