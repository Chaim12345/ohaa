package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.model.SecretDto
import com.example.ui.screens.ResourcesScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.screens.isValidSecretName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Pins the secrets surface against the cloud API's contract: names are the
 * identifier (the list payload has no id) and only non-system-managed entries
 * can be deleted. The add dialog rejects invalid names before the round-trip.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp", sdk = [36])
class SecretsScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val created = mutableListOf<Triple<String, String, String?>>()
    private val deleted = mutableListOf<String>()

    private fun render(secrets: List<SecretDto>) {
        composeTestRule.setContent {
            MyApplicationTheme {
                ResourcesScreen(
                    secrets = secrets,
                    skills = emptyList(),
                    sandboxes = emptyList(),
                    gitLogin = null,
                    onLoadSecrets = {},
                    onLoadSkills = {},
                    onLoadSandboxes = {},
                    onLoadGitAccount = {},
                    onLoadGitOrganizations = {},
                    onLoadGitInstallations = {},
                    onLoadSettings = {},
                    onLoadWebClientConfig = {},
                    onSaveSettings = {},
                    onStoreGitToken = { _, _ -> },
                    onUnlinkGitProvider = {},
                    onCreateSecret = { n, v, d -> created += Triple(n, v, d) },
                    onDeleteSecret = { deleted += it },
                    onDeleteSandbox = {},
                )
            }
        }
    }

    @Test
    fun `delete is offered by name and hidden for system-managed secrets`() {
        render(
            listOf(
                SecretDto(name = "QA_TEMP", description = "temp", scope = "personal"),
                SecretDto(name = "OPENHANDS_API_KEY", scope = "personal", systemManaged = true),
            )
        )

        assertEquals(1, composeTestRule.onAllNodesWithContentDescription("Delete", substring = true).fetchSemanticsNodes().size)
        composeTestRule.onNodeWithContentDescription("Delete", substring = true).performClick()
        composeTestRule.onNodeWithText("Delete").performClick()
        assertEquals(listOf("QA_TEMP"), deleted)
    }

    @Test
    fun `secret names follow the cloud API pattern`() {
        assertTrue(isValidSecretName("QA_TEMP"))
        assertTrue(isValidSecretName("_probe"))
        assertFalse(isValidSecretName("QA TEMP"))
        assertFalse(isValidSecretName("1ABC"))
        assertFalse(isValidSecretName(""))
    }
}
