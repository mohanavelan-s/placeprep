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

data class PlacePrepUiState(
    val user: MobileUser? = null,
    val progress: ProgressSummary? = null,
    val tasks: List<TaskItem> = emptyList(),
    val todayTasks: List<TaskItem> = emptyList(),
    val prepPlan: PrepPlan? = null,
    val activePowerPocket: PowerPocketSession? = null,
    val quickTask: AiQuickTaskResult? = null,
    val mentorHistory: List<MentorMessage> = emptyList(),
    val coachHelp: AiStuckHelpResponse? = null,
    val isCoachLoading: Boolean = false,
    val dailyEvaluation: AiDailyEvaluationResponse? = null,
    val isEvaluating: Boolean = false,
    val assessmentsOverview: AssessmentOverview? = null,
    val activeAssessment: AssessmentSessionData? = null,
    val isAssessmentLoading: Boolean = false,
    val pendingBaseline: PendingBaselineSummary? = null,
    val notifications: List<NotificationItem> = emptyList(),
    val userProfile: UserProfileData? = null,
    val selectedCodingProblem: CodingProblemSummary? = null,
    val codingRunResult: CodingRunResult? = null,
    val isCodingRunning: Boolean = false,
    val codingLanguage: String = "python",
    val codingSourceCode: String = "",
    val currentTab: MobileTab = MobileTab.Dashboard,
    val authStage: AuthStage = AuthStage.Landing,
    val isBootstrapping: Boolean = true,
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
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
    Dashboard,      // Command Chamber
    Tasks,          // Tasks
    Architect,      // Prep Architect
    Assessments,    // Assessments
    CodingLab,      // Coding Lab
    Progress,       // Analytics
    Mentor,         // Nocturne Mentor
    Settings,       // Settings & Profile
}

class PlacePrepViewModel(
    private val repository: PlacePrepRepository,
    private val appContext: Context? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlacePrepUiState(isLoading = true))
    val uiState: StateFlow<PlacePrepUiState> = _uiState.asStateFlow()

    private var hasWelcomedInSession = false
    private var pendingTab: MobileTab? = null
    private var invitePreviewJob: kotlinx.coroutines.Job? = null

    fun navigateToRoute(tab: MobileTab) {
        if (_uiState.value.user != null) {
            switchTab(tab)
        } else {
            pendingTab = tab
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
                        _uiState.update {
                            PlacePrepUiState(
                                isLoading = false,
                                isBootstrapping = false,
                                authStage = AuthStage.Landing,
                            )
                        }
                    } else {
                        val targetTab = consumePendingTabOrDefault(MobileTab.Dashboard)
                        _uiState.update { it.copy(user = user, isBootstrapping = false, currentTab = targetTab) }
                        triggerWelcomeNotification(user)
                        refreshWorkspace()
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        PlacePrepUiState(
                            isLoading = false,
                            isBootstrapping = false,
                            authStage = AuthStage.Landing,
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
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                coroutineScope {
                    val progressDeferred = async { runCatching { repository.loadProgress() }.getOrNull() }
                    val todayTasksDeferred = async { runCatching { repository.loadTodayTasks() }.getOrDefault(emptyList()) }
                    val allTasksDeferred = async { runCatching { repository.loadTasks() }.getOrDefault(emptyList()) }
                    val historyDeferred = async { runCatching { repository.loadMentorHistory() }.getOrDefault(emptyList()) }
                    val prepPlanDeferred = async { runCatching { repository.loadLatestPrepPlan() }.getOrNull() }
                    val activePowerPocketDeferred = async { runCatching { repository.loadActivePowerPocket() }.getOrNull() }
                    val assessmentsDeferred = async { runCatching { repository.loadAssessmentsOverview() }.getOrNull() }
                    val notificationsDeferred = async { runCatching { repository.loadNotifications() }.getOrDefault(emptyList()) }
                    val profileDeferred = async { runCatching { repository.loadUserProfile() }.getOrNull() }

                    val progress = progressDeferred.await()
                    val todayTasks = todayTasksDeferred.await()
                    val allTasks = allTasksDeferred.await()
                    val history = historyDeferred.await()
                    val prepPlan = prepPlanDeferred.await()
                    val activePowerPocket = activePowerPocketDeferred.await()
                    val assessments = assessmentsDeferred.await()
                    val notifications = notificationsDeferred.await()
                    val profile = profileDeferred.await()

                    WorkspaceBundle(
                        progress = progress,
                        todayTasks = todayTasks,
                        allTasks = allTasks,
                        history = history,
                        prepPlan = prepPlan,
                        activePowerPocket = activePowerPocket,
                        assessments = assessments,
                        notifications = notifications,
                        profile = profile,
                    )
                }
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        progress = result.progress ?: it.progress,
                        todayTasks = result.todayTasks,
                        tasks = result.allTasks,
                        mentorHistory = result.history,
                        prepPlan = result.prepPlan ?: it.prepPlan,
                        activePowerPocket = result.activePowerPocket,
                        assessmentsOverview = result.assessments ?: it.assessmentsOverview,
                        pendingBaseline = result.assessments?.pendingBaseline ?: it.pendingBaseline,
                        activeAssessment = it.activeAssessment ?: result.assessments?.currentSession,
                        notifications = result.notifications,
                        userProfile = result.profile ?: it.userProfile,
                        isLoading = false,
                        isOffline = false,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to sync workspace.",
                    )
                }
            }
        }
    }

    private data class WorkspaceBundle(
        val progress: ProgressSummary?,
        val todayTasks: List<TaskItem>,
        val allTasks: List<TaskItem>,
        val history: List<MentorMessage>,
        val prepPlan: PrepPlan?,
        val activePowerPocket: PowerPocketSession?,
        val assessments: AssessmentOverview?,
        val notifications: List<NotificationItem>,
        val profile: UserProfileData?,
    )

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
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    tasks = state.tasks.filterNot { it.id == taskId },
                    todayTasks = state.todayTasks.filterNot { it.id == taskId },
                    infoMessage = "Task deleted.",
                )
            }
            runCatching { repository.deleteTask(taskId) }
                .onFailure {
                    refreshWorkspace()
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
        companyKey: String = "google",
        customCompanyName: String = "Google",
        durationMonths: Int = 3,
        timePerDay: Int = 120,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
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
                            isLoading = false,
                            infoMessage = "Fresh prep plan generated: ${newPlan.title ?: targetRole}",
                        )
                    }
                    refreshWorkspace()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to generate prep plan.",
                        )
                    }
                }
        }
    }

    fun engagePowerPocket() {
        startPowerPocketForTask(null)
    }

    fun engagePowerPocketForTask(task: TaskItem) {
        startPowerPocketForTask(task)
    }

    private fun startPowerPocketForTask(task: TaskItem?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                if (task != null) {
                    repository.startPowerPocket(
                        title = task.title,
                        notes = "${task.category.uppercase()} • ${task.estimatedMinutes} min focus sprint",
                    )
                } else {
                    val suggestion = repository.generateQuickTask()
                    repository.startPowerPocket(
                        title = suggestion.task.title,
                        notes = suggestion.suggestionLine,
                    )
                }
            }.onSuccess { session ->
                _uiState.update {
                    it.copy(
                        activePowerPocket = session,
                        isLoading = false,
                        infoMessage = "Focus session started: ${session.title ?: "Power Pocket"}",
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to start focus session.",
                    )
                }
            }
        }
    }

    fun endPowerPocket() {
        val activeSession = _uiState.value.activePowerPocket ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.endPowerPocket(activeSession.id) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            activePowerPocket = null,
                            isLoading = false,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to end Power Pocket.",
                        )
                    }
                }
        }
    }

    fun sendMentorMessage(message: String) {
        viewModelScope.launch {
            if (message.isBlank()) return@launch
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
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
                            isLoading = false,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to contact PlacePrep Copilot.",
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
            runCatching { repository.clearMentorHistory() }
            _uiState.update { it.copy(mentorHistory = emptyList()) }
        }
    }

    // --- Assessments ---
    fun generateAssessment(type: String = "mcq") {
        viewModelScope.launch {
            _uiState.update { it.copy(isAssessmentLoading = true, errorMessage = null) }
            runCatching { repository.generateAssessment(type) }
                .onSuccess { resp ->
                    _uiState.update {
                        it.copy(
                            activeAssessment = resp.session,
                            isAssessmentLoading = false,
                            infoMessage = "Diagnostic assessment session generated."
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

    fun submitAssessment(assessmentId: String, answers: Map<String, String>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAssessmentLoading = true, errorMessage = null) }
            runCatching { repository.submitAssessment(assessmentId, answers) }
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            activeAssessment = session,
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
            _uiState.update {
                it.copy(
                    activeAssessment = session,
                    currentTab = MobileTab.Assessments,
                    infoMessage = "Diagnostic baseline loaded. Complete the 7 diagnostic questions."
                )
            }
        } else {
            generateAssessment("mcq")
            switchTab(MobileTab.Assessments)
        }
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

    // --- Coding Lab ---
    fun resolveCodingProblem(slugOrTitle: String) {
        val query = slugOrTitle.trim().ifBlank { "1" }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.resolveCodingProblem(query) }
                .onSuccess { problem ->
                    val lang = _uiState.value.codingLanguage
                    val starter = problem.starterCode[lang]
                        ?: problem.starterCode["python"]
                        ?: getDefaultStarterCode(lang)
                    _uiState.update {
                        it.copy(
                            selectedCodingProblem = problem,
                            codingSourceCode = starter,
                            codingRunResult = null,
                            isLoading = false,
                            infoMessage = "Loaded: #${problem.number ?: ""} ${problem.title}"
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Could not find LeetCode problem '$query'. Please verify the number."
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
                        infoMessage = "Submission evaluated: Score ${subResult.score?.toInt() ?: 0}/100"
                    )
                }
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
        viewModelScope.launch {
            runCatching {
                repository.updateUserProfile(mapOf(field to enabled))
            }.onSuccess { updated ->
                _uiState.update { it.copy(userProfile = updated) }
            }
        }
    }

    fun setLanguage(lang: String) {
        _uiState.update { it.copy(uiLanguage = lang) }
    }

    fun switchTab(tab: MobileTab) {
        _uiState.update { it.copy(currentTab = tab, errorMessage = null, infoMessage = null) }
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
            if (appContext != null) {
                val token = PlacePrepNotificationManager.getCachedFcmToken(appContext)
                    ?: PlacePrepNotificationManager.getOrGenerateDeviceToken(appContext)
                runCatching { repository.unregisterDevice(token) }
            }
            repository.logout()
            hasWelcomedInSession = false
            _uiState.value = PlacePrepUiState(
                authStage = AuthStage.Landing,
                isBootstrapping = false,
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
