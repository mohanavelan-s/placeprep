import { useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckCircle2, Loader2, Mic, MicOff, Play, Send, Trash2 } from "lucide-react";
import { toast } from "sonner";

import SoftSyncNotice from "@/components/SoftSyncNotice";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { useQueryErrorLogger } from "@/hooks/use-query-error-logger";
import {
  completeInterviewSession,
  deleteInterviewSession,
  fetchInterviewOverview,
  fetchInterviewSession,
  respondInterviewSession,
  startInterviewSession,
  type InterviewSessionDetail,
  type InterviewTurnEvaluation,
} from "@/lib/api";

interface BrowserSpeechRecognition {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  onresult: ((ev: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

const INTERVIEW_MODES = [
  { key: "technical", label: "Technical" },
  { key: "coding", label: "Coding Walkthrough" },
  { key: "sql", label: "SQL & DBMS" },
  { key: "project", label: "Project Deep Dive" },
  { key: "behavioral", label: "Behavioral" },
  { key: "hr", label: "HR & Culture" },
];

export default function InterviewStudioPage() {
  const queryClient = useQueryClient();
  const [mode, setMode] = useState("technical");
  const [companyName, setCompanyName] = useState("");
  const [focusTopic, setFocusTopic] = useState("");
  const [activeSession, setActiveSession] = useState<InterviewSessionDetail | null>(null);
  const [lastEvaluation, setLastEvaluation] = useState<InterviewTurnEvaluation | null>(null);
  const [answerText, setAnswerText] = useState("");
  const [usedVoice, setUsedVoice] = useState(false);
  const [isListening, setIsListening] = useState(false);
  const startedAnswerAtRef = useRef<number>(Date.now());
  const recognitionRef = useRef<BrowserSpeechRecognition | null>(null);

  const overviewQuery = useQuery({
    queryKey: ["interview-overview"],
    queryFn: fetchInterviewOverview,
  });

  useQueryErrorLogger("InterviewStudio:overview", overviewQuery.error);

  const startMutation = useMutation({
    mutationFn: () =>
      startInterviewSession({
        mode,
        companyName: companyName.trim() || undefined,
        focusTopic: focusTopic.trim() || undefined,
      }),
    onSuccess: (session) => {
      setActiveSession(session);
      setLastEvaluation(null);
      setAnswerText("");
      setUsedVoice(false);
      startedAnswerAtRef.current = Date.now();
      void queryClient.invalidateQueries({ queryKey: ["interview-overview"] });
      toast.success("Interview session started.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Could not start interview.");
    },
  });

  const respondMutation = useMutation({
    mutationFn: () => {
      if (!activeSession) {
        throw new Error("No active interview session.");
      }
      const trimmed = answerText.trim();
      const words = trimmed ? trimmed.split(/\s+/).length : 0;
      const elapsedSec = Math.max(5, Math.round((Date.now() - startedAnswerAtRef.current) / 1000));
      return respondInterviewSession(activeSession.id, {
        answer: trimmed,
        durationSeconds: elapsedSec,
        wordCount: words,
        pauseCount: 0,
        usedVoiceDictation: usedVoice,
      });
    },
    onSuccess: (res) => {
      setActiveSession(res.session);
      setLastEvaluation(res.evaluation);
      setAnswerText("");
      setUsedVoice(false);
      startedAnswerAtRef.current = Date.now();
      void queryClient.invalidateQueries({ queryKey: ["interview-overview"] });
      void queryClient.invalidateQueries({ queryKey: ["intelligence-overview"] });
      toast.success("Response scored.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Failed to score response.");
    },
  });

  const completeMutation = useMutation({
    mutationFn: () => {
      if (!activeSession) {
        throw new Error("No active interview session.");
      }
      return completeInterviewSession(activeSession.id);
    },
    onSuccess: (session) => {
      setActiveSession(session);
      void queryClient.invalidateQueries({ queryKey: ["interview-overview"] });
      toast.success("Interview session completed.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Could not finalize interview.");
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => deleteInterviewSession(id),
    onSuccess: (_, id) => {
      if (activeSession?.id === id) {
        setActiveSession(null);
      }
      void queryClient.invalidateQueries({ queryKey: ["interview-overview"] });
      toast.success("Session deleted.");
    },
  });

  function toggleVoiceDictation() {
    if (isListening && recognitionRef.current) {
      recognitionRef.current.stop();
      setIsListening(false);
      return;
    }

    const win = window as unknown as {
      SpeechRecognition?: new () => BrowserSpeechRecognition;
      webkitSpeechRecognition?: new () => BrowserSpeechRecognition;
    };
    const RecCtor = win.SpeechRecognition || win.webkitSpeechRecognition;
    if (!RecCtor) {
      toast.info("Browser speech recognition is unavailable here; type your explanation directly.");
      return;
    }

    const rec = new RecCtor();
    rec.lang = "en-US";
    rec.interimResults = false;
    rec.continuous = false;
    rec.onresult = (event) => {
      const firstResult = event.results?.[0]?.[0]?.transcript;
      if (firstResult) {
        setAnswerText((prev) => (prev ? `${prev.trim()} ${firstResult}` : firstResult));
        setUsedVoice(true);
      }
      setIsListening(false);
    };
    rec.onerror = () => {
      setIsListening(false);
    };
    rec.onend = () => {
      setIsListening(false);
    };
    recognitionRef.current = rec;
    setIsListening(true);
    rec.start();
  }

  const overview = overviewQuery.data;
  const currentPromptTurn =
    activeSession?.turns?.find((t) => !t.userAnswer) ||
    activeSession?.turns?.[activeSession.turns.length - 1];

  return (
    <div className="grid gap-6">
      <section className="surface-panel-strong p-6 md:p-7">
        <p className="section-label">Interview Studio</p>
        <h2 className="mt-2 font-heading text-4xl text-foreground md:text-5xl">
          Structured technical, SQL &amp; behavioral simulation.
        </h2>
        <div className="mt-4 flex flex-wrap gap-4 text-xs text-muted-foreground">
          <span>Completed sessions: {overview?.completedCount ?? 0}</span>
          <span>
            Average score:{" "}
            {overview?.averageScore != null ? `${Math.round(overview.averageScore)}%` : "No scores yet"}
          </span>
        </div>
        {overview?.speechDisclaimer && (
          <p className="mt-3 text-xs text-muted-foreground/90">{overview.speechDisclaimer}</p>
        )}
      </section>

      {overviewQuery.isError && (
        <SoftSyncNotice
          title="Interview Studio overview unavailable."
          description="Retry loading your previous interview sessions."
          actionLabel="Retry"
          onAction={() => void overviewQuery.refetch()}
        />
      )}

      <div className="grid gap-6 lg:grid-cols-[0.85fr_1.15fr]">
        <section className="surface-panel p-6 space-y-4">
          <h3 className="font-heading text-2xl text-foreground">Configure Simulation</h3>
          <div className="flex flex-wrap gap-2">
            {INTERVIEW_MODES.map((m) => (
              <Button
                key={m.key}
                type="button"
                size="sm"
                variant={mode === m.key ? "default" : "outline"}
                onClick={() => setMode(m.key)}
              >
                {m.label}
              </Button>
            ))}
          </div>
          <Input
            placeholder="Target company (optional)"
            value={companyName}
            onChange={(e) => setCompanyName(e.target.value)}
          />
          <Input
            placeholder="Focus topic (e.g. Indexing, Trees, Conflict Resolution)"
            value={focusTopic}
            onChange={(e) => setFocusTopic(e.target.value)}
          />
          <Button
            type="button"
            className="w-full gap-2"
            disabled={startMutation.isPending}
            onClick={() => startMutation.mutate()}
          >
            {startMutation.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Play className="h-4 w-4" />}
            Start Mock Session
          </Button>

          <div className="border-t border-border/70 pt-4 space-y-2.5">
            <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">Recent Sessions</p>
            {(overview?.sessions || []).map((s) => (
              <div
                key={s.id}
                className="flex items-center justify-between gap-2 rounded-xl border border-border/80 bg-card/60 p-3"
              >
                <button
                  type="button"
                  className="min-w-0 flex-1 text-left"
                  onClick={async () => {
                    const detail = await fetchInterviewSession(s.id);
                    setActiveSession(detail);
                    setLastEvaluation(null);
                  }}
                >
                  <p className="truncate text-sm font-medium text-foreground">
                    {s.mode.toUpperCase()} {s.focusTopic ? `• ${s.focusTopic}` : ""}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {s.status} {s.overallScore != null ? `• ${Math.round(s.overallScore)}%` : ""}
                  </p>
                </button>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  aria-label={`Delete ${s.mode.toUpperCase()} interview${s.focusTopic ? ` on ${s.focusTopic}` : ""}`}
                  onClick={() => deleteMutation.mutate(s.id)}
                >
                  <Trash2 className="h-4 w-4 text-muted-foreground" />
                </Button>
              </div>
            ))}
          </div>
        </section>

        <section className="surface-panel p-6 space-y-4">
          {!activeSession ? (
            <div className="py-12 text-center text-sm text-muted-foreground">
              Choose a mode and launch a simulation to practice structured problem explanations and follow-up handling.
            </div>
          ) : (
            <>
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border/70 pb-3">
                <div>
                  <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">
                    {activeSession.mode} • {activeSession.status}
                  </p>
                  <h3 className="font-heading text-2xl text-foreground">
                    {activeSession.focusTopic || activeSession.targetRole || "Interview Session"}
                  </h3>
                </div>
                {activeSession.status !== "completed" && (
                  <Button
                    type="button"
                    variant="outline"
                    disabled={completeMutation.isPending}
                    onClick={() => completeMutation.mutate()}
                    className="gap-2"
                  >
                    <CheckCircle2 className="h-4 w-4" />
                    Finish &amp; Score
                  </Button>
                )}
              </div>

              {currentPromptTurn && (
                <div className="rounded-xl border border-primary/35 bg-primary/5 p-4 space-y-2">
                  <p className="text-xs uppercase tracking-[0.16em] text-primary">
                    Interviewer Prompt ({currentPromptTurn.questionType})
                  </p>
                  <p className="text-sm leading-6 text-foreground">{currentPromptTurn.prompt}</p>
                  {currentPromptTurn.expectedConcepts?.length > 0 && (
                    <p className="text-xs text-muted-foreground">
                      Key rubric checkpoints: {currentPromptTurn.expectedConcepts.join(" • ")}
                    </p>
                  )}
                </div>
              )}

              {activeSession.status !== "completed" && (
                <div className="space-y-3">
                  <Textarea
                    rows={5}
                    placeholder="Walk through your reasoning, complexity, trade-offs, or concrete examples..."
                    value={answerText}
                    onChange={(e) => setAnswerText(e.target.value)}
                  />
                  <div className="flex flex-wrap gap-2">
                    <Button
                      type="button"
                      disabled={!answerText.trim() || respondMutation.isPending}
                      onClick={() => respondMutation.mutate()}
                      className="gap-2"
                    >
                      {respondMutation.isPending ? (
                        <Loader2 className="h-4 w-4 animate-spin" />
                      ) : (
                        <Send className="h-4 w-4" />
                      )}
                      Submit Answer
                    </Button>
                    <Button
                      type="button"
                      variant="outline"
                      onClick={toggleVoiceDictation}
                      className="gap-2"
                    >
                      {isListening ? <MicOff className="h-4 w-4 text-rose-400" /> : <Mic className="h-4 w-4" />}
                      {isListening ? "Stop Dictation" : "Voice Dictation"}
                    </Button>
                  </div>
                </div>
              )}

              {lastEvaluation && (
                <div className="rounded-xl border border-border/80 bg-card/70 p-4 space-y-2">
                  <p className="font-semibold text-foreground">
                    Turn Rubric Score: {Math.round(lastEvaluation.score)}%
                  </p>
                  <p className="text-xs text-muted-foreground">
                    Technical {Math.round(lastEvaluation.technicalCorrectness)}% • Clarity{" "}
                    {Math.round(lastEvaluation.explanationClarity)}% • Structure{" "}
                    {Math.round(lastEvaluation.logicalStructure)}% • Communication{" "}
                    {Math.round(lastEvaluation.communication)}% • Approach{" "}
                    {Math.round(lastEvaluation.problemSolving)}%
                  </p>
                  <p className="text-sm text-foreground/85">{lastEvaluation.feedback}</p>
                  {lastEvaluation.gapSummary && (
                    <p className="text-xs text-amber-200">Gap: {lastEvaluation.gapSummary}</p>
                  )}
                </div>
              )}

              {activeSession.status === "completed" && (
                <div className="rounded-xl border border-emerald-400/30 bg-emerald-500/10 p-4 space-y-2">
                  <p className="font-semibold text-emerald-200">
                    Session Overall Score: {Math.round(activeSession.overallScore ?? 0)}%
                  </p>
                  {activeSession.actionableFeedback?.length > 0 && (
                    <ul className="list-disc pl-4 text-xs text-foreground/90 space-y-1">
                      {activeSession.actionableFeedback.map((fb, idx) => (
                        <li key={idx}>{fb}</li>
                      ))}
                    </ul>
                  )}
                </div>
              )}
            </>
          )}
        </section>
      </div>
    </div>
  );
}
