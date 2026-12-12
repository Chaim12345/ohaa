package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AgentEvent
import com.example.data.model.ConversationStatus
import com.example.data.model.GitChange
import com.example.data.model.OpenHandsConversation
import com.example.ui.components.ClaudeDialog
import com.example.ui.components.EventItemView
import com.example.ui.components.EdgeFadeRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.WorkingIndicator
import com.example.ui.components.parseExitCode
import com.example.ui.theme.StatusColors

/** Tool durations above this are treated as missing data, not real runs. */
private const val MAX_TOOL_DURATION_MS = 15L * 60 * 1000

/** Duration and exit code derived for one tool action event. */
private data class ToolMeta(val durationMillis: Long?, val exitCode: Int?)

@Composable
fun ConversationDetailScreen(
    conversation: OpenHandsConversation?,
    events: List<AgentEvent>,
    isSendingMessage: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendMessage: (String) -> Unit,
    onDelete: () -> Unit,
    onResume: () -> Unit = {},
    isResuming: Boolean = false,
    runtimeUnavailableReason: String? = null,
    onOpenModel: () -> Unit = {},
    onOpenContext: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onOpenFiles: () -> Unit = {},
    onOpenGit: () -> Unit = {},
    onStop: () -> Unit = {},
    onRun: () -> Unit = {},
    onPause: () -> Unit = {},
    onRename: (String) -> Unit = {},
    onOpenAdvanced: () -> Unit = {},
    onOpenGoal: () -> Unit = {},
    onOpenTools: () -> Unit = {},
    onOpenVSCode: () -> Unit = {},
    onOpenSkills: () -> Unit = {},
    onOpenSubConversations: () -> Unit = {},
    onOpenFinalResponse: () -> Unit = {},
    onClearEvents: () -> Unit = {},
    onCheckInit: () -> Unit = {},
    onUnknownCommand: (String) -> Unit = {},
    onConfirm: (Boolean) -> Unit = {},
    onFork: () -> Unit = {},
    gitChanges: List<GitChange> = emptyList(),
    isLoadingChanges: Boolean = false,
    onRefreshChanges: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var followUpText by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showChanges by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val listState = rememberLazyListState()
    var didInitialScroll by remember(conversation?.id) { mutableStateOf(false) }
    var knownEventCount by remember(conversation?.id) { mutableStateOf(0) }

    val quickSuggestions = listOf(
        "Run pytest test suite",
        "Show current git status & diff",
        "Commit changes and prepare PR",
        "Explain the bug cause and fix"
    )

    // Slash commands map to real actions; unknown commands are rejected.
    val slashCommands = remember {
        mapOf(
            "/compact" to "Compact the conversation context",
            "/model" to "Switch model",
            "/context" to "Show token & cost usage",
            "/terminal" to "Open the sandbox terminal",
            "/files" to "Browse sandbox files",
            "/diff" to "Show git changes",
            "/stop" to "Stop the agent",
            "/run" to "Run the agent",
            "/pause" to "Pause the agent",
            "/resume" to "Resume the sandbox",
            "/advanced" to "Advanced runtime controls",
            "/goal" to "Start / resume / stop a goal",
            "/tools" to "Browse sandbox tools",
            "/vscode" to "Open VS Code in the sandbox",
            "/skills" to "Skills & plugins",
            "/final" to "Show agent final response",
            "/fork" to "Fork this conversation",
            "/subconv" to "Sub-conversations",
            "/accept" to "Accept a pending confirmation",
            "/reject" to "Reject a pending confirmation",
            "/clear" to "Clear sandbox bash events",
            "/init" to "Show agent server init state",
        )
    }
    val showSlashPalette = followUpText.startsWith("/") && !followUpText.contains(" ")
    val filteredSlashCommands = remember(followUpText) {
        val prefix = followUpText.trimStart('/').lowercase()
        if (prefix.isEmpty()) slashCommands.entries.toList()
        else slashCommands.entries.filter { it.key.removePrefix("/").startsWith(prefix) }
    }

    fun submit(text: String) {
        val trimmed = text.trim()
        when {
            trimmed.equals("/compact", true) -> onOpenContext()
            trimmed.equals("/model", true) -> onOpenModel()
            trimmed.equals("/context", true) -> onOpenContext()
            trimmed.equals("/terminal", true) -> onOpenTerminal()
            trimmed.equals("/files", true) -> onOpenFiles()
            trimmed.equals("/diff", true) -> onOpenGit()
            trimmed.equals("/stop", true) -> onStop()
            trimmed.equals("/run", true) -> onRun()
            trimmed.equals("/pause", true) -> onPause()
            trimmed.equals("/resume", true) -> onResume()
            trimmed.equals("/advanced", true) -> onOpenAdvanced()
            trimmed.equals("/goal", true) -> onOpenGoal()
            trimmed.equals("/tools", true) -> onOpenTools()
            trimmed.equals("/vscode", true) -> onOpenVSCode()
            trimmed.equals("/skills", true) -> onOpenSkills()
            trimmed.equals("/final", true) -> onOpenFinalResponse()
            trimmed.equals("/fork", true) -> onFork()
            trimmed.equals("/subconv", true) -> onOpenSubConversations()
            trimmed.equals("/accept", true) -> onConfirm(true)
            trimmed.equals("/reject", true) -> onConfirm(false)
            trimmed.equals("/clear", true) -> onClearEvents()
            trimmed.equals("/init", true) -> onCheckInit()
            trimmed.startsWith("/") -> onUnknownCommand(trimmed)
            else -> onSendMessage(trimmed)
        }
        followUpText = ""
    }

    // The events API has no explicit duration/exit-code fields; derive both by
    // pairing each tool action with the observation that follows it.
    val eventToolMeta = remember(events) {
        val metas = HashMap<String, ToolMeta>(events.size)
        for (index in events.indices) {
            val event = events[index]
            if (event.source.equals("user", ignoreCase = true)) continue
            val type = event.actionType
            if (type == "message" || type == "thought") continue
            if (type == "observation" ||
                event.source.equals("environment", ignoreCase = true)) continue
            val next = events.getOrNull(index + 1) ?: continue
            val delta = next.timestamp - event.timestamp
            val duration = if (delta in 1..MAX_TOOL_DURATION_MS) delta else null
            val exit =
                if (next.actionType == "observation" ||
                    next.source.equals("environment", ignoreCase = true)
                ) parseExitCode(next.detail)
                else null
            if (duration != null || exit != null) {
                metas[event.id] = ToolMeta(durationMillis = duration, exitCode = exit)
            }
        }
        metas
    }
    val agentBusy = isSendingMessage || conversation?.status == ConversationStatus.RUNNING

    LaunchedEffect(events.size) {
        if (events.isEmpty()) return@LaunchedEffect
        if (System.getenv("DISABLE_AUTOSCROLL") != null) return@LaunchedEffect
        val lastIndex = events.lastIndex
        val nearBottom = listState.firstVisibleItemIndex >= lastIndex - 10
        // A deep refresh can replace a short cached list with hundreds of events.
        // Jumping (instead of animating across the whole history) keeps the frame
        // cheap and avoids the main-thread stall that animating over ~1000 items causes.
        val bulkLoad = events.size - knownEventCount > 20 &&
            listState.firstVisibleItemIndex >= knownEventCount - 15
        when {
            !didInitialScroll || bulkLoad -> {
                listState.scrollToItem(lastIndex)
                didInitialScroll = true
            }
            events.size > knownEventCount && nearBottom ->
                listState.animateScrollToItem(lastIndex)
        }
        knownEventCount = events.size
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top app bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_from_detail_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(modifier = Modifier.padding(start = 4.dp)) {
                        Text(
                            text = conversation?.title ?: "Agent Session",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!conversation?.repository.isNullOrBlank()) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = conversation?.repository ?: "",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            if (!conversation?.branch.isNullOrBlank()) {
                                Text(
                                    text = "- " + (conversation?.branch ?: ""),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    conversation?.let { StatusBadge(status = it.status) }
                    Box {
                        IconButton(
                            onClick = { showOverflow = true },
                            modifier = Modifier.testTag("overflow_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More actions",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflow,
                            onDismissRequest = { showOverflow = false },
                            shape = RoundedCornerShape(14.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            DropdownMenuItem(
                                text = { Text("Changed files") },
                                onClick = {
                                    showOverflow = false
                                    showChanges = !showChanges
                                    if (showChanges && gitChanges.isEmpty()) {
                                        onRefreshChanges()
                                    }
                                },
                                modifier = Modifier.testTag("toggle_changes_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Open in browser") },
                                enabled = !conversation?.conversationUrl.isNullOrBlank(),
                                onClick = {
                                    showOverflow = false
                                    conversation?.conversationUrl?.let { url ->
                                        runCatching { uriHandler.openUri(url) }
                                    }
                                },
                                modifier = Modifier.testTag("open_in_browser_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh events") },
                                onClick = {
                                    showOverflow = false
                                    onRefresh()
                                },
                                modifier = Modifier.testTag("refresh_events_button")
                            )
                            HorizontalDivider()
                            listOf(
                                "Model" to ("model" to onOpenModel),
                                "Context" to ("context" to onOpenContext),
                                "Terminal" to ("terminal" to onOpenTerminal),
                                "Files" to ("files" to onOpenFiles),
                                "Git" to ("git" to onOpenGit),
                                "Run" to ("run" to onRun),
                                "Pause" to ("pause" to onPause),
                                "Stop" to ("stop" to onStop),
                                "Advanced" to ("advanced" to onOpenAdvanced),
                                "Goal" to ("goal" to onOpenGoal),
                                "Tools" to ("tools" to onOpenTools),
                                "VS Code" to ("vscode" to onOpenVSCode),
                                "Skills" to ("skills" to onOpenSkills),
                                "Final response" to ("final" to onOpenFinalResponse),
                                "Fork" to ("fork" to onFork),
                                "Sub-conversations" to ("subconv" to onOpenSubConversations),
                            ).forEach { (label, tagged) ->
                                val (tag, action) = tagged
                                val runtimeTool = tag in setOf(
                                    "model", "context", "terminal", "files", "git", "run",
                                    "pause", "stop", "advanced", "goal", "tools", "vscode",
                                    "skills", "final",
                                )
                                val status = conversation?.status
                                val statusAllowed = when (tag) {
                                    "run" -> status != ConversationStatus.RUNNING
                                    "pause" -> status == ConversationStatus.RUNNING
                                    "stop" -> status != ConversationStatus.FINISHED &&
                                        status != ConversationStatus.ERROR
                                    else -> true
                                }
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    enabled = statusAllowed && !(runtimeUnavailableReason != null && runtimeTool),
                                    onClick = {
                                        showOverflow = false
                                        action()
                                    },
                                    modifier = Modifier.testTag("menu_tool_$tag")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                onClick = {
                                    showOverflow = false
                                    renameText = conversation?.title ?: ""
                                    showRename = true
                                },
                                modifier = Modifier.testTag("rename_conversation_button")
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showOverflow = false
                                    showDeleteConfirm = true
                                },
                                modifier = Modifier.testTag("delete_conversation_button")
                            )
                        }
                    }
                }
            }
        }

        if (runtimeUnavailableReason != null) {
            Surface(
                color = StatusColors.paused.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("runtime_unavailable_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = StatusColors.paused,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = runtimeUnavailableReason,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    val canResume = conversation?.sandboxStatus?.let {
                        it.equals("PAUSED", true) || it.equals("MISSING", true)
                    } == true
                    if (canResume) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onResume,
                            enabled = !isResuming,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("runtime_resume_button")
                        ) {
                            if (isResuming) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text("Resume", color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Shown only when the runtime banner above is not already covering the
        // paused case, so the user never sees two Resume buttons.
        if (runtimeUnavailableReason == null && conversation?.status == ConversationStatus.PAUSED) {
            Surface(
                color = StatusColors.paused.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("paused_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PauseCircleOutline,
                        contentDescription = null,
                        tint = StatusColors.paused,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Sandbox paused after inactivity. Resume to keep working.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onResume,
                        enabled = !isResuming,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("resume_sandbox_button")
                    ) {
                        if (isResuming) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text("Resume", color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showChanges) {
            ChangesPanel(
                changes = gitChanges,
                isLoading = isLoadingChanges,
                onRefresh = onRefreshChanges
            )
        }

        // Events stream
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (events.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val status = conversation?.status
                        val waitingForEvents = conversation == null ||
                            status == ConversationStatus.RUNNING ||
                            status == ConversationStatus.AWAITING_CONFIRMATION
                        if (waitingForEvents) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Waiting for the agent…",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (status == ConversationStatus.PAUSED) {
                                    "No events loaded. The sandbox is paused."
                                } else {
                                    "This conversation has ended with no agent events."
                                },
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onRefresh,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh events", maxLines = 1)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    itemsIndexed(events, key = { _, event -> event.id }) { index, event ->
                        val meta = eventToolMeta[event.id]
                        EventItemView(
                            event = event,
                            durationMillis = meta?.durationMillis,
                            exitCode = meta?.exitCode,
                            isStreaming = index == events.lastIndex && agentBusy &&
                                event.source.equals("agent", ignoreCase = true),
                        )
                    }

                    if (agentBusy) {
                        item { WorkingIndicator(modifier = Modifier.padding(start = 4.dp)) }
                    }

                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        // Composer area: confirmation bar (when awaiting), suggestions (empty only), input
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                if (conversation?.status == ConversationStatus.AWAITING_CONFIRMATION) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("confirmation_bar")
                    ) {
                        OutlinedButton(
                            onClick = { onConfirm(false) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reject_button")
                        ) {
                            Text("Reject")
                        }
                        Button(
                            onClick = { onConfirm(true) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accept_button")
                        ) {
                            Text("Accept")
                        }
                    }
                }
                if (events.isEmpty()) {
                val suggestionsRowState = rememberLazyListState()
                EdgeFadeRow(state = suggestionsRowState) {
                    items(quickSuggestions) { suggestion ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable {
                                followUpText = suggestion
                            }
                        ) {
                            Text(
                                text = suggestion,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                }

                // Input bar
                if (showSlashPalette) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("slash_palette")
                    ) {
                        if (filteredSlashCommands.isEmpty()) {
                            item {
                                Text(
                                    text = "No matching command — press send to try \"$followUpText\"",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        items(filteredSlashCommands) { entry ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable {
                                    if (slashCommands.containsKey(entry.key)) submit(entry.key)
                                }
                            ) {
                                Text(
                                    text = "${entry.key}  ${entry.value}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    // Paperclip opens the sandbox file browser — the files the
                    // agent can actually see and reference.
                    IconButton(
                        onClick = onOpenFiles,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("attach_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Browse sandbox files",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    OutlinedTextField(
                        value = followUpText,
                        onValueChange = { followUpText = it },
                        placeholder = {
                            Text("Reply to the agent…", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("follow_up_input")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            if (followUpText.isNotBlank()) {
                                submit(followUpText)
                            }
                        },
                        enabled = followUpText.isNotBlank() && !isSendingMessage,
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                if (followUpText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(24.dp)
                            )
                            .testTag("send_follow_up_button")
                    ) {
                        if (isSendingMessage) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Send",
                                tint = if (followUpText.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ClaudeDialog(
            title = "Delete conversation?",
            subtitle = "This permanently removes the conversation and its sandbox from " +
                "OpenHands Cloud. This cannot be undone.",
            onDismiss = { showDeleteConfirm = false },
            confirmLabel = "Delete",
            destructive = true,
            confirmModifier = Modifier.testTag("confirm_delete_button"),
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            }
        )
    }

    if (showRename) {
        ClaudeDialog(
            title = "Rename conversation",
            onDismiss = { showRename = false },
            confirmLabel = "Save",
            confirmEnabled = renameText.isNotBlank(),
            confirmModifier = Modifier.testTag("confirm_rename_button"),
            onConfirm = {
                showRename = false
                onRename(renameText.trim())
            }
        ) {
            OutlinedTextField(
                value = renameText,
                onValueChange = { renameText = it },
                singleLine = true,
                placeholder = { Text("Conversation title") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_input")
            )
        }
    }
}

@Composable
private fun ChangesPanel(
    changes: List<GitChange>,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Changed Files (${changes.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("refresh_changes_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh changed files",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (changes.isEmpty() && !isLoading) {
                Text(
                    text = "No files changed in this workspace yet.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(changes) { change ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Text(
                                text = change.status.take(3),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = statusColor(change.status),
                                modifier = Modifier.width(34.dp)
                            )
                            Text(
                                text = change.path,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun statusColor(status: String): Color = when (status.uppercase()) {
    "ADDED", "A", "UNTRACKED" -> Color(0xFF34D399)
    "DELETED", "D" -> Color(0xFFF87171)
    "RENAMED", "R" -> Color(0xFF60A5FA)
    else -> Color(0xFFFBBF24)
}
