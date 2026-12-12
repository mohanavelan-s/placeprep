package dev.placeprep.mobile.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.placeprep.mobile.data.*
import dev.placeprep.mobile.notification.PlacePrepNotificationManager
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PracticeSubTab {
    Revision,
    CodingLab,
    Assessments,
}

enum class LaunchpadSubTab {
    Applications,
    Companies,
    Projects,
    Resume,
}

data class PlacePrepUiState(
    val user: MobileUser? = null,
    val progress: ProgressSummary? = null,
    val tasks: List<TaskItem> = emptyList(),
    val todayTasks: List<TaskItem> = emptyList(),
    val prepPlan: PrepPlan? = null,
    val prepPlanHistory: List<PrepPlan> = emptyList(),
    val activePowerPocket: PowerPocketSession? = null,
    val focusElapsedSeconds: Int = 0,
    val focusTargetMinutes: Int = 25,
    val quickTask: AiQuickTaskResult? = null,
    val mentorHistory: List<MentorMessage> = emptyList(),
    val isMentorSending: Boolean = false,
    val coachHelp: AiStuckHelpResponse? = null,
    val isCoachLoading: Boolean = false,
    val dailyEvaluation: AiDailyEvaluationResponse? = null,
    val isEvaluating: Boolean = false,
    val assessmentsOverview: AssessmentOverview? = null,
    val activeAssessment: AssessmentSessionData? = null,
    val pendingStartSession: AssessmentSessionData? = null,
    val isAssessmentLoading: Boolean = false,
    val pendingBaseline: PendingBaselineSummary? = null,
    val notifications: List<NotificationItem> = emptyList(),
    val userProfile: UserProfileData? = null,
    val codingLanguages: List<CodingLanguageInfo> = emptyList(),
    val codingSubmissions: List<CodingRunResult> = emptyList(),
    val selectedCodingProblem: CodingProblemSummary? = null,
    val codingRunResult: CodingRunResult? = null,
    val isCodingRunning: Boolean = false,
    val codingLanguage: String = "python",
    val codingSourceCode: String = "",
    val intelligenceOverview: IntelligenceOverview? = null,
    val revisionQueue: RevisionQueueResponse? = null,
    val adaptivePractice: AdaptivePracticeResponse? = null,
    val isIntelligenceLoading: Boolean = false,
    val applicationsOverview: ApplicationsOverviewResponse? = null,
    val companyTracks: CompanyTracksResponse? = null,
    val selectedCompanyDetail: CompanyTrackDetail? = null,
    val projectEvaluations: List<ProjectEvaluationItem> = emptyList(),
    val latestResume: ResumeRecord? = null,
    val resumeMatchResult: ResumeMatchResult? = null,
    val isLaunchpadBusy: Boolean = false,
    val interviewOverview: InterviewOverviewResponse? = null,
    val activeInterviewSession: InterviewSessionDetail? = null,
    val isInterviewBusy: Boolean = false,
    val behavioralState: BehavioralStateResponse? = null,
    val isBehavioralBusy: Boolean = false,
    val currentTab: MobileTab = MobileTab.Dashboard,
    val practiceSubTab: PracticeSubTab = PracticeSubTab.Revision,
    val launchpadSubTab: LaunchpadSubTab = LaunchpadSubTab.Applications,
    val authStage: AuthStage = AuthStage.Landing,
    val isBootstrapping: Boolean = true,
    val isLoading: Boolean = false,
    val isWorkspaceRefreshing: Boolean = false,
    val isPlanGenerating: Boolean = false,
    val isOffline: Boolean = false,
    val syncWarning: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val invitePreview: InvitePreviewResponse? = null,
    val isCheckingInvite: Boolean = false,
    val uiLanguage: String = "en",
)

enum class AuthStage {
    Landing,
    Login,
    Signup,
}

enum class MobileTab {
    Dashboard,      // Today Decision Overview
    Tasks,          // Task Manager & Reflection
    Architect,      // My Plan / Prep Architect
    Practice,       // Unified Practice Hub (Revision + Coding/SQL + Assessments)
    Assessments,    // Deep-link alias -> routed into Practice (Assessments)
    CodingLab,      // Deep-link alias -> routed into Practice (CodingLab)
    Launchpad,      // Career Launchpad (Resume, Applications, Companies, Projects)
    Interview,      // Interview Simulation Studio
    Progress,       // Intelligence & Skill Graph Analytics
    Mentor,         // Context-aware Nocturne Mentor
    Settings,       // Settings, Commitments, Preferences & Inbox
}

class PlacePrepViewModel(
    private val repository: PlacePrepRepository,
    private val appContext: Context? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlacePrepUiState(isLoading = true))
    val uiState: StateFlow<PlacePrepUiState> = _uiState.asStateFlow()

    private var hasWelcomedInSession = false
    private var pendingTab: MobileTab? = null
    private var pendingPracticeSubTab: PracticeSubTab? = null
    private var invitePreviewJob: kotlinx.coroutines.Job? = null
    private var focusTickerJob: kotlinx.coroutines.Job? = null

    fun navigateToRoute(tab: MobileTab) {
        val resolved = when (tab) {
            MobileTab.Assessments -> {
                if (_uiState.value.user != null) {
                    _uiState.update { it.copy(currentTab = MobileTab.Practice, practiceSubTab = PracticeSubTab.Assessments) }
                    return
                }
                pendingPracticeSubTab = PracticeSubTab.Assessments
                MobileTab.Practice
            }
            MobileTab.CodingLab -> {
                if (_uiState.value.user != null) {
                    _uiState.update { it.copy(currentTab = MobileTab.Practice, practiceSubTab = PracticeSubTab.CodingLab) }
                    return
                }
                pendingPracticeSubTab = PracticeSubTab.CodingLab
                MobileTab.Practice
            }
            else -> tab
        }
        if (_uiState.value.user != null) {
            switchTab(resolved)
        } else {
            pendingTab = resolved
        }
    }

    fun navigateToPractice(subTab: PracticeSubTab) {
        if (_uiState.value.user != null) {
            _uiState.update { it.copy(currentTab = MobileTab.Practice, practiceSubTab = subTab, errorMessage = null) }
            onTabActivated(MobileTab.Practice)
        } else {
            pendingTab = MobileTab.Practice
            pendingPracticeSubTab = subTab
        }
    }

    private fun consumePendingTabOrDefault(defaultTab: MobileTab = MobileTab.Dashboard): MobileTab {
        val target = pendingTab ?: defaultTab
        pendingTab = null
        return target
    }

    init {
        restoreSession()
    }

    private fun triggerWelcomeNotification(user: MobileUser, streak: Int = 0) {
        if (!hasWelcomedInSession && appContext != null) {
            hasWelcomedInSession = true
            PlacePrepNotificationManager.showLoginWelcomeNotification(appContext, user.name, streak)
        }
        registerDeviceToken()
    }

    private fun registerDeviceToken() {
        if (appContext != null) {
            viewModelScope.launch {
                // Register cached token immediately if available to prevent delay
                val cached = PlacePrepNotificationManager.getCachedFcmToken(appContext)
                if (!cached.isNullOrBlank()) {
                    runCatching { repository.registerDevice(cached) }
                }

                // Retrieve live FCM token from Firebase client
                try {
                    com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful && !task.result.isNullOrBlank()) {
                                val freshToken = task.result
                                PlacePrepNotificationManager.cacheFcmToken(appContext, freshToken)
                                android.util.Log.i("PlacePrepFCM", "Fetched live FCM registration token: ${PlacePrepNotificationManager.maskToken(freshToken)}")
                                viewModelScope.launch {
                                    runCatching { repository.registerDevice(freshToken) }
                                }
                            } else {
                                android.util.Log.w("PlacePrepFCM", "Failed to retrieve live FCM token: ${task.exception?.message}")
                            }
                        }
                } catch (e: Exception) {
                    android.util.Log.w("PlacePrepFCM", "FirebaseMessaging unavailable: ${e.message}")
                    val fallback = PlacePrepNotificationManager.getOrGenerateDeviceToken(appContext)
                    runCatching { repository.registerDevice(fallback) }
                }
            }
        }
    }

    fun restoreSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isBootstrapping = true, errorMessage = null) }
            runCatching { repository.restoreUser() }
                .onSuccess { user ->
                    if (user == null) {
                        _uiState.update { current ->
                            PlacePrepUiState(
                                isLoading = false,
                                isBootstrapping = false,
                                authStage = AuthStage.Landing,
                                uiLanguage = current.uiLanguage,
                                isOffline = current.isOffline,
                            )
                        }
                    } else {
                        val targetTab = consumePendingTabOrDefault(MobileTab.Dashboard)
                        val sub = pendingPracticeSubTab ?: PracticeSubTab.Revision
                        pendingPracticeSubTab = null
                        _uiState.update { it.copy(user = user, isBootstrapping = false, isLoading = false, currentTab = targetTab, practiceSubTab = sub) }
                        triggerWelcomeNotification(user)
                        refreshWorkspace()
                    }
                }
                .onFailure { error ->
                    _uiState.update { current ->
                        PlacePrepUiState(
                            isLoading = false,
                            isBootstrapping = false,
                            authStage = AuthStage.Landing,
                            uiLanguage = current.uiLanguage,
                            isOffline = current.isOffline,
                            errorMessage = error.message ?: "Unable to restore session.",
                        )
                    }
                }
        }
    }

    fun setAuthStage(stage: AuthStage) {
        _uiState.update {
            it.copy(
                authStage = stage,
                errorMessage = null,
                isLoading = false,
            )
        }
    }

    fun previewInviteCode(code: String) {
        invitePreviewJob?.cancel()
        val trimmed = code.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(invitePreview = null, isCheckingInvite = false) }
            return
        }
        invitePreviewJob = viewModelScope.launch {
            kotlinx.coroutines.delay(320)
            _uiState.update { it.copy(isCheckingInvite = true) }
            runCatching { repository.previewInvite(trimmed) }
                .onSuccess { preview ->
                    _uiState.update { it.copy(invitePreview = preview, isCheckingInvite = false) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            invitePreview = InvitePreviewResponse(
                                valid = false,
                                message = err.message ?: "Unable to verify invite code."
                            ),
                            isCheckingInvite = false,
                        )
                    }
                }
        }
    }

    fun login(identifier: String, password: String, rememberMe: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.login(identifier, password, rememberMe) }
                .onSuccess { user ->
                    val targetTab = consumePendingTabOrDefault(MobileTab.Dashboard)
                    _uiState.update {
                        it.copy(
                            user = user,
                            isLoading = false,
                            authStage = AuthStage.Login,
                            currentTab = targetTab,
                        )
                    }
                    triggerWelcomeNotification(user)
                    refreshWorkspace()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to sign in.",
                        )
                    }
                }
        }
    }

    fun register(
        name: String,
        username: String,
        email: String,
        password: String,
        inviteCode: String,
        targetRole: String = "Backend Engineer",
        placementDate: String = "",
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.register(
                    name = name,
                    username = username,
                    email = email,
                    password = password,
                    inviteCode = inviteCode,
                    targetRole = targetRole,
                    placementDate = placementDate,
                )
            }
                .onSuccess { user ->
                    val targetTab = consumePendingTabOrDefault(MobileTab.Dashboard)
                    _uiState.update {
                        it.copy(
                            user = user,
                            isLoading = false,
                            authStage = AuthStage.Signup,
                            invitePreview = null,
                            currentTab = targetTab,
                        )
                    }
                    triggerWelcomeNotification(user)
                    refreshWorkspace()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to create account.",
                        )
                    }
                }
        }
    }

    fun googleAuth(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.googleAuth(idToken) }
                .onSuccess { user ->
                    val targetTab = consumePendingTabOrDefault(MobileTab.Dashboard)
                    _uiState.update {
                        it.copy(
                            user = user,
                            isLoading = false,
                            currentTab = targetTab,
                        )
                    }
                    triggerWelcomeNotification(user)
                    refreshWorkspace()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Google sign-in failed.",
                        )
                    }
                }
        }
    }

    fun handleOAuthCallback(
        code: String?,
        token: String?,
        state: String? = null,
        oauthError: String? = null,
    ) {
        viewModelScope.launch {
            if (!oauthError.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authStage = AuthStage.Login,
                        errorMessage = if (oauthError.equals("access_denied", ignoreCase = true)) {
                            "Google sign-in was cancelled."
                        } else {
                            oauthError
                        },
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            if (!token.isNullOrBlank()) {
                if (!repository.verifyAndConsumeOAuthState(state)) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authStage = AuthStage.Login,
                            errorMessage = "OAuth state mismatch. Please retry Google sign-in.",
                        )
                    }
                    return@launch
                }
                repository.saveToken(token)
                restoreSession()
            } else if (!code.isNullOrBlank()) {
                runCatching { repository.exchangeOAuthCode(code = code, state = state) }
                    .onSuccess { user ->
                        val targetTab = consumePendingTabOrDefault(MobileTab.Dashboard)
                        _uiState.update { it.copy(user = user, isLoading = false, currentTab = targetTab) }
                        triggerWelcomeNotification(user)
                        refreshWorkspace()
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authStage = AuthStage.Login,
                                errorMessage = error.message ?: "OAuth token exchange failed.",
                            )
                        }
                    }
            }
        }
    }

    fun refreshWorkspace() {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorkspaceRefreshing = true, syncWarning = null) }
            var failures = 0
            coroutineScope {
                val progressD = async { runCatching { repository.loadProgress() }.onFailure { failures++ }.getOrNull() }
                val todayTasksD = async { runCatching { repository.loadTodayTasks() }.onFailure { failures++ }.getOrNull() }
                val allTasksD = async { runCatching { repository.loadTasks() }.onFailure { failures++ }.getOrNull() }
                val historyD = async { runCatching { repository.loadMentorHistory() }.onFailure { failures++ }.getOrNull() }
                val prepPlanD = async { runCatching { repository.loadLatestPrepPlan() }.getOrNull() }
                val planHistoryD = async { runCatching { repository.loadPrepPlanHistory(10) }.getOrNull() }
                val activePowerPocketD = async { runCatching { repository.loadActivePowerPocket() }.getOrNull() }
                val assessmentsD = async { runCatching { repository.loadAssessmentsOverview() }.onFailure { failures++ }.getOrNull() }
                val pendingBaselineD = async { runCatching { repository.loadPendingBaseline() }.getOrNull() }
                val notificationsD = async { runCatching { repository.loadNotifications() }.getOrNull() }
                val profileD = async { runCatching { repository.loadUserProfile() }.getOrNull() }
                val intelD = async { runCatching { repository.loadIntelligenceOverview() }.getOrNull() }
                val revisionD = async { runCatching { repository.loadRevisionQueue() }.getOrNull() }
                val behavioralD = async { runCatching { repository.loadBehavioralState() }.getOrNull() }

                val progress = progressD.await()
                val todayTasks = todayTasksD.await()
                val allTasks = allTasksD.await()
                val history = historyD.await()
                val prepPlan = prepPlanD.await()
                val planHistory = planHistoryD.await()
                val activePowerPocket = activePowerPocketD.await()
                val assessments = assessmentsD.await()
                val pendingBaseline = pendingBaselineD.await()
                val notifications = notificationsD.await()
                val profile = profileD.await()
                val intel = intelD.await()
                val revision = revisionD.await()
                val behavioral = behavioralD.await()

                _uiState.update { current ->
                    current.copy(
                        progress = progress ?: current.progress,
                        todayTasks = todayTasks ?: current.todayTasks,
                        tasks = allTasks ?: current.tasks,
                        mentorHistory = history ?: current.mentorHistory,
                        prepPlan = prepPlan ?: current.prepPlan,
                        prepPlanHistory = planHistory ?: current.prepPlanHistory,
                        activePowerPocket = activePowerPocket,
                        assessmentsOverview = assessments ?: current.assessmentsOverview,
                        pendingBaseline = pendingBaseline ?: assessments?.pendingBaseline ?: current.pendingBaseline,
                        activeAssessment = current.activeAssessment ?: assessments?.currentSession,
                        notifications = notifications ?: current.notifications,
                        userProfile = profile ?: current.userProfile,
                        intelligenceOverview = intel ?: current.intelligenceOverview,
                        revisionQueue = revision ?: current.revisionQueue,
                        behavioralState = behavioral ?: current.behavioralState,
                        isWorkspaceRefreshing = false,
                        isLoading = false,
                        isOffline = if (failures == 0) false else current.isOffline,
                        syncWarning = if (failures > 0) "Some workspace data could not refresh. Showing latest cached state." else null,
                    )
                }
                if (activePowerPocket != null) {
                    startFocusTicker()
                }
            }
        }
    }

    private fun startFocusTicker() {
        focusTickerJob?.cancel()
        focusTickerJob = viewModelScope.launch {
            while (_uiState.value.activePowerPocket != null) {
                kotlinx.coroutines.delay(1000)
                _uiState.update { it.copy(focusElapsedSeconds = it.focusElapsedSeconds + 1) }
            }
        }
    }

    fun createTask(
        title: String,
        description: String? = null,
        category: String = "dsa",
        priority: String = "medium",
        estimatedMinutes: Int = 30,
        difficulty: String = "medium",
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.createTask(title, description, category, priority, estimatedMinutes, difficulty)
            }.onSuccess { created ->
                _uiState.update {
                    it.copy(
                        tasks = listOf(created) + it.tasks,
                        todayTasks = listOf(created) + it.todayTasks,
                        isLoading = false,
                        infoMessage = "Task created: ${created.title}",
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to create task.",
                    )
                }
            }
        }
    }

    fun toggleTaskStatus(task: TaskItem) {
        viewModelScope.launch {
            // Optimistic update
            val toggledStatus = if (task.status.equals("completed", ignoreCase = true)) "pending" else "completed"
            val optimistic = task.copy(status = toggledStatus)
            _uiState.update { state ->
                state.copy(
                    tasks = state.tasks.map { if (it.id == task.id) optimistic else it },
                    todayTasks = state.todayTasks.map { if (it.id == task.id) optimistic else it },
                )
            }
            runCatching { repository.toggleTaskStatus(task) }
                .onSuccess { updated ->
                    _uiState.update { state ->
                        state.copy(
                            tasks = state.tasks.map { if (it.id == updated.id) updated else it },
                            todayTasks = state.todayTasks.map { if (it.id == updated.id) updated else it },
                        )
                    }
                }
                .onFailure {
                    // Rollback
                    _uiState.update { state ->
                        state.copy(
                            tasks = state.tasks.map { if (it.id == task.id) task else it },
                            todayTasks = state.todayTasks.map { if (it.id == task.id) task else it },
                            errorMessage = "Failed to update task status.",
                        )
                    }
                }
        }
    }

    fun deleteTask(taskId: String) {
        val snapshotTasks = _uiState.value.tasks
        val snapshotToday = _uiState.value.todayTasks
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    tasks = state.tasks.filterNot { it.id == taskId },
                    todayTasks = state.todayTasks.filterNot { it.id == taskId },
                    infoMessage = "Task deleted.",
                )
            }
            runCatching { repository.deleteTask(taskId) }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            tasks = snapshotTasks,
                            todayTasks = snapshotToday,
                            errorMessage = err.message ?: "Could not delete task.",
                        )
                    }
                }
        }
    }

    fun updateTaskDetails(
        taskId: String,
        title: String,
        description: String?,
        category: String,
        priority: String,
        estimatedMinutes: Int,
    ) {
        viewModelScope.launch {
            val updates = buildMap<String, Any?> {
                put("title", title.trim())
                put("category", category)
                put("priority", priority)
                put("estimatedMinutes", estimatedMinutes)
                if (description != null) {
                    put("description", description.trim())
                }
            }
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.updateTask(taskId, updates) }
                .onSuccess { updated ->
                    _uiState.update { state ->
                        state.copy(
                            tasks = state.tasks.map { if (it.id == updated.id) updated else it },
                            todayTasks = state.todayTasks.map { if (it.id == updated.id) updated else it },
                            isLoading = false,
                            infoMessage = "Task updated: ${updated.title}",
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to update task.",
                        )
                    }
                }
        }
    }

    fun requestCoachHelp(topic: String, problem: String?, blockedReason: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCoachLoading = true, errorMessage = null) }
            runCatching {
                repository.getCoachHelp(topic, problem, blockedReason)
            }.onSuccess { coachResult ->
                _uiState.update {
                    it.copy(
                        coachHelp = coachResult,
                        isCoachLoading = false,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isCoachLoading = false,
                        errorMessage = error.message ?: "Coach guidance unavailable right now.",
                    )
                }
            }
        }
    }

    fun evaluateDaily(reflections: String?, focusScore: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isEvaluating = true, errorMessage = null) }
            runCatching {
                repository.evaluateDaily(reflections, focusScore)
            }.onSuccess { eval ->
                _uiState.update {
                    it.copy(
                        dailyEvaluation = eval,
                        isEvaluating = false,
                        infoMessage = "Daily evaluation complete: Score ${eval.score}",
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isEvaluating = false,
                        errorMessage = error.message ?: "Daily evaluation failed.",
                    )
                }
            }
        }
    }

    fun generatePrepPlan(
        targetRole: String = "Software Development Engineer",
        companyKey: String = "standard_sde",
        customCompanyName: String = "",
        durationMonths: Int = 3,
        timePerDay: Int = 120,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPlanGenerating = true, errorMessage = null) }
            runCatching {
                repository.generatePrepPlan(
                    targetRole = targetRole,
                    companyKey = companyKey,
                    customCompanyName = customCompanyName,
                    durationMonths = durationMonths,
                    timePerDay = timePerDay,
                )
            }
                .onSuccess { newPlan ->
                    _uiState.update {
                        it.copy(
                            prepPlan = newPlan,
                            isPlanGenerating = false,
                            infoMessage = "Fresh prep plan generated: ${newPlan.title ?: targetRole}",
                        )
                    }
                    refreshWorkspace()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isPlanGenerating = false,
                            errorMessage = error.message ?: "Failed to generate prep plan.",
                        )
                    }
                }
        }
    }

    fun activatePrepPlan(planId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPlanGenerating = true, errorMessage = null) }
            runCatching { repository.activatePrepPlan(planId) }
                .onSuccess { plan ->
                    _uiState.update { it.copy(prepPlan = plan, isPlanGenerating = false, infoMessage = "Switched active plan.") }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isPlanGenerating = false, errorMessage = err.message ?: "Unable to activate plan.") }
                }
        }
    }

    fun renamePrepPlan(planId: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPlanGenerating = true, errorMessage = null) }
            runCatching { repository.renamePrepPlan(planId, title.trim()) }
                .onSuccess { updated ->
                    _uiState.update { it.copy(prepPlan = if (it.prepPlan?.id == planId) updated else it.prepPlan, isPlanGenerating = false, infoMessage = "Plan renamed.") }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isPlanGenerating = false, errorMessage = err.message ?: "Unable to rename plan.") }
                }
        }
    }

    fun deletePrepPlan(planId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPlanGenerating = true, errorMessage = null) }
            runCatching { repository.clearPrepPlanHistory(listOf(planId)) }
                .onSuccess {
                    _uiState.update { it.copy(isPlanGenerating = false, infoMessage = "Plan removed from history.") }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isPlanGenerating = false, errorMessage = err.message ?: "Unable to remove plan.") }
                }
        }
    }

    fun engagePowerPocket(durationMinutes: Int = _uiState.value.focusTargetMinutes) {
        _uiState.update { it.copy(focusTargetMinutes = durationMinutes, focusElapsedSeconds = 0) }
        startPowerPocketForTask(null, durationMinutes)
    }

    fun engagePowerPocketForTask(task: TaskItem, durationMinutes: Int = task.estimatedMinutes.coerceIn(10, 90)) {
        _uiState.update { it.copy(focusTargetMinutes = durationMinutes, focusElapsedSeconds = 0) }
        startPowerPocketForTask(task, durationMinutes)
    }

    private fun startPowerPocketForTask(task: TaskItem?, durationMinutes: Int = 25) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBehavioralBusy = true, errorMessage = null) }
            runCatching {
                if (task != null) {
                    repository.startPowerPocket(
                        title = task.title,
                        notes = "${task.category.uppercase()} • $durationMinutes min focus sprint",
                    )
                } else {
                    val suggestion = repository.generateQuickTask()
                    repository.startPowerPocket(
                        title = suggestion.task.title,
                        notes = "${durationMinutes}m sprint • ${suggestion.suggestionLine}",
                    )
                }
            }.onSuccess { session ->
                _uiState.update {
                    it.copy(
                        activePowerPocket = session,
                        focusElapsedSeconds = 0,
                        isBehavioralBusy = false,
                        infoMessage = "Focus session started: ${session.title ?: "Focus Sprint"}",
                    )
                }
                startFocusTicker()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isBehavioralBusy = false,
                        errorMessage = error.message ?: "Unable to start focus session.",
                    )
                }
            }
        }
    }

    fun endPowerPocket() {
        val activeSession = _uiState.value.activePowerPocket ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBehavioralBusy = true, errorMessage = null) }
            runCatching { repository.endPowerPocket(activeSession.id) }
                .onSuccess {
                    focusTickerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            activePowerPocket = null,
                            focusElapsedSeconds = 0,
                            isBehavioralBusy = false,
                            infoMessage = "Focus session logged.",
                        )
                    }
                    refreshWorkspace()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isBehavioralBusy = false,
                            errorMessage = error.message ?: "Unable to end focus session.",
                        )
                    }
                }
        }
    }

    fun sendMentorMessage(message: String) {
        viewModelScope.launch {
            if (message.isBlank()) return@launch
            _uiState.update { it.copy(isMentorSending = true, errorMessage = null) }
            runCatching { repository.sendMentorMessage(message) }
                .onSuccess { reply ->
                    val deduplicated = reply.history.distinctBy { it.id }
                    val processedHistory = deduplicated.map { msg ->
                        if (msg.role.equals("assistant", true) && msg.actionProposal == null) {
                            val proposal = parseActionProposalFromText(msg.content)
                            if (proposal != null) msg.copy(actionProposal = proposal) else msg
                        } else {
                            msg
                        }
                    }
                    _uiState.update {
                        it.copy(
                            mentorHistory = processedHistory,
                            isMentorSending = false,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isMentorSending = false,
                            errorMessage = error.message ?: "Unable to contact Nocturne Mentor.",
                        )
                    }
                }
        }
    }

    fun approveAndExecuteAction(messageId: String, proposal: ActionProposal) {
        createTask(
            title = proposal.title,
            description = proposal.description,
            category = proposal.category,
            priority = proposal.priority,
            estimatedMinutes = proposal.estimatedMinutes,
        )
        _uiState.update { current ->
            val updatedHistory = current.mentorHistory.map { msg ->
                if (msg.id == messageId) msg.copy(actionExecuted = true) else msg
            }
            current.copy(
                mentorHistory = updatedHistory,
                infoMessage = "Action executed: '${proposal.title}' added to your schedule."
            )
        }
    }

    fun dismissActionProposal(messageId: String) {
        _uiState.update { current ->
            val updatedHistory = current.mentorHistory.map { msg ->
                if (msg.id == messageId) msg.copy(actionProposal = null) else msg
            }
            current.copy(mentorHistory = updatedHistory)
        }
    }

    private fun parseActionProposalFromText(content: String): ActionProposal? {
        val lower = content.lowercase()
        if (lower.contains("practice") || lower.contains("task") || lower.contains("action") || lower.contains("problem") || lower.contains("revision") || lower.contains("directive")) {
            val title = when {
                lower.contains("sliding window") -> "Practice: Sliding Window Maximum"
                lower.contains("two pointer") -> "Practice: Two Pointers & Container With Most Water"
                lower.contains("dynamic programming") || lower.contains("dp") -> "Practice: 1D Dynamic Programming (Climbing Stairs)"
                lower.contains("tree") || lower.contains("bst") -> "Practice: Binary Tree Invert & Depth"
                lower.contains("graph") || lower.contains("bfs") || lower.contains("dfs") -> "Practice: Graph BFS / Connected Components"
                lower.contains("binary search") -> "Practice: Binary Search On Answer Space"
                lower.contains("sql") || lower.contains("dbms") -> "Practice: Complex SQL Joins & Window Functions"
                lower.contains("system design") -> "Study: Scalable Cache Invalidation Architecture"
                else -> "Targeted Practice: High-Frequency Interview Patterns"
            }
            val category = if (lower.contains("sql") || lower.contains("dbms")) "Core" else if (lower.contains("system design")) "System Design" else "DSA"
            return ActionProposal(
                title = title,
                category = category,
                priority = "high",
                estimatedMinutes = 45,
                scheduledFor = "today",
                description = "Recommended by PlacePrep Copilot based on diagnostic gap analysis.",
            )
        }
        return null
    }

    fun clearMentorHistory() {
        viewModelScope.launch {
            _uiState.update { it.copy(isMentorSending = true) }
            runCatching { repository.clearMentorHistory() }
                .onSuccess {
                    _uiState.update { it.copy(mentorHistory = emptyList(), isMentorSending = false, infoMessage = "Conversation cleared.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isMentorSending = false, errorMessage = err.message ?: "Unable to clear mentor history.") }
                }
        }
    }

    // --- Assessments ---
    fun generateAssessment(type: String = "mcq", scope: String = "daily", durationMinutes: Int = 20) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAssessmentLoading = true, errorMessage = null) }
            runCatching { repository.generateAssessment(type, scope, durationMinutes) }
                .onSuccess { resp ->
                    _uiState.update {
                        it.copy(
                            pendingStartSession = resp.session,
                            isAssessmentLoading = false,
                            practiceSubTab = PracticeSubTab.Assessments,
                            currentTab = MobileTab.Practice,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAssessmentLoading = false,
                            errorMessage = err.message ?: "Create a Prep Architect plan first to generate assessments."
                        )
                    }
                }
        }
    }

    fun confirmStartAssessment(assessmentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAssessmentLoading = true, errorMessage = null) }
            runCatching { repository.startAssessment(assessmentId) }
                .onSuccess { started ->
                    _uiState.update {
                        it.copy(
                            activeAssessment = started,
                            pendingStartSession = null,
                            isAssessmentLoading = false,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isAssessmentLoading = false, errorMessage = err.message ?: "Unable to start assessment.") }
                }
        }
    }

    fun dismissPendingStartAssessment() {
        _uiState.update { it.copy(pendingStartSession = null) }
    }

    fun submitAssessment(
        assessmentId: String,
        answers: Map<String, String>,
        answerStats: Map<String, Any?> = emptyMap(),
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAssessmentLoading = true, errorMessage = null) }
            runCatching { repository.submitAssessment(assessmentId, answers, answerStats) }
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            activeAssessment = session,
                            pendingStartSession = null,
                            isAssessmentLoading = false,
                            infoMessage = "Assessment completed! Score: ${session.score?.toInt() ?: 0}%"
                        )
                    }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAssessmentLoading = false,
                            errorMessage = err.message ?: "Failed to submit assessment."
                        )
                    }
                }
        }
    }

    fun startOrResumeBaselineAssessment() {
        val baseline = _uiState.value.pendingBaseline
            ?: _uiState.value.assessmentsOverview?.pendingBaseline
        val session = _uiState.value.assessmentsOverview?.recentSessions?.find {
            it.id == baseline?.id || it.id == baseline?.sessionId
        } ?: _uiState.value.assessmentsOverview?.currentSession

        if (session != null && !session.status.equals("completed", true)) {
            if (session.startedAt.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        pendingStartSession = session,
                        currentTab = MobileTab.Practice,
                        practiceSubTab = PracticeSubTab.Assessments,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        activeAssessment = session,
                        currentTab = MobileTab.Practice,
                        practiceSubTab = PracticeSubTab.Assessments,
                    )
                }
            }
        } else {
            generateAssessment("mcq", "baseline", 20)
        }
    }

    fun closeActiveAssessment() {
        _uiState.update { it.copy(activeAssessment = null, pendingStartSession = null) }
    }

    fun applyAssessmentPlanUpdate(assessmentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAssessmentLoading = true, errorMessage = null) }
            runCatching { repository.applyPlanUpdate(assessmentId) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isAssessmentLoading = false,
                            infoMessage = "Prep Architect plan adapted with diagnostic findings."
                        )
                    }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAssessmentLoading = false,
                            errorMessage = err.message ?: "Failed to apply plan updates."
                        )
                    }
                }
        }
    }

    // --- Coding Lab & SQL ---
    fun loadCodingWorkspace() {
        viewModelScope.launch {
            coroutineScope {
                val langs = async { runCatching { repository.loadCodingLanguages() }.getOrNull() }
                val subs = async { runCatching { repository.loadCodingSubmissions() }.getOrNull() }
                val lList = langs.await()
                val sList = subs.await()
                _uiState.update {
                    it.copy(
                        codingLanguages = lList ?: it.codingLanguages,
                        codingSubmissions = sList ?: it.codingSubmissions,
                    )
                }
            }
        }
    }

    fun isSqlProblem(problem: CodingProblemSummary?): Boolean {
        if (problem == null) return false
        val hay = "${problem.title} ${problem.slug} ${problem.category ?: ""} ${problem.description ?: ""}".lowercase()
        return hay.contains("sql") || hay.contains("table:") || hay.contains("schema:") || hay.contains("select ")
    }

    fun resolveCodingProblem(slugOrTitle: String) {
        val query = slugOrTitle.trim().ifBlank { "1" }
        viewModelScope.launch {
            _uiState.update { it.copy(isCodingRunning = true, errorMessage = null) }
            runCatching { repository.resolveCodingProblem(query) }
                .onSuccess { problem ->
                    val sqlMode = isSqlProblem(problem)
                    val currentLang = _uiState.value.codingLanguage
                    val lang = when {
                        sqlMode && currentLang !in listOf("mysql", "postgresql") -> "postgresql"
                        !sqlMode && currentLang in listOf("mysql", "postgresql") -> "python"
                        else -> currentLang
                    }
                    val starter = problem.starterCode[lang]
                        ?: (if (sqlMode) problem.starterCode["mysql"] else problem.starterCode["python"])
                        ?: getDefaultStarterCode(lang)
                    _uiState.update {
                        it.copy(
                            selectedCodingProblem = problem,
                            codingLanguage = lang,
                            codingSourceCode = starter,
                            codingRunResult = null,
                            isCodingRunning = false,
                            infoMessage = "Loaded: ${problem.title}"
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isCodingRunning = false,
                            errorMessage = error.message ?: "Could not resolve problem '$query'."
                        )
                    }
                }
        }
    }

    fun setCodingLanguage(language: String) {
        val problem = _uiState.value.selectedCodingProblem
        val code = problem?.starterCode?.get(language)
            ?: getDefaultStarterCode(language)
        _uiState.update {
            it.copy(
                codingLanguage = language,
                codingSourceCode = code,
            )
        }
    }

    private fun getDefaultStarterCode(lang: String): String = when (lang.lowercase()) {
        "python" -> "class Solution:\n    def solve(self, *args):\n        # Write solution here\n        pass\n"
        "java" -> "class Main {\n    public static void main(String[] args) {\n        // Write solution here\n    }\n}\n"
        "cpp" -> "#include <bits/stdc++.h>\nusing namespace std;\n\nint main() {\n    // Write solution here\n    return 0;\n}\n"
        "c" -> "#include <stdio.h>\n\nint main(void) {\n    // Write solution here\n    return 0;\n}\n"
        "javascript" -> "function solve() {\n    // Write solution here\n}\n\nsolve();\n"
        "typescript" -> "function solve(): void {\n    // Write solution here\n}\n\nsolve();\n"
        "go" -> "package main\n\nimport \"fmt\"\n\nfunc main() {\n    // Write solution here\n    fmt.Println(\"Solution\")\n}\n"
        "rust" -> "fn main() {\n    // Write solution here\n    println!(\"Solution\");\n}\n"
        "mysql" -> "-- Write your MySQL query below\nSELECT * FROM table_name;\n"
        else -> "// Write your solution here\n"
    }

    fun updateCodingSourceCode(code: String) {
        _uiState.update { it.copy(codingSourceCode = code) }
    }

    fun runCodingSolution() {
        val problem = _uiState.value.selectedCodingProblem ?: return
        val lang = _uiState.value.codingLanguage
        val code = _uiState.value.codingSourceCode
        viewModelScope.launch {
            _uiState.update { it.copy(isCodingRunning = true, errorMessage = null) }
            runCatching {
                repository.runCodingSolution(
                    slugOrTitle = problem.slug.ifBlank { problem.title },
                    language = lang,
                    sourceCode = code
                )
            }.onSuccess { runResult ->
                _uiState.update {
                    it.copy(
                        codingRunResult = runResult,
                        isCodingRunning = false,
                        infoMessage = "Execution complete: ${runResult.status}"
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isCodingRunning = false,
                        errorMessage = error.message ?: "Failed to execute code run."
                    )
                }
            }
        }
    }

    fun submitCodingSolution() {
        val problem = _uiState.value.selectedCodingProblem ?: return
        val lang = _uiState.value.codingLanguage
        val code = _uiState.value.codingSourceCode
        viewModelScope.launch {
            _uiState.update { it.copy(isCodingRunning = true, errorMessage = null) }
            runCatching {
                repository.submitCodingSolution(
                    slugOrTitle = problem.slug.ifBlank { problem.title },
                    language = lang,
                    sourceCode = code
                )
            }.onSuccess { subResult ->
                _uiState.update {
                    it.copy(
                        codingRunResult = subResult,
                        isCodingRunning = false,
                        infoMessage = if (subResult.isSandboxExecuted == true) {
                            "Sandbox verified: ${subResult.status}"
                        } else {
                            "Static review complete (${subResult.score?.toInt() ?: 0}/100)"
                        }
                    )
                }
                loadCodingWorkspace()
                refreshWorkspace()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isCodingRunning = false,
                        errorMessage = error.message ?: "Submission failed."
                    )
                }
            }
        }
    }

    // --- PlacePrep 3.0: Intelligence & Spaced Repetition ---
    fun selectPracticeSubTab(sub: PracticeSubTab) {
        _uiState.update { it.copy(practiceSubTab = sub) }
        if (sub == PracticeSubTab.CodingLab) {
            loadCodingWorkspace()
        }
    }

    fun selectLaunchpadSubTab(sub: LaunchpadSubTab) {
        _uiState.update { it.copy(launchpadSubTab = sub) }
    }

    fun submitRevisionReview(skillKey: String, quality: Int, timeTakenSeconds: Int = 60) {
        viewModelScope.launch {
            _uiState.update { it.copy(isIntelligenceLoading = true, errorMessage = null) }
            runCatching {
                repository.submitRevisionReview(skillKey, quality, timeTakenSeconds)
                Pair(repository.loadIntelligenceOverview(), repository.loadRevisionQueue())
            }.onSuccess { (intel, queue) ->
                _uiState.update {
                    it.copy(
                        intelligenceOverview = intel,
                        revisionQueue = queue,
                        isIntelligenceLoading = false,
                        infoMessage = "Revision check saved — SM-2 schedule updated.",
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isIntelligenceLoading = false, errorMessage = err.message ?: "Failed to record review.") }
            }
        }
    }

    fun loadAdaptivePractice(skillKey: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isIntelligenceLoading = true, errorMessage = null) }
            runCatching { repository.loadAdaptivePractice(skillKey) }
                .onSuccess { drill ->
                    _uiState.update { it.copy(adaptivePractice = drill, isIntelligenceLoading = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isIntelligenceLoading = false, errorMessage = err.message ?: "Unable to load practice drill.") }
                }
        }
    }

    // --- PlacePrep 3.0: Career Launchpad ---
    fun loadLaunchpadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLaunchpadBusy = true) }
            coroutineScope {
                val appsD = async { runCatching { repository.loadApplications() }.getOrNull() }
                val compD = async { runCatching { repository.loadCompanyTracks() }.getOrNull() }
                val projD = async { runCatching { repository.loadProjectEvaluations() }.getOrNull() }
                val resD = async { runCatching { repository.loadLatestResume() }.getOrNull() }

                val apps = appsD.await()
                val comp = compD.await()
                val proj = projD.await()
                val res = resD.await()
                _uiState.update {
                    it.copy(
                        applicationsOverview = apps ?: it.applicationsOverview,
                        companyTracks = comp ?: it.companyTracks,
                        projectEvaluations = proj ?: it.projectEvaluations,
                        latestResume = res ?: it.latestResume,
                        isLaunchpadBusy = false,
                    )
                }
            }
        }
    }

    fun createApplication(companyName: String, position: String, stage: String, location: String? = null, notes: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLaunchpadBusy = true, errorMessage = null) }
            runCatching {
                repository.createApplication(
                    buildMap {
                        put("companyName", companyName.trim())
                        put("position", position.trim())
                        put("stage", stage)
                        if (!location.isNullOrBlank()) put("location", location.trim())
                        if (!notes.isNullOrBlank()) put("notes", notes.trim())
                    }
                )
            }.onSuccess { updated ->
                _uiState.update { it.copy(applicationsOverview = updated, isLaunchpadBusy = false, infoMessage = "Application added.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isLaunchpadBusy = false, errorMessage = err.message ?: "Unable to save application.") }
            }
        }
    }

    fun updateApplicationStage(id: String, stage: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLaunchpadBusy = true, errorMessage = null) }
            runCatching { repository.updateApplication(id, mapOf("stage" to stage)) }
                .onSuccess { updated ->
                    _uiState.update { it.copy(applicationsOverview = updated, isLaunchpadBusy = false, infoMessage = "Stage updated to ${stage.uppercase()}.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLaunchpadBusy = false, errorMessage = err.message ?: "Unable to update stage.") }
                }
        }
    }

    fun deleteApplication(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLaunchpadBusy = true, errorMessage = null) }
            runCatching { repository.deleteApplication(id) }
                .onSuccess { updated ->
                    _uiState.update { it.copy(applicationsOverview = updated, isLaunchpadBusy = false, infoMessage = "Application deleted.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLaunchpadBusy = false, errorMessage = err.message ?: "Unable to delete application.") }
                }
        }
    }

    fun openCompanyTrack(companyKey: String, targetRole: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLaunchpadBusy = true, errorMessage = null) }
            runCatching { repository.loadCompanyDetail(companyKey, targetRole) }
                .onSuccess { detail ->
                    _uiState.update { it.copy(selectedCompanyDetail = detail, isLaunchpadBusy = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLaunchpadBusy = false, errorMessage = err.message ?: "Unable to load company track.") }
                }
        }
    }

    fun closeCompanyDetail() {
        _uiState.update { it.copy(selectedCompanyDetail = null) }
    }

    fun evaluateProject(title: String, techStack: String, description: String, repoUrl: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLaunchpadBusy = true, errorMessage = null) }
            runCatching { repository.evaluateProject(title, techStack, description, repoUrl) }
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            projectEvaluations = listOf(created) + it.projectEvaluations.filterNot { p -> p.id == created.id },
                            isLaunchpadBusy = false,
                            infoMessage = "Project scored ${created.overallScore}/100.",
                        )
                    }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLaunchpadBusy = false, errorMessage = err.message ?: "Project evaluation failed.") }
                }
        }
    }

    fun matchResumeWithJd(resumeText: String?, targetRole: String?, jobDescription: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLaunchpadBusy = true, errorMessage = null) }
            runCatching { repository.matchResumeWithJd(resumeText, targetRole, jobDescription) }
                .onSuccess { res ->
                    _uiState.update { it.copy(resumeMatchResult = res, isLaunchpadBusy = false, infoMessage = "ATS match: ${res.atsScore}%") }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLaunchpadBusy = false, errorMessage = err.message ?: "ATS scan failed.") }
                }
        }
    }

    // --- PlacePrep 3.0: Interview Simulation Studio ---
    fun loadInterviewOverview() {
        viewModelScope.launch {
            _uiState.update { it.copy(isInterviewBusy = true) }
            runCatching { repository.loadInterviewOverview() }
                .onSuccess { overview ->
                    _uiState.update { it.copy(interviewOverview = overview, isInterviewBusy = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isInterviewBusy = false, errorMessage = err.message ?: "Unable to load interview studio.") }
                }
        }
    }

    fun startInterviewSession(mode: String, companyName: String?, focusTopic: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isInterviewBusy = true, errorMessage = null) }
            runCatching { repository.startInterviewSession(mode, _uiState.value.user?.targetRole, companyName, focusTopic) }
                .onSuccess { detail ->
                    _uiState.update { it.copy(activeInterviewSession = detail, isInterviewBusy = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isInterviewBusy = false, errorMessage = err.message ?: "Unable to start interview.") }
                }
        }
    }

    fun submitInterviewResponse(sessionId: String, answer: String, durationSeconds: Int? = null, measuredViaVoice: Boolean = false, finish: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isInterviewBusy = true, errorMessage = null) }
            runCatching { repository.respondInterviewTurn(sessionId, answer, durationSeconds, measuredViaVoice, finish) }
                .onSuccess { detail ->
                    _uiState.update { it.copy(activeInterviewSession = detail, isInterviewBusy = false) }
                    loadInterviewOverview()
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isInterviewBusy = false, errorMessage = err.message ?: "Unable to evaluate interview answer.") }
                }
        }
    }

    fun openInterviewSession(sessionId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isInterviewBusy = true, errorMessage = null) }
            runCatching { repository.loadInterviewSession(sessionId) }
                .onSuccess { detail ->
                    _uiState.update { it.copy(activeInterviewSession = detail, isInterviewBusy = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isInterviewBusy = false, errorMessage = err.message ?: "Unable to open session.") }
                }
        }
    }

    fun closeInterviewSession() {
        _uiState.update { it.copy(activeInterviewSession = null) }
    }

    // --- PlacePrep 3.0: Behavioral Psychology & Notifications ---
    fun updateStudyCommitment(dailyGoalMinutes: Int, window: String, intentionIfThen: String, preset: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBehavioralBusy = true, errorMessage = null) }
            runCatching {
                repository.updateStudyCommitment(
                    mapOf(
                        "dailyGoalMinutes" to dailyGoalMinutes,
                        "preferredWindow" to window,
                        "intentionIfThen" to intentionIfThen,
                        "focusPreset" to preset,
                    )
                )
            }.onSuccess { state ->
                _uiState.update { it.copy(behavioralState = state, isBehavioralBusy = false, infoMessage = "Study commitment saved.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBehavioralBusy = false, errorMessage = err.message ?: "Unable to save study commitment.") }
            }
        }
    }

    fun acceptRecoveryPlan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBehavioralBusy = true, errorMessage = null) }
            runCatching { repository.acceptRecoveryPlan() }
                .onSuccess { state ->
                    _uiState.update { it.copy(behavioralState = state, isBehavioralBusy = false, infoMessage = "Gentle restart task added for today.") }
                    refreshWorkspace()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBehavioralBusy = false, errorMessage = err.message ?: "Unable to start recovery plan.") }
                }
        }
    }

    fun saveWeeklyReflection(wins: String, blockers: String, adjustment: String, confidenceRating: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBehavioralBusy = true, errorMessage = null) }
            runCatching {
                repository.saveWeeklyReflection(
                    mapOf(
                        "wins" to wins,
                        "blockers" to blockers,
                        "adjustmentPlan" to adjustment,
                        "confidenceRating" to confidenceRating,
                    )
                )
            }.onSuccess { state ->
                _uiState.update { it.copy(behavioralState = state, isBehavioralBusy = false, infoMessage = "Weekly reflection recorded.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBehavioralBusy = false, errorMessage = err.message ?: "Unable to save reflection.") }
            }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            runCatching { repository.markAllNotificationsRead() }
                .onSuccess {
                    _uiState.update { s ->
                        s.copy(
                            notifications = s.notifications.map { it.copy(read = true) },
                            infoMessage = "Notifications marked as read.",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to mark notifications read.") }
                }
        }
    }

    fun updateTargetRole(targetRole: String) {
        if (targetRole.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.updateAccount(mapOf("targetRole" to targetRole.trim())) }
                .onSuccess { updatedUser ->
                    _uiState.update { it.copy(user = updatedUser, infoMessage = "Target role updated.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Unable to update target role.") }
                }
        }
    }

    private fun onTabActivated(tab: MobileTab) {
        when (tab) {
            MobileTab.Launchpad -> if (_uiState.value.applicationsOverview == null) loadLaunchpadData()
            MobileTab.Interview -> if (_uiState.value.interviewOverview == null) loadInterviewOverview()
            MobileTab.Practice -> if (_uiState.value.practiceSubTab == PracticeSubTab.CodingLab) loadCodingWorkspace()
            else -> Unit
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.sendTestNotification() }
                .onSuccess { result ->
                    val fcmReady = result["fcmReady"] as? Boolean ?: false
                    val fcmSentCount = (result["fcmSentCount"] as? Number)?.toInt() ?: 0
                    val fcmFailedCount = (result["fcmFailedCount"] as? Number)?.toInt() ?: 0
                    val fcmReason = result["fcmReason"] as? String ?: ""
                    val fcmError = result["fcmError"] as? String

                    val feedbackMessage = when {
                        !fcmReady -> {
                            if (!fcmError.isNullOrBlank()) {
                                "FCM issue: $fcmError"
                            } else {
                                "Test signal created. Remote FCM push pending server credentials in Railway."
                            }
                        }
                        fcmReason == "user_disabled_notifications" -> {
                            "Test signal created. Push skipped because notifications are disabled in your profile."
                        }
                        fcmReason == "no_registered_devices" -> {
                            "Test signal created. No active Android devices registered for this account."
                        }
                        fcmSentCount > 0 -> {
                            "Test push delivered to $fcmSentCount device(s)."
                        }
                        fcmFailedCount > 0 -> {
                            "Test signal created, but FCM delivery failed: ${fcmError ?: fcmReason}"
                        }
                        else -> {
                            "Test notification signal dispatched."
                        }
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            infoMessage = feedbackMessage,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to dispatch test notification.",
                        )
                    }
                }
        }
    }

    fun toggleNotificationPreference(field: String, enabled: Boolean) {
        val previous = _uiState.value.userProfile
        _uiState.update { state ->
            val current = state.userProfile ?: UserProfileData()
            val updatedLocal = when (field) {
                "notificationsEnabled" -> current.copy(notificationsEnabled = enabled)
                "notificationEmailEnabled" -> current.copy(notificationEmailEnabled = enabled)
                "notificationBrowserEnabled" -> current.copy(notificationBrowserEnabled = enabled)
                else -> current
            }
            state.copy(userProfile = updatedLocal)
        }
        viewModelScope.launch {
            runCatching {
                repository.updateUserProfile(mapOf(field to enabled))
            }.onSuccess { updated ->
                _uiState.update { it.copy(userProfile = updated) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        userProfile = previous,
                        errorMessage = err.message ?: "Unable to update notification preference.",
                    )
                }
            }
        }
    }

    fun setLanguage(lang: String) {
        _uiState.update { it.copy(uiLanguage = lang) }
    }

    fun switchTab(tab: MobileTab) {
        val resolved = when (tab) {
            MobileTab.Assessments -> MobileTab.Practice
            MobileTab.CodingLab -> MobileTab.Practice
            else -> tab
        }
        val sub = when (tab) {
            MobileTab.Assessments -> PracticeSubTab.Assessments
            MobileTab.CodingLab -> PracticeSubTab.CodingLab
            else -> _uiState.value.practiceSubTab
        }
        _uiState.update { it.copy(currentTab = resolved, practiceSubTab = sub, errorMessage = null, infoMessage = null) }
        onTabActivated(resolved)
    }

    fun clearInfoMessage() {
        _uiState.update { it.copy(infoMessage = null) }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun setOfflineState(offline: Boolean) {
        _uiState.update { it.copy(isOffline = offline) }
    }

    fun logout() {
        viewModelScope.launch {
            focusTickerJob?.cancel()
            if (appContext != null) {
                val token = PlacePrepNotificationManager.getCachedFcmToken(appContext)
                    ?: PlacePrepNotificationManager.getOrGenerateDeviceToken(appContext)
                runCatching { repository.unregisterDevice(token) }
            }
            repository.logout()
            hasWelcomedInSession = false
            val preservedLang = _uiState.value.uiLanguage
            _uiState.value = PlacePrepUiState(
                authStage = AuthStage.Landing,
                isBootstrapping = false,
                uiLanguage = preservedLang,
            )
        }
    }

    companion object {
        fun factory(repository: PlacePrepRepository, context: Context? = null): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PlacePrepViewModel(repository, context?.applicationContext) as T
                }
            }
    }
}
