import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Bell, CheckCircle2, Plus, Repeat, Trash2, XCircle } from "lucide-react";
import {
  ApiClientError,
  api,
  type ReminderDto,
  type ReminderRecurrence,
  type ReminderStatus,
} from "@/lib/api";

const STATUS_TABS: { value: ReminderStatus | "ALL"; label: string }[] = [
  { value: "PENDING", label: "Pending" },
  { value: "DONE", label: "Done" },
  { value: "DISMISSED", label: "Dismissed" },
  { value: "ALL", label: "All" },
];

const RECURRENCES: { value: ReminderRecurrence; label: string }[] = [
  { value: "NONE", label: "One-time" },
  { value: "DAILY", label: "Daily" },
  { value: "WEEKLY", label: "Weekly" },
  { value: "MONTHLY", label: "Monthly" },
];

function defaultRemindAtLocal(): string {
  const date = new Date(Date.now() + 60 * 60 * 1000);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function isOverdue(reminder: ReminderDto): boolean {
  return reminder.status === "PENDING" && new Date(reminder.remindAt).getTime() < Date.now();
}

export function PersonalPage() {
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState<ReminderStatus | "ALL">("PENDING");
  const [title, setTitle] = useState("");
  const [notes, setNotes] = useState("");
  const [remindAtLocal, setRemindAtLocal] = useState(defaultRemindAtLocal);
  const [recurrence, setRecurrence] = useState<ReminderRecurrence>("NONE");
  const [formError, setFormError] = useState<string | null>(null);
  const [recurringNotice, setRecurringNotice] = useState<string | null>(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);

  const remindersQuery = useQuery({
    queryKey: ["reminders", statusFilter],
    queryFn: () => api.listReminders(statusFilter),
  });

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["reminders"] }),
      queryClient.invalidateQueries({ queryKey: ["command-center"] }),
    ]);
  };

  const createMutation = useMutation({
    mutationFn: api.createReminder,
    onSuccess: async () => {
      setTitle("");
      setNotes("");
      setRemindAtLocal(defaultRemindAtLocal());
      setRecurrence("NONE");
      setFormError(null);
      await invalidateAll();
    },
    onError: (err) => {
      setFormError(err instanceof ApiClientError ? err.message : "Failed to create reminder.");
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: ReminderStatus }) =>
      api.updateReminder(id, { status }),
    onSuccess: async (res) => {
      if (res.nextOccurrence) {
        setRecurringNotice(
          `Completed "${res.reminder.title}". Next occurrence scheduled for ${new Date(
            res.nextOccurrence.remindAt
          ).toLocaleString()}.`
        );
      } else {
        setRecurringNotice(null);
      }
      await invalidateAll();
    },
  });

  const deleteMutation = useMutation({
    mutationFn: api.deleteReminder,
    onSuccess: async () => {
      setConfirmDeleteId(null);
      await invalidateAll();
    },
  });

  function handleCreateSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!title.trim()) {
      setFormError("Reminder title is required.");
      return;
    }
    const parsedDate = new Date(remindAtLocal);
    if (Number.isNaN(parsedDate.getTime())) {
      setFormError("Select a valid reminder date and time.");
      return;
    }

    createMutation.mutate({
      title: title.trim(),
      notes: notes.trim() || undefined,
      remindAt: parsedDate.toISOString(),
      recurrence,
    });
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Personal Life</p>
        <h1 className="text-2xl font-semibold tracking-tight">Reminders</h1>
      </div>

      {/* Create Reminder */}
      <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-base font-semibold">Add Reminder</h2>
        {formError && (
          <div
            role="alert"
            className="mt-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300"
          >
            {formError}
          </div>
        )}

        <form onSubmit={handleCreateSubmit} className="mt-4 grid gap-3 sm:grid-cols-4">
          <div className="sm:col-span-2">
            <label htmlFor="reminder-title" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Title *
            </label>
            <input
              id="reminder-title"
              type="text"
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. Pay broadband bill"
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>

          <div>
            <label htmlFor="reminder-at" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Remind at *
            </label>
            <input
              id="reminder-at"
              type="datetime-local"
              required
              value={remindAtLocal}
              onChange={(e) => setRemindAtLocal(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
            />
          </div>

          <div>
            <label htmlFor="reminder-recurrence" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Repeat
            </label>
            <select
              id="reminder-recurrence"
              value={recurrence}
              onChange={(e) => setRecurrence(e.target.value as ReminderRecurrence)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
            >
              {RECURRENCES.map((r) => (
                <option key={r.value} value={r.value}>
                  {r.label}
                </option>
              ))}
            </select>
          </div>

          <div className="sm:col-span-3">
            <label htmlFor="reminder-notes" className="sr-only">
              Notes
            </label>
            <input
              id="reminder-notes"
              type="text"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Optional notes…"
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>

          <button
            type="submit"
            disabled={createMutation.isPending}
            className="inline-flex items-center justify-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900"
          >
            <Plus className="h-3.5 w-3.5" />
            <span>{createMutation.isPending ? "Saving…" : "Add Reminder"}</span>
          </button>
        </form>
      </section>

      {recurringNotice && (
        <div className="flex items-center justify-between gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs text-emerald-800 dark:border-emerald-900/60 dark:bg-emerald-950/40 dark:text-emerald-200">
          <span>{recurringNotice}</span>
          <button type="button" onClick={() => setRecurringNotice(null)} className="underline">
            Dismiss
          </button>
        </div>
      )}

      {/* Status Filter */}
      <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Reminder status filter">
        {STATUS_TABS.map((tab) => (
          <button
            key={tab.value}
            type="button"
            role="tab"
            aria-selected={statusFilter === tab.value}
            onClick={() => setStatusFilter(tab.value)}
            className={`rounded-lg px-3 py-1.5 text-xs font-medium transition ${
              statusFilter === tab.value
                ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                : "border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-300"
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* Reminders List */}
      <section className="space-y-2.5">
        {remindersQuery.isLoading && (
          <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
            Loading reminders…
          </div>
        )}

        {remindersQuery.isError && (
          <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-5 text-sm text-rose-700">
            Unable to load reminders.
          </div>
        )}

        {remindersQuery.data && remindersQuery.data.length === 0 && (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center dark:border-slate-700 dark:bg-slate-900">
            <Bell className="mx-auto h-8 w-8 text-slate-400" />
            <h2 className="mt-3 text-base font-semibold">No reminders here</h2>
            <p className="mt-1 text-sm text-slate-500">
              Schedule one-time or recurring reminders above to see them in your Command Center.
            </p>
          </div>
        )}

        {remindersQuery.data &&
          remindersQuery.data.map((reminder) => {
            const overdue = isOverdue(reminder);
            return (
              <article
                key={reminder.id}
                className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                        {reminder.status}
                      </span>
                      {overdue && (
                        <span className="rounded-md bg-rose-100 px-2 py-0.5 text-[11px] font-medium text-rose-700 dark:bg-rose-950/60 dark:text-rose-300">
                          Overdue
                        </span>
                      )}
                      {reminder.recurrence !== "NONE" && (
                        <span className="inline-flex items-center gap-1 rounded-md border border-slate-200 px-2 py-0.5 text-[11px] text-slate-600 dark:border-slate-700 dark:text-slate-300">
                          <Repeat className="h-3 w-3" />
                          {reminder.recurrence}
                        </span>
                      )}
                      <span className="text-xs text-slate-500">
                        {new Date(reminder.remindAt).toLocaleString()}
                      </span>
                    </div>
                    <h3 className={`mt-1.5 text-base font-semibold ${reminder.status === "DONE" ? "line-through text-slate-400" : ""}`}>
                      {reminder.title}
                    </h3>
                    {reminder.notes && (
                      <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{reminder.notes}</p>
                    )}
                  </div>

                  <div className="flex items-center gap-1">
                    {reminder.status === "PENDING" && (
                      <>
                        <button
                          type="button"
                          onClick={() => updateMutation.mutate({ id: reminder.id, status: "DONE" })}
                          title="Mark done"
                          aria-label={`Mark ${reminder.title} done`}
                          className="rounded-lg p-1.5 text-slate-500 hover:bg-emerald-50 hover:text-emerald-600 dark:hover:bg-emerald-950/40"
                        >
                          <CheckCircle2 className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => updateMutation.mutate({ id: reminder.id, status: "DISMISSED" })}
                          title="Dismiss"
                          aria-label={`Dismiss ${reminder.title}`}
                          className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                        >
                          <XCircle className="h-4 w-4" />
                        </button>
                      </>
                    )}
                    <button
                      type="button"
                      onClick={() => setConfirmDeleteId(confirmDeleteId === reminder.id ? null : reminder.id)}
                      title="Delete"
                      aria-label={`Delete ${reminder.title}`}
                      className="rounded-lg p-1.5 text-slate-500 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>

                {confirmDeleteId === reminder.id && (
                  <div className="mt-3 flex items-center justify-between rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200">
                    <span>Delete this reminder?</span>
                    <div className="flex gap-2">
                      <button type="button" onClick={() => setConfirmDeleteId(null)} className="underline">
                        Cancel
                      </button>
                      <button
                        type="button"
                        onClick={() => deleteMutation.mutate(reminder.id)}
                        className="rounded bg-rose-600 px-2.5 py-1 font-medium text-white"
                      >
                        Confirm delete
                      </button>
                    </div>
                  </div>
                )}
              </article>
            );
          })}
      </section>
    </div>
  );
}
