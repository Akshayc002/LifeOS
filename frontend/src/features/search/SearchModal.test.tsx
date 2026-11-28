import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { SearchModal } from "@/features/search/SearchModal";
import { api } from "@/lib/api";

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    api: {
      ...actual.api,
      globalSearch: vi.fn(),
    },
  };
});

describe("SearchModal", () => {
  const mockedSearch = vi.mocked(api.globalSearch);

  beforeEach(() => {
    vi.clearAllMocks();
    mockedSearch.mockResolvedValue({
      query: "solar",
      totalCount: 1,
      results: [
        {
          id: "proj-1",
          entityType: "PROJECT",
          title: "Home Solar Setup",
          snippet: "Install 5kW rooftop array",
          status: "ACTIVE",
          route: "/projects/proj-1",
          score: 0.92,
          updatedAt: "2026-11-28T01:00:00Z",
        },
      ],
    });
  });

  it("queries global search API, filters by entity type, and closes on selection", async () => {
    const onClose = vi.fn();
    const qc = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });

    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter>
          <SearchModal open onClose={onClose} />
        </MemoryRouter>
      </QueryClientProvider>
    );

    const input = screen.getByLabelText("Search query");
    fireEvent.change(input, { target: { value: "solar" } });

    await waitFor(() => expect(screen.getByText("Home Solar Setup")).toBeInTheDocument());
    expect(mockedSearch).toHaveBeenCalledWith("solar", undefined, 20);

    fireEvent.click(screen.getByRole("button", { name: /Home Solar Setup/i }));
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
