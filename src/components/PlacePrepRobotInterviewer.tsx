import { motion, useReducedMotion } from "framer-motion";

export type RobotActionState =
  | "idle"
  | "greeting"
  | "talking"
  | "listening"
  | "nodding"
  | "thinking"
  | "encouraging"
  | "probing";

interface PlacePrepRobotInterviewerProps {
  state: RobotActionState;
  /** Normalized horizontal gaze target (-1 left .. +1 right) to subtly follow the candidate */
  gazeOffsetX?: number;
  /** Optional status caption displayed beneath the robot */
  caption?: string;
  /** Optional live cue label such as "Speaking", "Listening & nodding", "Evaluating" */
  stateLabel?: string;
}

const STATE_LABELS: Record<RobotActionState, string> = {
  idle: "Ready for session",
  greeting: "Welcome — let's begin",
  talking: "Speaking prompt",
  listening: "Listening attentively",
  nodding: "Acknowledging",
  thinking: "Evaluating response",
  encouraging: "Strong signal",
  probing: "Follow-up probe",
};

export default function PlacePrepRobotInterviewer({
  state,
  gazeOffsetX = 0,
  caption,
  stateLabel,
}: PlacePrepRobotInterviewerProps) {
  const prefersReduced = useReducedMotion();
  const clampedGazeX = Math.max(-1, Math.min(1, gazeOffsetX)) * 5;

  const headAnim = prefersReduced
    ? { y: 0, rotate: 0 }
    : state === "talking"
      ? { y: [0, -3, 0, -2, 0], rotate: [-1.5, 1.5, -1, 1, -1.5] }
      : state === "nodding"
        ? { y: [0, 8, -2, 7, 0], rotate: [0, 1.5, 0, 1.5, 0] }
        : state === "listening"
          ? { y: [0, 2, 0], rotate: [0, -1, 0, 1, 0] }
          : state === "thinking"
            ? { y: -2, rotate: [0, -7, -5, -7] }
            : state === "encouraging"
              ? { y: [0, 9, -2, 8, 0], rotate: [-2, 2, 0] }
              : state === "probing"
                ? { y: 2, rotate: 4 }
                : state === "greeting"
                  ? { y: [0, -4, 0], rotate: [0, -4, 4, 0] }
                  : { y: [0, -4, 0], rotate: 0 };

  const headTransition =
    state === "nodding" || state === "encouraging"
      ? { duration: 1.05, repeat: Infinity, repeatDelay: 1.2, ease: "easeInOut" as const }
      : state === "talking"
        ? { duration: 0.9, repeat: Infinity, ease: "easeInOut" as const }
        : state === "thinking"
          ? { duration: 2.2, repeat: Infinity, ease: "easeInOut" as const }
          : { duration: 3.4, repeat: Infinity, ease: "easeInOut" as const };

  const rightArmAnim = prefersReduced
    ? { rotate: 0 }
    : state === "greeting"
      ? { rotate: [-18, -52, -22, -52, -18] }
      : state === "talking"
        ? { rotate: [0, -14, -4, -18, 0] }
        : state === "encouraging"
          ? { rotate: [0, -24, -10, -24, 0] }
          : state === "thinking"
            ? { rotate: -34 }
            : { rotate: [0, -4, 0] };

  const leftArmAnim = prefersReduced
    ? { rotate: 0 }
    : state === "talking"
      ? { rotate: [0, 10, 2, 12, 0] }
      : state === "probing"
        ? { rotate: 18 }
        : { rotate: [0, 3, 0] };

  const torsoAnim = prefersReduced
    ? { y: 0, scale: 1 }
    : state === "listening" || state === "probing"
      ? { y: 2, scale: 1.02 }
      : state === "encouraging"
        ? { y: [0, -4, 0], scale: [1, 1.025, 1] }
        : { y: [0, -3, 0], scale: 1 };

  const activeBars = state === "talking" ? 7 : state === "listening" ? 5 : 3;

  return (
    <div className="relative flex flex-col items-center justify-center overflow-hidden rounded-2xl border border-white/[0.08] bg-[#09090B] px-4 py-6">
      {/* Restrained crimson ambient rim illumination */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-0"
        style={{
          background:
            "radial-gradient(circle at 50% 34%, rgba(225,29,72,0.16), transparent 56%), radial-gradient(circle at 50% 100%, rgba(225,29,72,0.08), transparent 45%)",
        }}
      />

      {/* Live state pill */}
      <div className="relative z-10 mb-3 inline-flex items-center gap-2 rounded-full border border-white/10 bg-[#121215]/90 px-3 py-1 text-[11px] font-mono uppercase tracking-[0.14em] text-[#F3EBDD]">
        <span
          className={`h-2 w-2 rounded-full ${
            state === "talking" || state === "greeting"
              ? "bg-primary animate-pulse"
              : state === "encouraging"
                ? "bg-emerald-400"
                : state === "thinking" || state === "probing"
                  ? "bg-amber-400 animate-pulse"
                  : "bg-primary/70"
          }`}
        />
        <span>{stateLabel || STATE_LABELS[state]}</span>
      </div>

      {/* Articulated PlacePrep Robot SVG Rig */}
      <motion.svg
        viewBox="0 0 280 280"
        className="relative z-10 h-56 w-56 sm:h-64 sm:w-64 select-none"
        role="img"
        aria-label={`PlacePrep AI Interviewer Robot (${STATE_LABELS[state]})`}
      >
        <defs>
          <linearGradient id="ppShell" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#1E1E24" />
            <stop offset="55%" stopColor="#121216" />
            <stop offset="100%" stopColor="#09090B" />
          </linearGradient>
          <linearGradient id="ppCrimson" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#FB7185" />
            <stop offset="45%" stopColor="#E11D48" />
            <stop offset="100%" stopColor="#9F1239" />
          </linearGradient>
          <linearGradient id="ppVisor" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#09090D" />
            <stop offset="100%" stopColor="#181216" />
          </linearGradient>
          <filter id="ppGlow" x="-40%" y="-40%" width="180%" height="180%">
            <feGaussianBlur stdDeviation="3.5" result="blur" />
            <feMerge>
              <feMergeNode in="blur" />
              <feMergeNode in="SourceGraphic" />
            </feMerge>
          </filter>
        </defs>

        {/* Subtle floor shadow */}
        <ellipse cx="140" cy="258" rx="68" ry="10" fill="rgba(225,29,72,0.14)" />

        {/* Torso + Arms Group */}
        <motion.g animate={torsoAnim} transition={{ duration: 2.8, repeat: Infinity, ease: "easeInOut" }} style={{ transformOrigin: "140px 210px" }}>
          {/* Left Arm */}
          <motion.g animate={leftArmAnim} transition={{ duration: 1.4, repeat: Infinity, ease: "easeInOut" }} style={{ transformOrigin: "82px 176px" }}>
            <circle cx="80" cy="178" r="11" fill="#1A1A20" stroke="rgba(255,255,255,0.14)" strokeWidth="1.5" />
            <rect x="64" y="182" width="22" height="44" rx="11" fill="url(#ppShell)" stroke="rgba(255,255,255,0.12)" strokeWidth="1.5" />
            <circle cx="75" cy="226" r="9" fill="#1A1A20" stroke="#E11D48" strokeWidth="1.5" strokeOpacity="0.55" />
          </motion.g>

          {/* Right Arm (waves / gestures) */}
          <motion.g
            animate={rightArmAnim}
            transition={{ duration: state === "greeting" ? 1.1 : 1.3, repeat: Infinity, ease: "easeInOut" }}
            style={{ transformOrigin: "198px 176px" }}
          >
            <circle cx="200" cy="178" r="11" fill="#1A1A20" stroke="rgba(255,255,255,0.14)" strokeWidth="1.5" />
            <rect x="194" y="182" width="22" height="44" rx="11" fill="url(#ppShell)" stroke="rgba(255,255,255,0.12)" strokeWidth="1.5" />
            <circle cx="205" cy="226" r="9" fill="#1A1A20" stroke="#E11D48" strokeWidth="1.5" strokeOpacity="0.55" />
          </motion.g>

          {/* Neck */}
          <rect x="128" y="148" width="24" height="18" rx="6" fill="#1A1A20" stroke="rgba(255,255,255,0.12)" strokeWidth="1.2" />

          {/* Main Obsidian Torso */}
          <rect x="86" y="164" width="108" height="72" rx="26" fill="url(#ppShell)" stroke="rgba(255,255,255,0.14)" strokeWidth="1.6" />
          {/* Crimson Shoulder Trim */}
          <path d="M98 176 H182" stroke="#E11D48" strokeWidth="1.5" strokeOpacity="0.45" strokeLinecap="round" />

          {/* Chest Reactor Core */}
          <motion.circle
            cx="140"
            cy="200"
            r="14"
            fill="#09090B"
            stroke="#E11D48"
            strokeWidth="2"
            animate={
              prefersReduced
                ? { opacity: 1 }
                : state === "talking" || state === "thinking"
                  ? { opacity: [0.65, 1, 0.65], scale: [0.96, 1.06, 0.96] }
                  : { opacity: [0.75, 1, 0.75] }
            }
            transition={{ duration: state === "talking" ? 0.6 : 2.2, repeat: Infinity }}
            style={{ transformOrigin: "140px 200px" }}
            filter="url(#ppGlow)"
          />
          <circle cx="140" cy="200" r="6" fill="url(#ppCrimson)" />
        </motion.g>

        {/* Articulated Head Group (nods, tilts, tracks gaze) */}
        <motion.g
          animate={headAnim}
          transition={headTransition}
          style={{ transformOrigin: "140px 142px" }}
        >
          {/* Antenna */}
          <line x1="140" y1="30" x2="140" y2="52" stroke="rgba(255,255,255,0.22)" strokeWidth="2.5" strokeLinecap="round" />
          <motion.circle
            cx="140"
            cy="26"
            r="6"
            fill="url(#ppCrimson)"
            filter="url(#ppGlow)"
            animate={
              prefersReduced
                ? { opacity: 1 }
                : state === "thinking"
                  ? { opacity: [0.35, 1, 0.35] }
                  : { opacity: [0.75, 1, 0.75] }
            }
            transition={{ duration: state === "thinking" ? 0.75 : 2.1, repeat: Infinity }}
          />

          {/* Side Ear Sensors */}
          <rect x="64" y="88" width="12" height="32" rx="6" fill="#1A1A20" stroke="#E11D48" strokeWidth="1.4" strokeOpacity="0.55" />
          <rect x="204" y="88" width="12" height="32" rx="6" fill="#1A1A20" stroke="#E11D48" strokeWidth="1.4" strokeOpacity="0.55" />

          {/* Main Head Chassis */}
          <rect
            x="76"
            y="50"
            width="128"
            height="100"
            rx="34"
            fill="url(#ppShell)"
            stroke="rgba(255,255,255,0.16)"
            strokeWidth="1.8"
          />

          {/* Forehead PlacePrep 'P' Crest Badge */}
          <rect
            x="124"
            y="56"
            width="32"
            height="24"
            rx="8"
            fill="url(#ppCrimson)"
            filter="url(#ppGlow)"
          />
          <text
            x="140"
            y="74"
            textAnchor="middle"
            fill="#F3EBDD"
            fontFamily="Inter, system-ui, sans-serif"
            fontSize="16"
            fontWeight="800"
          >
            P
          </text>

          {/* Dark Gloss Visor */}
          <rect
            x="92"
            y="88"
            width="96"
            height="48"
            rx="18"
            fill="url(#ppVisor)"
            stroke="rgba(225,29,72,0.4)"
            strokeWidth="1.3"
          />

          {/* Eyes (follow candidate gazeOffsetX + natural blink) */}
          <motion.g
            animate={{ x: clampedGazeX }}
            transition={{ type: "spring", stiffness: 220, damping: 24 }}
          >
            {/* Left Eye */}
            <motion.rect
              x="108"
              y="101"
              width="22"
              height={state === "encouraging" ? 7 : 10}
              rx="5"
              fill="#F3EBDD"
              filter="url(#ppGlow)"
              animate={
                prefersReduced
                  ? { scaleY: 1 }
                  : { scaleY: [1, 1, 0.1, 1, 1] }
              }
              transition={{ duration: 4.2, repeat: Infinity, times: [0, 0.88, 0.93, 0.97, 1] }}
              style={{ transformOrigin: "119px 106px" }}
            />
            {/* Right Eye */}
            <motion.rect
              x="150"
              y="101"
              width="22"
              height={state === "encouraging" ? 7 : 10}
              rx="5"
              fill="#F3EBDD"
              filter="url(#ppGlow)"
              animate={
                prefersReduced
                  ? { scaleY: 1 }
                  : { scaleY: [1, 1, 0.1, 1, 1] }
              }
              transition={{ duration: 4.2, repeat: Infinity, times: [0, 0.88, 0.93, 0.97, 1] }}
              style={{ transformOrigin: "161px 106px" }}
            />
          </motion.g>

          {/* Reactive Lip-Sync Voice Waveform Mouth */}
          <g transform="translate(116, 122)">
            {Array.from({ length: 7 }).map((_, i) => {
              const barCenter = i >= Math.floor((7 - activeBars) / 2) && i < Math.ceil((7 + activeBars) / 2);
              const targetH =
                state === "talking" && !prefersReduced
                  ? [2, 8 + (i % 3) * 2.5, 3, 9 - (i % 2) * 3, 2]
                  : state === "listening" && barCenter && !prefersReduced
                    ? [2, 5, 2]
                    : [2];
              return (
                <motion.rect
                  key={i}
                  x={i * 7}
                  y={-1}
                  width="4"
                  rx="2"
                  fill={state === "encouraging" ? "#34D399" : "#E11D48"}
                  animate={{ height: targetH, y: targetH.map((h) => 4 - h / 2) }}
                  transition={{
                    duration: state === "talking" ? 0.36 + (i % 3) * 0.1 : 1.4,
                    repeat: Infinity,
                    delay: i * 0.05,
                    ease: "easeInOut",
                  }}
                />
              );
            })}
          </g>
        </motion.g>
      </motion.svg>

      {caption && (
        <p className="relative z-10 mt-2 max-w-md text-center text-xs leading-5 text-zinc-400">
          {caption}
        </p>
      )}
    </div>
  );
}
