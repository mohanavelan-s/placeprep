import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";

import AuthPanel from "@/components/AuthPanel";
import { fetchProfile, persistSession } from "@/lib/api";
import { activateDemoMode, DEMO_SESSION_TOKEN, isDemoModeEnabled } from "@/lib/demo-mode";

function createMemoryStorage(): Storage {
  const store = new Map<string, string>();
  return {
    get length() {
      return store.size;
    },
    clear() {
      store.clear();
    },
    getItem(key: string) {
      return store.get(key) ?? null;
    },
    key(index: number) {
      return Array.from(store.keys())[index] ?? null;
    },
    removeItem(key: string) {
      store.delete(key);
    },
    setItem(key: string, value: string) {
      store.set(key, String(value));
    },
  };
}

describe("Auth & Demo session stability", () => {
  beforeEach(() => {
    const memoryStorage = createMemoryStorage();
    Object.defineProperty(window, "localStorage", {
      value: memoryStorage,
      configurable: true,
    });
    Object.defineProperty(globalThis, "localStorage", {
      value: memoryStorage,
      configurable: true,
    });
  });

  it("preserves demo mode when persisting DEMO_SESSION_TOKEN and resolves /auth/me locally", async () => {
    const demoSession = activateDemoMode("user");
    expect(isDemoModeEnabled()).toBe(true);

    persistSession(demoSession);

    expect(isDemoModeEnabled()).toBe(true);
    expect(window.localStorage.getItem("placeprep.token")).toBe(DEMO_SESSION_TOKEN);

    const profile = await fetchProfile();
    expect(profile.email).toBe(demoSession.user.email);
  });

  it("clears demo mode when persisting a real backend JWT session", () => {
    const demoSession = activateDemoMode("user");
    expect(isDemoModeEnabled()).toBe(true);

    persistSession({
      token: "real-jwt-token",
      user: { ...demoSession.user, email: "real@example.com" },
    });

    expect(isDemoModeEnabled()).toBe(false);
    expect(window.localStorage.getItem("placeprep.token")).toBe("real-jwt-token");
  });

  it("switches smoothly between Sign in and Register tabs and triggers demo actions", () => {
    const onEnterDemo = vi.fn();
    const queryClient = new QueryClient();

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AuthPanel
            onLogin={vi.fn()}
            onRegister={vi.fn()}
            onEnterDemo={onEnterDemo}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(screen.getByRole("heading", { name: "Welcome Back" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Login to Workspace/i })).toBeInTheDocument();
    expect(screen.queryByText(/Instant Demo Mode/i)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Register" }));
    expect(screen.getByRole("heading", { name: "Create Workspace" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Create Account/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Sign in" }));
    expect(screen.getByRole("heading", { name: "Welcome Back" })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /Student Demo/i }));
    fireEvent.click(screen.getByRole("button", { name: /Admin Demo/i }));
    expect(onEnterDemo).toHaveBeenNthCalledWith(1, "user");
    expect(onEnterDemo).toHaveBeenNthCalledWith(2, "admin");
  });
});
