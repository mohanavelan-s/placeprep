package dev.placeprep.mobile.data

import com.google.gson.annotations.SerializedName

data class ApiEnvelope<T>(
    val success: Boolean,
    val data: T,
    val message: String? = null,
)

data class LoginRequest(
    val identifier: String,
    val password: String,
)

data class RegisterRequest(
    val name: String,
    val username: String? = null,
    val email: String,
    val password: String,
    val inviteCode: String? = null,
    val targetRole: String? = null,
    val placementDate: String? = null,
)

data class InvitePreviewResponse(
    val valid: Boolean = false,
    val message: String = "",
    val role: String? = null,
    val code: String? = null,
    val label: String? = null,
)

data class GoogleAuthRequest(
    val idToken: String,
)

data class QuickTaskRequest(
    val availableMinutes: Int = 30,
)

data class PowerPocketStartRequest(
    val title: String? = null,
    val notes: String? = null,
    val source: String = "ai",
)

data class PowerPocketEndRequest(
    val status: String = "completed",
)

data class MentorMessageRequest(
    val message: String,
)

data class AuthSession(
    val token: String,
    val user: MobileUser,
)

data class MobileUser(
    val id: String,
    val name: String,
    val username: String?,
    val role: String,
    val email: String,
    val targetRole: String?,
    val placementDate: String?,
)

data class TopicStrengthItem(
    val topic: String = "",
    val domain: String? = null,
    val strength: Int = 0,
    val evidenceCount: Int? = 0,
    val confidenceLevel: String? = "insufficient",
)

data class ProgressSummary(
    val streak: Int = 0,
    val consistencyScore: Double = 0.0,
    val readinessScore: Double = 0.0,
    val executionRate: Double = 0.0,
    val totalHoursLogged: Double = 0.0,
    val missionsCompleted: Int = 0,
    val confidenceLevel: String = "insufficient",
    val confidenceReason: String? = null,
    val evidenceCount: Int = 0,
    val topicStrength: List<TopicStrengthItem> = emptyList(),
)

data class PrepRoadmapWeek(
    val week: Int = 1,
    val title: String = "",
    val focusTopics: List<String> = emptyList(),
    val estimatedHours: Double = 12.0,
    val goals: List<String> = emptyList(),
)

data class PrepPlanTaskItem(
    val title: String = "",
    val type: String = "dsa",
    val estimatedMinutes: Int = 30,
    val difficulty: String = "Medium",
    val summary: String? = null,
    val referenceLabel: String? = null,
    val referenceUrl: String? = null,
)

data class PrepPlanDay(
    val day: String = "",
    val theme: String = "",
    val totalEstimatedMinutes: Int = 60,
    val items: List<PrepPlanTaskItem> = emptyList(),
)

data class ResearchSourceRecord(
    val url: String = "",
    val domain: String = "",
    val title: String = "",
    val tier: String = "Tier 3: Community Experience",
    val keyFindings: List<String> = emptyList(),
    val publicationYear: Int? = null,
    val verified: Boolean = false,
)

data class ResearchReport(
    val roleTitle: String = "",
    val companyName: String = "",
    val interviewStages: List<String> = emptyList(),
    val coreCompetencies: List<String> = emptyList(),
    val verifiedSources: List<ResearchSourceRecord> = emptyList(),
    val confidenceScore: Double = 0.0,
    val summary: String = "",
    val isGeneralGuidance: Boolean? = false,
    val guidanceClassification: String? = null,
)

data class PrepPlan(
    val id: String = "",
    val title: String? = null,
    val coachLine: String? = null,
    val companyName: String? = null,
    val knownTopics: List<String> = emptyList(),
    val targetTopics: List<String> = emptyList(),
    val roadmap: List<PrepRoadmapWeek> = emptyList(),
    val tasks: List<PrepPlanDay> = emptyList(),
    val timePerDay: Double? = null,
    val targetRole: String? = null,
    val durationMonths: Int? = null,
    val version: Int? = 1,
    val isActive: Boolean? = true,
    val status: String? = null,
    val seniority: String? = null,
    val deadlineDate: String? = null,
    val weeklyHoursBudget: Double? = null,
    val researchReport: ResearchReport? = null,
    val diagnosticTopics: List<String> = emptyList(),
    val topicScores: Map<String, Any?>? = null,
    val isGeneralGuidance: Boolean? = false,
    val guidanceClassification: String? = null,
)

data class TaskItem(
    val id: String,
    val title: String,
    val description: String? = null,
    val category: String = "dsa",
    val priority: String = "medium",
    val status: String = "pending",
    val estimatedMinutes: Int = 30,
    val actualMinutes: Int? = null,
    val difficulty: String? = "medium",
    val scheduledFor: String? = null,
    val dueDate: String? = null,
    val weakArea: Boolean = false,
)

data class CreateTaskRequest(
    val title: String,
    val description: String? = null,
    val category: String = "dsa",
    val priority: String = "medium",
    val estimatedMinutes: Int = 30,
    val difficulty: String = "medium",
)

data class QuickTaskSuggestion(
    val title: String,
    val category: String,
    val estimatedMinutes: Int,
    val difficulty: String,
    val reason: String,
)

data class AiQuickTaskResult(
    val task: QuickTaskSuggestion,
    val suggestionLine: String,
)

data class PowerPocketSession(
    val id: String,
    val title: String?,
    val notes: String?,
    val status: String,
    val source: String,
    val startedAt: String,
    val durationMinutes: Int,
)

data class ActionProposal(
    val title: String,
    val category: String = "DSA",
    val priority: String = "high",
    val estimatedMinutes: Int = 45,
    val scheduledFor: String = "today",
    val description: String = "",
)

data class MentorMessage(
    val id: String,
    val role: String,
    val content: String,
    val createdAt: String,
    val actionProposal: ActionProposal? = null,
    val actionExecuted: Boolean = false,
)

data class MentorReply(
    val reply: String,
    val usedFallback: Boolean,
    val history: List<MentorMessage>,
    val actionProposal: ActionProposal? = null,
)

data class AiStuckHelpRequest(
    val topic: String,
    val problem: String? = null,
    val blockedReason: String? = null,
)

data class AiStuckHelpResponse(
    val hint: String? = null,
    val approachSteps: List<String> = emptyList(),
    val similarProblems: List<String> = emptyList(),
    val youtubeSearchKeywords: List<String> = emptyList(),
    val topic: String? = null,
    val usedFallback: Boolean = false,
)

data class AiDailyEvaluationRequest(
    val reflections: String? = null,
    val focusScore: Int = 8,
)

data class AiDailyEvaluationResponse(
    val score: Int = 80,
    val verdict: String = "Consistent Execution",
    val evaluation: String = "",
    val weakAreas: List<String> = emptyList(),
    val tomorrowImprovements: List<String> = emptyList(),
    val usedFallback: Boolean = false,
)

data class PendingBaselineSummary(
    val hasPending: Boolean = false,
    val id: String? = null,
    val sessionId: String? = null,
    val planId: String? = null,
    val targetRole: String? = null,
    val companyName: String? = null,
    val seniority: String? = null,
    val diagnosticTopics: List<String>? = emptyList(),
    val startedAt: String? = null,
)

data class DeviceRegistrationRequest(
    val deviceToken: String,
    val deviceType: String = "android",
    val appVersion: String? = null,
    val deviceModel: String? = null,
    val osVersion: String? = null,
)

data class AssessmentOverview(
    val averageScore: Double = 0.0,
    val completedCount: Int = 0,
    val totalAssessments: Int = 0,
    val targetReadiness: Double = 85.0,
    val currentSession: AssessmentSessionData? = null,
    val recentSessions: List<AssessmentSessionData> = emptyList(),
    val recentAssessments: List<AssessmentSessionData> = emptyList(),
    val identifiedWeakSpots: List<String> = emptyList(),
    val activePlan: Map<String, Any?>? = null,
    val pendingBaseline: PendingBaselineSummary? = null,
)

data class AssessmentSessionData(
    val id: String = "",
    val status: String = "draft",
    val assessmentType: String = "mcq",
    val durationMinutes: Int = 20,
    val score: Double? = 0.0,
    val weakSpots: List<String> = emptyList(),
    val questions: List<AssessmentQuestion> = emptyList(),
    val recommendations: List<Map<String, Any?>> = emptyList(),
    val startedAt: String? = null,
    val submittedAt: String? = null,
    val createdAt: String? = null,
    val assessmentScope: String? = null,
    val metadata: Map<String, Any?>? = null,
)

data class AssessmentChoice(
    val id: String = "",
    val label: String = "",
    val text: String = "",
)

data class AssessmentQuestion(
    val id: String = "",
    val prompt: String? = null,
    val question: String? = null,
    val choices: List<AssessmentChoice>? = null,
    val options: List<String>? = null,
    val topic: String? = null,
    val type: String? = "mcq",
    val correctAnswer: String? = null,
) {
    val displayQuestion: String
        get() = prompt?.takeIf { it.isNotBlank() } ?: question?.takeIf { it.isNotBlank() } ?: "Question"

    val displayOptions: List<String>
        get() {
            if (!options.isNullOrEmpty()) {
                return options
            }
            if (!choices.isNullOrEmpty()) {
                return choices.map { choice ->
                    if (choice.label.isNotBlank()) "${choice.label}. ${choice.text}" else choice.text
                }
            }
            return emptyList()
        }

    fun resolveAnswerKey(selectedText: String): String {
        choices?.forEach { choice ->
            val formatted = if (choice.label.isNotBlank()) "${choice.label}. ${choice.text}" else choice.text
            if (formatted == selectedText || choice.text == selectedText || choice.id == selectedText) {
                return choice.id
            }
        }
        if (!options.isNullOrEmpty()) {
            options.firstOrNull { it == selectedText }?.let { return it }
        }
        val trimmed = selectedText.trim()
        if (trimmed.length >= 2 && trimmed[1] in listOf('.', ':', ')')) {
            val prefix = trimmed.substring(0, 1).lowercase()
            if (prefix in listOf("a", "b", "c", "d")) {
                return prefix
            }
        }
        return selectedText
    }
}

data class GenerateAssessmentResponse(
    val session: AssessmentSessionData? = null,
    val activePlan: Map<String, Any?>? = null,
)

data class CodingProblemSummary(
    val id: String? = null,
    val number: String? = null,
    val title: String = "",
    val slug: String = "",
    val difficulty: String = "Medium",
    val category: String? = "DSA",
    val description: String? = null,
    val platform: String? = "leetcode",
    val url: String? = null,
    val examples: List<String> = emptyList(),
    val constraints: List<String> = emptyList(),
    val starterCode: Map<String, String> = emptyMap(),
    val testCases: List<Map<String, String>> = emptyList(),
    val extractionStatus: String? = null,
    val extractionMessage: String? = null,
)

data class CodingRunResult(
    val id: String? = null,
    val status: String = "ACCEPTED",
    val stdout: String = "",
    val stderr: String = "",
    val compileOutput: String = "",
    val time: Double? = null,
    val memory: Int? = null,
    val score: Double? = null,
    val rubric: Map<String, Any?>? = null,
    val analysis: Map<String, Any?>? = null,
    val testResults: List<Map<String, Any?>> = emptyList(),
    val executionMode: String? = null,
    val isSandboxExecuted: Boolean? = false,
)

data class OAuthTokenResponse(
    val access_token: String? = null,
    val token_type: String? = null,
    val expires_in: Long? = null,
    val scope: String? = null,
    val user: MobileUser? = null,
)

data class NotificationItem(
    val id: String,
    val type: String,
    val message: String,
    val read: Boolean = false,
    val sentAt: String? = null,
    val metadata: Map<String, Any?>? = null,
)

data class NotificationSyncResult(
    val success: Boolean,
    val synced: Boolean,
    val created: List<NotificationItem> = emptyList(),
    val unreadCount: Int = 0,
)

data class UserProfileData(
    val userId: String? = null,
    val notificationsEnabled: Boolean = true,
    val notificationEmailEnabled: Boolean = false,
    val notificationBrowserEnabled: Boolean = true,
    val targetCompanyTrack: String? = null,
    val targetRole: String? = null,
    val dailyGoalMinutes: Int = 120,
)

// ==================== PLACEPREP 3.0 MODELS ====================

data class DomainMasteryItem(
    val domain: String = "",
    val label: String = "",
    val weight: Double = 0.0,
    val score: Double? = null,
    val evidenceCount: Int = 0,
    val confidenceLevel: String = "insufficient",
    val coveredSkills: Int = 0,
    val totalSkills: Int = 0,
    val status: String = "untested",
)

data class SkillNodeItem(
    val skillKey: String = "",
    val skillName: String = "",
    val domain: String = "",
    val prerequisites: List<String> = emptyList(),
    val prerequisiteBlocked: Boolean = false,
    val masteryScore: Double = 0.0,
    val confidenceLevel: String = "insufficient",
    val evidenceCount: Int = 0,
    val accuracyPercent: Double? = null,
    val avgTimeSeconds: Int = 0,
    val difficultyLevel: String = "easy",
    val status: String = "untested",
    val recurringMistakes: List<String> = emptyList(),
    val nextReviewAt: String? = null,
    val resourceTitle: String? = null,
    val resourceUrl: String? = null,
    val queueBucket: String? = null,
)

data class RecommendedActionItem(
    val type: String = "",
    val skillKey: String? = null,
    val title: String = "",
    val reason: String = "",
    val route: String = "practice",
    val estimatedMinutes: Int = 15,
    val impactLabel: String = "",
)

data class SkillEvidenceEventItem(
    val id: String = "",
    val skillKey: String = "",
    val domain: String = "",
    val sourceType: String = "",
    val isCorrect: Boolean? = null,
    val score: Double = 0.0,
    val difficulty: String = "medium",
    val timeTakenSeconds: Int = 0,
    val mistakeTag: String? = null,
    val createdAt: String? = null,
)

data class IntelligenceOverview(
    val readinessScore: Double = 0.0,
    val rawDomainMastery: Double = 0.0,
    val coveragePercent: Double = 0.0,
    val coveredDomains: Int = 0,
    val totalDomains: Int = 12,
    val totalEvidenceCount: Int = 0,
    val confidenceLevel: String = "insufficient",
    val confidenceReason: String = "",
    val domains: List<DomainMasteryItem> = emptyList(),
    val skillGraph: List<SkillNodeItem> = emptyList(),
    val weakTopics: List<String> = emptyList(),
    val improvingTopics: List<String> = emptyList(),
    val masteredTopics: List<String> = emptyList(),
    val recurringMistakes: List<String> = emptyList(),
    val dueRevisionCount: Int = 0,
    val recommendedNextAction: RecommendedActionItem? = null,
    val recentEvidence: List<SkillEvidenceEventItem> = emptyList(),
)

data class ShortRevisionSession(
    val estimatedMinutes: Int = 10,
    val items: List<SkillNodeItem> = emptyList(),
)

data class RevisionQueueResponse(
    val overdue: List<SkillNodeItem> = emptyList(),
    val due: List<SkillNodeItem> = emptyList(),
    val reinforcement: List<SkillNodeItem> = emptyList(),
    val recentlyMastered: List<SkillNodeItem> = emptyList(),
    val dueTotal: Int = 0,
    val shortRevisionSession: ShortRevisionSession? = null,
)

data class AdaptiveDrill(
    val prompt: String = "",
    val hint: String? = null,
    val expectedKeyPoint: String? = null,
    val focusChecklist: List<String> = emptyList(),
)

data class AdaptiveResource(
    val title: String? = null,
    val url: String? = null,
    val provenance: String? = "curated_reference",
)

data class AdaptivePracticeResponse(
    val skill: SkillNodeItem? = null,
    val recommendedDifficulty: String = "easy",
    val resource: AdaptiveResource? = null,
    val practiceDrill: AdaptiveDrill? = null,
    val aiGenerated: Boolean = false,
)

data class CodingLanguageInfo(
    val id: Int = 0,
    val key: String = "",
    @SerializedName(value = "name", alternate = ["label"])
    val name: String = "",
    val version: String? = null,
    val isSql: Boolean = false,
) {
    val displayLabel: String
        get() = name.ifBlank { key.uppercase() }
    val resolvedIsSql: Boolean
        get() = isSql || key.equals("mysql", true) || key.equals("postgresql", true)
}

data class JobApplicationItem(
    val id: String = "",
    val companyName: String = "",
    val position: String = "",
    val companySlug: String? = null,
    val stage: String = "applied",
    val appliedDate: String? = null,
    val nextInterviewAt: String? = null,
    val salaryCtc: String? = null,
    val location: String? = null,
    val jobUrl: String? = null,
    val resumeId: String? = null,
    val notes: String? = null,
    val outcomeNotes: String? = null,
)

data class ApplicationAnalytics(
    val total: Int = 0,
    val submitted: Int = 0,
    val activePipeline: Int = 0,
    val offers: Int = 0,
    val responseRate: Double = 0.0,
    val offerRate: Double = 0.0,
    val byStage: Map<String, Int> = emptyMap(),
)

data class ApplicationsOverviewResponse(
    val applications: List<JobApplicationItem> = emptyList(),
    val analytics: ApplicationAnalytics = ApplicationAnalytics(),
)

data class CompanyStageItem(
    val stageId: String = "",
    val name: String = "",
    val studyAllocationPercent: Int = 30,
    val format: String = "",
    val rubricTraps: List<String> = emptyList(),
    val coreTopics: List<String> = emptyList(),
    val evidenceRefs: List<String> = emptyList(),
)

data class VerifiedDocItem(
    val title: String = "",
    val url: String = "",
    val topic: String = "",
)

data class CompanyTrackSummary(
    val companyId: String = "",
    val displayName: String = "",
    val assessmentPlatform: String = "",
    val stageCount: Int = 0,
    val roleSkills: List<String> = emptyList(),
    val highFrequencyLeetCodeIds: List<Int> = emptyList(),
    val verifiedDocs: List<VerifiedDocItem> = emptyList(),
    val provenance: String = "curated_blueprint",
    val priorityGaps: List<String> = emptyList(),
)

data class CompanyTracksResponse(
    val tracks: List<CompanyTrackSummary> = emptyList(),
    val customTrackSupported: Boolean = true,
    val provenanceNote: String = "",
)

data class BehavioralFrameworkInfo(
    val name: String = "",
    val principles: List<String> = emptyList(),
    val sampleQuestions: List<String> = emptyList(),
)

data class CompanyTrackDetail(
    val companyKey: String = "",
    val displayName: String = "",
    val provenance: String = "ai_generated_guidance",
    val provenanceDisclaimer: String = "",
    val assessmentPlatform: String = "",
    val stages: List<CompanyStageItem> = emptyList(),
    val roleSkills: List<String> = emptyList(),
    val behavioralFramework: BehavioralFrameworkInfo? = null,
    val highFrequencyLeetCodeIds: List<Int> = emptyList(),
    val verifiedDocs: List<VerifiedDocItem> = emptyList(),
    val studentWeakTopics: List<String> = emptyList(),
    val readinessConfidence: String = "insufficient",
)

data class ProjectEvaluationItem(
    val id: String = "",
    val projectTitle: String = "",
    val techStack: List<String> = emptyList(),
    val description: String = "",
    val repoUrl: String? = null,
    val depthScore: Int = 0,
    val impactScore: Int = 0,
    val overallScore: Int = 0,
    val missingDepth: List<String> = emptyList(),
    val suggestedBullets: List<String> = emptyList(),
    val interviewQuestions: List<String> = emptyList(),
    val summary: String? = null,
    val aiGenerated: Boolean = true,
    val createdAt: String? = null,
)

data class ResumeRecord(
    val id: String = "",
    val fileName: String? = null,
    val analysisSummary: String? = null,
    val score: Int? = null,
    val strengths: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val extractedText: String? = null,
)

data class ResumeMatchResult(
    val atsScore: Int = 0,
    val jobMatchScore: Int = 0,
    val summary: String = "",
    val matchedKeywords: List<String> = emptyList(),
    val missingKeywords: List<String> = emptyList(),
    val tailoredSuggestions: List<String> = emptyList(),
)

data class InterviewTurnEvaluation(
    val technicalCorrectness: Double = 0.0,
    val explanationClarity: Double = 0.0,
    val logicalStructure: Double = 0.0,
    val communication: Double = 0.0,
    val problemSolving: Double = 0.0,
    val score: Double = 0.0,
    val feedback: String = "",
    val gapSummary: String? = null,
    val followUpQuestion: String? = null,
    val followUpNeeded: Boolean = false,
)

data class InterviewTurnItem(
    val id: String = "",
    val sessionId: String = "",
    val turnIndex: Int = 0,
    val questionType: String = "primary",
    val skillKey: String? = null,
    val prompt: String = "",
    val expectedConcepts: List<String> = emptyList(),
    val userAnswer: String? = null,
    val evaluation: InterviewTurnEvaluation? = null,
    val score: Double? = null,
    val answeredAt: String? = null,
)

data class InterviewSessionDetail(
    val id: String = "",
    val mode: String = "technical",
    val targetRole: String? = null,
    val companyName: String? = null,
    val focusTopic: String? = null,
    val status: String = "active",
    val currentQuestionIndex: Int = 0,
    val overallScore: Double? = null,
    val technicalScore: Double? = null,
    val clarityScore: Double? = null,
    val structureScore: Double? = null,
    val communicationScore: Double? = null,
    val approachScore: Double? = null,
    val recurringWeaknesses: List<String> = emptyList(),
    val actionableFeedback: List<String> = emptyList(),
    val startedAt: String? = null,
    val completedAt: String? = null,
    val turns: List<InterviewTurnItem> = emptyList(),
)

data class InterviewOverviewResponse(
    val sessions: List<InterviewSessionDetail> = emptyList(),
    val completedCount: Int = 0,
    val averageScore: Double? = null,
    val recurringWeaknesses: List<String> = emptyList(),
    val modes: List<String> = emptyList(),
    val speechDisclaimer: String = "",
)

data class StudyCommitmentData(
    val dailyGoalMinutes: Int = 60,
    val preferredWindow: String = "evening",
    val intentionIfThen: String = "",
    val focusPreset: String = "pomodoro_25",
    val customFocusMinutes: Int = 35,
)

data class RecoveryPromptData(
    val headline: String = "",
    val message: String = "",
    val recommendedMinutes: Int = 20,
    val ctaLabel: String = "Start Gentle Restart",
)

data class FocusPresetItem(
    val key: String = "",
    val label: String = "",
    val workMinutes: Int = 25,
    val breakMinutes: Int = 5,
)

data class WeeklyReflectionItem(
    val id: String = "",
    val weekStart: String = "",
    val wins: String? = null,
    val blockers: String? = null,
    val adjustmentPlan: String? = null,
    val confidenceRating: Int = 3,
    val hoursCompleted: Double = 0.0,
)

data class BehavioralStateResponse(
    val commitment: StudyCommitmentData = StudyCommitmentData(),
    val todayFocusMinutes: Int = 0,
    val weeklyFocusMinutes: Int = 0,
    val weeklyGoalMinutes: Int = 300,
    val goalGradientPercent: Double = 0.0,
    val milestoneMessage: String = "",
    val daysSinceLastActivity: Long = 0,
    val recoveryNeeded: Boolean = false,
    val recoveryPrompt: RecoveryPromptData? = null,
    val focusPresets: List<FocusPresetItem> = emptyList(),
    val recentFocusSessions: List<PowerPocketSession> = emptyList(),
    val reflections: List<WeeklyReflectionItem> = emptyList(),
)
