import { describe, it, expect, vi, beforeEach } from "vitest";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";

import CareerLaunchpadPage from "@/pages/CareerLaunchpadPage";
import InterviewStudioPage from "@/pages/InterviewStudioPage";
import ProgressPage from "@/pages/ProgressPage";
import * as api from "@/lib/api";

vi.mock("@/context/AuthContext", () => ({
  useAuth: () => ({
    user: { id: "u-1", name: "Test Student", targetRole: "Backend Engineer" },
    isAuthenticated: true,
    isLoading: false,
  }),
}));

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    fetchLaunchpadApplications: vi.fn(),
    fetchLaunchpadCompanies: vi.fn(),
    fetchLaunchpadCompanyDetail: vi.fn(),
    fetchLaunchpadProjects: vi.fn(),
    fetchInterviewOverview: vi.fn(),
    fetchProgressSummary: vi.fn(),
    fetchProgressHistory: vi.fn(),
    fetchIntelligenceOverview: vi.fn(),
    fetchRevisionQueue: vi.fn(),
    fetchBehavioralState: vi.fn(),
  };
});

function renderWithQuery(ui: React.ReactElement) {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>{ui}</MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("PlacePrep 3.0 Web Parity Pages", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    if (!globalThis.ResizeObserver) {
      globalThis.ResizeObserver = class {
        observe() {}
        unobserve() {}
        disconnect() {}
      };
    }
  });

  it("renders CareerLaunchpadPage applications analytics and pipeline", async () => {
    vi.mocked(api.fetchLaunchpadApplications).mockResolvedValue({
      applications: [
        {
          id: "app-1",
          companyName: "Microsoft",
          position: "SDE Intern",
          stage: "interview",
          location: "Hyderabad",
        },
      ],
      analytics: {
        total: 1,
        submitted: 1,
        activePipeline: 1,
        offers: 0,
        responseRate: 100,
        offerRate: 0,
        byStage: { interview: 1 },
      },
    });
    vi.mocked(api.fetchLaunchpadCompanies).mockResolvedValue({
      tracks: [],
      customTrackSupported: true,
      provenanceNote: "Grounded in blueprints",
    });
    vi.mocked(api.fetchLaunchpadCompanyDetail).mockResolvedValue({
      companyKey: "microsoft",
      displayName: "Microsoft",
      provenance: "curated_blueprint",
      provenanceDisclaimer: "Verified blueprint",
      assessmentPlatform: "Codility",
      stages: [],
      roleSkills: ["DSA"],
      highFrequencyLeetCodeIds: [1],
      verifiedDocs: [],
      studentWeakTopics: [],
      readinessConfidence: "moderate",
    });
    vi.mocked(api.fetchLaunchpadProjects).mockResolvedValue({ evaluations: [] });

    renderWithQuery(<CareerLaunchpadPage />);

    await waitFor(() => {
      expect(screen.getByText(/Microsoft — SDE Intern/i)).toBeInTheDocument();
      expect(screen.getByText("100%")).toBeInTheDocument();
    });
  });

  it("renders InterviewStudioPage modes and speech disclaimer", async () => {
    vi.mocked(api.fetchInterviewOverview).mockResolvedValue({
      sessions: [],
      completedCount: 2,
      averageScore: 81,
      recurringWeaknesses: ["Complexity analysis"],
      modes: ["technical", "hr", "coding", "sql", "project", "behavioral"],
      speechDisclaimer: "Observable speech pace metrics only; never infers personality.",
    });

    renderWithQuery(<InterviewStudioPage />);

    await waitFor(() => {
      expect(screen.getByText(/Completed sessions: 2/i)).toBeInTheDocument();
      expect(screen.getByText(/Average score: 81%/i)).toBeInTheDocument();
      expect(screen.getByText(/Observable speech pace metrics only/i)).toBeInTheDocument();
    });
  });

  it("renders ProgressPage Placement Intelligence and Behavioral Commitment panels", async () => {
    vi.mocked(api.fetchProgressSummary).mockResolvedValue({
      focusScore: 70,
      disciplineIndex: 75,
      executionRate: 80,
      totalHoursLogged: 6.5,
      missionsCompleted: 4,
      streak: 3,
      bonusStreak: 0,
      consistencyScore: 70,
      readinessScore: 62,
      weeklyProgress: [],
      topicStrength: [],
      coachProfile: {
        solvedProblems: 12,
        weakTopics: ["Trees"],
        strongTopics: ["Arrays"],
        averageTimePerProblem: 22,
        consistencyScore: 70,
        streak: 3,
        readinessScore: 62,
        failedAttempts: 1,
        mistakeCount: 1,
        focusArea: "DSA",
        trackedDays: 7,
        commandLine: "Focus Trees",
        lastRefreshedAt: new Date().toISOString(),
      },
      stat: { id: "s1", statDate: "2026-12-12" },
    });
    vi.mocked(api.fetchProgressHistory).mockResolvedValue([]);
    vi.mocked(api.fetchIntelligenceOverview).mockResolvedValue({
      readinessScore: 62,
      rawDomainMastery: 66,
      coveragePercent: 33,
      coveredDomains: 4,
      totalDomains: 12,
      totalEvidenceCount: 5,
      confidenceLevel: "moderate",
      confidenceReason: "Based on 5 completed evidence events.",
      domains: [
        {
          domain: "dsa",
          label: "Data Structures & Algorithms",
          weight: 20,
          score: 70,
          evidenceCount: 3,
          confidenceLevel: "moderate",
          coveredSkills: 2,
          totalSkills: 5,
          status: "improving",
        },
      ],
      skillGraph: [],
      weakTopics: ["Trees"],
      improvingTopics: ["Data Structures & Algorithms"],
      masteredTopics: [],
      recurringMistakes: [],
      dueRevisionCount: 1,
      recommendedNextAction: null,
    });
    vi.mocked(api.fetchRevisionQueue).mockResolvedValue({
      overdue: [],
      due: [
        {
          skillKey: "trees_graphs",
          skillName: "Trees & Graphs",
          domain: "dsa",
          prerequisites: [],
          prerequisiteBlocked: false,
          masteryScore: 54,
          confidenceLevel: "low",
          evidenceCount: 1,
          accuracyPercent: 50,
          avgTimeSeconds: 300,
          difficultyLevel: "easy",
          status: "weak",
          recurringMistakes: [],
          nextReviewAt: new Date().toISOString(),
        },
      ],
      reinforcement: [],
      recentlyMastered: [],
      dueTotal: 1,
      shortRevisionSession: null,
    });
    vi.mocked(api.fetchBehavioralState).mockResolvedValue({
      commitment: {
        dailyGoalMinutes: 60,
        preferredWindow: "evening",
        intentionIfThen: "After dinner I will solve 1 drill.",
        focusPreset: "pomodoro_25",
        customFocusMinutes: 35,
      },
      todayFocusMinutes: 25,
      weeklyFocusMinutes: 150,
      weeklyGoalMinutes: 300,
      goalGradientPercent: 50,
      milestoneMessage: "Halfway to your weekly target.",
      daysSinceLastActivity: 0,
      recoveryNeeded: false,
      recoveryPrompt: null,
      focusPresets: [],
      reflections: [],
    });

    renderWithQuery(<ProgressPage />);

    await waitFor(() => {
      expect(screen.getByText(/Confidence: moderate \(5 events\)/i)).toBeInTheDocument();
      expect(screen.getByText(/SM-2 Spaced Revision Queue \(1 due\)/i)).toBeInTheDocument();
      expect(screen.getByText(/Halfway to your weekly target\./i)).toBeInTheDocument();
    });
  });
});
