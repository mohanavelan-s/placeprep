import { useState } from "react";
import { ChevronDown, Menu, Smartphone } from "lucide-react";
import { Link } from "react-router-dom";

import PlacePrepLogo from "@/components/PlacePrepLogo";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Sheet, SheetContent, SheetTitle } from "@/components/ui/sheet";

interface LandingNavbarProps {
  isAuthenticated: boolean;
  onOpenHowItWorks: () => void;
  onExploreDemo: () => void;
}

function scrollToSection(sectionId: string) {
  const el = document.getElementById(sectionId);
  if (el) {
    el.scrollIntoView({ behavior: "smooth", block: "start" });
  }
}

export default function LandingNavbar({
  isAuthenticated,
  onOpenHowItWorks,
  onExploreDemo,
}: LandingNavbarProps) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const handleMobileJump = (sectionId: string) => {
    setMobileMenuOpen(false);
    setTimeout(() => scrollToSection(sectionId), 120);
  };

  return (
    <header className="sticky top-0 z-40 border-b border-white/[0.08] bg-[#080809]/85 backdrop-blur-md">
      <div className="mx-auto flex w-full max-w-7xl items-center justify-between gap-4 px-5 py-3 sm:px-6 lg:px-10">
        <Link
          to="/welcome"
          onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })}
          className="inline-flex items-center gap-2.5 rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          aria-label="PlacePrep home"
        >
          <PlacePrepLogo compact />
          <span className="font-body text-base font-semibold tracking-tight text-[#F3F0EF]">
            PlacePrep
          </span>
        </Link>

        <nav className="hidden items-center gap-7 whitespace-nowrap lg:flex" aria-label="Primary navigation">
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <button
                type="button"
                className="inline-flex items-center gap-1 rounded-md px-1.5 py-1 text-sm font-medium text-[#A3A0A2] transition-colors hover:text-[#F3F0EF] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                <span>Product</span>
                <ChevronDown className="h-3.5 w-3.5 opacity-75" />
              </button>
            </DropdownMenuTrigger>
            <DropdownMenuContent
              align="center"
              className="w-56 border-white/[0.09] bg-[#101014] p-1.5 text-[#F3F0EF]"
            >
              <DropdownMenuItem
                onClick={() => scrollToSection("product-showcase")}
                className="cursor-pointer rounded-md px-3 py-2 text-sm text-[#F3F0EF] focus:bg-[#151519] focus:text-[#F3F0EF]"
              >
                System Walkthrough
              </DropdownMenuItem>
              <DropdownMenuItem
                onClick={() => scrollToSection("capabilities")}
                className="cursor-pointer rounded-md px-3 py-2 text-sm text-[#F3F0EF] focus:bg-[#151519] focus:text-[#F3F0EF]"
              >
                Core Capabilities
              </DropdownMenuItem>
              <DropdownMenuItem
                onClick={onExploreDemo}
                className="cursor-pointer rounded-md px-3 py-2 text-sm text-[#F3F0EF] focus:bg-[#151519] focus:text-[#F3F0EF]"
              >
                Interactive Demo Mode
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>

          <a
            href="#capabilities"
            onClick={(e) => {
              e.preventDefault();
              scrollToSection("capabilities");
            }}
            className="rounded-md px-1.5 py-1 text-sm font-medium text-[#A3A0A2] transition-colors hover:text-[#F3F0EF] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            Features
          </a>

          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <button
                type="button"
                className="inline-flex items-center gap-1 rounded-md px-1.5 py-1 text-sm font-medium text-[#A3A0A2] transition-colors hover:text-[#F3F0EF] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
              >
                <span>Resources</span>
                <ChevronDown className="h-3.5 w-3.5 opacity-75" />
              </button>
            </DropdownMenuTrigger>
            <DropdownMenuContent
              align="center"
              className="w-56 border-white/[0.09] bg-[#101014] p-1.5 text-[#F3F0EF]"
            >
              <DropdownMenuItem
                onClick={() => scrollToSection("android-app")}
                className="cursor-pointer rounded-md px-3 py-2 text-sm text-[#F3F0EF] focus:bg-[#151519] focus:text-[#F3F0EF]"
              >
                Android App (APK)
              </DropdownMenuItem>
              <DropdownMenuItem
                onClick={onOpenHowItWorks}
                className="cursor-pointer rounded-md px-3 py-2 text-sm text-[#F3F0EF] focus:bg-[#151519] focus:text-[#F3F0EF]"
              >
                How PlacePrep Works
              </DropdownMenuItem>
              <DropdownMenuItem
                onClick={() => scrollToSection("product-showcase")}
                className="cursor-pointer rounded-md px-3 py-2 text-sm text-[#F3F0EF] focus:bg-[#151519] focus:text-[#F3F0EF]"
              >
                MCP &amp; Practice Engine
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>

          <a
            href="#android-app"
            onClick={(e) => {
              e.preventDefault();
              scrollToSection("android-app");
            }}
            className="inline-flex items-center gap-1.5 rounded-md px-1.5 py-1 text-sm font-medium text-[#A3A0A2] transition-colors hover:text-[#F3F0EF] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <Smartphone className="h-3.5 w-3.5 text-primary/90" />
            <span>Android APK</span>
          </a>
        </nav>

        <div className="hidden items-center gap-2.5 whitespace-nowrap lg:flex">
          {isAuthenticated ? (
            <Button
              asChild
              className="h-9 rounded-full bg-primary px-5 text-sm font-medium text-[#F3F0EF] shadow-[0_8px_24px_rgba(220,38,56,0.24)] transition-all hover:bg-primary/90"
            >
              <Link to="/dashboard">Open Workspace</Link>
            </Button>
          ) : (
            <>
              <Button
                asChild
                variant="outline"
                className="h-9 rounded-full border-white/[0.12] bg-[#101014] px-4 text-sm font-medium text-[#F3F0EF] hover:border-white/[0.2] hover:bg-[#151519] hover:text-[#F3F0EF]"
              >
                <Link to="/auth?mode=login">Sign in</Link>
              </Button>
              <Button
                asChild
                className="h-9 rounded-full bg-primary px-5 text-sm font-medium text-[#F3F0EF] shadow-[0_8px_24px_rgba(220,38,56,0.28)] transition-all hover:bg-primary/90"
              >
                <Link to="/auth?mode=register">Get Started</Link>
              </Button>
            </>
          )}
        </div>

        <button
          type="button"
          onClick={() => setMobileMenuOpen(true)}
          aria-label="Open navigation menu"
          className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-white/[0.09] bg-[#101014] text-[#F3F0EF] transition-colors hover:bg-[#151519] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary lg:hidden"
        >
          <Menu className="h-5 w-5" />
        </button>
      </div>

      <Sheet open={mobileMenuOpen} onOpenChange={setMobileMenuOpen}>
        <SheetContent
          side="right"
          className="w-[86vw] max-w-sm border-l border-white/[0.09] bg-[#080809] p-6 text-[#F3F0EF]"
        >
          <SheetTitle className="flex items-center gap-2.5 text-left font-body text-base font-semibold text-[#F3F0EF]">
            <PlacePrepLogo compact />
            <span>PlacePrep</span>
          </SheetTitle>

          <nav className="mt-8 flex flex-col gap-1.5" aria-label="Mobile navigation">
            <button
              type="button"
              onClick={() => handleMobileJump("product-showcase")}
              className="flex w-full items-center justify-between rounded-lg px-3 py-3 text-left text-sm font-medium text-[#F3F0EF] transition-colors hover:bg-[#101014]"
            >
              <span>Product Walkthrough</span>
            </button>
            <button
              type="button"
              onClick={() => handleMobileJump("capabilities")}
              className="flex w-full items-center justify-between rounded-lg px-3 py-3 text-left text-sm font-medium text-[#F3F0EF] transition-colors hover:bg-[#101014]"
            >
              <span>Features &amp; Capabilities</span>
            </button>
            <button
              type="button"
              onClick={() => handleMobileJump("android-app")}
              className="flex w-full items-center justify-between rounded-lg px-3 py-3 text-left text-sm font-medium text-[#F3F0EF] transition-colors hover:bg-[#101014]"
            >
              <span>Android App (APK)</span>
            </button>
            <button
              type="button"
              onClick={() => {
                setMobileMenuOpen(false);
                onOpenHowItWorks();
              }}
              className="flex w-full items-center justify-between rounded-lg px-3 py-3 text-left text-sm font-medium text-[#F3F0EF] transition-colors hover:bg-[#101014]"
            >
              <span>How it works</span>
            </button>
          </nav>

          <div className="mt-8 flex flex-col gap-3 border-t border-white/[0.09] pt-6">
            {isAuthenticated ? (
              <Button
                asChild
                className="h-11 w-full rounded-full bg-primary text-sm font-medium text-[#F3F0EF]"
              >
                <Link to="/dashboard" onClick={() => setMobileMenuOpen(false)}>
                  Open Workspace
                </Link>
              </Button>
            ) : (
              <>
                <Button
                  asChild
                  variant="outline"
                  className="h-11 w-full rounded-full border-white/[0.12] bg-[#101014] text-sm font-medium text-[#F3F0EF]"
                >
                  <Link to="/auth?mode=login" onClick={() => setMobileMenuOpen(false)}>
                    Sign in
                  </Link>
                </Button>
                <Button
                  asChild
                  className="h-11 w-full rounded-full bg-primary text-sm font-medium text-[#F3F0EF]"
                >
                  <Link to="/auth?mode=register" onClick={() => setMobileMenuOpen(false)}>
                    Get Started
                  </Link>
                </Button>
              </>
            )}
          </div>
        </SheetContent>
      </Sheet>
    </header>
  );
}
