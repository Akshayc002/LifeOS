import { KeyboardEvent, useEffect, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";
import { ArrowRight, Search, X } from "lucide-react";
import { api, type SearchEntityType, type SearchResultItemDto } from "@/lib/api";

interface SearchModalProps {
  open: boolean;
  onClose: () => void;
}

const FILTER_OPTIONS: { value: SearchEntityType | "ALL"; label: string }[] = [
  { value: "ALL", label: "All" },
  { value: "KNOWLEDGE_ITEM", label: "Knowledge" },
  { value: "FINANCE_TRANSACTION", label: "Finance" },
  { value: "PROJECT", label: "Projects" },
  { value: "TASK", label: "Tasks" },
  { value: "IDEA", label: "Ideas" },
  { value: "PROJECT_NOTE", label: "Notes" },
  { value: "REMINDER", label: "Reminders" },
  { value: "INBOX_ITEM", label: "Inbox" },
];

const TYPE_LABELS: Record<SearchEntityType, string> = {
  KNOWLEDGE_ITEM: "Knowledge",
  FINANCE_TRANSACTION: "Finance",
  PROJECT: "Project",
  TASK: "Task",
  IDEA: "Idea",
  PROJECT_NOTE: "Note",
  REMINDER: "Reminder",
  INBOX_ITEM: "Inbox",
};

const TYPE_CLASSES: Record<SearchEntityType, string> = {
  KNOWLEDGE_ITEM: "bg-violet-100 text-violet-800 dark:bg-violet-950/60 dark:text-violet-300",
  FINANCE_TRANSACTION: "bg-teal-100 text-teal-800 dark:bg-teal-950/60 dark:text-teal-300",
  PROJECT: "bg-indigo-100 text-indigo-800 dark:bg-indigo-950/60 dark:text-indigo-300",
  TASK: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300",
  IDEA: "bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300",
  PROJECT_NOTE: "bg-sky-100 text-sky-800 dark:bg-sky-950/60 dark:text-sky-300",
  REMINDER: "bg-rose-100 text-rose-800 dark:bg-rose-950/60 dark:text-rose-300",
  INBOX_ITEM: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
};

export function SearchModal({ open, onClose }: SearchModalProps) {
  const navigate = useNavigate();
  const inputRef = useRef<HTMLInputElement>(null);

  const [rawQuery, setRawQuery] = useState("");
  const [debouncedQuery, setDebouncedQuery] = useState("");
  const [selectedType, setSelectedType] = useState<SearchEntityType | "ALL">("ALL");
  const [activeIndex, setActiveIndex] = useState(0);

  useEffect(() => {
    if (open) {
      setTimeout(() => inputRef.current?.focus(), 0);
    } else {
      setRawQuery("");
      setDebouncedQuery("");
      setSelectedType("ALL");
      setActiveIndex(0);
    }
  }, [open]);

  useEffect(() => {
    const trimmed = rawQuery.trim();
    if (!trimmed) {
      setDebouncedQuery("");
      return;
    }
    const timer = window.setTimeout(() => {
      setDebouncedQuery(trimmed);
      setActiveIndex(0);
    }, 160);
    return () => window.clearTimeout(timer);
  }, [rawQuery]);

  const searchQuery = useQuery({
    queryKey: ["global-search", debouncedQuery, selectedType],
    queryFn: () =>
      api.globalSearch(debouncedQuery, selectedType === "ALL" ? undefined : [selectedType], 20),
    enabled: open && debouncedQuery.length > 0,
  });

  if (!open) {
    return null;
  }

  const results = searchQuery.data?.results ?? [];

  function openResult(item: SearchResultItemDto) {
    onClose();
    navigate(item.route);
  }

  function handleKeyDown(e: KeyboardEvent<HTMLDivElement>) {
    if (e.key === "Escape") {
      e.preventDefault();
      onClose();
      return;
    }
    if (results.length === 0) {
      return;
    }
    if (e.key === "ArrowDown") {
      e.preventDefault();
      setActiveIndex((prev) => (prev + 1) % results.length);
    } else if (e.key === "ArrowUp") {
      e.preventDefault();
      setActiveIndex((prev) => (prev - 1 + results.length) % results.length);
    } else if (e.key === "Enter" && results[activeIndex]) {
      e.preventDefault();
      openResult(results[activeIndex]);
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center bg-slate-950/50 p-4 pt-16 sm:pt-24"
      role="dialog"
      aria-modal="true"
      aria-label="Global search"
      onKeyDown={handleKeyDown}
    >
      <div className="fixed inset-0" onClick={onClose} />
      <div className="relative z-10 w-full max-w-2xl overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl dark:border-slate-800 dark:bg-slate-900">
        <div className="flex items-center gap-3 border-b border-slate-200 px-4 py-3 dark:border-slate-800">
          <Search className="h-4 w-4 shrink-0 text-slate-400" />
          <input
            ref={inputRef}
            type="text"
            value={rawQuery}
            onChange={(e) => setRawQuery(e.target.value)}
            placeholder="Search projects, tasks, ideas, notes, reminders, inbox…"
            aria-label="Search query"
            className="w-full bg-transparent text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none dark:text-slate-100"
          />
          <button
            type="button"
            onClick={onClose}
            aria-label="Close search"
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700 dark:hover:bg-slate-800 dark:hover:text-slate-200"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex flex-wrap gap-1.5 border-b border-slate-200 bg-slate-50/70 px-4 py-2 dark:border-slate-800 dark:bg-slate-950/40">
          {FILTER_OPTIONS.map((opt) => (
            <button
              key={opt.value}
              type="button"
              onClick={() => {
                setSelectedType(opt.value);
                setActiveIndex(0);
              }}
              className={`rounded-md px-2.5 py-1 text-xs font-medium transition ${
                selectedType === opt.value
                  ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                  : "text-slate-600 hover:bg-slate-200/70 dark:text-slate-400 dark:hover:bg-slate-800"
              }`}
            >
              {opt.label}
            </button>
          ))}
        </div>

        <div className="max-h-96 overflow-y-auto p-2">
          {!debouncedQuery && (
            <div className="px-4 py-8 text-center text-sm text-slate-500">
              Type keywords to search across all your LifeOS records using PostgreSQL Full-Text Search.
            </div>
          )}

          {debouncedQuery && searchQuery.isLoading && (
            <div className="px-4 py-8 text-center text-sm text-slate-500">Searching…</div>
          )}

          {debouncedQuery && searchQuery.isError && (
            <div className="px-4 py-6 text-center text-sm text-rose-600 dark:text-rose-400">
              Search failed. Please retry.
            </div>
          )}

          {debouncedQuery && searchQuery.data && results.length === 0 && (
            <div className="px-4 py-8 text-center text-sm text-slate-500">
              No matching records found for “{debouncedQuery}”.
            </div>
          )}

          {results.length > 0 && (
            <ul className="space-y-1">
              {results.map((item, idx) => {
                const selected = idx === activeIndex;
                return (
                  <li key={`${item.entityType}-${item.id}`}>
                    <button
                      type="button"
                      onClick={() => openResult(item)}
                      onMouseEnter={() => setActiveIndex(idx)}
                      className={`flex w-full items-start justify-between gap-3 rounded-xl px-3 py-2.5 text-left transition ${
                        selected
                          ? "bg-slate-100 dark:bg-slate-800"
                          : "hover:bg-slate-50 dark:hover:bg-slate-800/60"
                      }`}
                    >
                      <div className="min-w-0 flex-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span
                            className={`rounded px-1.5 py-0.5 text-[10px] font-semibold uppercase ${
                              TYPE_CLASSES[item.entityType]
                            }`}
                          >
                            {TYPE_LABELS[item.entityType]}
                          </span>
                          <span className="truncate text-sm font-medium text-slate-900 dark:text-slate-100">
                            {item.title}
                          </span>
                          {item.status && (
                            <span className="rounded bg-slate-200/70 px-1.5 py-0.5 text-[10px] font-medium text-slate-600 dark:bg-slate-700 dark:text-slate-300">
                              {item.status}
                            </span>
                          )}
                        </div>
                        {item.snippet && (
                          <p className="mt-1 line-clamp-2 text-xs text-slate-500 dark:text-slate-400">
                            {item.snippet}
                          </p>
                        )}
                      </div>
                      <ArrowRight className="mt-1 h-4 w-4 shrink-0 text-slate-400" />
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>

        <div className="flex items-center justify-between border-t border-slate-200 px-4 py-2 text-[11px] text-slate-500 dark:border-slate-800">
          <span>Use ↑ ↓ to navigate · Enter to open · Esc to close</span>
          {searchQuery.data && debouncedQuery && (
            <span>{searchQuery.data.totalCount} total matches</span>
          )}
        </div>
      </div>
    </div>
  );
}
