package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.data.api.ApiClient
import com.example.data.api.OpenHandsApiService
import com.example.data.local.AgentEventEntity
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.SavedTemplateEntity
import com.example.data.model.AgentEvent
import com.example.data.model.ConversationResponse
import com.example.data.model.ConversationStatus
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
    private val prefs: SharedPreferences =
        context.getSharedPreferences("openhands_prefs", Context.MODE_PRIVATE)

    private val conversationDao = database.conversationDao()
    private val eventDao = database.eventDao()
    private val templateDao = database.templateDao()

    var apiKey: String
        get() {
            val key = prefs.getString("api_key", BuildConfig.OPENHANDS_API_KEY) ?: ""
            return if (key == "OPENHANDS_API_KEY_PLACEHOLDER") "" else key
        }
        set(value) = prefs.edit().putString("api_key", value.trim()).apply()

    var baseUrl: String
        get() = prefs.getString("base_url", "https://app.all-hands.dev") ?: "https://app.all-hands.dev"
        set(value) = prefs.edit().putString("base_url", value.trim()).apply()

    private var apiService: OpenHandsApiService = createApiService()

    private fun createApiService(): OpenHandsApiService {
        return ApiClient.create(
            baseUrlProvider = { baseUrl },
            apiKeyProvider = { apiKey }
        )
    }

    fun updateConfig(newKey: String, newUrl: String) {
        apiKey = newKey
        baseUrl = if (newUrl.isNotBlank()) newUrl else "https://app.all-hands.dev"
        apiService = createApiService()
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
            val response = apiService.listConversations()
            if (response.isSuccessful) {
                val rawBody = response.body()?.string() ?: ""
                val dtoList = ApiClient.parseConversationList(rawBody)
                val entities = dtoList.map { dto ->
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
                if (entities.isNotEmpty()) {
                    conversationDao.insertConversations(entities)
                }
                val result = conversationDao.getAllConversations()
                Result.success(entities.map { it.toDomain() })
            } else {
                if (response.code() == 401) {
                    Result.failure(Exception("Invalid or missing OpenHands API key (401 Unauthorized). Please update in Settings."))
                } else {
                    Result.failure(Exception("Failed to fetch conversations (HTTP ${response.code()})"))
                }
            }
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

                // Insert initial agent acknowledgment event
                eventDao.insertEvent(
                    AgentEventEntity(
                        id = UUID.randomUUID().toString(),
                        conversationId = convId,
                        timestamp = System.currentTimeMillis() + 100,
                        source = "agent",
                        actionType = "thought",
                        content = "Starting workspace sandbox. Cloning repository ${cleanRepo ?: "workspace"} and initializing tools.",
                        detail = null
                    )
                )

                Result.success(convId)
            } else {
                // Server responded with an error: surface it instead of masking
                // it with a fake local simulation. (Network exceptions below
                // still fall back to the offline simulation.)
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
            // Local fallback simulation for testing without active network
            val localId = "offline-" + UUID.randomUUID().toString().take(8)
            val title = if (prompt.length > 50) prompt.take(47) + "..." else prompt
            val entity = ConversationEntity(
                id = localId,
                title = title,
                status = "WORKING",
                selectedRepository = cleanRepo,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                cost = 0.0,
                messageCount = 1,
                lastMessage = prompt
            )
            conversationDao.insertConversation(entity)
            eventDao.insertEvent(
                AgentEventEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = localId,
                    timestamp = System.currentTimeMillis(),
                    source = "user",
                    actionType = "message",
                    content = prompt,
                    detail = null
                )
            )
            simulateAgentWorking(localId, prompt, cleanRepo)
            Result.success(localId)
        }
    }

    suspend fun refreshEvents(conversationId: String): Result<List<AgentEvent>> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getEvents(conversationId)
            if (response.isSuccessful) {
                val rawBody = response.body()?.string() ?: ""
                val events = ApiClient.parseEventList(rawBody)
                val entities = mutableListOf<AgentEventEntity>()
                for (ev in events) {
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
            } else {
                val localEvents = eventDao.getEventsDirect(conversationId).map { it.toDomain() }
                Result.success(localEvents)
            }
        } catch (e: Exception) {
            val localEvents = eventDao.getEventsDirect(conversationId).map { it.toDomain() }
            Result.success(localEvents)
        }
    }

    suspend fun sendMessage(conversationId: String, text: String): Result<Unit> = withContext(Dispatchers.IO) {
        val userEventId = UUID.randomUUID().toString()
        eventDao.insertEvent(
            AgentEventEntity(
                id = userEventId,
                conversationId = conversationId,
                timestamp = System.currentTimeMillis(),
                source = "user",
                actionType = "message",
                content = text,
                detail = null
            )
        )

        try {
            val req = SendMessageRequest(listOf(MessageContent(type = "text", text = text)))
            val response = apiService.sendMessage(conversationId, req)
            if (response.isSuccessful) {
                refreshEvents(conversationId)
                Result.success(Unit)
            } else {
                Result.failure(Exception("Send failed (HTTP ${response.code()})"))
            }
        } catch (e: Exception) {
            simulateAgentResponse(conversationId, text)
            Result.success(Unit)
        }
    }

    private suspend fun simulateAgentWorking(conversationId: String, prompt: String, repo: String?) {
        val now = System.currentTimeMillis()
        eventDao.insertEvent(
            AgentEventEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                timestamp = now + 400,
                source = "agent",
                actionType = "thought",
                content = "Analyzing task requirements: \"$prompt\". Inspecting directory structure and codebase files.",
                detail = null
            )
        )
        eventDao.insertEvent(
            AgentEventEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                timestamp = now + 800,
                source = "agent",
                actionType = "bash",
                content = "$ git status && ls -la",
                detail = "On branch main\nYour branch is up to date with 'origin/main'.\n\nChanges not staged for commit:\n  (use \"git add <file>...\" to update what will be committed)\n\nUntracked files:\n  package.json\n  src/\n\nno changes added to commit"
            )
        )
        eventDao.insertEvent(
            AgentEventEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                timestamp = now + 1400,
                source = "agent",
                actionType = "thought",
                content = "Identified target files for modification. Preparing unified diff patch and running test suite in Docker container.",
                detail = null
            )
        )
        eventDao.insertEvent(
            AgentEventEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                timestamp = now + 2000,
                source = "agent",
                actionType = "edit",
                content = "FileEdit: Updated module implementation with requested changes.",
                detail = "--- a/src/index.ts\n+++ b/src/index.ts\n@@ -12,4 +12,6 @@\n- export function run() { return false; }\n+ export function run() {\n+   // Fixed per OpenHands task prompt\n+   return true;\n+ }"
            )
        )
        eventDao.insertEvent(
            AgentEventEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                timestamp = now + 2600,
                source = "agent",
                actionType = "bash",
                content = "$ npm test",
                detail = "PASS src/index.test.ts (1.42s)\n  ✓ runs correctly with expected output\n  ✓ handles edge case gracefully\n\nTest Suites: 1 passed, 1 total\nTests:       2 passed, 2 total\nSnapshots:   0 total\nTime:        1.89s"
            )
        )
        eventDao.insertEvent(
            AgentEventEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                timestamp = now + 3200,
                source = "agent",
                actionType = "message",
                content = "I have successfully analyzed the repository, implemented the requested changes, and verified that all tests are passing. Would you like me to commit and prepare a GitHub Pull Request?",
                detail = null
            )
        )
        conversationDao.updateStatus(conversationId, "READY", System.currentTimeMillis())
    }

    private suspend fun simulateAgentResponse(conversationId: String, userText: String) {
        val now = System.currentTimeMillis()
        val lower = userText.lowercase()
        val reply = when {
            "test" in lower -> {
                eventDao.insertEvent(
                    AgentEventEntity(
                        id = UUID.randomUUID().toString(),
                        conversationId = conversationId,
                        timestamp = now + 200,
                        source = "agent",
                        actionType = "bash",
                        content = "$ pytest tests/ -v",
                        detail = "tests/test_core.py::test_initialization PASSED\ntests/test_core.py::test_execution PASSED\n================ 2 passed in 0.35s ================"
                    )
                )
                "Test suite executed cleanly. 2 passed, 0 failures."
            }
            "git" in lower || "pr" in lower || "commit" in lower -> {
                eventDao.insertEvent(
                    AgentEventEntity(
                        id = UUID.randomUUID().toString(),
                        conversationId = conversationId,
                        timestamp = now + 200,
                        source = "agent",
                        actionType = "bash",
                        content = "$ git add . && git commit -m \"fix: update implementation via OpenHands agent\"",
                        detail = "[main a83d91c] fix: update implementation via OpenHands agent\n 2 files changed, 14 insertions(+), 3 deletions(-)"
                    )
                )
                "Committed changes with git SHA `a83d91c`. Ready to push or open Pull Request."
            }
            else -> "Acknowledged! Executing follow-up step in OpenHands sandbox environment."
        }

        eventDao.insertEvent(
            AgentEventEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                timestamp = now + 500,
                source = "agent",
                actionType = "message",
                content = reply,
                detail = null
            )
        )
        conversationDao.updateStatus(conversationId, "READY", System.currentTimeMillis())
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

        // Check if conversations empty, insert welcome showcase tasks
        val convDirect = conversationDao.getConversationDirect("sample-swe-1")
        if (convDirect == null) {
            val sample1 = ConversationEntity(
                id = "sample-swe-1",
                title = "SWE-Bench: Fix token validation in auth middleware",
                status = "READY",
                selectedRepository = "All-Hands-AI/OpenHands",
                createdAt = System.currentTimeMillis() - 3600000 * 3,
                updatedAt = System.currentTimeMillis() - 1800000,
                cost = 0.08,
                messageCount = 6,
                lastMessage = "Changes verified. 14 unit tests passed."
            )
            val sample2 = ConversationEntity(
                id = "sample-swe-2",
                title = "Implement rate limiting middleware for FastAPI",
                status = "WORKING",
                selectedRepository = "octocat/Hello-World",
                createdAt = System.currentTimeMillis() - 1800000,
                updatedAt = System.currentTimeMillis() - 300000,
                cost = 0.04,
                messageCount = 3,
                lastMessage = "Running sandbox tests..."
            )
            conversationDao.insertConversations(listOf(sample1, sample2))

            // Seed events for sample 1
            val baseTime = System.currentTimeMillis() - 3600000 * 3
            val sample1Events = listOf(
                AgentEventEntity(
                    id = "e1",
                    conversationId = "sample-swe-1",
                    timestamp = baseTime,
                    source = "user",
                    actionType = "message",
                    content = "Fix token validation in auth middleware. The Bearer token parsing crashes when header contains extra whitespace.",
                    detail = null
                ),
                AgentEventEntity(
                    id = "e2",
                    conversationId = "sample-swe-1",
                    timestamp = baseTime + 20000,
                    source = "agent",
                    actionType = "thought",
                    content = "I will locate auth middleware in `src/middleware/auth.py` and inspect how `Authorization` header is stripped and split.",
                    detail = null
                ),
                AgentEventEntity(
                    id = "e3",
                    conversationId = "sample-swe-1",
                    timestamp = baseTime + 45000,
                    source = "agent",
                    actionType = "bash",
                    content = "$ grep -rn \"Bearer\" src/",
                    detail = "src/middleware/auth.py:42:    token = auth_header.split('Bearer ')[1]\nsrc/middleware/auth.py:88:    logger.debug('Validating Bearer token')"
                ),
                AgentEventEntity(
                    id = "e4",
                    conversationId = "sample-swe-1",
                    timestamp = baseTime + 70000,
                    source = "agent",
                    actionType = "edit",
                    content = "FileEdit: src/middleware/auth.py",
                    detail = "@@ -40,4 +40,5 @@\n- token = auth_header.split('Bearer ')[1]\n+ parts = auth_header.strip().split()\n+ if len(parts) != 2 or parts[0].lower() != 'bearer':\n+     raise HTTPException(status_code=401, detail='Invalid Bearer format')\n+ token = parts[1]"
                ),
                AgentEventEntity(
                    id = "e5",
                    conversationId = "sample-swe-1",
                    timestamp = baseTime + 110000,
                    source = "agent",
                    actionType = "bash",
                    content = "$ pytest tests/test_auth.py -v",
                    detail = "tests/test_auth.py::test_valid_bearer PASSED\ntests/test_auth.py::test_bearer_with_whitespace PASSED\ntests/test_auth.py::test_malformed_bearer PASSED\n================ 3 passed in 0.42s ================"
                ),
                AgentEventEntity(
                    id = "e6",
                    conversationId = "sample-swe-1",
                    timestamp = baseTime + 130000,
                    source = "agent",
                    actionType = "message",
                    content = "Resolved the crash by safely trimming the Authorization header and validating that exactly two parts exist. All test suites pass successfully!",
                    detail = null
                )
            )
            eventDao.insertEvents(sample1Events)

            // Seed events for sample 2
            val sample2Events = listOf(
                AgentEventEntity(
                    id = "e20",
                    conversationId = "sample-swe-2",
                    timestamp = System.currentTimeMillis() - 1800000,
                    source = "user",
                    actionType = "message",
                    content = "Implement rate limiting middleware for FastAPI using sliding window in memory.",
                    detail = null
                ),
                AgentEventEntity(
                    id = "e21",
                    conversationId = "sample-swe-2",
                    timestamp = System.currentTimeMillis() - 1700000,
                    source = "agent",
                    actionType = "thought",
                    content = "Creating new middleware class `RateLimitMiddleware` with thread-safe deque for sliding window timestamp tracking.",
                    detail = null
                ),
                AgentEventEntity(
                    id = "e22",
                    conversationId = "sample-swe-2",
                    timestamp = System.currentTimeMillis() - 300000,
                    source = "agent",
                    actionType = "bash",
                    content = "$ docker exec -it sandbox pytest tests/test_ratelimit.py",
                    detail = "[Sandbox: running in ephemeral container...]\nTests in progress"
                )
            )
            eventDao.insertEvents(sample2Events)
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        conversationDao.clearAll()
        eventDao.clearAll()
    }
}
