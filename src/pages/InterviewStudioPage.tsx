import { useCallback, useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Camera,
  CameraOff,
  CheckCircle2,
  Eye,
  Loader2,
  Mic,
  MicOff,
  Play,
  Send,
  Trash2,
  Volume2,
  VolumeX,
} from "lucide-react";
import { toast } from "sonner";

import PlacePrepRobotInterviewer, { type RobotActionState } from "@/components/PlacePrepRobotInterviewer";
import SoftSyncNotice from "@/components/SoftSyncNotice";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { useAuth } from "@/context/AuthContext";
import { usePresenceTracker } from "@/hooks/usePresenceTracker";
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
import { TARGET_ROLES } from "@/lib/topics";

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
  const { user } = useAuth();
  const [mode, setMode] = useState("technical");
  const [targetRole, setTargetRole] = useState(user?.targetRole || "Backend Engineer");
  const [companyName, setCompanyName] = useState("");
  const [focusTopic, setFocusTopic] = useState("");
  const [activeSession, setActiveSession] = useState<InterviewSessionDetail | null>(null);
  const [lastEvaluation, setLastEvaluation] = useState<InterviewTurnEvaluation | null>(null);
  const [answerText, setAnswerText] = useState("");
  const [usedVoice, setUsedVoice] = useState(false);
  const [isListening, setIsListening] = useState(false);
  const [voiceEnabled, setVoiceEnabled] = useState(true);
  const [robotState, setRobotState] = useState<RobotActionState>("idle");
  const startedAnswerAtRef = useRef<number>(Date.now());
  const recognitionRef = useRef<BrowserSpeechRecognition | null>(null);
  const nodTimerRef = useRef<number | null>(null);

  const { videoRef, snapshot: presence, startTracking, stopTracking, resetTurnStats, getTurnMetrics } =
    usePresenceTracker();

  useEffect(() => {
    if (user?.targetRole) {
      setTargetRole(user.targetRole);
    }
  }, [user?.targetRole]);

  const overviewQuery = useQuery({
    queryKey: ["interview-overview"],
    queryFn: fetchInterviewOverview,
  });

  useQueryErrorLogger("InterviewStudio:overview", overviewQuery.error);

  const speakPrompt = useCallback(
    (text: string) => {
      if (!voiceEnabled || typeof window === "undefined" || !("speechSynthesis" in window)) {
        setRobotState("listening");
        return;
      }
      try {
        window.speechSynthesis.cancel();
        const utter = new SpeechSynthesisUtterance(text);
        utter.rate = 0.98;
        utter.pitch = 0.95;
        utter.onstart = () => setRobotState("talking");
        utter.onend = () => setRobotState("listening");
        utter.onerror = () => setRobotState("listening");
        setRobotState("talking");
        window.speechSynthesis.speak(utter);
      } catch {
        setRobotState("listening");
      }
    },
    [voiceEnabled]
  );

  // Clean up TTS on unmount
  useEffect(() => {
    return () => {
      if (typeof window !== "undefined" && "speechSynthesis" in window) {
        window.speechSynthesis.cancel();
      }
      if (nodTimerRef.current) window.clearTimeout(nodTimerRef.current);
    };
  }, []);

  // Subtle nodding reaction while the candidate is actively speaking or typing
  useEffect(() => {
    if (!activeSession || activeSession.status === "completed") return;
    if (isListening || answerText.length > 20) {
      if (robotState === "listening") {
        const timer = window.setTimeout(() => {
          setRobotState("nodding");
          nodTimerRef.current = window.setTimeout(() => {
            setRobotState("listening");
          }, 1900);
        }, 3200);
        return () => window.clearTimeout(timer);
      }
    }
    return undefined;
  }, [activeSession, answerText.length, isListening, robotState]);

  const startMutation = useMutation({
    mutationFn: () =>
      startInterviewSession({
        mode,
        targetRole,
        companyName: companyName.trim() || undefined,
        focusTopic: focusTopic.trim() || undefined,
      }),
    onSuccess: (session) => {
      setActiveSession(session);
      setLastEvaluation(null);
      setAnswerText("");
      setUsedVoice(false);
      resetTurnStats();
      startedAnswerAtRef.current = Date.now();
      setRobotState("greeting");
      const firstPrompt = session.turns?.find((t) => !t.userAnswer)?.prompt;
      window.setTimeout(() => {
        if (firstPrompt) speakPrompt(firstPrompt);
        else setRobotState("listening");
      }, 950);
      void queryClient.invalidateQueries({ queryKey: ["interview-overview"] });
      toast.success("Mock interview started.");
    },
    onError: (err) => {
      setRobotState("idle");
      toast.error(err instanceof Error ? err.message : "Could not start interview.");
    },
  });

  const respondMutation = useMutation({
    mutationFn: () => {
      if (!activeSession) throw new Error("No active interview session.");
      setRobotState("thinking");
      const trimmed = answerText.trim();
      const words = trimmed ? trimmed.split(/\s+/).length : 0;
      const elapsedSec = Math.max(5, Math.round((Date.now() - startedAnswerAtRef.current) / 1000));
      const presenceMetrics = getTurnMetrics();
      return respondInterviewSession(activeSession.id, {
        answer: trimmed,
        durationSeconds: elapsedSec,
        wordCount: words,
        pauseCount: 0,
        usedVoiceDictation: usedVoice,
        presenceMetrics,
      });
    },
    onSuccess: (res) => {
      const nextSession = res?.session ?? (res as unknown as InterviewSessionDetail);
      const nextEval = res?.evaluation ?? null;
      setActiveSession(nextSession);
      setLastEvaluation(nextEval);
      setAnswerText("");
      setUsedVoice(false);
      resetTurnStats();
      startedAnswerAtRef.current = Date.now();

      if (nextEval && nextEval.score >= 75) {
        setRobotState("encouraging");
      } else if (nextEval?.followUpNeeded) {
        setRobotState("probing");
      } else {
        setRobotState("nodding");
      }

      const pendingPrompt =
        nextSession?.status !== "completed"
          ? nextSession?.turns?.find((t) => !t.userAnswer)?.prompt
          : null;
      if (pendingPrompt) {
        window.setTimeout(() => speakPrompt(pendingPrompt), 1400);
      } else if (nextSession?.status === "completed") {
        window.setTimeout(() => setRobotState(nextEval && nextEval.score >= 75 ? "encouraging" : "idle"), 2000);
      }

      void queryClient.invalidateQueries({ queryKey: ["interview-overview"] });
      void queryClient.invalidateQueries({ queryKey: ["intelligence-overview"] });
      toast.success("Response scored.");
    },
    onError: (err) => {
      setRobotState("listening");
      toast.error(err instanceof Error ? err.message : "Failed to score response.");
    },
  });

  const completeMutation = useMutation({
    mutationFn: () => {
      if (!activeSession) throw new Error("No active interview session.");
      setRobotState("thinking");
      return completeInterviewSession(activeSession.id);
    },
    onSuccess: (session) => {
      setActiveSession(session);
      setRobotState((session.overallScore ?? 0) >= 75 ? "encouraging" : "idle");
      void queryClient.invalidateQueries({ queryKey: ["interview-overview"] });
      toast.success("Interview session completed.");
    },
    onError: (err) => {
      setRobotState("listening");
      toast.error(err instanceof Error ? err.message : "Could not finalize interview.");
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => deleteInterviewSession(id),
    onSuccess: (_, id) => {
      if (activeSession?.id === id) {
        setActiveSession(null);
        setRobotState("idle");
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
    rec.onerror = () => setIsListening(false);
    rec.onend = () => setIsListening(false);
    recognitionRef.current = rec;
    setIsListening(true);
    setRobotState("listening");
    rec.start();
  }

  const overview = overviewQuery.data;
  const currentPromptTurn =
    activeSession?.turns?.find((t) => !t.userAnswer) ||
    activeSession?.turns?.[activeSession.turns.length - 1];

  return (
    <div className="grid gap-6">
      <section className="surface-panel-strong p-6 md:p-7">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-end lg:justify-between">
          <div>
            <p className="section-label">Interview Studio</p>
            <h2 className="mt-2 font-heading text-4xl text-foreground md:text-5xl">
              Live mock room with reactive coaching.
            </h2>
            <div className="mt-3 flex flex-wrap gap-4 text-xs text-zinc-400">
              <span>Completed sessions: {overview?.completedCount ?? 0}</span>
              <span>
                Average score:{" "}
                {overview?.averageScore != null ? `${Math.round(overview.averageScore)}%` : "No scores yet"}
              </span>
            </div>
            {overview?.speechDisclaimer && (
              <p className="mt-2 max-w-3xl text-xs text-zinc-500">{overview.speechDisclaimer}</p>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="gap-1.5 border-white/15 bg-[#09090B] text-xs"
              onClick={() => {
                setVoiceEnabled((prev) => {
                  if (prev && typeof window !== "undefined" && "speechSynthesis" in window) {
                    window.speechSynthesis.cancel();
                  }
                  return !prev;
                });
              }}
            >
              {voiceEnabled ? <Volume2 className="h-3.5 w-3.5 text-primary" /> : <VolumeX className="h-3.5 w-3.5 text-zinc-500" />}
              {voiceEnabled ? "Robot voice on" : "Robot voice muted"}
            </Button>
            <Button
              type="button"
              variant={presence.cameraActive ? "default" : "outline"}
              size="sm"
              className="gap-1.5 text-xs"
              onClick={() => {
                if (presence.cameraActive) stopTracking();
                else void startTracking();
              }}
            >
              {presence.cameraActive ? <CameraOff className="h-3.5 w-3.5" /> : <Camera className="h-3.5 w-3.5" />}
              {presence.cameraActive ? "Stop Tracking" : "Enable Eye & Body Tracking"}
            </Button>
          </div>
        </div>
      </section>

      {overviewQuery.isError && (
        <SoftSyncNotice
          title="Interview Studio overview unavailable."
          description="Retry loading your previous interview sessions."
          actionLabel="Retry"
          onAction={() => void overviewQuery.refetch()}
        />
      )}

      <div className="grid gap-6 xl:grid-cols-[0.82fr_1.18fr]">
        {/* LEFT COLUMN: Configuration & Live Camera Mirror + Telemetry */}
        <section className="space-y-5">
          <div className="surface-panel p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-heading text-2xl text-foreground">Configure Session</h3>
              <span className="text-[11px] font-mono uppercase tracking-wider text-zinc-500">Dynamic</span>
            </div>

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

            <div>
              <label className="mb-1.5 block text-[11px] font-mono uppercase tracking-wider text-zinc-500">
                Target Role
              </label>
              <Select value={targetRole} onValueChange={setTargetRole}>
                <SelectTrigger aria-label="Interview target role" className="border-white/10 bg-[#09090B]">
                  <SelectValue placeholder="Choose target role" />
                </SelectTrigger>
                <SelectContent>
                  {TARGET_ROLES.map((role) => (
                    <SelectItem key={role} value={role}>
                      {role}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <Input
              placeholder="Target company (optional)"
              value={companyName}
              onChange={(e) => setCompanyName(e.target.value)}
            />
            <Input
              placeholder="Focus topic (e.g. RAG, Indexing, STAR conflict)"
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
          </div>

          {/* Live Webcam Mirror & Eye/Body Telemetry */}
          <div className="surface-panel p-5 space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Eye className="h-4 w-4 text-primary" />
                <h3 className="text-sm font-semibold uppercase tracking-[0.14em] text-[#F3EBDD]">
                  Presence &amp; Posture
                </h3>
              </div>
              <span
                className={`rounded-full border px-2 py-0.5 text-[10px] font-mono uppercase ${
                  presence.status === "tracking"
                    ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-300"
                    : "border-white/10 bg-white/[0.03] text-zinc-400"
                }`}
              >
                {presence.dominantCue}
              </span>
            </div>

            <div className="relative overflow-hidden rounded-xl border border-white/[0.08] bg-[#09090B] aspect-video flex items-center justify-center">
              <video
                ref={videoRef}
                muted
                playsInline
                className={`h-full w-full object-cover -scale-x-100 ${presence.cameraActive ? "block" : "hidden"}`}
              />
              {!presence.cameraActive && (
                <div className="px-4 text-center space-y-1.5">
                  <Camera className="mx-auto h-6 w-6 text-zinc-600" />
                  <p className="text-xs text-zinc-400">Webcam off — enable tracking for live eye-contact &amp; posture grading.</p>
                </div>
              )}
              {presence.cameraActive && (
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-4 rounded-xl border border-primary/35"
                />
              )}
            </div>

            <p className="text-[11px] leading-4 text-zinc-500">{presence.statusMessage}</p>

            {presence.status === "tracking" && presence.sampleCount > 0 && (
              <div className="grid grid-cols-2 gap-3 pt-1">
                <div className="rounded-lg border border-white/[0.07] bg-[#09090B]/70 p-2.5">
                  <div className="flex items-center justify-between text-[10px] font-mono uppercase text-zinc-400">
                    <span>Eye Contact</span>
                    <span className="text-[#F3EBDD]">{presence.eyeContactPct}%</span>
                  </div>
                  <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-white/[0.06]">
                    <div
                      className={`h-full rounded-full transition-all ${
                        presence.eyeContactPct >= 70 ? "bg-emerald-400" : presence.eyeContactPct >= 45 ? "bg-amber-400" : "bg-primary"
                      }`}
                      style={{ width: `${presence.eyeContactPct}%` }}
                    />
                  </div>
                </div>
                <div className="rounded-lg border border-white/[0.07] bg-[#09090B]/70 p-2.5">
                  <div className="flex items-center justify-between text-[10px] font-mono uppercase text-zinc-400">
                    <span>Posture</span>
                    <span className="text-[#F3EBDD]">{presence.postureStabilityPct}%</span>
                  </div>
                  <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-white/[0.06]">
                    <div
                      className={`h-full rounded-full transition-all ${
                        presence.postureStabilityPct >= 70 ? "bg-emerald-400" : presence.postureStabilityPct >= 45 ? "bg-amber-400" : "bg-primary"
                      }`}
                      style={{ width: `${presence.postureStabilityPct}%` }}
                    />
                  </div>
                </div>
                <div className="col-span-2 flex items-center justify-between text-[10px] font-mono text-zinc-500">
                  <span>Gaze-aways: {presence.gazeAwayCount}</span>
                  <span>Head tilts: {presence.headTiltWarnings}</span>
                  <span>Nods: {presence.nodCount}</span>
                </div>
              </div>
            )}
          </div>

          {/* Recent Sessions */}
          <div className="surface-panel p-5 space-y-2.5">
            <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">Recent Sessions</p>
            {(overview?.sessions || []).length === 0 ? (
              <p className="text-xs text-zinc-500">No mock sessions recorded yet.</p>
            ) : (
              (overview?.sessions || []).map((s) => (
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
                      setRobotState("idle");
                    }}
                  >
                    <p className="truncate text-sm font-medium text-foreground">
                      {s.mode.toUpperCase()} {s.focusTopic ? `• ${s.focusTopic}` : ""}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {s.targetRole ? `${s.targetRole} • ` : ""}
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
              ))
            )}
          </div>
        </section>

        {/* RIGHT COLUMN: PlacePrep Robot Interviewer Stage + Response Composer */}
        <section className="surface-panel p-5 md:p-6 space-y-5">
          <PlacePrepRobotInterviewer
            state={robotState}
            gazeOffsetX={presence.faceOffsetX}
            caption={
              activeSession
                ? `${activeSession.targetRole || targetRole} • ${activeSession.companyName || "Mock Interview"}`
                : "Your PlacePrep AI interviewer reacts live as you speak, nod, think, and answer."
            }
          />

          {!activeSession ? (
            <div className="rounded-xl border border-white/[0.07] bg-[#09090B]/60 p-5 text-center text-sm text-zinc-400">
              Select your target role and mode on the left, optionally enable camera tracking, and start a session. Every question adapts dynamically to your role.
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
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="text-xs uppercase tracking-[0.16em] text-primary">
                      Interviewer Prompt ({currentPromptTurn.questionType})
                    </p>
                    <button
                      type="button"
                      onClick={() => speakPrompt(currentPromptTurn.prompt)}
                      className="inline-flex items-center gap-1 text-[11px] font-mono text-zinc-400 hover:text-[#F3EBDD]"
                    >
                      <Volume2 className="h-3 w-3" />
                      Replay voice
                    </button>
                  </div>
                  <p className="text-sm leading-6 text-foreground">{currentPromptTurn.prompt}</p>
                  {currentPromptTurn.expectedConcepts?.length > 0 && (
                    <p className="text-xs text-muted-foreground">
                      Rubric checkpoints: {currentPromptTurn.expectedConcepts.join(" • ")}
                    </p>
                  )}
                </div>
              )}

              {activeSession.status !== "completed" && (
                <div className="space-y-3">
                  <Textarea
                    rows={5}
                    aria-label="Your interview response"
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
                      {isListening ? <MicOff className="h-4 w-4 text-primary" /> : <Mic className="h-4 w-4" />}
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
                    {lastEvaluation.eyeContactPct != null &&
                      ` • Eye Contact ${Math.round(lastEvaluation.eyeContactPct)}% • Posture ${Math.round(lastEvaluation.postureStabilityPct ?? 0)}%`}
                  </p>
                  <p className="text-sm text-foreground/85">{lastEvaluation.feedback}</p>
                  {lastEvaluation.presenceFeedback && (
                    <p className="text-xs text-zinc-300">{lastEvaluation.presenceFeedback}</p>
                  )}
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
