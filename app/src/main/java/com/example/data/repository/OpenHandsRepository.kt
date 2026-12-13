package com.example.data.repository

import android.content.Context
import com.example.BuildConfig
import com.example.data.api.ApiClient
import com.example.data.api.OpenHandsApiService
import com.example.data.local.AgentEventEntity
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.SavedTemplateEntity
import com.example.data.local.SecurePreferences
import com.example.data.model.AgentEvent
import com.example.data.model.ConversationResponse
import com.example.data.model.ConversationStatus
import com.example.data.model.EventResponse
import com.example.data.model.CreateConversationRequest
import com.example.data.model.InitialMessage
import com.example.data.model.MessageContent
import com.example.data.model.OpenHandsConversation
import com.example.data.model.PromptTemplate
import com.example.data.model.SendMessageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class OpenHandsRepository(
    private val context: Context,
    private val database: AppDatabase
) {
    private val prefs = SecurePreferences(context)

    private val conversationDao = database.conversationDao()
    private val eventDao = database.eventDao()
    private val templateDao = database.templateDao()

    var apiKey: String
        get() {
            val key = prefs.getString("api_key", BuildConfig.OPENHANDS_API_KEY)
            return if (key == "OPENHANDS_API_KEY_PLACEHOLDER") "" else key
        }
        set(value) = prefs.putString("api_key", value.trim())

    var baseUrl: String
        get() = prefs.getString("base_url", "https://app.all-hands.dev")
        set(value) = prefs.putString("base_url", value.trim())

    private var apiService: OpenHandsApiService = createApiService()

    private fun createApiService(): OpenHandsApiService {
        return ApiClient.create(
            baseUrlProvider = { baseUrl },
            apiKeyProvider = { apiKey }
        )
    }

    fun updateConfig(newKey: String, newUrl: String): Result<Unit> {
        return try {
            val normalizedUrl = newUrl.trim().ifEmpty { "https://app.all-hands.dev" }
            // Validate before persisting so a malformed or HTTP URL cannot crash the UI
            // or replace the last known-good connection settings.
            val newService = ApiClient.create(
                baseUrlProvider = { normalizedUrl },
                apiKeyProvider = { newKey.trim() }
            )
            apiKey = newKey
            baseUrl = normalizedUrl
            apiService = newService
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Reactive streams from Room
    val conversationsFlow: Flow<List<OpenHandsConversation>> =
        conversationDao.getAllConversations().map { list -> list.map { it.toDomain() } }

    val templatesFlow: Flow<List<PromptTemplate>> =
        templateDao.getAllTemplates().map { list -> list.map { it.toDomain() } }

    fun getConversationFlow(id: String): Flow<OpenHandsConversation?> =
        conversationDao.getConversationById(id).map { it?.toDomain() }

    fun getEventsFlow(conversationId: String): Flow<List<AgentEvent>> =
        eventDao.getEventsForConversation(conversationId).map { list -> list.map { it.toDomain() } }

    // Server timestamps are ISO-8601, with or without zone and with arbitrary
    // fractional digits ("2026-12-12T12:06:15.892328Z"). Normalize fractions
    // to millis so SimpleDateFormat parses them correctly.
    private fun parseIsoMillis(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val normalized = value.trim().replace(Regex("(\\.\\d{3})\\d+"), "$1")
        val hasZone = normalized.endsWith("Z") ||
            Regex("([+-]\\d{2}:?\\d{2})$").containsMatchIn(normalized)
        val patterns = if (hasZone) listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        ) else listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("'Z'")) fmt.timeZone = TimeZone.getTimeZone("UTC")
                return fmt.parse(normalized)?.time
            } catch (e: Exception) {
                // try next pattern
            }
        }
        return null
    }

    // AppConversation has no `status` field: execution_status wins, then sandbox_status.
    private fun mapConversationStatus(dto: ConversationResponse): String {
        dto.executionStatus?.lowercase()?.let { exec ->
            return when (exec) {
                "running" -> "WORKING"
                "finished" -> "FINISHED"
                "error", "stuck" -> "ERROR"
                "paused", "deleting" -> "PAUSED"
                "waiting_for_confirmation" -> "WAITING_FOR_SANDBOX"
                "idle" -> "READY"
                else -> dto.sandboxStatus?.uppercase() ?: "READY"
            }
        }
        return when (dto.sandboxStatus?.uppercase()) {
            "STARTING", "MISSING" -> "WAITING_FOR_SANDBOX"
            "RUNNING" -> "READY"
            "PAUSED" -> "PAUSED"
            "ERROR" -> "ERROR"
            else -> dto.status?.uppercase() ?: "READY"
        }
    }

    suspend fun checkHealth(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.checkHealth()
            if (response.isSuccessful) {
                Result.success("OpenHands Cloud API online (HTTP ${response.code()})")
            } else {
                Result.failure(Exception("Cloud status code: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshConversations(): Result<List<OpenHandsConversation>> = withContext(Dispatchers.IO) {
        try {
            val allDtos = linkedMapOf<String, ConversationResponse>()
            val seenCursors = mutableSetOf<String>()
            var cursor: String? = null
            var pages = 0
            do {
                val response = apiService.listConversations(limit = 100, pageId = cursor)
                if (!response.isSuccessful) {
                    return@withContext if (response.code() == 401) {
                        Result.failure(Exception("Invalid or missing OpenHands API key (401 Unauthorized). Please update in Settings."))
                    } else {
                        Result.failure(Exception("Failed to fetch conversations (HTTP ${response.code()})"))
                    }
                }
                val rawBody = response.body()?.string().orEmpty()
                ApiClient.parseConversationList(rawBody).forEach { dto ->
                    allDtos[dto.resolvedId] = dto
                }
                val next = ApiClient.parseNextPageId(rawBody)
                if (next != null && !seenCursors.add(next)) {
                    return@withContext Result.failure(IllegalStateException("OpenHands returned a repeated pagination cursor."))
                }
                cursor = next
                pages++
            } while (cursor != null && pages < 50)

            if (cursor != null) {
                return@withContext Result.failure(IllegalStateException("Conversation history exceeds the 5,000 item safety limit."))
            }

            val entities = allDtos.values.map { dto ->
                ConversationEntity(
                    id = dto.resolvedId,
                    title = dto.title ?: "Task #${dto.resolvedId.take(8)}",
                    status = mapConversationStatus(dto),
                    selectedRepository = dto.selectedRepository,
                    createdAt = parseIsoMillis(dto.createdAt) ?: (System.currentTimeMillis() - 60000),
                    updatedAt = parseIsoMillis(dto.updatedAt) ?: System.currentTimeMillis(),
                    cost = dto.metrics?.accumulatedCost ?: dto.cost ?: 0.0,
                    messageCount = dto.messageCount ?: 1,
                    lastMessage = dto.lastMessage
                )
            }
            if (entities.isNotEmpty()) conversationDao.insertConversations(entities)
            Result.success(entities.map { it.toDomain() })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createConversation(
        prompt: String,
        repository: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanRepo = repository?.trim()?.ifEmpty { null }
        // Client-generated id: the start response is async and often returns
        // app_conversation_id=null, but the server honors our conversation_id.
        val clientConversationId = UUID.randomUUID().toString().replace("-", "")
        val req = CreateConversationRequest(
            conversationId = clientConversationId,
            initialMessage = InitialMessage(
                content = listOf(MessageContent(type = "text", text = prompt))
            ),
            selectedRepository = cleanRepo,
            generateTitleOnSubmit = true
        )

        try {
            val response = apiService.createConversation(req)
            if (response.isSuccessful) {
                // Start-task response ids refer to the async task, not the
                // conversation; our client-generated id is the conversation id.
                val convId = clientConversationId

                val title = if (prompt.length > 50) prompt.take(47) + "..." else prompt
                val entity = ConversationEntity(
                    id = convId,
                    title = title,
                    status = "WORKING",
                    selectedRepository = cleanRepo,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    cost = 0.01,
                    messageCount = 1,
                    lastMessage = prompt
                )
                conversationDao.insertConversation(entity)

                // Insert initial user event
                eventDao.insertEvent(
                    AgentEventEntity(
                        id = UUID.randomUUID().toString(),
                        conversationId = convId,
                        timestamp = System.currentTimeMillis(),
                        source = "user",
                        actionType = "message",
                        content = prompt,
                        detail = null
                    )
                )

                Result.success(convId)
            } else {
                // Server responded with an error: surface it instead of masking
                // it with a fabricated local result.
                if (response.code() == 401) {
                    Result.failure(Exception("OpenHands Cloud API Key required. Please configure in Settings."))
                } else {
                    val errBody = try {
                        response.errorBody()?.string()?.take(300)
                    } catch (e: Exception) {
                        null
                    }
                    Result.failure(
                        Exception(
                            "Failed to start task (HTTP ${response.code()})" +
                                if (errBody.isNullOrBlank()) "" else ": $errBody"
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshEvents(conversationId: String): Result<List<AgentEvent>> = withContext(Dispatchers.IO) {
        try {
            val events = mutableListOf<EventResponse>()
            val seenCursors = mutableSetOf<String>()
            var cursor: String? = null
            var pages = 0
            var requestFailed = false
            do {
                val response = apiService.getEvents(conversationId, pageId = cursor)
                if (!response.isSuccessful) {
                    requestFailed = true
                    break
                }
                val rawBody = response.body()?.string().orEmpty()
                events.addAll(ApiClient.parseEventList(rawBody))
                val next = ApiClient.parseNextPageId(rawBody)
                if (next != null && !seenCursors.add(next)) {
                    requestFailed = true
                    break
                }
                cursor = next
                pages++
            } while (cursor != null && pages < 50)
            if (cursor != null) requestFailed = true

            if (requestFailed) {
                val localEvents = eventDao.getEventsDirect(conversationId).map { it.toDomain() }
                Result.success(localEvents)
            } else {
                val uniqueEvents = events.distinctBy { it.id ?: "${it.timestamp}:${it.kind}:${it.llmText}" }
                val entities = mutableListOf<AgentEventEntity>()
                for (ev in uniqueEvents) {
                    val ts = parseIsoMillis(ev.timestamp) ?: System.currentTimeMillis()
                    val baseId = ev.id ?: UUID.randomUUID().toString()
                    when (ev.kind) {
                        "MessageEvent" -> {
                            val text = ev.llmText?.trim().orEmpty()
                            if (text.isNotBlank()) {
                                entities.add(
                                    AgentEventEntity(
                                        id = baseId,
                                        conversationId = conversationId,
                                        timestamp = ts,
                                        source = ev.source ?: "agent",
                                        actionType = "message",
                                        content = text,
                                        detail = null
                                    )
                                )
                            }
                        }
                        "ActionEvent" -> {
                            val reasoning = ev.reasoningText?.trim().orEmpty()
                            if (reasoning.isNotBlank()) {
                                entities.add(
                                    AgentEventEntity(
                                        id = "$baseId-thought",
                                        conversationId = conversationId,
                                        timestamp = ts,
                                        source = "agent",
                                        actionType = "thought",
                                        content = reasoning,
                                        detail = null
                                    )
                                )
                            }
                            val toolType = when (ev.toolName) {
                                "terminal" -> "bash"
                                "file_editor" -> "edit"
                                else -> ev.toolName ?: "message"
                            }
                            val toolContent = when (toolType) {
                                "bash" -> ev.actionCommand ?: ev.actionSummary ?: "Ran command"
                                "edit" -> ev.actionSummary ?: ev.actionCommand ?: "Edited file"
                                else -> ev.actionSummary ?: ev.actionCommand ?: "Tool call"
                            }
                            entities.add(
                                AgentEventEntity(
                                    id = baseId,
                                    conversationId = conversationId,
                                    timestamp = ts,
                                    source = "agent",
                                    actionType = toolType,
                                    content = toolContent,
                                    detail = ev.actionDetail
                                )
                            )
                        }
                        "ObservationEvent" -> {
                            val text = ev.observationText?.trim().orEmpty()
                            if (text.isNotBlank()) {
                                entities.add(
                                    AgentEventEntity(
                                        id = baseId,
                                        conversationId = conversationId,
                                        timestamp = ts,
                                        source = "environment",
                                        actionType = "observation",
                                        content = text,
                                        detail = null
                                    )
                                )
                            }
                        }
                        // SystemPrompt / ConversationStateUpdate / token noise: not rendered.
                        else -> Unit
                    }
                }
                if (entities.isNotEmpty()) {
                    eventDao.insertEvents(entities)
                }
                Result.success(entities.map { it.toDomain() })
            }
        } catch (e: Exception) {
            val localEvents = eventDao.getEventsDirect(conversationId).map { it.toDomain() }
            Result.success(localEvents)
        }
    }

    suspend fun sendMessage(conversationId: String, text: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext Result.failure(IllegalArgumentException("Message cannot be empty"))
        try {
            val req = SendMessageRequest(listOf(MessageContent(type = "text", text = text)))
            val response = apiService.sendMessage(conversationId, req)
            if (response.isSuccessful) {
                refreshEvents(conversationId)
                Result.success(Unit)
            } else {
                val detail = try { response.errorBody()?.string()?.take(300) } catch (_: Exception) { null }
                Result.failure(Exception("Send failed (HTTP ${response.code()})" + if (detail.isNullOrBlank()) "" else ": $detail"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun seedInitialDataIfEmpty() = withContext(Dispatchers.IO) {
        if (templateDao.count() == 0) {
            val defaultTemplates = listOf(
                SavedTemplateEntity(
                    id = "t1",
                    title = "Fix Bug or Failing Test",
                    category = "Debugging",
                    prompt = "Locate the cause of the failing test or error log in this repository, reproduce the issue, apply a minimal fix, and verify tests pass.",
                    defaultRepo = "All-Hands-AI/OpenHands"
                ),
                SavedTemplateEntity(
                    id = "t2",
                    title = "Add Comprehensive Unit Tests",
                    category = "Testing",
                    prompt = "Write comprehensive unit and integration tests for all newly added endpoints and service functions, achieving >85% test coverage.",
                    defaultRepo = null
                ),
                SavedTemplateEntity(
                    id = "t3",
                    title = "Code Review & Refactoring",
                    category = "Refactoring",
                    prompt = "Audit the codebase for performance bottlenecks, redundant abstractions, and code smells. Refactor into clean, modern patterns without breaking public APIs.",
                    defaultRepo = null
                ),
                SavedTemplateEntity(
                    id = "t4",
                    title = "Security & Dependency Audit",
                    category = "Security",
                    prompt = "Run vulnerability scan on dependencies, check for insecure input handling or secrets leakage, and upgrade vulnerable packages.",
                    defaultRepo = null
                ),
                SavedTemplateEntity(
                    id = "t5",
                    title = "Docker & CI/CD Pipeline Setup",
                    category = "DevOps",
                    prompt = "Create a multi-stage Dockerfile and GitHub Actions workflow to build, lint, and run tests on every push and pull request.",
                    defaultRepo = null
                ),
                SavedTemplateEntity(
                    id = "t6",
                    title = "Generate API Documentation",
                    category = "Documentation",
                    prompt = "Analyze all exposed endpoints, data models, and request/response payloads, and generate clean Markdown API documentation with curl examples.",
                    defaultRepo = null
                )
            )
            templateDao.insertTemplates(defaultTemplates)
        }

    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        conversationDao.clearAll()
        eventDao.clearAll()
    }
}
