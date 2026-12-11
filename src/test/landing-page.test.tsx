import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";

import LandingPage from "@/pages/LandingPage";
import * as api from "@/lib/api";

class MockIntersectionObserver implements IntersectionObserver {
  readonly root: Element | null = null;
  readonly rootMargin: string = "";
  readonly thresholds: ReadonlyArray<number> = [];
  disconnect() {}
  observe() {}
  takeRecords(): IntersectionObserverEntry[] {
    return [];
  }
  unobserve() {}
}

if (typeof window.IntersectionObserver === "undefined") {
  window.IntersectionObserver = MockIntersectionObserver;
}

const mockNavigate = vi.fn();
const mockEnterDemoMode = vi.fn();

vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual<typeof import("react-router-dom")>("react-router-dom");
  return {
    ...actual,
    useNavigate: () => mockNavigate,
  };
});

vi.mock("@/context/AuthContext", () => ({
  useAuth: () => ({
    isAuthenticated: false,
    isDemoMode: false,
    enterDemoMode: mockEnterDemoMode,
  }),
}));

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    fetchLatestApk: vi.fn(),
    downloadApkVersion: vi.fn(),
  };
});

function renderLandingPage() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
        retryDelay: 0,
      },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <LandingPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("LandingPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(api.fetchLatestApk).mockReset();
    vi.mocked(api.downloadApkVersion).mockReset();
  });

  it("renders navigation, hero announcement, and evergreen system showcase", async () => {
    vi.mocked(api.fetchLatestApk).mockResolvedValueOnce(null);

    renderLandingPage();

    expect(screen.getByText(/The placement prep platform that/i)).toBeInTheDocument();
    expect(screen.getByText(/actually works\./i)).toBeInTheDocument();
    expect(screen.queryByText(/Introducing PlacePrep/i)).not.toBeInTheDocument();

    expect(screen.getAllByRole("link", { name: /Sign in/i }).length).toBeGreaterThan(0);
    expect(screen.getAllByRole("link", { name: /Get Started/i }).length).toBeGreaterThan(0);

    // Evergreen HeroSystemShowcase interactive tab switcher
    fireEvent.click(screen.getByRole("tab", { name: "Practice" }));
    expect(screen.getByText(/Focused Study Tools/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("tab", { name: "Devices" }));
    expect(screen.getByText(/One account across desktop and mobile/i)).toBeInTheDocument();

    // Interactive walkthrough tab
    fireEvent.click(screen.getByRole("tab", { name: /2\. Practice/i }));
    expect(
      screen.getByText(/Drill DSA problems, SQL queries, and timed tests\./i),
    ).toBeInTheDocument();
  });

  it("opens demo role selector when Explore Demo is clicked and launches chosen role", async () => {
    vi.mocked(api.fetchLatestApk).mockResolvedValueOnce(null);

    renderLandingPage();

    fireEvent.click(screen.getByRole("button", { name: /Explore Demo/i }));
    expect(await screen.findByText(/Choose a demo workspace/i)).toBeInTheDocument();
    expect(mockEnterDemoMode).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole("button", { name: /Student Demo/i }));
    expect(mockEnterDemoMode).toHaveBeenCalledWith("user");
    expect(mockNavigate).toHaveBeenCalledWith("/dashboard");

    fireEvent.click(screen.getByRole("button", { name: /Explore Demo/i }));
    fireEvent.click(await screen.findByRole("button", { name: /Admin Demo/i }));
    expect(mockEnterDemoMode).toHaveBeenCalledWith("admin");
    expect(mockNavigate).toHaveBeenLastCalledWith("/dashboard");
  });

  it("renders active APK release metadata and triggers download", async () => {
    vi.mocked(api.fetchLatestApk).mockResolvedValueOnce({
      id: "apk-123",
      version: "v2026.05.04",
      fileName: "app-release.apk",
      fileUrl: "/uploads/apk/app-release.apk",
      publicId: "local:apk/app-release.apk",
      mimeType: "application/vnd.android.package-archive",
      bytes: 15_116_585,
      storageProvider: "local",
      uploadedBy: "admin-1",
      isActive: true,
      metadata: {},
      uploadedAt: "2026-05-04T19:45:27Z",
      createdAt: "2026-05-04T19:45:27Z",
      updatedAt: "2026-05-04T19:45:27Z",
    });

    vi.mocked(api.downloadApkVersion).mockResolvedValueOnce({
      blob: new Blob(["apk"], { type: "application/vnd.android.package-archive" }),
      fileName: "app-release.apk",
    });

    renderLandingPage();

    const downloadButton = await screen.findByRole("button", {
      name: /Download APK \(v2026\.05\.04\)/i,
    });
    expect(screen.getByText("14.4 MB")).toBeInTheDocument();

    fireEvent.click(downloadButton);
    await waitFor(() => {
      expect(api.downloadApkVersion).toHaveBeenCalledWith("apk-123");
    });
  });

  it("shows rebuild pending state when active APK points to legacy private storage", async () => {
    vi.mocked(api.fetchLatestApk).mockResolvedValueOnce({
      id: "apk-legacy",
      version: "v2026.05.04",
      fileName: "app-release.apk",
      fileUrl: "private://apk/old.apk",
      publicId: "private:apk/old.apk",
      mimeType: "application/vnd.android.package-archive",
      bytes: 15_116_585,
      storageProvider: "local_private",
      uploadedBy: "admin-1",
      isActive: true,
      metadata: {},
      uploadedAt: "2026-05-04T19:45:27Z",
      createdAt: "2026-05-04T19:45:27Z",
      updatedAt: "2026-05-04T19:45:27Z",
    });

    renderLandingPage();

    expect(await screen.findByText(/Coming Soon/i)).toBeInTheDocument();
    expect(screen.getByText(/being updated and will be available to download soon/i)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Continue on Web App/i })).toBeInTheDocument();
    expect(api.downloadApkVersion).not.toHaveBeenCalled();
  });

  it("renders graceful fallback when APK metadata fails to load", async () => {
    vi.mocked(api.fetchLatestApk).mockRejectedValue(new Error("Network offline"));

    renderLandingPage();

    expect(
      await screen.findByText(/Unable to load download details right now/i, {}, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Retry check/i })).toBeInTheDocument();
  });
});
