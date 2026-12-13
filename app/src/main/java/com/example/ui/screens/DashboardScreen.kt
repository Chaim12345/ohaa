package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ConversationStatus
import com.example.data.model.OpenHandsConversation
import com.example.data.model.PromptTemplate
import com.example.ui.components.ClaudeSectionLabel
import com.example.ui.components.ClaudeStarburst
import com.example.ui.components.HorizontalHairline
import com.example.ui.formatRelativeTime
import com.example.ui.theme.LocalClaudeFonts
import com.example.ui.theme.StatusColors
import java.util.Calendar
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * The Claude-style start screen: a small connection status line, the starburst
 * mark with a serif time-of-day greeting, a centered "What should we work on?"
 * composer that carries the prompt straight into task setup, suggested
 * blueprint chips, and recents grouped by day.
 */
@Composable
fun DashboardScreen(
    conversations: List<OpenHandsConversation>,
    templates: List<PromptTemplate>,
    connectionStatus: String?,
    connectionHealthy: Boolean?,
    totalConversationCount: Int? = null,
    isLoading: Boolean = false,
    isRefreshing: Boolean = false,
    onStartNewTask: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onSelectTemplate: (PromptTemplate) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onSubmitPrompt: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var prompt by remember { mutableStateOf("") }
    val fonts = LocalClaudeFonts.current
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning."
            in 12..17 -> "Good afternoon."
            else -> "Good evening."
        }
    }
    val sorted = remember(conversations) { conversations.sortedByDescending { it.updatedAt } }
    val groups = remember(sorted) { groupByDay(sorted) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
    ) {
        // Connection status + actions
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when (connectionHealthy) {
                                    true -> StatusColors.ready
                                    false -> StatusColors.error
                                    null -> StatusColors.working
                                }
                            )
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = connectionStatus ?: "Cloud connection ready",
                        fontSize = 11.sp,
                        fontFamily = fonts.mono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_dashboard_button"),
                    ) {
                        if (isLoading || isRefreshing) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .size(18.dp)
                                    .testTag("dashboard_refresh_spinner"),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh data",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_dashboard_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Starburst mark + serif greeting — the Claude app's opening beat.
        item {
            Spacer(Modifier.height(22.dp))
            ClaudeStarburst(modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (totalConversationCount != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$totalConversationCount conversations on the server",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("dashboard_total_count"),
                )
            }
            Spacer(Modifier.height(18.dp))
        }

        // Centered "What should we work on?" composer card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_prompt_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(6.dp),
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = {
                            Text(
                                text = "What should we work on?",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_prompt_input"),
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                val text = prompt.trim()
                                prompt = ""
                                if (text.isEmpty() || onSubmitPrompt == null) {
                                    onStartNewTask()
                                } else {
                                    onSubmitPrompt(text)
                                }
                            }
                            .testTag("home_prompt_submit"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (prompt.isNotBlank()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = if (prompt.isNotBlank()) "Send prompt" else "New session",
                            tint = if (prompt.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Suggested blueprint chips (hidden when empty)
        if (templates.isNotEmpty()) {
            item {
                Spacer(Modifier.height(18.dp))
                ClaudeSectionLabel("Suggested")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates) { template ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = CircleShape,
                            modifier = Modifier
                                .clickable { onSelectTemplate(template) }
                                .testTag("template_card_${template.id}"),
                        ) {
                            Text(
                                text = template.title,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (conversations.isEmpty()) {
            item {
                Spacer(Modifier.height(18.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_empty_state"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ClaudeStarburst(
                            modifier = Modifier.size(30.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (connectionHealthy == false) "Not connected to the cloud"
                            else "No conversations yet",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (connectionHealthy == false) {
                                "Add your API key under Cloud settings, then refresh."
                            } else {
                                "Describe a task above to launch your first agent run."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            item {
                Spacer(Modifier.height(18.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ClaudeSectionLabel("Recents")
                    Text(
                        text = "${conversations.size} total",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            groups.forEach { (label, group) ->
                item(key = "header_$label") {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                itemsIndexed(group, key = { _, conv -> conv.id }) { index, conv ->
                    Column {
                        ConversationRow(
                            conversation = conv,
                            onClick = { onSelectConversation(conv.id) },
                        )
                        if (index < group.lastIndex) {
                            HorizontalHairline()
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** One flat recents row: title, repo · branch, relative time, status dot. */
@Composable
private fun ConversationRow(
    conversation: OpenHandsConversation,
    onClick: () -> Unit,
) {
    val fonts = LocalClaudeFonts.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("conversation_card_${conversation.id}")
            .padding(vertical = 11.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = conversation.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            val repoLine = listOfNotNull(
                conversation.repository?.takeIf { it.isNotBlank() },
                conversation.branch?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (repoLine.isNotBlank()) {
                Text(
                    text = repoLine,
                    fontSize = 11.sp,
                    fontFamily = fonts.mono,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
            }
            Text(
                text = "Updated ${formatRelativeTime(conversation.updatedAt)}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(statusDotColor(conversation.status))
                .semantics {
                    contentDescription = "Status ${conversation.status.name.lowercase()}"
                },
        )
    }
}

@Composable
private fun statusDotColor(status: ConversationStatus): Color = when (status) {
    ConversationStatus.RUNNING -> StatusColors.working
    ConversationStatus.READY -> StatusColors.ready
    ConversationStatus.ERROR -> StatusColors.error
    else -> StatusColors.paused
}

/** Groups sessions into the day buckets the Claude app uses for its recents. */
private fun groupByDay(
    conversations: List<OpenHandsConversation>,
): List<Pair<String, List<OpenHandsConversation>>> {
    if (conversations.isEmpty()) return emptyList()
    val dayMs = 24L * 60 * 60 * 1000
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfYesterday = startOfToday - dayMs
    val startOfWeek = startOfToday - 6 * dayMs
    val buckets = linkedMapOf(
        "Today" to mutableListOf<OpenHandsConversation>(),
        "Yesterday" to mutableListOf<OpenHandsConversation>(),
        "Previous 7 days" to mutableListOf<OpenHandsConversation>(),
        "Older" to mutableListOf<OpenHandsConversation>(),
    )
    conversations.forEach { conversation ->
        when {
            conversation.updatedAt >= startOfToday -> buckets.getValue("Today").add(conversation)
            conversation.updatedAt >= startOfYesterday -> buckets.getValue("Yesterday").add(conversation)
            conversation.updatedAt >= startOfWeek -> buckets.getValue("Previous 7 days").add(conversation)
            else -> buckets.getValue("Older").add(conversation)
        }
    }
    return buckets.filterTo(linkedMapOf()) { it.value.isNotEmpty() }.map { it.key to it.value }
}
