import { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import {
  AlertCircle,
  CheckCircle2,
  Download,
  RefreshCw,
  ShieldCheck,
  Smartphone,
} from "lucide-react";
import { Link } from "react-router-dom";
import { toast } from "sonner";

import CrimsonHorizonGlow from "@/components/CrimsonHorizonGlow";
import { Button } from "@/components/ui/button";
import { downloadApkVersion, fetchLatestApk } from "@/lib/api";

function formatFileSize(bytes?: number | null) {
  if (!bytes || bytes <= 0) {
    return null;
  }
  const mb = bytes / (1024 * 1024);
  return `${mb.toFixed(1)} MB`;
}

function formatReleaseDate(value?: string | null) {
  if (!value) {
    return null;
  }
  try {
    return new Date(value).toLocaleDateString("en-IN", {
      day: "2-digit",
      month: "short",
      year: "numeric",
    });
  } catch {
    return null;
  }
}

export default function AndroidDownloadSection() {
  const [downloadCompleted, setDownloadCompleted] = useState(false);

  const latestApkQuery = useQuery({
    queryKey: ["public-apk", "latest"],
    queryFn: fetchLatestApk,
    retry: 1,
  });

  const latestApk = latestApkQuery.data;
  const formattedSize = formatFileSize(latestApk?.bytes);
  const formattedDate = formatReleaseDate(latestApk?.uploadedAt);
  const isLegacyUnavailable = Boolean(
    latestApk &&
      (latestApk.fileUrl?.startsWith("private://") ||
        latestApk.storageProvider === "local_private"),
  );

  const downloadMutation = useMutation({
    mutationFn: async () => {
      if (!latestApk) {
        throw new Error("No Android APK build is published right now.");
      }

      const { blob, fileName } = await downloadApkVersion(latestApk.id);
      const objectUrl = window.URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = objectUrl;
      anchor.download = fileName || latestApk.fileName || "placeprep-android.apk";
      document.body.appendChild(anchor);
      anchor.click();
      document.body.removeChild(anchor);
      setTimeout(() => window.URL.revokeObjectURL(objectUrl), 10_000);
    },
    onSuccess: () => {
      setDownloadCompleted(true);
      toast.success("PlacePrep Android APK download started.");
    },
    onError: (error) => {
      toast.error(
        error instanceof Error ? error.message : "Unable to download the Android APK.",
      );
    },
  });

  return (
    <section
      id="android-app"
      className="relative overflow-hidden border-t border-white/[0.08] bg-[#080809] py-20 lg:py-24"
    >
      <CrimsonHorizonGlow variant="section" />

      <div className="relative z-10 mx-auto w-full max-w-7xl px-5 sm:px-6 lg:px-10">
        <div className="grid items-center gap-10 lg:grid-cols-[1.05fr_0.95fr]">
          <div className="min-w-0">
            <div className="inline-flex items-center gap-2 rounded-full border border-white/[0.09] bg-[#101014] px-3.5 py-1 text-[11px] font-medium uppercase tracking-[0.22em] text-[#A3A0A2]">
              <Smartphone className="h-3.5 w-3.5 text-[#FB7185]" />
              <span>Android App</span>
            </div>

            <h2 className="mt-4 font-body text-3xl font-semibold leading-tight tracking-[-0.025em] text-[#F3F0EF] sm:text-4xl">
              Take your daily plan anywhere.
            </h2>

            <p className="mt-4 max-w-xl text-sm leading-7 text-[#A3A0A2] sm:text-base">
              Keep your roadmap, daily tasks, assessments, and mentor chat with you on Android, complete with study reminders when deadlines get close.
            </p>

            <div className="mt-7 grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border border-white/[0.08] bg-[#101014]/95 p-4">
                <p className="text-xs font-semibold text-[#F3F0EF]">Instant Account Sync</p>
                <p className="mt-1 text-xs leading-5 text-[#A3A0A2]">
                  Sign in once and pick up right where you left off on desktop.
                </p>
              </div>
              <div className="rounded-xl border border-white/[0.08] bg-[#101014]/95 p-4">
                <p className="text-xs font-semibold text-[#F3F0EF]">Timely Reminders</p>
                <p className="mt-1 text-xs leading-5 text-[#A3A0A2]">
                  Daily task alerts with quiet-hours controls built for busy schedules.
                </p>
              </div>
            </div>
          </div>

          <div className="relative min-w-0 overflow-hidden rounded-2xl border border-white/[0.09] bg-[#101014]/95 p-6 shadow-[0_24px_60px_rgba(0,0,0,0.45)] sm:p-8">
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-x-10 top-0 h-px bg-gradient-to-r from-transparent via-white/20 to-transparent"
            />

            <div className="flex flex-wrap items-start justify-between gap-4 border-b border-white/[0.08] pb-5">
              <div>
                <p className="text-[11px] font-medium uppercase tracking-[0.22em] text-[#777478]">
                  Direct Android Release
                </p>
                <h3 className="mt-1.5 font-body text-2xl font-semibold tracking-tight text-[#F3F0EF]">
                  PlacePrep APK Build
                </h3>
              </div>

              {latestApk && !isLegacyUnavailable ? (
                <span className="rounded-full border border-[#FB7185]/35 bg-primary/15 px-3 py-1 font-mono text-xs font-medium text-[#F3F0EF]">
                  {latestApk.version}
                </span>
              ) : isLegacyUnavailable ? (
                <span className="rounded-full border border-amber-400/30 bg-amber-500/10 px-3 py-1 text-xs font-medium text-amber-200">
                  Coming Soon
                </span>
              ) : (
                <span className="rounded-full border border-white/[0.09] bg-[#151519] px-3 py-1 text-xs text-[#A3A0A2]">
                  {latestApkQuery.isPending ? "Checking..." : "Unavailable"}
                </span>
              )}
            </div>

            {latestApkQuery.isPending ? (
              <div className="mt-6 space-y-3" aria-label="Loading APK metadata">
                <div className="h-4 w-2/3 animate-pulse rounded bg-white/[0.08]" />
                <div className="h-10 w-full animate-pulse rounded-full bg-white/[0.06]" />
              </div>
            ) : latestApk && isLegacyUnavailable ? (
              <div className="mt-6 space-y-4">
                <div className="flex items-start gap-2.5 rounded-xl border border-amber-400/25 bg-amber-500/10 p-3.5 text-xs leading-5 text-amber-100">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-amber-300" />
                  <span>
                    The Android app is being updated and will be available to download soon. You can use the full web app in the meantime.
                  </span>
                </div>

                <div className="flex flex-wrap gap-3">
                  <Button
                    asChild
                    className="h-10 rounded-full bg-gradient-to-b from-[#E11D48] to-[#BE123C] px-6 text-sm font-medium text-[#F3F0EF] hover:brightness-110"
                  >
                    <Link to="/auth?mode=register">Continue on Web App</Link>
                  </Button>
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => void latestApkQuery.refetch()}
                    className="h-10 gap-2 rounded-full border-white/[0.12] bg-[#151519] px-5 text-sm text-[#F3F0EF] hover:bg-[#1A1A20]"
                  >
                    <RefreshCw className="h-3.5 w-3.5" />
                    <span>Refresh status</span>
                  </Button>
                </div>
              </div>
            ) : latestApk ? (
              <div className="mt-6 space-y-5">
                <dl className="grid grid-cols-2 gap-3 text-xs sm:grid-cols-3">
                  <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-3">
                    <dt className="text-[#777478]">Package</dt>
                    <dd className="mt-1 truncate font-medium text-[#F3F0EF]">
                      {latestApk.fileName || "placeprep.apk"}
                    </dd>
                  </div>
                  <div className="rounded-xl border border-white/[0.08] bg-[#151519] p-3">
                    <dt className="text-[#777478]">Size</dt>
                    <dd className="mt-1 font-medium text-[#F3F0EF]">
                      {formattedSize || "APK Archive"}
                    </dd>
                  </div>
                  <div className="col-span-2 rounded-xl border border-white/[0.08] bg-[#151519] p-3 sm:col-span-1">
                    <dt className="text-[#777478]">Published</dt>
                    <dd className="mt-1 font-medium text-[#F3F0EF]">
                      {formattedDate || "Latest active"}
                    </dd>
                  </div>
                </dl>

                {downloadMutation.isError && (
                  <div className="flex items-start gap-2.5 rounded-xl border border-rose-400/25 bg-rose-500/10 p-3.5 text-xs leading-5 text-rose-100">
                    <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-300" />
                    <span>
                      {downloadMutation.error instanceof Error
                        ? downloadMutation.error.message
                        : "Unable to download this APK build right now."}
                    </span>
                  </div>
                )}

                <div className="flex flex-col gap-3 sm:flex-row">
                  <Button
                    type="button"
                    disabled={downloadMutation.isPending}
                    onClick={() => downloadMutation.mutate()}
                    className="h-11 flex-1 gap-2 rounded-full bg-gradient-to-b from-[#E11D48] to-[#BE123C] text-sm font-medium text-[#F3F0EF] shadow-[0_10px_28px_rgba(244,63,94,0.3)] hover:brightness-110"
                  >
                    {downloadCompleted ? (
                      <CheckCircle2 className="h-4 w-4" />
                    ) : (
                      <Download className="h-4 w-4" />
                    )}
                    <span>
                      {downloadMutation.isPending
                        ? "Preparing APK..."
                        : downloadCompleted
                          ? "Download Started (Click to Retry)"
                          : `Download APK (${latestApk.version})`}
                    </span>
                  </Button>
                </div>

                <div className="flex items-start gap-2.5 rounded-xl border border-white/[0.08] bg-[#151519]/75 p-3.5 text-xs leading-5 text-[#A3A0A2]">
                  <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-[#FB7185]" />
                  <span>
                    Android 8.0+ required. Allow browser APK installation when prompted, then sign in with your PlacePrep account.
                  </span>
                </div>
              </div>
            ) : (
              <div className="mt-6 space-y-4">
                <p className="text-sm leading-6 text-[#A3A0A2]">
                  {latestApkQuery.isError
                    ? "Unable to load download details right now. Please try again or use the web app."
                    : "The Android app download isn't ready yet. You can use PlacePrep in your browser anytime."}
                </p>

                <div className="flex flex-wrap gap-3">
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => void latestApkQuery.refetch()}
                    className="h-10 gap-2 rounded-full border-white/[0.12] bg-[#151519] px-5 text-sm text-[#F3F0EF] hover:bg-[#1A1A20]"
                  >
                    <RefreshCw className="h-3.5 w-3.5" />
                    <span>Retry check</span>
                  </Button>
                  <Button
                    asChild
                    className="h-10 rounded-full bg-primary px-5 text-sm font-medium text-[#F3F0EF]"
                  >
                    <Link to="/auth?mode=register">Use Web App</Link>
                  </Button>
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
