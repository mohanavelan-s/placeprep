import { useEffect, useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";

import { Link } from "react-router-dom";

import ClearHistoryButton from "@/components/ClearHistoryButton";
import DashboardProgressCharts from "@/components/DashboardProgressCharts";
import SoftSyncNotice from "@/components/SoftSyncNotice";
import StatsGrid from "@/components/StatsGrid";
import { ProgressSkeleton } from "@/components/WorkspaceSkeletons";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import XPBar from "@/components/XPBar";
import { useQueryErrorLogger } from "@/hooks/use-query-error-logger";
import {
  acceptRecoveryPlan,
  clearProgressHistory,
  fetchBehavioralState,
  fetchIntelligenceOverview,
  fetchProgressHistory,
  fetchProgressSummary,
  fetchRevisionQueue,
  saveWeeklyReflection,
  submitRevisionReview,
  updateStudyCommitment,
} from "@/lib/api";

export default function ProgressPage() {
  const queryClient = useQueryClient();
  const [selectedHistoryIds, setSelectedHistoryIds] = useState<string[]>([]);
  const summaryQuery = useQuery({
    queryKey: ["progress-summary"],
    queryFn: fetchProgressSummary,
  });
  const historyQuery = useQuery({
    queryKey: ["progress-history"],
    queryFn: () => fetchProgressHistory(21),
  });
  const intelQuery = useQuery({
    queryKey: ["intelligence-overview"],
    queryFn: fetchIntelligenceOverview,
  });
  const revisionQuery = useQuery({
    queryKey: ["intelligence-revision-queue"],
    queryFn: fetchRevisionQueue,
  });
  const behavioralQuery = useQuery({
    queryKey: ["behavioral-state"],
    queryFn: fetchBehavioralState,
  });

  const [goalMinutesInput, setGoalMinutesInput] = useState(60);
  const [preferredWindowInput, setPreferredWindowInput] = useState("evening");
  const [intentionInput, setIntentionInput] = useState("");
  const [winsInput, setWinsInput] = useState("");
  const [blockersInput, setBlockersInput] = useState("");
  const [adjustmentInput, setAdjustmentInput] = useState("");

  useEffect(() => {
    const c = behavioralQuery.data?.commitment;
    if (c) {
      setGoalMinutesInput(c.dailyGoalMinutes || 60);
      setPreferredWindowInput(c.preferredWindow || "evening");
      setIntentionInput(c.intentionIfThen || "");
    }
  }, [behavioralQuery.data]);

  const revisionMutation = useMutation({
    mutationFn: ({ skillKey, quality }: { skillKey: string; quality: number }) =>
      submitRevisionReview({ skillKey, quality }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["intelligence-overview"] });
      void queryClient.invalidateQueries({ queryKey: ["intelligence-revision-queue"] });
      toast.success("Spaced repetition schedule updated.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Could not record revision.");
    },
  });

  const commitmentMutation = useMutation({
    mutationFn: () =>
      updateStudyCommitment({
        dailyGoalMinutes: goalMinutesInput,
        preferredWindow: preferredWindowInput,
        intentionIfThen: intentionInput.trim(),
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["behavioral-state"] });
      toast.success("Study commitment updated.");
    },
  });

  const recoveryMutation = useMutation({
    mutationFn: () => acceptRecoveryPlan(),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["behavioral-state"] });
      toast.success("Gentle recovery plan activated.");
    },
  });

  const reflectionMutation = useMutation({
    mutationFn: () =>
      saveWeeklyReflection({
        wins: winsInput.trim(),
        blockers: blockersInput.trim(),
        adjustmentPlan: adjustmentInput.trim(),
        confidenceRating: 4,
      }),
    onSuccess: () => {
      setWinsInput("");
      setBlockersInput("");
      setAdjustmentInput("");
      void queryClient.invalidateQueries({ queryKey: ["behavioral-state"] });
      toast.success("Weekly reflection saved.");
    },
  });

  useQueryErrorLogger("ProgressPage:summary", summaryQuery.error);
  useQueryErrorLogger("ProgressPage:history", historyQuery.error);

  const clearHistoryMutation = useMutation({
    mutationFn: (entryIds?: string[]) => clearProgressHistory(entryIds),
    onSuccess: (result) => {
      if (selectedHistoryIds.length) {
        queryClient.setQueryData(["progress-history"], (current: typeof history | undefined) =>
          (current || []).filter((entry) => !selectedHistoryIds.includes(entry.id)),
        );
      } else {
        queryClient.setQueryData(["progress-history"], []);
      }
      setSelectedHistoryIds([]);
      toast.success(
        result.deleted
          ? `Progress history cleared from ${result.deleted} saved snapshot${result.deleted === 1 ? "" : "s"}.`
          : "Progress history was already empty.",
      );
    },
    onError: (error) => {
      toast.error(error instanceof Error ? error.message : "Unable to clear progress history.");
    },
  });

  const summary = summaryQuery.data ?? null;
  const history = useMemo(
    () => (Array.isArray(historyQuery.data) ? historyQuery.data : []),
    [historyQuery.data],
  );
  const isBooting = summaryQuery.isPending && !summary;
  const hasError = summaryQuery.isError;
  const hasHistorySyncIssue = historyQuery.isError;

  useEffect(() => {
    setSelectedHistoryIds((current) => current.filter((entryId) => history.some((entry) => entry.id === entryId)));
  }, [history]);

  const allHistorySelected = history.length > 0 && selectedHistoryIds.length === history.length;

  function toggleHistoryEntry(entryId: string, checked: boolean | "indeterminate") {
    setSelectedHistoryIds((current) => {
      if (checked) {
        return current.includes(entryId) ? current : [...current, entryId];
      }

      return current.filter((value) => value !== entryId);
    });
  }

  function handleRetry() {
    void summaryQuery.refetch();
    void historyQuery.refetch();
  }

  if (isBooting) {
    return <ProgressSkeleton />;
  }

  return (
    <div className="grid gap-6">
      <section className="surface-panel-strong p-6 md:p-7">
        <p className="section-label">Progress</p>
        <h2 className="mt-2 font-heading text-4xl text-foreground md:text-5xl">
          Track the trend, not just today's mood.
        </h2>
      </section>

      {hasError && (
        <SoftSyncNotice
          title="Some live progress data is temporarily unavailable."
          description="The page is still usable with safe defaults. Retry to pull the latest analytics."
          actionLabel="Retry"
          onAction={handleRetry}
        />
      )}

      <StatsGrid
        metrics={[
          {
            label: "Streak",
            value: `${summary?.streak ?? 0}d`,
            helper: "Consecutive active days across logs, completed tasks, and sessions.",
          },
          {
            label: "Consistency",
            value: `${Math.round(summary?.consistencyScore ?? 0)}%`,
            helper: "How often you show up within the last two weeks.",
          },
          {
            label: "Readiness",
            value: `${Math.round(summary?.readinessScore ?? 0)}%`,
            helper: "Blend of execution, quality, and sustained coverage.",
          },
          {
            label: "Hours Logged",
            value: `${Number(summary?.totalHoursLogged ?? 0).toFixed(1)}h`,
            helper: "Study time plus Power Pocket minutes translated into hours.",
          },
        ]}
      />

      <div className="grid gap-6 xl:grid-cols-[0.84fr_1.16fr]">
        <XPBar
          streak={summary?.streak ?? 0}
          missionsCompleted={summary?.missionsCompleted ?? 0}
        />
        <DashboardProgressCharts
          weeklyProgress={summary?.weeklyProgress ?? []}
          topicStrength={summary?.topicStrength ?? []}
        />
      </div>

      <section className="surface-panel p-6 md:p-7">
        <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
          <div>
            <p className="section-label">History</p>
            <h3 className="mt-2 font-heading text-3xl text-foreground">Daily snapshots</h3>
          </div>

          <div className="flex flex-wrap gap-3">
            <Button
              type="button"
              variant="outline"
              className="h-11 gap-2 border-border/80 bg-background/70"
              disabled={!history.length}
              onClick={() => setSelectedHistoryIds(allHistorySelected ? [] : history.map((entry) => entry.id))}
            >
              {allHistorySelected ? "Clear selection" : "Select all"}
            </Button>

            <ClearHistoryButton
              title="Clear selected snapshots?"
              description="This removes only the selected daily snapshot rows for this account."
              onConfirm={() => clearHistoryMutation.mutate(selectedHistoryIds)}
              pending={clearHistoryMutation.isPending}
              disabled={!selectedHistoryIds.length}
              buttonLabel="Clear selected"
              confirmLabel="Clear selected"
              className="h-11 gap-2 border-border/80 bg-background/70"
            />

            <ClearHistoryButton
              title="Clear all progress history?"
              description="This removes every saved progress snapshot row for this account. Fresh activity can create new snapshots later."
              onConfirm={() => clearHistoryMutation.mutate()}
              pending={clearHistoryMutation.isPending}
              disabled={!history.length}
              buttonLabel="Clear all"
              confirmLabel="Clear all"
              className="h-11 gap-2 border-border/80 bg-background/70"
            />
          </div>
        </div>
        <div className="mt-6 space-y-3">
          {hasHistorySyncIssue && (
            <SoftSyncNotice
              title="Saved progress history is temporarily unavailable."
              description="Your latest readiness metrics are still visible. Retry when you want the recent snapshot list back."
              actionLabel="Retry"
              onAction={() => void historyQuery.refetch()}
            />
          )}

          {history.map((entry) => (
            <div key={entry.id} className="rounded-2xl border border-border/80 bg-card/70 p-4">
              <div className="flex gap-3">
                <Checkbox
                  checked={selectedHistoryIds.includes(entry.id)}
                  onCheckedChange={(checked) => toggleHistoryEntry(entry.id, checked)}
                  className="mt-1"
                />
                <div className="min-w-0 flex-1">
                  <div className="flex flex-col gap-2 md:flex-row md:items-end md:justify-between">
                    <div>
                      <p className="text-xs uppercase tracking-[0.18em] text-muted-foreground">
                        {new Date(entry.statDate).toLocaleDateString("en-IN", {
                          day: "2-digit",
                          month: "short",
                          year: "numeric",
                        })}
                      </p>
                      <p className="mt-2 text-sm leading-6 text-foreground/80">
                        Execution {Math.round(Number(entry.executionRate) || 0)}% / Readiness {Math.round(Number(entry.readinessScore) || 0)}% / Consistency {Math.round(Number(entry.consistencyScore) || 0)}%
                      </p>
                    </div>
                    <p className="text-sm uppercase tracking-[0.16em] text-muted-foreground">
                      {entry.tasksCompleted} tasks / {Number(entry.totalHours || 0).toFixed(1)}h
                    </p>
                  </div>
                </div>
              </div>
            </div>
          ))}
          {!history.length && !historyQuery.isPending && !historyQuery.isError && (
            <div className="rounded-2xl border border-border/80 bg-card/70 p-5 text-sm leading-6 text-muted-foreground">
              No daily snapshots yet. Once you log work, streak and consistency history will accumulate here.
            </div>
          )}
        </div>
      </section>

      {intelQuery.data && (
        <section className="surface-panel p-6 md:p-7 space-y-5">
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div>
              <p className="section-label">Placement Intelligence Engine</p>
              <h3 className="mt-2 font-heading text-3xl text-foreground">
                12-Domain Mastery &amp; Evidence Confidence
              </h3>
              <p className="mt-1 text-xs text-muted-foreground">{intelQuery.data.confidenceReason}</p>
            </div>
            <span className="rounded-full border border-primary/40 bg-primary/10 px-3 py-1 text-xs uppercase tracking-wider text-foreground">
              Confidence: {intelQuery.data.confidenceLevel} ({intelQuery.data.totalEvidenceCount} events)
            </span>
          </div>

          {intelQuery.data.recommendedNextAction && (
            <div className="flex flex-col gap-3 rounded-xl border border-primary/35 bg-primary/5 p-4 md:flex-row md:items-center md:justify-between">
              <div>
                <p className="text-xs uppercase tracking-[0.16em] text-primary">
                  Highest-Impact Next Step • {intelQuery.data.recommendedNextAction.estimatedMinutes} min
                </p>
                <p className="mt-1 font-semibold text-foreground">{intelQuery.data.recommendedNextAction.title}</p>
                <p className="text-xs text-muted-foreground">{intelQuery.data.recommendedNextAction.reason}</p>
              </div>
              <Button asChild size="sm">
                <Link to="/assessments">Practice Now</Link>
              </Button>
            </div>
          )}

          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {intelQuery.data.domains.map((dom) => (
              <div key={dom.domain} className="rounded-xl border border-border/80 bg-card/60 p-4">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-medium text-foreground">{dom.label}</span>
                  <span className="text-xs font-mono text-muted-foreground">
                    {dom.score != null ? `${Math.round(dom.score)}%` : "Untested"}
                  </span>
                </div>
                <p className="mt-1 text-[11px] uppercase tracking-wider text-muted-foreground">
                  {dom.status} • {dom.coveredSkills}/{dom.totalSkills} skills • {dom.confidenceLevel}
                </p>
              </div>
            ))}
          </div>

          {((revisionQuery.data?.overdue.length || 0) + (revisionQuery.data?.due.length || 0)) > 0 && (
            <div className="border-t border-border/70 pt-4 space-y-3">
              <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">
                SM-2 Spaced Revision Queue ({revisionQuery.data?.dueTotal || 0} due)
              </p>
              <div className="space-y-2">
                {[...(revisionQuery.data?.overdue || []), ...(revisionQuery.data?.due || [])].slice(0, 6).map((skill) => (
                  <div
                    key={skill.skillKey}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-border/80 bg-background/60 p-3.5"
                  >
                    <div>
                      <p className="text-sm font-medium text-foreground">{skill.skillName}</p>
                      <p className="text-xs text-muted-foreground">
                        Mastery {Math.round(skill.masteryScore)}% • Difficulty {skill.difficultyLevel}
                      </p>
                    </div>
                    <div className="flex gap-2">
                      <Button
                        type="button"
                        size="sm"
                        variant="outline"
                        disabled={revisionMutation.isPending}
                        onClick={() => revisionMutation.mutate({ skillKey: skill.skillKey, quality: 2 })}
                      >
                        Needs Review
                      </Button>
                      <Button
                        type="button"
                        size="sm"
                        disabled={revisionMutation.isPending}
                        onClick={() => revisionMutation.mutate({ skillKey: skill.skillKey, quality: 4 })}
                      >
                        Good Recall
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </section>
      )}

      {behavioralQuery.data && (
        <section className="surface-panel p-6 md:p-7 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="section-label">Habits, Recovery &amp; Weekly Reflection</p>
              <h3 className="mt-2 font-heading text-3xl text-foreground">
                {behavioralQuery.data.milestoneMessage}
              </h3>
            </div>
            <span className="text-xs font-mono text-muted-foreground">
              {behavioralQuery.data.weeklyFocusMinutes}/{behavioralQuery.data.weeklyGoalMinutes} min weekly
            </span>
          </div>

          {behavioralQuery.data.recoveryNeeded && behavioralQuery.data.recoveryPrompt && (
            <div className="flex flex-col gap-3 rounded-xl border border-amber-400/35 bg-amber-500/10 p-4 md:flex-row md:items-center md:justify-between">
              <div>
                <p className="font-semibold text-amber-200">{behavioralQuery.data.recoveryPrompt.headline}</p>
                <p className="text-xs text-amber-100/85">{behavioralQuery.data.recoveryPrompt.message}</p>
              </div>
              <Button type="button" onClick={() => recoveryMutation.mutate()} disabled={recoveryMutation.isPending}>
                {behavioralQuery.data.recoveryPrompt.ctaLabel}
              </Button>
            </div>
          )}

          <div className="grid gap-6 md:grid-cols-2">
            <div className="space-y-3 rounded-xl border border-border/80 bg-card/60 p-4">
              <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">Implementation Intention</p>
              <div className="grid grid-cols-2 gap-3">
                <Input
                  type="number"
                  min={15}
                  max={360}
                  value={goalMinutesInput}
                  onChange={(e) => setGoalMinutesInput(Number(e.target.value) || 60)}
                  placeholder="Daily minutes"
                />
                <select
                  aria-label="Preferred study window"
                  value={preferredWindowInput}
                  onChange={(e) => setPreferredWindowInput(e.target.value)}
                  className="h-10 rounded-md border border-input bg-background px-3 text-sm text-foreground"
                >
                  <option value="morning">Morning</option>
                  <option value="afternoon">Afternoon</option>
                  <option value="evening">Evening</option>
                  <option value="night">Night</option>
                </select>
              </div>
              <Input
                placeholder="If [trigger time/place], then I will [study action]..."
                value={intentionInput}
                onChange={(e) => setIntentionInput(e.target.value)}
              />
              <Button
                type="button"
                variant="outline"
                disabled={commitmentMutation.isPending}
                onClick={() => commitmentMutation.mutate()}
              >
                Save Study Commitment
              </Button>
            </div>

            <div className="space-y-3 rounded-xl border border-border/80 bg-card/60 p-4">
              <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">Weekly Reflection</p>
              <Input
                placeholder="Key wins this week"
                value={winsInput}
                onChange={(e) => setWinsInput(e.target.value)}
              />
              <Input
                placeholder="Blockers encountered"
                value={blockersInput}
                onChange={(e) => setBlockersInput(e.target.value)}
              />
              <Textarea
                rows={2}
                placeholder="Concrete adjustment for next week"
                value={adjustmentInput}
                onChange={(e) => setAdjustmentInput(e.target.value)}
              />
              <Button
                type="button"
                variant="outline"
                disabled={(!winsInput.trim() && !blockersInput.trim()) || reflectionMutation.isPending}
                onClick={() => reflectionMutation.mutate()}
              >
                Log Reflection
              </Button>
            </div>
          </div>
        </section>
      )}
    </div>
  );
}
