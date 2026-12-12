package dev.placeprep.mobile.ui.features.mentor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.ActionProposal
import dev.placeprep.mobile.ui.PlacePrepUiState
import dev.placeprep.mobile.ui.components.PrimaryActionButton
import dev.placeprep.mobile.ui.components.SecondaryOutlineButton
import dev.placeprep.mobile.ui.components.TactileSurfaceCard
import dev.placeprep.mobile.ui.theme.PlacePrepColors
import kotlinx.coroutines.launch

@Composable
fun MentorScreen(
    state: PlacePrepUiState,
    onSendMessage: (String) -> Unit,
    onApproveAction: (String, ActionProposal) -> Unit,
    onDismissAction: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    var composerText by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val messages = remember(state.mentorHistory) { state.mentorHistory.distinctBy { it.id } }

    val weakTopic = state.intelligenceOverview?.weakTopics?.firstOrNull()
    val suggestions = remember(weakTopic, state.user?.targetRole) {
        buildList {
            if (!weakTopic.isNullOrBlank()) {
                add("Build a 20m drill to fix $weakTopic")
            } else {
                add("Diagnose my top placement gaps")
            }
            add("Explain Sliding Window invariants")
            add("Quiz me for ${state.user?.targetRole ?: "SDE"}")
            add("Create a revision plan for this week")
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = PlacePrepColors.Surface,
            title = { Text("Clear Mentor History?", color = PlacePrepColors.TextPrimary) },
            text = { Text("This removes your saved Nocturne Mentor conversation messages on your account.", color = PlacePrepColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearHistory()
                }) {
                    Text("Clear", color = PlacePrepColors.Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = PlacePrepColors.TextSecondary)
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas)
            .imePadding(),
    ) {
        // Header utility bar with Clear History & context indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ctxLabel = buildString {
                append(state.user?.targetRole ?: "Placement Coach")
                if (!weakTopic.isNullOrBlank()) append(" • Focus: $weakTopic")
            }
            Text(ctxLabel, color = PlacePrepColors.TextMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            if (messages.isNotEmpty()) {
                TextButton(onClick = { showClearConfirm = true }, enabled = !state.isMentorSending) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = PlacePrepColors.TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }

        // Conversation list
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (messages.isEmpty()) {
                    item(key = "mentor_empty_state") {
                        TactileSurfaceCard {
                            Text("Context-Aware Nocturne Mentor", color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Ask about concepts, debug algorithms, request targeted drills, or plan today's study block. Your profile, roadmap, weak skills, and task history are automatically factored in.",
                                color = PlacePrepColors.TextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.role.equals("user", true)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 315.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isUser) PlacePrepColors.AccentSubtle else PlacePrepColors.Surface)
                                    .border(
                                        1.dp,
                                        if (isUser) PlacePrepColors.AccentBorder else PlacePrepColors.BorderSubtle,
                                        RoundedCornerShape(16.dp),
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = msg.content,
                                    color = PlacePrepColors.TextPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                )
                            }

                            msg.actionProposal?.let { proposal ->
                                if (!msg.actionExecuted) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TactileSurfaceCard(modifier = Modifier.widthIn(max = 315.dp)) {
                                        Text("Proposed Task: ${proposal.title}", color = PlacePrepColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${proposal.category} • ${proposal.estimatedMinutes}m • ${proposal.priority}", color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PrimaryActionButton("Add Task", onClick = { onApproveAction(msg.id, proposal) }, modifier = Modifier.weight(1f))
                                            SecondaryOutlineButton("Dismiss", onClick = { onDismissAction(msg.id) }, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isMentorSending) {
                    item(key = "mentor_typing") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = PlacePrepColors.AccentSoft)
                            Text("Thinking with your prep context...", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }

            if (listState.canScrollForward && messages.size > 3) {
                SmallFloatingActionButton(
                    onClick = { coroutineScope.launch { listState.animateScrollToItem(messages.lastIndex) } },
                    containerColor = PlacePrepColors.SurfaceElevated,
                    contentColor = PlacePrepColors.TextPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp),
                ) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Jump to latest")
                }
            }
        }

        // Contextual quick prompt chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(suggestions, key = { it }) { prompt ->
                SuggestionChip(
                    onClick = { if (!state.isMentorSending) onSendMessage(prompt) },
                    label = { Text(prompt, fontSize = 11.sp, color = PlacePrepColors.TextSecondary) },
                    colors = SuggestionChipDefaults.suggestionChipColors(containerColor = PlacePrepColors.Surface),
                )
            }
        }

        // Compact composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PlacePrepColors.Surface)
                .border(1.dp, PlacePrepColors.BorderSubtle)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = composerText,
                onValueChange = { composerText = it },
                placeholder = { Text("Ask Nocturne Mentor...", fontSize = 13.sp, color = PlacePrepColors.TextMuted) },
                maxLines = 3,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PlacePrepColors.AccentSoft,
                    unfocusedBorderColor = PlacePrepColors.BorderProminent,
                    focusedTextColor = PlacePrepColors.TextPrimary,
                    unfocusedTextColor = PlacePrepColors.TextPrimary,
                ),
            )
            IconButton(
                onClick = {
                    val text = composerText.trim()
                    if (text.isNotEmpty()) {
                        composerText = ""
                        onSendMessage(text)
                    }
                },
                enabled = composerText.isNotBlank() && !state.isMentorSending,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (composerText.isNotBlank() && !state.isMentorSending) PlacePrepColors.Accent else PlacePrepColors.SurfaceInteractive),
            ) {
                Icon(Icons.Outlined.Send, contentDescription = "Send", tint = PlacePrepColors.TextPrimary)
            }
        }
    }
}
