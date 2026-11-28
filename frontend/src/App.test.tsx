import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { LifeosRoot } from "./App";

function renderRoot(initialPath = "/") {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[initialPath]}>
        <LifeosRoot />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe("LifeOS M0.2 Auth and App Shell", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("shows first-run owner setup when not initialized", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: async () => ({ initialized: false, authenticated: false, user: null }),
      })
    );

    renderRoot();
    expect(await screen.findByText("Create Your LifeOS Owner Account")).toBeInTheDocument();
  });

  it("shows login screen when initialized and unauthenticated", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: async () => ({ initialized: true, authenticated: false, user: null }),
      })
    );

    renderRoot();
    expect(await screen.findByText("Sign in to LifeOS")).toBeInTheDocument();
  });

  it("renders Command Center and Settings preferences when authenticated", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.endsWith("/api/v1/auth/status")) {
          return {
            ok: true,
            status: 200,
            json: async () => ({
              initialized: true,
              authenticated: true,
              user: { id: "u-1", email: "akshay@example.com", displayName: "Akshay" },
            }),
          };
        }
        if (url.endsWith("/api/v1/settings/preferences")) {
          return {
            ok: true,
            status: 200,
            json: async () => ({
              defaultCurrency: "INR",
              timezone: "Asia/Kolkata",
              theme: "system",
              dashboardLayout: {},
            }),
          };
        }
        if (url.endsWith("/actuator/health")) {
          return {
            ok: true,
            status: 200,
            json: async () => ({ status: "UP" }),
          };
        }
        if (url.includes("/api/v1/audit")) {
          return {
            ok: true,
            status: 200,
            json: async () => ({ content: [], number: 0, size: 15, totalElements: 0, totalPages: 0 }),
          };
        }
        return { ok: false, status: 404, json: async () => ({}) };
      })
    );

    renderRoot("/settings");
    expect(await screen.findByRole("heading", { name: "Settings" })).toBeInTheDocument();
    expect(await screen.findByLabelText("Default currency")).toHaveValue("INR");
    expect(screen.getByLabelText("Timezone")).toHaveValue("Asia/Kolkata");
  });
});
