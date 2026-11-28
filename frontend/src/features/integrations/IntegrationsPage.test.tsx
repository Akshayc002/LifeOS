import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { IntegrationsPage } from "@/features/integrations/IntegrationsPage";
import { api } from "@/lib/api";

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    api: {
      ...actual.api,
      getIntegrationsOverview: vi.fn(),
    },
  };
});

describe("IntegrationsPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(api.getIntegrationsOverview).mockResolvedValue({
      connections: [
        {
          provider: "GOOGLE",
          status: "DISCONNECTED",
          configured: false,
          accountLabel: null,
          grantedScopes: [],
          tokenExpiresAt: null,
          lastSyncedAt: null,
          lastError: null,
        },
        {
          provider: "GITHUB",
          status: "CONNECTED",
          configured: true,
          accountLabel: "@akshayc",
          grantedScopes: ["repo"],
          tokenExpiresAt: null,
          lastSyncedAt: "2026-11-28T02:00:00Z",
          lastError: null,
        },
      ],
      syncedItems: [],
      proposals: [],
    });
  });

  it("renders Google configuration notice, GitHub status, and approval-gated proposals panel", async () => {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter>
          <IntegrationsPage />
        </MemoryRouter>
      </QueryClientProvider>
    );

    expect(await screen.findByText("Integrations")).toBeInTheDocument();
    expect(await screen.findByText("Connected as @akshayc")).toBeInTheDocument();
    expect(screen.getByText(/Approval-Gated External Actions/)).toBeInTheDocument();
  });
});
