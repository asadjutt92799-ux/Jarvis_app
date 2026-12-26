package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AssistantLanguage
import com.example.model.ChatSessionSummary
import com.example.model.JarvisPersona
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HudNavy
import com.example.ui.theme.HudOutlineActive
import com.example.ui.theme.HudOutlineSubtle
import com.example.ui.theme.HudSurface
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.UrduFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorySheet(
    sessions: List<ChatSessionSummary>,
    activeSessionId: Long?,
    language: AssistantLanguage,
    onDismiss: () -> Unit,
    onSelectSession: (Long) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    onClearAll: () -> Unit,
) {
    val isUrdu = language == AssistantLanguage.URDU
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmClearAll by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HudNavy,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(if (isUrdu) R.string.history_title_ur else R.string.history_title_en),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.headlineSmall.fontFamily,
                        letterSpacing = if (isUrdu) 0.sp else 1.5.sp,
                    ),
                )

                Button(
                    onClick = onNewSession,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcCyan,
                        contentColor = ObsidianDeep,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("new_session_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddComment,
                        contentDescription = stringResource(R.string.cd_new_chat),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(if (isUrdu) R.string.new_session_ur else R.string.new_session_en),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                        ),
                    )
                }
            }

            if (sessions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = null,
                        tint = ArcCyan.copy(alpha = 0.45f),
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = stringResource(if (isUrdu) R.string.history_empty_ur else R.string.history_empty_en),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TextSecondary,
                            fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                        ),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sessions, key = { it.id }) { session ->
                        val isActive = session.id == activeSessionId
                        val titleUrdu = session.language == AssistantLanguage.URDU || JarvisPersona.containsUrduScript(session.title)
                        val dateLabel = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                            .format(Date(session.updatedAt))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isActive) HudSurface else ObsidianDeep.copy(alpha = 0.55f))
                                .border(
                                    width = if (isActive) 1.2.dp else 1.dp,
                                    color = if (isActive) HudOutlineActive else HudOutlineSubtle,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { onSelectSession(session.id) }
                                .testTag("history_session_card_${session.id}")
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = TextPrimary,
                                            fontFamily = if (titleUrdu) UrduFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
                                            fontSize = 15.sp,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Text(
                                        text = session.language.displayLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = ArcCyan,
                                            fontSize = 9.sp,
                                        ),
                                    )
                                }

                                if (session.preview.isNotBlank()) {
                                    Text(
                                        text = session.preview,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextSecondary,
                                            fontFamily = if (JarvisPersona.containsUrduScript(session.preview)) UrduFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Text(
                                    text = "$dateLabel · ${session.messageCount} msgs",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextTertiary,
                                        fontSize = 10.sp,
                                    ),
                                )
                            }

                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.testTag("delete_session_${session.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_session),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.testTag("clear_all_history_button"),
                    ) {
                        Text(
                            text = stringResource(if (isUrdu) R.string.clear_all_ur else R.string.clear_all_en),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = DangerCoral,
                                fontFamily = if (isUrdu) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                            ),
                        )
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = HudSurface,
            title = {
                Text(
                    text = stringResource(if (isUrdu) R.string.confirm_clear_title_ur else R.string.confirm_clear_title_en),
                    color = TextPrimary,
                )
            },
            text = {
                Text(
                    text = stringResource(if (isUrdu) R.string.confirm_clear_body_ur else R.string.confirm_clear_body_en),
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onClearAll()
                    },
                    modifier = Modifier.testTag("confirm_clear_all_button"),
                ) {
                    Text(
                        text = stringResource(if (isUrdu) R.string.delete_ur else R.string.delete_en),
                        color = DangerCoral,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(
                        text = stringResource(if (isUrdu) R.string.cancel_ur else R.string.cancel_en),
                        color = ArcCyan,
                    )
                }
            },
        )
    }
}
