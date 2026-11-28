import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  AlertTriangle,
  ArrowDownLeft,
  ArrowLeftRight,
  ArrowUpRight,
  Download,
  Landmark,
  PiggyBank,
  Plus,
  RefreshCw,
  Trash2,
  Upload,
} from "lucide-react";
import {
  ApiClientError,
  api,
  type CsvPreviewResponseDto,
  type FinAccountType,
  type FinCategoryKind,
  type FinDirection,
  type FinInvestmentType,
  type FinRecurringFrequency,
} from "@/lib/api";

type FinanceTab = "overview" | "transactions" | "import" | "accounts" | "planning";

function formatMoney(amount: number, currency = "INR"): string {
  try {
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency,
      maximumFractionDigits: 2,
    }).format(amount);
  } catch {
    return `${currency} ${amount.toFixed(2)}`;
  }
}

export function FinancePage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState<FinanceTab>("overview");
  const [selectedMonth, setSelectedMonth] = useState(() => new Date().toISOString().slice(0, 7));

  // Filters
  const [filterAccountId, setFilterAccountId] = useState("");
  const [filterDirection, setFilterDirection] = useState<FinDirection | "ALL">("ALL");

  // Add Account state
  const [accName, setAccName] = useState("");
  const [accType, setAccType] = useState<FinAccountType>("BANK");
  const [accOpening, setAccOpening] = useState("0");
  const [accInst, setAccInst] = useState("");

  // Add Category state
  const [catName, setCatName] = useState("");
  const [catKind, setCatKind] = useState<FinCategoryKind>("EXPENSE");

  // Add Transaction state
  const [txnAccountId, setTxnAccountId] = useState("");
  const [txnTransferAccountId, setTxnTransferAccountId] = useState("");
  const [txnDirection, setTxnDirection] = useState<FinDirection>("EXPENSE");
  const [txnAmount, setTxnAmount] = useState("");
  const [txnDate, setTxnDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [txnCategoryId, setTxnCategoryId] = useState("");
  const [txnMerchant, setTxnMerchant] = useState("");
  const [txnNotes, setTxnNotes] = useState("");
  const [txnError, setTxnError] = useState<string | null>(null);
  const [confirmDeleteTxnId, setConfirmDeleteTxnId] = useState<string | null>(null);

  // CSV Import state
  const [importAccountId, setImportAccountId] = useState("");
  const [importFile, setImportFile] = useState<File | null>(null);
  const [previewData, setPreviewData] = useState<CsvPreviewResponseDto | null>(null);
  const [selectedRows, setSelectedRows] = useState<Record<number, boolean>>({});
  const [rowCategoryOverrides, setRowCategoryOverrides] = useState<Record<number, string>>({});
  const [importNotice, setImportNotice] = useState<string | null>(null);
  const [importError, setImportError] = useState<string | null>(null);

  // Budget, Recurring, Liability, Investment state
  const [budgetCatId, setBudgetCatId] = useState("");
  const [budgetLimit, setBudgetLimit] = useState("");

  const [recAccountId, setRecAccountId] = useState("");
  const [recCategoryId, setRecCategoryId] = useState("");
  const [recDirection, setRecDirection] = useState<FinDirection>("EXPENSE");
  const [recAmount, setRecAmount] = useState("");
  const [recMerchant, setRecMerchant] = useState("");
  const [recFreq, setRecFreq] = useState<FinRecurringFrequency>("MONTHLY");
  const [recNextDate, setRecNextDate] = useState(() => new Date().toISOString().slice(0, 10));

  const [libName, setLibName] = useState("");
  const [libLender, setLibLender] = useState("");
  const [libPrincipal, setLibPrincipal] = useState("");
  const [libOutstanding, setLibOutstanding] = useState("");
  const [libRate, setLibRate] = useState("8.5");
  const [libEmi, setLibEmi] = useState("");

  const [invName, setInvName] = useState("");
  const [invType, setInvType] = useState<FinInvestmentType>("FD");
  const [invInvested, setInvInvested] = useState("");
  const [invValue, setInvValue] = useState("");
  const [invSource, setInvSource] = useState("Manual entry");

  const accountsQuery = useQuery({ queryKey: ["fin-accounts"], queryFn: api.listFinAccounts });
  const categoriesQuery = useQuery({ queryKey: ["fin-categories"], queryFn: api.listFinCategories });
  const txnsQuery = useQuery({
    queryKey: ["fin-transactions", filterAccountId, filterDirection],
    queryFn: () =>
      api.listFinTransactions({
        accountId: filterAccountId || undefined,
        direction: filterDirection === "ALL" ? undefined : filterDirection,
      }),
  });
  const reportQuery = useQuery({
    queryKey: ["fin-report", selectedMonth],
    queryFn: () => api.getFinMonthlyReport(selectedMonth),
  });
  const recurringQuery = useQuery({ queryKey: ["fin-recurring"], queryFn: api.listFinRecurring });
  const liabilitiesQuery = useQuery({ queryKey: ["fin-liabilities"], queryFn: api.listFinLiabilities });
  const investmentsQuery = useQuery({ queryKey: ["fin-investments"], queryFn: api.listFinInvestments });

  function invalidateFinance() {
    void queryClient.invalidateQueries({ queryKey: ["fin-accounts"] });
    void queryClient.invalidateQueries({ queryKey: ["fin-categories"] });
    void queryClient.invalidateQueries({ queryKey: ["fin-transactions"] });
    void queryClient.invalidateQueries({ queryKey: ["fin-report"] });
    void queryClient.invalidateQueries({ queryKey: ["fin-recurring"] });
    void queryClient.invalidateQueries({ queryKey: ["fin-liabilities"] });
    void queryClient.invalidateQueries({ queryKey: ["fin-investments"] });
    void queryClient.invalidateQueries({ queryKey: ["command-center"] });
  }

  const createAccountMutation = useMutation({
    mutationFn: api.createFinAccount,
    onSuccess: () => {
      setAccName("");
      setAccOpening("0");
      setAccInst("");
      invalidateFinance();
    },
  });

  const deleteAccountMutation = useMutation({
    mutationFn: api.deleteFinAccount,
    onSuccess: invalidateFinance,
  });

  const createCategoryMutation = useMutation({
    mutationFn: api.createFinCategory,
    onSuccess: () => {
      setCatName("");
      invalidateFinance();
    },
  });

  const createTxnMutation = useMutation({
    mutationFn: api.createFinTransaction,
    onSuccess: () => {
      setTxnAmount("");
      setTxnMerchant("");
      setTxnNotes("");
      setTxnError(null);
      invalidateFinance();
    },
    onError: (err) => {
      setTxnError(err instanceof ApiClientError ? err.message : "Failed to save transaction.");
    },
  });

  const deleteTxnMutation = useMutation({
    mutationFn: api.deleteFinTransaction,
    onSuccess: () => {
      setConfirmDeleteTxnId(null);
      invalidateFinance();
    },
  });

  const previewCsvMutation = useMutation({
    mutationFn: ({ accountId, file }: { accountId: string; file: File }) =>
      api.previewFinCsv(accountId, file),
    onSuccess: (res) => {
      setPreviewData(res);
      setImportError(null);
      setImportNotice(null);
      const initialSel: Record<number, boolean> = {};
      for (const row of res.rows) {
        initialSel[row.rowNumber] = !row.possibleDuplicate;
      }
      setSelectedRows(initialSel);
    },
    onError: (err) => {
      setImportError(err instanceof ApiClientError ? err.message : "Failed to parse CSV.");
    },
  });

  const commitCsvMutation = useMutation({
    mutationFn: api.commitFinCsv,
    onSuccess: (res) => {
      setPreviewData(null);
      setImportFile(null);
      setImportNotice(`Imported ${res.importedCount} transaction(s) cleanly.`);
      invalidateFinance();
    },
    onError: (err) => {
      setImportError(err instanceof ApiClientError ? err.message : "Failed to import rows.");
    },
  });

  const upsertBudgetMutation = useMutation({
    mutationFn: api.upsertFinBudget,
    onSuccess: () => {
      setBudgetLimit("");
      invalidateFinance();
    },
  });

  const createRecurringMutation = useMutation({
    mutationFn: api.createFinRecurring,
    onSuccess: () => {
      setRecAmount("");
      setRecMerchant("");
      invalidateFinance();
    },
  });

  const executeRecurringMutation = useMutation({
    mutationFn: api.executeFinRecurring,
    onSuccess: invalidateFinance,
  });

  const deleteRecurringMutation = useMutation({
    mutationFn: api.deleteFinRecurring,
    onSuccess: invalidateFinance,
  });

  const createLiabilityMutation = useMutation({
    mutationFn: api.createFinLiability,
    onSuccess: () => {
      setLibName("");
      setLibLender("");
      setLibPrincipal("");
      setLibOutstanding("");
      setLibEmi("");
      invalidateFinance();
    },
  });

  const deleteLiabilityMutation = useMutation({
    mutationFn: api.deleteFinLiability,
    onSuccess: invalidateFinance,
  });

  const createInvestmentMutation = useMutation({
    mutationFn: api.createFinInvestment,
    onSuccess: () => {
      setInvName("");
      setInvInvested("");
      setInvValue("");
      invalidateFinance();
    },
  });

  const deleteInvestmentMutation = useMutation({
    mutationFn: api.deleteFinInvestment,
    onSuccess: invalidateFinance,
  });

  const accounts = accountsQuery.data ?? [];
  const categories = categoriesQuery.data ?? [];
  const transactions = txnsQuery.data ?? [];
  const report = reportQuery.data;
  const currency = report?.currency ?? "INR";

  const activeAccountId = txnAccountId || accounts[0]?.id || "";
  const activeImportAccountId = importAccountId || accounts[0]?.id || "";
  const activeRecAccountId = recAccountId || accounts[0]?.id || "";

  function handleAddTransaction(e: FormEvent) {
    e.preventDefault();
    setTxnError(null);
    if (!activeAccountId) {
      setTxnError("Create a financial account first.");
      return;
    }
    const amt = Number(txnAmount);
    if (!Number.isFinite(amt) || amt <= 0) {
      setTxnError("Enter a positive amount.");
      return;
    }
    createTxnMutation.mutate({
      accountId: activeAccountId,
      transferAccountId: txnDirection === "TRANSFER" ? txnTransferAccountId || null : null,
      categoryId: txnDirection === "TRANSFER" ? null : txnCategoryId || null,
      direction: txnDirection,
      amount: amt,
      txnDate,
      merchant: txnMerchant.trim() || undefined,
      notes: txnNotes.trim() || undefined,
    });
  }

  function handlePreviewCsv(e: FormEvent) {
    e.preventDefault();
    if (!activeImportAccountId || !importFile) {
      setImportError("Select an account and a CSV statement file.");
      return;
    }
    previewCsvMutation.mutate({ accountId: activeImportAccountId, file: importFile });
  }

  function handleCommitCsv() {
    if (!previewData) return;
    const chosen = previewData.rows
      .filter((r) => selectedRows[r.rowNumber])
      .map((r) => ({
        txnDate: r.txnDate,
        direction: r.direction,
        amount: r.amount,
        merchant: r.merchant,
        notes: r.notes,
        categoryId: rowCategoryOverrides[r.rowNumber] || r.suggestedCategoryId || null,
        rowHash: r.rowHash,
        rawRow: r.rawRow,
      }));
    if (chosen.length === 0) {
      setImportError("Select at least one row to import.");
      return;
    }
    commitCsvMutation.mutate({ accountId: previewData.accountId, rows: chosen });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Personal Money</p>
          <h1 className="text-2xl font-semibold tracking-tight">Finance Center</h1>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <input
            type="month"
            aria-label="Report month"
            value={selectedMonth}
            onChange={(e) => setSelectedMonth(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
          />
          <button
            type="button"
            onClick={() => void api.downloadFinTransactionsCsv()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <Download className="h-3.5 w-3.5" />
            Export CSV
          </button>
        </div>
      </div>

      {/* Navigation Tabs */}
      <div className="flex flex-wrap gap-1.5 border-b border-slate-200 pb-2 dark:border-slate-800" role="tablist">
        {(
          [
            ["overview", "Overview & Reports"],
            ["transactions", "Transactions"],
            ["import", "CSV Import"],
            ["accounts", "Accounts & Categories"],
            ["planning", "Budgets, EMIs & Investments"],
          ] as [FinanceTab, string][]
        ).map(([key, label]) => (
          <button
            key={key}
            type="button"
            role="tab"
            aria-selected={activeTab === key}
            onClick={() => setActiveTab(key)}
            className={`rounded-lg px-3 py-1.5 text-xs font-medium transition ${
              activeTab === key
                ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                : "text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800"
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {/* OVERVIEW & REPORTS */}
      {activeTab === "overview" && (
        <div className="space-y-6">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium text-slate-500">Net Account Balance</p>
              <p className="mt-2 text-2xl font-semibold">
                {formatMoney(report?.totalNetBalance ?? 0, currency)}
              </p>
              <p className="mt-1 text-xs text-slate-500">{accounts.length} active account(s)</p>
            </div>
            <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium text-slate-500">Income ({selectedMonth})</p>
              <p className="mt-2 text-2xl font-semibold text-emerald-600 dark:text-emerald-400">
                {formatMoney(report?.incomeTotal ?? 0, currency)}
              </p>
              <p className="mt-1 text-xs text-slate-500">Excludes account transfers</p>
            </div>
            <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium text-slate-500">Expenses ({selectedMonth})</p>
              <p className="mt-2 text-2xl font-semibold text-rose-600 dark:text-rose-400">
                {formatMoney(report?.expenseTotal ?? 0, currency)}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Transfers: {formatMoney(report?.transferVolume ?? 0, currency)}
              </p>
            </div>
            <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium text-slate-500">Net Savings</p>
              <p className="mt-2 text-2xl font-semibold">
                {formatMoney(report?.netSavings ?? 0, currency)}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Investments: {formatMoney(report?.totalInvestmentValue ?? 0, currency)}
              </p>
            </div>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
              <h2 className="text-base font-semibold">Category Expense Breakdown ({selectedMonth})</h2>
              {!report || report.categoryBreakdown.length === 0 ? (
                <p className="mt-3 text-sm text-slate-500">No expenses recorded for {selectedMonth}.</p>
              ) : (
                <ul className="mt-4 space-y-3">
                  {report.categoryBreakdown.map((item) => {
                    const pct = item.budgetLimit
                      ? Math.min(100, Math.round((item.spentAmount / item.budgetLimit) * 100))
                      : null;
                    return (
                      <li key={item.categoryName} className="space-y-1 text-sm">
                        <div className="flex justify-between">
                          <span className="font-medium">{item.categoryName}</span>
                          <span>
                            {formatMoney(item.spentAmount, currency)}
                            {item.budgetLimit != null && (
                              <span className="text-xs text-slate-500">
                                {" "}
                                / {formatMoney(item.budgetLimit, currency)}
                              </span>
                            )}
                          </span>
                        </div>
                        {pct != null && (
                          <div className="h-1.5 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                            <div
                              className={`h-full ${pct >= 100 ? "bg-rose-500" : "bg-emerald-500"}`}
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        )}
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>

            <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
              <h2 className="text-base font-semibold">6-Month Cash-Flow Trend</h2>
              <div className="mt-4 space-y-2 text-xs">
                {(report?.monthlyTrend ?? []).map((pt) => (
                  <div
                    key={pt.yearMonth}
                    className="grid grid-cols-4 items-center gap-2 rounded-lg border border-slate-100 px-3 py-2 dark:border-slate-800"
                  >
                    <span className="font-medium">{pt.yearMonth}</span>
                    <span className="text-emerald-600">+{formatMoney(pt.incomeTotal, currency)}</span>
                    <span className="text-rose-600">-{formatMoney(pt.expenseTotal, currency)}</span>
                    <span className="text-right font-semibold">{formatMoney(pt.netSavings, currency)}</span>
                  </div>
                ))}
              </div>
              <div className="mt-4 flex flex-wrap gap-4 border-t border-slate-100 pt-3 text-xs text-slate-500 dark:border-slate-800">
                <span>Total Liabilities: {formatMoney(report?.totalLiabilityBalance ?? 0, currency)}</span>
                <span>Monthly EMIs: {formatMoney(report?.totalMonthlyEmi ?? 0, currency)}</span>
              </div>
            </section>
          </div>
        </div>
      )}

      {/* TRANSACTIONS */}
      {activeTab === "transactions" && (
        <div className="space-y-5">
          <form
            onSubmit={handleAddTransaction}
            className="grid gap-3 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-3"
          >
            <h2 className="sm:col-span-3 text-base font-semibold">Record Transaction</h2>
            {txnError && (
              <div role="alert" className="sm:col-span-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                {txnError}
              </div>
            )}
            <div>
              <label htmlFor="tx-dir" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Direction
              </label>
              <select
                id="tx-dir"
                value={txnDirection}
                onChange={(e) => setTxnDirection(e.target.value as FinDirection)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="EXPENSE">Expense</option>
                <option value="INCOME">Income</option>
                <option value="TRANSFER">Transfer (excluded from spend)</option>
              </select>
            </div>
            <div>
              <label htmlFor="tx-acc" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                {txnDirection === "TRANSFER" ? "From Account" : "Account"}
              </label>
              <select
                id="tx-acc"
                value={activeAccountId}
                onChange={(e) => setTxnAccountId(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              >
                {accounts.length === 0 && <option value="">No accounts yet</option>}
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name} ({formatMoney(a.currentBalance, a.currency)})
                  </option>
                ))}
              </select>
            </div>
            {txnDirection === "TRANSFER" ? (
              <div>
                <label htmlFor="tx-to" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  To Account
                </label>
                <select
                  id="tx-to"
                  value={txnTransferAccountId}
                  onChange={(e) => setTxnTransferAccountId(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                >
                  <option value="">Select destination…</option>
                  {accounts
                    .filter((a) => a.id !== activeAccountId)
                    .map((a) => (
                      <option key={a.id} value={a.id}>
                        {a.name}
                      </option>
                    ))}
                </select>
              </div>
            ) : (
              <div>
                <label htmlFor="tx-cat" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Category
                </label>
                <select
                  id="tx-cat"
                  value={txnCategoryId}
                  onChange={(e) => setTxnCategoryId(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                >
                  <option value="">Uncategorized</option>
                  {categories
                    .filter((c) => c.kind === txnDirection)
                    .map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name}
                      </option>
                    ))}
                </select>
              </div>
            )}
            <div>
              <label htmlFor="tx-amt" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Amount ({currency}) *
              </label>
              <input
                id="tx-amt"
                type="number"
                step="0.01"
                min="0.01"
                required
                value={txnAmount}
                onChange={(e) => setTxnAmount(e.target.value)}
                placeholder="0.00"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
            <div>
              <label htmlFor="tx-date" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Date *
              </label>
              <input
                id="tx-date"
                type="date"
                required
                value={txnDate}
                onChange={(e) => setTxnDate(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
            <div>
              <label htmlFor="tx-merch" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Merchant / Payee
              </label>
              <input
                id="tx-merch"
                type="text"
                value={txnMerchant}
                onChange={(e) => setTxnMerchant(e.target.value)}
                placeholder="e.g. BigBasket, Salary"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
            <div className="sm:col-span-2">
              <label htmlFor="tx-notes" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Notes
              </label>
              <input
                id="tx-notes"
                type="text"
                value={txnNotes}
                onChange={(e) => setTxnNotes(e.target.value)}
                placeholder="Optional note"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
            <div className="flex items-end justify-end">
              <button
                type="submit"
                disabled={createTxnMutation.isPending}
                className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
              >
                <Plus className="h-3.5 w-3.5" />
                Save Transaction
              </button>
            </div>
          </form>

          {/* Filters & Ledger */}
          <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <div className="flex flex-wrap items-center justify-between gap-2 pb-3">
              <h3 className="text-sm font-semibold">Transactions ({transactions.length})</h3>
              <div className="flex gap-2">
                <select
                  aria-label="Filter account"
                  value={filterAccountId}
                  onChange={(e) => setFilterAccountId(e.target.value)}
                  className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                >
                  <option value="">All Accounts</option>
                  {accounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.name}
                    </option>
                  ))}
                </select>
                <select
                  aria-label="Filter direction"
                  value={filterDirection}
                  onChange={(e) => setFilterDirection(e.target.value as FinDirection | "ALL")}
                  className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                >
                  <option value="ALL">All Directions</option>
                  <option value="EXPENSE">Expense</option>
                  <option value="INCOME">Income</option>
                  <option value="TRANSFER">Transfer</option>
                </select>
              </div>
            </div>

            {transactions.length === 0 ? (
              <p className="py-6 text-center text-sm text-slate-500">No transactions recorded yet.</p>
            ) : (
              <ul className="divide-y divide-slate-100 dark:divide-slate-800">
                {transactions.map((t) => (
                  <li key={t.id} className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
                    <div className="flex items-center gap-3 min-w-0">
                      {t.direction === "INCOME" && <ArrowDownLeft className="h-4 w-4 text-emerald-600 shrink-0" />}
                      {t.direction === "EXPENSE" && <ArrowUpRight className="h-4 w-4 text-rose-600 shrink-0" />}
                      {t.direction === "TRANSFER" && <ArrowLeftRight className="h-4 w-4 text-sky-600 shrink-0" />}
                      <div className="min-w-0">
                        <p className="truncate font-medium">
                          {t.merchant || t.categoryName || t.direction}
                          <span className="ml-2 rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-medium text-slate-600 dark:bg-slate-800 dark:text-slate-300">
                            {t.sourceType}
                          </span>
                        </p>
                        <p className="text-xs text-slate-500">
                          {t.txnDate} · {t.accountName}
                          {t.transferAccountName ? ` → ${t.transferAccountName}` : ""}
                          {t.categoryName ? ` · ${t.categoryName}` : ""}
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-3">
                      <span
                        className={`font-semibold ${
                          t.direction === "INCOME"
                            ? "text-emerald-600"
                            : t.direction === "EXPENSE"
                              ? "text-rose-600"
                              : "text-sky-600"
                        }`}
                      >
                        {t.direction === "INCOME" ? "+" : t.direction === "EXPENSE" ? "-" : ""}
                        {formatMoney(t.amount, t.currency)}
                      </span>
                      {confirmDeleteTxnId === t.id ? (
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => deleteTxnMutation.mutate(t.id)}
                            className="rounded bg-rose-600 px-2 py-0.5 text-[11px] font-medium text-white"
                          >
                            Confirm delete
                          </button>
                          <button
                            type="button"
                            onClick={() => setConfirmDeleteTxnId(null)}
                            className="text-[11px] text-slate-500 hover:underline"
                          >
                            Cancel
                          </button>
                        </div>
                      ) : (
                        <button
                          type="button"
                          onClick={() => setConfirmDeleteTxnId(t.id)}
                          aria-label={`Delete transaction ${t.merchant || t.id}`}
                          className="rounded p-1 text-slate-400 hover:text-rose-600"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      )}
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      )}

      {/* CSV IMPORT */}
      {activeTab === "import" && (
        <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <div>
            <h2 className="text-base font-semibold">CSV Statement Import (Preview & Duplicate Check)</h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Upload a bank/card CSV statement to inspect parsed rows and duplicate matches before saving.
            </p>
          </div>

          {importNotice && (
            <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs text-emerald-700">
              {importNotice}
            </div>
          )}
          {importError && (
            <div role="alert" className="rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {importError}
            </div>
          )}

          <form onSubmit={handlePreviewCsv} className="grid gap-3 sm:grid-cols-3">
            <select
              aria-label="Import account"
              value={activeImportAccountId}
              onChange={(e) => setImportAccountId(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            >
              {accounts.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.name}
                </option>
              ))}
            </select>
            <input
              type="file"
              accept=".csv,text/csv"
              aria-label="CSV statement file"
              onChange={(e) => setImportFile(e.target.files?.[0] ?? null)}
              className="text-xs text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-slate-900 file:px-3 file:py-2 file:text-xs file:font-medium file:text-white dark:file:bg-slate-100 dark:file:text-slate-900"
            />
            <button
              type="submit"
              disabled={previewCsvMutation.isPending}
              className="inline-flex items-center justify-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              <Upload className="h-3.5 w-3.5" />
              {previewCsvMutation.isPending ? "Parsing…" : "Preview Statement"}
            </button>
          </form>

          {previewData && (
            <div className="space-y-3 border-t border-slate-200 pt-4 dark:border-slate-800">
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <span>
                  Parsed <strong>{previewData.totalRows}</strong> rows ({previewData.duplicateCount} possible duplicate(s))
                </span>
                <button
                  type="button"
                  onClick={handleCommitCsv}
                  disabled={commitCsvMutation.isPending}
                  className="rounded-lg bg-emerald-600 px-3.5 py-1.5 font-medium text-white hover:bg-emerald-700"
                >
                  {commitCsvMutation.isPending ? "Importing…" : "Commit Selected Rows"}
                </button>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
                      <th className="py-2 pr-2">Import</th>
                      <th className="py-2 pr-3">Date</th>
                      <th className="py-2 pr-3">Merchant</th>
                      <th className="py-2 pr-3">Direction</th>
                      <th className="py-2 pr-3">Amount</th>
                      <th className="py-2 pr-3">Category</th>
                      <th className="py-2">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                    {previewData.rows.map((r) => (
                      <tr key={r.rowNumber}>
                        <td className="py-2 pr-2">
                          <input
                            type="checkbox"
                            checked={Boolean(selectedRows[r.rowNumber])}
                            onChange={(e) =>
                              setSelectedRows((prev) => ({ ...prev, [r.rowNumber]: e.target.checked }))
                            }
                          />
                        </td>
                        <td className="py-2 pr-3">{r.txnDate}</td>
                        <td className="py-2 pr-3 font-medium">{r.merchant || "—"}</td>
                        <td className="py-2 pr-3">{r.direction}</td>
                        <td className="py-2 pr-3">{formatMoney(r.amount, currency)}</td>
                        <td className="py-2 pr-3">
                          <select
                            value={rowCategoryOverrides[r.rowNumber] ?? ""}
                            onChange={(e) =>
                              setRowCategoryOverrides((prev) => ({ ...prev, [r.rowNumber]: e.target.value }))
                            }
                            className="rounded border border-slate-300 bg-white px-2 py-1 dark:border-slate-700 dark:bg-slate-950"
                          >
                            <option value="">Uncategorized</option>
                            {categories
                              .filter((c) => c.kind === r.direction)
                              .map((c) => (
                                <option key={c.id} value={c.id}>
                                  {c.name}
                                </option>
                              ))}
                          </select>
                        </td>
                        <td className="py-2">
                          {r.possibleDuplicate ? (
                            <span className="inline-flex items-center gap-1 rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-medium text-amber-800">
                              <AlertTriangle className="h-3 w-3" />
                              Possible duplicate
                            </span>
                          ) : (
                            <span className="text-emerald-600">Ready</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ACCOUNTS & CATEGORIES */}
      {activeTab === "accounts" && (
        <div className="grid gap-4 lg:grid-cols-2">
          <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-4">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <Landmark className="h-4 w-4" />
              Financial Accounts
            </h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!accName.trim()) return;
                createAccountMutation.mutate({
                  name: accName.trim(),
                  accountType: accType,
                  openingBalance: Number(accOpening) || 0,
                  institutionName: accInst.trim() || undefined,
                });
              }}
              className="grid gap-2 sm:grid-cols-2"
            >
              <input
                type="text"
                required
                value={accName}
                onChange={(e) => setAccName(e.target.value)}
                placeholder="Account name (e.g. HDFC Savings)"
                aria-label="Account name"
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <select
                aria-label="Account type"
                value={accType}
                onChange={(e) => setAccType(e.target.value as FinAccountType)}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="BANK">Bank</option>
                <option value="CASH">Cash</option>
                <option value="WALLET">Wallet / UPI</option>
                <option value="CREDIT_CARD">Credit Card</option>
                <option value="INVESTMENT">Investment Account</option>
              </select>
              <input
                type="number"
                step="0.01"
                value={accOpening}
                onChange={(e) => setAccOpening(e.target.value)}
                placeholder="Opening balance"
                aria-label="Opening balance"
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <button
                type="submit"
                className="rounded-lg bg-slate-900 px-3 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
              >
                Add Account
              </button>
            </form>

            <ul className="divide-y divide-slate-100 dark:divide-slate-800 text-sm">
              {accounts.map((a) => (
                <li key={a.id} className="flex items-center justify-between py-2.5">
                  <div>
                    <p className="font-medium">{a.name}</p>
                    <p className="text-xs text-slate-500">
                      {a.accountType} {a.institutionName ? `· ${a.institutionName}` : ""}
                    </p>
                  </div>
                  <div className="flex items-center gap-3">
                    <span className="font-semibold">{formatMoney(a.currentBalance, a.currency)}</span>
                    <button
                      type="button"
                      onClick={() => deleteAccountMutation.mutate(a.id)}
                      aria-label={`Delete account ${a.name}`}
                      className="text-slate-400 hover:text-rose-600"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          </section>

          <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-4">
            <h2 className="text-base font-semibold">Income & Expense Categories</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!catName.trim()) return;
                createCategoryMutation.mutate({ name: catName.trim(), kind: catKind });
              }}
              className="flex flex-wrap gap-2"
            >
              <input
                type="text"
                required
                value={catName}
                onChange={(e) => setCatName(e.target.value)}
                placeholder="Category name"
                aria-label="Category name"
                className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <select
                value={catKind}
                onChange={(e) => setCatKind(e.target.value as FinCategoryKind)}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="EXPENSE">Expense</option>
                <option value="INCOME">Income</option>
              </select>
              <button
                type="submit"
                className="rounded-lg bg-slate-900 px-3 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
              >
                Add
              </button>
            </form>
            <div className="flex flex-wrap gap-1.5">
              {categories.map((c) => (
                <span
                  key={c.id}
                  className={`rounded-lg px-2.5 py-1 text-xs font-medium ${
                    c.kind === "INCOME"
                      ? "bg-emerald-50 text-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-300"
                      : "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300"
                  }`}
                >
                  {c.name} ({c.kind})
                </span>
              ))}
            </div>
          </section>
        </div>
      )}

      {/* BUDGETS, RECURRING, LIABILITIES & INVESTMENTS */}
      {activeTab === "planning" && (
        <div className="grid gap-4 lg:grid-cols-2">
          {/* Monthly Budgets */}
          <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-3">
            <h2 className="text-base font-semibold">Monthly Category Budgets ({selectedMonth})</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!budgetCatId || !budgetLimit) return;
                upsertBudgetMutation.mutate({
                  categoryId: budgetCatId,
                  yearMonth: selectedMonth,
                  limitAmount: Number(budgetLimit),
                });
              }}
              className="flex flex-wrap gap-2"
            >
              <select
                aria-label="Budget category"
                value={budgetCatId}
                onChange={(e) => setBudgetCatId(e.target.value)}
                className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="">Select expense category…</option>
                {categories
                  .filter((c) => c.kind === "EXPENSE")
                  .map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
              </select>
              <input
                type="number"
                step="0.01"
                min="1"
                value={budgetLimit}
                onChange={(e) => setBudgetLimit(e.target.value)}
                placeholder="Limit"
                aria-label="Budget limit"
                className="w-28 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <button type="submit" className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900">
                Set Budget
              </button>
            </form>
            <ul className="space-y-2 text-xs">
              {(report?.budgets ?? []).map((b) => (
                <li key={b.id} className="flex justify-between rounded-lg border border-slate-100 px-3 py-2 dark:border-slate-800">
                  <span className="font-medium">{b.categoryName}</span>
                  <span>
                    Spent {formatMoney(b.spentAmount, b.currency)} / {formatMoney(b.limitAmount, b.currency)} (Left:{" "}
                    {formatMoney(b.varianceAmount, b.currency)})
                  </span>
                </li>
              ))}
            </ul>
          </section>

          {/* Recurring Transactions */}
          <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-3">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <RefreshCw className="h-4 w-4" />
              Recurring Rules & Subscriptions
            </h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!activeRecAccountId || !recAmount) return;
                createRecurringMutation.mutate({
                  accountId: activeRecAccountId,
                  categoryId: recCategoryId || null,
                  direction: recDirection,
                  amount: Number(recAmount),
                  merchant: recMerchant.trim() || undefined,
                  frequency: recFreq,
                  nextRunDate: recNextDate,
                });
              }}
              className="grid gap-2 sm:grid-cols-3"
            >
              <select
                value={activeRecAccountId}
                onChange={(e) => setRecAccountId(e.target.value)}
                className="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name}
                  </option>
                ))}
              </select>
              <input
                type="text"
                value={recMerchant}
                onChange={(e) => setRecMerchant(e.target.value)}
                placeholder="Merchant (e.g. Broadband)"
                className="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <input
                type="number"
                step="0.01"
                value={recAmount}
                onChange={(e) => setRecAmount(e.target.value)}
                placeholder="Amount"
                className="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <select
                value={recDirection}
                onChange={(e) => setRecDirection(e.target.value as FinDirection)}
                className="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="EXPENSE">Expense</option>
                <option value="INCOME">Income</option>
              </select>
              <select
                value={recCategoryId}
                onChange={(e) => setRecCategoryId(e.target.value)}
                className="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="">Category</option>
                {categories
                  .filter((c) => c.kind === recDirection)
                  .map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
              </select>
              <select
                value={recFreq}
                onChange={(e) => setRecFreq(e.target.value as FinRecurringFrequency)}
                className="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="MONTHLY">Monthly</option>
                <option value="WEEKLY">Weekly</option>
                <option value="DAILY">Daily</option>
                <option value="YEARLY">Yearly</option>
              </select>
              <input
                type="date"
                value={recNextDate}
                onChange={(e) => setRecNextDate(e.target.value)}
                className="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <button type="submit" className="sm:col-span-2 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900">
                Add Recurring Rule
              </button>
            </form>
            <ul className="space-y-2 text-xs">
              {(recurringQuery.data ?? []).map((r) => (
                <li key={r.id} className="flex items-center justify-between rounded-lg border border-slate-100 px-3 py-2 dark:border-slate-800">
                  <div>
                    <p className="font-medium">{r.merchant || r.direction} · {formatMoney(r.amount, r.currency)}</p>
                    <p className="text-slate-500">{r.frequency} · Next: {r.nextRunDate}</p>
                  </div>
                  <div className="flex gap-1.5">
                    <button
                      type="button"
                      onClick={() => executeRecurringMutation.mutate(r.id)}
                      className="rounded border border-slate-300 px-2 py-1 font-medium hover:bg-slate-50 dark:border-slate-700"
                    >
                      Post Now
                    </button>
                    <button
                      type="button"
                      onClick={() => deleteRecurringMutation.mutate(r.id)}
                      className="text-slate-400 hover:text-rose-600"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          </section>

          {/* Liabilities & EMIs */}
          <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-3">
            <h2 className="text-base font-semibold">Liabilities & EMIs</h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!libName.trim()) return;
                createLiabilityMutation.mutate({
                  name: libName.trim(),
                  lender: libLender.trim() || undefined,
                  principalAmount: Number(libPrincipal) || 0,
                  outstandingBalance: Number(libOutstanding) || 0,
                  interestRate: Number(libRate) || 0,
                  emiAmount: Number(libEmi) || 0,
                });
              }}
              className="grid gap-2 sm:grid-cols-3"
            >
              <input type="text" required value={libName} onChange={(e) => setLibName(e.target.value)} placeholder="Loan name" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <input type="text" value={libLender} onChange={(e) => setLibLender(e.target.value)} placeholder="Lender" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <input type="number" step="0.01" value={libPrincipal} onChange={(e) => setLibPrincipal(e.target.value)} placeholder="Principal" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <input type="number" step="0.01" value={libOutstanding} onChange={(e) => setLibOutstanding(e.target.value)} placeholder="Outstanding" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <input type="number" step="0.01" value={libRate} onChange={(e) => setLibRate(e.target.value)} placeholder="Rate %" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <input type="number" step="0.01" value={libEmi} onChange={(e) => setLibEmi(e.target.value)} placeholder="Monthly EMI" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <button type="submit" className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900">Add Liability</button>
            </form>
            <ul className="space-y-2 text-xs">
              {(liabilitiesQuery.data ?? []).map((l) => (
                <li key={l.id} className="flex items-center justify-between rounded-lg border border-slate-100 px-3 py-2 dark:border-slate-800">
                  <div>
                    <p className="font-medium">{l.name} {l.lender ? `(${l.lender})` : ""}</p>
                    <p className="text-slate-500">Outstanding: {formatMoney(l.outstandingBalance, l.currency)} · EMI: {formatMoney(l.emiAmount, l.currency)} · Rate: {l.interestRate}%</p>
                  </div>
                  <button type="button" onClick={() => deleteLiabilityMutation.mutate(l.id)} className="text-slate-400 hover:text-rose-600">
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </li>
              ))}
            </ul>
          </section>

          {/* Investments (FD, RD, SIP, Mutual Funds) */}
          <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 space-y-3">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <PiggyBank className="h-4 w-4" />
              Investments, FDs & RDs
            </h2>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!invName.trim()) return;
                createInvestmentMutation.mutate({
                  name: invName.trim(),
                  investmentType: invType,
                  investedAmount: Number(invInvested) || 0,
                  currentValue: Number(invValue) || 0,
                  valueSource: invSource.trim() || "Manual entry",
                });
              }}
              className="grid gap-2 sm:grid-cols-3"
            >
              <input type="text" required value={invName} onChange={(e) => setInvName(e.target.value)} placeholder="Name (e.g. SBI FD)" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <select value={invType} onChange={(e) => setInvType(e.target.value as FinInvestmentType)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950">
                <option value="FD">FD</option>
                <option value="RD">RD</option>
                <option value="SIP">SIP</option>
                <option value="MUTUAL_FUND">Mutual Fund</option>
                <option value="STOCK">Stock</option>
                <option value="OTHER">Other</option>
              </select>
              <input type="number" step="0.01" value={invInvested} onChange={(e) => setInvInvested(e.target.value)} placeholder="Invested" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <input type="number" step="0.01" value={invValue} onChange={(e) => setInvValue(e.target.value)} placeholder="Current Value" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <input type="text" value={invSource} onChange={(e) => setInvSource(e.target.value)} placeholder="Value source" className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950" />
              <button type="submit" className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900">Add Investment</button>
            </form>
            <ul className="space-y-2 text-xs">
              {(investmentsQuery.data ?? []).map((inv) => (
                <li key={inv.id} className="flex items-center justify-between rounded-lg border border-slate-100 px-3 py-2 dark:border-slate-800">
                  <div>
                    <p className="font-medium">{inv.name} ({inv.investmentType})</p>
                    <p className="text-slate-500">
                      Value: {formatMoney(inv.currentValue, inv.currency)} · As of {inv.valueAsOfDate} ({inv.valueSource})
                    </p>
                  </div>
                  <button type="button" onClick={() => deleteInvestmentMutation.mutate(inv.id)} className="text-slate-400 hover:text-rose-600">
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </li>
              ))}
            </ul>
          </section>
        </div>
      )}
    </div>
  );
}
