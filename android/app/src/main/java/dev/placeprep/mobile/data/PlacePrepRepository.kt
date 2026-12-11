package dev.placeprep.mobile.data

import com.google.gson.JsonParser
import retrofit2.HttpException

class PlacePrepRepository(
    private val sessionStore: SecureSessionStore,
) {
    private val api = PlacePrepApi.create(sessionStore)

    private inline fun <T> runApiCall(block: () -> T): T {
        return try {
            block()
        } catch (http: HttpException) {
            throw IllegalStateException(extractApiErrorMessage(http), http)
        }
    }

    private fun extractApiErrorMessage(http: HttpException): String {
        val raw = runCatching { http.response()?.errorBody()?.string() }.getOrNull()
        if (!raw.isNullOrBlank()) {
            runCatching {
                val obj = JsonParser.parseString(raw).asJsonObject
                val errorsEl = obj.get("errors")
                if (errorsEl != null && errorsEl.isJsonObject) {
                    val firstError = errorsEl.asJsonObject.entrySet().firstOrNull()?.value?.asString
                    if (!firstError.isNullOrBlank()) {
                        return firstError
                    }
                }
                val message = obj.get("message")?.asString
                if (!message.isNullOrBlank()) {
                    return message
                }
            }
        }
        return "Request failed (${http.code()})."
    }

    suspend fun register(
        name: String,
        username: String? = null,
        email: String,
        password: String,
        inviteCode: String? = null,
        targetRole: String? = null,
        placementDate: String? = null,
    ): MobileUser = runApiCall {
        val session = api.register(
            RegisterRequest(
                name = name.trim(),
                username = username?.trim()?.takeIf { it.isNotEmpty() },
                email = email.trim(),
                password = password,
                inviteCode = inviteCode?.trim()?.takeIf { it.isNotEmpty() },
                targetRole = targetRole?.trim()?.takeIf { it.isNotEmpty() },
                placementDate = placementDate?.trim()?.takeIf { it.isNotEmpty() },
            )
        ).data
        sessionStore.setRememberSession(true)
        sessionStore.saveToken(session.token)
        session.user
    }

    suspend fun login(identifier: String, password: String, rememberMe: Boolean = true): MobileUser = runApiCall {
        val session = api.login(LoginRequest(identifier = identifier.trim(), password = password)).data
        sessionStore.setRememberSession(rememberMe)
        sessionStore.saveToken(session.token)
        session.user
    }

    suspend fun previewInvite(code: String): InvitePreviewResponse = runApiCall {
        api.previewInvite(code.trim()).data
    }

    suspend fun googleAuth(idToken: String): MobileUser = runApiCall {
        val session = api.googleAuth(GoogleAuthRequest(idToken = idToken)).data
        sessionStore.setRememberSession(true)
        sessionStore.saveToken(session.token)
        session.user
    }

    suspend fun logout() {
        sessionStore.saveToken(null)
        sessionStore.clearPendingOAuth()
    }

    suspend fun restoreUser(): MobileUser? {
        if (!sessionStore.isRememberSession()) {
            sessionStore.saveToken(null)
            return null
        }
        val token = sessionStore.getToken() ?: return null
        if (token.isBlank()) {
            return null
        }
        return runCatching { api.getMe().data }
            .getOrElse { err ->
                if (err is HttpException && (err.code() == 401 || err.code() == 403)) {
                    sessionStore.saveToken(null)
                    null
                } else {
                    throw err
                }
            }
    }

    suspend fun loadProgress(): ProgressSummary = api.getProgressSummary().data

    suspend fun loadTasks(status: String? = null, category: String? = null): List<TaskItem> {
        return api.getTasks(status, category).data
    }

    suspend fun loadTodayTasks(): List<TaskItem> = api.getTodayTasks().data

    suspend fun createTask(
        title: String,
        description: String? = null,
        category: String = "dsa",
        priority: String = "medium",
        estimatedMinutes: Int = 30,
        difficulty: String = "medium",
    ): TaskItem {
        return api.createTask(
            CreateTaskRequest(
                title = title,
                description = description,
                category = category,
                priority = priority,
                estimatedMinutes = estimatedMinutes,
                difficulty = difficulty,
            )
        ).data
    }

    suspend fun toggleTaskStatus(task: TaskItem): TaskItem {
        val newStatus = if (task.status.equals("completed", ignoreCase = true)) "pending" else "completed"
        return api.updateTask(task.id, mapOf("status" to newStatus)).data
    }

    suspend fun updateTask(taskId: String, updates: Map<String, Any?>): TaskItem {
        return api.updateTask(taskId, updates).data
    }

    suspend fun deleteTask(taskId: String): TaskItem {
        return api.deleteTask(taskId).data
    }

    suspend fun loadLatestPrepPlan(): PrepPlan? = api.getLatestPrepPlan().data

    suspend fun generatePrepPlan(
        targetRole: String = "Software Development Engineer",
        companyKey: String = "google",
        customCompanyName: String = "Google",
        durationMonths: Int = 3,
        timePerDay: Int = 120,
    ): PrepPlan {
        return api.generatePrepPlan(
            mapOf(
                "targetRole" to targetRole,
                "companyKey" to companyKey,
                "customCompanyName" to customCompanyName,
                "durationMonths" to durationMonths,
                "timePerDay" to timePerDay,
            )
        ).data
    }

    suspend fun loadActivePowerPocket(): PowerPocketSession? = api.getActivePowerPocket().data

    suspend fun generateQuickTask(): AiQuickTaskResult = api.generateQuickTask().data

    suspend fun startPowerPocket(title: String?, notes: String?): PowerPocketSession {
        return api.startPowerPocket(
            PowerPocketStartRequest(
                title = title,
                notes = notes,
                source = "ai",
            )
        ).data
    }

    suspend fun endPowerPocket(sessionId: String): PowerPocketSession {
        return api.endPowerPocket(sessionId).data
    }

    suspend fun getCoachHelp(topic: String, problem: String?, blockedReason: String?): AiStuckHelpResponse {
        return api.getCoachHelp(
            AiStuckHelpRequest(
                topic = topic,
                problem = problem,
                blockedReason = blockedReason,
            )
        ).data
    }

    suspend fun evaluateDaily(reflections: String?, focusScore: Int): AiDailyEvaluationResponse {
        return api.evaluateDaily(
            AiDailyEvaluationRequest(
                reflections = reflections,
                focusScore = focusScore,
            )
        ).data
    }

    suspend fun loadMentorHistory(): List<MentorMessage> = api.getMentorHistory().data

    suspend fun sendMentorMessage(message: String): MentorReply {
        return api.sendMentorMessage(MentorMessageRequest(message)).data
    }

    suspend fun clearMentorHistory() {
        api.clearMentorHistory()
    }

    suspend fun loadAssessmentsOverview(): AssessmentOverview = api.getAssessmentsOverview().data

    suspend fun generateAssessment(type: String = "mcq", durationMinutes: Int = 20): GenerateAssessmentResponse {
        return api.generateAssessment(
            mapOf(
                "assessmentType" to type,
                "durationMinutes" to durationMinutes,
            )
        ).data
    }

    suspend fun submitAssessment(assessmentId: String, answers: Map<String, String>): AssessmentSessionData {
        return api.submitAssessment(assessmentId, mapOf("answers" to answers)).data
    }

    suspend fun applyPlanUpdate(assessmentId: String): Map<String, Any?> {
        return api.applyPlanUpdate(assessmentId).data
    }

    suspend fun resolveCodingProblem(slugOrTitle: String): CodingProblemSummary {
        return api.resolveCodingProblem(
            mapOf(
                "query" to slugOrTitle,
                "slug" to slugOrTitle,
                "number" to slugOrTitle,
                "problemNumber" to slugOrTitle,
                "title" to slugOrTitle
            )
        ).data
    }

    suspend fun runCodingSolution(
        slugOrTitle: String,
        language: String,
        sourceCode: String,
        stdin: String = "",
        expectedOutput: String = "",
    ): CodingRunResult {
        return api.runCode(
            mapOf(
                "slug" to slugOrTitle,
                "title" to slugOrTitle,
                "language" to language,
                "sourceCode" to sourceCode,
                "stdin" to stdin,
                "expectedOutput" to expectedOutput,
            )
        ).data
    }

    suspend fun submitCodingSolution(
        slugOrTitle: String,
        language: String,
        sourceCode: String,
        stdin: String = "",
        expectedOutput: String = "",
    ): CodingRunResult {
        return api.submitCode(
            mapOf(
                "slug" to slugOrTitle,
                "title" to slugOrTitle,
                "language" to language,
                "sourceCode" to sourceCode,
                "stdin" to stdin,
                "expectedOutput" to expectedOutput,
            )
        ).data
    }

    fun saveToken(token: String) {
        sessionStore.setRememberSession(true)
        sessionStore.saveToken(token)
    }

    fun verifyAndConsumeOAuthState(returnedState: String?): Boolean {
        val expected = sessionStore.getPendingOAuthState()
        sessionStore.clearPendingOAuth()
        return expected.isNullOrBlank() || returnedState == expected
    }

    suspend fun exchangeOAuthCode(
        code: String,
        state: String? = null,
        clientId: String = "placeprep-mobile-app",
        redirectUri: String = "placeprep://oauth/callback",
    ): MobileUser = runApiCall {
        val expectedState = sessionStore.getPendingOAuthState()
        val storedVerifier = sessionStore.getPendingOAuthVerifier()
        sessionStore.clearPendingOAuth()

        if (!expectedState.isNullOrBlank() && state != expectedState) {
            throw IllegalStateException("OAuth state mismatch. Please restart Google sign-in.")
        }
        val verifier = storedVerifier?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Missing OAuth PKCE session. Please restart Google sign-in.")

        val resp = api.exchangeOAuthToken(
            mapOf(
                "grant_type" to "authorization_code",
                "code" to code,
                "client_id" to clientId,
                "redirect_uri" to redirectUri,
                "code_verifier" to verifier,
            )
        )
        val token = resp.access_token
        if (!token.isNullOrBlank()) {
            sessionStore.setRememberSession(true)
            sessionStore.saveToken(token)
        }
        resp.user ?: api.getMe().data
    }

    suspend fun loadNotifications(): List<NotificationItem> = api.listNotifications().data

    suspend fun syncNotifications(): NotificationSyncResult = api.syncNotifications()

    suspend fun sendTestNotification(): Map<String, Any?> = api.testPushNotification().data

    suspend fun registerDevice(token: String): Map<String, Any?> {
        return api.registerDevice(
            DeviceRegistrationRequest(
                deviceToken = token,
                deviceType = "android",
                appVersion = dev.placeprep.mobile.BuildConfig.VERSION_NAME,
                deviceModel = android.os.Build.MODEL,
                osVersion = android.os.Build.VERSION.RELEASE,
            )
        ).data
    }

    suspend fun unregisterDevice(token: String): Map<String, Any?> {
        return api.unregisterDevice(token).data
    }

    suspend fun loadPendingBaseline(): PendingBaselineSummary = api.getPendingBaseline().data

    suspend fun loadUserProfile(): UserProfileData = api.getUserProfile().data

    suspend fun updateUserProfile(updates: Map<String, Any?>): UserProfileData = api.updateUserProfile(updates).data
}
