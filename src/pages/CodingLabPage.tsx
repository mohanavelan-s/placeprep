import { useEffect, useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  ArrowUpRight,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Code2,
  Database,
  History,
  Loader2,
  Play,
  RefreshCcw,
  Send,
  TerminalSquare,
  Trash2,
} from "lucide-react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import { toast } from "sonner";

import PageStatusPanel from "@/components/PageStatusPanel";
import {
  FormattedTestCaseData,
  ProblemContentRenderer,
  sanitizeProblemText,
} from "@/components/ProblemContentRenderer";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { useQueryErrorLogger } from "@/hooks/use-query-error-logger";
import {
  clearCodingSubmissions,
  deleteCodingSubmission,
  fetchCodingLanguages,
  fetchCodingSubmissions,
  fetchCodingTask,
  resolveCodingProblem,
  runCodingCode,
  submitCodingCode,
  type CodingLanguage,
  type CodingProblem,
  type CodingSubmission,
  type CodingTestCase,
} from "@/lib/api";

const FALLBACK_STARTER_CODE: Record<string, string> = {
  python: "class Solution:\n    def solve(self, *args):\n        pass\n",
  c: "#include <stdio.h>\n\nint main(void) {\n  return 0;\n}\n",
  cpp: "#include <bits/stdc++.h>\nusing namespace std;\n\nint main() {\n  return 0;\n}\n",
  java: "class Main {\n  public static void main(String[] args) {\n  }\n}\n",
  javascript: "function solve() {\n  // Write your solution here\n}\n\nsolve();\n",
  typescript: "function solve(): void {\n  // Write your solution here\n}\n\nsolve();\n",
  go: "package main\n\nimport \"fmt\"\n\nfunc main() {\n  fmt.Println(\"Hello, PlacePrep\")\n}\n",
  rust: "fn main() {\n    println!(\"Hello, PlacePrep\");\n}\n",
  csharp: "using System;\n\nclass Program {\n  static void Main() {\n  }\n}\n",
  mysql: "-- Write your MySQL query here\n",
  postgresql: "-- Write your PostgreSQL query here\n",
};

const SQL_LANGUAGE_KEYS = new Set(["mysql", "postgresql"]);

function isSqlLanguage(language: string) {
  return SQL_LANGUAGE_KEYS.has(language);
}

function statusLabel(status?: string | null) {
  return String(status || "not_run").replace(/_/g, " ");
}

function statusTone(status?: string | null) {
  if (status === "accepted") {
    return "border-emerald-400/25 bg-emerald-500/10 text-emerald-200";
  }
  if (status === "analysis_only") {
    return "border-primary/30 bg-primary/10 text-rose-200";
  }
  if (["wrong_answer", "compile_error", "runtime_error", "timeout", "failed"].includes(String(status))) {
    return "border-rose-400/25 bg-rose-500/10 text-rose-200";
  }
  return "border-white/10 bg-white/[0.03] text-zinc-400";
}

function difficultyTone(difficulty?: string | null) {
  const norm = String(difficulty || "").toLowerCase();
  if (norm === "easy") return "border-emerald-500/30 bg-emerald-500/10 text-emerald-300";
  if (norm === "medium") return "border-amber-500/30 bg-amber-500/10 text-amber-300";
  if (norm === "hard") return "border-primary/40 bg-primary/15 text-rose-200";
  return "border-white/10 bg-white/[0.04] text-zinc-300";
}

function compactProblemSource(problem?: CodingProblem | null) {
  if (!problem) {
    return "Manual problem";
  }
  const parts = [problem.platform, problem.difficulty].filter(Boolean);
  return parts.length ? parts.join(" / ") : "Practice problem";
}

function stringList(value: unknown) {
  return Array.isArray(value)
    ? value.map((entry) => sanitizeProblemText(String(entry || ""))).filter(Boolean)
    : [];
}

function inferStarterLanguageKey(language: string, languageInfo?: CodingLanguage | null) {
  const hint = [language, languageInfo?.label, languageInfo?.providerName].join(" ").toLowerCase();
  if (hint.includes("python")) return "python";
  if (hint.includes("javascript") || hint.includes("node.js") || hint.includes("nodejs")) return "javascript";
  if (hint.includes("typescript")) return "typescript";
  if (hint.includes("golang") || /\bgo\b/.test(hint)) return "go";
  if (hint.includes("rust")) return "rust";
  if (hint.includes("c#") || hint.includes("csharp")) return "csharp";
  if (hint.includes("c++") || hint.includes("g++") || hint.includes("cpp")) return "cpp";
  if (/\bc\b/.test(hint) || hint.includes("gcc")) return "c";
  if (hint.includes("java")) return "java";
  if (hint.includes("mysql")) return "mysql";
  if (hint.includes("postgres")) return "postgresql";
  return FALLBACK_STARTER_CODE[language] ? language : "python";
}

function buildFunctionName(value: string, fallback = "solve") {
  const words = String(value || "")
    .replace(/([a-z0-9])([A-Z])/g, "$1 $2")
    .toLowerCase()
    .match(/[a-z0-9]+/g) || [];
  if (!words.length) return fallback;
  const name = words
    .map((word, index) => (index === 0 ? word : `${word.charAt(0).toUpperCase()}${word.slice(1)}`))
    .join("");
  return /^\d/.test(name) ? `${fallback}${name.charAt(0).toUpperCase()}${name.slice(1)}` : name;
}

function buildFallbackStarterCode(problem: CodingProblem | null, starterKey: string) {
  const functionName = buildFunctionName(problem?.slug || problem?.title || "solve");
  switch (starterKey) {
    case "python":
      return `class Solution:\n    def ${functionName}(self, *args):\n        pass\n`;
    case "cpp":
      return `#include <bits/stdc++.h>\nusing namespace std;\n\nclass Solution {\npublic:\n  auto ${functionName}() {\n  }\n};\n`;
    case "java":
      return `class Solution {\n  public Object ${functionName}(Object... args) {\n    return null;\n  }\n}\n`;
    case "javascript":
      return `class Solution {\n  ${functionName}(...args) {\n    return null;\n  }\n}\n`;
    case "typescript":
      return `class Solution {\n  ${functionName}(...args: unknown[]): unknown {\n    return null;\n  }\n}\n`;
    case "go":
      return `package main\n\nfunc ${functionName}() {\n}\n`;
    case "rust":
      return `struct Solution;\n\nimpl Solution {\n    pub fn ${functionName}() {\n    }\n}\n`;
    case "csharp":
      return `public class Solution {\n  public object ${functionName}(params object[] args) {\n    return null;\n  }\n}\n`;
    default:
      return FALLBACK_STARTER_CODE[starterKey] || FALLBACK_STARTER_CODE.python;
  }
}

function getStarterCodeForLanguage(problem: CodingProblem | null, language: string, languageInfo?: CodingLanguage | null) {
  const starterKey = inferStarterLanguageKey(language, languageInfo);
  const starter = problem?.starterCode?.[language] || problem?.starterCode?.[starterKey];
  return starter || buildFallbackStarterCode(problem, starterKey);
}

function looksLikeLeetCodeNumber(value: string) {
  return /^\s*(?:leetcode|lc)?\s*#?\s*\d{1,5}\s*(?:$|[.)\]:-]\s*.+|\s+[a-z].*)/i.test(value);
}

function looksLikeUrl(value: string) {
  return /^https?:\/\//i.test(value.trim());
}

function looksLikeLeetCodeSlug(value: string) {
  return /^[a-z0-9]+(?:-[a-z0-9]+)+$/i.test(value.trim());
}

function extractLeetCodeSlug(value: string) {
  const text = value.trim();
  const urlMatch = text.match(/leetcode\.com\/problems\/([^/?#]+)/i);
  if (urlMatch?.[1]) return urlMatch[1].toLowerCase();
  return looksLikeLeetCodeSlug(text) ? text.toLowerCase() : "";
}

function extractLeetCodeNumber(value: string) {
  const text = value.trim();
  return (
    text.match(/\b(?:leetcode|lc)\s*#?\s*(\d{1,5})\b/i)?.[1] ||
    text.match(/^#?(\d{1,5})(?=\s*(?:[.)\]:-]|\b))/)?.[1] ||
    ""
  );
}

function getLeetCodeLookupKey(value: string) {
  return extractLeetCodeNumber(value) || extractLeetCodeSlug(value);
}

function isGeneratedLeetCodeUrl(url: string, problem?: CodingProblem | null) {
  const normalizedUrl = url.trim().replace(/\/+$/, "").toLowerCase();
  const normalizedProblemUrl = (problem?.url || "").trim().replace(/\/+$/, "").toLowerCase();
  return (
    /leetcode\.com\/problems\//i.test(normalizedUrl) &&
    (!normalizedProblemUrl || normalizedUrl === normalizedProblemUrl)
  );
}

function getProblemIdentity(problem?: CodingProblem | null) {
  if (!problem) return "";
  return [problem.platform || "custom", problem.number || problem.slug || problem.title]
    .filter(Boolean)
    .join(":")
    .toLowerCase();
}

function isSqlProblem(problem?: CodingProblem | null) {
  if (!problem) return false;
  const tags = stringList(problem.constraints).join(" ").toLowerCase();
  const description = String(problem.description || "").toLowerCase();
  const starterKeys = Object.keys(problem.starterCode || {});
  return (
    problem.platform === "sql" ||
    /\b(database|sql)\b/i.test(tags) ||
    /\btable:\b|column name\s*\|\s*type|write\s+(?:an?\s+)?sql|query\s+to/i.test(description) ||
    (starterKeys.some((key) => SQL_LANGUAGE_KEYS.has(key)) &&
      !starterKeys.some((key) => !SQL_LANGUAGE_KEYS.has(key)))
  );
}

function filterLanguagesForProblem(languages: CodingLanguage[], problem?: CodingProblem | null) {
  if (!problem) return languages;
  const wantsSql = isSqlProblem(problem);
  const filtered = languages.filter((language) =>
    wantsSql ? isSqlLanguage(language.key) : !isSqlLanguage(language.key)
  );
  return filtered.length ? filtered : languages;
}

function formatDuration(seconds: number) {
  const safeSeconds = Math.max(0, Math.floor(seconds));
  const minutes = Math.floor(safeSeconds / 60);
  const remainder = safeSeconds % 60;
  return `${minutes}:${String(remainder).padStart(2, "0")}`;
}

function buildProblemPayloadFromSearch(searchParams: URLSearchParams) {
  const title = searchParams.get("title") || searchParams.get("referenceLabel") || "";
  const url = searchParams.get("url") || "";
  const problemNumber = searchParams.get("problemNumber") || extractLeetCodeNumber(title);
  const description = searchParams.get("description") || "";
  return {
    platform: problemNumber || /leetcode\.com/i.test(url) ? "leetcode" : undefined,
    title: problemNumber ? undefined : title,
    problemTitle: problemNumber ? undefined : title,
    problemNumber: problemNumber || undefined,
    url: url || undefined,
    description,
  };
}

function buildManualProblemPayload({
  title,
  url,
  description,
}: {
  title: string;
  url: string;
  description: string;
}) {
  const lookup = title.trim();
  const sourceUrl = url.trim() || (looksLikeUrl(lookup) ? lookup : "");
  const number = looksLikeLeetCodeNumber(lookup) ? extractLeetCodeNumber(lookup) : "";
  const slug = !sourceUrl && looksLikeLeetCodeSlug(lookup) ? lookup.toLowerCase() : "";
  const shouldTreatAsLeetCode = Boolean(number || slug || /leetcode\.com/i.test(sourceUrl));
  return {
    platform: shouldTreatAsLeetCode ? "leetcode" : undefined,
    title: lookup || undefined,
    problemTitle: lookup || undefined,
    problemNumber: number || undefined,
    slug: slug || undefined,
    url: sourceUrl || undefined,
    description,
  };
}

function formatProblemDescription(value: string) {
  return sanitizeProblemText(value)
    .replace(/\s+(Example\s+\d+:)/gi, "\n\n$1\n")
    .replace(/\s+(Input:|Output:|Explanation:|Constraints:)/gi, "\n$1")
    .replace(/\s+(Table:\s*)/gi, "\n\n$1")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

function parseStructuredProblem(problem: CodingProblem | null) {
  if (!problem) return { statement: "", examples: [], constraints: [] };
  const rawDesc = sanitizeProblemText(String(problem.description || ""));

  let statement = rawDesc;
  let constraints = stringList(problem.constraints);

  // Separate constraints if embedded in statement
  const constrIdx = statement.search(/\bconstraints\s*:/i);
  if (constrIdx !== -1) {
    const constrPart = statement.slice(constrIdx).replace(/^constraints\s*:\s*/i, "");
    statement = statement.slice(0, constrIdx);
    const parsedConstr = constrPart
      .split("\n")
      .map((s) => s.replace(/^[-*•\s]+/, "").trim())
      .filter((s) => s.length > 0 && !/^example\s*\d*/i.test(s) && !/^follow-up/i.test(s));
    if (parsedConstr.length > 0 && constraints.length === 0) {
      constraints = parsedConstr;
    }
  }

  // Separate Example 1..N blocks cleanly
  const parsedExamples: string[] = [];
  const exMatch = statement.search(/\bexample\s*1\s*:/i);
  if (exMatch !== -1) {
    const examplesPart = statement.slice(exMatch);
    statement = statement.slice(0, exMatch);
    const chunks = examplesPart
      .split(/(?=\bexample\s*\d+\s*:)/i)
      .map((chunk) => chunk.replace(/^example\s*\d+\s*:\s*/i, "").trim())
      .filter(Boolean);
    parsedExamples.push(...chunks);
  }

  const combinedExamples = parsedExamples.length > 0 ? parsedExamples : stringList(problem.examples);
  const filteredConstraints = constraints.filter((c) => !/time limit|memory limit/i.test(c));

  return {
    statement: formatProblemDescription(statement.trim()),
    examples: combinedExamples,
    constraints: filteredConstraints.length > 0 ? filteredConstraints : constraints,
  };
}

function ResultContent({ result }: { result: CodingSubmission | null }) {
  if (!result) {
    return (
      <div className="flex flex-col items-start justify-center gap-2 py-6 px-2 text-zinc-400">
        <div className="flex items-center gap-2 text-[#F3EBDD]">
          <TerminalSquare className="h-4 w-4 text-primary" />
          <p className="text-sm font-medium">No execution result yet</p>
        </div>
        <p className="text-xs leading-5 text-zinc-500">
          Run or submit your code to view test-case verdicts, stdout, compiler diagnostics, and review notes.
        </p>
      </div>
    );
  }

  const recommendations = stringList(result.rubric?.recommendations);
  const summary =
    typeof result.analysis?.summary === "string"
      ? sanitizeProblemText(result.analysis.summary)
      : "Review the run output and tighten edge cases or complexity.";
  const detectedTime = String(result.rubric?.detectedTimeComplexity || result.rubric?.detectedComplexity || "not stated");
  const detectedSpace = String(result.rubric?.detectedSpaceComplexity || "not stated");

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-white/[0.07] pb-3">
        <div>
          <div className="flex items-center gap-2.5">
            <span className="font-heading text-2xl text-[#F3EBDD]">{Math.round(result.score)}%</span>
            <span className={`rounded-full border px-2.5 py-0.5 text-[11px] font-mono uppercase tracking-wider ${statusTone(result.status)}`}>
              {statusLabel(result.status)}
            </span>
          </div>
          <p className="mt-1 text-xs leading-5 text-zinc-400">{summary}</p>
        </div>
        <div className="flex items-center gap-3 font-mono text-[11px] text-zinc-400">
          <span>{result.time ? `${result.time}s` : "—"}</span>
          <span>{result.memory ? `${result.memory} KB` : "—"}</span>
          <span className="hidden sm:inline">{detectedTime} / {detectedSpace}</span>
        </div>
      </div>

      {result.status === "accepted" && result.analysis?.finalized === true && (
        <div className="flex items-center gap-2 rounded-lg border border-emerald-500/25 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-200">
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          <span>Accepted submission counted toward your task progress.</span>
        </div>
      )}

      {!!result.testResults?.length && (
        <div className="space-y-2.5">
          {result.testResults.map((tc, idx) => (
            <div key={idx} className="rounded-lg border border-white/[0.07] bg-[#121215] p-3">
              <div className="flex items-center justify-between gap-2 mb-2">
                <span className="text-xs font-semibold font-mono text-[#F3EBDD]">
                  {String(tc.name || `Case ${idx + 1}`)}
                </span>
                <span
                  className={`rounded px-2 py-0.5 text-[10px] font-mono uppercase border ${
                    tc.passed !== false
                      ? "bg-emerald-500/15 text-emerald-300 border-emerald-500/30"
                      : "bg-rose-500/15 text-rose-300 border-rose-500/30"
                  }`}
                >
                  {tc.passed !== false ? "Passed" : "Wrong Answer"}
                </span>
              </div>
              <div className="grid gap-2 md:grid-cols-3 text-xs">
                <div className="rounded border border-white/[0.06] bg-[#09090B]/70 p-2 overflow-x-auto">
                  <span className="text-[10px] uppercase font-mono text-zinc-500 block mb-1">Input</span>
                  <FormattedTestCaseData value={String(tc.input || "")} fallback="Empty" />
                </div>
                <div className="rounded border border-white/[0.06] bg-[#09090B]/70 p-2 overflow-x-auto">
                  <span className="text-[10px] uppercase font-mono text-zinc-500 block mb-1">Expected</span>
                  <FormattedTestCaseData value={String(tc.expectedOutput || "")} fallback="Empty" />
                </div>
                <div className="rounded border border-white/[0.06] bg-[#09090B]/70 p-2 overflow-x-auto">
                  <span className="text-[10px] uppercase font-mono text-zinc-500 block mb-1">Actual</span>
                  <FormattedTestCaseData value={String(tc.actualOutput || "")} fallback="No output" />
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {result.stdout && (
        <div>
          <p className="text-[10px] uppercase font-mono tracking-wider text-zinc-500 mb-1">Stdout</p>
          <pre className="max-h-36 overflow-auto rounded-lg border border-white/[0.07] bg-[#09090B] p-3 text-xs leading-5 text-zinc-200 font-mono">
            {result.stdout}
          </pre>
        </div>
      )}

      {(result.stderr || result.compileOutput) && (
        <div>
          <p className="text-[10px] uppercase font-mono tracking-wider text-rose-300 mb-1">Diagnostics</p>
          <pre className="max-h-36 overflow-auto rounded-lg border border-rose-500/25 bg-rose-500/10 p-3 text-xs leading-5 text-rose-100 font-mono">
            {[result.compileOutput, result.stderr].filter(Boolean).join("\n")}
          </pre>
        </div>
      )}

      {!!recommendations.length && (
        <div className="rounded-lg border border-white/[0.07] bg-[#121215] p-3">
          <p className="text-[10px] uppercase font-mono tracking-wider text-zinc-500 mb-2">Review notes</p>
          <ul className="space-y-1">
            {recommendations.map((item) => (
              <li key={item} className="text-xs leading-5 text-zinc-300 pl-3 relative before:content-['•'] before:absolute before:left-0 before:text-primary">
                {item}
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}

export default function CodingLabPage() {
  const { taskId } = useParams();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const queryClient = useQueryClient();

  const [selectedLanguage, setSelectedLanguage] = useState("python");
  const [sourceCode, setSourceCode] = useState("");
  const [stdin, setStdin] = useState("");
  const [expectedOutput, setExpectedOutput] = useState("");
  const [manualTitle, setManualTitle] = useState("");
  const [manualUrl, setManualUrl] = useState("");
  const [manualDescription, setManualDescription] = useState("");
  const [showExtraLookup, setShowExtraLookup] = useState(false);
  const [resolvedProblem, setResolvedProblem] = useState<CodingProblem | null>(null);
  const [lastResult, setLastResult] = useState<CodingSubmission | null>(null);
  const [sourceTouched, setSourceTouched] = useState(false);
  const [queryBootstrapped, setQueryBootstrapped] = useState(false);
  const [leftTab, setLeftTab] = useState<"description" | "testcases">("description");
  const [bottomTab, setBottomTab] = useState<"testcase" | "result" | "history">("testcase");
  const [workspaceStartedAt] = useState(() => Date.now());
  const [now, setNow] = useState(() => Date.now());

  const assessmentContext = useMemo(() => {
    const assessmentId = searchParams.get("assessmentId") || "";
    const assessmentQuestionId = searchParams.get("assessmentQuestionId") || "";
    const timeLimitMinutes = Number(searchParams.get("timeLimitMinutes") || 0);
    return {
      assessmentId,
      assessmentQuestionId,
      returnTo: searchParams.get("returnTo") || "",
      timeLimitSeconds: timeLimitMinutes > 0 ? Math.round(timeLimitMinutes * 60) : 0,
    };
  }, [searchParams]);

  const languagesQuery = useQuery({
    queryKey: ["coding", "languages"],
    queryFn: fetchCodingLanguages,
  });
  const taskQuery = useQuery({
    queryKey: ["coding", "task", taskId],
    queryFn: () => fetchCodingTask(taskId as string),
    enabled: Boolean(taskId),
  });
  const submissionsQuery = useQuery({
    queryKey: ["coding", "submissions", { limit: 10 }],
    queryFn: () => fetchCodingSubmissions({ limit: 10 }),
    enabled: !taskId,
  });

  useQueryErrorLogger("CodingLabPage:languages", languagesQuery.error);
  useQueryErrorLogger("CodingLabPage:task", taskQuery.error);
  useQueryErrorLogger("CodingLabPage:submissions", submissionsQuery.error);

  const taskWorkspace = taskQuery.data || null;
  const problem = taskWorkspace?.problem || resolvedProblem;
  const structured = useMemo(() => parseStructuredProblem(problem), [problem]);
  const allLanguages = useMemo(() => {
    const merged = taskWorkspace?.languages?.length ? taskWorkspace.languages : languagesQuery.data || [];
    return merged.length
      ? merged
      : Object.keys(FALLBACK_STARTER_CODE).map((key) => ({
          key,
          label: key === "cpp" ? "C++" : key[0].toUpperCase() + key.slice(1),
          enabled: false,
          unavailableReason: "Language registry is still loading.",
        }));
  }, [languagesQuery.data, taskWorkspace?.languages]);

  const languages = useMemo(() => filterLanguagesForProblem(allLanguages, problem), [allLanguages, problem]);
  const selectedLanguageInfo = languages.find((language) => language.key === selectedLanguage);
  const submissions = taskWorkspace?.submissions || submissionsQuery.data || [];
  const isLoading = (taskId && taskQuery.isPending) || languagesQuery.isPending;

  const elapsedSeconds = Math.max(0, Math.round((now - workspaceStartedAt) / 1000));
  const labTimeLeftSeconds = assessmentContext.timeLimitSeconds
    ? Math.max(0, assessmentContext.timeLimitSeconds - elapsedSeconds)
    : null;
  const labPressurePercent =
    labTimeLeftSeconds === null
      ? 100
      : Math.max(0, Math.min(100, (labTimeLeftSeconds / assessmentContext.timeLimitSeconds) * 100));
  const labPressureTone =
    labPressurePercent <= 20
      ? "bg-primary"
      : labPressurePercent <= 45
        ? "bg-amber-400"
        : "bg-emerald-400";

  useEffect(() => {
    const firstEnabled = languages.find((language) => language.enabled)?.key || languages[0]?.key;
    if (firstEnabled && !languages.some((language) => language.key === selectedLanguage)) {
      setSelectedLanguage(firstEnabled);
    }
  }, [languages, selectedLanguage]);

  useEffect(() => {
    if (!sourceTouched) {
      const nextStarter = getStarterCodeForLanguage(problem, selectedLanguage, selectedLanguageInfo);
      if (sourceCode !== nextStarter) {
        setSourceCode(nextStarter);
      }
    }
  }, [problem, selectedLanguage, selectedLanguageInfo, sourceCode, sourceTouched]);

  useEffect(() => {
    if (!assessmentContext.timeLimitSeconds) return undefined;
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [assessmentContext.timeLimitSeconds]);

  useEffect(() => {
    const firstCase = problem?.testCases?.[0];
    if (firstCase && !stdin.trim() && !expectedOutput.trim()) {
      setStdin(firstCase.input || "");
      setExpectedOutput(firstCase.expectedOutput || "");
    }
  }, [expectedOutput, problem?.number, problem?.slug, problem?.testCases, stdin]);

  useEffect(() => {
    if (taskWorkspace?.submissions?.[0]) {
      setLastResult(taskWorkspace.submissions[0]);
    }
  }, [taskWorkspace?.submissions]);

  const resolveProblemMutation = useMutation({
    mutationFn: (payload?: ReturnType<typeof buildProblemPayloadFromSearch>) =>
      resolveCodingProblem(
        payload ||
          buildManualProblemPayload({
            title: manualTitle,
            url: manualUrl,
            description: manualDescription,
          })
      ),
    onSuccess: (nextProblem) => {
      const problemChanged = getProblemIdentity(problem) !== getProblemIdentity(nextProblem);
      const nextLanguages = filterLanguagesForProblem(allLanguages, nextProblem);
      const nextLanguage = nextLanguages.some((language) => language.key === selectedLanguage)
        ? selectedLanguage
        : nextLanguages.find((language) => language.enabled)?.key || nextLanguages[0]?.key || selectedLanguage;
      const nextLanguageInfo = nextLanguages.find((language) => language.key === nextLanguage);
      const firstCase = nextProblem.testCases?.[0];

      setResolvedProblem(nextProblem);
      setLeftTab("description");
      if (nextLanguage !== selectedLanguage) {
        setSelectedLanguage(nextLanguage);
      }
      if (problemChanged || !sourceTouched) {
        setSourceTouched(false);
        setSourceCode(getStarterCodeForLanguage(nextProblem, nextLanguage, nextLanguageInfo));
      }
      if (firstCase && (problemChanged || (!stdin.trim() && !expectedOutput.trim()))) {
        setStdin(firstCase.input || "");
        setExpectedOutput(firstCase.expectedOutput || "");
      } else if (problemChanged) {
        setStdin("");
        setExpectedOutput("");
      }
      if (problemChanged) {
        setLastResult(null);
        setBottomTab("testcase");
      }
      setManualTitle(nextProblem.number ? `${nextProblem.number}. ${nextProblem.title}` : nextProblem.title);
      setManualUrl(nextProblem.url || "");
      toast.success("Problem loaded into split-pane workspace.");
    },
    onError: (error) => {
      toast.error(error instanceof Error ? error.message : "Unable to resolve this problem.");
    },
  });

  useEffect(() => {
    if (taskId || queryBootstrapped) return;
    const hasQueryProblem = Boolean(
      searchParams.get("problemNumber") ||
        searchParams.get("problem") ||
        searchParams.get("url") ||
        searchParams.get("title") ||
        searchParams.get("description")
    );
    if (!hasQueryProblem) return;

    const title = searchParams.get("title") || searchParams.get("referenceLabel") || searchParams.get("problem") || "";
    const url = searchParams.get("url") || "";
    const description = searchParams.get("description") || "";
    const num = searchParams.get("problemNumber") || extractLeetCodeNumber(searchParams.get("problem") || title);
    setManualTitle(title || num || "Assessment coding problem");
    setManualUrl(url);
    setManualDescription(description);
    setQueryBootstrapped(true);
    resolveProblemMutation.mutate({
      ...buildProblemPayloadFromSearch(searchParams),
      problemNumber: num || undefined,
    });
  }, [queryBootstrapped, resolveProblemMutation, searchParams, taskId]);

  function buildExecutionPayload() {
    return {
      taskId,
      language: selectedLanguage,
      sourceCode,
      stdin,
      expectedOutput,
      durationSeconds: Math.max(0, Math.round((Date.now() - workspaceStartedAt) / 1000)),
      timeLimitSeconds: assessmentContext.timeLimitSeconds || undefined,
      assessmentId: assessmentContext.assessmentId || undefined,
      assessmentQuestionId: assessmentContext.assessmentQuestionId || undefined,
      problem: problem || {
        ...buildManualProblemPayload({
          title: manualTitle || "Manual Coding Lab problem",
          url: manualUrl,
          description: manualDescription,
        }),
        title: manualTitle || "Manual Coding Lab problem",
      },
    };
  }

  function handleManualTitleChange(nextTitle: string) {
    const previousLookup = getLeetCodeLookupKey(manualTitle);
    const nextLookup = getLeetCodeLookupKey(nextTitle);
    setManualTitle(nextTitle);
    if (nextLookup && nextLookup !== previousLookup && isGeneratedLeetCodeUrl(manualUrl, problem)) {
      setManualUrl("");
    }
  }

  const runMutation = useMutation({
    mutationFn: () => runCodingCode(buildExecutionPayload()),
    onSuccess: async (result) => {
      setLastResult(result);
      setBottomTab("result");
      await queryClient.invalidateQueries({ queryKey: ["coding", "task", taskId] });
      await queryClient.invalidateQueries({ queryKey: ["coding", "submissions"] });
      toast.success("Run complete.");
    },
    onError: (error) => {
      toast.error(error instanceof Error ? error.message : "Unable to run code.");
    },
  });

  const submitMutation = useMutation({
    mutationFn: () => submitCodingCode(buildExecutionPayload()),
    onSuccess: async (result) => {
      setLastResult(result);
      setBottomTab("result");
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["coding", "task", taskId] }),
        queryClient.invalidateQueries({ queryKey: ["coding", "submissions"] }),
        queryClient.invalidateQueries({ queryKey: ["tasks"] }),
        queryClient.invalidateQueries({ queryKey: ["tasks", "today"] }),
        queryClient.invalidateQueries({ queryKey: ["progress-summary"] }),
        queryClient.invalidateQueries({ queryKey: ["assessments", "overview"] }),
      ]);
      toast.success("Submission recorded.");
    },
    onError: (error) => {
      toast.error(error instanceof Error ? error.message : "Unable to submit code.");
    },
  });

  const deleteSubmissionMutation = useMutation({
    mutationFn: (id: string) => deleteCodingSubmission(id),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["coding", "submissions"] }),
        queryClient.invalidateQueries({ queryKey: ["coding", "task", taskId] }),
      ]);
      toast.success("Submission deleted.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Failed to delete submission.");
    },
  });

  const clearSubmissionsMutation = useMutation({
    mutationFn: () => clearCodingSubmissions(),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["coding", "submissions"] }),
        queryClient.invalidateQueries({ queryKey: ["coding", "task", taskId] }),
      ]);
      toast.success("Submission history cleared.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Failed to clear submissions.");
    },
  });

  const runDisabled = !sourceCode.trim() || runMutation.isPending || submitMutation.isPending;

  if (isLoading) {
    return (
      <div className="surface-panel p-6">
        <div className="flex items-center gap-3 text-[#F3EBDD]">
          <Loader2 className="h-5 w-5 animate-spin text-primary" />
          <p className="text-sm">Preparing Coding Lab workspace...</p>
        </div>
      </div>
    );
  }

  if (taskId && taskQuery.isError) {
    return (
      <PageStatusPanel
        eyebrow="Coding Lab"
        title="Coding task could not be loaded."
        description="The workspace stayed protected. Retry the task fetch or return to the task board."
        actionLabel="Retry"
        onAction={() => void taskQuery.refetch()}
        tone="danger"
      />
    );
  }

  const testCases = problem?.testCases || [];

  return (
    <div className="flex flex-col gap-3">
      {/* Compact Workspace Toolbar / Lookup Bar */}
      <div className="rounded-xl border border-white/[0.08] bg-[#121215] px-4 py-3">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          <div className="flex items-center gap-3 min-w-0">
            <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-primary/30 bg-primary/10 text-primary">
              {isSqlLanguage(selectedLanguage) ? <Database className="h-4 w-4" /> : <Code2 className="h-4 w-4" />}
            </div>
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="truncate font-heading text-lg text-[#F3EBDD]">
                  {problem?.number ? `${problem.number}. ${problem.title}` : problem?.title || taskWorkspace?.task?.title || "Coding Lab"}
                </h2>
                {problem?.difficulty && (
                  <span className={`rounded-full border px-2 py-0.5 text-[10px] font-medium uppercase tracking-wider ${difficultyTone(problem.difficulty)}`}>
                    {problem.difficulty}
                  </span>
                )}
              </div>
              <p className="text-xs text-zinc-500">{compactProblemSource(problem)}</p>
            </div>
          </div>

          {!taskId && (
            <div className="flex flex-wrap items-center gap-2 lg:flex-nowrap">
              <Input
                value={manualTitle}
                onChange={(event) => handleManualTitleChange(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" && !resolveProblemMutation.isPending && (manualTitle.trim() || manualUrl.trim())) {
                    event.preventDefault();
                    resolveProblemMutation.mutate(undefined);
                  }
                }}
                aria-label="LeetCode problem number, slug, or title"
                placeholder="LeetCode #, slug, or URL..."
                className="h-9 w-full sm:w-64 border-white/10 bg-[#09090B] text-xs"
              />
              <Button
                type="button"
                size="sm"
                className="h-9 gap-1.5"
                disabled={resolveProblemMutation.isPending || (!manualTitle.trim() && !manualUrl.trim() && !manualDescription.trim())}
                onClick={() => resolveProblemMutation.mutate(undefined)}
              >
                {resolveProblemMutation.isPending ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <RefreshCcw className="h-3.5 w-3.5" />}
                Load
              </Button>
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-9 gap-1 border-white/10 bg-[#09090B] text-xs text-zinc-300"
                onClick={() => setShowExtraLookup((prev) => !prev)}
                aria-expanded={showExtraLookup}
              >
                Custom
                {showExtraLookup ? <ChevronUp className="h-3.5 w-3.5" /> : <ChevronDown className="h-3.5 w-3.5" />}
              </Button>
            </div>
          )}

          {taskId && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="h-9 gap-1.5 border-white/10 bg-[#09090B] text-xs"
              onClick={() => navigate("/tasks")}
            >
              Back to tasks
            </Button>
          )}
        </div>

        {!taskId && showExtraLookup && (
          <div className="mt-3 grid gap-2 border-t border-white/[0.07] pt-3 md:grid-cols-2">
            <Input
              value={manualUrl}
              onChange={(event) => setManualUrl(event.target.value)}
              placeholder="Optional problem URL"
              aria-label="Optional problem URL"
              className="h-9 border-white/10 bg-[#09090B] text-xs"
            />
            <Input
              value={manualDescription}
              onChange={(event) => setManualDescription(event.target.value)}
              placeholder="Optional custom problem statement or notes"
              aria-label="Optional custom problem statement"
              className="h-9 border-white/10 bg-[#09090B] text-xs"
            />
          </div>
        )}

        {assessmentContext.assessmentId && (
          <div className="mt-3 flex flex-col gap-2 border-t border-white/[0.07] pt-3 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex-1">
              <div className="flex items-center justify-between text-[11px] uppercase tracking-wider text-zinc-400">
                <span>Timed assessment lab</span>
                {labTimeLeftSeconds !== null && (
                  <span className="font-mono text-[#F3EBDD]">
                    {labTimeLeftSeconds <= 0 ? "Time expired" : formatDuration(labTimeLeftSeconds)}
                  </span>
                )}
              </div>
              {labTimeLeftSeconds !== null && (
                <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-white/[0.06]">
                  <div className={`h-full rounded-full transition-all ${labPressureTone}`} style={{ width: `${labPressurePercent}%` }} />
                </div>
              )}
            </div>
            {assessmentContext.returnTo && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-8 border-white/10 bg-[#09090B] text-xs"
                onClick={() => navigate(assessmentContext.returnTo)}
              >
                Back to assessment
              </Button>
            )}
          </div>
        )}
      </div>

      {/* LeetCode-style Split-Pane Workspace */}
      <div className="grid gap-3 lg:h-[calc(100vh-13.5rem)] lg:min-h-[640px] lg:grid-cols-[minmax(0,0.92fr)_minmax(0,1.08fr)]">
        {/* LEFT PANE: Structured Problem Description & Test Cases */}
        <section className="flex min-h-[380px] flex-col overflow-hidden rounded-xl border border-white/[0.08] bg-[#121215]">
          <div className="flex items-center justify-between border-b border-white/[0.07] px-3">
            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={() => setLeftTab("description")}
                className={`border-b-2 px-3 py-2.5 text-xs font-medium transition ${
                  leftTab === "description"
                    ? "border-primary text-[#F3EBDD]"
                    : "border-transparent text-zinc-400 hover:text-[#F3EBDD]"
                }`}
              >
                Description
              </button>
              <button
                type="button"
                onClick={() => setLeftTab("testcases")}
                className={`border-b-2 px-3 py-2.5 text-xs font-medium transition ${
                  leftTab === "testcases"
                    ? "border-primary text-[#F3EBDD]"
                    : "border-transparent text-zinc-400 hover:text-[#F3EBDD]"
                }`}
              >
                Test Cases ({testCases.length})
              </button>
            </div>
            {problem?.url && (
              <a
                href={problem.url}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 text-[11px] text-zinc-400 transition hover:text-primary"
              >
                Source
                <ArrowUpRight className="h-3.5 w-3.5" />
              </a>
            )}
          </div>

          <div className="flex-1 overflow-y-auto p-4 md:p-5">
            {!problem ? (
              <div className="space-y-3 py-8 text-center">
                <Code2 className="mx-auto h-7 w-7 text-zinc-600" />
                <p className="text-sm font-medium text-[#F3EBDD]">Load a problem to begin</p>
                <p className="mx-auto max-w-sm text-xs leading-5 text-zinc-500">
                  Enter a LeetCode number (e.g. <span className="font-mono text-zinc-300">1</span>,{" "}
                  <span className="font-mono text-zinc-300">146</span>, or{" "}
                  <span className="font-mono text-zinc-300">175</span>) above to fetch clean sections, examples, constraints, and test cases.
                </p>
              </div>
            ) : leftTab === "description" ? (
              <div className="space-y-5">
                {problem.extractionMessage && (
                  <div className="rounded-lg border border-amber-500/25 bg-amber-500/10 px-3 py-2 text-xs leading-5 text-amber-200">
                    {sanitizeProblemText(problem.extractionMessage)}
                  </div>
                )}

                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-[0.14em] text-zinc-400 mb-2">
                    Problem Statement
                  </h3>
                  <ProblemContentRenderer content={structured.statement} />
                </div>

                {!!structured.examples.length && (
                  <div className="space-y-3">
                    <h3 className="text-xs font-semibold uppercase tracking-[0.14em] text-zinc-400">
                      Examples
                    </h3>
                    {structured.examples.map((example, idx) => (
                      <div key={idx} className="rounded-lg border border-white/[0.07] bg-[#09090B]/70 p-3.5">
                        <p className="text-[11px] font-semibold uppercase tracking-wider text-zinc-400 mb-2">
                          Example {idx + 1}
                        </p>
                        <ProblemContentRenderer content={example} className="text-xs" />
                      </div>
                    ))}
                  </div>
                )}

                {!!structured.constraints.length && (
                  <div className="space-y-2">
                    <h3 className="text-xs font-semibold uppercase tracking-[0.14em] text-zinc-400">
                      Constraints
                    </h3>
                    <ul className="space-y-1.5 rounded-lg border border-white/[0.07] bg-[#09090B]/50 p-3.5">
                      {structured.constraints.map((constraint, idx) => (
                        <li
                          key={`${constraint}-${idx}`}
                          className="font-mono text-xs leading-5 text-zinc-300 pl-3 relative before:content-['•'] before:absolute before:left-0 before:text-primary"
                        >
                          {constraint}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            ) : (
              <div className="space-y-3">
                {testCases.length ? (
                  testCases.map((tc, index) => (
                    <button
                      key={`${tc.name || "case"}-${index}`}
                      type="button"
                      onClick={() => {
                        setStdin(tc.input || "");
                        setExpectedOutput(tc.expectedOutput || "");
                        setBottomTab("testcase");
                        toast.success(`Loaded ${tc.name || `Case ${index + 1}`}`);
                      }}
                      className="w-full rounded-lg border border-white/[0.08] bg-[#09090B]/60 p-3.5 text-left transition hover:border-primary/40"
                    >
                      <div className="flex items-center justify-between gap-2 mb-2">
                        <span className="text-xs font-semibold text-[#F3EBDD]">
                          {tc.name || `Case ${index + 1}`}
                        </span>
                        <span className="text-[10px] uppercase tracking-wider text-primary">Use case</span>
                      </div>
                      <div className="grid gap-2 sm:grid-cols-2">
                        <div className="rounded border border-white/[0.06] bg-[#121215] p-2 overflow-x-auto">
                          <span className="text-[10px] font-mono uppercase text-zinc-500 block mb-1">Input</span>
                          <FormattedTestCaseData value={tc.input} fallback="No input" />
                        </div>
                        <div className="rounded border border-white/[0.06] bg-[#121215] p-2 overflow-x-auto">
                          <span className="text-[10px] font-mono uppercase text-zinc-500 block mb-1">Expected</span>
                          <FormattedTestCaseData value={tc.expectedOutput} fallback="No expected output" />
                        </div>
                      </div>
                    </button>
                  ))
                ) : (
                  <p className="py-6 text-center text-xs text-zinc-500">
                    No preset test cases for this problem. Add custom input in the Testcase tab on the right.
                  </p>
                )}
              </div>
            )}
          </div>
        </section>

        {/* RIGHT PANE: Code Editor + Compiler/Execution Drawer */}
        <section className="flex min-h-[540px] flex-col gap-3 overflow-hidden">
          {/* Code Editor Panel */}
          <div className="flex flex-[1.2] min-h-[300px] flex-col overflow-hidden rounded-xl border border-white/[0.08] bg-[#121215]">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-white/[0.07] px-3 py-2">
              <div className="flex items-center gap-2">
                <Select
                  value={selectedLanguage}
                  onValueChange={(value) => {
                    const nextLanguageInfo = languages.find((language) => language.key === value);
                    setSelectedLanguage(value);
                    if (!sourceTouched) {
                      setSourceCode(getStarterCodeForLanguage(problem, value, nextLanguageInfo));
                    }
                  }}
                >
                  <SelectTrigger
                    aria-label="Programming language"
                    className="h-8 w-[160px] border-white/10 bg-[#09090B] text-xs"
                  >
                    <SelectValue placeholder="Language" />
                  </SelectTrigger>
                  <SelectContent>
                    {languages.map((language: CodingLanguage) => (
                      <SelectItem key={language.key} value={language.key}>
                        {language.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-8 gap-1.5 text-xs text-zinc-400 hover:text-[#F3EBDD]"
                  onClick={() => {
                    setSourceTouched(false);
                    setSourceCode(getStarterCodeForLanguage(problem, selectedLanguage, selectedLanguageInfo));
                  }}
                >
                  <RefreshCcw className="h-3.5 w-3.5" />
                  Reset
                </Button>
              </div>

              <div className="flex items-center gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-8 gap-1.5 border-white/15 bg-[#09090B] text-xs text-[#F3EBDD] hover:border-primary/40"
                  disabled={runDisabled}
                  onClick={() => runMutation.mutate()}
                >
                  {runMutation.isPending ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Play className="h-3.5 w-3.5" />}
                  {runMutation.isPending ? "Running..." : "Run"}
                </Button>
                <Button
                  type="button"
                  size="sm"
                  className="h-8 gap-1.5 text-xs"
                  disabled={runDisabled}
                  onClick={() => submitMutation.mutate()}
                >
                  {submitMutation.isPending ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Send className="h-3.5 w-3.5" />}
                  {submitMutation.isPending ? "Submitting..." : "Submit"}
                </Button>
              </div>
            </div>

            {(selectedLanguageInfo?.setupWarning || selectedLanguageInfo?.unavailableReason) && (
              <div className="border-b border-amber-500/20 bg-amber-500/10 px-3 py-1.5 text-[11px] text-amber-200">
                {selectedLanguageInfo.setupWarning || selectedLanguageInfo.unavailableReason}
              </div>
            )}

            <Textarea
              id="source-code"
              aria-label="Source code editor"
              value={sourceCode}
              onChange={(event) => {
                setSourceTouched(true);
                setSourceCode(event.target.value);
              }}
              className="flex-1 w-full resize-none rounded-none border-0 bg-[#09090B] p-4 font-mono text-[13px] leading-6 text-[#F3EBDD] focus-visible:ring-0"
              spellCheck={false}
            />
          </div>

          {/* Bottom Console: Testcase / Result / History */}
          <div className="flex flex-[0.8] min-h-[220px] flex-col overflow-hidden rounded-xl border border-white/[0.08] bg-[#121215]">
            <div className="flex items-center justify-between border-b border-white/[0.07] px-3">
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => setBottomTab("testcase")}
                  className={`border-b-2 px-3 py-2 text-xs font-medium transition ${
                    bottomTab === "testcase"
                      ? "border-primary text-[#F3EBDD]"
                      : "border-transparent text-zinc-400 hover:text-[#F3EBDD]"
                  }`}
                >
                  Testcase
                </button>
                <button
                  type="button"
                  onClick={() => setBottomTab("result")}
                  className={`flex items-center gap-1.5 border-b-2 px-3 py-2 text-xs font-medium transition ${
                    bottomTab === "result"
                      ? "border-primary text-[#F3EBDD]"
                      : "border-transparent text-zinc-400 hover:text-[#F3EBDD]"
                  }`}
                >
                  Result
                  {lastResult && (
                    <span className={`h-1.5 w-1.5 rounded-full ${lastResult.status === "accepted" ? "bg-emerald-400" : "bg-primary"}`} />
                  )}
                </button>
                <button
                  type="button"
                  onClick={() => setBottomTab("history")}
                  className={`flex items-center gap-1.5 border-b-2 px-3 py-2 text-xs font-medium transition ${
                    bottomTab === "history"
                      ? "border-primary text-[#F3EBDD]"
                      : "border-transparent text-zinc-400 hover:text-[#F3EBDD]"
                  }`}
                >
                  <History className="h-3 w-3" />
                  History ({submissions.length})
                </button>
              </div>
              {bottomTab === "history" && submissions.length > 0 && (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-7 gap-1 px-2 text-[11px] text-rose-300 hover:bg-rose-500/10 hover:text-rose-200"
                  onClick={() => clearSubmissionsMutation.mutate()}
                  disabled={clearSubmissionsMutation.isPending}
                >
                  <Trash2 className="h-3 w-3" />
                  Clear
                </Button>
              )}
            </div>

            <div className="flex-1 overflow-y-auto p-3.5">
              {bottomTab === "testcase" && (
                <div className="space-y-3">
                  {!!testCases.length && (
                    <div className="flex flex-wrap items-center gap-1.5">
                      {testCases.map((tc, idx) => {
                        const isSelected =
                          stdin === (tc.input || "") && expectedOutput === (tc.expectedOutput || "");
                        return (
                          <button
                            key={idx}
                            type="button"
                            onClick={() => {
                              setStdin(tc.input || "");
                              setExpectedOutput(tc.expectedOutput || "");
                            }}
                            className={`rounded-md px-2.5 py-1 text-[11px] font-mono border transition ${
                              isSelected
                                ? "border-primary/50 bg-primary/15 text-[#F3EBDD]"
                                : "border-white/[0.08] bg-[#09090B] text-zinc-400 hover:text-[#F3EBDD]"
                            }`}
                          >
                            {tc.name || `Case ${idx + 1}`}
                          </button>
                        );
                      })}
                    </div>
                  )}

                  <div className="grid gap-3 md:grid-cols-2">
                    <div>
                      <Label htmlFor="stdin" className="text-[10px] font-mono uppercase tracking-wider text-zinc-500">
                        Input
                      </Label>
                      <Textarea
                        id="stdin"
                        value={stdin}
                        onChange={(event) => setStdin(event.target.value)}
                        className="mt-1.5 min-h-[96px] border-white/10 bg-[#09090B] font-mono text-xs text-[#F3EBDD]"
                        placeholder="Enter test input..."
                        spellCheck={false}
                      />
                    </div>
                    <div>
                      <Label htmlFor="expected-output" className="text-[10px] font-mono uppercase tracking-wider text-zinc-500">
                        Expected output
                      </Label>
                      <Textarea
                        id="expected-output"
                        value={expectedOutput}
                        onChange={(event) => setExpectedOutput(event.target.value)}
                        className="mt-1.5 min-h-[96px] border-white/10 bg-[#09090B] font-mono text-xs text-[#F3EBDD]"
                        placeholder="Enter expected output..."
                        spellCheck={false}
                      />
                    </div>
                  </div>
                </div>
              )}

              {bottomTab === "result" && <ResultContent result={lastResult} />}

              {bottomTab === "history" && (
                <div className="space-y-2">
                  {submissions.length ? (
                    submissions.map((submission) => (
                      <div
                        key={submission.id}
                        onClick={() => {
                          setLastResult(submission);
                          setBottomTab("result");
                        }}
                        className="flex cursor-pointer items-center justify-between gap-3 rounded-lg border border-white/[0.07] bg-[#09090B]/60 px-3 py-2.5 transition hover:border-primary/35"
                      >
                        <div className="min-w-0">
                          <p className="truncate text-xs font-medium text-[#F3EBDD]">
                            {submission.problem.title}
                          </p>
                          <p className="mt-0.5 text-[10px] font-mono uppercase tracking-wider text-zinc-500">
                            {submission.language} / {statusLabel(submission.status)}
                          </p>
                        </div>
                        <div className="flex shrink-0 items-center gap-2">
                          <span className={`rounded-full border px-2 py-0.5 text-[10px] font-mono ${statusTone(submission.status)}`}>
                            {Math.round(submission.score)}%
                          </span>
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              deleteSubmissionMutation.mutate(submission.id);
                            }}
                            disabled={deleteSubmissionMutation.isPending}
                            className="rounded p-1 text-zinc-500 transition hover:bg-rose-500/10 hover:text-rose-300"
                            aria-label={`Delete ${submission.language || "code"} submission for ${submission.problem.title || "problem"}`}
                            title="Delete submission"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      </div>
                    ))
                  ) : (
                    <p className="py-6 text-center text-xs text-zinc-500">
                      Runs and final submissions will appear here.
                    </p>
                  )}
                </div>
              )}
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}
