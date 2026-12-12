package dev.placeprep.mobile.ui.features.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.ui.PlacePrepUiState
import dev.placeprep.mobile.ui.components.*
import dev.placeprep.mobile.ui.theme.PlacePrepColors

@Composable
fun IntelligenceScreen(state: PlacePrepUiState) {
    val intel = state.intelligenceOverview
    val progress = state.progress
    val completedTasks = state.tasks.count { it.status.equals("completed", true) }
    var selectedStatusFilter by remember { mutableStateOf("all") }

    val nodes = remember(intel?.skillGraph, selectedStatusFilter) {
        val list = intel?.skillGraph ?: emptyList()
        if (selectedStatusFilter == "all") list else list.filter { it.status.equals(selectedStatusFilter, true) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Verified Readiness vs Activity Distinction
        item(key = "mastery_vs_activity") {
            val confidence = intel?.confidenceLevel ?: progress?.confidenceLevel ?: "insufficient"
            val readiness = intel?.readinessScore ?: progress?.readinessScore ?: 0.0
            TactileSurfaceCard(highlighted = true) {
                SectionKicker(
                    title = "PLACEMENT INTELLIGENCE",
                    trailing = "${intel?.coveredDomains ?: 0}/${intel?.totalDomains ?: 12} domains",
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Verified Readiness", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                        Text(
                            text = if (confidence == "insufficient") "--%" else "${readiness.toInt()}%",
                            color = PlacePrepColors.TextPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    ConfidenceBadge(confidenceLevel = confidence)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = intel?.confidenceReason ?: progress?.confidenceReason ?: "Complete diagnostics, coding challenges, or mock interviews to calibrate mastery.",
                    color = PlacePrepColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = PlacePrepColors.BorderSubtle)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Activity Consistency", color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                        Text("${(progress?.consistencyScore ?: 0.0).toInt()}%", color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                        Text("$completedTasks tasks • ${progress?.streak ?: 0}d streak", color = PlacePrepColors.TextSecondary, fontSize = 11.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Verified Evidence", color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                        Text("${intel?.totalEvidenceCount ?: progress?.evidenceCount ?: 0} checks", color = PlacePrepColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                        Text("${intel?.dueRevisionCount ?: 0} reviews due", color = PlacePrepColors.TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

        // 2. 12-Domain Breakdown
        val domains = intel?.domains ?: emptyList()
        if (domains.isNotEmpty()) {
            item(key = "domain_breakdown_card") {
                TactileSurfaceCard {
                    SectionKicker(title = "12-DOMAIN COMPETENCY", trailing = "${(intel?.coveragePercent ?: 0.0).toInt()}% coverage")
                    Spacer(modifier = Modifier.height(10.dp))
                    domains.forEach { d ->
                        Column(modifier = Modifier.padding(vertical = 5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(d.label, color = PlacePrepColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (d.score != null) "${d.score.toInt()}% (${d.evidenceCount})" else "Untested",
                                    color = if (d.score != null) PlacePrepColors.TextPrimary else PlacePrepColors.TextMuted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { ((d.score ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = when {
                                    d.score == null -> PlacePrepColors.SurfaceInteractive
                                    d.score >= 75.0 -> PlacePrepColors.Success
                                    d.score >= 55.0 -> PlacePrepColors.Warning
                                    else -> PlacePrepColors.AccentSoft
                                },
                                trackColor = PlacePrepColors.SurfaceInteractive,
                            )
                        }
                    }
                }
            }
        }

        // 3. Skill Graph Filter & Nodes
        item(key = "skill_graph_header") {
            SectionKicker(title = "SKILL GRAPH", trailing = "${nodes.size} nodes")
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("all", "weak", "improving", "mastered", "untested"), key = { it }) { filter ->
                    FilterChip(
                        selected = selectedStatusFilter == filter,
                        onClick = { selectedStatusFilter = filter },
                        label = { Text(filter.replaceFirstChar { c -> c.uppercase() }, fontSize = 11.sp) },
                    )
                }
            }
        }

        items(nodes, key = { it.skillKey }) { node ->
            TactileSurfaceCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(node.skillName, color = PlacePrepColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${node.domain.uppercase()} • ${node.difficultyLevel} • ${node.evidenceCount} check(s)",
                            color = PlacePrepColors.TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                    Text(
                        text = if (node.evidenceCount > 0) "${node.masteryScore.toInt()}%" else "Untested",
                        color = when (node.status) {
                            "mastered" -> PlacePrepColors.Success
                            "improving" -> PlacePrepColors.Warning
                            "weak" -> PlacePrepColors.Danger
                            else -> PlacePrepColors.TextMuted
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                if (node.prerequisites.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = (if (node.prerequisiteBlocked) "Blocked prereq: " else "Prerequisites: ") + node.prerequisites.joinToString(),
                        color = if (node.prerequisiteBlocked) PlacePrepColors.Warning else PlacePrepColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
                if (node.recurringMistakes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Recurring: ${node.recurringMistakes.first()}", color = PlacePrepColors.Danger, fontSize = 11.sp)
                }
            }
        }
    }
}
