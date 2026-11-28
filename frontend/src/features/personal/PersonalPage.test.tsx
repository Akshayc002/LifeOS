import { fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { PersonalPage } from "./PersonalPage";

function renderPersonal() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <PersonalPage />
    </QueryClientProvider>
  );
}

describe("PersonalPage", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders reminders, marks recurring reminder done, and displays next occurrence notice", async () => {
    const fetchMock = vi.fn().mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.startsWith("/api/v1/reminders") && (!init?.method || init.method === "GET")) {
        return {
          ok: true,
          status: 200,
          json: async () => [
            {
              id: "rem-1",
              title: "Pay Electricity Bill",
              notes: "BESCOM",
              remindAt: "2026-11-20T10:00:00Z",
              recurrence: "MONTHLY",
              status: "PENDING",
              linkedEntityType: null,
              linkedEntityId: null,
              completedAt: null,
              createdAt: "2026-11-01T10:00:00Z",
              updatedAt: "2026-11-01T10:00:00Z",
            },
          ],
        };
      }
      if (url === "/api/v1/reminders/rem-1" && init?.method === "PATCH") {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            reminder: {
              id: "rem-1",
              title: "Pay Electricity Bill",
              notes: "BESCOM",
              remindAt: "2026-11-20T10:00:00Z",
              recurrence: "MONTHLY",
              status: "DONE",
              linkedEntityType: null,
              linkedEntityId: null,
              completedAt: "2026-11-28T01:00:00Z",
              createdAt: "2026-11-01T10:00:00Z",
              updatedAt: "2026-11-28T01:00:00Z",
            },
            nextOccurrence: {
              id: "rem-2",
              title: "Pay Electricity Bill",
              notes: "BESCOM",
              remindAt: "2026-12-20T10:00:00Z",
              recurrence: "MONTHLY",
              status: "PENDING",
              linkedEntityType: null,
              linkedEntityId: null,
              completedAt: null,
              createdAt: "2026-11-28T01:00:00Z",
              updatedAt: "2026-11-28T01:00:00Z",
            },
          }),
        };
      }
      return { ok: false, status: 404, json: async () => ({}) };
    });

    vi.stubGlobal("fetch", fetchMock);
    renderPersonal();

    expect(await screen.findByText("Pay Electricity Bill")).toBeInTheDocument();
    expect(screen.getByText("Overdue")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Mark Pay Electricity Bill done" }));
    expect(await screen.findByText(/Next occurrence scheduled for/i)).toBeInTheDocument();
  });
});
