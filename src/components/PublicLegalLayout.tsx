import { ArrowLeft } from "lucide-react";
import type { ReactNode } from "react";
import { Link } from "react-router-dom";

import PlacePrepLogo from "@/components/PlacePrepLogo";

interface PublicLegalLayoutProps {
  eyebrow: string;
  title: string;
  summary: string;
  lastUpdated?: string;
  children: ReactNode;
}

export default function PublicLegalLayout({
  eyebrow,
  title,
  summary,
  lastUpdated = "December 24, 2026",
  children,
}: PublicLegalLayoutProps) {
  return (
    <div className="min-h-screen bg-[#080809] text-[#F3F0EF]">
      <header className="sticky top-0 z-30 border-b border-white/[0.08] bg-[#080809]/90 backdrop-blur-md">
        <div className="mx-auto flex h-16 w-full max-w-5xl items-center justify-between px-5 sm:px-6">
          <Link to="/" className="flex items-center gap-2.5 text-[#F3F0EF]">
            <PlacePrepLogo compact />
            <span className="font-body text-sm font-semibold">PlacePrep</span>
          </Link>

          <nav aria-label="Legal navigation" className="flex items-center gap-5 text-xs text-[#A3A0A2]">
            <Link to="/privacy" className="transition-colors hover:text-[#F3F0EF]">
              Privacy
            </Link>
            <Link to="/terms" className="transition-colors hover:text-[#F3F0EF]">
              Terms
            </Link>
            <Link to="/support" className="transition-colors hover:text-[#F3F0EF]">
              Support
            </Link>
            <Link
              to="/"
              className="hidden items-center gap-1.5 rounded-full border border-white/[0.12] bg-[#151519] px-3.5 py-1.5 font-medium text-[#F3F0EF] transition-colors hover:bg-[#1C1C22] sm:inline-flex"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Home
            </Link>
          </nav>
        </div>
      </header>

      <main className="mx-auto w-full max-w-4xl px-5 py-14 sm:px-6 sm:py-20">
        <div className="border-b border-white/[0.08] pb-10">
          <p className="text-[11px] font-medium uppercase tracking-[0.22em] text-[#FB7185]">
            {eyebrow}
          </p>
          <h1 className="mt-4 font-heading text-4xl font-light tracking-[-0.02em] text-[#F3F0EF] sm:text-5xl">
            {title}
          </h1>
          <p className="mt-4 max-w-2xl text-sm leading-7 text-[#A3A0A2] sm:text-base">
            {summary}
          </p>
          <p className="mt-5 text-xs text-[#777478]">Last updated: {lastUpdated}</p>
        </div>

        <div className="mt-10 space-y-10 text-sm leading-7 text-[#D4D4D8] [&_h2]:font-body [&_h2]:text-lg [&_h2]:font-semibold [&_h2]:text-[#F3F0EF] [&_h2]:mb-3 [&_h3]:font-body [&_h3]:text-sm [&_h3]:font-semibold [&_h3]:text-[#F3F0EF] [&_h3]:mb-2 [&_ul]:mt-3 [&_ul]:list-disc [&_ul]:space-y-1.5 [&_ul]:pl-5 [&_li]:text-[#A3A0A2] [&_p]:text-[#A3A0A2] [&_a]:text-[#FB7185] [&_a]:underline [&_a]:underline-offset-4">
          {children}
        </div>
      </main>

      <footer className="border-t border-white/[0.08] bg-[#080809] py-8">
        <div className="mx-auto flex w-full max-w-5xl flex-col justify-between gap-4 px-5 text-xs text-[#777478] sm:flex-row sm:items-center sm:px-6">
          <p>&copy; {new Date().getFullYear()} PlacePrep. All rights reserved.</p>
          <div className="flex flex-wrap items-center gap-5">
            <Link to="/privacy" className="transition-colors hover:text-[#F3F0EF]">
              Privacy Policy
            </Link>
            <Link to="/terms" className="transition-colors hover:text-[#F3F0EF]">
              Terms of Service
            </Link>
            <Link to="/support" className="transition-colors hover:text-[#F3F0EF]">
              Support
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
}
