import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { FinancePage } from "@/features/finance/FinancePage";
import { api } from "@/lib/api";

vi.mock("@/lib/api", async () => {
  const actual = await vi.importActual<typeof import("@/lib/api")>("@/lib/api");
  return {
    ...actual,
    api: {
      ...actual.api,
      listFinAccounts: vi.fn(),
      listFinCategories: vi.fn(),
      listFinTransactions: vi.fn(),
      getFinMonthlyReport: vi.fn(),
      listFinRecurring: vi.fn(),
      listFinLiabilities: vi.fn(),
      listFinInvestments: vi.fn(),
    },
  };
});

describe("FinancePage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(api.listFinAccounts).mockResolvedValue([]);
    vi.mocked(api.listFinCategories).mockResolvedValue([]);
    vi.mocked(api.listFinTransactions).mockResolvedValue([]);
    vi.mocked(api.listFinRecurring).mockResolvedValue([]);
    vi.mocked(api.listFinLiabilities).mockResolvedValue([]);
    vi.mocked(api.listFinInvestments).mockResolvedValue([]);
    vi.mocked(api.getFinMonthlyReport).mockResolvedValue({
      yearMonth: "2026-11",
      currency: "INR",
      totalNetBalance: 15000,
      incomeTotal: 50000,
      expenseTotal: 12000,
      netSavings: 38000,
      transferVolume: 2000,
      categoryBreakdown: [],
      budgets: [],
      monthlyTrend: [],
      totalLiabilityBalance: 0,
      totalMonthlyEmi: 0,
      totalInvestmentValue: 0,
    });
  });

  it("renders monthly KPIs and tabs", async () => {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter>
          <FinancePage />
        </MemoryRouter>
      </QueryClientProvider>
    );

    expect(await screen.findByText("Finance Center")).toBeInTheDocument();
    expect(await screen.findByText(/38,000/)).toBeInTheDocument();
    expect(screen.getByRole("tab", { name: "CSV Import" })).toBeInTheDocument();
  });
});
