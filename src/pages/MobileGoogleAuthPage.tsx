import { useEffect, useMemo, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";

import CrimsonHorizonGlow from "@/components/CrimsonHorizonGlow";
import PlacePrepLogo from "@/components/PlacePrepLogo";
import { loginWithGoogle } from "@/lib/api";

export default function MobileGoogleAuthPage() {
  const [searchParams] = useSearchParams();
  const state = searchParams.get("state") || "";
  const [statusMessage, setStatusMessage] = useState("Select your Google account to continue.");
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isVerifying, setIsVerifying] = useState(false);
  const handledRef = useRef(false);

  const googleClientId = useMemo(
    () =>
      (import.meta.env.VITE_GOOGLE_CLIENT_ID as string) ||
      "142236988060-7stjhr2uo0nj92h94b5bds92t2qlqakp.apps.googleusercontent.com",
    [],
  );

  const returnToApp = (params: Record<string, string>) => {
    const query = new URLSearchParams(params);
    if (state) {
      query.set("state", state);
    }
    window.location.replace(`placeprep://oauth/callback?${query.toString()}`);
  };

  useEffect(() => {
    let active = true;
    const scriptId = "google-gsi-mobile-script";
    let script = document.getElementById(scriptId) as HTMLScriptElement | null;

    const initGoogle = () => {
      // @ts-expect-error Google GSI global
      if (!window.google?.accounts?.id || !active) {
        return;
      }

      // @ts-expect-error Google GSI global
      window.google.accounts.id.initialize({
        client_id: googleClientId,
        auto_select: false,
        cancel_on_tap_outside: false,
        callback: async (response: { credential?: string }) => {
          if (!response.credential || handledRef.current) {
            return;
          }
          handledRef.current = true;
          setIsVerifying(true);
          setErrorMessage(null);
          setStatusMessage("Signing in to PlacePrep...");

          try {
            const authResult = await loginWithGoogle(response.credential);
            returnToApp({ token: authResult.token });
          } catch (error) {
            handledRef.current = false;
            setIsVerifying(false);
            setStatusMessage("Select your Google account to continue.");
            setErrorMessage(
              error instanceof Error ? error.message : "Google sign-in failed. Please try again.",
            );
          }
        },
      });

      const buttonContainer = document.getElementById("mobile-google-signin-btn");
      if (buttonContainer) {
        buttonContainer.innerHTML = "";
        // @ts-expect-error Google GSI global
        window.google.accounts.id.renderButton(buttonContainer, {
          theme: "filled_black",
          size: "large",
          shape: "pill",
          text: "continue_with",
          width: 300,
        });
      }

      // Immediately open the native Chrome Google account picker sheet
      // @ts-expect-error Google GSI global
      window.google.accounts.id.prompt();
    };

    if (!script) {
      script = document.createElement("script");
      script.id = scriptId;
      script.src = "https://accounts.google.com/gsi/client";
      script.async = true;
      script.defer = true;
      script.onload = initGoogle;
      document.body.appendChild(script);
    } else {
      initGoogle();
    }

    return () => {
      active = false;
    };
  }, [googleClientId, state]);

  return (
    <div className="relative flex min-h-screen flex-col items-center justify-center overflow-hidden bg-[#080809] px-5 py-8 text-[#F3F0EF]">
      <CrimsonHorizonGlow variant="auth" />

      <div className="relative z-10 w-full max-w-sm rounded-3xl border border-white/[0.1] bg-[#101014]/95 p-6 text-center shadow-[0_24px_70px_rgba(0,0,0,0.65)]">
        <div className="flex justify-center">
          <PlacePrepLogo compact />
        </div>

        <h1 className="mt-4 font-heading text-2xl font-medium tracking-tight text-[#F3F0EF]">
          Google Sign-In
        </h1>
        <p className="mt-1.5 text-xs leading-5 text-[#A3A0A2]">{statusMessage}</p>

        {errorMessage && (
          <div className="mt-4 rounded-xl border border-rose-500/40 bg-rose-500/15 px-3.5 py-2.5 text-xs text-rose-100">
            {errorMessage}
          </div>
        )}

        <div className="mt-6 flex min-h-[48px] items-center justify-center">
          {isVerifying ? (
            <div className="inline-flex items-center gap-2.5 rounded-full border border-white/[0.12] bg-[#151519] px-5 py-2.5 text-xs font-medium text-[#F3F0EF]">
              <span className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-[#FB7185] border-t-transparent" />
              <span>Opening PlacePrep...</span>
            </div>
          ) : (
            <div id="mobile-google-signin-btn" className="flex justify-center" />
          )}
        </div>

        <button
          type="button"
          onClick={() => returnToApp({ error: "access_denied" })}
          disabled={isVerifying}
          className="mt-5 w-full rounded-full border border-white/[0.1] bg-[#151519] px-4 py-2.5 text-xs font-medium text-[#A3A0A2] transition hover:text-[#F3F0EF] disabled:opacity-50"
        >
          Back to PlacePrep
        </button>
      </div>
    </div>
  );
}
