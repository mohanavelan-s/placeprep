package dev.placeprep.mobile.ui.features.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.TaskItem
import dev.placeprep.mobile.ui.*
import dev.placeprep.mobile.ui.components.*
import dev.placeprep.mobile.ui.theme.PlacePrepColors
import java.util.Locale

@Composable
fun TodayScreen(
    state: PlacePrepUiState,
    onToggleTask: (TaskItem) -> Unit,
    onStartFocusPreset: (Int) -> Unit,
    onStartFocusForTask: (TaskItem) -> Unit,
    onEndFocus: () -> Unit,
    onAcceptRecovery: () -> Unit,
    onStartBaseline: () -> Unit,
    onNavigateTab: (MobileTab) -> Unit,
    onNavigatePractice: (PracticeSubTab) -> Unit,
) {
    val firstName = state.user?.name?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Student"
    val intel = state.intelligenceOverview
    val behavioral = state.behavioralState
    val displayTasks = state.todayTasks.ifEmpty { state.tasks }
    val pendingTasks = displayTasks.filterNot { it.status.equals("completed", true) }
    val completedCount = displayTasks.count { it.status.equals("completed", true) }
    val remainingMinutes = pendingTasks.sumOf { it.estimatedMinutes.coerceAtLeast(5) }
    val readiness = intel?.readinessScore ?: state.progress?.readinessScore ?: 0.0
    val confidence = intel?.confidenceLevel ?: state.progress?.confidenceLevel ?: "insufficient"

    var selectedPresetMinutes by remember(behavioral?.commitment?.focusPreset) {
        mutableIntStateOf(
            when (behavioral?.commitment?.focusPreset) {
                "deep_50" -> 50
                "revision_15" -> 15
                "custom" -> behavioral.commitment.customFocusMinutes.coerceIn(10, 180)
                else -> 25
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Where am I? Personalized greeting + Honest Readiness + Coverage
        item(key = "greeting_readiness") {
            TactileSurfaceCard(highlighted = true) {
                SectionKicker(
                    title = "DAILY DECISION BRIEFING",
                    trailing = state.user?.targetRole ?: "Placement Track",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ready, $firstName",
                            color = PlacePrepColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val covered = intel?.coveredDomains ?: 0
                        val totalDom = intel?.totalDomains ?: 12
                        val evidenceCount = intel?.totalEvidenceCount ?: state.progress?.evidenceCount ?: 0
                        Text(
                            text = if (evidenceCount > 0) {
                                "$evidenceCount verified checks across $covered/$totalDom domains"
                            } else {
                                "Unverified readiness — take diagnostic to calibrate"
                            },
                            color = PlacePrepColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (confidence == "insufficient") "--%" else "${readiness.toInt()}%",
                            color = if (confidence == "insufficient") PlacePrepColors.TextSecondary else PlacePrepColors.TextPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ConfidenceBadge(confidenceLevel = confidence)
                    }
                }

                if (behavioral != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = PlacePrepColors.BorderSubtle)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Weekly focus: ${behavioral.weeklyFocusMinutes}/${behavioral.weeklyGoalMinutes} min",
                            color = PlacePrepColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                        Text(
                            text = "${behavioral.goalGradientPercent.toInt()}%",
                            color = PlacePrepColors.Success,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (behavioral.goalGradientPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = PlacePrepColors.Success,
                        trackColor = PlacePrepColors.SurfaceInteractive,
                    )
                    if (behavioral.commitment.intentionIfThen.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Intention: ${behavioral.commitment.intentionIfThen}",
                            color = PlacePrepColors.TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        // 2. Non-shaming Missed-Day Recovery Card
        if (behavioral?.recoveryNeeded == true && behavioral.recoveryPrompt != null) {
            item(key = "recovery_card") {
                val rec = behavioral.recoveryPrompt
                TactileSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = PlacePrepColors.Success, modifier = Modifier.size(18.dp))
                        Text(rec.headline, color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(rec.message, color = PlacePrepColors.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryOutlineButton(
                        text = rec.ctaLabel,
                        onClick = onAcceptRecovery,
                        enabled = !state.isBehavioralBusy,
                        icon = Icons.Outlined.PlayArrow,
                    )
                }
            }
        }

        // 3. Pending Baseline Diagnostic Alert
        if (state.pendingBaseline?.hasPending == true || (intel?.totalEvidenceCount ?: 0) == 0) {
            item(key = "baseline_prompt") {
                TactileSurfaceCard {
                    SectionKicker(title = "CALIBRATION REQUIRED", trailing = "~15 min")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (state.pendingBaseline?.hasPending == true) {
                            "Baseline diagnostic ready for ${state.pendingBaseline.companyName ?: state.pendingBaseline.targetRole ?: "your plan"}"
                        } else {
                            "Calibrate your skill graph"
                        },
                        color = PlacePrepColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Your readiness score stays unverified until diagnostic or coding evidence is recorded.",
                        color = PlacePrepColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryActionButton(
                        text = if (state.pendingBaseline?.hasPending == true) "Review & Start Diagnostic" else "Open Assessments",
                        onClick = onStartBaseline,
                        icon = Icons.Outlined.Assessment,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 4. What is holding me back? & What should I do next?
        if (intel != null && (intel.weakTopics.isNotEmpty() || intel.recommendedNextAction != null)) {
            item(key = "holding_back_next") {
                TactileSurfaceCard {
                    SectionKicker(
                        title = "BOTTLENECK & NEXT ACTION",
                        trailing = intel.recommendedNextAction?.impactLabel ?: "",
                    )
                    if (intel.weakTopics.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Holding you back:", color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(intel.weakTopics, key = { it }) { topic ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(PlacePrepColors.DangerSubtle)
                                        .border(1.dp, PlacePrepColors.Danger.copy(alpha = 0.35f), RoundedCornerShape(50))
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(topic, color = PlacePrepColors.Danger, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }

                    intel.recommendedNextAction?.let { next ->
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = PlacePrepColors.BorderSubtle)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(next.title, color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(next.reason, color = PlacePrepColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        PrimaryActionButton(
                            text = "Start (~${next.estimatedMinutes} min)",
                            onClick = {
                                when (next.route) {
                                    "assessments" -> onStartBaseline()
                                    "interview" -> onNavigateTab(MobileTab.Interview)
                                    else -> onNavigatePractice(PracticeSubTab.Revision)
                                }
                            },
                            icon = Icons.Outlined.ArrowForward,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // 5. Focus Sprint / Power Pocket Timer
        item(key = "focus_sprint") {
            val active = state.activePowerPocket
            TactileSurfaceCard {
                SectionKicker(
                    title = "FOCUS SESSION",
                    trailing = if (active != null) "ACTIVE" else "${behavioral?.todayFocusMinutes ?: 0}m logged today",
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (active != null) {
                    val mins = state.focusElapsedSeconds / 60
                    val secs = state.focusElapsedSeconds % 60
                    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(active.title ?: "Focus Sprint", color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Target: ${state.focusTargetMinutes} min", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                        }
                        Text(
                            text = formatted,
                            color = PlacePrepColors.AccentSoft,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryActionButton(
                        text = "Complete & Log Session",
                        onClick = onEndFocus,
                        loading = state.isBehavioralBusy,
                        icon = Icons.Outlined.CheckCircle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text("Pick a sprint duration for distraction-free execution:", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(15 to "15m Revision", 25 to "25m Pomodoro", 50 to "50m Deep").forEach { (mins, label) ->
                            val selected = selectedPresetMinutes == mins
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) PlacePrepColors.AccentSubtle else PlacePrepColors.SurfaceInteractive)
                                    .border(
                                        1.dp,
                                        if (selected) PlacePrepColors.AccentBorder else PlacePrepColors.BorderSubtle,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable { selectedPresetMinutes = mins }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) PlacePrepColors.TextPrimary else PlacePrepColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryOutlineButton(
                        text = "Start ${selectedPresetMinutes}-Min AI Focus Sprint",
                        onClick = { onStartFocusPreset(selectedPresetMinutes) },
                        enabled = !state.isBehavioralBusy,
                        icon = Icons.Outlined.Timer,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 6. Quick Module Shortcuts (Mentor, Coding/SQL, Launchpad, Interview)
        item(key = "quick_shortcuts") {
            SectionKicker(title = "QUICK LAUNCH")
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickShortcutTile(
                    icon = Icons.Outlined.Code,
                    label = "Coding & SQL",
                    onClick = { onNavigatePractice(PracticeSubTab.CodingLab) },
                    modifier = Modifier.weight(1f),
                )
                QuickShortcutTile(
                    icon = Icons.Outlined.RecordVoiceOver,
                    label = "Interview Sim",
                    onClick = { onNavigateTab(MobileTab.Interview) },
                    modifier = Modifier.weight(1f),
                )
                QuickShortcutTile(
                    icon = Icons.Outlined.WorkOutline,
                    label = "Launchpad",
                    onClick = { onNavigateTab(MobileTab.Launchpad) },
                    modifier = Modifier.weight(1f),
                )
                QuickShortcutTile(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "Mentor",
                    onClick = { onNavigateTab(MobileTab.Mentor) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 7. Today's Tasks
        item(key = "today_tasks_header") {
            SectionKicker(
                title = "TODAY'S EXECUTION",
                trailing = "$completedCount/${displayTasks.size} done • ${remainingMinutes}m left",
            )
        }

        if (displayTasks.isEmpty()) {
            item(key = "empty_today") {
                TactileSurfaceCard {
                    Text("No tasks scheduled for today", color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Add a task or generate a preparation roadmap in My Plan.", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryOutlineButton("Open Tasks", onClick = { onNavigateTab(MobileTab.Tasks) }, modifier = Modifier.weight(1f))
                        SecondaryOutlineButton("My Plan", onClick = { onNavigateTab(MobileTab.Architect) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(displayTasks.take(6), key = { it.id }) { task ->
                val done = task.status.equals("completed", true)
                TactileSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (done) PlacePrepColors.SuccessSubtle else PlacePrepColors.SurfaceInteractive)
                                .border(1.dp, if (done) PlacePrepColors.Success else PlacePrepColors.BorderProminent, CircleShape)
                                .clickable { onToggleTask(task) },
                        ) {
                            if (done) {
                                Icon(Icons.Outlined.Check, contentDescription = "Completed", tint = PlacePrepColors.Success, modifier = Modifier.size(18.dp))
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                color = if (done) PlacePrepColors.TextMuted else PlacePrepColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${task.category.uppercase()} • ${task.estimatedMinutes}m • ${task.priority}",
                                color = PlacePrepColors.TextMuted,
                                fontSize = 11.sp,
                            )
                        }

                        if (!done) {
                            IconButton(
                                onClick = { onStartFocusForTask(task) },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(Icons.Outlined.PlayCircle, contentDescription = "Start Focus", tint = PlacePrepColors.AccentSoft)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickShortcutTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PlacePrepColors.Surface)
            .border(1.dp, PlacePrepColors.BorderSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = PlacePrepColors.AccentSoft, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(5.dp))
        Text(label, color = PlacePrepColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
