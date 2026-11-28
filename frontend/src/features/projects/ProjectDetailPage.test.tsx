import { fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ProjectDetailPage } from "./ProjectDetailPage";

function renderDetail() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={["/projects/proj-1"]}>
        <Routes>
          <Route path="/projects/:projectId" element={<ProjectDetailPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe("ProjectDetailPage", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders explained health, switches between List and Kanban views, and updates task status", async () => {
    const fetchMock = vi.fn().mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url === "/api/v1/projects/proj-1" && (!init?.method || init.method === "GET")) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            project: {
              id: "proj-1",
              title: "LifeOS v1",
              objective: "Daily loop",
              scope: null,
              status: "ACTIVE",
              priority: "HIGH",
              startDate: null,
              targetDate: null,
              sourceIdeaId: null,
              tags: [],
              health: {
                level: "AT_RISK",
                overdueCount: 1,
                blockedCount: 0,
                openTaskCount: 1,
                doneTaskCount: 0,
                daysSinceLastActivity: 1,
                explanation: "1 overdue task.",
              },
              lastActivityAt: "2026-11-28T00:00:00Z",
              createdAt: "2026-11-27T00:00:00Z",
              updatedAt: "2026-11-28T00:00:00Z",
            },
            milestones: [],
            tasks: [
              {
                id: "task-1",
                projectId: "proj-1",
                milestoneId: null,
                title: "Ship Kanban",
                description: null,
                status: "TODO",
                priority: "HIGH",
                dueAt: "2026-11-20T00:00:00Z",
                completedAt: null,
                recurrenceRule: null,
                sourceInboxItemId: null,
                tags: [],
                createdAt: "2026-11-27T00:00:00Z",
                updatedAt: "2026-11-27T00:00:00Z",
              },
            ],
            notes: [],
            activity: [],
          }),
        };
      }
      if (url === "/api/v1/tasks/task-1" && init?.method === "PATCH") {
        return { ok: true, status: 200, json: async () => ({}) };
      }
      return { ok: false, status: 404, json: async () => ({}) };
    });

    vi.stubGlobal("fetch", fetchMock);
    renderDetail();

    expect(await screen.findByText("LifeOS v1")).toBeInTheDocument();
    expect(screen.getByText("1 overdue task.")).toBeInTheDocument();
    expect(screen.getByText("Ship Kanban")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Kanban" }));
    expect(screen.getByRole("heading", { name: "In Progress" })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText("Move Ship Kanban"), { target: { value: "DONE" } });
    await vi.waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        "/api/v1/tasks/task-1",
        expect.objectContaining({ method: "PATCH" })
      );
    });
  });
});
