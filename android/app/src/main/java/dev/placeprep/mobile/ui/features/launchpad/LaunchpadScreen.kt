package dev.placeprep.mobile.ui.features.launchpad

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.JobApplicationItem
import dev.placeprep.mobile.ui.LaunchpadSubTab
import dev.placeprep.mobile.ui.PlacePrepUiState
import dev.placeprep.mobile.ui.components.*
import dev.placeprep.mobile.ui.theme.PlacePrepColors

@Composable
fun LaunchpadScreen(
    state: PlacePrepUiState,
    onSelectSubTab: (LaunchpadSubTab) -> Unit,
    onCreateApplication: (String, String, String, String?, String?) -> Unit,
    onUpdateApplicationStage: (String, String) -> Unit,
    onDeleteApplication: (String) -> Unit,
    onOpenCompanyTrack: (String) -> Unit,
    onCloseCompanyDetail: () -> Unit,
    onEvaluateProject: (String, String, String, String?) -> Unit,
    onMatchResume: (String?, String?, String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                listOf(
                    LaunchpadSubTab.Applications to "Applications",
                    LaunchpadSubTab.Companies to "Companies",
                    LaunchpadSubTab.Projects to "Projects",
                    LaunchpadSubTab.Resume to "Resume ATS",
                ),
                key = { it.first.name },
            ) { (sub, label) ->
                val selected = state.launchpadSubTab == sub
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubTab(sub) },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PlacePrepColors.AccentSubtle,
                        selectedLabelColor = PlacePrepColors.TextPrimary,
                        containerColor = PlacePrepColors.Surface,
                        labelColor = PlacePrepColors.TextSecondary,
                    ),
                )
            }
        }

        when (state.launchpadSubTab) {
            LaunchpadSubTab.Applications -> ApplicationsView(state, onCreateApplication, onUpdateApplicationStage, onDeleteApplication)
            LaunchpadSubTab.Companies -> CompaniesView(state, onOpenCompanyTrack, onCloseCompanyDetail)
            LaunchpadSubTab.Projects -> ProjectsEvaluatorView(state, onEvaluateProject)
            LaunchpadSubTab.Resume -> ResumeAtsView(state, onMatchResume)
        }
    }
}

@Composable
private fun ApplicationsView(
    state: PlacePrepUiState,
    onCreate: (String, String, String, String?, String?) -> Unit,
    onUpdateStage: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    val overview = state.applicationsOverview
    val apps = overview?.applications ?: emptyList()
    val stats = overview?.analytics

    if (showAdd) {
        AddApplicationDialog(
            onDismiss = { showAdd = false },
            onSave = { company, position, stage, loc, notes ->
                onCreate(company, position, stage, loc, notes)
                showAdd = false
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "app_analytics") {
            TactileSurfaceCard(highlighted = true) {
                SectionKicker(title = "APPLICATION PIPELINE", trailing = "${stats?.total ?: 0} tracked")
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricPill("Active", "${stats?.activePipeline ?: 0}", Modifier.weight(1f))
                    MetricPill("Response", "${(stats?.responseRate ?: 0.0).toInt()}%", Modifier.weight(1f))
                    MetricPill("Offers", "${stats?.offers ?: 0}", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Track New Application",
                    onClick = { showAdd = true },
                    icon = Icons.Outlined.Add,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (apps.isEmpty()) {
            item(key = "empty_apps") {
                TactileSurfaceCard {
                    Text("No applications tracked yet", color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Track target roles, OA stages, interviews, and follow-up reminders in one timeline.", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                }
            }
        } else {
            items(apps, key = { it.id }) { app ->
                ApplicationCard(app, onUpdateStage, onDelete)
            }
        }
    }
}

@Composable
private fun ApplicationCard(
    app: JobApplicationItem,
    onUpdateStage: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val stages = listOf("saved", "applied", "oa", "technical", "hr", "offer", "rejected")
    TactileSurfaceCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(app.companyName, color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(app.position, color = PlacePrepColors.TextSecondary, fontSize = 13.sp)
                val meta = listOfNotNull(app.location, app.appliedDate).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(meta, color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                }
            }
            IconButton(onClick = { onDelete(app.id) }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = PlacePrepColors.TextMuted)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(stages, key = { it }) { st ->
                val active = app.stage.equals(st, true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) PlacePrepColors.AccentSubtle else PlacePrepColors.SurfaceInteractive)
                        .border(1.dp, if (active) PlacePrepColors.AccentBorder else PlacePrepColors.BorderSubtle, RoundedCornerShape(8.dp))
                        .clickable { if (!active) onUpdateStage(app.id, st) }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(st.uppercase(), color = if (active) PlacePrepColors.TextPrimary else PlacePrepColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PlacePrepColors.SurfaceInteractive)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = PlacePrepColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(label, color = PlacePrepColors.TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun AddApplicationDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?, String?) -> Unit,
) {
    var company by remember { mutableStateOf("") }
    var position by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf("applied") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlacePrepColors.Surface,
        title = { Text("Track Application", color = PlacePrepColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, singleLine = true)
                OutlinedTextField(value = position, onValueChange = { position = it }, label = { Text("Position / Role") }, singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location (optional)") }, singleLine = true)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("saved", "applied", "oa", "technical", "offer"), key = { it }) { st ->
                        FilterChip(selected = stage == st, onClick = { stage = st }, label = { Text(st.uppercase(), fontSize = 10.sp) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = company.isNotBlank() && position.isNotBlank(),
                onClick = { onSave(company, position, stage, location.ifBlank { null }, null) },
            ) {
                Text("Save", color = PlacePrepColors.AccentSoft, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PlacePrepColors.TextSecondary) }
        },
    )
}

@Composable
private fun CompaniesView(
    state: PlacePrepUiState,
    onOpenCompany: (String) -> Unit,
    onCloseDetail: () -> Unit,
) {
    var customCompany by remember { mutableStateOf("") }
    val detail = state.selectedCompanyDetail

    if (detail != null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "company_back") {
                SecondaryOutlineButton("Back to Company Tracks", onClick = onCloseDetail, icon = Icons.Outlined.ArrowBack)
            }
            item(key = "company_overview") {
                TactileSurfaceCard(highlighted = true) {
                    SectionKicker(
                        title = if (detail.provenance == "curated_blueprint") "VERIFIED BLUEPRINT" else "AI ROLE GUIDANCE",
                        trailing = detail.displayName,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(detail.assessmentPlatform, color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(detail.provenanceDisclaimer, color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                }
            }
            items(detail.stages, key = { it.stageId }) { st ->
                TactileSurfaceCard {
                    Text("${st.name} (${st.studyAllocationPercent}% weight)", color = PlacePrepColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(st.format, color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                    if (st.coreTopics.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Focus: ${st.coreTopics.joinToString()}", color = PlacePrepColors.AccentSoft, fontSize = 11.sp)
                    }
                }
            }
        }
        return
    }

    val tracks = state.companyTracks?.tracks ?: emptyList()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "custom_company_lookup") {
            TactileSurfaceCard {
                SectionKicker(title = "COMPANY PREPARATION", trailing = "Curated vs AI-labeled")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customCompany,
                        onValueChange = { customCompany = it },
                        placeholder = { Text("Search any target company...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryActionButton(
                        text = "Inspect",
                        onClick = { if (customCompany.isNotBlank()) onOpenCompany(customCompany.trim()) },
                        loading = state.isLaunchpadBusy,
                    )
                }
            }
        }
        items(tracks, key = { it.companyId }) { track ->
            TactileSurfaceCard(onClick = { onOpenCompany(track.companyId) }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(track.displayName, color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("${track.stageCount} stages", color = PlacePrepColors.AccentSoft, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(track.assessmentPlatform, color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                if (track.priorityGaps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Your priority gaps: ${track.priorityGaps.take(3).joinToString()}", color = PlacePrepColors.Warning, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ProjectsEvaluatorView(
    state: PlacePrepUiState,
    onEvaluate: (String, String, String, String?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var stack by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var repoUrl by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "project_eval_form") {
            TactileSurfaceCard {
                SectionKicker(title = "PROJECT PORTFOLIO EVALUATOR")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = stack, onValueChange = { stack = it }, label = { Text("Tech stack (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Problem solved, architecture, metrics & testing") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = repoUrl, onValueChange = { repoUrl = it }, label = { Text("GitHub / demo URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Evaluate Technical Depth",
                    onClick = { onEvaluate(title, stack, description, repoUrl.ifBlank { null }) },
                    loading = state.isLaunchpadBusy,
                    enabled = title.isNotBlank() && description.length >= 20,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        items(state.projectEvaluations, key = { it.id }) { proj ->
            TactileSurfaceCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(proj.projectTitle, color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${proj.overallScore}/100", color = PlacePrepColors.AccentSoft, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                Text("Depth ${proj.depthScore}% • Impact ${proj.impactScore}%", color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                proj.summary?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                }
                if (proj.missingDepth.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Missing depth: ${proj.missingDepth.first()}", color = PlacePrepColors.Warning, fontSize = 12.sp)
                }
                if (proj.interviewQuestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Likely defense probe: ${proj.interviewQuestions.first()}", color = PlacePrepColors.TextPrimary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ResumeAtsView(
    state: PlacePrepUiState,
    onMatchResume: (String?, String?, String) -> Unit,
) {
    var resumeText by remember(state.latestResume?.id) { mutableStateOf(state.latestResume?.extractedText ?: "") }
    var jdText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.latestResume?.let { res ->
            item(key = "latest_resume_summary") {
                TactileSurfaceCard(highlighted = true) {
                    SectionKicker(title = "LATEST RESUME ON FILE", trailing = res.score?.let { "ATS $it%" } ?: "")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(res.fileName ?: "Resume", color = PlacePrepColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    res.analysisSummary?.let {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(it, color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                    }
                    if (res.improvements.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Top fix: ${res.improvements.first()}", color = PlacePrepColors.Warning, fontSize = 12.sp)
                    }
                }
            }
        }

        item(key = "jd_match_form") {
            TactileSurfaceCard {
                SectionKicker(title = "JOB DESCRIPTION KEYWORD SCAN")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = resumeText,
                    onValueChange = { resumeText = it },
                    label = { Text("Resume text (uses saved resume if blank)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = jdText,
                    onValueChange = { jdText = it },
                    label = { Text("Paste target Job Description (min 20 chars)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryActionButton(
                    text = "Analyze ATS Fit",
                    onClick = { onMatchResume(resumeText.ifBlank { null }, state.user?.targetRole, jdText) },
                    loading = state.isLaunchpadBusy,
                    enabled = jdText.trim().length >= 20,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        state.resumeMatchResult?.let { match ->
            item(key = "resume_match_result") {
                TactileSurfaceCard {
                    SectionKicker(title = "ATS COMPATIBILITY REPORT", trailing = "${match.atsScore}%")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(match.summary, color = PlacePrepColors.TextPrimary, fontSize = 13.sp)
                    if (match.missingKeywords.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Missing keywords: ${match.missingKeywords.joinToString()}", color = PlacePrepColors.Warning, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
