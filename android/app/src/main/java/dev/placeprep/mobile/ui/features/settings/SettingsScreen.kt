package dev.placeprep.mobile.ui.features.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.placeprep.mobile.ui.MobileStrings
import dev.placeprep.mobile.ui.PlacePrepUiState
import dev.placeprep.mobile.ui.components.*
import dev.placeprep.mobile.ui.theme.PlacePrepColors

@Composable
fun SettingsScreen(
    state: PlacePrepUiState,
    onUpdateTargetRole: (String) -> Unit,
    onUpdateCommitment: (Int, String, String, String) -> Unit,
    onSaveWeeklyReflection: (String, String, String, Int) -> Unit,
    onToggleNotificationPreference: (String, Boolean) -> Unit,
    onMarkAllRead: () -> Unit,
    onSendTestPush: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val lang = state.uiLanguage
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPermission = granted
    }

    var roleDraft by remember(state.user?.targetRole) { mutableStateOf(state.user?.targetRole ?: "") }
    val commitment = state.behavioralState?.commitment
    var dailyGoalDraft by remember(commitment?.dailyGoalMinutes) { mutableIntStateOf(commitment?.dailyGoalMinutes ?: 60) }
    var windowDraft by remember(commitment?.preferredWindow) { mutableStateOf(commitment?.preferredWindow ?: "evening") }
    var intentionDraft by remember(commitment?.intentionIfThen) { mutableStateOf(commitment?.intentionIfThen ?: "") }
    var presetDraft by remember(commitment?.focusPreset) { mutableStateOf(commitment?.focusPreset ?: "pomodoro_25") }

    var showReflectionDialog by remember { mutableStateOf(false) }

    if (showReflectionDialog) {
        WeeklyReflectionDialog(
            isBusy = state.isBehavioralBusy,
            onDismiss = { showReflectionDialog = false },
            onSave = { wins, blockers, adjustment, rating ->
                onSaveWeeklyReflection(wins, blockers, adjustment, rating)
                showReflectionDialog = false
            },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Account & Target Role
        item(key = "settings_account") {
            TactileSurfaceCard {
                SectionKicker(title = "PROFILE & TARGET ROLE")
                Spacer(modifier = Modifier.height(6.dp))
                Text(state.user?.name ?: "Student", color = PlacePrepColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(state.user?.email ?: "", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = roleDraft,
                        onValueChange = { roleDraft = it },
                        label = { Text("Target Role") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryActionButton("Save", onClick = { onUpdateTargetRole(roleDraft) }, enabled = roleDraft.isNotBlank())
                }
            }
        }

        // 2. Study Commitment & Behavioral Intention
        item(key = "settings_commitment") {
            TactileSurfaceCard {
                SectionKicker(title = "STUDY COMMITMENT", trailing = "${dailyGoalDraft}m / day")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = dailyGoalDraft == mins,
                            onClick = { dailyGoalDraft = mins },
                            label = { Text("${mins}m", fontSize = 11.sp) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("morning", "afternoon", "evening", "night").forEach { w ->
                        FilterChip(
                            selected = windowDraft == w,
                            onClick = { windowDraft = w },
                            label = { Text(w.replaceFirstChar { it.uppercase() }, fontSize = 11.sp) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = intentionDraft,
                    onValueChange = { intentionDraft = it },
                    label = { Text("Implementation intention (After ___, I will study ___)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryActionButton(
                        text = "Save Commitment",
                        onClick = { onUpdateCommitment(dailyGoalDraft, windowDraft, intentionDraft, presetDraft) },
                        loading = state.isBehavioralBusy,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryOutlineButton(
                        text = "Weekly Review",
                        onClick = { showReflectionDialog = true },
                        icon = Icons.Outlined.EditNote,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 3. Notifications (proper backend field names: notificationsEnabled, notificationEmailEnabled)
        item(key = "settings_notifications") {
            val prefs = state.userProfile
            TactileSurfaceCard {
                SectionKicker(title = MobileStrings.get("notifications", lang).uppercase())
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(MobileStrings.get("push_notifications", lang), color = PlacePrepColors.TextPrimary, fontSize = 14.sp)
                        Text(
                            text = if (hasNotifPermission) MobileStrings.get("permission_granted", lang) else MobileStrings.get("permission_denied", lang),
                            color = if (hasNotifPermission) PlacePrepColors.Success else PlacePrepColors.Warning,
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = prefs?.notificationsEnabled ?: true,
                        onCheckedChange = { onToggleNotificationPreference("notificationsEnabled", it) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(MobileStrings.get("email_notifications", lang), color = PlacePrepColors.TextPrimary, fontSize = 14.sp)
                    Switch(
                        checked = prefs?.notificationEmailEnabled ?: false,
                        onCheckedChange = { onToggleNotificationPreference("notificationEmailEnabled", it) },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        SecondaryOutlineButton(
                            text = MobileStrings.get("grant_permission", lang),
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    SecondaryOutlineButton(
                        text = MobileStrings.get("test_notification", lang),
                        onClick = onSendTestPush,
                        icon = Icons.Outlined.NotificationsActive,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 4. Language (en / ta / hi)
        item(key = "settings_language") {
            TactileSurfaceCard {
                SectionKicker(title = MobileStrings.get("language", lang).uppercase())
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en" to "English", "ta" to "தமிழ்", "hi" to "हिन्दी").forEach { (code, label) ->
                        FilterChip(
                            selected = lang == code,
                            onClick = { onSetLanguage(code) },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
            }
        }

        // 5. Notification Inbox
        if (state.notifications.isNotEmpty()) {
            item(key = "notif_inbox_header") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionKicker(title = "NOTIFICATION INBOX", trailing = "", modifier = Modifier.weight(1f))
                    TextButton(onClick = onMarkAllRead) {
                        Text("Mark all read", color = PlacePrepColors.AccentSoft, fontSize = 12.sp)
                    }
                }
            }
            items(state.notifications.take(10), key = { it.id }) { item ->
                TactileSurfaceCard(highlighted = !item.read) {
                    Text(item.message, color = PlacePrepColors.TextPrimary, fontSize = 13.sp)
                    Text("${item.type} • ${if (item.read) "Read" else "Unread"}", color = PlacePrepColors.TextMuted, fontSize = 11.sp)
                }
            }
        }

        item(key = "settings_signout") {
            SecondaryOutlineButton(
                text = MobileStrings.get("sign_out", lang),
                onClick = onLogout,
                icon = Icons.Outlined.Logout,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WeeklyReflectionDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int) -> Unit,
) {
    var wins by remember { mutableStateOf("") }
    var blockers by remember { mutableStateOf("") }
    var adjustment by remember { mutableStateOf("") }
    var rating by remember { mutableIntStateOf(3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlacePrepColors.Surface,
        title = { Text("Weekly Reflection", color = PlacePrepColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = wins, onValueChange = { wins = it }, label = { Text("Key wins this week") }, maxLines = 2)
                OutlinedTextField(value = blockers, onValueChange = { blockers = it }, label = { Text("What held you back?") }, maxLines = 2)
                OutlinedTextField(value = adjustment, onValueChange = { adjustment = it }, label = { Text("Next week's adjustment") }, maxLines = 2)
                Text("Confidence rating: $rating / 5", color = PlacePrepColors.TextSecondary, fontSize = 12.sp)
                Slider(value = rating.toFloat(), onValueChange = { rating = it.toInt() }, valueRange = 1f..5f, steps = 3)
            }
        },
        confirmButton = {
            TextButton(enabled = !isBusy, onClick = { onSave(wins, blockers, adjustment, rating) }) {
                Text("Save", color = PlacePrepColors.AccentSoft, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PlacePrepColors.TextSecondary) }
        },
    )
}
