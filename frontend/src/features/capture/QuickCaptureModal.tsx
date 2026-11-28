import { FormEvent, useEffect, useRef, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertTriangle, X } from "lucide-react";
import {
  ApiClientError,
  api,
  type CaptureType,
  type InboxItemDto,
} from "@/lib/api";
import { enqueueOfflineCapture } from "@/features/capture/offlineQueue";

interface QuickCaptureModalProps {
  open: boolean;
  onClose: () => void;
  onCaptured?: (item: InboxItemDto) => void;
}

const QUICK_TYPES: { value: CaptureType; label: string }[] = [
  { value: "UNCLASSIFIED", label: "General" },
  { value: "IDEA", label: "Idea" },
  { value: "TASK", label: "Task" },
  { value: "NOTE", label: "Note" },
  { value: "LINK", label: "Link" },
];

export function QuickCaptureModal({ open, onClose, onCaptured }: QuickCaptureModalProps) {
  const queryClient = useQueryClient();
  const contentRef = useRef<HTMLTextAreaElement | null>(null);

  const [captureType, setCaptureType] = useState<CaptureType>("UNCLASSIFIED");
  const [title, setTitle] = useState("");
  const [rawContent, setRawContent] = useState("");
  const [sourceUrl, setSourceUrl] = useState("");
  const [tagInput, setTagInput] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [offlineQueuedNotice, setOfflineQueuedNotice] = useState<string | null>(null);
  const [savedWithDuplicates, setSavedWithDuplicates] = useState<InboxItemDto | null>(null);

  const tagsQuery = useQuery({
    queryKey: ["tags"],
    queryFn: api.listTags,
    enabled: open,
  });

  useEffect(() => {
    if (open) {
      setError(null);
      setOfflineQueuedNotice(null);
      setSavedWithDuplicates(null);
      setTimeout(() => contentRef.current?.focus(), 0);
    }
  }, [open]);

  if (!open) {
    return null;
  }

  function resetForm() {
    setCaptureType("UNCLASSIFIED");
    setTitle("");
    setRawContent("");
    setSourceUrl("");
    setTagInput("");
    setError(null);
    setOfflineQueuedNotice(null);
    setSavedWithDuplicates(null);
  }

  function handleClose() {
    resetForm();
    onClose();
  }

  function addSuggestedTag(name: string) {
    const existing = tagInput
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
    if (!existing.some((t) => t.toLowerCase() === name.toLowerCase())) {
      setTagInput([...existing, name].join(", "));
    }
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);

    const trimmedContent = rawContent.trim();
    if (!trimmedContent) {
      setError("Enter a note, idea, task, or URL to capture.");
      return;
    }

    const tags = tagInput
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);

    const payload = {
      title: title.trim() || undefined,
      rawContent: trimmedContent,
      captureType,
      sourceType: "QUICK_CAPTURE" as const,
      sourceUrl: sourceUrl.trim() || undefined,
      tags,
    };

    if (typeof navigator !== "undefined" && !navigator.onLine) {
      enqueueOfflineCapture(payload);
      resetForm();
      setOfflineQueuedNotice("Offline detected: saved to local capture queue. It will sync automatically when back online.");
      return;
    }

    setSubmitting(true);
    try {
      const created = await api.createInboxItem(payload);

      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["inbox-items"] }),
        queryClient.invalidateQueries({ queryKey: ["inbox-summary"] }),
        queryClient.invalidateQueries({ queryKey: ["tags"] }),
      ]);

      onCaptured?.(created);

      if (created.duplicateMatches.length > 0) {
        setSavedWithDuplicates(created);
        setTitle("");
        setRawContent("");
        setSourceUrl("");
        setTagInput("");
      } else {
        handleClose();
      }
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        enqueueOfflineCapture(payload);
        resetForm();
        setOfflineQueuedNotice("Network unavailable: saved to offline capture queue for automatic sync.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-slate-950/50 p-0 sm:items-center sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Quick Capture"
    >
      <div className="w-full max-w-lg rounded-t-2xl border border-slate-200 bg-white p-5 shadow-xl dark:border-slate-800 dark:bg-slate-900 sm:rounded-2xl sm:p-6">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Universal Capture</p>
            <h2 className="text-lg font-semibold">Capture to Inbox</h2>
          </div>
          <button
            type="button"
            onClick={handleClose}
            aria-label="Close Quick Capture"
            className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {offlineQueuedNotice && (
          <div className="mt-4 rounded-lg border border-sky-200 bg-sky-50 px-3 py-2 text-xs font-medium text-sky-800 dark:border-sky-900/60 dark:bg-sky-950/40 dark:text-sky-200">
            {offlineQueuedNotice}
          </div>
        )}

        {savedWithDuplicates ? (
          <div className="mt-4 space-y-4">
            <div className="rounded-lg border border-amber-200 bg-amber-50 p-3.5 text-sm text-amber-900 dark:border-amber-900/60 dark:bg-amber-950/40 dark:text-amber-200">
              <div className="flex items-center gap-2 font-medium">
                <AlertTriangle className="h-4 w-4 shrink-0" />
                <span>Saved, with a duplicate URL notice</span>
              </div>
              <p className="mt-1 text-xs">
                This URL matches {savedWithDuplicates.duplicateMatches.length} earlier capture(s). Nothing was deleted.
              </p>
              <ul className="mt-2 space-y-1 text-xs">
                {savedWithDuplicates.duplicateMatches.slice(0, 3).map((m) => (
                  <li key={m.id} className="truncate">
                    • {m.title || m.rawContent} ({m.status})
                  </li>
                ))}
              </ul>
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={handleClose}
                className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white dark:bg-slate-100 dark:text-slate-900"
              >
                Done
              </button>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="mt-4 space-y-3.5">
            <div className="flex flex-wrap gap-1.5" role="group" aria-label="Capture type">
              {QUICK_TYPES.map((option) => (
                <button
                  key={option.value}
                  type="button"
                  onClick={() => setCaptureType(option.value)}
                  className={`rounded-lg px-2.5 py-1 text-xs font-medium transition ${
                    captureType === option.value
                      ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                      : "border border-slate-200 bg-slate-50 text-slate-600 hover:bg-slate-100 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-300"
                  }`}
                >
                  {option.label}
                </button>
              ))}
            </div>

            {error && (
              <div
                role="alert"
                className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300"
              >
                {error}
              </div>
            )}

            <div>
              <label htmlFor="quick-capture-content" className="sr-only">
                Capture content
              </label>
              <textarea
                id="quick-capture-content"
                ref={contentRef}
                rows={3}
                value={rawContent}
                onChange={(e) => setRawContent(e.target.value)}
                placeholder="Write a thought, idea, task, or paste an https:// link…"
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm outline-none focus:border-slate-900 focus:ring-2 focus:ring-slate-900/10 dark:border-slate-700 dark:bg-slate-950 dark:focus:border-slate-400"
              />
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label htmlFor="quick-capture-title" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Title (optional)
                </label>
                <input
                  id="quick-capture-title"
                  type="text"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="Short label"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </div>

              <div>
                <label htmlFor="quick-capture-url" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Link URL (optional)
                </label>
                <input
                  id="quick-capture-url"
                  type="url"
                  value={sourceUrl}
                  onChange={(e) => setSourceUrl(e.target.value)}
                  placeholder="https://…"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </div>
            </div>

            <div>
              <label htmlFor="quick-capture-tags" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Tags (comma-separated)
              </label>
              <input
                id="quick-capture-tags"
                type="text"
                value={tagInput}
                onChange={(e) => setTagInput(e.target.value)}
                placeholder="e.g. lifeos, finance, reading"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
              {tagsQuery.data && tagsQuery.data.length > 0 && (
                <div className="mt-1.5 flex flex-wrap gap-1">
                  {tagsQuery.data.slice(0, 8).map((tag) => (
                    <button
                      key={tag.id}
                      type="button"
                      onClick={() => addSuggestedTag(tag.name)}
                      className="rounded bg-slate-100 px-2 py-0.5 text-[11px] text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300"
                    >
                      + {tag.name}
                    </button>
                  ))}
                </div>
              )}
            </div>

            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={handleClose}
                className="rounded-lg border border-slate-200 px-3.5 py-2 text-sm font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={submitting}
                className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-slate-800 disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900 dark:hover:bg-slate-200"
              >
                {submitting ? "Saving…" : "Save to Inbox"}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
