import { fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { CaptureInboxPage } from "./CaptureInboxPage";

function renderInbox() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <CaptureInboxPage onOpenQuickCapture={vi.fn()} />
    </QueryClientProvider>
  );
}

describe("CaptureInboxPage", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders captured items, duplicate URL warning, and requires delete confirmation", async () => {
    const fetchMock = vi.fn().mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.startsWith("/api/v1/capture/inbox") && (!init?.method || init.method === "GET")) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            content: [
              {
                id: "item-1",
                title: "Spring Security Docs",
                rawContent: "https://docs.spring.io/csrf",
                captureType: "LINK",
                status: "INBOX",
                sourceType: "QUICK_CAPTURE",
                sourceUrl: "https://docs.spring.io/csrf",
                normalizedUrl: "https://docs.spring.io/csrf",
                tags: [{ id: "t-1", name: "backend", normalizedName: "backend", color: null }],
                duplicateMatches: [
                  {
                    id: "item-0",
                    title: "Earlier link",
                    rawContent: "https://docs.spring.io/csrf",
                    status: "INBOX",
                    capturedAt: "2026-11-27T10:00:00Z",
                  },
                ],
                capturedAt: "2026-11-28T00:00:00Z",
                updatedAt: "2026-11-28T00:00:00Z",
              },
            ],
            number: 0,
            size: 30,
            totalElements: 1,
            totalPages: 1,
          }),
        };
      }
      if (url === "/api/v1/tags") {
        return {
          ok: true,
          status: 200,
          json: async () => [{ id: "t-1", name: "backend", normalizedName: "backend", color: null }],
        };
      }
      if (url === "/api/v1/capture/inbox/item-1" && init?.method === "DELETE") {
        return { ok: true, status: 204, json: async () => undefined };
      }
      return { ok: false, status: 404, json: async () => ({}) };
    });

    vi.stubGlobal("fetch", fetchMock);

    renderInbox();

    expect(await screen.findByText("Spring Security Docs")).toBeInTheDocument();
    expect(screen.getByText(/Possible duplicate URL/i)).toBeInTheDocument();
    expect(screen.getAllByText("#backend").length).toBeGreaterThanOrEqual(1);

    fireEvent.click(screen.getByRole("button", { name: "Delete" }));
    expect(screen.getByText(/Permanently delete this capture item/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Confirm delete" }));
    await vi.waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        "/api/v1/capture/inbox/item-1",
        expect.objectContaining({ method: "DELETE" })
      );
    });
  });
});
