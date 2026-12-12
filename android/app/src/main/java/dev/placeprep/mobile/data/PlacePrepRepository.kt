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

    suspend fun updateAccount(updates: Map<String, Any?>): MobileUser = runApiCall { api.updateAccount(updates).data }

    suspend fun loadProgress(): ProgressSummary = runApiCall { api.getProgressSummary().data }

    suspend fun loadTasks(status: String? = null, category: String? = null): List<TaskItem> = runApiCall {
        api.getTasks(status, category).data
    }

    suspend fun loadTodayTasks(): List<TaskItem> = runApiCall { api.getTodayTasks().data }

    suspend fun createTask(
        title: String,
        description: String? = null,
        category: String = "dsa",
        priority: String = "medium",
        estimatedMinutes: Int = 30,
        difficulty: String = "medium",
    ): TaskItem = runApiCall {
        api.createTask(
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

    suspend fun toggleTaskStatus(task: TaskItem): TaskItem = runApiCall {
        val newStatus = if (task.status.equals("completed", ignoreCase = true)) "pending" else "completed"
        api.updateTask(task.id, mapOf("status" to newStatus)).data
    }

    suspend fun updateTask(taskId: String, updates: Map<String, Any?>): TaskItem = runApiCall {
        api.updateTask(taskId, updates).data
    }

    suspend fun deleteTask(taskId: String): TaskItem = runApiCall {
        api.deleteTask(taskId).data
    }

    suspend fun loadLatestPrepPlan(): PrepPlan? = runApiCall { api.getLatestPrepPlan().data }

    suspend fun loadPrepPlanHistory(limit: Int = 10): List<PrepPlan> = runApiCall { api.getPrepPlanHistory(limit).data }

    suspend fun activatePrepPlan(planId: String): PrepPlan = runApiCall {
        api.activatePrepPlan(mapOf("planId" to planId)).data
    }

    suspend fun renamePrepPlan(planId: String, title: String): PrepPlan = runApiCall {
        api.renamePrepPlan(mapOf("planId" to planId, "title" to title)).data
    }

    suspend fun clearPrepPlanHistory(planIds: List<String>? = null): Map<String, Any?> = runApiCall {
        val joined = planIds?.takeIf { it.isNotEmpty() }?.joinToString(",")
        api.clearPrepPlanHistory(joined).data
    }

    suspend fun generatePrepPlan(
        targetRole: String = "Software Development Engineer",
        companyKey: String = "standard_sde",
        customCompanyName: String = "",
        durationMonths: Int = 3,
        timePerDay: Int = 120,
    ): PrepPlan = runApiCall {
        api.generatePrepPlan(
            mapOf(
                "targetRole" to targetRole,
                "companyKey" to companyKey,
                "customCompanyName" to customCompanyName,
                "durationMonths" to durationMonths,
                "timePerDay" to timePerDay,
            )
        ).data
    }

    suspend fun loadActivePowerPocket(): PowerPocketSession? = runApiCall { api.getActivePowerPocket().data }

    suspend fun generateQuickTask(): AiQuickTaskResult = runApiCall { api.generateQuickTask().data }

    suspend fun startPowerPocket(title: String?, notes: String?): PowerPocketSession = runApiCall {
        api.startPowerPocket(
            PowerPocketStartRequest(
                title = title,
                notes = notes,
                source = "ai",
            )
        ).data
    }

    suspend fun endPowerPocket(sessionId: String): PowerPocketSession = runApiCall {
        api.endPowerPocket(sessionId).data
    }

    suspend fun getCoachHelp(topic: String, problem: String?, blockedReason: String?): AiStuckHelpResponse = runApiCall {
        api.getCoachHelp(
            AiStuckHelpRequest(
                topic = topic,
                problem = problem,
                blockedReason = blockedReason,
            )
        ).data
    }

    suspend fun evaluateDaily(reflections: String?, focusScore: Int): AiDailyEvaluationResponse = runApiCall {
        api.evaluateDaily(
            AiDailyEvaluationRequest(
                reflections = reflections,
                focusScore = focusScore,
            )
        ).data
    }

    suspend fun loadMentorHistory(): List<MentorMessage> = runApiCall { api.getMentorHistory().data }

    suspend fun sendMentorMessage(message: String): MentorReply = runApiCall {
        api.sendMentorMessage(MentorMessageRequest(message)).data
    }

    suspend fun clearMentorHistory() = runApiCall {
        api.clearMentorHistory()
    }

    suspend fun loadAssessmentsOverview(): AssessmentOverview = runApiCall { api.getAssessmentsOverview().data }

    suspend fun startAssessment(assessmentId: String): AssessmentSessionData = runApiCall {
        api.startAssessment(assessmentId).data
    }

    suspend fun generateAssessment(
        type: String = "mcq",
        scope: String = "daily",
        durationMinutes: Int = 20,
    ): GenerateAssessmentResponse = runApiCall {
        api.generateAssessment(
            mapOf(
                "assessmentType" to type,
                "assessmentScope" to scope,
                "durationMinutes" to durationMinutes,
            )
        ).data
    }

    suspend fun submitAssessment(
        assessmentId: String,
        answers: Map<String, String>,
        answerStats: Map<String, Any?> = emptyMap(),
    ): AssessmentSessionData = runApiCall {
        api.submitAssessment(
            assessmentId,
            mapOf("answers" to answers, "answerStats" to answerStats),
        ).data
    }

    suspend fun deleteAssessment(assessmentId: String): Map<String, Any?> = runApiCall {
        api.deleteAssessment(assessmentId).data
    }

    suspend fun applyPlanUpdate(assessmentId: String): Map<String, Any?> = runApiCall {
        api.applyPlanUpdate(assessmentId).data
    }

    suspend fun loadCodingLanguages(): List<CodingLanguageInfo> = runApiCall {
        api.getCodingLanguages().data
    }

    suspend fun resolveCodingProblem(slugOrTitle: String): CodingProblemSummary = runApiCall {
        api.resolveCodingProblem(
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
    ): CodingRunResult = runApiCall {
        api.runCode(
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
        taskId: String? = null,
    ): CodingRunResult = runApiCall {
        val body = mutableMapOf<String, Any?>(
            "slug" to slugOrTitle,
            "title" to slugOrTitle,
            "language" to language,
            "sourceCode" to sourceCode,
            "stdin" to stdin,
            "expectedOutput" to expectedOutput,
        )
        if (!taskId.isNullOrBlank()) body["taskId"] = taskId
        api.submitCode(body).data
    }

    suspend fun loadCodingSubmissions(limit: Int = 15): List<CodingRunResult> = runApiCall {
        api.getCodingSubmissions(limit).data
    }

    // --- PlacePrep 3.0 Repositories ---
    suspend fun loadIntelligenceOverview(): IntelligenceOverview = runApiCall { api.getIntelligenceOverview().data }
    suspend fun loadRevisionQueue(): RevisionQueueResponse = runApiCall { api.getRevisionQueue().data }
    suspend fun submitRevisionReview(
        skillKey: String,
        quality: Int,
        timeTakenSeconds: Int = 60,
        mistakeTag: String? = null,
    ): Map<String, Any?> = runApiCall {
        api.submitRevisionReview(
            mapOf(
                "skillKey" to skillKey,
                "quality" to quality,
                "timeTakenSeconds" to timeTakenSeconds,
                "mistakeTag" to mistakeTag,
            )
        ).data
    }
    suspend fun loadAdaptivePractice(skillKey: String? = null): AdaptivePracticeResponse = runApiCall {
        api.getAdaptivePractice(skillKey).data
    }

    suspend fun loadApplications(): ApplicationsOverviewResponse = runApiCall { api.getApplications().data }
    suspend fun createApplication(payload: Map<String, Any?>): ApplicationsOverviewResponse = runApiCall {
        api.createApplication(payload).data
    }
    suspend fun updateApplication(id: String, payload: Map<String, Any?>): ApplicationsOverviewResponse = runApiCall {
        api.updateApplication(id, payload).data
    }
    suspend fun deleteApplication(id: String): ApplicationsOverviewResponse = runApiCall {
        api.deleteApplication(id).data
    }

    suspend fun loadCompanyTracks(): CompanyTracksResponse = runApiCall { api.getCompanyTracks().data }
    suspend fun loadCompanyDetail(companyKey: String, targetRole: String? = null): CompanyTrackDetail = runApiCall {
        api.getCompanyDetail(companyKey, targetRole).data
    }

    suspend fun loadProjectEvaluations(): List<ProjectEvaluationItem> = runApiCall { api.getProjectEvaluations().data }
    suspend fun evaluateProject(title: String, techStack: String, description: String, repoUrl: String?): ProjectEvaluationItem = runApiCall {
        api.evaluateProject(
            mapOf(
                "projectTitle" to title,
                "techStack" to techStack,
                "description" to description,
                "repoUrl" to repoUrl,
            )
        ).data
    }
    suspend fun deleteProjectEvaluation(id: String): Map<String, Any?> = runApiCall { api.deleteProjectEvaluation(id).data }

    suspend fun loadLatestResume(): ResumeRecord = runApiCall { api.getLatestResume().data }
    suspend fun matchResumeWithJd(resumeText: String?, targetRole: String?, jobDescription: String): ResumeMatchResult = runApiCall {
        api.matchResumeWithJd(
            mapOf(
                "resumeText" to resumeText,
                "targetRole" to targetRole,
                "jobDescription" to jobDescription,
            )
        ).data
    }

    suspend fun loadInterviewOverview(): InterviewOverviewResponse = runApiCall { api.getInterviewOverview().data }
    suspend fun startInterviewSession(mode: String, targetRole: String?, companyName: String?, focusTopic: String?): InterviewSessionDetail = runApiCall {
        api.startInterviewSession(
            mapOf(
                "mode" to mode,
                "targetRole" to targetRole,
                "companyName" to companyName,
                "focusTopic" to focusTopic,
            )
        ).data
    }
    suspend fun loadInterviewSession(id: String): InterviewSessionDetail = runApiCall { api.getInterviewSession(id).data }
    suspend fun respondInterviewTurn(
        sessionId: String,
        answer: String,
        durationSeconds: Int? = null,
        measuredViaVoice: Boolean = false,
        finishSession: Boolean = false,
    ): InterviewSessionDetail = runApiCall {
        val speech = mutableMapOf<String, Any?>("measuredViaVoice" to measuredViaVoice)
        if (durationSeconds != null && durationSeconds > 0) {
            speech["durationSeconds"] = durationSeconds
        }
        api.respondInterviewTurn(
            sessionId,
            mapOf(
                "answer" to answer,
                "speechMetrics" to speech,
                "finishSession" to finishSession,
            )
        ).data
    }
    suspend fun completeInterviewSession(sessionId: String): InterviewSessionDetail = runApiCall {
        api.completeInterviewSession(sessionId).data
    }
    suspend fun deleteInterviewSession(sessionId: String): Map<String, Any?> = runApiCall {
        api.deleteInterviewSession(sessionId).data
    }

    suspend fun loadBehavioralState(): BehavioralStateResponse = runApiCall { api.getBehavioralState().data }
    suspend fun updateStudyCommitment(payload: Map<String, Any?>): BehavioralStateResponse = runApiCall {
        api.updateStudyCommitment(payload).data
    }
    suspend fun acceptRecoveryPlan(): BehavioralStateResponse = runApiCall { api.acceptRecoveryPlan().data }
    suspend fun saveWeeklyReflection(payload: Map<String, Any?>): BehavioralStateResponse = runApiCall {
        api.saveWeeklyReflection(payload).data
    }

    suspend fun markNotificationRead(id: String): Map<String, Any?> = runApiCall { api.markNotificationRead(id).data }
    suspend fun markAllNotificationsRead(): Map<String, Any?> = runApiCall { api.markAllNotificationsRead().data }

    fun saveToken(token: String) {
        sessionStore.setRememberSession(true)
        sessionStore.saveToken(token)
    }

    fun verifyAndConsumeOAuthState(returnedState: String?): Boolean {
        val expected = sessionStore.getPendingOAuthState()
        sessionStore.clearPendingOAuth()
        return !expected.isNullOrBlank() && returnedState == expected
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
