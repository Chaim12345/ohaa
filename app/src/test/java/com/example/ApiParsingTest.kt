package com.example

import com.example.data.api.ApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiParsingTest {

  @Test
  fun `parseConversationList reads search page items`() {
    val body =
        """
        {"items":[{
          "id":"ae8aa41963194778b1bc083f7d601dc1",
          "created_by_user_id":"user-1",
          "sandbox_id":"sandbox1",
          "selected_repository":"octocat/Hello-World",
          "selected_branch":"main",
          "title":"Ping-Pong Test Request",
          "llm_model":"openhands/deepseek-v4.1-flash",
          "agent_kind":"openhands",
          "metrics":{"model_name":"default","accumulated_cost":0.25},
          "created_at":"2026-12-12T12:06:15.892328Z",
          "updated_at":"2026-12-12T13:22:18.896662Z",
          "sandbox_status":"PAUSED",
          "execution_status":"running",
          "acp_server":null,
          "repositories":[],
          "launched_agent_profile":null
        }],"next_page_id":null}
        """
            .trimIndent()

    val list = ApiClient.parseConversationList(body)

    assertEquals(1, list.size)
    assertEquals("ae8aa41963194778b1bc083f7d601dc1", list[0].resolvedId)
    assertEquals("Ping-Pong Test Request", list[0].title)
    assertEquals("running", list[0].executionStatus)
    assertEquals("PAUSED", list[0].sandboxStatus)
    assertEquals(0.25, list[0].metrics?.accumulatedCost ?: -1.0, 0.0001)
  }

  @Test
  fun `parseConversationList skips null batch placeholders`() {
    val body =
        """[null,{"id":"abc","title":"T","created_by_user_id":"u","sandbox_id":"s","acp_server":null,"repositories":[],"launched_agent_profile":null}]"""

    val list = ApiClient.parseConversationList(body)

    assertEquals(1, list.size)
    assertEquals("abc", list[0].resolvedId)
  }

  @Test
  fun `resolvedId prefers app_conversation_id over task id`() {
    val withConv =
        ApiClient.parseConversation(
            """{"id":"task-1","app_conversation_id":"conv-1","status":"WORKING"}"""
        )
    assertEquals("conv-1", withConv?.resolvedId)

    val withoutConv =
        ApiClient.parseConversation("""{"id":"task-1","app_conversation_id":null}""")
    assertEquals("task-1", withoutConv?.resolvedId)
  }

  @Test
  fun `parseEventList extracts text from message action and observation events`() {
    val body =
        """
        {"items":[
          {"id":"e-state","timestamp":"2026-12-12T12:06:13.758410","source":"environment","key":"full_state","value":{"id":"x"},"kind":"ConversationStateUpdateEvent"},
          {"id":"e-sys","timestamp":"2026-12-12T12:06:15.525210","source":"agent","system_prompt":{"type":"text","text":"<SOUL>You are OpenHands</SOUL>"},"kind":"SystemPromptEvent"},
          {"id":"e-user","timestamp":"2026-12-12T12:06:15.617862","source":"user","llm_message":{"role":"user","content":[{"cache_prompt":false,"type":"text","text":"Reply with pong"}],"tool_calls":null},"kind":"MessageEvent"},
          {"id":"e-agent","timestamp":"2026-12-12T12:06:20.000000","source":"agent","llm_message":{"role":"assistant","content":[{"type":"text","text":"pong"}]},"kind":"MessageEvent"},
          {"id":"e-action","timestamp":"2026-12-12T12:06:21.000000","source":"agent","thought":[{"cache_prompt":false,"type":"text","text":""}],"reasoning_content":"Let me look at the workspace first.","action":{"command":"pwd && ls -la","kind":"TerminalAction"},"tool_name":"terminal","summary":"List working directory","kind":"ActionEvent"},
          {"id":"e-obs","timestamp":"2026-12-12T12:06:22.000000","source":"environment","tool_name":"terminal","observation":{"content":[{"cache_prompt":false,"type":"text","text":"/workspace/project\ntotal 60"}]},"kind":"ObservationEvent"}
        ],"next_page_id":null}
        """
            .trimIndent()

    val events = ApiClient.parseEventList(body)

    assertEquals(6, events.size)
    val byKind = events.groupBy { it.kind }
    assertEquals("Reply with pong", byKind["MessageEvent"]?.firstOrNull()?.llmText)
    assertEquals("pong", byKind["MessageEvent"]?.getOrNull(1)?.llmText)
    val action = byKind["ActionEvent"]?.first()
    assertEquals("terminal", action?.toolName)
    assertEquals("pwd && ls -la", action?.actionCommand)
    assertEquals("List working directory", action?.actionSummary)
    assertEquals("Let me look at the workspace first.", action?.reasoningText)
    assertTrue(
        byKind["ObservationEvent"]?.first()?.observationText?.startsWith("/workspace/project")
            ?: false
    )
  }

  @Test
  fun `parsers tolerate empty payloads`() {
    assertTrue(ApiClient.parseEventList("{}").isEmpty())
    assertTrue(ApiClient.parseEventList("""{"items":[]}""").isEmpty())
    assertTrue(ApiClient.parseConversationList("[]").isEmpty())
    assertTrue(ApiClient.parseConversationList("""{"items":[]}""").isEmpty())
  }
  @Test
  fun `ApiClient rejects plain HTTP endpoints`() {
    try {
      ApiClient.create({ "http://example.com" }, { "test-key" })
      throw AssertionError("HTTP endpoint should be rejected")
    } catch (expected: IllegalArgumentException) {
      assertTrue(expected.message?.contains("HTTPS") == true)
    }
  }

  @Test
  fun `ApiClient accepts HTTPS endpoints`() {
    val service = ApiClient.create({ "https://example.com" }, { "test-key" })
    assertTrue(service.toString().isNotBlank())
  }

  @Test
  fun `parseNextPageId reads non-empty cursor and ignores null cursors`() {
    assertEquals("cursor-2", ApiClient.parseNextPageId("""{"items":[],"next_page_id":"cursor-2"}"""))
    assertEquals(null, ApiClient.parseNextPageId("""{"items":[],"next_page_id":null}"""))
    assertEquals(null, ApiClient.parseNextPageId("""{"items":[]}"""))
    assertEquals(null, ApiClient.parseNextPageId(""))
  }

}
