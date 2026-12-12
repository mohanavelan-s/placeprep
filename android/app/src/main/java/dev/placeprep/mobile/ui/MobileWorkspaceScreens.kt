package dev.placeprep.mobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.AssessmentOverview
import dev.placeprep.mobile.data.AssessmentSessionData
import dev.placeprep.mobile.data.MobileUser
import dev.placeprep.mobile.data.PendingBaselineSummary
import dev.placeprep.mobile.data.PrepPlan
import dev.placeprep.mobile.data.ProgressSummary
import dev.placeprep.mobile.data.TaskItem
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val WorkspaceCanvas = Color(0xFF09090B)
private val WorkspaceSurface = Color(0xFF121215)
private val WorkspaceSurfaceInteractive = Color(0xFF1A1A1F)
private val WorkspaceBone = Color(0xFFF3EBDD)
private val WorkspaceBoneDark = Color(0xFF09090B)
private val WorkspaceBoneMuted = Color(0xFF52525B)
private val WorkspaceTextPrimary = Color(0xFFF3EBDD)
private val WorkspaceTextSecondary = Color(0xFFA1A1AA)
private val WorkspaceTextMuted = Color(0xFF71717A)
private val WorkspaceCrimson = Color(0xFFE11D48)
private val WorkspaceCrimsonDark = Color(0xFFBE123C)
private val WorkspaceBorder = Color(0x14FFFFFF)
private val WorkspaceBorderStrong = Color(0x26FFFFFF)
private val WorkspaceSuccess = Color(0xFF34D399)
private val WorkspaceWarning = Color(0xFFFBBF24)

private fun timeOfDayGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

private fun priorityRank(priority: String): Int = when (priority.lowercase(Locale.ROOT)) {
    "high" -> 0
    "medium" -> 1
    else -> 2
}

private fun pickNextPendingTask(tasks: List<TaskItem>): TaskItem? {
    return tasks
        .filter { !it.status.equals("completed", ignoreCase = true) }
        .minByOrNull { priorityRank(it.priority) }
}

private fun formatDurationMinutes(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val hours = minutes / 60
    val rem = minutes % 60
    return when {
        hours > 0 && rem > 0 -> "${hours}h ${rem}m"
        hours > 0 -> "${hours}h"
        else -> "${rem}m"
    }
}

// ==============================================================================
// TODAY SCREEN — REMAINING WORK, NEXT ACTION & ACTIVE PLAN SUMMARY
// ==============================================================================
@Composable
fun MobileTodayScreen(
    state: PlacePrepUiState,
    onToggleTask: (TaskItem) -> Unit,
    onCreateTask: (String, String?, String, String, Int, String) -> Unit,
    onStartFocusForTask: (TaskItem) -> Unit,
    onEndPowerPocket: () -> Unit,
    onNavigateTasks: () -> Unit,
    onNavigatePlan: () -> Unit,
    onNavigateMentor: () -> Unit,
    onStartBaselineAssessment: () -> Unit,
) {
    if (state.isLoading && state.tasks.isEmpty() && state.progress == null) {
        DashboardSkeletonView()
        return
    }

    val haptic = LocalHapticFeedback.current
    var showCreateDialog by remember { mutableStateOf(false) }

    val agendaSource = if (state.todayTasks.isNotEmpty()) state.todayTasks else state.tasks
    val remainingTasks = remember(agendaSource) {
        agendaSource
            .filter { !it.status.equals("completed", ignoreCase = true) }
            .sortedBy { priorityRank(it.priority) }
    }
    val completedCount = agendaSource.count { it.status.equals("completed", ignoreCase = true) }
    val totalCount = agendaSource.size
    val remainingMinutes = remainingTasks.sumOf { it.estimatedMinutes }
    val nextTask = pickNextPendingTask(agendaSource)
    val firstName = state.user?.name?.trim()?.split(" ")?.firstOrNull().orEmpty()
    val hasPendingBaseline = state.pendingBaseline?.hasPending == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Personalized Greeting + Role
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (firstName.isNotEmpty()) "${timeOfDayGreeting()}, $firstName" else timeOfDayGreeting(),
                color = WorkspaceTextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            )
            Text(
                text = state.user?.targetRole?.takeIf { it.isNotBlank() }
                    ?: state.prepPlan?.targetRole?.takeIf { it.isNotBlank() }
                    ?: "Daily execution & plan focus",
                color = WorkspaceTextSecondary,
                fontSize = 13.sp,
            )
        }

        // Remaining Work Overview Card
        Surface(
            color = WorkspaceBone,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TODAY'S REMAINING WORK",
                        color = WorkspaceBoneMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    if (state.progress != null) {
                        Text(
                            text = "Readiness ${state.progress.readinessScore.roundToInt()}%",
                            color = WorkspaceCrimson,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (totalCount == 0) {
                                "No tasks queued"
                            } else if (remainingTasks.isEmpty()) {
                                "All done for today"
                            } else {
                                "${remainingTasks.size} remaining"
                            },
                            color = WorkspaceBoneDark,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.8).sp,
                        )
                        Text(
                            text = if (remainingTasks.isNotEmpty()) {
                                "${formatDurationMinutes(remainingMinutes)} focus left • $completedCount of $totalCount done"
                            } else if (totalCount > 0) {
                                "$completedCount of $totalCount tasks completed"
                            } else {
                                "Add a task or generate your plan to get started"
                            },
                            color = WorkspaceBoneMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                if (totalCount > 0) {
                    val ratio = completedCount.toFloat() / totalCount.toFloat()
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (remainingTasks.isEmpty()) Color(0xFF059669) else WorkspaceCrimson,
                        trackColor = Color(0x1F09090B),
                    )
                }
            }
        }

        // Active Focus Sprint Banner (if running)
        if (state.activePowerPocket != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(WorkspaceCrimson, WorkspaceCrimsonDark)))
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "FOCUS SPRINT ACTIVE",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = state.activePowerPocket.title ?: "Deep Focus Session",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .clickable { onEndPowerPocket() }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Finish",
                            color = WorkspaceBoneDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Next Task to Do Right Now
        if (nextTask != null) {
            Surface(
                color = WorkspaceSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, WorkspaceBorderStrong),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "NEXT UP TO DO",
                            color = WorkspaceCrimson,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        )
                        HourlyTag(
                            text = "${nextTask.category.uppercase(Locale.ROOT)} • ${nextTask.estimatedMinutes}m",
                            color = WorkspaceTextSecondary,
                        )
                    }

                    Text(
                        text = nextTask.title,
                        color = WorkspaceTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 22.sp,
                    )

                    if (!nextTask.description.isNullOrBlank()) {
                        Text(
                            text = nextTask.description,
                            color = WorkspaceTextSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(WorkspaceCrimson)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleTask(nextTask)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Mark Done",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (state.activePowerPocket == null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(WorkspaceSurfaceInteractive)
                                    .border(1.dp, WorkspaceBorderStrong, RoundedCornerShape(999.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onStartFocusForTask(nextTask)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        tint = WorkspaceTextPrimary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        text = "Start Focus",
                                        color = WorkspaceTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Remaining Tasks Checklist
        Surface(
            color = WorkspaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, WorkspaceBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "REMAINING TASKS",
                        color = WorkspaceTextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = "Manage all →",
                        color = WorkspaceCrimson,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onNavigateTasks() },
                    )
                }

                if (remainingTasks.isEmpty()) {
                    Text(
                        text = if (totalCount > 0) {
                            "You finished every scheduled task for today."
                        } else {
                            "No tasks yet. Add a task or build your plan to schedule your day."
                        },
                        color = WorkspaceTextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                } else {
                    remainingTasks.take(5).forEachIndexed { idx, task ->
                        CompactRemainingTaskRow(
                            task = task,
                            onToggle = { onToggleTask(task) },
                            onOpenTasks = onNavigateTasks,
                        )
                        if (idx < remainingTasks.take(5).lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = WorkspaceBorder)
                        }
                    }
                    if (remainingTasks.size > 5) {
                        Text(
                            text = "+ ${remainingTasks.size - 5} more remaining in Tasks",
                            color = WorkspaceTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable { onNavigateTasks() }
                                .padding(top = 4.dp),
                        )
                    }
                }
            }
        }

        // Active Preparation Plan Summary
        Surface(
            color = WorkspaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, WorkspaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigatePlan() },
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ACTIVE PLAN",
                        color = WorkspaceTextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "Open Plan",
                        tint = WorkspaceTextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }

                if (state.prepPlan != null) {
                    val plan = state.prepPlan
                    Text(
                        text = plan.title?.takeIf { it.isNotBlank() }
                            ?: "${plan.targetRole ?: "Preparation"} Roadmap",
                        color = WorkspaceTextPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val metaParts = listOfNotNull(
                        plan.companyName?.takeIf { it.isNotBlank() },
                        plan.roadmap.takeIf { it.isNotEmpty() }?.let { "${it.size} weeks" },
                        plan.timePerDay?.takeIf { it > 0 }?.let { "${it.toInt()}m/day" },
                    )
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" • "),
                            color = WorkspaceTextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                } else {
                    Text(
                        text = "Create your preparation plan",
                        color = WorkspaceTextPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Pick your target role, company track, timeline, and daily study time.",
                        color = WorkspaceTextSecondary,
                        fontSize = 12.5.sp,
                    )
                }

                if (hasPendingBaseline) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WorkspaceCrimson.copy(alpha = 0.14f))
                            .border(1.dp, WorkspaceCrimson.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .clickable { onStartBaselineAssessment() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Baseline check ready — complete it to tune your plan →",
                            color = WorkspaceTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Quick Mobile Actions: Add Task + Ask Mentor
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(WorkspaceSurface)
                    .border(1.dp, WorkspaceBorderStrong, RoundedCornerShape(14.dp))
                    .clickable { showCreateDialog = true },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = WorkspaceCrimson,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "Add Task",
                        color = WorkspaceTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(WorkspaceSurface)
                    .border(1.dp, WorkspaceBorderStrong, RoundedCornerShape(14.dp))
                    .clickable { onNavigateMentor() },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = WorkspaceCrimson,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Ask Mentor",
                        color = WorkspaceTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }

    if (showCreateDialog) {
        MobileTaskEditorDialog(
            initialTask = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, cat, prio, mins ->
                onCreateTask(title, desc, cat, prio, mins, "medium")
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun CompactRemainingTaskRow(
    task: TaskItem,
    onToggle: () -> Unit,
    onOpenTasks: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenTasks() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(WorkspaceSurfaceInteractive)
                .border(1.dp, WorkspaceBorderStrong, RoundedCornerShape(6.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                },
            contentAlignment = Alignment.Center,
        ) {}

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = task.title,
                color = WorkspaceTextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${task.category.uppercase(Locale.ROOT)} • ${task.estimatedMinutes}m • ${task.priority.uppercase(Locale.ROOT)}",
                color = WorkspaceTextMuted,
                fontSize = 11.sp,
            )
        }
    }
}

// ==============================================================================
// TASKS SCREEN — ORGANIZE, REVIEW REMAINING, EDIT, FOCUS & COMPLETE
// ==============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileTasksScreen(
    tasks: List<TaskItem>,
    isLoading: Boolean,
    onToggleTask: (TaskItem) -> Unit,
    onCreateTask: (String, String?, String, String, Int, String) -> Unit,
    onUpdateTask: (String, String, String?, String, String, Int) -> Unit,
    onDeleteTask: (String) -> Unit,
    onStartFocusForTask: (TaskItem) -> Unit,
    onAskMentorAboutTask: (TaskItem) -> Unit,
) {
    if (isLoading && tasks.isEmpty()) {
        TasksSkeletonView()
        return
    }

    val haptic = LocalHapticFeedback.current
    var statusFilterIndex by remember { mutableIntStateOf(0) } // 0 = Remaining, 1 = Completed, 2 = All
    var categoryFilterIndex by remember { mutableIntStateOf(0) } // 0 = All, 1 = DSA, 2 = Core CS, 3 = Aptitude
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedTaskForSheet by remember { mutableStateOf<TaskItem?>(null) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var deletingTask by remember { mutableStateOf<TaskItem?>(null) }

    val categoryFiltered = remember(tasks, categoryFilterIndex) {
        tasks.filter { task ->
            when (categoryFilterIndex) {
                1 -> task.category.equals("dsa", ignoreCase = true)
                2 -> task.category.equals("core", ignoreCase = true) || task.category.contains("cs", ignoreCase = true) || task.category.contains("system", ignoreCase = true)
                3 -> task.category.equals("aptitude", ignoreCase = true)
                else -> true
            }
        }
    }

    val pendingInCategory = categoryFiltered.filter { !it.status.equals("completed", ignoreCase = true) }
    val completedInCategory = categoryFiltered.filter { it.status.equals("completed", ignoreCase = true) }

    val visibleTasks = remember(categoryFiltered, statusFilterIndex) {
        val list = when (statusFilterIndex) {
            0 -> categoryFiltered.filter { !it.status.equals("completed", ignoreCase = true) }
            1 -> categoryFiltered.filter { it.status.equals("completed", ignoreCase = true) }
            else -> categoryFiltered
        }
        list.sortedWith(
            compareBy<TaskItem> { it.status.equals("completed", ignoreCase = true) }
                .thenBy { priorityRank(it.priority) }
        )
    }

    val remainingMinutes = pendingInCategory.sumOf { it.estimatedMinutes }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Screen Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Tasks",
                    color = WorkspaceTextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "${pendingInCategory.size} remaining • ${formatDurationMinutes(remainingMinutes)} left",
                    color = WorkspaceTextSecondary,
                    fontSize = 12.5.sp,
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(WorkspaceCrimson)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showCreateDialog = true
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "New Task",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Primary Status Tabs: Remaining (default) / Completed / All
        BentoSegmentedFilter(
            options = listOf(
                "Remaining (${pendingInCategory.size})",
                "Done (${completedInCategory.size})",
                "All (${categoryFiltered.size})",
            ),
            selectedIndex = statusFilterIndex,
            onSelect = { statusFilterIndex = it },
        )

        // Secondary Category Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All Topics", "DSA", "Core CS", "Aptitude").forEachIndexed { idx, label ->
                val selected = categoryFilterIndex == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) WorkspaceBone else WorkspaceSurface)
                        .border(
                            1.dp,
                            if (selected) WorkspaceBone else WorkspaceBorder,
                            RoundedCornerShape(999.dp),
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            categoryFilterIndex = idx
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = label,
                        color = if (selected) WorkspaceBoneDark else WorkspaceTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Task List
        if (visibleTasks.isEmpty()) {
            Surface(
                color = WorkspaceSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, WorkspaceBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TaskAlt,
                        contentDescription = null,
                        tint = if (statusFilterIndex == 0 && completedInCategory.isNotEmpty()) WorkspaceSuccess else WorkspaceTextMuted,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = when {
                            statusFilterIndex == 0 && completedInCategory.isNotEmpty() -> "No remaining tasks here"
                            statusFilterIndex == 1 -> "No completed tasks yet"
                            else -> "No tasks added yet"
                        },
                        color = WorkspaceTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (statusFilterIndex == 0) {
                            "Tap + New Task to schedule your next study item, or check My Plan."
                        } else {
                            "Switch back to Remaining to work on your active queue."
                        },
                        color = WorkspaceTextSecondary,
                        fontSize = 12.5.sp,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleTasks.forEach { task ->
                    val isCompleted = task.status.equals("completed", ignoreCase = true)
                    Surface(
                        color = WorkspaceSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            if (!isCompleted && task.priority.equals("high", ignoreCase = true)) {
                                WorkspaceCrimson.copy(alpha = 0.28f)
                            } else {
                                WorkspaceBorder
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTaskForSheet = task },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // 1-tap complete toggle
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isCompleted) WorkspaceCrimson else WorkspaceSurfaceInteractive)
                                    .border(
                                        1.dp,
                                        if (isCompleted) WorkspaceCrimson else WorkspaceBorderStrong,
                                        RoundedCornerShape(7.dp),
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleTask(task)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isCompleted) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Completed",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = task.title,
                                    color = if (isCompleted) WorkspaceTextMuted else WorkspaceTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                )
                                Text(
                                    text = "${task.category.uppercase(Locale.ROOT)} • ${task.estimatedMinutes}m" +
                                        if (!task.description.isNullOrBlank()) " • ${task.description}" else "",
                                    color = WorkspaceTextSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            val priorityLabel = if (isCompleted) "DONE" else task.priority.uppercase(Locale.ROOT)
                            val priorityColor = when {
                                isCompleted -> WorkspaceSuccess
                                task.priority.equals("high", ignoreCase = true) -> WorkspaceCrimson
                                task.priority.equals("medium", ignoreCase = true) -> WorkspaceWarning
                                else -> WorkspaceTextSecondary
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(priorityColor.copy(alpha = 0.14f))
                                    .border(1.dp, priorityColor.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = priorityLabel,
                                    color = priorityColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }

    // Task Details & Organization Bottom Sheet
    selectedTaskForSheet?.let { task ->
        val isCompleted = task.status.equals("completed", ignoreCase = true)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedTaskForSheet = null },
            sheetState = sheetState,
            containerColor = WorkspaceSurface,
            contentColor = WorkspaceTextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HourlyTag(text = task.category.uppercase(Locale.ROOT), color = WorkspaceCrimson)
                    HourlyTag(text = "${task.estimatedMinutes} MIN", color = WorkspaceTextSecondary)
                    HourlyTag(text = task.priority.uppercase(Locale.ROOT), color = WorkspaceTextSecondary)
                }

                Text(
                    text = task.title,
                    color = WorkspaceTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )

                if (!task.description.isNullOrBlank()) {
                    Text(
                        text = task.description,
                        color = WorkspaceTextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = WorkspaceBorder)

                HourlyButton(
                    text = if (isCompleted) "Reopen Task" else "Mark Completed",
                    onClick = {
                        onToggleTask(task)
                        selectedTaskForSheet = null
                    },
                    icon = Icons.Outlined.Check,
                    isPrimary = !isCompleted,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!isCompleted) {
                    HourlyButton(
                        text = "Start Focus Sprint",
                        onClick = {
                            onStartFocusForTask(task)
                            selectedTaskForSheet = null
                        },
                        icon = Icons.Outlined.PlayArrow,
                        isPrimary = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HourlyButton(
                        text = "Edit",
                        onClick = {
                            editingTask = task
                            selectedTaskForSheet = null
                        },
                        icon = Icons.Outlined.Edit,
                        isPrimary = false,
                        modifier = Modifier.weight(1f),
                    )
                    HourlyButton(
                        text = "Ask Mentor",
                        onClick = {
                            onAskMentorAboutTask(task)
                            selectedTaskForSheet = null
                        },
                        icon = Icons.Outlined.Forum,
                        isPrimary = false,
                        modifier = Modifier.weight(1f),
                    )
                }

                HourlyButton(
                    text = "Delete Task",
                    onClick = {
                        deletingTask = task
                        selectedTaskForSheet = null
                    },
                    icon = Icons.Outlined.DeleteOutline,
                    isPrimary = false,
                    isDestructive = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showCreateDialog) {
        MobileTaskEditorDialog(
            initialTask = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, cat, prio, mins ->
                onCreateTask(title, desc, cat, prio, mins, "medium")
                showCreateDialog = false
            },
        )
    }

    editingTask?.let { task ->
        MobileTaskEditorDialog(
            initialTask = task,
            onDismiss = { editingTask = null },
            onSave = { title, desc, cat, prio, mins ->
                onUpdateTask(task.id, title, desc, cat, prio, mins)
                editingTask = null
            },
        )
    }

    deletingTask?.let { task ->
        AlertDialog(
            onDismissRequest = { deletingTask = null },
            containerColor = WorkspaceSurface,
            title = {
                Text(
                    text = "Delete task?",
                    color = WorkspaceTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Remove \"${task.title}\" from your schedule?",
                    color = WorkspaceTextSecondary,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                HourlyButton(
                    text = "Delete",
                    onClick = {
                        onDeleteTask(task.id)
                        deletingTask = null
                    },
                    isDestructive = true,
                )
            },
            dismissButton = {
                HourlyButton(
                    text = "Cancel",
                    onClick = { deletingTask = null },
                    isPrimary = false,
                )
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobileTaskEditorDialog(
    initialTask: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String?, category: String, priority: String, minutes: Int) -> Unit,
) {
    var title by remember(initialTask) { mutableStateOf(initialTask?.title ?: "") }
    var notes by remember(initialTask) { mutableStateOf(initialTask?.description ?: "") }
    var category by remember(initialTask) {
        mutableStateOf(initialTask?.category?.lowercase(Locale.ROOT) ?: "dsa")
    }
    var priority by remember(initialTask) {
        mutableStateOf(initialTask?.priority?.lowercase(Locale.ROOT) ?: "high")
    }
    var minutes by remember(initialTask) { mutableIntStateOf(initialTask?.estimatedMinutes ?: 30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WorkspaceSurface,
        title = {
            Text(
                text = if (initialTask == null) "New Task" else "Edit Task",
                color = WorkspaceTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HourlyTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Task Title",
                    placeholder = "Revise Sliding Window patterns",
                )

                HourlyTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Notes (Optional)",
                    placeholder = "Focus on edge cases and time complexity",
                    singleLine = false,
                )

                Text("Category", color = WorkspaceTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                BentoSegmentedFilter(
                    options = listOf("DSA", "Core CS", "Aptitude"),
                    selectedIndex = when (category) {
                        "core" -> 1
                        "aptitude" -> 2
                        else -> 0
                    },
                    onSelect = { idx ->
                        category = when (idx) {
                            1 -> "core"
                            2 -> "aptitude"
                            else -> "dsa"
                        }
                    },
                )

                Text("Priority", color = WorkspaceTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                BentoSegmentedFilter(
                    options = listOf("High", "Medium", "Low"),
                    selectedIndex = when (priority) {
                        "medium" -> 1
                        "low" -> 2
                        else -> 0
                    },
                    onSelect = { idx ->
                        priority = when (idx) {
                            1 -> "medium"
                            2 -> "low"
                            else -> "high"
                        }
                    },
                )

                Text("Estimated Time", color = WorkspaceTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        val selected = minutes == m
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) WorkspaceCrimson else WorkspaceCanvas)
                                .border(
                                    1.dp,
                                    if (selected) WorkspaceCrimson else WorkspaceBorderStrong,
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { minutes = m }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "${m}m",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            HourlyButton(
                text = if (initialTask == null) "Add Task" else "Save",
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            notes.trim().ifEmpty { null },
                            category,
                            priority,
                            minutes,
                        )
                    }
                },
                enabled = title.isNotBlank(),
            )
        },
        dismissButton = {
            HourlyButton(
                text = "Cancel",
                onClick = onDismiss,
                isPrimary = false,
            )
        },
    )
}

// ==============================================================================
// MY PLAN SCREEN — CREATE PLAN, TRACK ROADMAP & SCHEDULE DAILY ITEMS
// ==============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MobilePlanScreen(
    plan: PrepPlan?,
    pendingBaseline: PendingBaselineSummary?,
    isLoading: Boolean,
    onGeneratePlan: (targetRole: String, companyKey: String, customCompanyName: String, durationMonths: Int, timePerDay: Int) -> Unit,
    onAddPlanItemToTasks: (String, String?, String, String, Int, String) -> Unit,
    onStartBaselineAssessment: () -> Unit,
    planHistory: List<PrepPlan> = emptyList(),
    onActivatePlan: (String) -> Unit = {},
    onRenamePlan: (String, String) -> Unit = { _, _ -> },
    onDeletePlan: (String) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    var showCreatePlanDialog by remember { mutableStateOf(false) }
    var expandedWeek by remember(plan?.id) { mutableIntStateOf(plan?.roadmap?.firstOrNull()?.week ?: 1) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "My Plan",
                    color = WorkspaceTextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = if (plan != null) "Personalized study roadmap" else "Build your weekly roadmap",
                    color = WorkspaceTextSecondary,
                    fontSize = 12.5.sp,
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(WorkspaceCrimson)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showCreatePlanDialog = true
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (plan == null) "Create Plan" else "New Plan",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        if (pendingBaseline?.hasPending == true) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WorkspaceCrimson.copy(alpha = 0.14f))
                    .border(1.dp, WorkspaceCrimson.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .clickable { onStartBaselineAssessment() }
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "DIAGNOSTIC CHECK READY",
                            color = WorkspaceCrimson,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = "Take your quick baseline assessment to adapt this roadmap to your weak spots.",
                            color = WorkspaceTextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "Start baseline",
                        tint = WorkspaceTextPrimary,
                    )
                }
            }
        }

        if (plan == null) {
            Surface(
                color = WorkspaceBone,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "PREP ARCHITECT",
                        color = WorkspaceCrimson,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = "Generate your placement preparation plan.",
                        color = WorkspaceBoneDark,
                        fontSize = 22.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Choose your target role, company focus, timeline in months, and daily study budget. We'll build a week-by-week plan and daily tasks you can execute right here.",
                        color = WorkspaceBoneMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    HourlyButton(
                        text = if (isLoading) "Generating Plan..." else "Create Preparation Plan",
                        onClick = { showCreatePlanDialog = true },
                        icon = Icons.Outlined.Map,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            // Active Plan Overview Card
            Surface(
                color = WorkspaceBone,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "ACTIVE ROADMAP",
                        color = WorkspaceCrimson,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = plan.title?.takeIf { it.isNotBlank() }
                            ?: "${plan.targetRole ?: "Placement"} Track",
                        color = WorkspaceBoneDark,
                        fontSize = 21.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Black,
                    )
                    val summaryParts = listOfNotNull(
                        plan.companyName?.takeIf { it.isNotBlank() },
                        plan.durationMonths?.let { "$it mo" },
                        plan.timePerDay?.takeIf { it > 0 }?.let { "${it.toInt()} min/day" },
                        "${plan.roadmap.size} weeks",
                    )
                    Text(
                        text = summaryParts.joinToString(" • "),
                        color = WorkspaceBoneMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!plan.coachLine.isNullOrBlank()) {
                        Text(
                            text = plan.coachLine,
                            color = WorkspaceBoneDark.copy(alpha = 0.8f),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            // Full Target Topics (no hidden take(6) slice!)
            if (plan.targetTopics.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TARGET FOCUS TOPICS (${plan.targetTopics.size})",
                        color = WorkspaceTextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        plan.targetTopics.forEach { topic ->
                            HourlyTag(text = topic, color = WorkspaceTextPrimary)
                        }
                    }
                }
            }

            // Expandable Weekly Milestones
            if (plan.roadmap.isNotEmpty()) {
                Text(
                    text = "WEEKLY MILESTONES",
                    color = WorkspaceTextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    plan.roadmap.forEach { week ->
                        val isExpanded = expandedWeek == week.week
                        Surface(
                            color = WorkspaceSurface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isExpanded) WorkspaceCrimson.copy(alpha = 0.45f) else WorkspaceBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedWeek = if (isExpanded) -1 else week.week
                                },
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Week ${week.week}",
                                            color = WorkspaceCrimson,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = week.title,
                                            color = WorkspaceTextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        HourlyTag(
                                            text = "${week.estimatedHours.toInt()}h",
                                            color = WorkspaceTextSecondary,
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = null,
                                            tint = WorkspaceTextSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (week.focusTopics.isNotEmpty()) {
                                    Text(
                                        text = week.focusTopics.joinToString(" • "),
                                        color = WorkspaceTextSecondary,
                                        fontSize = 12.sp,
                                    )
                                }

                                AnimatedVisibility(visible = isExpanded && week.goals.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier.padding(top = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        HorizontalDivider(thickness = 1.dp, color = WorkspaceBorder)
                                        week.goals.forEach { goal ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.Top,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(top = 6.dp)
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(WorkspaceCrimson)
                                                )
                                                Text(
                                                    text = goal,
                                                    color = WorkspaceTextPrimary.copy(alpha = 0.9f),
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 18.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Daily Plan Schedule Items with 1-tap Add to Tasks
            if (plan.tasks.isNotEmpty()) {
                Text(
                    text = "SUGGESTED DAILY SCHEDULE",
                    color = WorkspaceTextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    plan.tasks.forEach { day ->
                        Surface(
                            color = WorkspaceSurface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, WorkspaceBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${day.day}: ${day.theme}",
                                        color = WorkspaceTextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    HourlyTag(
                                        text = "${day.totalEstimatedMinutes}m",
                                        color = WorkspaceTextSecondary,
                                    )
                                }

                                day.items.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(WorkspaceCanvas)
                                            .border(1.dp, WorkspaceBorder, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = item.title,
                                                color = WorkspaceTextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "${item.type.uppercase(Locale.ROOT)} • ${item.estimatedMinutes}m • ${item.difficulty}",
                                                color = WorkspaceTextMuted,
                                                fontSize = 11.sp,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(WorkspaceCrimson.copy(alpha = 0.16f))
                                                .border(1.dp, WorkspaceCrimson.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val normalizedCategory = when (item.type.lowercase(Locale.ROOT)) {
                                                        "core", "sql", "dbms", "os", "cn", "oop" -> "core"
                                                        "aptitude", "quant", "logical" -> "aptitude"
                                                        else -> "dsa"
                                                    }
                                                    onAddPlanItemToTasks(
                                                        item.title,
                                                        item.summary,
                                                        normalizedCategory,
                                                        "medium",
                                                        item.estimatedMinutes,
                                                        item.difficulty.lowercase(Locale.ROOT),
                                                    )
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = "+ Task",
                                                color = WorkspaceCrimson,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (planHistory.isNotEmpty()) {
            dev.placeprep.mobile.ui.features.plan.PlanHistorySection(
                plans = planHistory,
                activePlanId = plan?.id,
                isBusy = isLoading,
                onActivatePlan = onActivatePlan,
                onRenamePlan = onRenamePlan,
                onDeletePlan = onDeletePlan,
            )
        }

        Spacer(modifier = Modifier.height(84.dp))
    }

    if (showCreatePlanDialog) {
        MobilePlanBuilderDialog(
            initialRole = plan?.targetRole ?: "Backend Engineer",
            isSubmitting = isLoading,
            onDismiss = { showCreatePlanDialog = false },
            onGenerate = { role, companyKey, companyName, months, minsPerDay ->
                onGeneratePlan(role, companyKey, companyName, months, minsPerDay)
                showCreatePlanDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobilePlanBuilderDialog(
    initialRole: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (String, String, String, Int, Int) -> Unit,
) {
    var targetRole by remember { mutableStateOf(initialRole.ifBlank { "Backend Engineer" }) }
    val companyPresets = listOf(
        "google" to "Google",
        "microsoft" to "Microsoft",
        "amazon" to "Amazon",
        "standard_sde" to "Standard SDE",
        "custom" to "Custom",
    )
    var selectedCompanyKey by remember { mutableStateOf("google") }
    var customCompany by remember { mutableStateOf("") }
    var durationMonths by remember { mutableIntStateOf(3) }
    var timePerDayMinutes by remember { mutableIntStateOf(120) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WorkspaceSurface,
        title = {
            Text(
                text = "Create Preparation Plan",
                color = WorkspaceTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HourlyTextField(
                    value = targetRole,
                    onValueChange = { targetRole = it },
                    label = "Target Role",
                    placeholder = "Backend Engineer",
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("Backend Engineer", "Software Engineer", "Full Stack", "Data Engineer").forEach { role ->
                        val selected = targetRole.equals(role, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) WorkspaceBone else WorkspaceCanvas)
                                .border(1.dp, WorkspaceBorder, RoundedCornerShape(999.dp))
                                .clickable { targetRole = role }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = role,
                                color = if (selected) WorkspaceBoneDark else WorkspaceTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                Text("Target Company Track", color = WorkspaceTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    companyPresets.forEach { (key, label) ->
                        val selected = selectedCompanyKey == key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) WorkspaceCrimson else WorkspaceCanvas)
                                .border(
                                    1.dp,
                                    if (selected) WorkspaceCrimson else WorkspaceBorderStrong,
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { selectedCompanyKey = key }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                if (selectedCompanyKey == "custom") {
                    HourlyTextField(
                        value = customCompany,
                        onValueChange = { customCompany = it },
                        label = "Company Name",
                        placeholder = "Flipkart, Atlassian, Goldman Sachs...",
                    )
                }

                Text("Timeline", color = WorkspaceTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1, 2, 3, 6).forEach { months ->
                        val selected = durationMonths == months
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) WorkspaceCrimson else WorkspaceCanvas)
                                .border(
                                    1.dp,
                                    if (selected) WorkspaceCrimson else WorkspaceBorderStrong,
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { durationMonths = months }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${months}m",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Text("Daily Study Time", color = WorkspaceTextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h", 180 to "3h").forEach { (mins, label) ->
                        val selected = timePerDayMinutes == mins
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) WorkspaceCrimson else WorkspaceCanvas)
                                .border(
                                    1.dp,
                                    if (selected) WorkspaceCrimson else WorkspaceBorderStrong,
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { timePerDayMinutes = mins }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val resolvedCompanyName = if (selectedCompanyKey == "custom") {
                customCompany.trim().ifEmpty { "Custom" }
            } else {
                companyPresets.first { it.first == selectedCompanyKey }.second
            }
            HourlyButton(
                text = if (isSubmitting) "Generating..." else "Generate Plan",
                onClick = {
                    onGenerate(
                        targetRole.trim().ifEmpty { "Software Engineer" },
                        selectedCompanyKey,
                        resolvedCompanyName,
                        durationMonths,
                        timePerDayMinutes,
                    )
                },
                enabled = !isSubmitting && targetRole.isNotBlank(),
            )
        },
        dismissButton = {
            HourlyButton(
                text = "Cancel",
                onClick = onDismiss,
                isPrimary = false,
            )
        },
    )
}

// ==============================================================================
// REAL PROGRESS SCREEN (NO HARDCODED SAMPLE NUMBERS)
// ==============================================================================
@Composable
fun MobileProgressScreen(
    progress: ProgressSummary?,
    tasks: List<TaskItem>,
    user: MobileUser?,
) {
    val completedCount = tasks.count { it.status.equals("completed", ignoreCase = true) }
    val pendingCount = tasks.count { !it.status.equals("completed", ignoreCase = true) }
    val readiness = progress?.readinessScore?.roundToInt() ?: 0
    val consistency = progress?.consistencyScore?.roundToInt() ?: 0
    val execution = progress?.executionRate?.roundToInt() ?: 0
    val streak = progress?.streak ?: 0
    val hoursLogged = progress?.totalHoursLogged ?: 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Progress",
            color = WorkspaceTextPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.padding(top = 4.dp),
        )

        Surface(
            color = WorkspaceBone,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "OVERALL READINESS",
                    color = WorkspaceBoneMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "$readiness%",
                    color = WorkspaceBoneDark,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.6).sp,
                )
                Text(
                    text = user?.targetRole?.takeIf { it.isNotBlank() }
                        ?: "Based on your completed tasks and study hours",
                    color = WorkspaceBoneMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = WorkspaceSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, WorkspaceBorder),
                modifier = Modifier.weight(1f),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "HOURS LOGGED",
                        color = WorkspaceTextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fh", hoursLogged),
                        color = WorkspaceTextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(WorkspaceCrimson, WorkspaceCrimsonDark)))
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ACTIVE STREAK",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "$streak d",
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        Surface(
            color = WorkspaceSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, WorkspaceBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                RealMetricBar("Execution Rate", execution, WorkspaceBone)
                RealMetricBar("Consistency", consistency, WorkspaceCrimson)
                HorizontalDivider(thickness = 1.dp, color = WorkspaceBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Completed tasks: $completedCount",
                        color = WorkspaceTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Remaining: $pendingCount",
                        color = WorkspaceTextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
private fun RealMetricBar(label: String, percent: Int, fillColor: Color) {
    val clamped = percent.coerceIn(0, 100)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, color = WorkspaceTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(text = "$clamped%", color = WorkspaceTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(WorkspaceCanvas),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(fillColor),
            )
        }
    }
}

// ==============================================================================
// REAL DIAGNOSTIC BASELINE ASSESSMENT SCREEN (NO MOCK DATA)
// ==============================================================================
@Composable
fun MobileBaselineAssessmentScreen(
    activeAssessment: AssessmentSessionData?,
    isAssessmentLoading: Boolean,
    onSubmitAssessment: (String, Map<String, String>) -> Unit,
    onApplyPlanUpdate: (String) -> Unit,
    onBackToPlan: () -> Unit,
) {
    var answers by remember(activeAssessment?.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var currentIndex by remember(activeAssessment?.id) { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Baseline Check",
                color = WorkspaceTextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = "Back to Plan",
                color = WorkspaceCrimson,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBackToPlan() },
            )
        }

        if (isAssessmentLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = WorkspaceCrimson)
            }
        } else if (activeAssessment == null) {
            Surface(
                color = WorkspaceSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, WorkspaceBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "No active diagnostic right now",
                        color = WorkspaceTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Create a plan in My Plan to unlock a tailored diagnostic check.",
                        color = WorkspaceTextSecondary,
                        fontSize = 13.sp,
                    )
                    HourlyButton(
                        text = "Open My Plan",
                        onClick = onBackToPlan,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else if (activeAssessment.status.equals("completed", ignoreCase = true)) {
            Surface(
                color = WorkspaceBone,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "BASELINE COMPLETED",
                        color = WorkspaceCrimson,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${activeAssessment.score?.roundToInt() ?: 0}%",
                        color = WorkspaceBoneDark,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                    )
                    if (activeAssessment.weakSpots.isNotEmpty()) {
                        Text(
                            text = "Focus areas: ${activeAssessment.weakSpots.joinToString(", ")}",
                            color = WorkspaceBoneMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    HourlyButton(
                        text = "Update My Plan with Results",
                        onClick = { onApplyPlanUpdate(activeAssessment.id) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            val questions = activeAssessment.questions
            val q = questions.getOrNull(currentIndex)
            if (q != null) {
                Surface(
                    color = WorkspaceBone,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "QUESTION ${currentIndex + 1} OF ${questions.size}",
                            color = WorkspaceCrimson,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = q.displayQuestion,
                            color = WorkspaceBoneDark,
                            fontSize = 17.sp,
                            lineHeight = 23.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                val selectedAnswer = answers[q.id]
                q.displayOptions.forEach { optText ->
                    val answerKey = q.resolveAnswerKey(optText)
                    val isSelected = selectedAnswer == answerKey
                    Surface(
                        color = if (isSelected) WorkspaceBone else WorkspaceSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (isSelected) WorkspaceBone else WorkspaceBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                answers = answers + (q.id to answerKey)
                            },
                    ) {
                        Text(
                            text = optText,
                            color = if (isSelected) WorkspaceBoneDark else WorkspaceTextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (currentIndex > 0) {
                        HourlyButton(
                            text = "Previous",
                            onClick = { currentIndex -= 1 },
                            isPrimary = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (currentIndex < questions.lastIndex) {
                        HourlyButton(
                            text = "Next",
                            onClick = { currentIndex += 1 },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        HourlyButton(
                            text = "Submit Baseline",
                            onClick = { onSubmitAssessment(activeAssessment.id, answers) },
                            enabled = answers.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}
