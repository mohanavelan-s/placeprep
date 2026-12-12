package dev.placeprep.mobile.ui.features.plan

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.placeprep.mobile.data.PrepPlan
import dev.placeprep.mobile.ui.components.SectionKicker
import dev.placeprep.mobile.ui.components.TactileSurfaceCard
import dev.placeprep.mobile.ui.theme.PlacePrepColors

@Composable
fun PlanHistorySection(
    plans: List<PrepPlan>,
    activePlanId: String?,
    isBusy: Boolean,
    onActivatePlan: (String) -> Unit,
    onRenamePlan: (String, String) -> Unit,
    onDeletePlan: (String) -> Unit,
) {
    if (plans.isEmpty()) return

    var renamingPlan by remember { mutableStateOf<PrepPlan?>(null) }
    var renameInput by remember { mutableStateOf("") }

    renamingPlan?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingPlan = null },
            containerColor = PlacePrepColors.Surface,
            title = { Text("Rename Plan", color = PlacePrepColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Plan title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameInput.isNotBlank() && !isBusy,
                    onClick = {
                        onRenamePlan(target.id, renameInput)
                        renamingPlan = null
                    },
                ) {
                    Text("Save", color = PlacePrepColors.AccentSoft, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingPlan = null }) {
                    Text("Cancel", color = PlacePrepColors.TextSecondary)
                }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionKicker(title = "PLAN VERSION HISTORY", trailing = "${plans.size} saved")
        plans.forEach { plan ->
            val isCurrent = plan.id == activePlanId || plan.isActive == true
            TactileSurfaceCard(highlighted = isCurrent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = plan.title?.takeIf { it.isNotBlank() } ?: "${plan.targetRole ?: "Placement"} Track",
                            color = PlacePrepColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "v${plan.version ?: 1} • ${plan.durationMonths ?: 1}m • ${if (isCurrent) "Active" else "Archived"}",
                            color = if (isCurrent) PlacePrepColors.Success else PlacePrepColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isCurrent) {
                            IconButton(
                                onClick = { onActivatePlan(plan.id) },
                                enabled = !isBusy,
                            ) {
                                Icon(Icons.Outlined.CheckCircleOutline, contentDescription = "Activate", tint = PlacePrepColors.Success)
                            }
                        }
                        IconButton(
                            onClick = {
                                renameInput = plan.title ?: ""
                                renamingPlan = plan
                            },
                            enabled = !isBusy,
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Rename", tint = PlacePrepColors.TextSecondary)
                        }
                        if (!isCurrent) {
                            IconButton(
                                onClick = { onDeletePlan(plan.id) },
                                enabled = !isBusy,
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = PlacePrepColors.TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
