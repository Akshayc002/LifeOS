import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { KnowledgeHubPage } from "@/features/knowledge/KnowledgeHubPage";
import { api } from "@/lib/api";

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    api: {
      ...actual.api,
      listKnowledgeCollections: vi.fn(),
      listKnowledgeItems: vi.fn(),
      createKnowledgeItem: vi.fn(),
    },
  };
});

describe("KnowledgeHubPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(api.listKnowledgeCollections).mockResolvedValue([
      {
        id: "col-1",
        name: "Systems",
        description: "Core architecture",
        color: null,
        itemCount: 1,
        createdAt: "2026-11-28T00:00:00Z",
        updatedAt: "2026-11-28T00:00:00Z",
      },
    ]);
    vi.mocked(api.listKnowledgeItems).mockResolvedValue([
      {
        id: "k-1",
        collectionId: "col-1",
        collectionName: "Systems",
        itemType: "PDF",
        title: "Raft Paper",
        description: "Consensus paper",
        sourceUrl: null,
        normalizedUrl: null,
        sourceDomain: null,
        contentMd: null,
        codeLanguage: null,
        storedFileId: "f-1",
        originalFilename: "raft.pdf",
        detectedContentType: "application/pdf",
        fileSizeBytes: 2048,
        extractionStatus: "EXTRACTED",
        extractedText: "Raft quorum",
        extractionError: null,
        pageCount: 12,
        sourceInboxItemId: null,
        tags: [{ id: "t-1", name: "consensus", normalizedName: "consensus", color: null }],
        createdAt: "2026-11-28T00:00:00Z",
        updatedAt: "2026-11-28T00:00:00Z",
      },
    ]);
    vi.mocked(api.createKnowledgeItem).mockResolvedValue({
      id: "k-2",
      collectionId: null,
      collectionName: null,
      itemType: "LINK",
      title: "PostgreSQL Docs",
      description: null,
      sourceUrl: "https://postgresql.org",
      normalizedUrl: "https://postgresql.org",
      sourceDomain: "postgresql.org",
      contentMd: null,
      codeLanguage: null,
      storedFileId: null,
      originalFilename: null,
      detectedContentType: null,
      fileSizeBytes: null,
      extractionStatus: "NOT_APPLICABLE",
      extractedText: null,
      extractionError: null,
      pageCount: null,
      sourceInboxItemId: null,
      tags: [],
      createdAt: "2026-11-28T00:00:00Z",
      updatedAt: "2026-11-28T00:00:00Z",
    });
  });

  it("renders collections, extraction badges, and saves a bookmark", async () => {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter>
          <KnowledgeHubPage />
        </MemoryRouter>
      </QueryClientProvider>
    );

    expect(await screen.findByText("Raft Paper")).toBeInTheDocument();
    expect(screen.getByText("EXTRACTED")).toBeInTheDocument();
    expect(screen.getByText("Systems (1)")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Save Link / Note" }));
    fireEvent.change(screen.getByLabelText("Title *"), { target: { value: "PostgreSQL Docs" } });
    fireEvent.change(screen.getByLabelText("Source URL"), { target: { value: "https://postgresql.org" } });
    fireEvent.click(screen.getByRole("button", { name: "Save to Knowledge Hub" }));

    await waitFor(() => expect(api.createKnowledgeItem).toHaveBeenCalledTimes(1));
  });
});
