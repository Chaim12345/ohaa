package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.model.AgentEvent
import com.example.data.model.ConversationStatus
import com.example.data.model.OpenHandsConversation
import com.example.data.model.PromptTemplate
import com.example.ui.screens.ConversationDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NewTaskScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class ClaudeUiScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val templates =
      listOf(
          PromptTemplate(
              id = "t1",
              title = "Fix Bug or Failing Test",
              category = "Debugging",
              prompt =
                  "Locate the cause of the failing test or error log in this repository, reproduce the issue, apply a minimal fix, and verify tests pass.",
              defaultRepo = "All-Hands-AI/OpenHands",
          ),
          PromptTemplate(
              id = "t2",
              title = "Add Comprehensive Unit Tests",
              category = "Testing",
              prompt =
                  "Write comprehensive unit and integration tests for all newly added endpoints and service functions, achieving >85% test coverage.",
          ),
          PromptTemplate(
              id = "t3",
              title = "Security & Dependency Audit",
              category = "Security",
              prompt =
                  "Run vulnerability scan on dependencies, check for insecure input handling or secrets leakage, and upgrade vulnerable packages.",
          ),
          PromptTemplate(
              id = "t4",
              title = "Generate API Documentation",
              category = "Documentation",
              prompt =
                  "Analyze all exposed endpoints, data models, and request/response payloads, and generate clean Markdown API documentation with curl examples.",
          ),
      )

  private val conversations =
      listOf(
          OpenHandsConversation(
              id = "sample-swe-1",
              title = "SWE-Bench: Fix token validation in auth middleware",
              status = ConversationStatus.READY,
              repository = "All-Hands-AI/OpenHands",
              createdAt = 1_700_000_000_000L,
              updatedAt = 1_700_000_100_000L,
              cost = 0.08,
              messageCount = 6,
              lastMessage = "Changes verified. 14 unit tests passed.",
          ),
          OpenHandsConversation(
              id = "sample-swe-2",
              title = "Implement rate limiting middleware for FastAPI",
              status = ConversationStatus.WORKING,
              repository = "octocat/Hello-World",
              createdAt = 1_700_000_000_000L,
              updatedAt = 1_700_000_100_000L,
              cost = 0.04,
              messageCount = 3,
              lastMessage = "Running sandbox tests...",
          ),
          OpenHandsConversation(
              id = "sample-swe-3",
              title = "Add Redis cache to the session store",
              status = ConversationStatus.FINISHED,
              repository = "pallets/flask",
              createdAt = 1_700_000_000_000L,
              updatedAt = 1_700_000_100_000L,
              cost = 0.11,
              messageCount = 9,
              lastMessage = "Cache invalidation handles TTL expiry correctly.",
          ),
          OpenHandsConversation(
              id = "sample-swe-4",
              title = "Flaky timeout in websocket reconnect loop",
              status = ConversationStatus.PAUSED,
              repository = "All-Hands-AI/OpenHands",
              createdAt = 1_700_000_000_000L,
              updatedAt = 1_700_000_100_000L,
              cost = 0.02,
              messageCount = 2,
              lastMessage = null,
          ),
      )

  private val events =
      listOf(
          AgentEvent(
              id = "e1",
              conversationId = "sample-swe-1",
              timestamp = 1_700_000_000_000L,
              source = "user",
              actionType = "message",
              content =
                  "Fix the token validation bug in the auth middleware. Tokens with a trailing space are rejected even when valid.",
          ),
          AgentEvent(
              id = "e2",
              conversationId = "sample-swe-1",
              timestamp = 1_700_000_010_000L,
              source = "agent",
              actionType = "thought",
              content =
                  "The middleware splits the Authorization header but never trims the token, so surrounding whitespace fails the HMAC comparison. I will trim before verifying and add a regression test.",
          ),
          AgentEvent(
              id = "e3",
              conversationId = "sample-swe-1",
              timestamp = 1_700_000_020_000L,
              source = "agent",
              actionType = "bash",
              content = "pytest tests/test_auth.py -q",
              detail =
                  "FAILED tests/test_auth.py::test_valid_token_with_space\n1 failed, 13 passed in 0.42s",
          ),
          AgentEvent(
              id = "e4",
              conversationId = "sample-swe-1",
              timestamp = 1_700_000_030_000L,
              source = "agent",
              actionType = "edit",
              content = "Updated openhands/auth/middleware.py",
              detail =
                  "-    token = header.split(\"Bearer \")[1]\n+    token = header.split(\"Bearer \")[1].strip()",
          ),
          AgentEvent(
              id = "e5",
              conversationId = "sample-swe-1",
              timestamp = 1_700_000_040_000L,
              source = "agent",
              actionType = "message",
              content =
                  "Fixed. The token is now trimmed before HMAC verification, and a regression test covers tokens surrounded by whitespace. All 14 tests pass.",
          ),
      )

  @Test
  fun dashboard_light() {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = false) {
        DashboardScreen(
            conversations = conversations,
            templates = templates,
            connectionStatus = "Connected to OpenHands Cloud",
            connectionHealthy = true,
            onStartNewTask = {},
            onSelectConversation = {},
            onSelectTemplate = {},
            onRefresh = {},
            onOpenSettings = {},
        )
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/claude_dashboard.png")
  }

  @Test
  fun dashboard_dark() {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = true) {
        DashboardScreen(
            conversations = conversations,
            templates = templates,
            connectionStatus = "Connected to OpenHands Cloud",
            connectionHealthy = true,
            onStartNewTask = {},
            onSelectConversation = {},
            onSelectTemplate = {},
            onRefresh = {},
            onOpenSettings = {},
        )
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/claude_dashboard_dark.png")
  }

  @Test
  fun tasks_light() {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = false) {
        TasksScreen(
            conversations = conversations,
            searchQuery = "",
            statusFilter = null,
            onSearchChanged = {},
            onStatusFilterChanged = {},
            onSelectConversation = {},
            onStartNewTask = {},
            onRefresh = {},
        )
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/claude_tasks.png")
  }

  @Test
  fun new_task_light() {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = false) {
        NewTaskScreen(
            promptText = "Fix the flaky test in the authentication suite and explain the root cause.",
            repoText = "All-Hands-AI/OpenHands",
            templates = templates,
            isLoading = false,
            onPromptChanged = {},
            onRepoChanged = {},
            onSelectTemplate = {},
            onLaunchTask = {},
        )
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/claude_new_task.png")
  }

  @Test
  fun conversation_light() {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = false) {
        ConversationDetailScreen(
            conversation = conversations[0],
            events = events,
            isSendingMessage = false,
            onBack = {},
            onRefresh = {},
            onSendMessage = {},
        )
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/claude_conversation.png")
  }

  @Test
  fun conversation_dark() {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = true) {
        ConversationDetailScreen(
            conversation = conversations[0],
            events = events,
            isSendingMessage = false,
            onBack = {},
            onRefresh = {},
            onSendMessage = {},
        )
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/claude_conversation_dark.png")
  }

  @Test
  fun settings_light() {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = false) {
        SettingsScreen(
            apiKey = "oh_sk_live_test_placeholder",
            baseUrl = "https://app.all-hands.dev",
            isLoading = false,
            connectionStatus = "Connected to OpenHands Cloud (v1.4.2)",
            connectionHealthy = true,
            onApiKeyChanged = {},
            onBaseUrlChanged = {},
            onSaveConfig = {},
            onTestConnection = {},
            onClearCache = {},
        )
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/claude_settings.png")
  }
}
