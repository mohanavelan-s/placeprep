import { useState } from "react";
import { motion, useReducedMotion } from "framer-motion";
import {
  BrainCircuit,
  ClipboardCheck,
  Code2,
  Flame,
  Layers,
  MessageSquareText,
  TimerReset,
} from "lucide-react";

import CrimsonHorizonGlow from "@/components/CrimsonHorizonGlow";

const coreCapabilities = [
  {
    icon: Layers,
    name: "Prep Architect",
    description:
      "A structured weekly roadmap built around your target role and weak spots.",
  },
  {
    icon: MessageSquareText,
    name: "Nocturne Mentor",
    description:
      "Clear hints and direct explanations whenever a problem or topic stalls you.",
  },
  {
    icon: TimerReset,
    name: "Power Pocket",
    description:
      "Turn unexpected spare minutes between classes into steady daily progress.",
  },
  {
    icon: Flame,
    name: "Progress Tracking",
    description:
      "Measure streaks, consistency, and readiness so you always know where you stand.",
  },
];

type WalkthroughStepKey = "planning" | "practice" | "mentorship" | "progress";

interface WalkthroughStep {
  key: WalkthroughStepKey;
  label: string;
  eyebrow: string;
  title: string;
  summary: string;
  highlights: string[];
}

const walkthroughSteps: WalkthroughStep[] = [
  {
    key: "planning",
    label: "1. Plan",
    eyebrow: "Prep Architect",
    title: "Turn broad goals into a clear weekly route.",
    summary:
      "Choose your target company track, daily study budget, and timeline. PlacePrep builds a week-by-week plan grounded in real interview expectations and adapts it after a quick baseline check.",
    highlights: [
      "Role-focused roadmaps tailored to your target companies and deadline",
      "Short diagnostic check prioritizes weak topics early",
      "Save, rename, and switch between multiple study plans anytime",
    ],
  },
  {
    key: "practice",
    label: "2. Practice",
    eyebrow: "Coding Lab & Assessments",
    title: "Drill DSA problems, SQL queries, and timed tests.",
    summary:
      "Look up LeetCode problems by number, name, or link, write solutions in Python, Java, C++, or SQL, and test yourself under real timed conditions.",
    highlights: [
      "Run and verify solutions across major coding languages",
      "Focused MySQL and PostgreSQL practice for database rounds",
      "Timed topic quizzes with clear weak-area review afterward",
    ],
  },
  {
    key: "mentorship",
    label: "3. Unblock",
    eyebrow: "Nocturne Mentor",
    title: "Get direct guidance tied to what you are studying.",
    summary:
      "Nocturne Mentor already knows your active plan, today's tasks, and recent assessment scores—so you get specific hints instead of generic advice.",
    highlights: [
      "Step-by-step hints that help you solve problems yourself",
      "Turn mentor suggestions directly into scheduled daily tasks",
      "Optional integration for connecting tools like Claude or Cursor",
    ],
  },
  {
    key: "progress",
    label: "4. Measure",
    eyebrow: "Power Pocket & Readiness",
    title: "Track consistency that actually prepares you for interviews.",
    summary:
      "Log short Power Pocket study sprints, check your resume against target roles, and follow steady readiness and streak metrics built from completed work.",
    highlights: [
      "Readiness score reflects completed tasks, consistency, and study hours",
      "Resume analysis highlights keyword gaps before applications open",
      "Optional reminders across browser and Android keep your streak alive",
    ],
  },
];

export default function ProductShowcase() {
  const [activeStep, setActiveStep] = useState<WalkthroughStepKey>("planning");
  const shouldReduceMotion = useReducedMotion();

  const currentStep =
    walkthroughSteps.find((step) => step.key === activeStep) ?? walkthroughSteps[0];

  return (
    <>
      {/* 4-column editorial capability strip matching reference layout */}
      <section
        id="capabilities"
        className="relative z-10 border-t border-white/[0.08] bg-[#080809]/95 py-10 lg:py-12"
      >
        <div className="mx-auto w-full max-w-7xl px-5 sm:px-6 lg:px-10">
          <div className="mx-auto max-w-2xl text-center">
            <p className="text-[11px] font-medium uppercase tracking-[0.28em] text-[#A3A0A2]">
              Built for placements
            </p>
            <h2 className="mt-2 font-body text-2xl font-semibold tracking-[-0.025em] text-[#F3F0EF] sm:text-3xl">
              Everything you need, in{" "}
              <span className="text-[#FB7185]">one product.</span>
            </h2>
          </div>

          <div className="mt-8 grid gap-7 border-t border-white/[0.08] pt-7 sm:grid-cols-2 lg:grid-cols-4 lg:gap-0 lg:divide-x lg:divide-white/[0.08]">
            {coreCapabilities.map((item, idx) => {
              const Icon = item.icon;
              return (
                <motion.div
                  key={item.name}
                  initial={shouldReduceMotion ? false : { opacity: 0, y: 10 }}
                  whileInView={{ opacity: 1, y: 0 }}
                  viewport={{ once: true, amount: 0.2 }}
                  transition={{ duration: 0.45, delay: shouldReduceMotion ? 0 : idx * 0.05 }}
                  className="lg:px-7 first:lg:pl-0 last:lg:pr-0"
                >
                  <Icon className="h-5 w-5 text-[#FB7185]" strokeWidth={1.75} />
                  <h3 className="mt-3.5 font-body text-sm font-semibold text-[#F3F0EF]">
                    {item.name}
                  </h3>
                  <p className="mt-1.5 text-xs leading-5 text-[#A3A0A2]">
                    {item.description}
                  </p>
                </motion.div>
              );
            })}
          </div>
        </div>
      </section>

      {/* Dedicated interactive workflow walkthrough with cohesive horizon glow */}
      <section
        id="product-showcase"
        className="relative overflow-hidden border-t border-white/[0.08] bg-[#0B0B0E] py-20 lg:py-24"
      >
        <CrimsonHorizonGlow variant="section" />

        <div className="relative z-10 mx-auto w-full max-w-7xl px-5 sm:px-6 lg:px-10">
          <div className="flex flex-col gap-6 lg:flex-row lg:items-end lg:justify-between">
            <div className="max-w-2xl">
              <p className="text-[11px] font-medium uppercase tracking-[0.28em] text-[#A3A0A2]">
                How it works together
              </p>
              <h2 className="mt-3 font-body text-3xl font-semibold leading-tight tracking-[-0.025em] text-[#F3F0EF] sm:text-4xl">
                Plan, practice, unblock, and track in one place.
              </h2>
            </div>

            <div
              role="tablist"
              aria-label="PlacePrep workflow stages"
              className="inline-flex w-full flex-wrap gap-1.5 rounded-xl border border-white/[0.09] bg-[#101014] p-1.5 lg:w-auto"
            >
              {walkthroughSteps.map((step) => {
                const selected = step.key === activeStep;
                return (
                  <button
                    key={step.key}
                    id={`walkthrough-tab-${step.key}`}
                    type="button"
                    role="tab"
                    aria-selected={selected}
                    aria-controls="walkthrough-tabpanel"
                    onClick={() => setActiveStep(step.key)}
                    className={`min-h-[38px] rounded-lg px-3.5 py-2 text-xs font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
                      selected
                        ? "bg-primary text-[#F3F0EF] shadow-[0_4px_16px_rgba(244,63,94,0.28)]"
                        : "text-[#A3A0A2] hover:bg-[#151519] hover:text-[#F3F0EF]"
                    }`}
                  >
                    {step.label}
                  </button>
                );
              })}
            </div>
          </div>

          <div
            id="walkthrough-tabpanel"
            role="tabpanel"
            aria-labelledby={`walkthrough-tab-${activeStep}`}
            className="mt-10 grid items-stretch gap-8 lg:grid-cols-[0.95fr_1.05fr]"
          >
            <div className="min-w-0 flex flex-col justify-between rounded-2xl border border-white/[0.09] bg-[#101014]/95 p-6 sm:p-8">
              <div>
                <p className="text-[11px] font-medium uppercase tracking-[0.26em] text-[#FB7185]">
                  {currentStep.eyebrow}
                </p>
                <h3 className="mt-3 font-body text-2xl font-semibold leading-snug tracking-[-0.02em] text-[#F3F0EF] sm:text-3xl">
                  {currentStep.title}
                </h3>
                <p className="mt-4 text-sm leading-7 text-[#A3A0A2] sm:text-base">
                  {currentStep.summary}
                </p>
              </div>

              <ul className="mt-8 space-y-3 border-t border-white/[0.08] pt-6">
                {currentStep.highlights.map((bullet) => (
                  <li key={bullet} className="flex items-start gap-3 text-sm leading-6 text-[#F3F0EF]/90">
                    <span className="mt-2.5 h-1.5 w-1.5 shrink-0 rounded-full bg-[#FB7185]" />
                    <span>{bullet}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="min-w-0 rounded-2xl border border-white/[0.09] bg-[#101014]/95 p-6 sm:p-8">
              {activeStep === "planning" && (
                <div className="space-y-5">
                  <div className="flex items-center justify-between border-b border-white/[0.08] pb-4">
                    <div className="flex items-center gap-2.5">
                      <BrainCircuit className="h-4 w-4 text-[#FB7185]" />
                      <span className="text-sm font-semibold text-[#F3F0EF]">
                        Prep Architect · Study Setup
                      </span>
                    </div>
                  </div>

                  <div className="grid gap-3 sm:grid-cols-3">
                    <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-3">
                      <p className="text-[10px] uppercase tracking-wider text-[#777478]">Target Role</p>
                      <p className="mt-1 text-sm font-medium text-[#F3F0EF]">Software Engineer</p>
                    </div>
                    <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-3">
                      <p className="text-[10px] uppercase tracking-wider text-[#777478]">Company Track</p>
                      <p className="mt-1 text-sm font-medium text-[#F3F0EF]">Microsoft / Product</p>
                    </div>
                    <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-3">
                      <p className="text-[10px] uppercase tracking-wider text-[#777478]">Daily Study Time</p>
                      <p className="mt-1 text-sm font-medium text-[#F3F0EF]">2 hours / day</p>
                    </div>
                  </div>

                  <div className="rounded-xl border border-[#F43F5E]/30 bg-primary/[0.09] p-4">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-medium text-[#F3F0EF]">Quick Baseline Diagnostic</span>
                      <span className="text-[#FB7185]">20 min check</span>
                    </div>
                    <p className="mt-1.5 text-xs leading-5 text-[#A3A0A2]">
                      Finds your strongest and weakest topics upfront so early weeks focus where you need the most help.
                    </p>
                  </div>
                </div>
              )}

              {activeStep === "practice" && (
                <div className="space-y-5">
                  <div className="flex items-center justify-between border-b border-white/[0.08] pb-4">
                    <div className="flex items-center gap-2.5">
                      <Code2 className="h-4 w-4 text-[#FB7185]" />
                      <span className="text-sm font-semibold text-[#F3F0EF]">
                        Coding Lab &amp; Practice Tests
                      </span>
                    </div>
                  </div>

                  <div className="flex flex-wrap gap-2">
                    {["Python", "Java", "C++", "TypeScript", "Go", "MySQL", "PostgreSQL"].map((lang, i) => (
                      <span
                        key={lang}
                        className={`rounded-full border px-3 py-1 text-xs ${
                          i === 1
                            ? "border-[#FB7185]/45 bg-primary/20 text-[#F3F0EF]"
                            : "border-white/[0.08] bg-[#151519] text-[#A3A0A2]"
                        }`}
                      >
                        {lang}
                      </span>
                    ))}
                  </div>

                  <div className="grid gap-3 sm:grid-cols-2">
                    <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-4">
                      <p className="text-xs font-semibold text-[#F3F0EF]">Problem Lookup &amp; Run</p>
                      <p className="mt-1.5 text-xs leading-5 text-[#A3A0A2]">
                        Search LeetCode problems by number or name, write code or SQL queries, and test sample cases directly.
                      </p>
                    </div>
                    <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-4">
                      <div className="flex items-center gap-1.5 text-xs font-semibold text-[#F3F0EF]">
                        <ClipboardCheck className="h-3.5 w-3.5 text-[#FB7185]" />
                        <span>Timed Assessments</span>
                      </div>
                      <p className="mt-1.5 text-xs leading-5 text-[#A3A0A2]">
                        Practice under realistic countdown limits and review topic-level weak areas right after submitting.
                      </p>
                    </div>
                  </div>
                </div>
              )}

              {activeStep === "mentorship" && (
                <div className="space-y-4">
                  <div className="flex items-center justify-between border-b border-white/[0.08] pb-4">
                    <div className="flex items-center gap-2.5">
                      <MessageSquareText className="h-4 w-4 text-[#FB7185]" />
                      <span className="text-sm font-semibold text-[#F3F0EF]">
                        Nocturne Mentor
                      </span>
                    </div>
                  </div>

                  <div className="space-y-2.5">
                    <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-3.5">
                      <p className="text-[10px] uppercase tracking-wider text-[#777478]">
                        Context-Aware Hints
                      </p>
                      <p className="mt-1 text-xs leading-5 text-[#A3A0A2]">
                        Knows your current study plan, pending tasks, and recent assessment gaps before answering your questions.
                      </p>
                    </div>
                    <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-3.5">
                      <p className="text-[10px] uppercase tracking-wider text-[#FB7185]">
                        Actionable Study Moves
                      </p>
                      <p className="mt-1 text-xs leading-5 text-[#A3A0A2]">
                        Turn mentor recommendations into scheduled tasks with a single approval click, or connect external study assistants.
                      </p>
                    </div>
                  </div>
                </div>
              )}

              {activeStep === "progress" && (
                <div className="space-y-4">
                  <div className="flex items-center justify-between border-b border-white/[0.08] pb-4">
                    <div className="flex items-center gap-2.5">
                      <Flame className="h-4 w-4 text-[#FB7185]" />
                      <span className="text-sm font-semibold text-[#F3F0EF]">
                        Readiness &amp; Resume Check
                      </span>
                    </div>
                  </div>

                  <div className="space-y-2.5">
                    {[
                      { label: "Daily Task Completion", desc: "Tracks finished work against your planned schedule" },
                      { label: "Study Streaks", desc: "Rewards showing up consistently across the week" },
                      { label: "Power Pocket Sprints", desc: "Logs focused 30-minute sessions whenever you have free time" },
                      { label: "Resume ATS Review", desc: "Scores resumes against target job descriptions and skills" },
                    ].map((metric) => (
                      <div
                        key={metric.label}
                        className="rounded-xl border border-white/[0.08] bg-[#151519] px-3.5 py-2.5"
                      >
                        <p className="text-xs font-medium text-[#F3F0EF]">{metric.label}</p>
                        <p className="text-[11px] text-[#777478]">{metric.desc}</p>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
