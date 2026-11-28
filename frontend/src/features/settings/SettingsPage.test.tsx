import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { SettingsPage } from "@/features/settings/SettingsPage";
import { api } from "@/lib/api";

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    api: {
      ...actual.api,
      getAuditEvents: vi.fn(),
      downloadExport: vi.fn(),
    },
  };
});

describe("SettingsPage", () => {
  const mockedAudit = vi.mocked(api.getAuditEvents);
  const mockedExport = vi.mocked(api.downloadExport);

  beforeEach(() => {
    vi.clearAllMocks();
    mockedAudit.mockResolvedValue({
      content: [],
      number: 0,
      size: 15,
      totalElements: 0,
      totalPages: 0,
    });
    mockedExport.mockResolvedValue("lifeos-core-2026-11-28.json");
  });

  it("renders export controls and triggers core JSON download", async () => {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });

    render(
      <QueryClientProvider client={qc}>
        <SettingsPage
          user={{ id: "u-1", email: "akshayc2002@gmail.com", displayName: "Akshay" }}
          preferences={{
            defaultCurrency: "INR",
            timezone: "Asia/Kolkata",
            theme: "system",
            dashboardLayout: {},
          }}
          onPreferencesUpdated={vi.fn()}
        />
      </QueryClientProvider>
    );

    expect(screen.getByText("Data Export & Portability")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Download Core JSON" }));

    await waitFor(() =>
      expect(screen.getByText("Downloaded lifeos-core-2026-11-28.json.")).toBeInTheDocument()
    );
    expect(mockedExport).toHaveBeenCalledWith("core.json");
  });
});
