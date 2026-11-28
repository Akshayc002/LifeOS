import { ApiClientError, api } from "@/lib/api";

export type OfflineInboxPayload = Parameters<typeof api.createInboxItem>[0];

export interface OfflineCaptureEntry {
  id: string;
  payload: OfflineInboxPayload;
  queuedAt: string;
  status: "PENDING" | "CONFLICT" | "FAILED";
  conflictMessage?: string;
  createdItemId?: string;
}

const STORAGE_KEY = "lifeos.offlineCaptureQueue.v1";
export const OFFLINE_QUEUE_EVENT = "lifeos-offline-queue-changed";

function notifyQueueChanged() {
  if (typeof window !== "undefined") {
    window.dispatchEvent(new CustomEvent(OFFLINE_QUEUE_EVENT));
  }
}

export function listOfflineCaptures(): OfflineCaptureEntry[] {
  if (typeof window === "undefined" || !("localStorage" in window)) return [];
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function saveOfflineCaptures(items: OfflineCaptureEntry[]) {
  if (typeof window === "undefined" || !("localStorage" in window)) return;
  window.localStorage.setItem(STORAGE_KEY, JSON.stringify(items));
  notifyQueueChanged();
}

export function enqueueOfflineCapture(payload: OfflineInboxPayload): OfflineCaptureEntry {
  const entry: OfflineCaptureEntry = {
    id: `offline-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    payload,
    queuedAt: new Date().toISOString(),
    status: "PENDING",
  };
  saveOfflineCaptures([entry, ...listOfflineCaptures()]);
  return entry;
}

export function removeOfflineCapture(id: string) {
  saveOfflineCaptures(listOfflineCaptures().filter((item) => item.id !== id));
}

export async function syncOfflineCaptures(): Promise<{ synced: number; conflicts: number; failed: number }> {
  const current = listOfflineCaptures();
  if (current.length === 0) return { synced: 0, conflicts: 0, failed: 0 };

  let synced = 0;
  let conflicts = 0;
  let failed = 0;
  const remaining: OfflineCaptureEntry[] = [];

  for (const entry of current) {
    if (entry.status === "CONFLICT") {
      remaining.push(entry);
      conflicts++;
      continue;
    }
    try {
      const created = await api.createInboxItem(entry.payload);
      if (created.duplicateMatches && created.duplicateMatches.length > 0) {
        remaining.push({
          ...entry,
          status: "CONFLICT",
          createdItemId: created.id,
          conflictMessage: `Synced, but matches ${created.duplicateMatches.length} existing item(s) with the same URL.`,
        });
        conflicts++;
      } else {
        synced++;
      }
    } catch (err) {
      if (err instanceof ApiClientError) {
        remaining.push({
          ...entry,
          status: "FAILED",
          conflictMessage: err.message,
        });
        failed++;
      } else {
        // Network still offline — keep as PENDING
        remaining.push({ ...entry, status: "PENDING" });
      }
    }
  }

  saveOfflineCaptures(remaining);
  return { synced, conflicts, failed };
}
