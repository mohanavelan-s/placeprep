package dev.placeprep.mobile.ui.features.interview

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.InterviewSessionDetail
import dev.placeprep.mobile.ui.PlacePrepUiState
import dev.placeprep.mobile.ui.components.*
import dev.placeprep.mobile.ui.theme.PlacePrepColors
import kotlinx.coroutines.delay

@Composable
fun InterviewStudioScreen(
    state: PlacePrepUiState,
    onStartSession: (String, String?, String?) -> Unit,
    onRespondTurn: (String, String, Int?, Boolean, Boolean) -> Unit,
    onOpenSession: (String) -> Unit,
    onCloseSession: () -> Unit,
) {
    val active = state.activeInterviewSession
    if (active != null) {
        ActiveInterviewSessionView(
            session = active,
            isBusy = state.isInterviewBusy,
            onRespond = { ans, dur, voice, finish -> onRespondTurn(active.id, ans, dur, voice, finish) },
            onClose = onCloseSession,
        )
        return
    }

    var selectedMode by remember { mutableStateOf("technical") }
    var companyInput by remember { mutableStateOf("") }
    var topicInput by remember { mutableStateOf("") }
    val overview = state.interviewOverview

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "interview_launcher") {
            TactileSurfaceCard(highlighted = true) {
                SectionKicker(
                    title = "INTERVIEW SIMULATION STUDIO",
                    trailing = overview?.averageScore?.let { "Avg ${it.toInt()}%" } ?: "No sessions yet",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Select Interview Round", color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                val modes = listOf("technical", "coding", "sql", "project", "behavioral", "hr")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(modes, key = { it }) { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.replaceFirstChar { c -> c.uppercase() }, fontSize = 12.sp) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = companyInput,
                    onValueChange = { companyInput = it },
                    label = { Text("Company context (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = topicInput,
                    onValueChange = { topicInput = it },
                    label = { Text("Focus topic (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Start Mock Interview",
                    onClick = {
                        onStartSession(
                            selectedMode,
                            companyInput.trim().ifBlank { null },
                            topicInput.trim().ifBlank { null },
                        )
                    },
                    loading = state.isInterviewBusy,
                    icon = Icons.Outlined.RecordVoiceOver,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!overview?.speechDisclaimer.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(overview?.speechDisclaimer ?: "", color = PlacePrepColors.TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }

        val weaknesses = overview?.recurringWeaknesses ?: emptyList()
        if (weaknesses.isNotEmpty()) {
            item(key = "interview_weaknesses") {
                TactileSurfaceCard {
                    SectionKicker(title = "RECURRING WEAKNESSES")
                    Spacer(modifier = Modifier.height(6.dp))
                    weaknesses.take(4).forEach { w ->
                        Text("• $w", color = PlacePrepColors.Warning, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }
        }

        val sessions = overview?.sessions ?: emptyList()
        if (sessions.isNotEmpty()) {
            item(key = "interview_history_kicker") {
                SectionKicker(title = "PAST SESSIONS", trailing = "${overview?.completedCount ?: 0} completed")
            }
            items(sessions, key = { it.id }) { session ->
                TactileSurfaceCard(onClick = { onOpenSession(session.id) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${session.mode.uppercase()} • ${session.focusTopic ?: "General"}",
                                color = PlacePrepColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${session.companyName ?: "Standard"} • ${session.status}",
                                color = PlacePrepColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = session.overallScore?.let { "${it.toInt()}%" } ?: "Active",
                            color = PlacePrepColors.AccentSoft,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveInterviewSessionView(
    session: InterviewSessionDetail,
    isBusy: Boolean,
    onRespond: (String, Int?, Boolean, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val activeTurn = session.turns.firstOrNull { it.userAnswer == null }
    var answerText by remember(activeTurn?.id) { mutableStateOf("") }
    var measuredViaVoice by remember(activeTurn?.id) { mutableStateOf(false) }
    var elapsedSec by remember(activeTurn?.id) { mutableIntStateOf(0) }
    var voiceUnavailableMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeTurn?.id) {
        if (activeTurn != null) {
            elapsedSec = 0
            while (true) {
                delay(1000)
                elapsedSec++
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                answerText = if (answerText.isBlank()) spoken else "$answerText $spoken"
                measuredViaVoice = true
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "session_header") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SecondaryOutlineButton("Exit Session", onClick = onClose, icon = Icons.Outlined.ArrowBack)
                Text("${session.mode.uppercase()} ROUND", color = PlacePrepColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }

        if (session.status.equals("completed", true)) {
            item(key = "interview_final_score") {
                TactileSurfaceCard(highlighted = true) {
                    SectionKicker(title = "SESSION REPORT", trailing = "${session.overallScore?.toInt() ?: 0}%")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Overall Score: ${session.overallScore?.toInt() ?: 0}%", color = PlacePrepColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Tech ${session.technicalScore?.toInt() ?: 0}% • Clarity ${session.clarityScore?.toInt() ?: 0}% • Structure ${session.structureScore?.toInt() ?: 0}% • Comm ${session.communicationScore?.toInt() ?: 0}% • Approach ${session.approachScore?.toInt() ?: 0}%",
                        color = PlacePrepColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    if (session.actionableFeedback.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        session.actionableFeedback.take(3).forEach { tip ->
                            Text("• $tip", color = PlacePrepColors.TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                }
            }
        }

        items(session.turns.filter { it.userAnswer != null }, key = { it.id }) { turn ->
            TactileSurfaceCard {
                SectionKicker(
                    title = if (turn.questionType == "followup") "FOLLOW-UP #${turn.turnIndex + 1}" else "QUESTION #${turn.turnIndex + 1}",
                    trailing = turn.score?.let { "${it.toInt()}%" } ?: "",
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(turn.prompt, color = PlacePrepColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))
                Text("You: ${turn.userAnswer}", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                turn.evaluation?.let { ev ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Feedback: ${ev.feedback}", color = PlacePrepColors.AccentSoft, fontSize = 12.sp)
                }
            }
        }

        if (activeTurn != null) {
            item(key = "active_turn_composer") {
                TactileSurfaceCard(highlighted = true) {
                    SectionKicker(
                        title = if (activeTurn.questionType == "followup") "FOLLOW-UP PROBE" else "INTERVIEWER PROMPT",
                        trailing = "${elapsedSec}s",
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(activeTurn.prompt, color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 21.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = answerText,
                        onValueChange = { answerText = it },
                        label = { Text("Explain your reasoning clearly (structure, edge cases, complexity)") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    voiceUnavailableMsg?.let {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(it, color = PlacePrepColors.Warning, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SecondaryOutlineButton(
                            text = "Voice Input",
                            onClick = {
                                runCatching {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your interview answer")
                                    }
                                    speechLauncher.launch(intent)
                                }.onFailure {
                                    voiceUnavailableMsg = "Speech recognition unavailable on this device; type your answer instead."
                                }
                            },
                            icon = Icons.Outlined.Mic,
                            modifier = Modifier.weight(1f),
                        )
                        PrimaryActionButton(
                            text = "Submit Answer",
                            onClick = { onRespond(answerText, elapsedSec.coerceAtLeast(1), measuredViaVoice, false) },
                            loading = isBusy,
                            enabled = answerText.trim().length >= 8,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
