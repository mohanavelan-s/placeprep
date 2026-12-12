import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Briefcase,
  Building2,
  ExternalLink,
  FolderGit2,
  Loader2,
  Plus,
  ShieldCheck,
  Sparkles,
  Trash2,
} from "lucide-react";
import { toast } from "sonner";

import SoftSyncNotice from "@/components/SoftSyncNotice";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { useQueryErrorLogger } from "@/hooks/use-query-error-logger";
import {
  createLaunchpadApplication,
  deleteLaunchpadApplication,
  deleteLaunchpadProject,
  evaluateLaunchpadProject,
  fetchLaunchpadApplications,
  fetchLaunchpadCompanies,
  fetchLaunchpadCompanyDetail,
  fetchLaunchpadProjects,
  updateLaunchpadApplication,
} from "@/lib/api";

const STAGES = ["saved", "applied", "oa", "interview", "offer", "rejected"] as const;

export default function CareerLaunchpadPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState<"applications" | "companies" | "projects">("applications");

  // Applications form state
  const [companyName, setCompanyName] = useState("");
  const [position, setPosition] = useState("");
  const [stage, setStage] = useState<string>("applied");
  const [location, setLocation] = useState("");
  const [notes, setNotes] = useState("");

  // Companies state
  const [selectedCompany, setSelectedCompany] = useState("microsoft");
  const [customCompanyInput, setCustomCompanyInput] = useState("");
  const [customTargetRole, setCustomTargetRole] = useState("Software Engineer");

  // Projects state
  const [projectTitle, setProjectTitle] = useState("");
  const [techStackText, setTechStackText] = useState("");
  const [projectDesc, setProjectDesc] = useState("");
  const [repoUrl, setRepoUrl] = useState("");

  const applicationsQuery = useQuery({
    queryKey: ["launchpad-applications"],
    queryFn: fetchLaunchpadApplications,
  });

  const companiesQuery = useQuery({
    queryKey: ["launchpad-companies"],
    queryFn: fetchLaunchpadCompanies,
  });

  const companyDetailQuery = useQuery({
    queryKey: ["launchpad-company-detail", selectedCompany, customTargetRole],
    queryFn: () => fetchLaunchpadCompanyDetail(selectedCompany, customTargetRole),
    enabled: Boolean(selectedCompany),
  });

  const projectsQuery = useQuery({
    queryKey: ["launchpad-projects"],
    queryFn: fetchLaunchpadProjects,
  });

  useQueryErrorLogger("CareerLaunchpad:applications", applicationsQuery.error);
  useQueryErrorLogger("CareerLaunchpad:companies", companiesQuery.error);
  useQueryErrorLogger("CareerLaunchpad:projects", projectsQuery.error);

  const createAppMutation = useMutation({
    mutationFn: () =>
      createLaunchpadApplication({
        companyName: companyName.trim(),
        position: position.trim(),
        stage,
        location: location.trim() || undefined,
        notes: notes.trim() || undefined,
      }),
    onSuccess: () => {
      setCompanyName("");
      setPosition("");
      setLocation("");
      setNotes("");
      void queryClient.invalidateQueries({ queryKey: ["launchpad-applications"] });
      toast.success("Application saved to pipeline.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Could not save application.");
    },
  });

  const updateStageMutation = useMutation({
    mutationFn: ({ id, nextStage }: { id: string; nextStage: string }) =>
      updateLaunchpadApplication(id, { stage: nextStage }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["launchpad-applications"] });
      toast.success("Pipeline stage updated.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Could not update stage.");
    },
  });

  const deleteAppMutation = useMutation({
    mutationFn: (id: string) => deleteLaunchpadApplication(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["launchpad-applications"] });
      toast.success("Application removed.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Could not remove application.");
    },
  });

  const evaluateProjectMutation = useMutation({
    mutationFn: () =>
      evaluateLaunchpadProject({
        projectTitle: projectTitle.trim(),
        techStack: techStackText
          .split(",")
          .map((s) => s.trim())
          .filter(Boolean),
        description: projectDesc.trim(),
        repoUrl: repoUrl.trim() || undefined,
      }),
    onSuccess: () => {
      setProjectTitle("");
      setTechStackText("");
      setProjectDesc("");
      setRepoUrl("");
      void queryClient.invalidateQueries({ queryKey: ["launchpad-projects"] });
      void queryClient.invalidateQueries({ queryKey: ["intelligence-overview"] });
      toast.success("Project evaluation generated.");
    },
    onError: (err) => {
      toast.error(err instanceof Error ? err.message : "Could not evaluate project.");
    },
  });

  const deleteProjectMutation = useMutation({
    mutationFn: (id: string) => deleteLaunchpadProject(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["launchpad-projects"] });
      toast.success("Evaluation deleted.");
    },
  });

  const appsData = applicationsQuery.data;
  const analytics = appsData?.analytics;
  const companies = companiesQuery.data?.tracks || [];
  const companyDetail = companyDetailQuery.data;
  const evaluations = projectsQuery.data?.evaluations || [];

  return (
    <div className="grid gap-6">
      <section className="surface-panel-strong p-6 md:p-7">
        <p className="section-label">Career Launchpad</p>
        <h2 className="mt-2 font-heading text-4xl text-foreground md:text-5xl">
          Applications, company blueprints &amp; portfolio proof.
        </h2>
        <div className="mt-5 flex flex-wrap gap-2">
          <Button
            type="button"
            variant={activeTab === "applications" ? "default" : "outline"}
            onClick={() => setActiveTab("applications")}
            className="gap-2"
          >
            <Briefcase className="h-4 w-4" />
            Applications ({analytics?.total ?? 0})
          </Button>
          <Button
            type="button"
            variant={activeTab === "companies" ? "default" : "outline"}
            onClick={() => setActiveTab("companies")}
            className="gap-2"
          >
            <Building2 className="h-4 w-4" />
            Company Prep
          </Button>
          <Button
            type="button"
            variant={activeTab === "projects" ? "default" : "outline"}
            onClick={() => setActiveTab("projects")}
            className="gap-2"
          >
            <FolderGit2 className="h-4 w-4" />
            Project Evaluator ({evaluations.length})
          </Button>
        </div>
      </section>

      {activeTab === "applications" && (
        <>
          {applicationsQuery.isError && (
            <SoftSyncNotice
              title="Could not sync applications pipeline."
              description="Retry to load your saved job applications."
              actionLabel="Retry"
              onAction={() => void applicationsQuery.refetch()}
            />
          )}

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="surface-panel p-5">
              <p className="text-xs uppercase tracking-[0.18em] text-muted-foreground">Total Tracked</p>
              <p className="mt-2 font-heading text-3xl text-foreground">{analytics?.total ?? 0}</p>
            </div>
            <div className="surface-panel p-5">
              <p className="text-xs uppercase tracking-[0.18em] text-muted-foreground">Active Pipeline</p>
              <p className="mt-2 font-heading text-3xl text-foreground">{analytics?.activePipeline ?? 0}</p>
            </div>
            <div className="surface-panel p-5">
              <p className="text-xs uppercase tracking-[0.18em] text-muted-foreground">Offers</p>
              <p className="mt-2 font-heading text-3xl text-emerald-300">{analytics?.offers ?? 0}</p>
            </div>
            <div className="surface-panel p-5">
              <p className="text-xs uppercase tracking-[0.18em] text-muted-foreground">Response Rate</p>
              <p className="mt-2 font-heading text-3xl text-foreground">{Math.round(analytics?.responseRate ?? 0)}%</p>
            </div>
          </div>

          <section className="surface-panel p-6 md:p-7">
            <h3 className="font-heading text-2xl text-foreground">Log a New Application</h3>
            <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <Input
                placeholder="Company (e.g. Microsoft)"
                value={companyName}
                onChange={(e) => setCompanyName(e.target.value)}
              />
              <Input
                placeholder="Position (e.g. SDE-1 / Intern)"
                value={position}
                onChange={(e) => setPosition(e.target.value)}
              />
              <select
                aria-label="Hiring stage"
                value={stage}
                onChange={(e) => setStage(e.target.value)}
                className="h-10 rounded-md border border-input bg-background px-3 text-sm text-foreground"
              >
                {STAGES.map((s) => (
                  <option key={s} value={s}>
                    {s.toUpperCase()}
                  </option>
                ))}
              </select>
              <Input
                placeholder="Location (optional)"
                value={location}
                onChange={(e) => setLocation(e.target.value)}
              />
            </div>
            <Textarea
              className="mt-3"
              placeholder="Preparation focus, referral note, or interview timeline..."
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
            />
            <Button
              type="button"
              className="mt-4 gap-2"
              disabled={!companyName.trim() || !position.trim() || createAppMutation.isPending}
              onClick={() => createAppMutation.mutate()}
            >
              {createAppMutation.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Plus className="h-4 w-4" />}
              Add Application
            </Button>
          </section>

          <section className="surface-panel p-6 md:p-7">
            <h3 className="font-heading text-2xl text-foreground">Pipeline Entries</h3>
            <div className="mt-4 space-y-3">
              {(appsData?.applications || []).map((app) => (
                <div
                  key={app.id}
                  className="flex flex-col gap-3 rounded-2xl border border-border/80 bg-card/70 p-4 md:flex-row md:items-center md:justify-between"
                >
                  <div className="min-w-0">
                    <p className="font-semibold text-foreground">
                      {app.companyName} — {app.position}
                    </p>
                    <p className="mt-1 text-xs text-muted-foreground">
                      {[app.location, app.appliedDate ? `Applied ${app.appliedDate}` : null, app.notes]
                        .filter(Boolean)
                        .join(" • ") || "Active pipeline item"}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <select
                      aria-label={`Stage for ${app.companyName}`}
                      value={app.stage}
                      onChange={(e) =>
                        updateStageMutation.mutate({ id: app.id, nextStage: e.target.value })
                      }
                      className="h-9 rounded-md border border-border/80 bg-background px-2.5 text-xs uppercase tracking-wider text-foreground"
                    >
                      {STAGES.map((s) => (
                        <option key={s} value={s}>
                          {s.toUpperCase()}
                        </option>
                      ))}
                    </select>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label={`Delete ${app.companyName}`}
                      onClick={() => deleteAppMutation.mutate(app.id)}
                    >
                      <Trash2 className="h-4 w-4 text-muted-foreground hover:text-rose-400" />
                    </Button>
                  </div>
                </div>
              ))}
              {!(appsData?.applications || []).length && !applicationsQuery.isPending && (
                <p className="text-sm text-muted-foreground">
                  No applications tracked yet. Add your target companies above to measure pipeline conversion.
                </p>
              )}
            </div>
          </section>
        </>
      )}

      {activeTab === "companies" && (
        <div className="grid gap-6 lg:grid-cols-[0.85fr_1.15fr]">
          <section className="surface-panel p-6 space-y-4">
            <h3 className="font-heading text-2xl text-foreground">Select or Inspect Track</h3>
            <p className="text-xs leading-5 text-muted-foreground">
              Verified company blueprints come from curated role JSON files; custom company queries use clearly labeled AI-assisted preparation guidance.
            </p>
            <div className="space-y-2">
              {companies.map((c) => (
                <button
                  key={c.companyId}
                  type="button"
                  onClick={() => setSelectedCompany(c.companyId)}
                  className={`w-full rounded-xl border p-3.5 text-left transition ${
                    selectedCompany === c.companyId
                      ? "border-primary/60 bg-primary/10"
                      : "border-border/80 bg-card/60 hover:border-border"
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-foreground">{c.displayName}</span>
                    <span className="rounded-full border border-emerald-400/30 bg-emerald-500/10 px-2 py-0.5 text-[10px] uppercase tracking-wider text-emerald-300">
                      {c.provenance === "curated_blueprint" ? "Verified Blueprint" : "AI Guidance"}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-muted-foreground">
                    {c.assessmentPlatform} • {c.stageCount} stages
                  </p>
                </button>
              ))}
            </div>

            <div className="border-t border-border/70 pt-4 space-y-2">
              <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">Custom Company Track</p>
              <Input
                placeholder="Company slug or name (e.g. Atlassian)"
                value={customCompanyInput}
                onChange={(e) => setCustomCompanyInput(e.target.value)}
              />
              <Input
                placeholder="Target role (e.g. Backend Engineer)"
                value={customTargetRole}
                onChange={(e) => setCustomTargetRole(e.target.value)}
              />
              <Button
                type="button"
                variant="outline"
                className="w-full"
                disabled={!customCompanyInput.trim()}
                onClick={() => setSelectedCompany(customCompanyInput.trim())}
              >
                Inspect Track
              </Button>
            </div>
          </section>

          <section className="surface-panel p-6 space-y-5">
            {companyDetailQuery.isPending ? (
              <div className="flex items-center gap-2 text-sm text-muted-foreground">
                <Loader2 className="h-4 w-4 animate-spin" /> Loading track details...
              </div>
            ) : companyDetail ? (
              <>
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h3 className="font-heading text-3xl text-foreground">{companyDetail.displayName}</h3>
                    <p className="mt-1 text-xs text-muted-foreground">{companyDetail.assessmentPlatform}</p>
                  </div>
                  <span
                    className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs uppercase tracking-wider ${
                      companyDetail.provenance === "curated_blueprint"
                        ? "border-emerald-400/35 bg-emerald-500/10 text-emerald-300"
                        : "border-amber-400/35 bg-amber-500/10 text-amber-200"
                    }`}
                  >
                    {companyDetail.provenance === "curated_blueprint" ? (
                      <ShieldCheck className="h-3.5 w-3.5" />
                    ) : (
                      <Sparkles className="h-3.5 w-3.5" />
                    )}
                    {companyDetail.provenance === "curated_blueprint" ? "Curated Blueprint" : "AI-Assisted Guidance"}
                  </span>
                </div>

                {companyDetail.provenanceDisclaimer && (
                  <p className="rounded-xl border border-border/80 bg-background/60 p-3.5 text-xs leading-5 text-muted-foreground">
                    {companyDetail.provenanceDisclaimer}
                  </p>
                )}

                <div className="space-y-3">
                  {(companyDetail.stages || []).map((st) => (
                    <div key={st.stageId || st.name} className="rounded-xl border border-border/80 bg-card/60 p-4">
                      <div className="flex items-center justify-between gap-2">
                        <p className="font-semibold text-foreground">{st.name}</p>
                        <span className="text-xs font-mono text-primary">{st.studyAllocationPercent}% focus</span>
                      </div>
                      <p className="mt-1 text-xs text-muted-foreground">{st.format}</p>
                      {st.coreTopics?.length > 0 && (
                        <p className="mt-2 text-xs text-foreground/85">Topics: {st.coreTopics.join(", ")}</p>
                      )}
                    </div>
                  ))}
                </div>

                {companyDetail.verifiedDocs?.length > 0 && (
                  <div className="space-y-2">
                    <p className="text-xs uppercase tracking-[0.16em] text-muted-foreground">Verified Reference Docs</p>
                    <div className="flex flex-wrap gap-2">
                      {companyDetail.verifiedDocs.map((doc) => (
                        <a
                          key={doc.url}
                          href={doc.url}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1.5 rounded-full border border-border/80 bg-background/70 px-3 py-1.5 text-xs text-foreground hover:border-primary/50"
                        >
                          <span>{doc.title}</span>
                          <ExternalLink className="h-3 w-3" />
                        </a>
                      ))}
                    </div>
                  </div>
                )}
              </>
            ) : null}
          </section>
        </div>
      )}

      {activeTab === "projects" && (
        <div className="grid gap-6 lg:grid-cols-[0.9fr_1.1fr]">
          <section className="surface-panel p-6 space-y-4">
            <h3 className="font-heading text-2xl text-foreground">Evaluate a Portfolio Project</h3>
            <Input
              placeholder="Project title"
              value={projectTitle}
              onChange={(e) => setProjectTitle(e.target.value)}
            />
            <Input
              placeholder="Tech stack (comma separated, e.g. Java, Spring Boot, PostgreSQL)"
              value={techStackText}
              onChange={(e) => setTechStackText(e.target.value)}
            />
            <Textarea
              rows={5}
              placeholder="Describe architecture, concurrency/scaling decisions, data integrity, and measurable impact..."
              value={projectDesc}
              onChange={(e) => setProjectDesc(e.target.value)}
            />
            <Input
              placeholder="Repository URL (optional)"
              value={repoUrl}
              onChange={(e) => setRepoUrl(e.target.value)}
            />
            <Button
              type="button"
              disabled={!projectTitle.trim() || !projectDesc.trim() || evaluateProjectMutation.isPending}
              onClick={() => evaluateProjectMutation.mutate()}
              className="w-full gap-2"
            >
              {evaluateProjectMutation.isPending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Sparkles className="h-4 w-4" />}
              Evaluate Depth &amp; Impact
            </Button>
          </section>

          <section className="space-y-4">
            {evaluations.map((ev) => (
              <div key={ev.id} className="surface-panel p-5 space-y-3">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <h4 className="font-heading text-2xl text-foreground">{ev.projectTitle}</h4>
                    <p className="text-xs text-muted-foreground">{ev.techStack.join(" • ")}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="rounded-full border border-primary/40 bg-primary/10 px-3 py-1 text-xs font-mono text-foreground">
                      Overall {ev.overallScore}/100
                    </span>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label={`Delete evaluation ${ev.projectTitle}`}
                      onClick={() => deleteProjectMutation.mutate(ev.id)}
                    >
                      <Trash2 className="h-4 w-4 text-muted-foreground" />
                    </Button>
                  </div>
                </div>
                {ev.summary && <p className="text-sm text-foreground/85">{ev.summary}</p>}
                <p className="text-xs text-muted-foreground">
                  Depth {ev.depthScore}/100 • Impact {ev.impactScore}/100
                </p>
                {ev.missingDepth?.length > 0 && (
                  <div className="text-xs text-amber-200">
                    <strong>Missing technical depth:</strong> {ev.missingDepth.join(" • ")}
                  </div>
                )}
                {ev.suggestedBullets?.length > 0 && (
                  <div className="space-y-1 text-xs text-foreground/85">
                    <strong>Suggested Resume Bullets:</strong>
                    <ul className="list-disc pl-4 space-y-1">
                      {ev.suggestedBullets.map((b, i) => (
                        <li key={i}>{b}</li>
                      ))}
                    </ul>
                  </div>
                )}
                {ev.interviewQuestions?.length > 0 && (
                  <div className="space-y-1 text-xs text-muted-foreground">
                    <strong>Likely Panel Follow-ups:</strong>
                    <ul className="list-disc pl-4 space-y-1">
                      {ev.interviewQuestions.map((q, i) => (
                        <li key={i}>{q}</li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            ))}
            {!evaluations.length && !projectsQuery.isPending && (
              <div className="surface-panel p-6 text-sm text-muted-foreground">
                No project evaluations yet. Submit one of your flagship engineering projects to inspect depth gaps and likely interview questions.
              </div>
            )}
          </section>
        </div>
      )}
    </div>
  );
}
