import { useState, type ReactNode } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import {
  AlertTriangle,
  ArrowDown,
  ArrowRight,
  ArrowUp,
  Bell,
  CheckCircle2,
  FolderKanban,
  Inbox,
  Plus,
  Shield,
  SlidersHorizontal,
  XCircle,
} from "lucide-react";
import { api, type ReminderStatus, type UserPreferences, type UserSummary } from "@/lib/api";

type WidgetId = "tasks" | "reminders" | "projects" | "triage" | "research" | "finance";

const DEFAULT_WIDGET_ORDER: WidgetId[] = ["tasks", "reminders", "projects", "triage", "research", "finance"];

const WIDGET_LABELS: Record<WidgetId, string> = {
  tasks: "Today & Overdue Tasks",
  reminders: "Due & Upcoming Reminders",
  projects: "Active Projects",
  triage: "Inbox & Ideas Triage",
  research: "Recent Research",
  finance: "Finance Summary",
};

interface HomePageProps {
  user: UserSummary;
  preferences: UserPreferences;
  onOpenQuickCapture: () => void;
}

export function HomePage({ user, preferences, onOpenQuickCapture }: HomePageProps) {
  const queryClient = useQueryClient();
  const [customizing, setCustomizing] = useState(false);

  const healthQuery = useQuery({
    queryKey: ["system-health"],
    queryFn: api.getHealth,
    retry: false,
  });

  const commandCenterQuery = useQuery({
    queryKey: ["command-center"],
    queryFn: api.getCommandCenter,
  });

  const completeTaskMutation = useMutation({
    mutationFn: (id: string) => api.updateTask(id, { status: "DONE" }),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["command-center"] }),
        queryClient.invalidateQueries({ queryKey: ["tasks"] }),
        queryClient.invalidateQueries({ queryKey: ["projects"] }),
      ]);
    },
  });

  const reminderActionMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: ReminderStatus }) =>
      api.updateReminder(id, { status }),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["command-center"] }),
        queryClient.invalidateQueries({ queryKey: ["reminders"] }),
      ]);
    },
  });

  const cc = commandCenterQuery.data;
  const overdueTotal = (cc?.overdueTasks.length ?? 0) + (cc?.overdueReminders.length ?? 0);
  const dueTodayTotal = cc?.todayTasks.length ?? 0;
  const inboxCount = cc?.inboxSummary.inboxCount ?? 0;

  const rawOrder = Array.isArray(preferences.dashboardLayout?.widgetOrder)
    ? (preferences.dashboardLayout.widgetOrder as string[]).filter((id): id is WidgetId =>
        DEFAULT_WIDGET_ORDER.includes(id as WidgetId)
      )
    : [];
  const widgetOrder: WidgetId[] = [
    ...rawOrder,
    ...DEFAULT_WIDGET_ORDER.filter((id) => !rawOrder.includes(id)),
  ];
  const hiddenWidgets = new Set<WidgetId>(
    Array.isArray(preferences.dashboardLayout?.hiddenWidgets)
      ? (preferences.dashboardLayout.hiddenWidgets as string[]).filter((id): id is WidgetId =>
          DEFAULT_WIDGET_ORDER.includes(id as WidgetId)
        )
      : []
  );

  const layoutMutation = useMutation({
    mutationFn: (nextLayout: { widgetOrder: WidgetId[]; hiddenWidgets: WidgetId[] }) =>
      api.updatePreferences({
        defaultCurrency: preferences.defaultCurrency,
        timezone: preferences.timezone,
        theme: preferences.theme,
        dashboardLayout: {
          ...preferences.dashboardLayout,
          widgetOrder: nextLayout.widgetOrder,
          hiddenWidgets: nextLayout.hiddenWidgets,
        },
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(["user-preferences"], updated);
    },
  });

  function toggleWidgetVisibility(id: WidgetId) {
    const nextHidden = new Set(hiddenWidgets);
    if (nextHidden.has(id)) {
      nextHidden.delete(id);
    } else {
      nextHidden.add(id);
    }
    layoutMutation.mutate({ widgetOrder, hiddenWidgets: Array.from(nextHidden) });
  }

  function moveWidget(id: WidgetId, delta: -1 | 1) {
    const idx = widgetOrder.indexOf(id);
    const target = idx + delta;
    if (idx < 0 || target < 0 || target >= widgetOrder.length) return;
    const next = [...widgetOrder];
    [next[idx], next[target]] = [next[target], next[idx]];
    layoutMutation.mutate({ widgetOrder: next, hiddenWidgets: Array.from(hiddenWidgets) });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
            Command Center · {preferences.timezone}
          </p>
          <h1 className="text-2xl font-semibold tracking-tight">Welcome, {user.displayName}</h1>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={onOpenQuickCapture}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3.5 py-2 text-sm font-medium text-white transition hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-slate-200"
          >
            <Plus className="h-4 w-4" />
            <span>Quick Capture</span>
          </button>
          <Link
            to="/personal"
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium transition hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:hover:bg-slate-800"
          >
            <Bell className="h-4 w-4" />
            <span>Reminders</span>
          </Link>
          <button
            type="button"
            onClick={() => setCustomizing((prev) => !prev)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium transition hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:hover:bg-slate-800"
          >
            <SlidersHorizontal className="h-4 w-4" />
            <span>Customize</span>
          </button>
        </div>
      </div>

      {customizing && (
        <section className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold">Customize Command Center Widgets</h2>
              <p className="text-xs text-slate-500">Show, hide, or reorder widgets. Saved to your preferences.</p>
            </div>
            <button
              type="button"
              onClick={() => layoutMutation.mutate({ widgetOrder: DEFAULT_WIDGET_ORDER, hiddenWidgets: [] })}
              className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
            >
              Reset Default
            </button>
          </div>
          <ul className="mt-3 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
            {widgetOrder.map((id, index) => (
              <li
                key={id}
                className="flex items-center justify-between rounded-lg border border-slate-200 px-3 py-2 text-xs dark:border-slate-800"
              >
                <label className="flex items-center gap-2 font-medium">
                  <input
                    type="checkbox"
                    checked={!hiddenWidgets.has(id)}
                    onChange={() => toggleWidgetVisibility(id)}
                    className="h-3.5 w-3.5 rounded border-slate-300"
                  />
                  <span>{WIDGET_LABELS[id]}</span>
                </label>
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    disabled={index === 0}
                    onClick={() => moveWidget(id, -1)}
                    aria-label={`Move ${WIDGET_LABELS[id]} up`}
                    className="rounded p-1 text-slate-500 hover:bg-slate-100 disabled:opacity-30 dark:hover:bg-slate-800"
                  >
                    <ArrowUp className="h-3.5 w-3.5" />
                  </button>
                  <button
                    type="button"
                    disabled={index === widgetOrder.length - 1}
                    onClick={() => moveWidget(id, 1)}
                    aria-label={`Move ${WIDGET_LABELS[id]} down`}
                    className="rounded p-1 text-slate-500 hover:bg-slate-100 disabled:opacity-30 dark:hover:bg-slate-800"
                  >
                    <ArrowDown className="h-3.5 w-3.5" />
                  </button>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {/* Top KPI Summary */}
      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center gap-2 text-xs font-medium text-slate-500">
            <AlertTriangle className="h-4 w-4" />
            <span>Overdue Items</span>
          </div>
          <p className={`mt-2 text-lg font-semibold ${overdueTotal > 0 ? "text-rose-600 dark:text-rose-400" : ""}`}>
            {commandCenterQuery.isLoading ? "…" : overdueTotal}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {cc ? `${cc.overdueTasks.length} tasks · ${cc.overdueReminders.length} reminders` : "Tasks & reminders"}
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center gap-2 text-xs font-medium text-slate-500">
            <CheckCircle2 className="h-4 w-4" />
            <span>Due Today</span>
          </div>
          <p className="mt-2 text-lg font-semibold">
            {commandCenterQuery.isLoading ? "…" : `${dueTodayTotal} ${dueTodayTotal === 1 ? "task" : "tasks"}`}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {cc ? `${cc.openTasksCount} total open tasks` : "Across projects"}
          </p>
        </div>

        <Link
          to="/capture"
          className="rounded-xl border border-slate-200 bg-white p-4 transition hover:border-slate-300 dark:border-slate-800 dark:bg-slate-900 dark:hover:border-slate-700"
        >
          <div className="flex items-center gap-2 text-xs font-medium text-slate-500">
            <Inbox className="h-4 w-4" />
            <span>Inbox Awaiting Triage</span>
          </div>
          <p className="mt-2 text-lg font-semibold">
            {commandCenterQuery.isLoading ? "…" : `${inboxCount} ${inboxCount === 1 ? "item" : "items"}`}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {cc ? `${cc.ideasAwaitingReviewCount} ideas awaiting review` : "Open Capture Inbox →"}
          </p>
        </Link>

        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center gap-2 text-xs font-medium text-slate-500">
            <Shield className="h-4 w-4" />
            <span>System Health</span>
          </div>
          <p className="mt-2 text-lg font-semibold">
            {healthQuery.isLoading
              ? "Checking…"
              : healthQuery.isError
                ? "Unreachable"
                : healthQuery.data?.status ?? "Unknown"}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {healthQuery.data?.components
              ? `DB: ${healthQuery.data.components.db?.status ?? "?"} · Storage: ${
                  healthQuery.data.components.objectStorage?.status ?? "?"
                }`
              : `${preferences.defaultCurrency} · PostgreSQL + S3`}
          </p>
        </div>
      </section>

      {commandCenterQuery.isError && (
        <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          Unable to load Command Center overview.
        </div>
      )}

      {/* Configurable Widgets Grid */}
      {(() => {
        const widgets: Record<WidgetId, ReactNode> = {
          tasks: (
            <section key="tasks" className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold">Today & Overdue Tasks</h2>
            <Link to="/projects" className="text-xs font-medium text-slate-600 hover:underline dark:text-slate-300">
              All tasks →
            </Link>
          </div>

          {!cc || (cc.overdueTasks.length === 0 && cc.todayTasks.length === 0) ? (
            <p className="mt-3 text-sm text-slate-500">
              No overdue or due-today tasks. Add due dates to tasks in Project Studio to track daily priorities.
            </p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100 dark:divide-slate-800">
              {cc.overdueTasks.map((task) => (
                <li key={task.id} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                  <div className="min-w-0">
                    <p className="truncate font-medium">{task.title}</p>
                    <p className="text-xs text-rose-600 dark:text-rose-400">
                      Overdue · Due {task.dueAt ? new Date(task.dueAt).toLocaleDateString() : ""}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => completeTaskMutation.mutate(task.id)}
                    className="shrink-0 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
                  >
                    Done
                  </button>
                </li>
              ))}
              {cc.todayTasks.map((task) => (
                <li key={task.id} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                  <div className="min-w-0">
                    <p className="truncate font-medium">{task.title}</p>
                    <p className="text-xs text-slate-500">
                      Due today · {task.dueAt ? new Date(task.dueAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }) : ""}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => completeTaskMutation.mutate(task.id)}
                    className="shrink-0 rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
                  >
                    Done
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
          ),
          reminders: (
            <section key="reminders" className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold">Due & Upcoming Reminders</h2>
            <Link to="/personal" className="text-xs font-medium text-slate-600 hover:underline dark:text-slate-300">
              Manage →
            </Link>
          </div>

          {!cc || (cc.overdueReminders.length === 0 && cc.upcomingReminders.length === 0) ? (
            <p className="mt-3 text-sm text-slate-500">
              No reminders due in the next 7 days. Schedule one in Personal Life.
            </p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100 dark:divide-slate-800">
              {cc.overdueReminders.map((r) => (
                <li key={r.id} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                  <div className="min-w-0">
                    <p className="truncate font-medium">{r.title}</p>
                    <p className="text-xs text-rose-600 dark:text-rose-400">
                      Overdue · {new Date(r.remindAt).toLocaleString()}
                    </p>
                  </div>
                  <div className="flex shrink-0 gap-1">
                    <button
                      type="button"
                      onClick={() => reminderActionMutation.mutate({ id: r.id, status: "DONE" })}
                      aria-label={`Done ${r.title}`}
                      className="rounded p-1 text-slate-500 hover:text-emerald-600"
                    >
                      <CheckCircle2 className="h-4 w-4" />
                    </button>
                    <button
                      type="button"
                      onClick={() => reminderActionMutation.mutate({ id: r.id, status: "DISMISSED" })}
                      aria-label={`Dismiss ${r.title}`}
                      className="rounded p-1 text-slate-500 hover:text-slate-900"
                    >
                      <XCircle className="h-4 w-4" />
                    </button>
                  </div>
                </li>
              ))}
              {cc.upcomingReminders.map((r) => (
                <li key={r.id} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                  <div className="min-w-0">
                    <p className="truncate font-medium">{r.title}</p>
                    <p className="text-xs text-slate-500">{new Date(r.remindAt).toLocaleString()}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => reminderActionMutation.mutate({ id: r.id, status: "DONE" })}
                    aria-label={`Done ${r.title}`}
                    className="shrink-0 rounded p-1 text-slate-500 hover:text-emerald-600"
                  >
                    <CheckCircle2 className="h-4 w-4" />
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
          ),
          projects: (
            <section key="projects" className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold flex items-center gap-2">
              <FolderKanban className="h-4 w-4 text-slate-500" />
              <span>Active Projects</span>
            </h2>
            <Link to="/projects" className="text-xs font-medium text-slate-600 hover:underline dark:text-slate-300">
              Open Studio →
            </Link>
          </div>
          {!cc || cc.activeProjects.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">
              No active projects right now. Promote a planned project or accept an idea in Project Studio.
            </p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100 dark:divide-slate-800">
              {cc.activeProjects.slice(0, 5).map((p) => (
                <li key={p.id} className="flex items-center justify-between gap-4 py-2.5 text-sm">
                  <div className="min-w-0">
                    <Link to={`/projects/${p.id}`} className="truncate font-medium hover:underline">
                      {p.title}
                    </Link>
                    <p className="text-xs text-slate-500">{p.health.explanation}</p>
                  </div>
                  <span className="shrink-0 rounded bg-slate-100 px-2 py-0.5 text-[11px] font-medium dark:bg-slate-800">
                    {p.health.level.replace("_", " ")}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>
          ),
          triage: (
            <section key="triage" className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold">Inbox & Ideas Triage</h2>
            <Link to="/capture" className="inline-flex items-center gap-1 text-xs font-medium text-slate-600 hover:underline dark:text-slate-300">
              <span>Triage</span>
              <ArrowRight className="h-3.5 w-3.5" />
            </Link>
          </div>

          {!cc || (cc.inboxSummary.recentItems.length === 0 && cc.recentIdeas.length === 0) ? (
            <p className="mt-3 text-sm text-slate-500">
              Your inbox and idea review queue are clear.
            </p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100 dark:divide-slate-800">
              {cc.inboxSummary.recentItems.slice(0, 3).map((item) => (
                <li key={item.id} className="flex items-center justify-between gap-4 py-2.5 text-sm">
                  <div className="min-w-0">
                    <p className="truncate font-medium">{item.title || item.rawContent}</p>
                    <p className="text-xs text-slate-500">Inbox · {item.captureType}</p>
                  </div>
                  <Link to="/capture" className="shrink-0 text-xs font-medium underline">
                    Review
                  </Link>
                </li>
              ))}
              {cc.recentIdeas.slice(0, 3).map((idea) => (
                <li key={idea.id} className="flex items-center justify-between gap-4 py-2.5 text-sm">
                  <div className="min-w-0">
                    <p className="truncate font-medium">{idea.title}</p>
                    <p className="text-xs text-slate-500">Idea · {idea.status}</p>
                  </div>
                  <Link to="/projects" className="shrink-0 text-xs font-medium underline">
                    Triage
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>
          ),
          research: (
            <section key="research" className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold">Recent Research</h2>
            <Link to="/knowledge" className="text-xs font-medium text-slate-600 hover:underline dark:text-slate-300">
              Open Knowledge Hub →
            </Link>
          </div>
          {!cc?.recentKnowledge || cc.recentKnowledge.length === 0 ? (
            <p className="mt-3 text-sm text-slate-500">
              No saved links, notes, or uploaded documents yet. Open Knowledge Hub to add research.
            </p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-100 dark:divide-slate-800">
              {cc.recentKnowledge.slice(0, 5).map((item) => (
                <li key={item.id} className="flex items-center justify-between gap-4 py-2.5 text-sm">
                  <div className="min-w-0">
                    <Link to={`/knowledge/${item.id}`} className="truncate font-medium hover:underline">
                      {item.title}
                    </Link>
                    <p className="text-xs text-slate-500">
                      {item.itemType}
                      {item.collectionName ? ` · ${item.collectionName}` : ""}
                      {item.sourceDomain ? ` · ${item.sourceDomain}` : ""}
                    </p>
                  </div>
                  <Link to={`/knowledge/${item.id}`} className="shrink-0 text-xs font-medium underline">
                    Open
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>
          ),
          finance: (
            <section key="finance" className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold">
              Finance ({cc?.financeSummary?.yearMonth ?? "This Month"})
            </h2>
            <Link to="/finance" className="text-xs font-medium text-slate-600 hover:underline dark:text-slate-300">
              Open Finance →
            </Link>
          </div>
          {!cc?.financeSummary ? (
            <p className="mt-3 text-sm text-slate-500">Loading month-to-date summary…</p>
          ) : (
            <div className="mt-3 grid grid-cols-3 gap-3 text-sm">
              <div className="rounded-lg bg-slate-50 p-3 dark:bg-slate-950">
                <p className="text-xs text-slate-500">Income</p>
                <p className="mt-1 font-semibold text-emerald-600">
                  {cc.financeSummary.currency} {cc.financeSummary.incomeTotal.toFixed(2)}
                </p>
              </div>
              <div className="rounded-lg bg-slate-50 p-3 dark:bg-slate-950">
                <p className="text-xs text-slate-500">Expense</p>
                <p className="mt-1 font-semibold text-rose-600">
                  {cc.financeSummary.currency} {cc.financeSummary.expenseTotal.toFixed(2)}
                </p>
              </div>
              <div className="rounded-lg bg-slate-50 p-3 dark:bg-slate-950">
                <p className="text-xs text-slate-500">Net Balance</p>
                <p className="mt-1 font-semibold">
                  {cc.financeSummary.currency} {cc.financeSummary.totalNetBalance.toFixed(2)}
                </p>
              </div>
            </div>
          )}
        </section>
          ),
        };

        return (
          <div className="grid gap-6 lg:grid-cols-2">
            {widgetOrder.filter((id) => !hiddenWidgets.has(id)).map((id) => widgets[id])}
          </div>
        );
      })()}
    </div>
  );
}
