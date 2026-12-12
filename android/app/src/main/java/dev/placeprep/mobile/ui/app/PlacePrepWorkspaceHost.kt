package dev.placeprep.mobile.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.placeprep.mobile.ui.*
import dev.placeprep.mobile.ui.components.*
import dev.placeprep.mobile.ui.features.interview.InterviewStudioScreen
import dev.placeprep.mobile.ui.features.launchpad.LaunchpadScreen
import dev.placeprep.mobile.ui.features.mentor.MentorScreen
import dev.placeprep.mobile.ui.features.practice.PracticeHubScreen
import dev.placeprep.mobile.ui.features.progress.IntelligenceScreen
import dev.placeprep.mobile.ui.features.settings.SettingsScreen
import dev.placeprep.mobile.ui.features.today.TodayScreen
import dev.placeprep.mobile.ui.theme.PlacePrepColors
import dev.placeprep.mobile.ui.theme.rememberReducedMotion

@Composable
fun PlacePrepWorkspaceHost(
    viewModel: PlacePrepViewModel,
    state: PlacePrepUiState,
) {
    var drawerOpen by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val unreadCount = remember(state.notifications) { state.notifications.count { !it.read } }
    val lang = state.uiLanguage

    BackHandler(enabled = drawerOpen || state.currentTab != MobileTab.Dashboard) {
        when {
            drawerOpen -> drawerOpen = false
            state.currentTab != MobileTab.Dashboard -> viewModel.switchTab(MobileTab.Dashboard)
        }
    }

    val headerTitle = when (state.currentTab) {
        MobileTab.Dashboard -> MobileStrings.get("today", lang)
        MobileTab.Architect -> MobileStrings.get("architect", lang)
        MobileTab.Practice, MobileTab.CodingLab, MobileTab.Assessments -> MobileStrings.get("practice", lang)
        MobileTab.Tasks -> MobileStrings.get("tasks", lang)
        MobileTab.Mentor -> MobileStrings.get("mentor", lang)
        MobileTab.Launchpad -> MobileStrings.get("launchpad", lang)
        MobileTab.Interview -> MobileStrings.get("interview_studio", lang)
        MobileTab.Progress -> MobileStrings.get("intelligence", lang)
        MobileTab.Settings -> MobileStrings.get("settings", lang)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlacePrepColors.Canvas),
    ) {
        Scaffold(
            containerColor = PlacePrepColors.Canvas,
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PlacePrepTopHeader(
                        title = headerTitle,
                        isOffline = state.isOffline,
                        isRefreshing = state.isWorkspaceRefreshing,
                        unreadCount = unreadCount,
                        onOpenDrawer = { drawerOpen = true },
                        onRefresh = viewModel::refreshWorkspace,
                        onOpenNotifications = { viewModel.switchTab(MobileTab.Settings) },
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.syncWarning?.takeIf { it.isNotBlank() }?.let { warn ->
                            StatusNoticeBanner(
                                message = warn,
                                isError = false,
                                actionLabel = "Retry",
                                onAction = viewModel::refreshWorkspace,
                            )
                        }
                        state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                            StatusNoticeBanner(
                                message = err,
                                isError = true,
                                onDismiss = viewModel::clearErrorMessage,
                            )
                        }
                        state.infoMessage?.takeIf { it.isNotBlank() }?.let { info ->
                            StatusNoticeBanner(
                                message = info,
                                isError = false,
                                onDismiss = viewModel::clearInfoMessage,
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!isImeVisible) {
                    PlacePrepBottomDock(
                        currentTab = when (state.currentTab) {
                            MobileTab.CodingLab, MobileTab.Assessments -> MobileTab.Practice
                            else -> state.currentTab
                        },
                        lang = lang,
                        onSelectTab = viewModel::switchTab,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                Crossfade(
                    targetState = state.currentTab,
                    animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
                    label = "placeprep3_tab_fade",
                ) { tab ->
                    when (tab) {
                        MobileTab.Dashboard -> TodayScreen(
                            state = state,
                            onToggleTask = viewModel::toggleTaskStatus,
                            onStartFocusPreset = { mins -> viewModel.engagePowerPocket(mins) },
                            onStartFocusForTask = { t -> viewModel.engagePowerPocketForTask(t) },
                            onEndFocus = viewModel::endPowerPocket,
                            onAcceptRecovery = viewModel::acceptRecoveryPlan,
                            onStartBaseline = viewModel::startOrResumeBaselineAssessment,
                            onNavigateTab = viewModel::switchTab,
                            onNavigatePractice = viewModel::navigateToPractice,
                        )
                        MobileTab.Architect -> MobilePlanScreen(
                            plan = state.prepPlan,
                            pendingBaseline = state.pendingBaseline,
                            isLoading = state.isPlanGenerating,
                            onGeneratePlan = viewModel::generatePrepPlan,
                            onAddPlanItemToTasks = viewModel::createTask,
                            onStartBaselineAssessment = viewModel::startOrResumeBaselineAssessment,
                            planHistory = state.prepPlanHistory,
                            onActivatePlan = viewModel::activatePrepPlan,
                            onRenamePlan = viewModel::renamePrepPlan,
                            onDeletePlan = viewModel::deletePrepPlan,
                        )
                        MobileTab.Practice, MobileTab.CodingLab, MobileTab.Assessments -> PracticeHubScreen(
                            state = state,
                            onSelectSubTab = viewModel::selectPracticeSubTab,
                            onSubmitRevisionReview = { k, q -> viewModel.submitRevisionReview(k, q) },
                            onLoadAdaptiveDrill = viewModel::loadAdaptivePractice,
                            onResolveCodingProblem = viewModel::resolveCodingProblem,
                            onSelectCodingLanguage = viewModel::setCodingLanguage,
                            onUpdateCodingCode = viewModel::updateCodingSourceCode,
                            onRunCode = viewModel::runCodingSolution,
                            onSubmitCode = viewModel::submitCodingSolution,
                            onGenerateAssessment = viewModel::generateAssessment,
                            onConfirmStartAssessment = viewModel::confirmStartAssessment,
                            onDismissPendingAssessment = viewModel::dismissPendingStartAssessment,
                            onSubmitAssessment = viewModel::submitAssessment,
                            onApplyPlanUpdate = viewModel::applyAssessmentPlanUpdate,
                            onCloseActiveAssessment = viewModel::closeActiveAssessment,
                            isSqlProblem = viewModel::isSqlProblem,
                        )
                        MobileTab.Tasks -> MobileTasksScreen(
                            tasks = state.tasks,
                            isLoading = state.isWorkspaceRefreshing,
                            onToggleTask = viewModel::toggleTaskStatus,
                            onCreateTask = viewModel::createTask,
                            onUpdateTask = viewModel::updateTaskDetails,
                            onDeleteTask = viewModel::deleteTask,
                            onStartFocusForTask = { t -> viewModel.engagePowerPocketForTask(t) },
                            onAskMentorAboutTask = { task ->
                                viewModel.sendMentorMessage("Help me work through task: ${task.title}")
                                viewModel.switchTab(MobileTab.Mentor)
                            },
                        )
                        MobileTab.Mentor -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = if (isImeVisible) 0.dp else innerPadding.calculateBottomPadding()),
                        ) {
                            MentorScreen(
                                state = state,
                                onSendMessage = viewModel::sendMentorMessage,
                                onApproveAction = viewModel::approveAndExecuteAction,
                                onDismissAction = viewModel::dismissActionProposal,
                                onClearHistory = viewModel::clearMentorHistory,
                            )
                        }
                        MobileTab.Launchpad -> LaunchpadScreen(
                            state = state,
                            onSelectSubTab = viewModel::selectLaunchpadSubTab,
                            onCreateApplication = viewModel::createApplication,
                            onUpdateApplicationStage = viewModel::updateApplicationStage,
                            onDeleteApplication = viewModel::deleteApplication,
                            onOpenCompanyTrack = { key -> viewModel.openCompanyTrack(key) },
                            onCloseCompanyDetail = viewModel::closeCompanyDetail,
                            onEvaluateProject = viewModel::evaluateProject,
                            onMatchResume = viewModel::matchResumeWithJd,
                        )
                        MobileTab.Interview -> InterviewStudioScreen(
                            state = state,
                            onStartSession = viewModel::startInterviewSession,
                            onRespondTurn = viewModel::submitInterviewResponse,
                            onOpenSession = viewModel::openInterviewSession,
                            onCloseSession = viewModel::closeInterviewSession,
                        )
                        MobileTab.Progress -> IntelligenceScreen(state = state)
                        MobileTab.Settings -> SettingsScreen(
                            state = state,
                            onUpdateTargetRole = viewModel::updateTargetRole,
                            onUpdateCommitment = viewModel::updateStudyCommitment,
                            onSaveWeeklyReflection = viewModel::saveWeeklyReflection,
                            onToggleNotificationPreference = viewModel::toggleNotificationPreference,
                            onMarkAllRead = viewModel::markAllNotificationsRead,
                            onSendTestPush = viewModel::sendTestNotification,
                            onSetLanguage = viewModel::setLanguage,
                            onLogout = viewModel::logout,
                        )
                    }
                }
            }
        }

        if (drawerOpen) {
            PlacePrepDrawerSheet(
                currentTab = state.currentTab,
                userName = state.user?.name ?: "Student",
                targetRole = state.user?.targetRole ?: "Placement Track",
                lang = lang,
                onSelectTab = viewModel::switchTab,
                onDismiss = { drawerOpen = false },
                onLogout = viewModel::logout,
            )
        }
    }
}
