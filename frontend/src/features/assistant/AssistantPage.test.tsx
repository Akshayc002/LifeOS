import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AssistantPage } from "@/features/assistant/AssistantPage";
import { api } from "@/lib/api";

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    api: {
      ...actual.api,
      listAssistantThreads: vi.fn(),
      getAssistantThread: vi.fn(),
      approveAssistantProposal: vi.fn(),
      getAssistantSettings: vi.fn(),
      updateAssistantSettings: vi.fn(),
    },
  };
});

describe("AssistantPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(api.getAssistantSettings).mockResolvedValue({
      provider: "LOCAL_GROUNDED",
      modelName: null,
      baseUrl: null,
      hasApiKey: false,
      autoRunLowRisk: true,
      voiceRepliesEnabled: true,
    });
    vi.mocked(api.updateAssistantSettings).mockResolvedValue({
      provider: "LOCAL_GROUNDED",
      modelName: null,
      baseUrl: null,
      hasApiKey: false,
      autoRunLowRisk: true,
      voiceRepliesEnabled: false,
    });
    vi.mocked(api.listAssistantThreads).mockResolvedValue([
      {
        id: "th-1",
        title: "Daily Briefing",
        createdAt: "2026-11-28T00:00:00Z",
        updatedAt: "2026-11-28T00:00:00Z",
      },
    ]);
    vi.mocked(api.getAssistantThread).mockResolvedValue({
      thread: {
        id: "th-1",
        title: "Daily Briefing",
        createdAt: "2026-11-28T00:00:00Z",
        updatedAt: "2026-11-28T00:00:00Z",
      },
      messages: [
        {
          id: "m-1",
          threadId: "th-1",
          role: "ASSISTANT",
          content: "I drafted a new task proposal.",
          inputMode: "TEXT",
          modelMode: "LOCAL_GROUNDED",
          sources: [
            {
              entityType: "PROJECT",
              id: "p-1",
              title: "LifeOS Build",
              snippet: "Active",
              route: "/projects/p-1",
            },
          ],
          proposals: [
            {
              id: "prop-1",
              threadId: "th-1",
              messageId: "m-1",
              actionType: "CREATE_TASK",
              status: "PENDING",
              summary: "Create task: Review Q4 budget",
              payload: { title: "Review Q4 budget" },
              createdEntityType: null,
              createdEntityId: null,
              createdRoute: null,
              errorMessage: null,
              createdAt: "2026-11-28T00:00:00Z",
              resolvedAt: null,
            },
          ],
          createdAt: "2026-11-28T00:00:00Z",
        },
      ],
    });
    vi.mocked(api.approveAssistantProposal).mockResolvedValue({
      id: "prop-1",
      threadId: "th-1",
      messageId: "m-1",
      actionType: "CREATE_TASK",
      status: "APPROVED",
      summary: "Create task: Review Q4 budget",
      payload: { title: "Review Q4 budget" },
      createdEntityType: "TASK",
      createdEntityId: "t-1",
      createdRoute: "/projects?tab=tasks",
      errorMessage: null,
      createdAt: "2026-11-28T00:00:00Z",
      resolvedAt: "2026-11-28T00:01:00Z",
    });
  });

  it("renders source citations and executes proposal only on explicit approval", async () => {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter>
          <AssistantPage />
        </MemoryRouter>
      </QueryClientProvider>
    );

    expect(await screen.findByText("[PROJECT] LifeOS Build")).toBeInTheDocument();
    expect(screen.getByText("LOCAL_GROUNDED")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Approve & Execute" }));

    await waitFor(() => expect(api.approveAssistantProposal).toHaveBeenCalledWith("prop-1"));
  });

  it("renders AUTO_EXECUTED proposals and toggles spoken voice replies", async () => {
    vi.mocked(api.getAssistantThread).mockResolvedValueOnce({
      thread: {
        id: "th-1",
        title: "Daily Briefing",
        createdAt: "2026-11-28T00:00:00Z",
        updatedAt: "2026-11-28T00:00:00Z",
      },
      messages: [
        {
          id: "m-2",
          threadId: "th-1",
          role: "ASSISTANT",
          content: "Created task automatically.",
          inputMode: "VOICE",
          modelMode: "LOCAL_GROUNDED",
          sources: [],
          proposals: [
            {
              id: "prop-2",
              threadId: "th-1",
              messageId: "m-2",
              actionType: "CREATE_TASK",
              status: "AUTO_EXECUTED",
              summary: "Create task: Auto voice task",
              payload: { title: "Auto voice task" },
              createdEntityType: "TASK",
              createdEntityId: "t-2",
              createdRoute: "/projects?tab=tasks",
              errorMessage: null,
              createdAt: "2026-11-28T00:00:00Z",
              resolvedAt: "2026-11-28T00:00:00Z",
            },
          ],
          createdAt: "2026-11-28T00:00:00Z",
        },
      ],
    });

    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter>
          <AssistantPage />
        </MemoryRouter>
      </QueryClientProvider>
    );

    expect(await screen.findByText("AUTO_EXECUTED")).toBeInTheDocument();
    expect(screen.getByText(/Open created task/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Mute spoken replies" }));
    await waitFor(() =>
      expect(api.updateAssistantSettings).toHaveBeenCalledWith({ voiceRepliesEnabled: false })
    );
  });
});
