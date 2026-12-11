import { useEffect, useRef, useState } from "react";
import { motion } from "framer-motion";
import { useQuery } from "@tanstack/react-query";
import {
  ArrowRight,
  Eye,
  EyeOff,
  Flame,
  KeyRound,
  Lock,
  Mail,
  ShieldCheck,
  Sparkles,
  User,
  UserRound,
} from "lucide-react";
import { toast } from "sonner";

import { useQueryErrorLogger } from "@/hooks/use-query-error-logger";
import { fetchInvitePreview } from "@/lib/api";
import PlacePrepLogo from "@/components/PlacePrepLogo";
import CrimsonHorizonGlow from "@/components/CrimsonHorizonGlow";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

interface AuthPanelProps {
  onLogin: (payload: { identifier: string; password: string }) => Promise<unknown>;
  onLoginWithGoogle?: (credential: string) => Promise<unknown>;
  onRegister: (payload: {
    name: string;
    username?: string;
    email: string;
    password: string;
    inviteCode?: string;
    targetRole?: string;
    placementDate?: string;
    weakAreas?: string[];
  }) => Promise<unknown>;
  onEnterDemo: (role: "admin" | "user") => void;
  initialMode?: "login" | "register";
  initialInviteCode?: string;
}

function GoogleIcon({ className }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 24 24" width="18" height="18">
      <path
        fill="#4285F4"
        d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"
      />
      <path
        fill="#34A853"
        d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"
      />
      <path
        fill="#FBBC05"
        d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z"
      />
      <path
        fill="#EA4335"
        d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z"
      />
    </svg>
  );
}

function getErrorTitle(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback;
}

function getErrorDetail(error: unknown) {
  if (error instanceof Error && "detail" in error && typeof error.detail === "string") {
    return error.detail;
  }
  return undefined;
}

export default function AuthPanel({
  onLogin,
  onLoginWithGoogle,
  onRegister,
  onEnterDemo,
  initialMode = "login",
  initialInviteCode = "",
}: AuthPanelProps) {
  const [mode, setMode] = useState<"login" | "register">(initialMode);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [showLoginPassword, setShowLoginPassword] = useState(false);
  const [showRegisterPassword, setShowRegisterPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(true);

  const [loginForm, setLoginForm] = useState({
    identifier: "",
    password: "",
  });

  const [registerForm, setRegisterForm] = useState({
    name: "",
    username: "",
    email: "",
    password: "",
    inviteCode: initialInviteCode,
    targetRole: "Backend Engineer",
    placementDate: "",
    weakAreas: "Dynamic Programming, Operating Systems, System Design",
  });

  const invitePreviewQuery = useQuery({
    queryKey: ["invite-preview", registerForm.inviteCode.trim()],
    queryFn: () => fetchInvitePreview(registerForm.inviteCode.trim()),
    enabled: mode === "register" && registerForm.inviteCode.trim().length > 0,
    retry: false,
  });

  useQueryErrorLogger("AuthPanel:invite-preview", invitePreviewQuery.error);

  useEffect(() => {
    setMode(initialMode);
  }, [initialMode]);

  const googleClientId =
    (import.meta.env.VITE_GOOGLE_CLIENT_ID as string) ||
    "142236988060-7stjhr2uo0nj92h94b5bds92t2qlqakp.apps.googleusercontent.com";

  const [isGoogleRendered, setIsGoogleRendered] = useState(false);
  const googleLoginCallbackRef = useRef(onLoginWithGoogle);
  googleLoginCallbackRef.current = onLoginWithGoogle;

  useEffect(() => {
    let mounted = true;
    const scriptId = "google-gsi-script";
    let script = document.getElementById(scriptId) as HTMLScriptElement | null;

    const initGsi = () => {
      // @ts-expect-error Google GSI global
      if (window.google?.accounts?.id && mounted) {
        const gsiWindow = window as Window & { __placeprepGsiClientId?: string };
        if (gsiWindow.__placeprepGsiClientId !== googleClientId) {
          // @ts-expect-error Google GSI global
          window.google.accounts.id.initialize({
            client_id: googleClientId,
            callback: async (response: { credential?: string }) => {
              const handler = googleLoginCallbackRef.current;
              if (response.credential && handler) {
                setIsSubmitting(true);
                try {
                  await handler(response.credential);
                  toast.success("Signed in with Google.");
                } catch (error) {
                  toast.error(getErrorTitle(error, "Google sign-in failed."), {
                    description: getErrorDetail(error),
                  });
                } finally {
                  if (mounted) setIsSubmitting(false);
                }
              }
            },
          });
          gsiWindow.__placeprepGsiClientId = googleClientId;
        }

        const container = document.getElementById("google-signin-btn-container");
        if (container && mounted && !container.hasChildNodes()) {
          // @ts-expect-error Google GSI global
          window.google.accounts.id.renderButton(container, {
            theme: "filled_black",
            size: "large",
            shape: "pill",
            text: "signin_with",
            width: 320,
          });
          setIsGoogleRendered(true);
        } else if (container?.hasChildNodes()) {
          setIsGoogleRendered(true);
        }
      }
    };

    if (!script) {
      script = document.createElement("script");
      script.id = scriptId;
      script.src = "https://accounts.google.com/gsi/client";
      script.async = true;
      script.defer = true;
      script.onload = initGsi;
      document.body.appendChild(script);
    } else {
      initGsi();
    }

    return () => {
      mounted = false;
    };
  }, [googleClientId]);

  const handleGoogleButtonClick = () => {
    // @ts-expect-error Google GSI global
    if (window.google?.accounts?.id) {
      // @ts-expect-error Google GSI global
      window.google.accounts.id.prompt();
    } else {
      toast.error("Google Sign-In is initializing. Please retry in a moment.");
    }
  };

  async function handleLogin(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSubmitting(true);

    try {
      await onLogin({
        identifier: loginForm.identifier.trim(),
        password: loginForm.password,
      });
      toast.success("Signed in to workspace.");
    } catch (error) {
      toast.error(getErrorTitle(error, "Unable to sign in."), {
        description: getErrorDetail(error),
      });
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleRegister(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSubmitting(true);

    try {
      await onRegister({
        name: registerForm.name,
        username: registerForm.username || undefined,
        email: registerForm.email,
        password: registerForm.password,
        inviteCode: registerForm.inviteCode || undefined,
        targetRole: registerForm.targetRole || undefined,
        placementDate: registerForm.placementDate || undefined,
        weakAreas: registerForm.weakAreas
          .split(",")
          .map((item) => item.trim())
          .filter(Boolean),
      });
      toast.success("Account created and signed in.");
    } catch (error) {
      toast.error(getErrorTitle(error, "Unable to create account."), {
        description: getErrorDetail(error),
      });
    } finally {
      setIsSubmitting(false);
    }
  }

  const inviteCodeValue = registerForm.inviteCode.trim();
  const invitePreview = invitePreviewQuery.data;
  const inviteIsValid = Boolean(invitePreview?.valid);
  const inviteRoleLabel =
    invitePreview?.role === "observer"
      ? "Observer"
      : invitePreview?.role
        ? invitePreview.role[0].toUpperCase() + invitePreview.role.slice(1)
        : "";
  const registerDisabled =
    isSubmitting ||
    invitePreviewQuery.isFetching ||
    Boolean(inviteCodeValue && invitePreviewQuery.isError) ||
    Boolean(inviteCodeValue && invitePreviewQuery.isFetched && !inviteIsValid);

  return (
    <div className="relative min-h-screen w-full flex items-center justify-center px-4 pb-10 pt-24 sm:px-6 md:px-10 bg-[#080809] overflow-x-hidden">
      {/* Shared animated crimson horizon arc matching Welcome page */}
      <CrimsonHorizonGlow variant="auth" />

      {/* Main Reference B Art-Directed Card */}
      <motion.div
        initial={{ opacity: 0, y: 14 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
        className="relative z-10 w-full max-w-md"
      >
        <div className="tactile-card-editorial p-6 sm:p-8">
          {/* Centered PlacePrep Emblem */}
          <div className="flex flex-col items-center text-center">
            <div className="relative mb-4 flex h-16 w-16 items-center justify-center rounded-[1.5rem] border border-white/10 bg-gradient-to-b from-white/[0.06] to-transparent p-1 shadow-[0_12px_30px_rgba(0,0,0,0.6),inset_0_1px_0_rgba(255,255,255,0.2)]">
              <div className="flex h-full w-full items-center justify-center rounded-[1.25rem] bg-gradient-to-b from-card to-background shadow-[inset_0_2px_4px_rgba(0,0,0,0.6)]">
                <PlacePrepLogo compact className="h-9 w-9 text-primary drop-shadow-[0_2px_8px_hsl(var(--primary)/0.6)]" />
              </div>
              <div className="absolute -inset-0.5 rounded-[1.6rem] border border-primary/20 pointer-events-none" />
            </div>

            {/* Confident Welcome Typography */}
            <h1 className="font-heading text-3xl sm:text-4xl font-medium tracking-tight text-foreground">
              {mode === "login" ? "Welcome Back" : "Create Workspace"}
            </h1>
            <p className="mt-1 text-xs sm:text-sm text-muted-foreground font-sans">
              {mode === "login" ? "Sign in to continue your preparation streak" : "Deploy your personalized placement roadmap"}
            </p>
          </div>

          {/* Mode Switcher Segmented Capsule */}
          <div className="mt-5 flex justify-center">
            <div className="tactile-capsule-tray w-full max-w-xs justify-center" role="tablist" aria-label="Authentication mode">
              <button
                type="button"
                role="tab"
                aria-selected={mode === "login"}
                onClick={() => setMode("login")}
                className={`tactile-capsule-item flex-1 text-center py-2 ${
                  mode === "login" ? "tactile-capsule-item-active text-foreground font-semibold" : ""
                }`}
              >
                Sign in
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={mode === "register"}
                onClick={() => setMode("register")}
                className={`tactile-capsule-item flex-1 text-center py-2 ${
                  mode === "register" ? "tactile-capsule-item-active text-foreground font-semibold" : ""
                }`}
              >
                Register
              </button>
            </div>
          </div>

          {/* Form Area — immediate synchronized fade without exit-delay flicker */}
          <div className="mt-5">
            {mode === "login" ? (
              <motion.form
                key="login-form"
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                transition={{ duration: 0.16, ease: "easeOut" }}
                onSubmit={handleLogin}
                className="space-y-3.5"
              >
                  {/* Username/Email Pill Input */}
                  <div className="space-y-1.5">
                    <div className="tactile-cushion-input">
                      <Mail className="h-4 w-4 shrink-0 text-muted-foreground/70 mr-3" />
                      <input
                        type="text"
                        value={loginForm.identifier}
                        onChange={(e) =>
                          setLoginForm((curr) => ({ ...curr, identifier: e.target.value }))
                        }
                        placeholder="Username or Email"
                        className="w-full bg-transparent text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                        required
                      />
                    </div>
                  </div>

                  {/* Password Pill Input */}
                  <div className="space-y-1.5">
                    <div className="tactile-cushion-input">
                      <Lock className="h-4 w-4 shrink-0 text-muted-foreground/70 mr-3" />
                      <input
                        type={showLoginPassword ? "text" : "password"}
                        value={loginForm.password}
                        onChange={(e) =>
                          setLoginForm((curr) => ({ ...curr, password: e.target.value }))
                        }
                        placeholder="Password"
                        className="w-full bg-transparent text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                        required
                      />
                      <button
                        type="button"
                        onClick={() => setShowLoginPassword((p) => !p)}
                        className="text-muted-foreground/60 hover:text-foreground transition p-1"
                        aria-label={showLoginPassword ? "Hide password" : "Show password"}
                      >
                        {showLoginPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                      </button>
                    </div>
                  </div>

                  {/* Remember Me & Demo Shortcuts */}
                  <div className="flex items-center justify-between text-xs pt-1 px-1 text-muted-foreground">
                    <label className="flex items-center gap-2 cursor-pointer select-none">
                      <input
                        type="checkbox"
                        checked={rememberMe}
                        onChange={(e) => setRememberMe(e.target.checked)}
                        className="rounded border-border/80 bg-background/80 text-primary accent-primary h-3.5 w-3.5"
                      />
                      <span>Remember Me</span>
                    </label>

                    <button
                      type="button"
                      onClick={() => onEnterDemo("user")}
                      className="text-primary/90 hover:text-primary transition font-medium"
                    >
                      Instant Demo Mode
                    </button>
                  </div>

                  {/* Primary Bold Pill Action with Circular Badge (Reference B) */}
                  <button
                    type="submit"
                    disabled={isSubmitting}
                    className="tactile-btn-primary w-full h-12 justify-between px-6 text-sm font-semibold tracking-wide mt-2"
                  >
                    <span>{isSubmitting ? "Signing in..." : "Login to Workspace"}</span>
                    <div className="flex h-7 w-7 items-center justify-center rounded-full bg-white/20 shadow-[inset_0_1px_0_rgba(255,255,255,0.3)]">
                      <ArrowRight className="h-4 w-4 text-white" />
                    </div>
                  </button>
                </motion.form>
              ) : (
                <motion.form
                  key="register-form"
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  transition={{ duration: 0.16, ease: "easeOut" }}
                  onSubmit={handleRegister}
                  className="space-y-3"
                >
                  {/* Full Name */}
                  <div className="tactile-cushion-input">
                    <User className="h-4 w-4 shrink-0 text-muted-foreground/70 mr-3" />
                    <input
                      type="text"
                      value={registerForm.name}
                      onChange={(e) =>
                        setRegisterForm((curr) => ({ ...curr, name: e.target.value }))
                      }
                      placeholder="Full Name"
                      className="w-full bg-transparent text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                      required
                    />
                  </div>

                  {/* Email & Handle Grid */}
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="tactile-cushion-input">
                      <Mail className="h-4 w-4 shrink-0 text-muted-foreground/70 mr-2.5" />
                      <input
                        type="email"
                        value={registerForm.email}
                        onChange={(e) =>
                          setRegisterForm((curr) => ({ ...curr, email: e.target.value }))
                        }
                        placeholder="Email Address"
                        className="w-full bg-transparent text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                        required
                      />
                    </div>
                    <div className="tactile-cushion-input">
                      <span className="text-muted-foreground/70 mr-2 text-xs font-mono">@</span>
                      <input
                        type="text"
                        value={registerForm.username}
                        onChange={(e) =>
                          setRegisterForm((curr) => ({ ...curr, username: e.target.value }))
                        }
                        placeholder="handle"
                        className="w-full bg-transparent text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                        minLength={3}
                        maxLength={60}
                      />
                    </div>
                  </div>

                  {/* Password */}
                  <div className="tactile-cushion-input">
                    <Lock className="h-4 w-4 shrink-0 text-muted-foreground/70 mr-3" />
                    <input
                      type={showRegisterPassword ? "text" : "password"}
                      value={registerForm.password}
                      onChange={(e) =>
                        setRegisterForm((curr) => ({ ...curr, password: e.target.value }))
                      }
                      placeholder="Password (min 8 characters)"
                      className="w-full bg-transparent text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                      required
                    />
                    <button
                      type="button"
                      onClick={() => setShowRegisterPassword((p) => !p)}
                      className="text-muted-foreground/60 hover:text-foreground transition p-1"
                      aria-label={showRegisterPassword ? "Hide password" : "Show password"}
                    >
                      {showRegisterPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                    </button>
                  </div>

                  {/* Target Role & Date */}
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="tactile-cushion-input">
                      <input
                        type="text"
                        value={registerForm.targetRole}
                        onChange={(e) =>
                          setRegisterForm((curr) => ({ ...curr, targetRole: e.target.value }))
                        }
                        placeholder="Target Role (e.g. SDE-1)"
                        className="w-full bg-transparent text-xs sm:text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                      />
                    </div>
                    <div className="tactile-cushion-input">
                      <input
                        type="date"
                        value={registerForm.placementDate}
                        onChange={(e) =>
                          setRegisterForm((curr) => ({ ...curr, placementDate: e.target.value }))
                        }
                        className="w-full bg-transparent text-xs sm:text-sm text-foreground focus:outline-none"
                      />
                    </div>
                  </div>

                  {/* Optional Invite code */}
                  <div className="tactile-cushion-input">
                    <KeyRound className="h-4 w-4 shrink-0 text-muted-foreground/70 mr-3" />
                    <input
                      type="text"
                      value={registerForm.inviteCode}
                      onChange={(e) =>
                        setRegisterForm((curr) => ({ ...curr, inviteCode: e.target.value }))
                      }
                      placeholder="College / Invite code (optional)"
                      className="w-full bg-transparent text-sm text-foreground placeholder:text-muted-foreground/60 focus:outline-none"
                    />
                  </div>

                  {invitePreview && (
                    <div className="rounded-xl border border-border/70 bg-black/40 p-3 text-xs text-muted-foreground">
                      <p className={invitePreview.valid ? "text-foreground font-medium" : "text-destructive"}>
                        {invitePreview.message}
                      </p>
                      {invitePreview.valid && (
                        <p className="text-[11px] text-muted-foreground mt-0.5">
                          Role: {inviteRoleLabel}
                        </p>
                      )}
                    </div>
                  )}

                  {/* Register Action */}
                  <button
                    type="submit"
                    disabled={registerDisabled}
                    className="tactile-btn-primary w-full h-12 justify-between px-6 text-sm font-semibold tracking-wide mt-2"
                  >
                    <span>{isSubmitting ? "Deploying..." : "Create Account"}</span>
                    <div className="flex h-7 w-7 items-center justify-center rounded-full bg-white/20 shadow-[inset_0_1px_0_rgba(255,255,255,0.3)]">
                      <ArrowRight className="h-4 w-4 text-white" />
                    </div>
                  </button>
                </motion.form>
              )}
          </div>

          {/* Divider */}
          <div className="my-5 flex items-center gap-3">
            <div className="h-px flex-1 bg-white/[0.08]" />
            <span className="text-[10px] font-semibold uppercase tracking-[0.25em] text-muted-foreground">
              or continue with
            </span>
            <div className="h-px flex-1 bg-white/[0.08]" />
          </div>

          {/* Secondary Auth Methods */}
          <div className="flex flex-col gap-2.5">
            <div className="flex min-h-[44px] w-full items-center justify-center">
              <div
                id="google-signin-btn-container"
                className={isGoogleRendered ? "flex w-full justify-center" : "hidden"}
              />
              {!isGoogleRendered && (
                <button
                  type="button"
                  onClick={handleGoogleButtonClick}
                  disabled={isSubmitting}
                  className="tactile-btn-secondary w-full h-11 text-xs gap-2.5 font-medium"
                >
                  <GoogleIcon className="h-4 w-4" />
                  <span>Google Account</span>
                </button>
              )}
            </div>

            {/* Quick Demo Buttons */}
            <div className="grid grid-cols-2 gap-2.5 pt-0.5">
              <button
                type="button"
                disabled={isSubmitting}
                onClick={() => onEnterDemo("user")}
                className="tactile-btn-secondary h-10 whitespace-nowrap !px-3 text-xs gap-1.5"
              >
                <UserRound className="h-3.5 w-3.5 shrink-0 text-primary" />
                <span>Student Demo</span>
              </button>
              <button
                type="button"
                disabled={isSubmitting}
                onClick={() => onEnterDemo("admin")}
                className="tactile-btn-secondary h-10 whitespace-nowrap !px-3 text-xs gap-1.5"
              >
                <ShieldCheck className="h-3.5 w-3.5 shrink-0 text-primary" />
                <span>Admin Demo</span>
              </button>
            </div>
          </div>

          {/* Footer Metadata */}
          <div className="mt-6 pt-4 border-t border-border/40 text-center">
            <p className="text-[10px] uppercase tracking-[0.25em] text-muted-foreground font-mono">
              CALIBRATE • EXECUTE • PLACE • GROW TOGETHER
            </p>
          </div>
        </div>
      </motion.div>
    </div>
  );
}
