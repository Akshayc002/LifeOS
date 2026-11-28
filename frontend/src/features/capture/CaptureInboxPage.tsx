import { FormEvent, useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import {
  AlertTriangle,
  Archive,
  BookOpen,
  CheckCircle2,
  CheckSquare,
  CloudOff,
  ExternalLink,
  Inbox,
  Lightbulb,
  Pencil,
  Plus,
  RefreshCw,
  RotateCcw,
  Tag,
  Trash2,
} from "lucide-react";
import {
  ApiClientError,
  api,
  type CaptureType,
  type InboxItemDto,
  type InboxStatus,
} from "@/lib/api";
import {
  OFFLINE_QUEUE_EVENT,
  listOfflineCaptures,
  removeOfflineCapture,
  syncOfflineCaptures,
  type OfflineCaptureEntry,
} from "@/features/capture/offlineQueue";

interface CaptureInboxPageProps {
  onOpenQuickCapture: () => void;
}

const STATUS_TABS: { value: InboxStatus | "ALL"; label: string }[] = [
  { value: "INBOX", label: "Inbox" },
  { value: "PROCESSED", label: "Processed" },
  { value: "ARCHIVED", label: "Archived" },
  { value: "ALL", label: "All" },
];

const CAPTURE_TYPES: { value: CaptureType; label: string }[] = [
  { value: "UNCLASSIFIED", label: "Unclassified" },
  { value: "NOTE", label: "Note" },
  { value: "IDEA", label: "Idea" },
  { value: "TASK", label: "Task" },
  { value: "LINK", label: "Link" },
];

function isSafeHttpUrl(url: string | null): url is string {
  if (!url) return false;
  try {
    const parsed = new URL(url);
    return parsed.protocol === "http:" || parsed.protocol === "https:";
  } catch {
    return false;
  }
}

export function CaptureInboxPage({ onOpenQuickCapture }: CaptureInboxPageProps) {
  const queryClient = useQueryClient();

  const [statusFilter, setStatusFilter] = useState<InboxStatus | "ALL">("INBOX");
  const [typeFilter, setTypeFilter] = useState<CaptureType | "ALL">("ALL");
  const [tagFilter, setTagFilter] = useState<string | null>(null);
  const [inlineContent, setInlineContent] = useState("");
  const [inlineError, setInlineError] = useState<string | null>(null);
  const [inlineDuplicateCount, setInlineDuplicateCount] = useState<number>(0);

  const [editingId, setEditingId] = useState<string | null>(null);
  const [editTitle, setEditTitle] = useState("");
  const [editType, setEditType] = useState<CaptureType>("UNCLASSIFIED");
  const [editTags, setEditTags] = useState("");
  const [editError, setEditError] = useState<string | null>(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);
  const [offlineQueue, setOfflineQueue] = useState<OfflineCaptureEntry[]>(() => listOfflineCaptures());
  const [syncingQueue, setSyncingQueue] = useState(false);

  useEffect(() => {
    const refresh = () => setOfflineQueue(listOfflineCaptures());
    window.addEventListener(OFFLINE_QUEUE_EVENT, refresh);
    return () => window.removeEventListener(OFFLINE_QUEUE_EVENT, refresh);
  }, []);

  async function handleSyncQueue() {
    setSyncingQueue(true);
    try {
      await syncOfflineCaptures();
      await invalidateCaptureQueries();
    } finally {
      setSyncingQueue(false);
    }
  }

  const inboxQuery = useQuery({
    queryKey: ["inbox-items", statusFilter, typeFilter, tagFilter],
    queryFn: () =>
      api.listInbox({
        status: statusFilter,
        captureType: typeFilter,
        tag: tagFilter,
        page: 0,
        size: 30,
      }),
  });

  const tagsQuery = useQuery({
    queryKey: ["tags"],
    queryFn: api.listTags,
  });

  const invalidateCaptureQueries = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["inbox-items"] }),
      queryClient.invalidateQueries({ queryKey: ["inbox-summary"] }),
      queryClient.invalidateQueries({ queryKey: ["tags"] }),
    ]);
  };

  const quickAddMutation = useMutation({
    mutationFn: (rawContent: string) =>
      api.createInboxItem({
        rawContent,
        sourceType: "MANUAL",
      }),
    onSuccess: async (created) => {
      setInlineContent("");
      setInlineError(null);
      setInlineDuplicateCount(created.duplicateMatches.length);
      await invalidateCaptureQueries();
    },
    onError: (err) => {
      setInlineError(err instanceof ApiClientError ? err.message : "Failed to save capture.");
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({
      id,
      body,
    }: {
      id: string;
      body: { title?: string; captureType?: CaptureType; status?: InboxStatus; tags?: string[] };
    }) => api.updateInboxItem(id, body),
    onSuccess: async () => {
      setEditingId(null);
      setEditError(null);
      await invalidateCaptureQueries();
    },
    onError: (err) => {
      setEditError(err instanceof ApiClientError ? err.message : "Failed to update item.");
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => api.deleteInboxItem(id),
    onSuccess: async () => {
      setConfirmDeleteId(null);
      await invalidateCaptureQueries();
    },
  });

  const convertToIdeaMutation = useMutation({
    mutationFn: (id: string) => api.convertInboxToIdea(id),
    onSuccess: async () => {
      await Promise.all([
        invalidateCaptureQueries(),
        queryClient.invalidateQueries({ queryKey: ["ideas"] }),
      ]);
    },
  });

  const convertToTaskMutation = useMutation({
    mutationFn: (id: string) => api.convertInboxToTask(id),
    onSuccess: async () => {
      await Promise.all([
        invalidateCaptureQueries(),
        queryClient.invalidateQueries({ queryKey: ["tasks"] }),
      ]);
    },
  });

  const convertToKnowledgeMutation = useMutation({
    mutationFn: (id: string) => api.convertInboxToKnowledge(id),
    onSuccess: async () => {
      await Promise.all([
        invalidateCaptureQueries(),
        queryClient.invalidateQueries({ queryKey: ["knowledge-items"] }),
      ]);
    },
  });

  function handleInlineSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = inlineContent.trim();
    if (!trimmed) {
      setInlineError("Enter text or a URL to capture.");
      return;
    }
    setInlineDuplicateCount(0);
    quickAddMutation.mutate(trimmed);
  }

  function startEdit(item: InboxItemDto) {
    setEditingId(item.id);
    setEditTitle(item.title ?? "");
    setEditType(item.captureType);
    setEditTags(item.tags.map((t) => t.name).join(", "));
    setEditError(null);
  }

  function submitEdit(e: FormEvent, itemId: string) {
    e.preventDefault();
    const tags = editTags
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);
    updateMutation.mutate({
      id: itemId,
      body: {
        title: editTitle,
        captureType: editType,
        tags,
      },
    });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Universal Capture</p>
          <h1 className="text-2xl font-semibold tracking-tight">Capture Inbox</h1>
        </div>
        <button
          type="button"
          onClick={onOpenQuickCapture}
          className="inline-flex items-center gap-1.5 self-start rounded-lg bg-slate-900 px-3.5 py-2 text-sm font-medium text-white transition hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-slate-200"
        >
          <Plus className="h-4 w-4" />
          <span>Detailed Capture</span>
        </button>
      </div>

      {/* Fast inline capture */}
      <section className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <form onSubmit={handleInlineSubmit} className="flex flex-col gap-2 sm:flex-row">
          <label htmlFor="inline-capture-input" className="sr-only">
            Quick capture text or URL
          </label>
          <input
            id="inline-capture-input"
            type="text"
            value={inlineContent}
            onChange={(e) => setInlineContent(e.target.value)}
            placeholder="Capture a quick note, idea, task, or https:// link…"
            className="flex-1 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm outline-none focus:border-slate-900 focus:ring-2 focus:ring-slate-900/10 dark:border-slate-700 dark:bg-slate-950 dark:focus:border-slate-400"
          />
          <button
            type="submit"
            disabled={quickAddMutation.isPending}
            className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-slate-800 disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-slate-200"
          >
            {quickAddMutation.isPending ? "Saving…" : "Capture"}
          </button>
        </form>
        {inlineError && <p className="mt-2 text-xs text-rose-600 dark:text-rose-400">{inlineError}</p>}
        {inlineDuplicateCount > 0 && (
          <p className="mt-2 flex items-center gap-1.5 text-xs text-amber-700 dark:text-amber-300">
            <AlertTriangle className="h-3.5 w-3.5" />
            <span>
              Captured! This URL matches {inlineDuplicateCount} earlier item(s) in your inbox.
            </span>
          </p>
        )}
      </section>

      {offlineQueue.length > 0 && (
        <section className="rounded-xl border border-amber-200 bg-amber-50/70 p-4 dark:border-amber-900/60 dark:bg-amber-950/30">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-sm font-semibold text-amber-900 dark:text-amber-200">
              <CloudOff className="h-4 w-4" />
              <span>Offline Capture Queue &amp; Sync Conflicts ({offlineQueue.length})</span>
            </div>
            <button
              type="button"
              onClick={handleSyncQueue}
              disabled={syncingQueue}
              className="inline-flex items-center gap-1.5 rounded-lg bg-amber-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-amber-800 disabled:opacity-60 dark:bg-amber-200 dark:text-amber-950"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${syncingQueue ? "animate-spin" : ""}`} />
              {syncingQueue ? "Syncing…" : "Sync Now"}
            </button>
          </div>
          <ul className="mt-3 space-y-2">
            {offlineQueue.map((entry) => (
              <li
                key={entry.id}
                className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-amber-200/80 bg-white px-3 py-2 text-xs dark:border-amber-900/60 dark:bg-slate-900"
              >
                <div className="min-w-0 flex-1">
                  <p className="truncate font-medium text-slate-900 dark:text-slate-100">
                    {entry.payload.title || entry.payload.rawContent}
                  </p>
                  <p className="text-[11px] text-slate-500">
                    {entry.status} · Queued {new Date(entry.queuedAt).toLocaleString()}
                    {entry.conflictMessage ? ` — ${entry.conflictMessage}` : ""}
                  </p>
                </div>
                <div className="flex items-center gap-1.5">
                  {entry.status === "CONFLICT" && entry.createdItemId && (
                    <button
                      type="button"
                      onClick={async () => {
                        await api.deleteInboxItem(entry.createdItemId!);
                        removeOfflineCapture(entry.id);
                        await invalidateCaptureQueries();
                      }}
                      className="rounded border border-rose-300 px-2 py-1 text-[11px] font-medium text-rose-700 hover:bg-rose-50 dark:border-rose-800 dark:text-rose-300"
                    >
                      Delete Duplicate
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => removeOfflineCapture(entry.id)}
                    className="rounded border border-slate-200 px-2 py-1 text-[11px] font-medium text-slate-600 hover:bg-slate-100 dark:border-slate-700 dark:text-slate-300"
                  >
                    {entry.status === "CONFLICT" ? "Keep & Dismiss" : "Discard"}
                  </button>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {/* Filters */}
      <section className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Inbox status filter">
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

          <div className="flex items-center gap-2">
            <label htmlFor="type-filter" className="text-xs text-slate-500">
              Type
            </label>
            <select
              id="type-filter"
              value={typeFilter}
              onChange={(e) => setTypeFilter(e.target.value as CaptureType | "ALL")}
              className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
            >
              <option value="ALL">All types</option>
              {CAPTURE_TYPES.map((t) => (
                <option key={t.value} value={t.value}>
                  {t.label}
                </option>
              ))}
            </select>
          </div>
        </div>

        {tagsQuery.data && tagsQuery.data.length > 0 && (
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="flex items-center gap-1 text-xs text-slate-500">
              <Tag className="h-3.5 w-3.5" />
              Tags:
            </span>
            <button
              type="button"
              onClick={() => setTagFilter(null)}
              className={`rounded-md px-2 py-0.5 text-xs ${
                tagFilter === null
                  ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                  : "bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300"
              }`}
            >
              All
            </button>
            {tagsQuery.data.map((tag) => (
              <button
                key={tag.id}
                type="button"
                onClick={() => setTagFilter(tagFilter === tag.normalizedName ? null : tag.normalizedName)}
                className={`rounded-md px-2 py-0.5 text-xs ${
                  tagFilter === tag.normalizedName
                    ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                    : "bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300"
                }`}
              >
                #{tag.name}
              </button>
            ))}
          </div>
        )}
      </section>

      {/* Inbox List */}
      <section className="space-y-3">
        {inboxQuery.isLoading && (
          <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
            Loading capture items…
          </div>
        )}

        {inboxQuery.isError && (
          <div
            role="alert"
            className="rounded-xl border border-rose-200 bg-rose-50 p-5 text-sm text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300"
          >
            <p className="font-medium">Unable to load Capture Inbox.</p>
            <button
              type="button"
              onClick={() => inboxQuery.refetch()}
              className="mt-2 rounded-lg border border-rose-300 px-3 py-1 text-xs font-medium"
            >
              Retry
            </button>
          </div>
        )}

        {inboxQuery.data && inboxQuery.data.content.length === 0 && (
          <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center dark:border-slate-700 dark:bg-slate-900">
            <Inbox className="mx-auto h-8 w-8 text-slate-400" />
            <h2 className="mt-3 text-base font-semibold">Nothing here yet</h2>
            <p className="mt-1 text-sm text-slate-500">
              Capture an idea, task, note, or link above to keep everything in one reliable place.
            </p>
          </div>
        )}

        {inboxQuery.data &&
          inboxQuery.data.content.map((item) => {
            const isEditing = editingId === item.id;
            const isConfirmingDelete = confirmDeleteId === item.id;

            return (
              <article
                key={item.id}
                className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
              >
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                      {item.captureType}
                    </span>
                    <span className="rounded-md border border-slate-200 px-2 py-0.5 text-[11px] text-slate-500 dark:border-slate-700 dark:text-slate-400">
                      {item.status}
                    </span>
                    <span className="text-xs text-slate-400">
                      {new Date(item.capturedAt).toLocaleString()}
                    </span>
                  </div>

                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => (isEditing ? setEditingId(null) : startEdit(item))}
                      title="Classify or edit tags"
                      aria-label={`Edit ${item.title ?? "capture item"}`}
                      className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                    >
                      <Pencil className="h-4 w-4" />
                    </button>

                    {!item.convertedEntityId && (
                      <>
                        <button
                          type="button"
                          onClick={() => convertToIdeaMutation.mutate(item.id)}
                          disabled={convertToIdeaMutation.isPending || convertToTaskMutation.isPending}
                          title="Convert to Idea"
                          aria-label="Convert to Idea"
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
                        >
                          <Lightbulb className="h-3.5 w-3.5" />
                          <span className="hidden sm:inline">To Idea</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => convertToTaskMutation.mutate(item.id)}
                          disabled={convertToIdeaMutation.isPending || convertToTaskMutation.isPending}
                          title="Convert to Task"
                          aria-label="Convert to Task"
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
                        >
                          <CheckSquare className="h-3.5 w-3.5" />
                          <span className="hidden sm:inline">To Task</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => convertToKnowledgeMutation.mutate(item.id)}
                          disabled={convertToKnowledgeMutation.isPending}
                          title="Save to Knowledge Hub"
                          aria-label="To Knowledge"
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
                        >
                          <BookOpen className="h-3.5 w-3.5" />
                          <span className="hidden sm:inline">To Knowledge</span>
                        </button>
                      </>
                    )}

                    {item.status === "INBOX" && (
                      <button
                        type="button"
                        onClick={() => updateMutation.mutate({ id: item.id, body: { status: "PROCESSED" } })}
                        title="Mark processed"
                        aria-label="Mark processed"
                        className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-emerald-600 dark:hover:bg-slate-800"
                      >
                        <CheckCircle2 className="h-4 w-4" />
                      </button>
                    )}

                    {item.status !== "ARCHIVED" ? (
                      <button
                        type="button"
                        onClick={() => updateMutation.mutate({ id: item.id, body: { status: "ARCHIVED" } })}
                        title="Archive"
                        aria-label="Archive"
                        className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                      >
                        <Archive className="h-4 w-4" />
                      </button>
                    ) : (
                      <button
                        type="button"
                        onClick={() => updateMutation.mutate({ id: item.id, body: { status: "INBOX" } })}
                        title="Restore to Inbox"
                        aria-label="Restore to Inbox"
                        className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                      >
                        <RotateCcw className="h-4 w-4" />
                      </button>
                    )}

                    <button
                      type="button"
                      onClick={() => setConfirmDeleteId(isConfirmingDelete ? null : item.id)}
                      title="Delete"
                      aria-label="Delete"
                      className="rounded-lg p-1.5 text-slate-500 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>

                {item.title && <h3 className="mt-2 text-base font-semibold">{item.title}</h3>}
                <p className="mt-1.5 whitespace-pre-wrap text-sm text-slate-700 dark:text-slate-300">
                  {item.rawContent}
                </p>

                {isSafeHttpUrl(item.sourceUrl) && (
                  <a
                    href={item.sourceUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="mt-2 inline-flex items-center gap-1 text-xs font-medium text-sky-600 hover:underline dark:text-sky-400"
                  >
                    <ExternalLink className="h-3.5 w-3.5" />
                    <span className="truncate max-w-md">{item.sourceUrl}</span>
                  </a>
                )}

                {item.duplicateMatches.length > 0 && (
                  <div className="mt-2.5 flex items-center gap-1.5 rounded-lg border border-amber-200 bg-amber-50 px-2.5 py-1.5 text-xs text-amber-800 dark:border-amber-900/60 dark:bg-amber-950/40 dark:text-amber-200">
                    <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
                    <span>
                      Possible duplicate URL ({item.duplicateMatches.length} matching capture
                      {item.duplicateMatches.length > 1 ? "s" : ""})
                    </span>
                  </div>
                )}

                {item.convertedEntityType === "IDEA" && item.convertedEntityId && (
                  <div className="mt-2.5 flex items-center justify-between rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs text-emerald-800 dark:border-emerald-900/60 dark:bg-emerald-950/40 dark:text-emerald-200">
                    <span>Converted to Idea (original capture preserved)</span>
                    <Link to="/projects" className="font-medium underline hover:no-underline">
                      Open Ideas →
                    </Link>
                  </div>
                )}

                {item.convertedEntityType === "TASK" && item.convertedEntityId && (
                  <div className="mt-2.5 flex items-center justify-between rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs text-emerald-800 dark:border-emerald-900/60 dark:bg-emerald-950/40 dark:text-emerald-200">
                    <span>Converted to Task (original capture preserved)</span>
                    <Link to="/projects" className="font-medium underline hover:no-underline">
                      Open Tasks →
                    </Link>
                  </div>
                )}

                {item.convertedEntityType === "KNOWLEDGE_ITEM" && item.convertedEntityId && (
                  <div className="mt-2.5 flex items-center justify-between rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs text-emerald-800 dark:border-emerald-900/60 dark:bg-emerald-950/40 dark:text-emerald-200">
                    <span>Saved to Knowledge Hub (original capture preserved)</span>
                    <Link
                      to={`/knowledge/${item.convertedEntityId}`}
                      className="font-medium underline hover:no-underline"
                    >
                      Open Knowledge Item →
                    </Link>
                  </div>
                )}

                {item.tags.length > 0 && (
                  <div className="mt-3 flex flex-wrap gap-1.5">
                    {item.tags.map((tag) => (
                      <button
                        key={tag.id}
                        type="button"
                        onClick={() => setTagFilter(tag.normalizedName)}
                        className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-700 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300"
                      >
                        #{tag.name}
                      </button>
                    ))}
                  </div>
                )}

                {isConfirmingDelete && (
                  <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200">
                    <span>Permanently delete this capture item? This is recorded in the audit log.</span>
                    <div className="flex gap-2">
                      <button
                        type="button"
                        onClick={() => setConfirmDeleteId(null)}
                        className="rounded border border-rose-300 px-2.5 py-1 font-medium"
                      >
                        Cancel
                      </button>
                      <button
                        type="button"
                        onClick={() => deleteMutation.mutate(item.id)}
                        disabled={deleteMutation.isPending}
                        className="rounded bg-rose-600 px-2.5 py-1 font-medium text-white hover:bg-rose-700"
                      >
                        {deleteMutation.isPending ? "Deleting…" : "Confirm delete"}
                      </button>
                    </div>
                  </div>
                )}

                {isEditing && (
                  <form
                    onSubmit={(e) => submitEdit(e, item.id)}
                    className="mt-3 space-y-3 rounded-lg border border-slate-200 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-950"
                  >
                    {editError && <p className="text-xs text-rose-600">{editError}</p>}
                    <div className="grid gap-3 sm:grid-cols-3">
                      <div>
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                          Title
                        </label>
                        <input
                          type="text"
                          value={editTitle}
                          onChange={(e) => setEditTitle(e.target.value)}
                          placeholder="Add title"
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                          Type
                        </label>
                        <select
                          value={editType}
                          onChange={(e) => setEditType(e.target.value as CaptureType)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        >
                          {CAPTURE_TYPES.map((t) => (
                            <option key={t.value} value={t.value}>
                              {t.label}
                            </option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                          Tags (comma-separated)
                        </label>
                        <input
                          type="text"
                          value={editTags}
                          onChange={(e) => setEditTags(e.target.value)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                    </div>
                    <div className="flex justify-end gap-2">
                      <button
                        type="button"
                        onClick={() => setEditingId(null)}
                        className="rounded border border-slate-300 px-3 py-1 text-xs font-medium dark:border-slate-700"
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        disabled={updateMutation.isPending}
                        className="rounded bg-slate-900 px-3 py-1 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
                      >
                        {updateMutation.isPending ? "Saving…" : "Save changes"}
                      </button>
                    </div>
                  </form>
                )}
              </article>
            );
          })}
      </section>
    </div>
  );
}
