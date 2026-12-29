import { useCallback, useEffect, useRef, useState } from "react";
import type { InterviewPresenceMetrics } from "@/lib/api";

export interface LivePresenceSnapshot {
  cameraActive: boolean;
  status: "off" | "starting" | "tracking" | "basic" | "denied" | "error";
  statusMessage: string;
  sampleCount: number;
  eyeContactPct: number;
  postureStabilityPct: number;
  gazeAwayCount: number;
  headTiltWarnings: number;
  nodCount: number;
  dominantCue: string;
  /** Normalized face X (-1 left .. +1 right) for robot gaze tracking */
  faceOffsetX: number;
}

const INITIAL_SNAPSHOT: LivePresenceSnapshot = {
  cameraActive: false,
  status: "off",
  statusMessage: "Camera off — visual tracking disabled (answer & speech scored only).",
  sampleCount: 0,
  eyeContactPct: 0,
  postureStabilityPct: 0,
  gazeAwayCount: 0,
  headTiltWarnings: 0,
  nodCount: 0,
  dominantCue: "Camera off",
  faceOffsetX: 0,
};

interface Landmark {
  x: number;
  y: number;
  z?: number;
}

interface LandmarkerResult {
  faceLandmarks?: Landmark[][];
  landmarks?: Landmark[][];
}

interface VisionLandmarker {
  detectForVideo?: (video: HTMLVideoElement, timestampMs: number) => LandmarkerResult;
  close?: () => void;
}

export function usePresenceTracker() {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const rafRef = useRef<number | null>(null);
  const faceLandmarkerRef = useRef<VisionLandmarker | null>(null);
  const poseLandmarkerRef = useRef<VisionLandmarker | null>(null);
  const lastSampleAtRef = useRef(0);

  // Rolling counters for the current answer turn
  const statsRef = useRef({
    samples: 0,
    eyeAligned: 0,
    postureAligned: 0,
    gazeAwayStreak: 0,
    gazeAwayEvents: 0,
    tiltWarnings: 0,
    nods: 0,
    lastNoseY: 0,
    nodDirection: 0,
  });

  const [snapshot, setSnapshot] = useState<LivePresenceSnapshot>(INITIAL_SNAPSHOT);

  const stopTracking = useCallback(() => {
    if (rafRef.current !== null) {
      cancelAnimationFrame(rafRef.current);
      rafRef.current = null;
    }
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    if (videoRef.current) {
      videoRef.current.srcObject = null;
    }
    try {
      faceLandmarkerRef.current?.close?.();
      poseLandmarkerRef.current?.close?.();
    } catch {
      // ignore close errors
    }
    faceLandmarkerRef.current = null;
    poseLandmarkerRef.current = null;
    setSnapshot(INITIAL_SNAPSHOT);
  }, []);

  const resetTurnStats = useCallback(() => {
    statsRef.current = {
      samples: 0,
      eyeAligned: 0,
      postureAligned: 0,
      gazeAwayStreak: 0,
      gazeAwayEvents: 0,
      tiltWarnings: 0,
      nods: 0,
      lastNoseY: 0,
      nodDirection: 0,
    };
    setSnapshot((prev) => ({
      ...prev,
      sampleCount: 0,
      eyeContactPct: 0,
      postureStabilityPct: 0,
      gazeAwayCount: 0,
      headTiltWarnings: 0,
      nodCount: 0,
    }));
  }, []);

  const getTurnMetrics = useCallback((): InterviewPresenceMetrics | null => {
    const s = statsRef.current;
    if (!streamRef.current || s.samples < 5) {
      return null;
    }
    return {
      cameraActive: true,
      sampleCount: s.samples,
      eyeContactPct: Math.round((s.eyeAligned / s.samples) * 1000) / 10,
      postureStabilityPct: Math.round((s.postureAligned / s.samples) * 1000) / 10,
      gazeAwayCount: s.gazeAwayEvents,
      headTiltWarnings: s.tiltWarnings,
      nodCount: s.nods,
      dominantCue: snapshot.dominantCue,
    };
  }, [snapshot.dominantCue]);

  const startLoop = useCallback((hasLandmarkers: boolean) => {
    const tick = (ts: number) => {
      const video = videoRef.current;
      if (!streamRef.current || !video) return;

      // Sample at ~5-6 fps to stay lightweight on mobile & laptop CPUs
      if (ts - lastSampleAtRef.current >= 180 && video.readyState >= 2) {
        lastSampleAtRef.current = ts;

        if (hasLandmarkers && faceLandmarkerRef.current?.detectForVideo) {
          try {
            const faceRes = faceLandmarkerRef.current.detectForVideo(video, ts);
            const face = faceRes?.faceLandmarks?.[0];
            const s = statsRef.current;

            if (face && face.length > 263) {
              const nose = face[1];
              const leftEye = face[33];
              const rightEye = face[263];
              const leftCheek = face[234];
              const rightCheek = face[454];

              // Head yaw proxy: nose horizontal position between cheeks (0.5 = centered toward camera)
              const cheekSpan = Math.max(0.05, Math.abs(rightCheek.x - leftCheek.x));
              const noseRatioX = (nose.x - leftCheek.x) / cheekSpan;
              const yawCentered = Math.abs(noseRatioX - 0.5) < 0.16;

              // Head roll / tilt proxy from eye line
              const eyeTilt = Math.abs(leftEye.y - rightEye.y);
              const isTilted = eyeTilt > 0.055;

              // Centered face offset (-1..+1, mirrored for selfie camera)
              const faceOffsetX = Math.max(-1, Math.min(1, (0.5 - nose.x) * 2.5));

              // Detect subtle nodding from vertical oscillation of nose
              if (s.lastNoseY > 0) {
                const dy = nose.y - s.lastNoseY;
                if (Math.abs(dy) > 0.012) {
                  const dir = dy > 0 ? 1 : -1;
                  if (s.nodDirection !== 0 && dir !== s.nodDirection) {
                    s.nods += 1;
                  }
                  s.nodDirection = dir;
                }
              }
              s.lastNoseY = nose.y;

              // Optional shoulder alignment from PoseLandmarker
              let shouldersLevel = !isTilted && Math.abs(nose.x - 0.5) < 0.24;
              if (poseLandmarkerRef.current?.detectForVideo) {
                const poseRes = poseLandmarkerRef.current.detectForVideo(video, ts);
                const pose = poseRes?.landmarks?.[0];
                if (pose && pose.length > 12) {
                  const leftSh = pose[11];
                  const rightSh = pose[12];
                  const shoulderDiff = Math.abs(leftSh.y - rightSh.y);
                  const shoulderMidX = (leftSh.x + rightSh.x) / 2;
                  shouldersLevel = shoulderDiff < 0.055 && Math.abs(shoulderMidX - 0.5) < 0.22;
                }
              }

              s.samples += 1;
              if (yawCentered && Math.abs(nose.x - 0.5) < 0.26) {
                s.eyeAligned += 1;
                s.gazeAwayStreak = 0;
              } else {
                s.gazeAwayStreak += 1;
                if (s.gazeAwayStreak === 6) {
                  s.gazeAwayEvents += 1;
                }
              }
              if (shouldersLevel) {
                s.postureAligned += 1;
              }
              if (isTilted) {
                s.tiltWarnings += 1;
              }

              const cue = !yawCentered
                ? "Looking away"
                : isTilted
                  ? "Head tilted"
                  : !shouldersLevel
                    ? "Off-center posture"
                    : "Aligned & steady";

              setSnapshot({
                cameraActive: true,
                status: "tracking",
                statusMessage: "Local eye-alignment & posture tracking active (video stays on device).",
                sampleCount: s.samples,
                eyeContactPct: Math.round((s.eyeAligned / s.samples) * 100),
                postureStabilityPct: Math.round((s.postureAligned / s.samples) * 100),
                gazeAwayCount: s.gazeAwayEvents,
                headTiltWarnings: s.tiltWarnings,
                nodCount: s.nods,
                dominantCue: cue,
                faceOffsetX,
              });
            } else {
              setSnapshot((prev) => ({
                ...prev,
                dominantCue: "Face out of frame",
              }));
            }
          } catch {
            // keep loop alive across transient frame errors
          }
        }
      }

      rafRef.current = requestAnimationFrame(tick);
    };
    rafRef.current = requestAnimationFrame(tick);
  }, []);

  const startTracking = useCallback(async () => {
    if (!navigator.mediaDevices?.getUserMedia) {
      setSnapshot({
        ...INITIAL_SNAPSHOT,
        status: "error",
        statusMessage: "Camera API unavailable in this browser. Grading uses your answer & speech only.",
      });
      return;
    }

    setSnapshot({
      ...INITIAL_SNAPSHOT,
      status: "starting",
      statusMessage: "Requesting webcam permission & loading local landmark models...",
    });

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: "user", width: { ideal: 320 }, height: { ideal: 240 } },
        audio: false,
      });
      streamRef.current = stream;
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
        await videoRef.current.play().catch(() => {});
      }
      resetTurnStats();

      // Load MediaPipe Tasks Vision lazily from jsDelivr CDN (no initial bundle bloat)
      let loaded = false;
      try {
        const visionUrl = "https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/vision_bundle.mjs";
        const vision = await import(/* @vite-ignore */ visionUrl);
        const fileset = await vision.FilesetResolver.forVisionTasks(
          "https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/wasm"
        );
        faceLandmarkerRef.current = await vision.FaceLandmarker.createFromOptions(fileset, {
          baseOptions: {
            modelAssetPath:
              "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task",
          },
          runningMode: "VIDEO",
          numFaces: 1,
        });
        try {
          poseLandmarkerRef.current = await vision.PoseLandmarker.createFromOptions(fileset, {
            baseOptions: {
              modelAssetPath:
                "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task",
            },
            runningMode: "VIDEO",
            numPoses: 1,
          });
        } catch {
          // Pose model is optional; face landmarks alone still drive yaw/tilt/eye-alignment
        }
        loaded = true;
      } catch {
        loaded = false;
      }

      if (loaded) {
        setSnapshot((prev) => ({
          ...prev,
          cameraActive: true,
          status: "tracking",
          statusMessage: "Local eye-alignment & posture tracking active (video stays on device).",
          dominantCue: "Aligning...",
        }));
      } else {
        setSnapshot((prev) => ({
          ...prev,
          cameraActive: true,
          status: "basic",
          statusMessage: "Camera preview active, but landmark models could not load offline; presence score won't be fabricated.",
          dominantCue: "Preview only",
        }));
      }

      startLoop(loaded);
    } catch (err) {
      const denied = err instanceof DOMException && err.name === "NotAllowedError";
      setSnapshot({
        ...INITIAL_SNAPSHOT,
        status: denied ? "denied" : "error",
        statusMessage: denied
          ? "Camera permission denied. Grading continues strictly on your answer & speech."
          : "Could not start webcam. Grading continues strictly on your answer & speech.",
      });
    }
  }, [resetTurnStats, startLoop]);

  useEffect(() => stopTracking, [stopTracking]);

  return {
    videoRef,
    snapshot,
    startTracking,
    stopTracking,
    resetTurnStats,
    getTurnMetrics,
  };
}
