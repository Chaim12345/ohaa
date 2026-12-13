package com.example.data.api

import com.example.data.model.ConversationResponse
import com.example.data.model.EventResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import java.net.URI

class AuthInterceptor(private val apiKeyProvider: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
            .header("User-Agent", "OpenHands-Android-Cloud/1.0")
            .header("Accept", "application/json")

        val key = apiKeyProvider().trim()
        if (key.isNotEmpty()) {
            builder.header("Authorization", "Bearer $key")
        }

        return chain.proceed(builder.build())
    }
}

object ApiClient {
    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    fun create(
        baseUrlProvider: () -> String,
        apiKeyProvider: () -> String
    ): OpenHandsApiService {
        // Never log bodies/headers: requests carry the Authorization bearer key.
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.NONE
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(apiKeyProvider))
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val configuredUrl = baseUrlProvider().trim()
        val sanitizedUrl = if (configuredUrl.contains("://")) configuredUrl else "https://$configuredUrl"
        val parsedUrl = URI(sanitizedUrl)
        require(parsedUrl.scheme.equals("https", ignoreCase = true) && !parsedUrl.host.isNullOrBlank()) {
            "OpenHands endpoint must be a valid HTTPS URL. Plain HTTP endpoints are blocked to protect your API key."
        }
        require(parsedUrl.userInfo == null) { "Do not embed credentials in the endpoint URL." }
        val normalizedUrl = if (sanitizedUrl.endsWith("/")) sanitizedUrl else "$sanitizedUrl/"

        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenHandsApiService::class.java)
    }

    fun parseNextPageId(rawJson: String): String? {
        return try {
            JSONObject(rawJson).optString("next_page_id").takeIf { it.isNotBlank() && it != "null" }
        } catch (_: Exception) {
            null
        }
    }

    fun parseConversation(rawJson: String): ConversationResponse? {
        return try {
            val adapter = moshi.adapter(ConversationResponse::class.java)
            adapter.fromJson(rawJson)
        } catch (e: Exception) {
            null
        }
    }

    fun parseConversationList(rawJson: String): List<ConversationResponse> {
        val list = mutableListOf<ConversationResponse>()
        try {
            val trimmed = rawJson.trim()
            val adapter = moshi.adapter(ConversationResponse::class.java)
            if (trimmed.startsWith("[")) {
                val jsonArray = JSONArray(trimmed)
                for (i in 0 until jsonArray.length()) {
                    // Batch responses contain null placeholders for unknown ids.
                    val item = jsonArray.optJSONObject(i) ?: continue
                    adapter.fromJson(item.toString())?.let { list.add(it) }
                }
            } else if (trimmed.startsWith("{")) {
                val jsonObject = JSONObject(trimmed)
                val array = when {
                    jsonObject.has("conversations") -> jsonObject.getJSONArray("conversations")
                    jsonObject.has("items") -> jsonObject.getJSONArray("items")
                    jsonObject.has("results") -> jsonObject.getJSONArray("results")
                    else -> null
                }
                if (array != null) {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        adapter.fromJson(item.toString())?.let { list.add(it) }
                    }
                } else {
                    // Single conversation object
                    adapter.fromJson(trimmed)?.let { list.add(it) }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun parseEventList(rawJson: String): List<EventResponse> {
        val list = mutableListOf<EventResponse>()
        try {
            val trimmed = rawJson.trim()
            val array = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val jsonObject = JSONObject(trimmed)
                    when {
                        jsonObject.has("items") -> jsonObject.optJSONArray("items")
                        jsonObject.has("events") -> jsonObject.optJSONArray("events")
                        else -> null
                    }
                }
                else -> null
            } ?: return list
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                list.add(parseEvent(item))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    /** Joins the text parts of a V1 content array (`[{type:"text",text:"…"}]`). */
    private fun contentPartsText(node: Any?): String {
        return when (node) {
            is String -> node
            is JSONArray -> buildString {
                for (i in 0 until node.length()) {
                    val part = node.optJSONObject(i) ?: continue
                    val text = part.optString("text").ifBlank { part.optString("content") }
                    if (text.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(text)
                    }
                }
            }
            else -> ""
        }
    }

    private fun parseEvent(obj: JSONObject): EventResponse {
        fun str(name: String): String? =
            obj.optString(name).takeIf { it.isNotBlank() && it != "null" }

        val actionObj = obj.optJSONObject("action")
        val oldStr = actionObj?.optString("old_str")?.takeIf { it.isNotBlank() }
        val newStr = actionObj?.optString("new_str")?.takeIf { it.isNotBlank() }
        val actionDetail = when {
            oldStr != null || newStr != null -> buildString {
                if (oldStr != null) append("- ").append(oldStr)
                if (newStr != null) {
                    if (isNotEmpty()) append("\n")
                    append("+ ").append(newStr)
                }
            }
            else -> null
        }
        val path = actionObj?.optString("path")?.takeIf { it.isNotBlank() }
        val summary = str("summary") ?: path?.let { "Edited $it" }

        val observationObj = obj.optJSONObject("observation")
        val observationText = contentPartsText(observationObj?.optJSONArray("content"))
            .ifBlank { observationObj?.optString("content").orEmpty() }
            .takeIf { it.isNotBlank() }

        return EventResponse(
            id = str("id"),
            timestamp = str("timestamp"),
            source = str("source"),
            kind = str("kind"),
            toolName = str("tool_name"),
            llmText = contentPartsText(obj.optJSONObject("llm_message")?.optJSONArray("content"))
                .takeIf { it.isNotBlank() },
            reasoningText = str("reasoning_content")
                ?: contentPartsText(obj.optJSONArray("thought")).takeIf { it.isNotBlank() },
            actionCommand = actionObj?.optString("command")?.takeIf { it.isNotBlank() },
            actionSummary = summary,
            actionDetail = actionDetail,
            observationText = observationText
        )
    }
}
