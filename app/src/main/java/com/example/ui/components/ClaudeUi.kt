package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalClaudeFonts

/**
 * One destination in [ClaudeTabBar]. [longPressHint] is not rendered; it exists
 * so call sites can carry the Claude-style "hold for recent items" affordance
 * without inventing a second component.
 */
data class ClaudeTab(
    val icon: ImageVector,
    val label: String,
    val tag: String,
)

/**
 * Claude's mobile tab bar: a flat row of icon-over-label items on the canvas,
 * separated from the content by a hairline, with no pill indicator.
 */
@Composable
fun ClaudeTabBar(
    tabs: List<ClaudeTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  Column(modifier = modifier.fillMaxWidth().testTag("bottom_nav_bar")) {
    HorizontalHairline()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
      tabs.forEachIndexed { index, tab ->
        val selected = index == selectedIndex
        val tint =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable {
                    // A faint tick confirms the tap, like Claude's native tabs.
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(index)
                }
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .testTag(tab.tag),
        ) {
          Icon(
              imageVector = tab.icon,
              contentDescription = tab.label,
              tint = tint,
              modifier = Modifier.size(22.dp),
          )
          Spacer(Modifier.height(3.dp))
          Text(
              text = tab.label,
              fontSize = 10.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              color =
                  if (selected) MaterialTheme.colorScheme.onBackground
                  else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun HorizontalHairline(modifier: Modifier = Modifier) {
  Spacer(
      modifier =
          modifier
              .fillMaxWidth()
              .height(1.dp)
              .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
  )
}

/** Serif screen title with an optional line of muted context underneath. */
@Composable
fun ClaudeHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
  Row(
      modifier = modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
          text = title,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (trailing != null) {
      Spacer(Modifier.width(8.dp))
      trailing()
    }
  }
}

/** Small caps-style label Claude uses to separate groups of rows. */
@Composable
fun ClaudeSectionLabel(text: String, modifier: Modifier = Modifier) {
  Text(
      text = text.uppercase(),
      style = MaterialTheme.typography.labelSmall,
      letterSpacing = 1.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = modifier,
  )
}

/** Ivory card with a hairline border and no shadow. */
@Composable
fun ClaudeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable () -> Unit,
) {
  Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier =
          modifier.fillMaxWidth().let { base ->
            if (onClick != null) base.clickable { onClick() } else base
          },
  ) {
    Column(modifier = Modifier.padding(contentPadding)) { content() }
  }
}

/** Tiny rounded meta chip, e.g. a repository or a model name. */
@Composable
fun ClaudeChip(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    mono: Boolean = false,
) {
  val fonts = LocalClaudeFonts.current
  Surface(
      color = MaterialTheme.colorScheme.surfaceVariant,
      shape = CircleShape,
      modifier = modifier,
  ) {
    Text(
        text = text,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = tint,
        fontFamily = if (mono) fonts.mono else null,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

/**
 * Claude-style modal: serif title over a hairline, scrollable body, and pill
 * actions. Keeps AlertDialog so behaviour (back button, focus, tests) stays put.
 */
@Composable
fun ClaudeDialog(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    confirmModifier: Modifier = Modifier,
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
    maxHeight: Dp = 460.dp,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                HorizontalHairline()
            }
        },
        text = content?.let { body ->
            {
                // No verticalScroll here: sheet bodies own a LazyColumn, and nesting
                // the two throws on infinite height constraints.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeight)
                ) { body() }
            }
        },
        confirmButton = {
            if (confirmLabel != null) {
                Button(
                    onClick = { onConfirm?.invoke() },
                    enabled = confirmEnabled,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (destructive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    ),
                    modifier = confirmModifier
                ) {
                    Text(confirmLabel, color = MaterialTheme.colorScheme.onPrimary)
                }
            } else {
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("sheet_close")) {
                    Text("Close")
                }
            }
        },
        dismissButton = if (confirmLabel != null) {
            { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
        } else null,
    )
}

/**
 * The Claude starburst: thin round-capped rays radiating from a small core.
 * Used as the app mark on Home, in empty states and (as a static vector) in the
 * launcher icon.
 */
@Composable
fun ClaudeStarburst(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    rays: Int = 12,
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val inner = radius * 0.16f
        val outer = radius * 0.96f
        val strokeWidth = radius * 0.15f
        repeat(rays.coerceAtLeast(4)) { index ->
            val angle = Math.toRadians((360.0 / rays.coerceAtLeast(4)) * index - 90.0)
            val cosA = kotlin.math.cos(angle).toFloat()
            val sinA = kotlin.math.sin(angle).toFloat()
            drawLine(
                color = color,
                start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}
