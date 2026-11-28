import { Suspense, lazy, useCallback, useEffect, useState } from "react";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { QueryClient, QueryClientProvider, useQuery, useQueryClient } from "@tanstack/react-query";
import { AppShell } from "@/app/AppShell";
import { readCachedTheme, useThemeSync } from "@/app/theme";
import { BootstrapPage, LoginPage } from "@/features/auth/AuthScreens";
import { CaptureInboxPage } from "@/features/capture/CaptureInboxPage";
import { QuickCaptureModal } from "@/features/capture/QuickCaptureModal";
import { syncOfflineCaptures } from "@/features/capture/offlineQueue";
import { HomePage } from "@/features/home/HomePage";
import { PlannedModulePage } from "@/features/planned/PlannedModulePage";
import { SearchModal } from "@/features/search/SearchModal";
import { api, type ThemeMode, type UserPreferences, type UserSummary } from "@/lib/api";

const AssistantPage = lazy(() =>
  import("@/features/assistant/AssistantPage").then((m) => ({ default: m.AssistantPage }))
);
const FinancePage = lazy(() =>
  import("@/features/finance/FinancePage").then((m) => ({ default: m.FinancePage }))
);
const IntegrationsPage = lazy(() =>
  import("@/features/integrations/IntegrationsPage").then((m) => ({ default: m.IntegrationsPage }))
);
const KnowledgeDetailPage = lazy(() =>
  import("@/features/knowledge/KnowledgeDetailPage").then((m) => ({ default: m.KnowledgeDetailPage }))
);
const KnowledgeHubPage = lazy(() =>
  import("@/features/knowledge/KnowledgeHubPage").then((m) => ({ default: m.KnowledgeHubPage }))
);
const PersonalPage = lazy(() =>
  import("@/features/personal/PersonalPage").then((m) => ({ default: m.PersonalPage }))
);
const ProjectDetailPage = lazy(() =>
  import("@/features/projects/ProjectDetailPage").then((m) => ({ default: m.ProjectDetailPage }))
);
const ProjectsStudioPage = lazy(() =>
  import("@/features/projects/ProjectsStudioPage").then((m) => ({ default: m.ProjectsStudioPage }))
);
const SettingsPage = lazy(() =>
  import("@/features/settings/SettingsPage").then((m) => ({ default: m.SettingsPage }))
);

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});

const THEME_CYCLE: ThemeMode[] = ["system", "light", "dark"];

export function LifeosRoot() {
  const qc = useQueryClient();
  const [quickCaptureOpen, setQuickCaptureOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);

  const authQuery = useQuery({
    queryKey: ["auth-status"],
    queryFn: api.getAuthStatus,
  });

  const authenticated = Boolean(authQuery.data?.authenticated && authQuery.data.user);

  useEffect(() => {
    if (!authenticated) {
      return;
    }
    function handleGlobalShortcut(e: KeyboardEvent) {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
        e.preventDefault();
        setSearchOpen((prev) => !prev);
      }
    }
    window.addEventListener("keydown", handleGlobalShortcut);
    return () => window.removeEventListener("keydown", handleGlobalShortcut);
  }, [authenticated]);

  useEffect(() => {
    if (!authenticated) return;
    const runSync = async () => {
      if (typeof navigator !== "undefined" && !navigator.onLine) return;
      const res = await syncOfflineCaptures();
      if (res.synced > 0 || res.conflicts > 0) {
        void qc.invalidateQueries({ queryKey: ["inbox-items"] });
        void qc.invalidateQueries({ queryKey: ["inbox-summary"] });
        void qc.invalidateQueries({ queryKey: ["command-center"] });
      }
    };
    void runSync();
    window.addEventListener("online", runSync);
    return () => window.removeEventListener("online", runSync);
  }, [authenticated, qc]);

  const prefsQuery = useQuery({
    queryKey: ["user-preferences"],
    queryFn: api.getPreferences,
    enabled: authenticated,
  });

  const activePreferences: UserPreferences = prefsQuery.data ?? {
    defaultCurrency: "INR",
    timezone: "Asia/Kolkata",
    theme: readCachedTheme(),
    dashboardLayout: {},
  };

  useThemeSync(activePreferences.theme);

  const handleAuthSuccess = useCallback(
    (user: UserSummary) => {
      qc.setQueryData(["auth-status"], {
        initialized: true,
        authenticated: true,
        user,
      });
      void qc.invalidateQueries({ queryKey: ["user-preferences"] });
    },
    [qc]
  );

  const handleLogout = useCallback(async () => {
    await api.logout();
    qc.setQueryData(["auth-status"], {
      initialized: true,
      authenticated: false,
      user: null,
    });
    qc.removeQueries({ queryKey: ["user-preferences"] });
    qc.removeQueries({ queryKey: ["audit-events"] });
  }, [qc]);

  const handlePreferencesUpdated = useCallback(
    (updated: UserPreferences) => {
      qc.setQueryData(["user-preferences"], updated);
    },
    [qc]
  );

  const handleCycleTheme = useCallback(() => {
    const idx = THEME_CYCLE.indexOf(activePreferences.theme);
    const nextTheme = THEME_CYCLE[(idx + 1) % THEME_CYCLE.length];
    void api
      .updatePreferences({
        defaultCurrency: activePreferences.defaultCurrency,
        timezone: activePreferences.timezone,
        theme: nextTheme,
        dashboardLayout: activePreferences.dashboardLayout,
      })
      .then((updated) => qc.setQueryData(["user-preferences"], updated));
  }, [activePreferences, qc]);

  if (authQuery.isLoading) {
    return (
      <main className="min-h-screen flex items-center justify-center bg-slate-50 text-sm text-slate-500 dark:bg-slate-950">
        Loading LifeOS…
      </main>
    );
  }

  if (authQuery.isError || !authQuery.data) {
    return (
      <main className="min-h-screen flex items-center justify-center bg-slate-50 p-6 dark:bg-slate-950">
        <div className="max-w-md rounded-xl border border-rose-200 bg-white p-6 text-sm dark:border-rose-900/60 dark:bg-slate-900">
          <p className="font-semibold text-rose-600 dark:text-rose-400">Unable to reach LifeOS backend</p>
          <p className="mt-1 text-slate-600 dark:text-slate-400">
            Verify the Spring Boot server and PostgreSQL database are running, then retry.
          </p>
          <button
            type="button"
            onClick={() => authQuery.refetch()}
            className="mt-4 rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
          >
            Retry
          </button>
        </div>
      </main>
    );
  }

  if (!authQuery.data.initialized) {
    return <BootstrapPage onSuccess={handleAuthSuccess} />;
  }

  if (!authenticated || !authQuery.data.user) {
    return <LoginPage onSuccess={handleAuthSuccess} />;
  }

  const user = authQuery.data.user;

  return (
    <>
      <Suspense fallback={<div className="p-6 text-sm text-slate-500">Loading module…</div>}>
      <Routes>
        <Route
          element={
            <AppShell
              user={user}
              preferences={activePreferences}
              onCycleTheme={handleCycleTheme}
              onOpenSearch={() => setSearchOpen(true)}
              onOpenQuickCapture={() => setQuickCaptureOpen(true)}
              onLogout={handleLogout}
            />
          }
        >
          <Route
            index
            element={
              <HomePage
                user={user}
                preferences={activePreferences}
                onOpenQuickCapture={() => setQuickCaptureOpen(true)}
              />
            }
          />
          <Route
            path="capture"
            element={<CaptureInboxPage onOpenQuickCapture={() => setQuickCaptureOpen(true)} />}
          />
          <Route path="projects" element={<ProjectsStudioPage />} />
          <Route path="projects/:projectId" element={<ProjectDetailPage />} />
        <Route path="knowledge" element={<KnowledgeHubPage />} />
        <Route path="knowledge/:itemId" element={<KnowledgeDetailPage />} />
        <Route path="finance" element={<FinancePage />} />
        <Route
          path="learning"
          element={
            <PlannedModulePage
              title="Learning Hub"
              phase="Later Phase"
              description="Roadmaps, topics, courses, goals, and progress linked to Knowledge Hub notes."
              items={["Structured learning roadmaps and weekly progress tracking"]}
            />
          }
        />
          <Route path="personal" element={<PersonalPage />} />
        <Route path="assistant" element={<AssistantPage />} />
        <Route path="integrations" element={<IntegrationsPage />} />
        <Route
          path="settings"
          element={
            <SettingsPage
              user={user}
              preferences={activePreferences}
              onPreferencesUpdated={handlePreferencesUpdated}
            />
          }
        />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
    </Suspense>
    <QuickCaptureModal open={quickCaptureOpen} onClose={() => setQuickCaptureOpen(false)} />
    <SearchModal open={searchOpen} onClose={() => setSearchOpen(false)} />
  </>
  );
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <LifeosRoot />
      </BrowserRouter>
    </QueryClientProvider>
  );
}
