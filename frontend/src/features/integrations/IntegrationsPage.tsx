import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  AlertTriangle,
  Calendar,
  CheckCircle2,
  ExternalLink,
  FolderGit2,
  HardDrive,
  Mail,
  Plug,
  RefreshCw,
  ShieldCheck,
  Unplug,
  XCircle,
} from "lucide-react";
import { ApiClientError, api, type IntegrationActionType, type IntegrationProvider } from "@/lib/api";

export function IntegrationsPage() {
  const queryClient = useQueryClient();

  const [githubPat, setGithubPat] = useState("");
  const [includeGoogleWrite, setIncludeGoogleWrite] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [noticeMsg, setNoticeMsg] = useState<string | null>(null);

  const [syncTab, setSyncTab] = useState<"ALL" | "CALENDAR" | "GMAIL" | "DRIVE" | "GITHUB">("ALL");

  // Propose External Action form
  const [proposalType, setProposalType] = useState<IntegrationActionType>("CREATE_CALENDAR_EVENT");
  const [proposalSummary, setProposalSummary] = useState("");
  const [proposalTarget, setProposalTarget] = useState("");
  const [proposalBody, setProposalBody] = useState("");

  const overviewQuery = useQuery({
    queryKey: ["integrations-overview"],
    queryFn: api.getIntegrationsOverview,
  });

  function refreshAll() {
    void queryClient.invalidateQueries({ queryKey: ["integrations-overview"] });
    void queryClient.invalidateQueries({ queryKey: ["audit-events"] });
  }

  const googleStartMutation = useMutation({
    mutationFn: () => api.startGoogleOAuth(includeGoogleWrite),
    onSuccess: (res) => {
      window.location.assign(res.authorizationUrl);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : "Unable to start Google OAuth.");
    },
  });

  const githubConnectMutation = useMutation({
    mutationFn: (pat: string) => api.connectGithub(pat),
    onSuccess: (conn) => {
      setGithubPat("");
      setErrorMsg(null);
      setNoticeMsg(`Connected GitHub (${conn.accountLabel ?? "token encrypted at rest"}).`);
      refreshAll();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : "Failed to connect GitHub.");
    },
  });

  const syncMutation = useMutation({
    mutationFn: (provider: IntegrationProvider) => api.syncIntegration(provider),
    onSuccess: (items, provider) => {
      setErrorMsg(null);
      setNoticeMsg(`Synced ${items.length} item(s) from ${provider}.`);
      refreshAll();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : "Sync failed.");
      refreshAll();
    },
  });

  const disconnectMutation = useMutation({
    mutationFn: (provider: IntegrationProvider) => api.disconnectIntegration(provider),
    onSuccess: (_, provider) => {
      setErrorMsg(null);
      setNoticeMsg(`Disconnected ${provider} and cleared synced items & stored tokens.`);
      refreshAll();
    },
  });

  const proposeMutation = useMutation({
    mutationFn: api.proposeIntegrationAction,
    onSuccess: () => {
      setProposalSummary("");
      setProposalTarget("");
      setProposalBody("");
      setErrorMsg(null);
      setNoticeMsg("Action proposal created. Review and explicitly approve below to execute.");
      refreshAll();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : "Failed to create proposal.");
    },
  });

  const approveMutation = useMutation({
    mutationFn: api.approveIntegrationProposal,
    onSuccess: (res) => {
      setErrorMsg(null);
      setNoticeMsg(`Executed approved action: ${res.summary}`);
      refreshAll();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : "Action execution failed.");
      refreshAll();
    },
  });

  const rejectMutation = useMutation({
    mutationFn: api.rejectIntegrationProposal,
    onSuccess: () => {
      setNoticeMsg("Proposal rejected.");
      refreshAll();
    },
  });

  const connections = overviewQuery.data?.connections ?? [];
  const googleConn = connections.find((c) => c.provider === "GOOGLE");
  const githubConn = connections.find((c) => c.provider === "GITHUB");
  const syncedItems = overviewQuery.data?.syncedItems ?? [];
  const proposals = overviewQuery.data?.proposals ?? [];

  const filteredSynced = syncedItems.filter((item) => {
    if (syncTab === "ALL") return true;
    if (syncTab === "CALENDAR") return item.itemKind === "CALENDAR_EVENT";
    if (syncTab === "GMAIL") return item.itemKind === "GMAIL_MESSAGE";
    if (syncTab === "DRIVE") return item.itemKind === "DRIVE_FILE";
    return item.provider === "GITHUB";
  });

  function handleProposeSubmit(e: FormEvent) {
    e.preventDefault();
    setErrorMsg(null);
    const provider: IntegrationProvider = proposalType === "CREATE_GITHUB_ISSUE" ? "GITHUB" : "GOOGLE";
    const payload: Record<string, unknown> =
      proposalType === "CREATE_GITHUB_ISSUE"
        ? { repo: proposalTarget.trim(), title: proposalSummary.trim(), body: proposalBody.trim() }
        : proposalType === "CREATE_GMAIL_DRAFT"
          ? { to: proposalTarget.trim(), subject: proposalSummary.trim(), body: proposalBody.trim() }
          : proposalType === "CREATE_CALENDAR_EVENT"
            ? { summary: proposalSummary.trim(), description: proposalBody.trim() }
            : { folder: proposalTarget.trim() || "LifeOS Backups" };

    proposeMutation.mutate({
      provider,
      actionType: proposalType,
      summary: proposalSummary.trim() || proposalType,
      payload,
    });
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Connected Services</p>
        <h1 className="text-2xl font-semibold tracking-tight">Integrations</h1>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          Optional connections with AES-256-GCM encrypted token storage, minimum scopes, and explicit confirmation for any external write.
        </p>
      </div>

      {noticeMsg && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800 dark:border-emerald-900/60 dark:bg-emerald-950/40 dark:text-emerald-200">
          {noticeMsg}
        </div>
      )}
      {errorMsg && (
        <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200">
          {errorMsg}
        </div>
      )}

      {/* Connection Cards */}
      <div className="grid gap-4 lg:grid-cols-2">
        {/* Google */}
        <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-3">
          <div className="flex items-start justify-between gap-2">
            <div>
              <h2 className="flex items-center gap-2 text-base font-semibold">
                <Plug className="h-4 w-4 text-sky-600" />
                Google (Calendar, Gmail, Drive)
              </h2>
              <p className="mt-0.5 text-xs text-slate-500">
                {googleConn?.accountLabel ? `Connected as ${googleConn.accountLabel}` : "OAuth 2.0 connection"}
              </p>
            </div>
            <span
              className={`rounded px-2 py-0.5 text-[11px] font-semibold ${
                googleConn?.status === "CONNECTED"
                  ? "bg-emerald-100 text-emerald-800"
                  : googleConn?.status === "ERROR" || googleConn?.status === "REVOKED"
                    ? "bg-rose-100 text-rose-800"
                    : "bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300"
              }`}
            >
              {googleConn?.status ?? "DISCONNECTED"}
            </span>
          </div>

          {!googleConn?.configured && (
            <div className="flex items-start gap-2 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800 dark:border-amber-900/60 dark:bg-amber-950/40 dark:text-amber-200">
              <AlertTriangle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              <span>
                Google OAuth credentials are not configured in <code>.env</code> (<code>LIFEOS_GOOGLE_CLIENT_ID</code> /{" "}
                <code>LIFEOS_GOOGLE_CLIENT_SECRET</code>).
              </span>
            </div>
          )}

          {googleConn?.lastError && (
            <p className="text-xs text-rose-600">{googleConn.lastError}</p>
          )}

          {googleConn && googleConn.grantedScopes.length > 0 && (
            <div className="flex flex-wrap gap-1">
              {googleConn.grantedScopes.map((s) => (
                <span key={s} className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] text-slate-600 dark:bg-slate-800 dark:text-slate-300">
                  {s.replace("https://www.googleapis.com/auth/", "")}
                </span>
              ))}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-100 dark:border-slate-800 text-xs">
            <label className="inline-flex items-center gap-1.5 text-slate-600 dark:text-slate-400">
              <input
                type="checkbox"
                checked={includeGoogleWrite}
                onChange={(e) => setIncludeGoogleWrite(e.target.checked)}
              />
              Include write scopes (drafts, events, Drive backup)
            </label>
            <div className="flex gap-2">
              {googleConn?.status === "CONNECTED" ? (
                <>
                  <button
                    type="button"
                    onClick={() => syncMutation.mutate("GOOGLE")}
                    disabled={syncMutation.isPending}
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 font-medium dark:border-slate-700"
                  >
                    <RefreshCw className="h-3.5 w-3.5" />
                    Sync
                  </button>
                  <button
                    type="button"
                    onClick={() => disconnectMutation.mutate("GOOGLE")}
                    className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-1.5 font-medium text-rose-700"
                  >
                    <Unplug className="h-3.5 w-3.5" />
                    Disconnect
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  disabled={!googleConn?.configured || googleStartMutation.isPending}
                  onClick={() => googleStartMutation.mutate()}
                  className="rounded-lg bg-slate-900 px-3.5 py-1.5 font-medium text-white disabled:opacity-50 dark:bg-slate-100 dark:text-slate-900"
                >
                  Connect Google
                </button>
              )}
            </div>
          </div>
        </section>

        {/* GitHub */}
        <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-3">
          <div className="flex items-start justify-between gap-2">
            <div>
              <h2 className="flex items-center gap-2 text-base font-semibold">
                <FolderGit2 className="h-4 w-4 text-violet-600" />
                GitHub (Repositories & Issues)
              </h2>
              <p className="mt-0.5 text-xs text-slate-500">
                {githubConn?.accountLabel ? `Connected as ${githubConn.accountLabel}` : "Personal Access Token (encrypted at rest)"}
              </p>
            </div>
            <span
              className={`rounded px-2 py-0.5 text-[11px] font-semibold ${
                githubConn?.status === "CONNECTED"
                  ? "bg-emerald-100 text-emerald-800"
                  : githubConn?.status === "REVOKED" || githubConn?.status === "ERROR"
                    ? "bg-rose-100 text-rose-800"
                    : "bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300"
              }`}
            >
              {githubConn?.status ?? "DISCONNECTED"}
            </span>
          </div>

          {githubConn?.lastError && (
            <p className="text-xs text-rose-600">{githubConn.lastError}</p>
          )}

          {githubConn?.status === "CONNECTED" ? (
            <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-100 dark:border-slate-800 text-xs">
              <span className="text-slate-500">
                Last sync: {githubConn.lastSyncedAt ? new Date(githubConn.lastSyncedAt).toLocaleString() : "Never"}
              </span>
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => syncMutation.mutate("GITHUB")}
                  disabled={syncMutation.isPending}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 font-medium dark:border-slate-700"
                >
                  <RefreshCw className="h-3.5 w-3.5" />
                  Sync
                </button>
                <button
                  type="button"
                  onClick={() => disconnectMutation.mutate("GITHUB")}
                  className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-1.5 font-medium text-rose-700"
                >
                  <Unplug className="h-3.5 w-3.5" />
                  Disconnect
                </button>
              </div>
            </div>
          ) : (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!githubPat.trim()) return;
                githubConnectMutation.mutate(githubPat.trim());
              }}
              className="flex gap-2 pt-2"
            >
              <input
                type="password"
                value={githubPat}
                onChange={(e) => setGithubPat(e.target.value)}
                placeholder="Paste fine-grained GitHub PAT (stored AES-256-GCM encrypted)"
                aria-label="GitHub personal access token"
                className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <button
                type="submit"
                disabled={githubConnectMutation.isPending}
                className="rounded-lg bg-slate-900 px-3.5 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
              >
                {githubConnectMutation.isPending ? "Verifying…" : "Connect"}
              </button>
            </form>
          )}
        </section>
      </div>

      {/* Approval-Gated External Action Proposals */}
      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-4">
        <div>
          <h2 className="flex items-center gap-2 text-base font-semibold">
            <ShieldCheck className="h-4 w-4 text-emerald-600" />
            Approval-Gated External Actions
          </h2>
          <p className="mt-0.5 text-xs text-slate-500">
            No external email, calendar event, Drive backup, or GitHub issue is ever written without your explicit approval.
          </p>
        </div>

        <form onSubmit={handleProposeSubmit} className="grid gap-2 sm:grid-cols-4">
          <select
            aria-label="Action type"
            value={proposalType}
            onChange={(e) => setProposalType(e.target.value as IntegrationActionType)}
            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="CREATE_CALENDAR_EVENT">Calendar Event (Google)</option>
            <option value="CREATE_GMAIL_DRAFT">Gmail Draft (Google)</option>
            <option value="BACKUP_TO_DRIVE">Drive JSON Backup (Google)</option>
            <option value="CREATE_GITHUB_ISSUE">GitHub Issue (GitHub)</option>
          </select>
          <input
            type="text"
            required
            value={proposalSummary}
            onChange={(e) => setProposalSummary(e.target.value)}
            placeholder="Title / Subject / Summary"
            aria-label="Proposal summary"
            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
          />
          <input
            type="text"
            value={proposalTarget}
            onChange={(e) => setProposalTarget(e.target.value)}
            placeholder={proposalType === "CREATE_GITHUB_ISSUE" ? "owner/repo" : "Recipient / Folder (optional)"}
            aria-label="Proposal target"
            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
          />
          <button
            type="submit"
            disabled={proposeMutation.isPending}
            className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
          >
            Propose Action
          </button>
          <input
            type="text"
            value={proposalBody}
            onChange={(e) => setProposalBody(e.target.value)}
            placeholder="Details / Body (optional)"
            aria-label="Proposal details"
            className="sm:col-span-4 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
          />
        </form>

        {proposals.length === 0 ? (
          <p className="text-xs text-slate-500">No proposed external actions yet.</p>
        ) : (
          <ul className="divide-y divide-slate-100 dark:divide-slate-800 text-xs">
            {proposals.map((p) => (
              <li key={p.id} className="flex flex-wrap items-center justify-between gap-3 py-2.5">
                <div className="min-w-0">
                  <p className="font-medium">
                    <span className="mr-2 rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold dark:bg-slate-800">
                      {p.actionType}
                    </span>
                    {p.summary}
                  </p>
                  <p className="mt-0.5 text-slate-500">
                    Status: <strong>{p.status}</strong>
                    {p.errorMessage ? ` · ${p.errorMessage}` : ""}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  {p.externalUrl && (
                    <a href={p.externalUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-sky-600 hover:underline">
                      Open <ExternalLink className="h-3 w-3" />
                    </a>
                  )}
                  {p.status === "PENDING" && (
                    <>
                      <button
                        type="button"
                        onClick={() => approveMutation.mutate(p.id)}
                        className="inline-flex items-center gap-1 rounded bg-emerald-600 px-2.5 py-1 font-medium text-white"
                      >
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        Approve & Execute
                      </button>
                      <button
                        type="button"
                        onClick={() => rejectMutation.mutate(p.id)}
                        className="inline-flex items-center gap-1 rounded border border-slate-300 px-2.5 py-1 font-medium dark:border-slate-700"
                      >
                        <XCircle className="h-3.5 w-3.5" />
                        Reject
                      </button>
                    </>
                  )}
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>

      {/* Synced Items */}
      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-base font-semibold">Synced External Items ({filteredSynced.length})</h2>
          <div className="flex flex-wrap gap-1">
            {(
              [
                ["ALL", "All", Plug],
                ["CALENDAR", "Calendar", Calendar],
                ["GMAIL", "Gmail", Mail],
                ["DRIVE", "Drive", HardDrive],
                ["GITHUB", "GitHub", FolderGit2],
              ] as const
            ).map(([key, label, Icon]) => (
              <button
                key={key}
                type="button"
                onClick={() => setSyncTab(key)}
                className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1 text-xs font-medium ${
                  syncTab === key
                    ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                    : "text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800"
                }`}
              >
                <Icon className="h-3 w-3" />
                {label}
              </button>
            ))}
          </div>
        </div>

        {filteredSynced.length === 0 ? (
          <p className="py-4 text-center text-xs text-slate-500">
            No synced items yet. Connect a provider and click Sync to load read-only snapshots.
          </p>
        ) : (
          <ul className="divide-y divide-slate-100 dark:divide-slate-800 text-sm">
            {filteredSynced.map((item) => (
              <li key={item.id} className="flex items-center justify-between gap-3 py-2.5">
                <div className="min-w-0">
                  <p className="truncate font-medium">
                    <span className="mr-2 rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold uppercase dark:bg-slate-800">
                      {item.itemKind}
                    </span>
                    {item.title}
                  </p>
                  {item.subtitle && <p className="truncate text-xs text-slate-500">{item.subtitle}</p>}
                </div>
                {item.externalUrl && (
                  <a
                    href={item.externalUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="shrink-0 inline-flex items-center gap-1 text-xs font-medium text-sky-600 hover:underline"
                  >
                    Open <ExternalLink className="h-3 w-3" />
                  </a>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
