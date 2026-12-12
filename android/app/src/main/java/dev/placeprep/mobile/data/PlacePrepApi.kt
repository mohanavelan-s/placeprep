package dev.placeprep.mobile.data

import dev.placeprep.mobile.BuildConfig
import java.net.InetAddress
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface PlacePrepApi {

    // --- Authentication ---
    @POST("auth/register")
    suspend fun register(@Body payload: RegisterRequest): ApiEnvelope<AuthSession>

    @POST("auth/login")
    suspend fun login(@Body payload: LoginRequest): ApiEnvelope<AuthSession>

    @POST("auth/google")
    suspend fun googleAuth(@Body payload: GoogleAuthRequest): ApiEnvelope<AuthSession>

    @GET("auth/me")
    suspend fun getMe(): ApiEnvelope<MobileUser>

    @PATCH("auth/me")
    suspend fun updateAccount(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<MobileUser>

    @GET("invites/preview")
    suspend fun previewInvite(@Query("code") code: String): ApiEnvelope<InvitePreviewResponse>

    // --- Progress & Diagnostics ---
    @GET("progress/summary")
    suspend fun getProgressSummary(): ApiEnvelope<ProgressSummary>

    // --- Tasks ---
    @GET("tasks")
    suspend fun getTasks(
        @Query("status") status: String? = null,
        @Query("category") category: String? = null,
    ): ApiEnvelope<List<TaskItem>>

    @GET("tasks/today")
    suspend fun getTodayTasks(): ApiEnvelope<List<TaskItem>>

    @POST("tasks")
    suspend fun createTask(@Body task: CreateTaskRequest): ApiEnvelope<TaskItem>

    @PATCH("tasks/{id}")
    suspend fun updateTask(
        @Path("id") id: String,
        @Body updates: Map<String, @JvmSuppressWildcards Any?>,
    ): ApiEnvelope<TaskItem>

    @DELETE("tasks/{id}")
    suspend fun deleteTask(@Path("id") id: String): ApiEnvelope<TaskItem>

    // --- Prep Architect & AI Plans ---
    @GET("ai/prep-architect/latest")
    suspend fun getLatestPrepPlan(): ApiEnvelope<PrepPlan?>

    @GET("ai/prep-architect/history")
    suspend fun getPrepPlanHistory(@Query("limit") limit: Int = 10): ApiEnvelope<List<PrepPlan>>

    @POST("ai/prep-architect/activate")
    suspend fun activatePrepPlan(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<PrepPlan>

    @POST("ai/prep-architect/rename")
    suspend fun renamePrepPlan(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<PrepPlan>

    @DELETE("ai/prep-architect/history")
    suspend fun clearPrepPlanHistory(@Query("planIds") planIds: String? = null): ApiEnvelope<Map<String, Any?>>

    @POST("ai/prep-architect")
    suspend fun generatePrepPlan(@Body payload: Map<String, @JvmSuppressWildcards Any?> = emptyMap()): ApiEnvelope<PrepPlan>

    @POST("ai/quick-task")
    suspend fun generateQuickTask(@Body payload: QuickTaskRequest = QuickTaskRequest()): ApiEnvelope<AiQuickTaskResult>

    // --- Coach Me Through It & Reflection ---
    @POST("ai/help")
    suspend fun getCoachHelp(@Body payload: AiStuckHelpRequest): ApiEnvelope<AiStuckHelpResponse>

    @POST("ai/evaluate")
    suspend fun evaluateDaily(@Body payload: AiDailyEvaluationRequest): ApiEnvelope<AiDailyEvaluationResponse>

    // --- Nocturne Mentor ---
    @GET("ai/chat")
    suspend fun getMentorHistory(): ApiEnvelope<List<MentorMessage>>

    @POST("ai/chat")
    suspend fun sendMentorMessage(@Body payload: MentorMessageRequest): ApiEnvelope<MentorReply>

    @DELETE("ai/chat/history")
    suspend fun clearMentorHistory(): ApiEnvelope<Any?>

    // --- Power Pocket ---
    @GET("power-pocket/active")
    suspend fun getActivePowerPocket(): ApiEnvelope<PowerPocketSession?>

    @POST("power-pocket/start")
    suspend fun startPowerPocket(@Body payload: PowerPocketStartRequest): ApiEnvelope<PowerPocketSession>

    @POST("power-pocket/{id}/end")
    suspend fun endPowerPocket(
        @Path("id") sessionId: String,
        @Body payload: PowerPocketEndRequest = PowerPocketEndRequest(),
    ): ApiEnvelope<PowerPocketSession>

    // --- Assessments ---
    @GET("assessments/overview")
    suspend fun getAssessmentsOverview(): ApiEnvelope<AssessmentOverview>

    @POST("assessments/generate")
    suspend fun generateAssessment(
        @Body payload: Map<String, @JvmSuppressWildcards Any?> = emptyMap()
    ): ApiEnvelope<GenerateAssessmentResponse>

    @POST("assessments/{id}/start")
    suspend fun startAssessment(@Path("id") id: String): ApiEnvelope<AssessmentSessionData>

    @POST("assessments/{id}/submit")
    suspend fun submitAssessment(
        @Path("id") id: String,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>
    ): ApiEnvelope<AssessmentSessionData>

    @POST("assessments/{id}/apply-plan-update")
    suspend fun applyPlanUpdate(
        @Path("id") id: String
    ): ApiEnvelope<Map<String, Any?>>

    @DELETE("assessments/{id}")
    suspend fun deleteAssessment(@Path("id") id: String): ApiEnvelope<Map<String, Any?>>

    // --- Assessments Baseline Diagnostic ---
    @GET("assessments/pending-baseline")
    suspend fun getPendingBaseline(): ApiEnvelope<PendingBaselineSummary>

    // --- Coding Lab ---
    @GET("coding/languages")
    suspend fun getCodingLanguages(): ApiEnvelope<List<CodingLanguageInfo>>

    @POST("coding/problem/resolve")
    suspend fun resolveCodingProblem(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<CodingProblemSummary>

    @POST("coding/runs")
    suspend fun runCode(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<CodingRunResult>

    @POST("coding/submissions")
    suspend fun submitCode(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<CodingRunResult>

    @GET("coding/submissions")
    suspend fun getCodingSubmissions(@Query("limit") limit: Int = 15): ApiEnvelope<List<CodingRunResult>>

    @DELETE("coding/submissions/{id}")
    suspend fun deleteCodingSubmission(@Path("id") id: String): ApiEnvelope<Map<String, Any?>>

    // --- Placement Intelligence & Adaptive Revision ---
    @GET("intelligence/overview")
    suspend fun getIntelligenceOverview(): ApiEnvelope<IntelligenceOverview>

    @GET("intelligence/revision-queue")
    suspend fun getRevisionQueue(): ApiEnvelope<RevisionQueueResponse>

    @POST("intelligence/revision/review")
    suspend fun submitRevisionReview(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<Map<String, Any?>>

    @GET("intelligence/practice-recommendation")
    suspend fun getAdaptivePractice(@Query("skillKey") skillKey: String? = null): ApiEnvelope<AdaptivePracticeResponse>

    // --- Career Launchpad & Resume Studio ---
    @GET("launchpad/applications")
    suspend fun getApplications(): ApiEnvelope<ApplicationsOverviewResponse>

    @POST("launchpad/applications")
    suspend fun createApplication(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<ApplicationsOverviewResponse>

    @PATCH("launchpad/applications/{id}")
    suspend fun updateApplication(@Path("id") id: String, @Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<ApplicationsOverviewResponse>

    @DELETE("launchpad/applications/{id}")
    suspend fun deleteApplication(@Path("id") id: String): ApiEnvelope<ApplicationsOverviewResponse>

    @GET("launchpad/companies")
    suspend fun getCompanyTracks(): ApiEnvelope<CompanyTracksResponse>

    @GET("launchpad/companies/{companyKey}")
    suspend fun getCompanyDetail(@Path("companyKey") companyKey: String, @Query("targetRole") targetRole: String? = null): ApiEnvelope<CompanyTrackDetail>

    @GET("launchpad/projects")
    suspend fun getProjectEvaluations(): ApiEnvelope<List<ProjectEvaluationItem>>

    @POST("launchpad/projects/evaluate")
    suspend fun evaluateProject(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<ProjectEvaluationItem>

    @DELETE("launchpad/projects/{id}")
    suspend fun deleteProjectEvaluation(@Path("id") id: String): ApiEnvelope<Map<String, Any?>>

    @GET("resume/latest")
    suspend fun getLatestResume(): ApiEnvelope<ResumeRecord>

    @POST("resume/match")
    suspend fun matchResumeWithJd(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<ResumeMatchResult>

    // --- Interview Simulation Studio ---
    @GET("interview/overview")
    suspend fun getInterviewOverview(): ApiEnvelope<InterviewOverviewResponse>

    @POST("interview/sessions")
    suspend fun startInterviewSession(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<InterviewSessionDetail>

    @GET("interview/sessions/{id}")
    suspend fun getInterviewSession(@Path("id") id: String): ApiEnvelope<InterviewSessionDetail>

    @POST("interview/sessions/{id}/respond")
    suspend fun respondInterviewTurn(@Path("id") id: String, @Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<InterviewSessionDetail>

    @POST("interview/sessions/{id}/complete")
    suspend fun completeInterviewSession(@Path("id") id: String): ApiEnvelope<InterviewSessionDetail>

    @DELETE("interview/sessions/{id}")
    suspend fun deleteInterviewSession(@Path("id") id: String): ApiEnvelope<Map<String, Any?>>

    // --- Behavioral Psychology & Productivity ---
    @GET("behavioral/state")
    suspend fun getBehavioralState(): ApiEnvelope<BehavioralStateResponse>

    @retrofit2.http.PUT("behavioral/commitment")
    suspend fun updateStudyCommitment(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<BehavioralStateResponse>

    @POST("behavioral/recovery/accept")
    suspend fun acceptRecoveryPlan(): ApiEnvelope<BehavioralStateResponse>

    @POST("behavioral/reflections")
    suspend fun saveWeeklyReflection(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<BehavioralStateResponse>

    // --- OAuth 2.1 Token Exchange ---
    @POST("../oauth/token")
    suspend fun exchangeOAuthToken(@Body payload: Map<String, @JvmSuppressWildcards Any?>): OAuthTokenResponse

    // --- Notifications & Profile ---
    @GET("notifications")
    suspend fun listNotifications(@Query("limit") limit: Int = 20): ApiEnvelope<List<NotificationItem>>

    @POST("notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): ApiEnvelope<Map<String, Any?>>

    @POST("notifications/read-all")
    suspend fun markAllNotificationsRead(): ApiEnvelope<Map<String, Any?>>

    @POST("notifications/sync")
    suspend fun syncNotifications(): NotificationSyncResult

    @POST("notifications/test-push")
    suspend fun testPushNotification(): ApiEnvelope<Map<String, Any?>>

    @POST("notifications/devices")
    suspend fun registerDevice(@Body payload: DeviceRegistrationRequest): ApiEnvelope<Map<String, Any?>>

    @DELETE("notifications/devices/{deviceToken}")
    suspend fun unregisterDevice(@Path("deviceToken") deviceToken: String): ApiEnvelope<Map<String, Any?>>

    @GET("profile")
    suspend fun getUserProfile(): ApiEnvelope<UserProfileData>

    @POST("profile")
    suspend fun updateUserProfile(@Body payload: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<UserProfileData>

    companion object {
        fun create(sessionStore: SecureSessionStore): PlacePrepApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(35, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .dns(systemDnsWithGoogleFallback())
                .addInterceptor(AuthInterceptor(sessionStore))
                .addInterceptor(logging)
                .build()

            return Retrofit.Builder()
                .baseUrl(BuildConfig.API_BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(PlacePrepApi::class.java)
        }

        private fun systemDnsWithGoogleFallback(): Dns {
            val doh by lazy {
                DnsOverHttps.Builder()
                    .client(OkHttpClient.Builder().build())
                    .url("https://dns.google/dns-query".toHttpUrl())
                    .bootstrapDnsHosts(
                        InetAddress.getByName("8.8.8.8"),
                        InetAddress.getByName("8.8.4.4"),
                    )
                    .build()
            }

            return object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    return try {
                        Dns.SYSTEM.lookup(hostname)
                    } catch (error: UnknownHostException) {
                        doh.lookup(hostname)
                    }
                }
            }
        }
    }
}
