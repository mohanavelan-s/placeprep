package dev.placeprep.mobile

import com.google.gson.Gson
import dev.placeprep.mobile.data.AiDailyEvaluationResponse
import dev.placeprep.mobile.data.AiStuckHelpResponse
import dev.placeprep.mobile.data.PlacePrepApi
import dev.placeprep.mobile.data.PrepPlan
import dev.placeprep.mobile.data.TaskItem
import dev.placeprep.mobile.notification.PlacePrepNotificationManager
import dev.placeprep.mobile.ui.MobileStrings
import org.junit.Assert.*
import org.junit.Test
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST

class MobileAppTests {

    private val gson = Gson()

    @Test
    fun testLocalizationHasRequiredKeysAcrossLanguages() {
        val requiredKeys = listOf(
            "chamber",
            "tasks",
            "architect",
            "mentor",
            "settings",
            "coach_me_through_it",
            "evaluate_performance",
            "push_notifications",
            "permission_granted",
            "permission_denied",
        )

        for (lang in listOf("en", "ta", "hi")) {
            for (key in requiredKeys) {
                val value = MobileStrings.get(key, lang)
                assertNotNull("Key '$key' should return a value for lang '$lang'", value)
                assertTrue("Key '$key' for lang '$lang' should not be blank", value.isNotBlank())
            }
        }
    }

    @Test
    fun testTaskItemSerialization() {
        val json = """
            {
                "id": "task-101",
                "title": "Solve 3-Sum Problem",
                "category": "dsa",
                "priority": "high",
                "status": "pending",
                "estimatedMinutes": 45,
                "difficulty": "medium"
            }
        """.trimIndent()

        val task = gson.fromJson(json, TaskItem::class.java)
        assertEquals("task-101", task.id)
        assertEquals("Solve 3-Sum Problem", task.title)
        assertEquals(45, task.estimatedMinutes)
        assertEquals("pending", task.status)
        assertEquals("high", task.priority)
    }

    @Test
    fun testAiStuckHelpContractSerialization() {
        val json = """
            {
                "hint": "Consider using two pointers after sorting the array.",
                "approachSteps": ["Sort nums", "Loop with i", "Use two pointers for j and k"],
                "similarProblems": ["Two Sum II", "4Sum"],
                "youtubeSearchKeywords": ["3Sum two pointers", "Neetcode 3sum"],
                "topic": "Array & Two Pointers",
                "usedFallback": false
            }
        """.trimIndent()

        val help = gson.fromJson(json, AiStuckHelpResponse::class.java)
        assertNotNull(help.hint)
        assertEquals(3, help.approachSteps.size)
        assertEquals(2, help.similarProblems.size)
        assertEquals(2, help.youtubeSearchKeywords.size)
        assertFalse(help.usedFallback)
    }

    @Test
    fun testDailyEvaluationContractSerialization() {
        val json = """
            {
                "score": 85,
                "verdict": "Consistent Execution",
                "evaluation": "Strong problem-solving momentum.",
                "weakAreas": ["Graph BFS"],
                "tomorrowImprovements": ["Practice 1 topological sort problem"],
                "usedFallback": false
            }
        """.trimIndent()

        val eval = gson.fromJson(json, AiDailyEvaluationResponse::class.java)
        assertEquals(85, eval.score)
        assertEquals("Consistent Execution", eval.verdict)
        assertEquals(1, eval.weakAreas.size)
        assertEquals(1, eval.tomorrowImprovements.size)
    }

    @Test
    fun testNotificationChannelConstants() {
        assertEquals("placeprep_channel_tasks", PlacePrepNotificationManager.CHANNEL_TASKS)
        assertEquals("placeprep_channel_signals", PlacePrepNotificationManager.CHANNEL_SIGNALS)
        assertEquals("placeprep_channel_motivation", PlacePrepNotificationManager.CHANNEL_MOTIVATION)
    }

    @Test
    fun testCodingProblemSummaryNullSafety() {
        val json = """
            {
                "platform": "leetcode",
                "number": "1",
                "slug": "two-sum",
                "title": "Two Sum",
                "difficulty": "Easy",
                "description": "Given an array of integers nums and an integer target, return indices..."
            }
        """.trimIndent()

        val problem = gson.fromJson(json, dev.placeprep.mobile.data.CodingProblemSummary::class.java)
        assertEquals("Two Sum", problem.title)
        assertEquals("two-sum", problem.slug)
        assertEquals("Easy", problem.difficulty)
        // Null-safe access must not crash:
        val categoryStr = (problem.category ?: "DSA").uppercase()
        assertEquals("DSA", categoryStr)
    }

    @Test
    fun testAssessmentOverviewDeserialization() {
        val json = """
            {
                "averageScore": 78.5,
                "completedCount": 4,
                "totalAssessments": 6,
                "identifiedWeakSpots": ["Dynamic Programming", "SQL"],
                "recentSessions": [
                    {
                        "id": "session-1",
                        "status": "completed",
                        "score": 80.0,
                        "assessmentType": "mcq"
                    }
                ]
            }
        """.trimIndent()

        val overview = gson.fromJson(json, dev.placeprep.mobile.data.AssessmentOverview::class.java)
        assertEquals(78.5, overview.averageScore, 0.01)
        assertEquals(4, overview.completedCount)
        assertEquals(6, overview.totalAssessments)
        assertEquals(2, overview.identifiedWeakSpots.size)
        assertEquals(1, overview.recentSessions.size)
        assertEquals(80.0, overview.recentSessions[0].score ?: 0.0, 0.01)
    }

    @Test
    fun testFcmTokenMasking() {
        assertEquals("null", PlacePrepNotificationManager.maskToken(null))
        assertEquals("***", PlacePrepNotificationManager.maskToken("abc"))
        assertEquals("***", PlacePrepNotificationManager.maskToken("1234567890"))

        val sampleFcmToken = "eX_9Z1K2L3M:APA91bFvO8d0E9r2_test_sample_fcm_token_xyz"
        val masked = PlacePrepNotificationManager.maskToken(sampleFcmToken)
        assertEquals("eX_9Z1..._xyz", masked)
        assertFalse(masked.contains("APA91bFvO8d0E9r2_test_sample"))
    }

    @Test
    fun testDeviceRegistrationSerialization() {
        val req = dev.placeprep.mobile.data.DeviceRegistrationRequest(
            deviceToken = "fcm_live_token_sample",
            deviceType = "android",
            appVersion = "2.0.0",
            deviceModel = "Pixel 9 Pro",
            osVersion = "15"
        )
        val json = gson.toJson(req)
        assertTrue(json.contains("\"deviceToken\":\"fcm_live_token_sample\""))
        assertTrue(json.contains("\"deviceType\":\"android\""))
        assertTrue(json.contains("\"appVersion\":\"2.0.0\""))
        assertTrue(json.contains("\"deviceModel\":\"Pixel 9 Pro\""))
        assertTrue(json.contains("\"osVersion\":\"15\""))
    }

    @Test
    fun testUserProfileApiContractMatchesBackend() {
        val getUserProfileMethod = PlacePrepApi::class.java.methods.first { it.name.startsWith("getUserProfile") }
        val getAnnotation = getUserProfileMethod.getAnnotation(GET::class.java)
        assertNotNull("getUserProfile must have @GET annotation", getAnnotation)
        assertEquals("profile", getAnnotation?.value)
        assertNotEquals("user-profile", getAnnotation?.value)

        val updateUserProfileMethod = PlacePrepApi::class.java.methods.first { it.name.startsWith("updateUserProfile") }
        val postAnnotation = updateUserProfileMethod.getAnnotation(POST::class.java)
        val patchAnnotation = updateUserProfileMethod.getAnnotation(PATCH::class.java)
        val path = postAnnotation?.value ?: patchAnnotation?.value
        assertNotNull("updateUserProfile must have @POST or @PATCH annotation", path)
        assertEquals("profile", path)
        assertNotEquals("user-profile", path)
    }

    @Test
    fun testSendTestNotificationDiagnosticsParsing() {
        // 1. FCM not configured
        val unconfiguredMap = mapOf<String, Any?>(
            "success" to true,
            "fcmReady" to false,
            "fcmAttempted" to false,
            "fcmReason" to "fcm_not_configured"
        )
        val ready = unconfiguredMap["fcmReady"] as? Boolean ?: false
        assertFalse(ready)

        // 2. Muted notifications
        val mutedMap = mapOf<String, Any?>(
            "success" to true,
            "fcmReady" to true,
            "fcmReason" to "user_disabled_notifications"
        )
        assertEquals("user_disabled_notifications", mutedMap["fcmReason"])

        // 3. No devices
        val noDevicesMap = mapOf<String, Any?>(
            "success" to true,
            "fcmReady" to true,
            "fcmReason" to "no_registered_devices"
        )
        assertEquals("no_registered_devices", noDevicesMap["fcmReason"])

        // 4. Delivered
        val deliveredMap = mapOf<String, Any?>(
            "success" to true,
            "fcmReady" to true,
            "fcmSentCount" to 1,
            "fcmReason" to "sent"
        )
        val sentCount = (deliveredMap["fcmSentCount"] as? Number)?.toInt() ?: 0
        assertEquals(1, sentCount)
    }

    @Test
    fun testNewAccessibilityAndUXLocalizationKeysAcrossLanguages() {
        val keys = listOf(
            "delete_task",
            "delete",
            "all_tasks_complete",
            "all_tasks_complete_desc",
            "open_coding_lab",
            "back_to_chamber",
            "menu",
        )

        for (lang in listOf("en", "ta", "hi")) {
            for (key in keys) {
                val value = MobileStrings.get(key, lang)
                assertNotNull("Key '$key' should exist for lang '$lang'", value)
                assertTrue("Key '$key' for lang '$lang' should not be blank", value.isNotBlank())
            }
        }
    }

    @Test
    fun testNextBestActionPriorityFiltering() {
        val tasks = listOf(
            TaskItem(id = "1", title = "Task 1", category = "dsa", priority = "high", status = "completed", estimatedMinutes = 30),
            TaskItem(id = "2", title = "Task 2", category = "core", priority = "medium", status = "pending", estimatedMinutes = 45),
            TaskItem(id = "3", title = "Task 3", category = "aptitude", priority = "low", status = "pending", estimatedMinutes = 20),
        )

        val pendingTask = tasks.firstOrNull { !it.status.equals("completed", true) }
        assertNotNull(pendingTask)
        assertEquals("Task 2", pendingTask?.title)

        val allCompletedTasks = tasks.map { it.copy(status = "completed") }
        val remainingPending = allCompletedTasks.firstOrNull { !it.status.equals("completed", true) }
        assertNull(remainingPending)
        assertTrue(allCompletedTasks.isNotEmpty())
    }

    @Test
    fun testCopilotActionProposalAndNavigationKeys() {
        val keys = listOf(
            "plan",
            "prepare",
            "coach",
            "approve_execute",
            "dismiss",
            "proposed_action",
            "confirm_submit",
            "confirm_submit_desc",
            "review_answers",
            "diagnose_weak_spots",
            "plan_prep_session",
            "recover_overdue",
            "practice_recommended",
        )

        for (lang in listOf("en", "ta", "hi")) {
            for (key in keys) {
                val value = MobileStrings.get(key, lang)
                assertNotNull("Key '$key' should exist for lang '$lang'", value)
                assertTrue("Key '$key' for lang '$lang' should not be blank", value.isNotBlank())
            }
        }
    }

    @Test
    fun testActionProposalSerialization() {
        val proposal = dev.placeprep.mobile.data.ActionProposal(
            title = "Solve Two Sum",
            description = "Practice 2-pointer hash map pattern",
            category = "dsa",
            priority = "high",
            estimatedMinutes = 45,
            scheduledFor = "2026-10-14",
        )
        val json = gson.toJson(proposal)
        val parsed = gson.fromJson(json, dev.placeprep.mobile.data.ActionProposal::class.java)
        assertEquals("Solve Two Sum", parsed.title)
        assertEquals(45, parsed.estimatedMinutes)
        assertEquals("high", parsed.priority)
    }

    @Test
    fun testMentorMessageWithActionProposal() {
        val proposal = dev.placeprep.mobile.data.ActionProposal(
            title = "Review Graph BFS",
            description = "Target weak spots from baseline assessment",
            category = "dsa",
            priority = "high",
            estimatedMinutes = 30,
        )
        val message = dev.placeprep.mobile.data.MentorMessage(
            id = "msg-001",
            role = "assistant",
            content = "I suggest adding a Graph BFS practice session.",
            createdAt = "2026-10-13T12:00:00Z",
            actionProposal = proposal,
            actionExecuted = false,
        )
        assertFalse(message.actionExecuted)
        assertEquals("Review Graph BFS", message.actionProposal?.title)
        val executed = message.copy(actionExecuted = true)
        assertTrue(executed.actionExecuted)
    }

    @Test
    fun testOAuthLauncherBuildsCompliantAuthUrl() {
        val url = dev.placeprep.mobile.util.OAuthLauncher.buildAuthUrl("test_state_123")
        assertTrue("URL must point to authorize endpoint", url.contains("/oauth/authorize"))
        assertTrue("URL must specify response_type=code", url.contains("response_type=code"))
        assertTrue("URL must specify client_id", url.contains("client_id=placeprep-mobile-app"))
        assertTrue("URL must contain redirect_uri", url.contains("placeprep%3A%2F%2Foauth%2Fcallback") || url.contains("placeprep://oauth/callback"))
        assertTrue("URL must contain PKCE code_challenge", url.contains("code_challenge="))
        assertTrue("URL must specify S256 challenge method", url.contains("code_challenge_method=S256"))
        assertTrue("URL must include openid and placeprep scopes", url.contains("openid") && url.contains("placeprep%3Aall"))
        assertTrue("URL must preserve state parameter", url.contains("state=test_state_123"))
    }

    @Test
    fun testAllMobileTabsAreRepresentedAndDistinct() {
        val tabs = dev.placeprep.mobile.ui.MobileTab.values()
        assertEquals(11, tabs.size)
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Dashboard))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Tasks))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Architect))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Practice))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Assessments))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.CodingLab))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Launchpad))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Interview))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Progress))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Mentor))
        assertTrue(tabs.contains(dev.placeprep.mobile.ui.MobileTab.Settings))
    }

    @Test
    fun testTokenMaskingProtectsSecrets() {
        val rawToken = "f7c9e12089472389472389472938472938472938"
        val masked = PlacePrepNotificationManager.maskToken(rawToken)
        assertTrue("Masked token must start with prefix", masked.startsWith("f7c9e1"))
        assertTrue("Masked token must end with suffix", masked.endsWith("2938"))
        assertTrue("Masked token must conceal body", masked.contains("..."))
        assertNotEquals(rawToken, masked)
    }

    @Test
    fun testInitialUnauthenticatedStageDefaultsToLanding() {
        val initialState = dev.placeprep.mobile.ui.PlacePrepUiState()
        assertEquals(dev.placeprep.mobile.ui.AuthStage.Landing, initialState.authStage)
        assertNull(initialState.user)
    }

    @Test
    fun testPkceSessionGeneratesUniqueVerifiersAndRfc7636Challenge() {
        val s1 = dev.placeprep.mobile.util.OAuthLauncher.createPkceSession()
        val s2 = dev.placeprep.mobile.util.OAuthLauncher.createPkceSession()

        assertTrue(s1.codeVerifier.length >= 43)
        assertTrue(s1.state.length >= 32)
        assertNotEquals(s1.codeVerifier, s2.codeVerifier)
        assertNotEquals(s1.state, s2.state)

        // Known RFC 7636 Appendix B test vector:
        val rfcVerifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(
            expectedChallenge,
            dev.placeprep.mobile.util.OAuthLauncher.computeS256Challenge(rfcVerifier),
        )
    }

    @Test
    fun testInvitePreviewApiAndRegisterPayloadContracts() {
        val previewMethod = PlacePrepApi::class.java.methods.first { it.name.startsWith("previewInvite") }
        val getAnnotation = previewMethod.getAnnotation(GET::class.java)
        assertNotNull(getAnnotation)
        assertEquals("invites/preview", getAnnotation?.value)

        val req = dev.placeprep.mobile.data.RegisterRequest(
            name = "Alex Mercer",
            username = "alexmercer",
            email = "alex@example.com",
            password = "password123",
            inviteCode = "CAMPUS-26",
            targetRole = "Backend Engineer",
            placementDate = "2026-10-15",
        )
        val json = gson.toJson(req)
        assertTrue(json.contains("\"name\":\"Alex Mercer\""))
        assertTrue(json.contains("\"targetRole\":\"Backend Engineer\""))
        assertTrue(json.contains("\"placementDate\":\"2026-10-15\""))
    }

    @Test
    fun testUpdatedRailwayBackendOriginInOAuthUrl() {
        val url = dev.placeprep.mobile.util.OAuthLauncher.buildAuthUrl("state_check")
        assertTrue(
            "OAuth authorize URL must target updated Railway backend",
            url.startsWith("https://placeprep-production-cc7278c1.up.railway.app/oauth/authorize"),
        )
    }

    @Test
    fun testDirectGoogleSignInUrlBypassesMcpConsent() {
        val url = dev.placeprep.mobile.util.OAuthLauncher.buildGoogleSignInUrl("state_xyz")
        assertTrue(url.startsWith("https://placeprep-nine.vercel.app/mobile-google"))
        assertTrue(url.contains("state=state_xyz"))
        assertFalse(url.contains("/oauth/authorize"))
    }

    @Test
    fun testAssessmentQuestionOptionsDoNotFalseMatchPrefix() {
        val q = dev.placeprep.mobile.data.AssessmentQuestion(
            id = "q1",
            prompt = "Which data structure supports O(1) index access?",
            options = listOf("Array", "Linked List", "Binary Tree", "Stack"),
        )
        assertEquals("Array", q.resolveAnswerKey("Array"))
        assertEquals("Binary Tree", q.resolveAnswerKey("Binary Tree"))
        assertEquals("a", q.resolveAnswerKey("A. Array"))
    }

    @Test
    fun testCodingLanguageInfoHandlesNameAndSqlDialect() {
        val json = """{"id":82,"name":"PostgreSQL (SQL)","key":"postgresql"}"""
        val lang = gson.fromJson(json, dev.placeprep.mobile.data.CodingLanguageInfo::class.java)
        assertEquals("PostgreSQL (SQL)", lang.displayLabel)
        assertTrue(lang.resolvedIsSql)

        val pyJson = """{"id":71,"name":"Python (3.8.1)","key":"python"}"""
        val py = gson.fromJson(pyJson, dev.placeprep.mobile.data.CodingLanguageInfo::class.java)
        assertFalse(py.resolvedIsSql)
    }

    @Test
    fun testPlacePrep3LocalizationKeysExistAcrossLanguages() {
        val keys = listOf("today", "practice", "launchpad", "interview_studio", "intelligence", "revision_queue", "study_goal")
        for (lang in listOf("en", "ta", "hi")) {
            for (k in keys) {
                assertTrue("Key '$k' missing for $lang", MobileStrings.get(k, lang).isNotBlank())
            }
        }
    }
}

