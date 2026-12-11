import { ArrowRight, ShieldCheck, UserRound } from "lucide-react";

import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";

interface DemoRoleDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onSelectRole: (role: "user" | "admin") => void;
}

export default function DemoRoleDialog({
  open,
  onOpenChange,
  onSelectRole,
}: DemoRoleDialogProps) {
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[calc(100vw-2rem)] max-w-2xl rounded-2xl border border-white/[0.1] bg-[#101014] p-6 text-[#F3F0EF] shadow-[0_24px_70px_rgba(0,0,0,0.7)] sm:p-8">
        <DialogHeader className="text-left">
          <p className="text-[11px] font-medium uppercase tracking-[0.24em] text-[#FB7185]">
            Interactive Demo
          </p>
          <DialogTitle className="mt-1.5 font-body text-2xl font-semibold tracking-tight text-[#F3F0EF]">
            Choose a demo workspace
          </DialogTitle>
          <DialogDescription className="mt-1.5 text-sm leading-6 text-[#A3A0A2]">
            Explore PlacePrep locally with sample data. No account required, and your browser Back button brings you right back here.
          </DialogDescription>
        </DialogHeader>

        <div className="mt-2 grid gap-3.5 sm:grid-cols-2">
          <button
            type="button"
            onClick={() => onSelectRole("user")}
            className="group flex flex-col justify-between rounded-xl border border-white/[0.1] bg-[#151519] p-5 text-left transition-colors hover:border-[#FB7185]/45 hover:bg-[#191920] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <div>
              <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#FB7185]/30 bg-primary/15 text-[#FB7185]">
                <UserRound className="h-5 w-5" />
              </div>
              <h3 className="mt-4 font-body text-base font-semibold text-[#F3F0EF]">
                Student Demo
              </h3>
              <p className="mt-1.5 text-xs leading-5 text-[#A3A0A2]">
                Explore the student dashboard, personalized study plan, daily tasks, assessments, coding lab, and mentor chat.
              </p>
            </div>

            <div className="mt-5 inline-flex items-center gap-1.5 text-xs font-medium text-[#FB7185]">
              <span>Enter Student Demo</span>
              <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
            </div>
          </button>

          <button
            type="button"
            onClick={() => onSelectRole("admin")}
            className="group flex flex-col justify-between rounded-xl border border-white/[0.1] bg-[#151519] p-5 text-left transition-colors hover:border-[#FB7185]/45 hover:bg-[#191920] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary"
          >
            <div>
              <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#FB7185]/30 bg-primary/15 text-[#FB7185]">
                <ShieldCheck className="h-5 w-5" />
              </div>
              <h3 className="mt-4 font-body text-base font-semibold text-[#F3F0EF]">
                Admin Demo
              </h3>
              <p className="mt-1.5 text-xs leading-5 text-[#A3A0A2]">
                Preview cohort oversight, batch readiness, invite links, and student tracking alongside the full workspace.
              </p>
            </div>

            <div className="mt-5 inline-flex items-center gap-1.5 text-xs font-medium text-[#FB7185]">
              <span>Enter Admin Demo</span>
              <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
            </div>
          </button>
        </div>

        <DialogFooter className="mt-2">
          <Button
            type="button"
            variant="ghost"
            onClick={() => onOpenChange(false)}
            className="text-xs text-[#A3A0A2] hover:bg-white/[0.06] hover:text-[#F3F0EF]"
          >
            Cancel
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
