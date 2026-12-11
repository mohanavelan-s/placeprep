import { useId } from "react";
import { motion, useReducedMotion } from "framer-motion";

interface CrimsonHorizonGlowProps {
  variant?: "hero" | "section" | "auth";
  className?: string;
}

export default function CrimsonHorizonGlow({
  variant = "section",
  className = "",
}: CrimsonHorizonGlowProps) {
  const uid = useId().replace(/:/g, "");
  const shouldReduceMotion = useReducedMotion();

  if (variant === "hero") {
    return (
      <div
        aria-hidden="true"
        className={`pointer-events-none absolute inset-0 overflow-hidden ${className}`}
      >
        {/* Warm atmospheric coral-crimson bloom matching reference */}
        <motion.div
          animate={
            shouldReduceMotion
              ? undefined
              : { opacity: [0.82, 1, 0.82], scale: [1, 1.025, 1] }
          }
          transition={{ duration: 9, repeat: Infinity, ease: "easeInOut" }}
          className="absolute inset-0 bg-[radial-gradient(ellipse_62%_56%_at_70%_56%,rgba(225,29,72,0.28),rgba(190,24,58,0.12)_48%,transparent_74%),radial-gradient(circle_at_16%_24%,rgba(225,29,72,0.08),transparent_42%)]"
        />

        <motion.svg
          viewBox="0 0 1440 440"
          preserveAspectRatio="none"
          animate={shouldReduceMotion ? undefined : { y: [0, -4, 0] }}
          transition={{ duration: 10, repeat: Infinity, ease: "easeInOut" }}
          className="absolute bottom-0 left-0 right-0 h-[270px] w-full sm:h-[330px] lg:h-[380px]"
        >
          <defs>
            <filter id={`hero-bloom-${uid}`} x="-10%" y="-30%" width="120%" height="160%">
              <feGaussianBlur stdDeviation="8" />
            </filter>
            <linearGradient id={`hero-rim-1-${uid}`} x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="rgba(225,29,72,0)" />
              <stop offset="22%" stopColor="rgba(244,63,94,0.45)" />
              <stop offset="56%" stopColor="rgba(253,164,175,0.95)" />
              <stop offset="76%" stopColor="rgba(251,113,133,0.9)" />
              <stop offset="94%" stopColor="rgba(225,29,72,0.32)" />
              <stop offset="100%" stopColor="rgba(225,29,72,0)" />
            </linearGradient>
            <linearGradient id={`hero-rim-2-${uid}`} x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="rgba(225,29,72,0)" />
              <stop offset="44%" stopColor="rgba(244,63,94,0.35)" />
              <stop offset="72%" stopColor="rgba(251,113,133,0.85)" />
              <stop offset="96%" stopColor="rgba(225,29,72,0.25)" />
              <stop offset="100%" stopColor="rgba(225,29,72,0)" />
            </linearGradient>
            <radialGradient id={`hero-fill-${uid}`} cx="66%" cy="100%" r="76%">
              <stop offset="0%" stopColor="rgba(244,63,94,0.42)" />
              <stop offset="38%" stopColor="rgba(190,24,58,0.2)" />
              <stop offset="75%" stopColor="rgba(120,14,32,0.06)" />
              <stop offset="100%" stopColor="rgba(8,8,9,0)" />
            </radialGradient>
          </defs>

          {/* Secondary planetary rim curving behind the right-side showcase */}
          <path
            d="M 280 440 Q 860 15 1450 220"
            fill="none"
            stroke={`url(#hero-rim-2-${uid})`}
            strokeWidth="8"
            filter={`url(#hero-bloom-${uid})`}
            opacity="0.7"
          />
          <path
            d="M 280 440 Q 860 15 1450 220"
            fill="none"
            stroke={`url(#hero-rim-2-${uid})`}
            strokeWidth="2"
          />

          {/* Primary sweeping foreground horizon arc */}
          <path
            d="M -60 440 Q 740 135 1500 440 L 1500 440 L -60 440 Z"
            fill={`url(#hero-fill-${uid})`}
          />
          <path
            d="M -60 440 Q 740 135 1500 440"
            fill="none"
            stroke={`url(#hero-rim-1-${uid})`}
            strokeWidth="12"
            filter={`url(#hero-bloom-${uid})`}
            opacity="0.85"
          />
          <path
            d="M -60 440 Q 740 135 1500 440"
            fill="none"
            stroke={`url(#hero-rim-1-${uid})`}
            strokeWidth="2.5"
          />
        </motion.svg>
      </div>
    );
  }

  if (variant === "auth") {
    return (
      <div
        aria-hidden="true"
        className={`pointer-events-none absolute inset-0 overflow-hidden ${className}`}
      >
        <motion.div
          animate={
            shouldReduceMotion
              ? undefined
              : { opacity: [0.75, 0.98, 0.75], scale: [1, 1.03, 1] }
          }
          transition={{ duration: 9, repeat: Infinity, ease: "easeInOut" }}
          className="absolute inset-0 bg-[radial-gradient(ellipse_64%_46%_at_50%_72%,rgba(225,29,72,0.24),rgba(160,18,46,0.1)_48%,transparent_76%),radial-gradient(circle_at_50%_18%,rgba(225,29,72,0.09),transparent_48%)]"
        />

        <motion.svg
          viewBox="0 0 1440 360"
          preserveAspectRatio="none"
          animate={shouldReduceMotion ? undefined : { y: [0, -5, 0] }}
          transition={{ duration: 11, repeat: Infinity, ease: "easeInOut" }}
          className="absolute bottom-0 left-0 right-0 h-[220px] w-full sm:h-[260px]"
        >
          <defs>
            <filter id={`auth-bloom-${uid}`} x="-10%" y="-30%" width="120%" height="160%">
              <feGaussianBlur stdDeviation="8" />
            </filter>
            <linearGradient id={`auth-rim-${uid}`} x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="rgba(225,29,72,0)" />
              <stop offset="22%" stopColor="rgba(244,63,94,0.45)" />
              <stop offset="50%" stopColor="rgba(253,164,175,0.92)" />
              <stop offset="78%" stopColor="rgba(244,63,94,0.45)" />
              <stop offset="100%" stopColor="rgba(225,29,72,0)" />
            </linearGradient>
            <radialGradient id={`auth-fill-${uid}`} cx="50%" cy="100%" r="72%">
              <stop offset="0%" stopColor="rgba(244,63,94,0.34)" />
              <stop offset="45%" stopColor="rgba(165,20,48,0.14)" />
              <stop offset="100%" stopColor="rgba(8,8,9,0)" />
            </radialGradient>
          </defs>
          <path
            d="M -60 360 Q 720 80 1500 360 L 1500 360 L -60 360 Z"
            fill={`url(#auth-fill-${uid})`}
          />
          <path
            d="M -60 360 Q 720 80 1500 360"
            fill="none"
            stroke={`url(#auth-rim-${uid})`}
            strokeWidth="10"
            filter={`url(#auth-bloom-${uid})`}
            opacity="0.8"
          />
          <path
            d="M -60 360 Q 720 80 1500 360"
            fill="none"
            stroke={`url(#auth-rim-${uid})`}
            strokeWidth="2"
          />
        </motion.svg>
      </div>
    );
  }

  // variant === "section": continuous subtle horizon arc tying lower sections together
  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none absolute inset-x-0 bottom-0 h-56 overflow-hidden ${className}`}
    >
      <motion.svg
        viewBox="0 0 1440 220"
        preserveAspectRatio="none"
        animate={shouldReduceMotion ? undefined : { opacity: [0.65, 0.92, 0.65] }}
        transition={{ duration: 8, repeat: Infinity, ease: "easeInOut" }}
        className="h-full w-full"
      >
        <defs>
          <filter id={`sec-bloom-${uid}`} x="-10%" y="-40%" width="120%" height="180%">
            <feGaussianBlur stdDeviation="7" />
          </filter>
          <linearGradient id={`sec-rim-${uid}`} x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="rgba(225,29,72,0)" />
            <stop offset="28%" stopColor="rgba(244,63,94,0.35)" />
            <stop offset="50%" stopColor="rgba(251,113,133,0.85)" />
            <stop offset="72%" stopColor="rgba(244,63,94,0.35)" />
            <stop offset="100%" stopColor="rgba(225,29,72,0)" />
          </linearGradient>
          <radialGradient id={`sec-fill-${uid}`} cx="50%" cy="100%" r="70%">
            <stop offset="0%" stopColor="rgba(244,63,94,0.22)" />
            <stop offset="55%" stopColor="rgba(139,0,0,0.08)" />
            <stop offset="100%" stopColor="rgba(8,8,9,0)" />
          </radialGradient>
        </defs>
        <path
          d="M -60 220 Q 720 65 1500 220 L 1500 220 L -60 220 Z"
          fill={`url(#sec-fill-${uid})`}
        />
        <path
          d="M -60 220 Q 720 65 1500 220"
          fill="none"
          stroke={`url(#sec-rim-${uid})`}
          strokeWidth="8"
          filter={`url(#sec-bloom-${uid})`}
          opacity="0.7"
        />
        <path
          d="M -60 220 Q 720 65 1500 220"
          fill="none"
          stroke={`url(#sec-rim-${uid})`}
          strokeWidth="1.75"
        />
      </motion.svg>
    </div>
  );
}
