package dev.placeprep.mobile.ui.features.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.*
import dev.placeprep.mobile.ui.PlacePrepUiState
import dev.placeprep.mobile.ui.PracticeSubTab
import dev.placeprep.mobile.ui.components.*
import dev.placeprep.mobile.ui.theme.PlacePrepColors

@Composable
fun PracticeHubScreen(
    state: PlacePrepUiState,
    onSelectSubTab: (PracticeSubTab) -> Unit,
    onSubmitRevisionReview: (String, Int) -> Unit,
    onLoadAdaptiveDrill: (String?) -> Unit,
    onResolveCodingProblem: (String) -> Unit,
    onSelectCodingLanguage: (String) -> Unit,
    onUpdateCodingCode: (String) -> Unit,
    onRunCode: () -> Unit,
    onSubmitCode: () -> Unit,
    onGenerateAssessment: (String, String, Int) -> Unit,
    onConfirmStartAssessment: (String) -> Unit,
    onDismissPendingAssessment: () -> Unit,
    onSubmitAssessment: (String, Map<String, String>, Map<String, Any?>) -> Unit,
    onApplyPlanUpdate: (String) -> Unit,
    onCloseActiveAssessment: () -> Unit,
    isSqlProblem: (CodingProblemSummary?) -> Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
    ) {
        // Segmented sub-tab selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PlacePrepColors.Surface)
                .border(1.dp, PlacePrepColors.BorderSubtle, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                PracticeSubTab.Revision to "Revision (${state.revisionQueue?.dueTotal ?: 0})",
                PracticeSubTab.CodingLab to "Coding & SQL",
                PracticeSubTab.Assessments to "Assessments",
            ).forEach { (tab, label) ->
                val selected = state.practiceSubTab == tab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) PlacePrepColors.AccentSubtle else PlacePrepColors.Surface)
                        .border(1.dp, if (selected) PlacePrepColors.AccentBorder else PlacePrepColors.Surface, RoundedCornerShape(10.dp))
                        .clickable { onSelectSubTab(tab) }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = label,
                        color = if (selected) PlacePrepColors.TextPrimary else PlacePrepColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        when (state.practiceSubTab) {
            PracticeSubTab.Revision -> RevisionQueueView(
                state = state,
                onSubmitReview = onSubmitRevisionReview,
                onLoadAdaptiveDrill = onLoadAdaptiveDrill,
            )
            PracticeSubTab.CodingLab -> CodingAndSqlLabView(
                state = state,
                onResolveProblem = onResolveCodingProblem,
                onSelectLanguage = onSelectCodingLanguage,
                onUpdateCode = onUpdateCodingCode,
                onRunCode = onRunCode,
                onSubmitCode = onSubmitCode,
                isSqlProblem = isSqlProblem,
            )
            PracticeSubTab.Assessments -> AssessmentsView(
                state = state,
                onGenerateAssessment = onGenerateAssessment,
                onConfirmStartAssessment = onConfirmStartAssessment,
                onDismissPendingAssessment = onDismissPendingAssessment,
                onSubmitAssessment = onSubmitAssessment,
                onApplyPlanUpdate = onApplyPlanUpdate,
                onCloseActiveAssessment = onCloseActiveAssessment,
            )
        }
    }
}

@Composable
private fun RevisionQueueView(
    state: PlacePrepUiState,
    onSubmitReview: (String, Int) -> Unit,
    onLoadAdaptiveDrill: (String?) -> Unit,
) {
    val queue = state.revisionQueue
    val adaptive = state.adaptivePractice

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "adaptive_drill_header") {
            TactileSurfaceCard(highlighted = true) {
                SectionKicker(
                    title = "ADAPTIVE PRACTICE ENGINE",
                    trailing = adaptive?.recommendedDifficulty?.uppercase() ?: "CALIBRATING",
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = adaptive?.skill?.skillName ?: "Generate a targeted concept drill",
                    color = PlacePrepColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (adaptive?.practiceDrill != null) {
                    Text(adaptive.practiceDrill.prompt, color = PlacePrepColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    adaptive.practiceDrill.hint?.let { hint ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Hint: $hint", color = PlacePrepColors.Warning, fontSize = 12.sp)
                    }
                    if (adaptive.aiGenerated) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("AI-tailored drill at ${adaptive.recommendedDifficulty} difficulty", color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                    }
                } else {
                    Text(
                        text = "Difficulty automatically steps up when mastery crosses 78% across repetitions, or steps down after repeated mistakes.",
                        color = PlacePrepColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryOutlineButton(
                    text = if (state.isIntelligenceLoading) "Generating Drill..." else "Fetch Next Adaptive Drill",
                    onClick = { onLoadAdaptiveDrill(null) },
                    enabled = !state.isIntelligenceLoading,
                    icon = Icons.Outlined.AutoFixHigh,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        val allItems = buildList {
            queue?.overdue?.forEach { add("Overdue" to it) }
            queue?.due?.forEach { add("Due Now" to it) }
            queue?.reinforcement?.forEach { add("Reinforce" to it) }
            queue?.recentlyMastered?.forEach { add("Mastered" to it) }
        }

        item(key = "revision_queue_kicker") {
            SectionKicker(
                title = "SPACED REPETITION QUEUE",
                trailing = "${queue?.dueTotal ?: 0} due now",
            )
        }

        if (allItems.isEmpty()) {
            item(key = "empty_revision") {
                TactileSurfaceCard {
                    Text("No concepts queued yet", color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Complete an assessment, coding submission, or mock interview turn to populate your SM-2 revision intervals.",
                        color = PlacePrepColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        } else {
            items(allItems, key = { (bucket, node) -> "$bucket:${node.skillKey}" }) { (bucket, node) ->
                TactileSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(node.skillName, color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "$bucket • ${node.masteryScore.toInt()}% mastery • ${node.difficultyLevel} • ${node.evidenceCount} checks",
                                color = PlacePrepColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (node.recurringMistakes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Watch out: ${node.recurringMistakes.first()}", color = PlacePrepColors.Warning, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ReviewScorePill("Forgot (1)", PlacePrepColors.Danger, Modifier.weight(1f)) { onSubmitReview(node.skillKey, 1) }
                        ReviewScorePill("Hard (3)", PlacePrepColors.Warning, Modifier.weight(1f)) { onSubmitReview(node.skillKey, 3) }
                        ReviewScorePill("Solid (5)", PlacePrepColors.Success, Modifier.weight(1f)) { onSubmitReview(node.skillKey, 5) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewScorePill(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Text(label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun CodingAndSqlLabView(
    state: PlacePrepUiState,
    onResolveProblem: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onUpdateCode: (String) -> Unit,
    onRunCode: () -> Unit,
    onSubmitCode: () -> Unit,
    isSqlProblem: (CodingProblemSummary?) -> Boolean,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showSubmissions by remember { mutableStateOf(false) }

    val problem = state.selectedCodingProblem
    val sqlOnly = isSqlProblem(problem)

    val fallbackLangs = remember {
        listOf(
            CodingLanguageInfo(71, "python", "Python"),
            CodingLanguageInfo(62, "java", "Java"),
            CodingLanguageInfo(54, "cpp", "C++"),
            CodingLanguageInfo(63, "javascript", "JavaScript"),
            CodingLanguageInfo(82, "postgresql", "PostgreSQL", isSql = true),
            CodingLanguageInfo(82, "mysql", "MySQL", isSql = true),
        )
    }
    val allLangs = state.codingLanguages.ifEmpty { fallbackLangs }
    val filteredLangs = remember(allLangs, sqlOnly) {
        allLangs.filter { if (sqlOnly) it.resolvedIsSql else !it.resolvedIsSql }
            .ifEmpty { allLangs }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "coding_search") {
            TactileSurfaceCard {
                SectionKicker(
                    title = if (sqlOnly) "SQL QUERY PRACTICE" else "DSA CODING LAB",
                    trailing = if (showSubmissions) "History" else "Editor",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("LeetCode #, slug (two-sum), or SQL topic (175)", fontSize = 12.sp, color = PlacePrepColors.TextMuted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PlacePrepColors.AccentSoft,
                            unfocusedBorderColor = PlacePrepColors.BorderProminent,
                            focusedTextColor = PlacePrepColors.TextPrimary,
                            unfocusedTextColor = PlacePrepColors.TextPrimary,
                        ),
                    )
                    PrimaryActionButton(
                        text = "Load",
                        onClick = { onResolveProblem(searchQuery) },
                        loading = state.isCodingRunning && problem == null,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("1" to "#1 Two Sum", "175" to "#175 Combine Tables (SQL)", "176" to "#176 2nd Highest Salary (SQL)", "121" to "#121 Best Time Stock"), key = { it.first }) { (num, label) ->
                        AssistChip(
                            onClick = {
                                searchQuery = num
                                onResolveProblem(num)
                            },
                            label = { Text(label, fontSize = 11.sp, color = PlacePrepColors.TextPrimary) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = PlacePrepColors.SurfaceInteractive),
                        )
                    }
                }
            }
        }

        if (problem != null) {
            item(key = "coding_problem_details") {
                TactileSurfaceCard {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${problem.number?.let { "#$it " } ?: ""}${problem.title}",
                            color = PlacePrepColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(problem.difficulty, color = PlacePrepColors.AccentSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (!problem.description.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(problem.description, color = PlacePrepColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                    if (problem.examples.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Examples", color = PlacePrepColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        problem.examples.take(2).forEach { ex ->
                            Text(ex, color = PlacePrepColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            item(key = "coding_editor") {
                TactileSurfaceCard {
                    SectionKicker(
                        title = if (sqlOnly) "SQL DIALECT" else "LANGUAGE",
                        trailing = state.codingLanguage.uppercase(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredLangs, key = { it.key }) { lang ->
                            val selected = state.codingLanguage.equals(lang.key, true)
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLanguage(lang.key) },
                                label = { Text(lang.displayLabel, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PlacePrepColors.AccentSubtle,
                                    selectedLabelColor = PlacePrepColors.TextPrimary,
                                    containerColor = PlacePrepColors.SurfaceInteractive,
                                    labelColor = PlacePrepColors.TextSecondary,
                                ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = state.codingSourceCode,
                        onValueChange = onUpdateCode,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = PlacePrepColors.TextPrimary),
                        minLines = 7,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PlacePrepColors.AccentSoft,
                            unfocusedBorderColor = PlacePrepColors.BorderProminent,
                        ),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        SecondaryOutlineButton(
                            text = "Run",
                            onClick = onRunCode,
                            enabled = !state.isCodingRunning,
                            icon = Icons.Outlined.PlayArrow,
                            modifier = Modifier.weight(1f),
                        )
                        PrimaryActionButton(
                            text = "Submit",
                            onClick = onSubmitCode,
                            loading = state.isCodingRunning,
                            icon = Icons.Outlined.CloudUpload,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        state.codingRunResult?.let { res ->
            item(key = "coding_result") {
                val sandboxed = res.isSandboxExecuted == true
                TactileSurfaceCard(highlighted = sandboxed) {
                    SectionKicker(
                        title = if (sandboxed) "SANDBOX EXECUTION" else "STATIC COMPLEXITY REVIEW",
                        trailing = res.status.uppercase(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (res.stdout.isNotBlank()) {
                        Text(res.stdout, color = PlacePrepColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (res.stderr.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(res.stderr, color = PlacePrepColors.Danger, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (!sandboxed) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Note: Judge0 sandbox was not executed; static review checks algorithmic patterns only and does not claim test-case acceptance.",
                            color = PlacePrepColors.Warning,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        if (state.codingSubmissions.isNotEmpty()) {
            item(key = "recent_submissions_kicker") {
                SectionKicker(title = "RECENT SUBMISSIONS", trailing = "${state.codingSubmissions.size}")
            }
            items(state.codingSubmissions.take(5), key = { it.id ?: it.hashCode().toString() }) { sub ->
                TactileSurfaceCard {
                    Text(
                        text = "${sub.status.uppercase()} • ${sub.executionMode ?: "review"} • Score ${sub.score?.toInt() ?: 0}",
                        color = PlacePrepColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (sub.stdout.isNotBlank()) {
                        Text(sub.stdout, color = PlacePrepColors.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssessmentsView(
    state: PlacePrepUiState,
    onGenerateAssessment: (String, String, Int) -> Unit,
    onConfirmStartAssessment: (String) -> Unit,
    onDismissPendingAssessment: () -> Unit,
    onSubmitAssessment: (String, Map<String, String>, Map<String, Any?>) -> Unit,
    onApplyPlanUpdate: (String) -> Unit,
    onCloseActiveAssessment: () -> Unit,
) {
    val pendingStart = state.pendingStartSession
    val active = state.activeAssessment
    var selectedType by remember { mutableStateOf("mcq") }
    var selectedScope by remember { mutableStateOf("daily") }

    if (pendingStart != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            TactileSurfaceCard(highlighted = true) {
                SectionKicker(title = "DIAGNOSTIC PRE-START", trailing = "${pendingStart.durationMinutes} min")
                Spacer(modifier = Modifier.height(8.dp))
                Text("Ready to start timed assessment?", color = PlacePrepColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Format: ${pendingStart.assessmentType.uppercase()} • ${pendingStart.questions.size} questions. Starting records your session timestamp and updates your Skill Graph.",
                    color = PlacePrepColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryOutlineButton("Not Now", onClick = onDismissPendingAssessment, modifier = Modifier.weight(1f))
                    PrimaryActionButton(
                        text = "Begin Session",
                        onClick = { onConfirmStartAssessment(pendingStart.id) },
                        loading = state.isAssessmentLoading,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        return
    }

    if (active != null) {
        ActiveAssessmentRunner(
            session = active,
            isLoading = state.isAssessmentLoading,
            onSubmit = onSubmitAssessment,
            onApplyPlanUpdate = onApplyPlanUpdate,
            onClose = onCloseActiveAssessment,
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "assessment_generator") {
            TactileSurfaceCard(highlighted = true) {
                SectionKicker(
                    title = "DIAGNOSTIC & DRILL BUILDER",
                    trailing = "${state.assessmentsOverview?.completedCount ?: 0} completed",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Launch Targeted Assessment", color = PlacePrepColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("mcq" to "MCQ", "fill_blank" to "Recall", "ordering" to "Ordering").forEach { (type, label) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(label, fontSize = 11.sp) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("daily" to "Daily Check", "weekly" to "Weekly Loop").forEach { (scope, label) ->
                        FilterChip(
                            selected = selectedScope == scope,
                            onClick = { selectedScope = scope },
                            label = { Text(label, fontSize = 11.sp) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Generate Assessment",
                    onClick = { onGenerateAssessment(selectedType, selectedScope, 20) },
                    loading = state.isAssessmentLoading,
                    icon = Icons.Outlined.PlayArrow,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        val recent = state.assessmentsOverview?.recentSessions ?: emptyList()
        if (recent.isNotEmpty()) {
            item(key = "recent_assessments_header") {
                SectionKicker(title = "RECENT SESSIONS", trailing = "Avg ${(state.assessmentsOverview?.averageScore ?: 0.0).toInt()}%")
            }
            items(recent.take(6), key = { it.id }) { s ->
                TactileSurfaceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${s.assessmentType.uppercase()} (${s.status})", color = PlacePrepColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = s.score?.let { "${it.toInt()}%" } ?: "--",
                            color = PlacePrepColors.AccentSoft,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    if (s.weakSpots.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Weak spots: ${s.weakSpots.joinToString()}", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveAssessmentRunner(
    session: AssessmentSessionData,
    isLoading: Boolean,
    onSubmit: (String, Map<String, String>, Map<String, Any?>) -> Unit,
    onApplyPlanUpdate: (String) -> Unit,
    onClose: () -> Unit,
) {
    val isCompleted = session.status.equals("completed", true)
    val questions = session.questions
    val answers = remember(session.id) { mutableStateMapOf<String, String>() }
    val changeCounts = remember(session.id) { mutableStateMapOf<String, Int>() }
    var currentIndex by remember(session.id) { mutableIntStateOf(0) }
    var showConfirm by remember { mutableStateOf(false) }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            containerColor = PlacePrepColors.Surface,
            title = { Text("Submit Assessment?", color = PlacePrepColors.TextPrimary) },
            text = { Text("Answered ${answers.size} of ${questions.size} questions.", color = PlacePrepColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    val stats = answers.keys.associateWith { qId ->
                        mapOf("answerChanges" to (changeCounts[qId] ?: 0))
                    }
                    onSubmit(session.id, answers.toMap(), stats)
                }) {
                    Text("Submit", color = PlacePrepColors.AccentSoft, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel", color = PlacePrepColors.TextSecondary) }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isCompleted) {
            item(key = "assessment_completed_summary") {
                TactileSurfaceCard(highlighted = true) {
                    SectionKicker(title = "ASSESSMENT RESULTS", trailing = "${session.score?.toInt() ?: 0}%")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Score: ${session.score?.toInt() ?: 0}%", color = PlacePrepColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    if (session.weakSpots.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Detected Weak Spots: ${session.weakSpots.joinToString()}", color = PlacePrepColors.Warning, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PrimaryActionButton("Adapt My Plan", onClick = { onApplyPlanUpdate(session.id) }, loading = isLoading, modifier = Modifier.weight(1f))
                        SecondaryOutlineButton("Done", onClick = onClose, modifier = Modifier.weight(1f))
                    }
                }
            }
        } else if (questions.isNotEmpty()) {
            val safeIdx = currentIndex.coerceIn(0, questions.lastIndex)
            val q = questions[safeIdx]
            item(key = "question_${q.id}") {
                TactileSurfaceCard {
                    SectionKicker(title = "QUESTION ${safeIdx + 1} OF ${questions.size}", trailing = q.topic ?: "")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(q.displayQuestion, color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    val opts = q.displayOptions
                    if (opts.isNotEmpty()) {
                        opts.forEach { opt ->
                            val key = q.resolveAnswerKey(opt)
                            val selected = answers[q.id] == key
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) PlacePrepColors.AccentSubtle else PlacePrepColors.SurfaceInteractive)
                                    .border(1.dp, if (selected) PlacePrepColors.AccentBorder else PlacePrepColors.BorderSubtle, RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (answers.containsKey(q.id) && answers[q.id] != key) {
                                            changeCounts[q.id] = (changeCounts[q.id] ?: 0) + 1
                                        }
                                        answers[q.id] = key
                                    }
                                    .padding(12.dp),
                            ) {
                                Text(opt, color = PlacePrepColors.TextPrimary, fontSize = 13.sp)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = answers[q.id] ?: "",
                            onValueChange = { answers[q.id] = it },
                            label = { Text("Your answer") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SecondaryOutlineButton("Prev", onClick = { if (safeIdx > 0) currentIndex-- }, enabled = safeIdx > 0, modifier = Modifier.weight(1f))
                        if (safeIdx < questions.lastIndex) {
                            PrimaryActionButton("Next", onClick = { currentIndex++ }, modifier = Modifier.weight(1f))
                        } else {
                            PrimaryActionButton("Submit", onClick = { showConfirm = true }, loading = isLoading, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
