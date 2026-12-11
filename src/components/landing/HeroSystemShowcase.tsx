import { useState } from "react";
import {
  ArrowUpRight,
  BrainCircuit,
  ClipboardCheck,
  Code2,
  Globe,
  Layers,
  MessageSquareText,
  ShieldCheck,
  Smartphone,
  TimerReset,
} from "lucide-react";

type ShowcaseTab = "routine" | "practice" | "platforms";

const routineStages = [
  {
    step: "01",
    title: "Personalized Roadmap",
    detail: "Weekly study targets matched to your target role and weak spots",
    icon: BrainCircuit,
    tag: "Roadmap",
  },
  {
    step: "02",
    title: "Daily Tasks & Sprints",
    detail: "Clear daily checklist paired with 30-minute focus sessions",
    icon: TimerReset,
    tag: "Execution",
  },
  {
    step: "03",
    title: "Coding, SQL & Mock Tests",
    detail: "Solve curated problems, run SQL queries, and sit timed checks",
    icon: Code2,
    tag: "Practice",
  },
  {
    step: "04",
    title: "Direct Mentor Guidance",
    detail: "Step-by-step hints and problem explanations when you get stuck",
    icon: MessageSquareText,
    tag: "Guidance",
  },
];

const practiceModes = [
  {
    title: "DSA Problem Lookup",
    detail: "Open LeetCode problems by number, name, or URL with starter templates.",
    icon: Code2,
  },
  {
    title: "SQL Query Practice",
    detail: "Switch cleanly between MySQL and PostgreSQL for database interview drills.",
    icon: Layers,
  },
  {
    title: "Timed Assessments",
    detail: "Spot topic gaps with timed checks and update your study plan automatically.",
    icon: ClipboardCheck,
  },
  {
    title: "Resume Review",
    detail: "Check your resume against target roles for structure and missing keywords.",
    icon: ShieldCheck,
  },
];

export default function HeroSystemShowcase() {
  const [activeTab, setActiveTab] = useState<ShowcaseTab>("routine");

  return (
    <div className="relative mx-auto w-full min-w-0 max-w-[650px] lg:max-w-none">
      {/* Layered back-plane card for clean hardware/editorial depth */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -right-3 top-4 hidden h-[92%] w-[94%] rounded-2xl border border-white/[0.07] bg-[#0B0B0F]/85 shadow-2xl lg:block lg:[transform:perspective(1600px)_rotateY(-8deg)_rotateX(2deg)_translateZ(-30px)]"
      />

      {/* Primary angled dark obsidian showcase frame */}
      <div className="relative overflow-hidden rounded-2xl border border-white/[0.12] bg-[#0E0E12]/95 shadow-[0_32px_90px_rgba(0,0,0,0.85),0_0_64px_rgba(244,63,94,0.18)] transition-transform duration-500 lg:[transform:perspective(1600px)_rotateY(-8deg)_rotateX(2deg)] lg:hover:[transform:perspective(1600px)_rotateY(-4deg)_rotateX(1deg)]">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-x-10 top-0 h-px bg-gradient-to-r from-transparent via-white/30 to-transparent"
        />

        {/* Window bar */}
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-white/[0.08] bg-[#09090C] px-4 py-2.5">
          <div className="flex items-center gap-2">
            <div className="flex items-center gap-1.5" aria-hidden="true">
              <span className="h-2.5 w-2.5 rounded-full bg-[#D9534F]/80" />
              <span className="h-2.5 w-2.5 rounded-full bg-[#E6A23C]/70" />
              <span className="h-2.5 w-2.5 rounded-full bg-[#3FB950]/70" />
            </div>
            <span className="ml-1 text-[11px] font-medium text-[#A3A0A2]">
              PlacePrep Workspace
            </span>
          </div>

          <div
            role="tablist"
            aria-label="PlacePrep highlights"
            className="inline-flex items-center gap-1 rounded-full border border-white/[0.09] bg-[#121217] p-0.5"
          >
            {(
              [
                { key: "routine", label: "Daily Flow" },
                { key: "practice", label: "Practice" },
                { key: "platforms", label: "Devices" },
              ] as Array<{ key: ShowcaseTab; label: string }>
            ).map((tab) => {
              const selected = activeTab === tab.key;
              return (
                <button
                  key={tab.key}
                  type="button"
                  role="tab"
                  aria-selected={selected}
                  onClick={() => setActiveTab(tab.key)}
                  className={`min-h-[34px] rounded-full px-3 py-1.5 text-[11px] font-medium transition-colors ${
                    selected
                      ? "border border-[#FB7185]/45 bg-primary/20 text-[#F3F0EF]"
                      : "border border-transparent text-[#777478] hover:text-[#F3F0EF]"
                  }`}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>
        </div>

        {/* Body */}
        <div className="p-4 sm:p-5">
          {activeTab === "routine" && (
            <div className="space-y-3">
              <div className="flex items-center justify-between gap-2">
                <div>
                  <p className="text-[11px] uppercase tracking-[0.2em] text-[#777478]">
                    Preparation Cycle
                  </p>
                  <p className="mt-0.5 text-sm font-semibold text-[#F3F0EF]">
                    A clear system from day one to interview day
                  </p>
                </div>
              </div>

              <div className="space-y-2">
                {routineStages.map((stage) => {
                  const Icon = stage.icon;
                  return (
                    <div
                      key={stage.step}
                      className="flex items-center justify-between gap-3 rounded-xl border border-white/[0.08] bg-[#141419]/90 px-3.5 py-2.5 transition-colors hover:border-[#F43F5E]/35"
                    >
                      <div className="flex min-w-0 items-center gap-3">
                        <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-[#F43F5E]/30 bg-primary/15 text-[#FB7185]">
                          <Icon className="h-4 w-4" />
                        </div>
                        <div className="min-w-0">
                          <div className="flex min-w-0 items-center gap-2">
                            <span className="shrink-0 font-mono text-[10px] text-[#FB7185]">
                              {stage.step}
                            </span>
                            <p className="text-xs font-semibold text-[#F3F0EF] sm:truncate">
                              {stage.title}
                            </p>
                          </div>
                          <p className="mt-0.5 text-[11px] leading-4 text-[#A3A0A2] sm:truncate">
                            {stage.detail}
                          </p>
                        </div>
                      </div>
                      <span className="hidden shrink-0 rounded-md border border-white/[0.08] bg-[#0C0C10] px-2 py-0.5 text-[10px] text-[#A3A0A2] sm:inline-block">
                        {stage.tag}
                      </span>
                    </div>
                  );
                })}
              </div>

              <div className="rounded-xl border border-white/[0.08] bg-[#121216]/85 px-3.5 py-2.5">
                <div className="flex flex-wrap items-center justify-between gap-2 text-[11px]">
                  <span className="font-medium text-[#F3F0EF]">
                    Adaptive to your actual study pace
                  </span>
                  <span className="text-[#FB7185]">Plan · Practice · Track</span>
                </div>
              </div>
            </div>
          )}

          {activeTab === "practice" && (
            <div className="space-y-3">
              <div>
                <p className="text-[11px] uppercase tracking-[0.2em] text-[#777478]">
                  Focused Study Tools
                </p>
                <p className="mt-0.5 text-sm font-semibold text-[#F3F0EF]">
                  Everything built for real placement rounds
                </p>
              </div>

              <div className="grid gap-2.5 sm:grid-cols-2">
                {practiceModes.map((mode) => {
                  const Icon = mode.icon;
                  return (
                    <div
                      key={mode.title}
                      className="rounded-xl border border-white/[0.08] bg-[#141419]/90 p-3.5"
                    >
                      <div className="flex items-center gap-2">
                        <Icon className="h-4 w-4 text-[#FB7185]" />
                        <p className="text-xs font-semibold text-[#F3F0EF]">{mode.title}</p>
                      </div>
                      <p className="mt-1.5 text-[11px] leading-5 text-[#A3A0A2]">{mode.detail}</p>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {activeTab === "platforms" && (
            <div className="space-y-3">
              <div>
                <p className="text-[11px] uppercase tracking-[0.2em] text-[#777478]">
                  Anywhere You Study
                </p>
                <p className="mt-0.5 text-sm font-semibold text-[#F3F0EF]">
                  One account across desktop and mobile
                </p>
              </div>

              <div className="space-y-2.5">
                <div className="flex items-start gap-3 rounded-xl border border-white/[0.08] bg-[#141419]/90 p-3.5">
                  <Globe className="mt-0.5 h-4 w-4 shrink-0 text-[#FB7185]" />
                  <div className="min-w-0 flex-1">
                    <p className="text-xs font-semibold text-[#F3F0EF]">Web Workspace</p>
                    <p className="mt-0.5 text-[11px] leading-5 text-[#A3A0A2]">
                      Full study roadmap, coding editor, timed assessments, and resume feedback.
                    </p>
                  </div>
                </div>

                <a
                  href="#android-app"
                  onClick={(e) => {
                    e.preventDefault();
                    document.getElementById("android-app")?.scrollIntoView({ behavior: "smooth" });
                  }}
                  className="flex items-start justify-between gap-3 rounded-xl border border-white/[0.08] bg-[#141419]/90 p-3.5 transition-colors hover:border-[#F43F5E]/40"
                >
                  <div className="flex items-start gap-3">
                    <Smartphone className="mt-0.5 h-4 w-4 shrink-0 text-[#FB7185]" />
                    <div>
                      <p className="text-xs font-semibold text-[#F3F0EF]">Android App</p>
                      <p className="mt-0.5 text-[11px] leading-5 text-[#A3A0A2]">
                        Keep your daily tasks, reminders, and mentor guidance in your pocket.
                      </p>
                    </div>
                  </div>
                  <ArrowUpRight className="mt-0.5 h-4 w-4 shrink-0 text-[#FB7185]" />
                </a>

                <div className="flex items-start gap-3 rounded-xl border border-white/[0.08] bg-[#141419]/90 p-3.5">
                  <MessageSquareText className="mt-0.5 h-4 w-4 shrink-0 text-[#FB7185]" />
                  <div className="min-w-0 flex-1">
                    <p className="text-xs font-semibold text-[#F3F0EF]">
                      External Assistant Support
                    </p>
                    <p className="mt-0.5 text-[11px] leading-5 text-[#A3A0A2]">
                      Optionally connect compatible assistants like Claude or Cursor to check your tasks and plan.
                    </p>
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
