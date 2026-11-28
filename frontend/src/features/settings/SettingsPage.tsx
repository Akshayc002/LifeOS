import { FormEvent, useEffect, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Archive, Bot, CheckCircle2, Download, FileSpreadsheet, FileText, RefreshCw, Smartphone, Sparkles } from "lucide-react";
import {
  ApiClientError,
  api,
  type AssistantProvider,
  type ThemeMode,
  type UserPreferences,
  type UserSummary,
} from "@/lib/api";

interface SettingsPageProps {
  user: UserSummary;
  preferences: UserPreferences;
  onPreferencesUpdated: (prefs: UserPreferences) => void;
}

const CURRENCY_OPTIONS = ["INR", "USD", "EUR", "GBP", "SGD", "AED", "AUD", "CAD", "JPY"];
const TIMEZONE_OPTIONS = [
  "Asia/Kolkata",
  "UTC",
  "America/New_York",
  "America/Los_Angeles",
  "Europe/London",
  "Asia/Singapore",
  "Asia/Dubai",
];

export function SettingsPage({ user, preferences, onPreferencesUpdated }: SettingsPageProps) {
  const queryClient = useQueryClient();
  const [defaultCurrency, setDefaultCurrency] = useState(preferences.defaultCurrency);
  const [timezone, setTimezone] = useState(preferences.timezone);
  const [theme, setTheme] = useState<ThemeMode>(preferences.theme);
  const [saving, setSaving] = useState(false);
  const [saveMessage, setSaveMessage] = useState<string | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [exportingKind, setExportingKind] = useState<"core.json" | "tasks.csv" | "core.zip" | null>(null);
  const [exportNotice, setExportNotice] = useState<string | null>(null);
  const [exportError, setExportError] = useState<string | null>(null);
  const [swRegistered, setSwRegistered] = useState<boolean>(false);

  const [aiProvider, setAiProvider] = useState<AssistantProvider>("LOCAL_GROUNDED");
  const [aiModelName, setAiModelName] = useState("");
  const [aiBaseUrl, setAiBaseUrl] = useState("");
  const [aiApiKey, setAiApiKey] = useState("");
  const [aiAutoRunLowRisk, setAiAutoRunLowRisk] = useState(true);
  const [aiVoiceReplies, setAiVoiceReplies] = useState(true);
  const [aiSaving, setAiSaving] = useState(false);
  const [aiTesting, setAiTesting] = useState(false);
  const [aiNotice, setAiNotice] = useState<string | null>(null);
  const [aiError, setAiError] = useState<string | null>(null);

  const assistantSettingsQuery = useQuery({
    queryKey: ["assistant-settings"],
    queryFn: api.getAssistantSettings,
  });

  useEffect(() => {
    const s = assistantSettingsQuery.data;
    if (s) {
      setAiProvider(s.provider);
      setAiModelName(s.modelName ?? "");
      setAiBaseUrl(s.baseUrl ?? "");
      setAiAutoRunLowRisk(s.autoRunLowRisk);
      setAiVoiceReplies(s.voiceRepliesEnabled);
    }
  }, [assistantSettingsQuery.data]);

  async function handleSaveAiSettings(e: FormEvent) {
    e.preventDefault();
    setAiSaving(true);
    setAiNotice(null);
    setAiError(null);
    try {
      await api.updateAssistantSettings({
        provider: aiProvider,
        modelName: aiModelName.trim() || null,
        baseUrl: aiBaseUrl.trim() || null,
        ...(aiApiKey.trim() ? { apiKey: aiApiKey.trim() } : {}),
        autoRunLowRisk: aiAutoRunLowRisk,
        voiceRepliesEnabled: aiVoiceReplies,
      });
      setAiApiKey("");
      setAiNotice("AI Assistant settings saved.");
      void queryClient.invalidateQueries({ queryKey: ["assistant-settings"] });
      void queryClient.invalidateQueries({ queryKey: ["audit-events"] });
    } catch (err) {
      setAiError(err instanceof ApiClientError ? err.message : "Failed to save AI settings.");
    } finally {
      setAiSaving(false);
    }
  }

  async function handleClearAiKey() {
    setAiSaving(true);
    setAiNotice(null);
    setAiError(null);
    try {
      await api.updateAssistantSettings({ clearApiKey: true });
      setAiNotice("API key cleared.");
      void queryClient.invalidateQueries({ queryKey: ["assistant-settings"] });
    } catch (err) {
      setAiError(err instanceof ApiClientError ? err.message : "Failed to clear API key.");
    } finally {
      setAiSaving(false);
    }
  }

  async function handleTestAiConnection() {
    setAiTesting(true);
    setAiNotice(null);
    setAiError(null);
    try {
      const res = await api.testAssistantSettings();
      if (res.ok) {
        setAiNotice(`${res.modelName}: ${res.message}`);
      } else {
        setAiError(`${res.modelName}: ${res.message}`);
      }
    } catch (err) {
      setAiError(err instanceof ApiClientError ? err.message : "Connection test failed.");
    } finally {
      setAiTesting(false);
    }
  }

  useEffect(() => {
    setDefaultCurrency(preferences.defaultCurrency);
    setTimezone(preferences.timezone);
    setTheme(preferences.theme);
  }, [preferences]);

  useEffect(() => {
    if (typeof navigator !== "undefined" && "serviceWorker" in navigator) {
      void navigator.serviceWorker
        .getRegistration()
        .then((reg) => setSwRegistered(Boolean(reg)))
        .catch(() => setSwRegistered(false));
    }
  }, []);

  async function handleExport(kind: "core.json" | "tasks.csv" | "core.zip") {
    setExportingKind(kind);
    setExportNotice(null);
    setExportError(null);
    try {
      const filename = await api.downloadExport(kind);
      setExportNotice(`Downloaded ${filename}.`);
      void queryClient.invalidateQueries({ queryKey: ["audit-events"] });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setExportError(err.message);
      } else {
        setExportError("Failed to export LifeOS data.");
      }
    } finally {
      setExportingKind(null);
    }
  }

  const auditQuery = useQuery({
    queryKey: ["audit-events"],
    queryFn: () => api.getAuditEvents(0, 15),
  });

  async function handleSave(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setSaveMessage(null);
    setSaveError(null);
    setFieldErrors({});

    try {
      const updated = await api.updatePreferences({
        defaultCurrency: defaultCurrency.trim().toUpperCase(),
        timezone: timezone.trim(),
        theme,
        dashboardLayout: preferences.dashboardLayout,
      });
      onPreferencesUpdated(updated);
      setSaveMessage("Preferences saved.");
      void queryClient.invalidateQueries({ queryKey: ["audit-events"] });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setSaveError(err.message);
        setFieldErrors(err.fieldErrors);
      } else {
        setSaveError("Failed to save preferences.");
      }
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Configuration</p>
        <h1 className="text-2xl font-semibold tracking-tight">Settings</h1>
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-base font-semibold">Workspace Preferences</h2>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          Defaults are stored in PostgreSQL and apply across all your signed-in devices.
        </p>

        {saveMessage && (
          <div className="mt-4 rounded-lg border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-sm text-emerald-700 dark:border-emerald-900/60 dark:bg-emerald-950/40 dark:text-emerald-300">
            {saveMessage}
          </div>
        )}

        {saveError && (
          <div
            role="alert"
            className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300"
          >
            {saveError}
          </div>
        )}

        <form onSubmit={handleSave} className="mt-5 grid gap-4 sm:grid-cols-3">
          <div>
            <label htmlFor="pref-currency" className="block text-sm font-medium text-slate-700 dark:text-slate-300">
              Default currency
            </label>
            <select
              id="pref-currency"
              value={defaultCurrency}
              onChange={(e) => setDefaultCurrency(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            >
              {!CURRENCY_OPTIONS.includes(defaultCurrency) && (
                <option value={defaultCurrency}>{defaultCurrency}</option>
              )}
              {CURRENCY_OPTIONS.map((code) => (
                <option key={code} value={code}>
                  {code}
                </option>
              ))}
            </select>
            {fieldErrors.defaultCurrency && (
              <p className="mt-1 text-xs text-rose-600">{fieldErrors.defaultCurrency}</p>
            )}
          </div>

          <div>
            <label htmlFor="pref-timezone" className="block text-sm font-medium text-slate-700 dark:text-slate-300">
              Timezone
            </label>
            <select
              id="pref-timezone"
              value={timezone}
              onChange={(e) => setTimezone(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            >
              {!TIMEZONE_OPTIONS.includes(timezone) && <option value={timezone}>{timezone}</option>}
              {TIMEZONE_OPTIONS.map((tz) => (
                <option key={tz} value={tz}>
                  {tz}
                </option>
              ))}
            </select>
            {fieldErrors.timezone && <p className="mt-1 text-xs text-rose-600">{fieldErrors.timezone}</p>}
          </div>

          <div>
            <label htmlFor="pref-theme" className="block text-sm font-medium text-slate-700 dark:text-slate-300">
              Theme
            </label>
            <select
              id="pref-theme"
              value={theme}
              onChange={(e) => setTheme(e.target.value as ThemeMode)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="system">System</option>
              <option value="light">Light</option>
              <option value="dark">Dark</option>
            </select>
            {fieldErrors.theme && <p className="mt-1 text-xs text-rose-600">{fieldErrors.theme}</p>}
          </div>

          <div className="sm:col-span-3 flex justify-end">
            <button
              type="submit"
              disabled={saving}
              className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-slate-800 disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-slate-200"
            >
              {saving ? "Saving…" : "Save preferences"}
            </button>
          </div>
        </form>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-base font-semibold">Owner Account</h2>
        <dl className="mt-3 grid gap-3 text-sm sm:grid-cols-2">
          <div>
            <dt className="text-slate-500">Display name</dt>
            <dd className="font-medium">{user.displayName}</dd>
          </div>
          <div>
            <dt className="text-slate-500">Email</dt>
            <dd className="font-medium">{user.email}</dd>
          </div>
        </dl>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h2 className="text-base font-semibold">Data Export & Portability</h2>
            <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
              All structured records are stored in PostgreSQL 16 and uploaded files live in S3/MinIO object storage.
              Download a full portable snapshot anytime.
            </p>
          </div>
          <span className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs font-medium text-slate-600 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-300">
            <Smartphone className="h-3.5 w-3.5" />
            {swRegistered ? "PWA Offline Shell Active" : "PWA Manifest Ready"}
          </span>
        </div>

        {exportNotice && (
          <div className="mt-4 rounded-lg border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-sm text-emerald-700 dark:border-emerald-900/60 dark:bg-emerald-950/40 dark:text-emerald-300">
            {exportNotice}
          </div>
        )}

        {exportError && (
          <div
            role="alert"
            className="mt-4 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300"
          >
            {exportError}
          </div>
        )}

        <div className="mt-4 flex flex-wrap gap-2.5">
          <button
            type="button"
            disabled={exportingKind !== null}
            onClick={() => void handleExport("core.json")}
            className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white transition hover:bg-slate-800 disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-slate-200"
          >
            <FileText className="h-3.5 w-3.5" />
            {exportingKind === "core.json" ? "Exporting JSON…" : "Download Core JSON"}
          </button>

          <button
            type="button"
            disabled={exportingKind !== null}
            onClick={() => void handleExport("core.zip")}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-800 transition hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            <Archive className="h-3.5 w-3.5" />
            {exportingKind === "core.zip" ? "Preparing ZIP…" : "Download Full ZIP (JSON + CSVs)"}
          </button>

          <button
            type="button"
            disabled={exportingKind !== null}
            onClick={() => void handleExport("tasks.csv")}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-800 transition hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            <FileSpreadsheet className="h-3.5 w-3.5" />
            {exportingKind === "tasks.csv" ? "Exporting CSV…" : "Download Tasks CSV"}
          </button>

          <span className="inline-flex items-center gap-1 self-center text-xs text-slate-500">
            <Download className="h-3.5 w-3.5" />
            Every export is recorded in the audit log below.
          </span>
        </div>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Bot className="h-5 w-5 text-slate-700 dark:text-slate-300" />
            <div>
              <h2 className="text-base font-semibold">AI Assistant &amp; Voice Provider</h2>
              <p className="mt-0.5 text-xs text-slate-500">
                Configure Gemini, OpenAI-compatible, or local Ollama models and hands-free voice rules.
              </p>
            </div>
          </div>
          {assistantSettingsQuery.data?.hasApiKey && (
            <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300">
              <CheckCircle2 className="h-3.5 w-3.5" />
              API Key Saved (Encrypted)
            </span>
          )}
        </div>

        <form onSubmit={handleSaveAiSettings} className="mt-4 space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="ai-provider" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                AI Provider
              </label>
              <select
                id="ai-provider"
                value={aiProvider}
                onChange={(e) => setAiProvider(e.target.value as AssistantProvider)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="LOCAL_GROUNDED">Local Grounded (Zero-Key)</option>
                <option value="GEMINI">Google Gemini</option>
                <option value="OPENAI_COMPATIBLE">OpenAI-Compatible</option>
                <option value="OLLAMA">Local Ollama</option>
              </select>
            </div>

            <div>
              <label htmlFor="ai-model" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Model Name
              </label>
              <input
                id="ai-model"
                type="text"
                value={aiModelName}
                onChange={(e) => setAiModelName(e.target.value)}
                placeholder={
                  aiProvider === "GEMINI"
                    ? "gemini-2.5-flash"
                    : aiProvider === "OPENAI_COMPATIBLE"
                      ? "gpt-4o-mini"
                      : aiProvider === "OLLAMA"
                        ? "llama3.2"
                        : "local-grounded"
                }
                disabled={aiProvider === "LOCAL_GROUNDED"}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950"
              />
            </div>

            <div>
              <label htmlFor="ai-base-url" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Base URL (Optional / Ollama)
              </label>
              <input
                id="ai-base-url"
                type="text"
                value={aiBaseUrl}
                onChange={(e) => setAiBaseUrl(e.target.value)}
                placeholder={aiProvider === "OLLAMA" ? "http://localhost:11434" : "Default provider endpoint"}
                disabled={aiProvider === "LOCAL_GROUNDED"}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950"
              />
            </div>

            <div>
              <label htmlFor="ai-api-key" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                API Key (Encrypted at Rest)
              </label>
              <div className="mt-1 flex gap-2">
                <input
                  id="ai-api-key"
                  type="password"
                  value={aiApiKey}
                  onChange={(e) => setAiApiKey(e.target.value)}
                  placeholder={assistantSettingsQuery.data?.hasApiKey ? "•••••••• (unchanged)" : "Paste API key"}
                  disabled={aiProvider === "LOCAL_GROUNDED" || aiProvider === "OLLAMA"}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950"
                />
                {assistantSettingsQuery.data?.hasApiKey && (
                  <button
                    type="button"
                    onClick={handleClearAiKey}
                    disabled={aiSaving}
                    className="rounded-lg border border-slate-300 px-2.5 py-2 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
                  >
                    Clear
                  </button>
                )}
              </div>
            </div>
          </div>

          <div className="flex flex-wrap gap-5 pt-1">
            <label className="flex items-center gap-2 text-sm text-slate-700 dark:text-slate-300">
              <input
                type="checkbox"
                checked={aiAutoRunLowRisk}
                onChange={(e) => setAiAutoRunLowRisk(e.target.checked)}
                className="h-4 w-4 rounded border-slate-300"
              />
              Auto-run low-risk actions (tasks, reminders, inbox, notes, ideas)
            </label>

            <label className="flex items-center gap-2 text-sm text-slate-700 dark:text-slate-300">
              <input
                type="checkbox"
                checked={aiVoiceReplies}
                onChange={(e) => setAiVoiceReplies(e.target.checked)}
                className="h-4 w-4 rounded border-slate-300"
              />
              Spoken voice replies (TTS)
            </label>
          </div>

          {aiNotice && <p className="text-xs font-medium text-emerald-600 dark:text-emerald-400">{aiNotice}</p>}
          {aiError && <p className="text-xs font-medium text-rose-600 dark:text-rose-400">{aiError}</p>}

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="submit"
              disabled={aiSaving}
              className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900"
            >
              {aiSaving ? "Saving…" : "Save AI Settings"}
            </button>
            <button
              type="button"
              onClick={handleTestAiConnection}
              disabled={aiTesting}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-2 text-xs font-medium hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:hover:bg-slate-800"
            >
              <Sparkles className="h-3.5 w-3.5 text-amber-500" />
              {aiTesting ? "Testing…" : "Test Connection"}
            </button>
          </div>
        </form>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-base font-semibold">Security & Activity Audit Log</h2>
            <p className="mt-0.5 text-xs text-slate-500">Recent authentication and settings changes.</p>
          </div>
          <button
            type="button"
            onClick={() => auditQuery.refetch()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </button>
        </div>

        <div className="mt-4">
          {auditQuery.isLoading && <p className="text-sm text-slate-500">Loading audit events…</p>}
          {auditQuery.isError && (
            <p className="text-sm text-rose-600 dark:text-rose-400">
              Unable to load audit events.
            </p>
          )}
          {auditQuery.data && auditQuery.data.content.length === 0 && (
            <p className="text-sm text-slate-500">No audit events recorded yet.</p>
          )}
          {auditQuery.data && auditQuery.data.content.length > 0 && (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs uppercase text-slate-500 dark:border-slate-800">
                    <th className="py-2 pr-4">Action</th>
                    <th className="py-2 pr-4">Target</th>
                    <th className="py-2">Timestamp</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {auditQuery.data.content.map((event) => (
                    <tr key={event.id}>
                      <td className="py-2.5 pr-4 font-medium">{event.action}</td>
                      <td className="py-2.5 pr-4 text-slate-600 dark:text-slate-400">
                        {event.targetType ?? "—"}
                      </td>
                      <td className="py-2.5 text-xs text-slate-500">
                        {new Date(event.createdAt).toLocaleString()}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
