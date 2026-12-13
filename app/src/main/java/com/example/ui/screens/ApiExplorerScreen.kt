package com.example.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ClaudeHeader
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.components.ClaudeSectionLabel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size

/**
 * Generic caller for every endpoint in the API catalog. The bespoke screens
 * cover the everyday flows; this screen guarantees the remaining endpoints
 * (server-to-server callbacks, OpenAI-compatible surface, one-off admin routes)
 * are still reachable from the app.
 */
@Composable
fun ApiExplorerScreen(
    cloudPaths: List<String>,
    cloudAdminPaths: List<String>,
    agentPaths: List<String>,
    response: String?,
    isLoading: Boolean,
    onCall: (surface: String, method: String, path: String, body: String) -> Unit,
    agentSchema: String? = null,
    conversationSchema: String? = null,
    onLoadSchemas: () -> Unit = {},
) {
    var surface by remember { mutableStateOf("cloud") }
    var method by remember { mutableStateOf("GET") }
    var path by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var methodMenu by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    var showSchemas by remember { mutableStateOf(false) }
    val paths = when (surface) {
        "cloud" -> cloudPaths
        "cloud-admin" -> cloudAdminPaths
        else -> agentPaths
    }

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        ClaudeHeader(
            title = "API explorer",
            subtitle = "Call any documented endpoint. Paths use {} for parameters.",
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
            FilterChip(
                selected = surface == "cloud",
                onClick = { surface = "cloud" },
                label = { Text("Cloud V1") },
                shape = CircleShape,
                modifier = Modifier.testTag("explorer_surface_cloud"),
            )
            FilterChip(
                selected = surface == "cloud-admin",
                onClick = { surface = "cloud-admin" },
                label = { Text("Cloud admin") },
                shape = CircleShape,
                modifier = Modifier.testTag("explorer_surface_cloud_admin"),
            )
            FilterChip(
                selected = surface == "agent",
                onClick = { surface = "agent" },
                label = { Text("Sandbox runtime") },
                shape = CircleShape,
                modifier = Modifier.testTag("explorer_surface_agent"),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            Column {
                OutlinedButton(onClick = { methodMenu = true }, modifier = Modifier.testTag("explorer_method")) {
                    Text(method, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Choose method",
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = methodMenu,
                    onDismissRequest = { methodMenu = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    listOf("GET", "POST", "PUT", "PATCH", "DELETE").forEach {
                        DropdownMenuItem(text = { Text(it) }, onClick = { method = it; methodMenu = false })
                    }
                }
            }
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text("Path") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("explorer_path"),
            )
        }

        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("JSON body (POST/PUT/PATCH)") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("explorer_body"),
        )

        Button(
            onClick = { onCall(surface, method, path, body) },
            enabled = !isLoading && path.isNotBlank(),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(top = 4.dp)
                .testTag("explorer_send"),
        ) { Text(if (isLoading) "Calling…" else "Call") }

        if (response != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "RESPONSE",
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { clipboardManager.setText(AnnotatedString(response)) },
                            modifier = Modifier.testTag("explorer_copy_response"),
                        ) { Text("Copy") }
                    }
                    Text(response, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth().testTag("explorer_response"))
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    showSchemas = !showSchemas
                    if (showSchemas) onLoadSchemas()
                },
                modifier = Modifier.testTag("explorer_schemas_toggle"),
            ) { Text(if (showSchemas) "Hide schemas" else "Show schemas") }
        }

        if (showSchemas) {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(
                    text = buildString {
                        appendLine("Agent schema:")
                        appendLine(agentSchema ?: "(not loaded)")
                        appendLine()
                        appendLine("Conversation schema:")
                        append(conversationSchema ?: "(not loaded)")
                    },
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(12.dp).testTag("explorer_schemas"),
                )
            }
        }

        ClaudeSectionLabel("Available paths", modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(paths) { p ->
                Text(
                    p,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { path = p }
                        .padding(vertical = 6.dp)
                        .testTag("explorer_path_item"),
                )
            }
        }
    }
}
