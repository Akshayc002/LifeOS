import { fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ProjectsStudioPage } from "./ProjectsStudioPage";

function renderStudio() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <ProjectsStudioPage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe("ProjectsStudioPage", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("renders accepted ideas and converts one to a project", async () => {
    const fetchMock = vi.fn().mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.startsWith("/api/v1/ideas?") && (!init?.method || init.method === "GET")) {
        return {
          ok: true,
          status: 200,
          json: async () => ({
            content: [
              {
                id: "idea-1",
                title: "UPI CSV Parser",
                description: "Parse bank statements",
                problemStatement: "Manual tracking is slow",
                targetUser: "Personal",
                potentialValue: "High",
                effortEstimate: "MEDIUM",
                status: "ACCEPTED",
                sourceInboxItemId: "inbox-1",
                convertedProjectId: null,
                tags: [{ id: "t-1", name: "finance", normalizedName: "finance", color: null }],
                createdAt: "2026-11-28T00:00:00Z",
                updatedAt: "2026-11-28T00:00:00Z",
              },
            ],
            number: 0,
            size: 50,
            totalElements: 1,
            totalPages: 1,
          }),
        };
      }
      if (url.startsWith("/api/v1/projects")) {
        return {
          ok: true,
          status: 200,
          json: async () => [],
        };
      }
      if (url.startsWith("/api/v1/tasks")) {
        return {
          ok: true,
          status: 200,
          json: async () => [],
        };
      }
      if (url === "/api/v1/ideas/idea-1/convert-to-project" && init?.method === "POST") {
        return {
          ok: true,
          status: 201,
          json: async () => ({
            id: "proj-1",
            title: "UPI CSV Parser",
            objective: "Manual tracking is slow",
            scope: "Parse bank statements",
            status: "PLANNED",
            priority: "HIGH",
            startDate: null,
            targetDate: null,
            sourceIdeaId: "idea-1",
            tags: [],
            health: {
              level: "HEALTHY",
              overdueCount: 0,
              blockedCount: 0,
              openTaskCount: 0,
              doneTaskCount: 0,
              daysSinceLastActivity: 0,
              explanation: "On track: 0 overdue tasks, active within 0 days.",
            },
            lastActivityAt: "2026-11-28T00:00:00Z",
            createdAt: "2026-11-28T00:00:00Z",
            updatedAt: "2026-11-28T00:00:00Z",
          }),
        };
      }
      return { ok: false, status: 404, json: async () => ({}) };
    });

    vi.stubGlobal("fetch", fetchMock);

    renderStudio();

    fireEvent.click(await screen.findByRole("tab", { name: "Ideas Backlog" }));
    expect(await screen.findByText("UPI CSV Parser")).toBeInTheDocument();
    expect(screen.getByText("From Inbox")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Convert to Project" }));
    fireEvent.click(screen.getByRole("button", { name: "Create Project" }));

    await vi.waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        "/api/v1/ideas/idea-1/convert-to-project",
        expect.objectContaining({ method: "POST" })
      );
    });
  });
});
