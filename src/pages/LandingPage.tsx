import { useState } from "react";
import { motion, useReducedMotion, type Variants } from "framer-motion";
import {
  ArrowRight,
  Compass,
  GraduationCap,
  Play,
  ShieldCheck,
} from "lucide-react";
import { Link, useNavigate } from "react-router-dom";

import CrimsonHorizonGlow from "@/components/CrimsonHorizonGlow";
import HowItWorksDialog from "@/components/HowItWorksDialog";
import PlacePrepLogo from "@/components/PlacePrepLogo";
import AndroidDownloadSection from "@/components/landing/AndroidDownloadSection";
import DemoRoleDialog from "@/components/landing/DemoRoleDialog";
import HeroSystemShowcase from "@/components/landing/HeroSystemShowcase";
import LandingNavbar from "@/components/landing/LandingNavbar";
import ProductShowcase from "@/components/landing/ProductShowcase";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/context/AuthContext";

const heroTrustIndicators = [
  { icon: ShieldCheck, label: "Private by default" },
  { icon: Compass, label: "Structured roadmap" },
  { icon: GraduationCap, label: "Built for students" },
];

export default function LandingPage() {
  const { isAuthenticated, isDemoMode, enterDemoMode } = useAuth();
  const navigate = useNavigate();
  const [howItWorksOpen, setHowItWorksOpen] = useState(false);
  const [demoDialogOpen, setDemoDialogOpen] = useState(false);
  const shouldReduceMotion = useReducedMotion();
  const hasLiveAccountSession = isAuthenticated && !isDemoMode;

  const handleOpenDemoPicker = () => {
    setDemoDialogOpen(true);
  };

  const handleSelectDemoRole = (role: "user" | "admin") => {
    setDemoDialogOpen(false);
    enterDemoMode(role);
    navigate("/dashboard");
  };

  const fadeUp: Variants = {
    hidden: shouldReduceMotion ? { opacity: 1, y: 0 } : { opacity: 0, y: 14 },
    visible: {
      opacity: 1,
      y: 0,
      transition: {
        duration: shouldReduceMotion ? 0 : 0.5,
        ease: [0.22, 1, 0.36, 1],
      },
    },
  };

  const staggerGroup: Variants = {
    hidden: {},
    visible: {
      transition: {
        staggerChildren: shouldReduceMotion ? 0 : 0.07,
      },
    },
  };

  return (
    <div className="min-h-screen bg-[#080809] text-[#F3F0EF] selection:bg-primary/30 selection:text-[#F3F0EF]">
      <LandingNavbar
        isAuthenticated={hasLiveAccountSession}
        onOpenHowItWorks={() => setHowItWorksOpen(true)}
        onExploreDemo={handleOpenDemoPicker}
      />

      <main>
        {/* Hero — Two-column Product Announcement with Glowing Crimson Horizon Arc */}
        <section className="relative overflow-hidden">
          <CrimsonHorizonGlow variant="hero" />

          <div className="relative z-10 mx-auto grid w-full max-w-7xl items-center gap-10 px-5 pb-14 pt-12 sm:px-6 sm:pt-14 lg:grid-cols-[0.92fr_1.08fr] lg:gap-12 lg:px-10 lg:pb-16 lg:pt-16">
            <motion.div
              initial={shouldReduceMotion ? false : "hidden"}
              animate="visible"
              variants={staggerGroup}
              className="min-w-0 w-full max-w-xl"
            >
              <motion.h1
                variants={fadeUp}
                className="font-body text-4xl font-semibold leading-[1.06] tracking-[-0.03em] text-[#F3F0EF] sm:text-5xl lg:text-[3.75rem]"
              >
                The placement prep platform that{" "}
                <span className="text-[#FB7185]">actually works.</span>
              </motion.h1>

              <motion.p
                variants={fadeUp}
                className="mt-5 max-w-lg text-base leading-7 text-[#A3A0A2]"
              >
                A focused command center for your placement journey — plan your roadmap, practice coding and SQL, check your readiness, and track every day in one place.
              </motion.p>

              <motion.div
                variants={fadeUp}
                className="mt-8 flex flex-col gap-3 sm:flex-row sm:items-center"
              >
                <Button
                  asChild
                  size="lg"
                  className="h-11 gap-2 rounded-full bg-gradient-to-b from-[#E11D48] to-[#BE123C] px-7 text-sm font-medium text-[#F3F0EF] shadow-[0_12px_32px_rgba(244,63,94,0.34)] transition-all hover:brightness-110"
                >
                  <Link to={hasLiveAccountSession ? "/dashboard" : "/auth?mode=register"}>
                    <span>{hasLiveAccountSession ? "Open Workspace" : "Get Started Free"}</span>
                    <ArrowRight className="h-4 w-4" />
                  </Link>
                </Button>

                <Button
                  type="button"
                  size="lg"
                  variant="outline"
                  onClick={handleOpenDemoPicker}
                  className="h-11 gap-2.5 rounded-full border-white/[0.14] bg-[#101014]/90 px-6 text-sm font-medium text-[#F3F0EF] hover:border-white/[0.24] hover:bg-[#151519] hover:text-[#F3F0EF]"
                >
                  <Play className="h-3.5 w-3.5 text-[#FB7185]" />
                  <span>Explore Demo</span>
                </Button>
              </motion.div>

              <motion.div
                variants={fadeUp}
                className="mt-8 flex flex-wrap items-center gap-x-6 gap-y-2.5 pt-1"
              >
                {heroTrustIndicators.map((indicator) => {
                  const Icon = indicator.icon;
                  return (
                    <div
                      key={indicator.label}
                      className="inline-flex items-center gap-2 text-xs text-[#A3A0A2]"
                    >
                      <Icon className="h-3.5 w-3.5 text-[#A3A0A2]" />
                      <span>{indicator.label}</span>
                    </div>
                  );
                })}
              </motion.div>
            </motion.div>

            <motion.div
              initial={shouldReduceMotion ? false : { opacity: 0, y: 18 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: shouldReduceMotion ? 0 : 0.6, ease: [0.22, 1, 0.36, 1], delay: 0.08 }}
              className="min-w-0 w-full"
            >
              <HeroSystemShowcase />
            </motion.div>
          </div>
        </section>

        {/* Capabilities strip + Interactive workflow walkthrough */}
        <ProductShowcase />

        {/* Real Android APK release metadata & download flow */}
        <AndroidDownloadSection />

        {/* Closing CTA with matching luminous horizon arc */}
        <section className="relative overflow-hidden border-t border-white/[0.08] bg-[#0B0B0E] py-20 lg:py-24">
          <CrimsonHorizonGlow variant="section" />

          <div className="relative z-10 mx-auto w-full max-w-5xl px-5 sm:px-6 lg:px-10">
            <div className="relative overflow-hidden rounded-3xl border border-white/[0.09] bg-[#101014]/95 px-6 py-14 text-center shadow-[0_24px_70px_rgba(0,0,0,0.5)] sm:px-12">
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_top,rgba(244,63,94,0.16),transparent_50%)]"
              />
              <div className="relative">
                <p className="text-[11px] font-medium uppercase tracking-[0.28em] text-[#A3A0A2]">
                  Start your preparation system
                </p>
                <h2 className="mx-auto mt-4 max-w-2xl font-body text-3xl font-semibold leading-tight tracking-[-0.025em] text-[#F3F0EF] sm:text-4xl">
                  Your next opportunity deserves disciplined preparation.
                </h2>
                <p className="mx-auto mt-4 max-w-xl text-sm leading-6 text-[#A3A0A2] sm:text-base">
                  Create a private workspace in seconds, or open the interactive demo to explore the workflow before signing up.
                </p>
                <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row">
                  <Button
                    asChild
                    size="lg"
                    className="h-12 gap-2 rounded-full bg-gradient-to-b from-[#E11D48] to-[#BE123C] px-8 text-sm font-medium text-[#F3F0EF] shadow-[0_14px_36px_rgba(244,63,94,0.3)] hover:brightness-110"
                  >
                    <Link to={hasLiveAccountSession ? "/dashboard" : "/auth?mode=register"}>
                      <span>{hasLiveAccountSession ? "Go to Dashboard" : "Get Started Free"}</span>
                      <ArrowRight className="h-4 w-4" />
                    </Link>
                  </Button>
                  {!hasLiveAccountSession && (
                    <Button
                      asChild
                      size="lg"
                      variant="outline"
                      className="h-12 rounded-full border-white/[0.12] bg-[#151519] px-7 text-sm font-medium text-[#F3F0EF] hover:bg-[#1A1A20]"
                    >
                      <Link to="/auth?mode=login">Sign in</Link>
                    </Button>
                  )}
                </div>
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* Minimal Professional Footer */}
      <footer className="border-t border-white/[0.08] bg-[#080809] py-12">
        <div className="mx-auto flex w-full max-w-7xl flex-col gap-8 px-5 sm:px-6 lg:flex-row lg:items-center lg:justify-between lg:px-10">
          <div>
            <div className="flex items-center gap-2.5">
              <PlacePrepLogo compact />
              <span className="font-body text-sm font-semibold text-[#F3F0EF]">PlacePrep</span>
            </div>
            <p className="mt-2 max-w-sm text-xs leading-5 text-[#777478]">
              Structured placement preparation across web and Android.
            </p>
          </div>

          <nav
            aria-label="Footer navigation"
            className="flex flex-wrap items-center gap-x-6 gap-y-2 text-xs text-[#A3A0A2]"
          >
            <a href="#capabilities" className="transition-colors hover:text-[#F3F0EF]">
              Features
            </a>
            <a href="#product-showcase" className="transition-colors hover:text-[#F3F0EF]">
              Product
            </a>
            <a href="#android-app" className="transition-colors hover:text-[#F3F0EF]">
              Android APK
            </a>
            <button
              type="button"
              onClick={() => setHowItWorksOpen(true)}
              className="transition-colors hover:text-[#F3F0EF]"
            >
              How it works
            </button>
            <Link to="/auth?mode=login" className="transition-colors hover:text-[#F3F0EF]">
              Sign in
            </Link>
            <Link to="/auth?mode=register" className="transition-colors hover:text-[#F3F0EF]">
              Get Started
            </Link>
            <Link to="/privacy" className="transition-colors hover:text-[#F3F0EF]">
              Privacy
            </Link>
            <Link to="/terms" className="transition-colors hover:text-[#F3F0EF]">
              Terms
            </Link>
            <Link to="/support" className="transition-colors hover:text-[#F3F0EF]">
              Support
            </Link>
          </nav>
        </div>

        <div className="mx-auto mt-8 flex w-full max-w-7xl flex-col justify-between gap-2 border-t border-white/[0.06] px-5 pt-6 text-xs text-[#777478] sm:flex-row sm:px-6 lg:px-10">
          <p>&copy; {new Date().getFullYear()} PlacePrep. All rights reserved.</p>
          <p>Private placement preparation command center.</p>
        </div>
      </footer>

      <HowItWorksDialog
        open={howItWorksOpen}
        onOpenChange={setHowItWorksOpen}
        onEnterDemo={handleOpenDemoPicker}
      />

      <DemoRoleDialog
        open={demoDialogOpen}
        onOpenChange={setDemoDialogOpen}
        onSelectRole={handleSelectDemoRole}
      />
    </div>
  );
}
