import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  enqueueOfflineCapture,
  listOfflineCaptures,
  removeOfflineCapture,
  syncOfflineCaptures,
} from "@/features/capture/offlineQueue";
import { api } from "@/lib/api";

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    api: {
      ...actual.api,
      createInboxItem: vi.fn(),
    },
  };
});

describe("offlineQueue", () => {
  beforeEach(() => {
    const store = new Map<string, string>();
    Object.defineProperty(window, "localStorage", {
      value: {
        getItem: (k: string) => store.get(k) ?? null,
        setItem: (k: string, v: string) => store.set(k, v),
        removeItem: (k: string) => store.delete(k),
        clear: () => store.clear(),
      },
      configurable: true,
    });
    vi.clearAllMocks();
  });

  it("queues items offline, flags duplicate URL sync conflicts, and removes resolved items", async () => {
    const first = enqueueOfflineCapture({
      rawContent: "https://example.com/article",
      captureType: "LINK",
      sourceType: "QUICK_CAPTURE",
      tags: [],
    });
    expect(listOfflineCaptures()).toHaveLength(1);

    vi.mocked(api.createInboxItem).mockResolvedValueOnce({
      id: "inbox-dup-1",
      title: "Article",
      rawContent: "https://example.com/article",
      captureType: "LINK",
      sourceType: "QUICK_CAPTURE",
      sourceUrl: "https://example.com/article",
      normalizedUrl: "https://example.com/article",
      status: "INBOX",
      convertedEntityType: null,
      convertedEntityId: null,
      tags: [],
      duplicateMatches: [
        {
          id: "existing-1",
          title: "Existing",
          rawContent: "https://example.com/article",
          status: "INBOX",
          capturedAt: "2026-11-28T00:00:00Z",
        },
      ],
      capturedAt: "2026-11-28T00:00:00Z",
      updatedAt: "2026-11-28T00:00:00Z",
    });

    const result = await syncOfflineCaptures();
    expect(result.conflicts).toBe(1);
    const queued = listOfflineCaptures();
    expect(queued[0].status).toBe("CONFLICT");
    expect(queued[0].createdItemId).toBe("inbox-dup-1");

    removeOfflineCapture(first.id);
    expect(listOfflineCaptures()).toHaveLength(0);
  });
});
