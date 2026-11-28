export interface UserSummary {
  id: string;
  email: string;
  displayName: string;
}

export interface AuthStatus {
  initialized: boolean;
  authenticated: boolean;
  user: UserSummary | null;
}

export type ThemeMode = "light" | "dark" | "system";

export interface UserPreferences {
  defaultCurrency: string;
  timezone: string;
  theme: ThemeMode;
  dashboardLayout: Record<string, unknown>;
}

export interface AuditEvent {
  id: string;
  actor: string;
  action: string;
  targetType: string | null;
  targetId: string | null;
  metadata: Record<string, unknown>;
  createdAt: string;
}

export interface PageResponse<T> {
  content: T[];
  number: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ApiErrorPayload {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}

export class ApiClientError extends Error {
  readonly status: number;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message);
    this.name = "ApiClientError";
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

function getCookieValue(name: string): string | null {
  if (typeof document === "undefined") {
    return null;
  }
  const cookies = document.cookie.split(";");
  for (const part of cookies) {
    const trimmed = part.trim();
    if (trimmed.startsWith(`${name}=`)) {
      return decodeURIComponent(trimmed.slice(name.length + 1));
    }
  }
  return null;
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const method = (options.method ?? "GET").toUpperCase();
  const headers = new Headers(options.headers);

  if (options.body && !(options.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  if (!["GET", "HEAD", "OPTIONS", "TRACE"].includes(method)) {
    const csrfToken = getCookieValue("XSRF-TOKEN");
    if (csrfToken) {
      headers.set("X-XSRF-TOKEN", csrfToken);
    }
  }

  const response = await fetch(path, {
    ...options,
    method,
    headers,
    credentials: "include",
  });

  if (!response.ok) {
    let payload: ApiErrorPayload | null = null;
    try {
      payload = (await response.json()) as ApiErrorPayload;
    } catch {
      payload = null;
    }
    throw new ApiClientError(
      response.status,
      payload?.message ?? `Request failed with HTTP ${response.status}`,
      payload?.fieldErrors ?? {}
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export interface HealthResponse {
  status: string;
  components?: Record<string, { status: string }>;
}

export type CaptureType =
  | "UNCLASSIFIED"
  | "NOTE"
  | "IDEA"
  | "TASK"
  | "LINK"
  | "EXPENSE"
  | "VOICE_TRANSCRIPT"
  | "FILE";

export type InboxStatus = "INBOX" | "PROCESSED" | "ARCHIVED";

export type CaptureSourceType =
  | "MANUAL"
  | "QUICK_CAPTURE"
  | "BROWSER"
  | "VOICE"
  | "EMAIL_IMPORT"
  | "DRIVE";

export interface TagDto {
  id: string;
  name: string;
  normalizedName: string;
  color: string | null;
}

export interface DuplicateMatchDto {
  id: string;
  title: string | null;
  rawContent: string;
  status: InboxStatus;
  capturedAt: string;
}

export interface InboxItemDto {
  id: string;
  title: string | null;
  rawContent: string;
  captureType: CaptureType;
  status: InboxStatus;
  sourceType: CaptureSourceType;
  sourceUrl: string | null;
  normalizedUrl: string | null;
  convertedEntityType: string | null;
  convertedEntityId: string | null;
  tags: TagDto[];
  duplicateMatches: DuplicateMatchDto[];
  capturedAt: string;
  updatedAt: string;
}

export interface InboxSummaryDto {
  inboxCount: number;
  archivedCount: number;
  recentItems: InboxItemDto[];
}

export type IdeaStatus = "CAPTURED" | "REVIEWING" | "ACCEPTED" | "REJECTED" | "PARKED";
export type EffortEstimate = "SMALL" | "MEDIUM" | "LARGE" | "XL";
export type ProjectStatus = "PLANNED" | "ACTIVE" | "ON_HOLD" | "COMPLETED" | "ARCHIVED";
export type ProjectPriority = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
export type MilestoneStatus = "PLANNED" | "IN_PROGRESS" | "COMPLETED";
export type TaskStatus = "INBOX" | "TODO" | "IN_PROGRESS" | "BLOCKED" | "DONE";

export interface ProjectHealthDto {
  level: "HEALTHY" | "AT_RISK" | "NEEDS_ATTENTION" | "INACTIVE";
  overdueCount: number;
  blockedCount: number;
  openTaskCount: number;
  doneTaskCount: number;
  daysSinceLastActivity: number;
  explanation: string;
}

export interface ProjectActivityDto {
  id: string;
  kind: string;
  summary: string;
  occurredAt: string;
}

export interface MilestoneDto {
  id: string;
  projectId: string;
  title: string;
  description: string | null;
  targetDate: string | null;
  status: MilestoneStatus;
  sortOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface TaskDto {
  id: string;
  projectId: string | null;
  milestoneId: string | null;
  title: string;
  description: string | null;
  status: TaskStatus;
  priority: ProjectPriority;
  dueAt: string | null;
  completedAt: string | null;
  recurrenceRule: string | null;
  sourceInboxItemId: string | null;
  tags: TagDto[];
  createdAt: string;
  updatedAt: string;
}

export interface ProjectNoteDto {
  id: string;
  projectId: string;
  title: string;
  contentMd: string;
  createdAt: string;
  updatedAt: string;
}

export interface IdeaDto {
  id: string;
  title: string;
  description: string | null;
  problemStatement: string | null;
  targetUser: string | null;
  potentialValue: string | null;
  effortEstimate: EffortEstimate | null;
  status: IdeaStatus;
  sourceInboxItemId: string | null;
  convertedProjectId: string | null;
  tags: TagDto[];
  createdAt: string;
  updatedAt: string;
}

export interface ProjectSummaryDto {
  id: string;
  title: string;
  objective: string | null;
  scope: string | null;
  status: ProjectStatus;
  priority: ProjectPriority;
  startDate: string | null;
  targetDate: string | null;
  sourceIdeaId: string | null;
  tags: TagDto[];
  health: ProjectHealthDto;
  lastActivityAt: string;
  createdAt: string;
  updatedAt: string;
}

export interface ProjectDetailDto {
  project: ProjectSummaryDto;
  milestones: MilestoneDto[];
  tasks: TaskDto[];
  notes: ProjectNoteDto[];
  activity: ProjectActivityDto[];
}

export type ReminderRecurrence = "NONE" | "DAILY" | "WEEKLY" | "MONTHLY";
export type ReminderStatus = "PENDING" | "DONE" | "DISMISSED";

export interface ReminderDto {
  id: string;
  title: string;
  notes: string | null;
  remindAt: string;
  recurrence: ReminderRecurrence;
  status: ReminderStatus;
  linkedEntityType: string | null;
  linkedEntityId: string | null;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ReminderActionResultDto {
  reminder: ReminderDto;
  nextOccurrence: ReminderDto | null;
}

export interface CommandCenterDto {
  timezone: string;
  openTasksCount: number;
  ideasAwaitingReviewCount: number;
  overdueTasks: TaskDto[];
  todayTasks: TaskDto[];
  overdueReminders: ReminderDto[];
  upcomingReminders: ReminderDto[];
  activeProjects: ProjectSummaryDto[];
  recentIdeas: IdeaDto[];
  inboxSummary: InboxSummaryDto;
  recentKnowledge?: KnowledgeItemDto[];
  financeSummary?: MonthlyReportDto;
}

export type FinAccountType = "BANK" | "CASH" | "WALLET" | "CREDIT_CARD" | "INVESTMENT";
export type FinCategoryKind = "INCOME" | "EXPENSE";
export type FinDirection = "INCOME" | "EXPENSE" | "TRANSFER";
export type FinSourceType = "MANUAL" | "CSV_IMPORT" | "RECURRING";
export type FinRecurringFrequency = "DAILY" | "WEEKLY" | "MONTHLY" | "YEARLY";
export type FinInvestmentType = "FD" | "RD" | "SIP" | "MUTUAL_FUND" | "STOCK" | "OTHER";

export interface FinAccountDto {
  id: string;
  name: string;
  accountType: FinAccountType;
  currency: string;
  openingBalance: number;
  currentBalance: number;
  institutionName: string | null;
  archived: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface FinCategoryDto {
  id: string;
  name: string;
  kind: FinCategoryKind;
  color: string | null;
  createdAt: string;
}

export interface FinSplitLineDto {
  id: string;
  categoryId: string | null;
  categoryName: string | null;
  amount: number;
  notes: string | null;
}

export interface FinTransactionDto {
  id: string;
  accountId: string;
  accountName: string;
  transferAccountId: string | null;
  transferAccountName: string | null;
  categoryId: string | null;
  categoryName: string | null;
  direction: FinDirection;
  amount: number;
  currency: string;
  txnDate: string;
  merchant: string | null;
  notes: string | null;
  sourceType: FinSourceType;
  importBatchId: string | null;
  splits: FinSplitLineDto[];
  createdAt: string;
  updatedAt: string;
}

export interface CsvPreviewRowDto {
  rowNumber: number;
  txnDate: string;
  direction: FinDirection;
  amount: number;
  merchant: string;
  notes: string;
  suggestedCategoryId: string | null;
  rowHash: string;
  possibleDuplicate: boolean;
  duplicateReason: string | null;
  rawRow: Record<string, string>;
}

export interface CsvPreviewResponseDto {
  accountId: string;
  filename: string;
  totalRows: number;
  duplicateCount: number;
  warnings: string[];
  rows: CsvPreviewRowDto[];
}

export interface FinBudgetStatusDto {
  id: string;
  categoryId: string;
  categoryName: string;
  yearMonth: string;
  limitAmount: number;
  spentAmount: number;
  varianceAmount: number;
  currency: string;
}

export interface FinRecurringRuleDto {
  id: string;
  accountId: string;
  accountName: string;
  categoryId: string | null;
  categoryName: string | null;
  direction: FinDirection;
  amount: number;
  currency: string;
  merchant: string | null;
  notes: string | null;
  frequency: FinRecurringFrequency;
  nextRunDate: string;
  active: boolean;
}

export interface FinLiabilityDto {
  id: string;
  name: string;
  lender: string | null;
  principalAmount: number;
  outstandingBalance: number;
  interestRate: number;
  emiAmount: number;
  dueDay: number | null;
  tenureMonths: number | null;
  currency: string;
  notes: string | null;
  updatedAt: string;
}

export interface FinInvestmentDto {
  id: string;
  name: string;
  investmentType: FinInvestmentType;
  investedAmount: number;
  currentValue: number;
  gainLossAmount: number;
  currency: string;
  institution: string | null;
  maturityDate: string | null;
  valueAsOfDate: string;
  valueSource: string;
  notes: string | null;
  updatedAt: string;
}

export interface MonthlyReportDto {
  yearMonth: string;
  currency: string;
  totalNetBalance: number;
  incomeTotal: number;
  expenseTotal: number;
  netSavings: number;
  transferVolume: number;
  categoryBreakdown: {
    categoryId: string | null;
    categoryName: string;
    spentAmount: number;
    budgetLimit: number | null;
  }[];
  budgets: FinBudgetStatusDto[];
  monthlyTrend: {
    yearMonth: string;
    incomeTotal: number;
    expenseTotal: number;
    netSavings: number;
  }[];
  totalLiabilityBalance: number;
  totalMonthlyEmi: number;
  totalInvestmentValue: number;
}

export type IntegrationProvider = "GOOGLE" | "GITHUB";
export type ConnectionStatus = "DISCONNECTED" | "CONNECTED" | "EXPIRED" | "REVOKED" | "ERROR";
export type ProposalStatus = "PENDING" | "EXECUTED" | "REJECTED" | "FAILED";
export type IntegrationActionType =
  | "CREATE_CALENDAR_EVENT"
  | "CREATE_GMAIL_DRAFT"
  | "BACKUP_TO_DRIVE"
  | "CREATE_GITHUB_ISSUE";

export interface IntegrationConnectionDto {
  provider: IntegrationProvider;
  status: ConnectionStatus;
  configured: boolean;
  accountLabel: string | null;
  grantedScopes: string[];
  tokenExpiresAt: string | null;
  lastSyncedAt: string | null;
  lastError: string | null;
}

export interface IntegrationSyncItemDto {
  id: string;
  provider: IntegrationProvider;
  itemKind: string;
  externalId: string;
  title: string;
  subtitle: string | null;
  externalUrl: string | null;
  occurredAt: string | null;
  metadata: Record<string, unknown>;
  syncedAt: string;
}

export interface IntegrationProposalDto {
  id: string;
  provider: IntegrationProvider;
  actionType: IntegrationActionType;
  status: ProposalStatus;
  summary: string;
  payload: Record<string, unknown>;
  externalId: string | null;
  externalUrl: string | null;
  errorMessage: string | null;
  createdAt: string;
  resolvedAt: string | null;
}

export interface IntegrationOverviewDto {
  connections: IntegrationConnectionDto[];
  syncedItems: IntegrationSyncItemDto[];
  proposals: IntegrationProposalDto[];
}

export type AssistantProvider = "LOCAL_GROUNDED" | "GEMINI" | "OPENAI_COMPATIBLE" | "OLLAMA";

export type AssistantActionType =
  | "CREATE_TASK"
  | "CREATE_REMINDER"
  | "CREATE_INBOX_ITEM"
  | "CREATE_KNOWLEDGE_NOTE"
  | "CREATE_IDEA"
  | "RECORD_EXPENSE"
  | "RECORD_INCOME";

export type AssistantProposalStatus = "PENDING" | "APPROVED" | "AUTO_EXECUTED" | "REJECTED" | "FAILED";

export interface AssistantSettingsDto {
  provider: AssistantProvider;
  modelName: string | null;
  baseUrl: string | null;
  hasApiKey: boolean;
  autoRunLowRisk: boolean;
  voiceRepliesEnabled: boolean;
}

export interface UpdateAssistantSettingsRequest {
  provider?: AssistantProvider;
  modelName?: string | null;
  baseUrl?: string | null;
  apiKey?: string | null;
  clearApiKey?: boolean;
  autoRunLowRisk?: boolean;
  voiceRepliesEnabled?: boolean;
}

export interface TestAssistantConnectionDto {
  ok: boolean;
  provider: AssistantProvider;
  modelName: string;
  message: string;
}

export interface AssistantSourceCitationDto {
  entityType: string;
  id: string;
  title: string;
  snippet: string;
  route: string;
}

export interface AssistantProposalDto {
  id: string;
  threadId: string;
  messageId: string;
  actionType: AssistantActionType;
  status: AssistantProposalStatus;
  summary: string;
  payload: Record<string, unknown>;
  createdEntityType: string | null;
  createdEntityId: string | null;
  createdRoute: string | null;
  errorMessage: string | null;
  createdAt: string;
  resolvedAt: string | null;
}

export interface AssistantMessageDto {
  id: string;
  threadId: string;
  role: "USER" | "ASSISTANT";
  content: string;
  inputMode: "TEXT" | "VOICE";
  modelMode: string;
  sources: AssistantSourceCitationDto[];
  proposals: AssistantProposalDto[];
  createdAt: string;
}

export interface AssistantThreadSummaryDto {
  id: string;
  title: string;
  createdAt: string;
  updatedAt: string;
}

export interface AssistantThreadDetailDto {
  thread: AssistantThreadSummaryDto;
  messages: AssistantMessageDto[];
}

export type KnowledgeItemType =
  | "LINK"
  | "ARTICLE"
  | "NOTE"
  | "CODE_SNIPPET"
  | "DOCUMENT"
  | "PDF";

export type ExtractionStatus =
  | "NOT_APPLICABLE"
  | "EXTRACTED"
  | "PARTIAL"
  | "FAILED"
  | "UNSUPPORTED";

export type KnowledgeLinkTargetType = "KNOWLEDGE_ITEM" | "PROJECT" | "TASK" | "IDEA";

export interface KnowledgeCollectionDto {
  id: string;
  name: string;
  description: string | null;
  color: string | null;
  itemCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface KnowledgeLinkDto {
  id: string;
  sourceItemId: string;
  sourceTitle: string;
  targetType: KnowledgeLinkTargetType;
  targetId: string;
  targetTitle: string;
  targetRoute: string;
  relationLabel: string | null;
  createdAt: string;
}

export interface KnowledgeItemDto {
  id: string;
  collectionId: string | null;
  collectionName: string | null;
  itemType: KnowledgeItemType;
  title: string;
  description: string | null;
  sourceUrl: string | null;
  normalizedUrl: string | null;
  sourceDomain: string | null;
  contentMd: string | null;
  codeLanguage: string | null;
  storedFileId: string | null;
  originalFilename: string | null;
  detectedContentType: string | null;
  fileSizeBytes: number | null;
  extractionStatus: ExtractionStatus;
  extractedText: string | null;
  extractionError: string | null;
  pageCount: number | null;
  sourceInboxItemId: string | null;
  tags: TagDto[];
  createdAt: string;
  updatedAt: string;
}

export interface KnowledgeDetailDto {
  item: KnowledgeItemDto;
  outgoingLinks: KnowledgeLinkDto[];
  backlinks: KnowledgeLinkDto[];
}

export type SearchEntityType =
  | "INBOX_ITEM"
  | "IDEA"
  | "PROJECT"
  | "TASK"
  | "PROJECT_NOTE"
  | "REMINDER"
  | "KNOWLEDGE_ITEM"
  | "FINANCE_TRANSACTION";

export interface SearchResultItemDto {
  id: string;
  entityType: SearchEntityType;
  title: string;
  snippet: string;
  status: string | null;
  route: string;
  score: number;
  updatedAt: string;
}

export interface SearchResponseDto {
  query: string;
  totalCount: number;
  results: SearchResultItemDto[];
}

export const api = {
  getAuthStatus: () => request<AuthStatus>("/api/v1/auth/status"),

  bootstrapOwner: (body: { email: string; displayName: string; password: string }) =>
    request<UserSummary>("/api/v1/auth/bootstrap", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  login: (body: { email: string; password: string }) =>
    request<UserSummary>("/api/v1/auth/login", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  logout: () =>
    request<void>("/api/v1/auth/logout", {
      method: "POST",
    }),

  getPreferences: () => request<UserPreferences>("/api/v1/settings/preferences"),

  updatePreferences: (body: {
    defaultCurrency: string;
    timezone: string;
    theme: ThemeMode;
    dashboardLayout?: Record<string, unknown>;
  }) =>
    request<UserPreferences>("/api/v1/settings/preferences", {
      method: "PUT",
      body: JSON.stringify(body),
    }),

  getAuditEvents: (page = 0, size = 15) =>
    request<PageResponse<AuditEvent>>(`/api/v1/audit?page=${page}&size=${size}`),

  getHealth: async (): Promise<HealthResponse> => {
    const response = await fetch("/actuator/health", { credentials: "include" });
    if (response.ok || response.status === 503) {
      return (await response.json()) as HealthResponse;
    }
    throw new ApiClientError(response.status, `Health check failed with HTTP ${response.status}`);
  },

  listInbox: (params: {
    status?: InboxStatus | "ALL";
    captureType?: CaptureType | "ALL";
    tag?: string | null;
    page?: number;
    size?: number;
  } = {}) => {
    const search = new URLSearchParams();
    if (params.status && params.status !== "ALL") search.set("status", params.status);
    if (params.captureType && params.captureType !== "ALL") search.set("captureType", params.captureType);
    if (params.tag) search.set("tag", params.tag);
    search.set("page", String(params.page ?? 0));
    search.set("size", String(params.size ?? 20));
    return request<PageResponse<InboxItemDto>>(`/api/v1/capture/inbox?${search.toString()}`);
  },

  getInboxSummary: () => request<InboxSummaryDto>("/api/v1/capture/inbox/summary"),

  createInboxItem: (body: {
    title?: string;
    rawContent: string;
    captureType?: CaptureType;
    sourceType?: CaptureSourceType;
    sourceUrl?: string;
    tags?: string[];
  }) =>
    request<InboxItemDto>("/api/v1/capture/inbox", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateInboxItem: (
    id: string,
    body: {
      title?: string;
      captureType?: CaptureType;
      status?: InboxStatus;
      sourceUrl?: string;
      tags?: string[];
    }
  ) =>
    request<InboxItemDto>(`/api/v1/capture/inbox/${id}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  deleteInboxItem: (id: string) =>
    request<void>(`/api/v1/capture/inbox/${id}`, {
      method: "DELETE",
    }),

  listTags: () => request<TagDto[]>("/api/v1/tags"),

  listIdeas: (params: { status?: IdeaStatus | "ALL"; page?: number; size?: number } = {}) => {
    const search = new URLSearchParams();
    if (params.status && params.status !== "ALL") search.set("status", params.status);
    search.set("page", String(params.page ?? 0));
    search.set("size", String(params.size ?? 30));
    return request<PageResponse<IdeaDto>>(`/api/v1/ideas?${search.toString()}`);
  },

  createIdea: (body: {
    title: string;
    description?: string;
    problemStatement?: string;
    targetUser?: string;
    potentialValue?: string;
    effortEstimate?: EffortEstimate;
    status?: IdeaStatus;
    tags?: string[];
  }) =>
    request<IdeaDto>("/api/v1/ideas", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateIdea: (
    id: string,
    body: {
      title?: string;
      description?: string;
      problemStatement?: string;
      targetUser?: string;
      potentialValue?: string;
      effortEstimate?: EffortEstimate;
      status?: IdeaStatus;
      tags?: string[];
    }
  ) =>
    request<IdeaDto>(`/api/v1/ideas/${id}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  convertInboxToIdea: (inboxItemId: string) =>
    request<IdeaDto>(`/api/v1/ideas/from-inbox/${inboxItemId}`, {
      method: "POST",
    }),

  convertIdeaToProject: (
    ideaId: string,
    body?: {
      title?: string;
      objective?: string;
      scope?: string;
      priority?: ProjectPriority;
    }
  ) =>
    request<ProjectSummaryDto>(`/api/v1/ideas/${ideaId}/convert-to-project`, {
      method: "POST",
      body: JSON.stringify(body ?? {}),
    }),

  deleteIdea: (id: string) =>
    request<void>(`/api/v1/ideas/${id}`, {
      method: "DELETE",
    }),

  listProjects: (status?: ProjectStatus | "ALL") => {
    const search = new URLSearchParams();
    if (status && status !== "ALL") search.set("status", status);
    const qs = search.toString();
    return request<ProjectSummaryDto[]>(`/api/v1/projects${qs ? `?${qs}` : ""}`);
  },

  createProject: (body: {
    title: string;
    objective?: string;
    scope?: string;
    status?: ProjectStatus;
    priority?: ProjectPriority;
    startDate?: string;
    targetDate?: string;
    tags?: string[];
  }) =>
    request<ProjectSummaryDto>("/api/v1/projects", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  getProjectDetail: (id: string) => request<ProjectDetailDto>(`/api/v1/projects/${id}`),

  updateProject: (
    id: string,
    body: {
      title?: string;
      objective?: string;
      scope?: string;
      status?: ProjectStatus;
      priority?: ProjectPriority;
      startDate?: string;
      targetDate?: string;
      tags?: string[];
    }
  ) =>
    request<ProjectSummaryDto>(`/api/v1/projects/${id}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  deleteProject: (id: string) =>
    request<void>(`/api/v1/projects/${id}`, {
      method: "DELETE",
    }),

  createMilestone: (
    projectId: string,
    body: {
      title: string;
      description?: string;
      targetDate?: string;
      status?: MilestoneStatus;
    }
  ) =>
    request<MilestoneDto>(`/api/v1/projects/${projectId}/milestones`, {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateMilestone: (
    milestoneId: string,
    body: {
      title?: string;
      description?: string;
      targetDate?: string;
      status?: MilestoneStatus;
    }
  ) =>
    request<MilestoneDto>(`/api/v1/milestones/${milestoneId}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  deleteMilestone: (milestoneId: string) =>
    request<void>(`/api/v1/milestones/${milestoneId}`, {
      method: "DELETE",
    }),

  listTasks: (params: { projectId?: string; status?: TaskStatus } = {}) => {
    const search = new URLSearchParams();
    if (params.projectId) search.set("projectId", params.projectId);
    if (params.status) search.set("status", params.status);
    const qs = search.toString();
    return request<TaskDto[]>(`/api/v1/tasks${qs ? `?${qs}` : ""}`);
  },

  createTask: (body: {
    projectId?: string;
    milestoneId?: string;
    title: string;
    description?: string;
    status?: TaskStatus;
    priority?: ProjectPriority;
    dueAt?: string;
    tags?: string[];
  }) =>
    request<TaskDto>("/api/v1/tasks", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  convertInboxToTask: (inboxItemId: string) =>
    request<TaskDto>(`/api/v1/tasks/from-inbox/${inboxItemId}`, {
      method: "POST",
    }),

  updateTask: (
    id: string,
    body: {
      projectId?: string;
      milestoneId?: string;
      clearMilestone?: boolean;
      clearDueAt?: boolean;
      title?: string;
      description?: string;
      status?: TaskStatus;
      priority?: ProjectPriority;
      dueAt?: string;
      tags?: string[];
    }
  ) =>
    request<TaskDto>(`/api/v1/tasks/${id}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  deleteTask: (id: string) =>
    request<void>(`/api/v1/tasks/${id}`, {
      method: "DELETE",
    }),

  createProjectNote: (projectId: string, body: { title: string; contentMd: string }) =>
    request<ProjectNoteDto>(`/api/v1/projects/${projectId}/notes`, {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateProjectNote: (noteId: string, body: { title?: string; contentMd?: string }) =>
    request<ProjectNoteDto>(`/api/v1/project-notes/${noteId}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  deleteProjectNote: (noteId: string) =>
    request<void>(`/api/v1/project-notes/${noteId}`, {
      method: "DELETE",
    }),

  listReminders: (status?: ReminderStatus | "ALL") => {
    const search = new URLSearchParams();
    if (status && status !== "ALL") search.set("status", status);
    const qs = search.toString();
    return request<ReminderDto[]>(`/api/v1/reminders${qs ? `?${qs}` : ""}`);
  },

  createReminder: (body: {
    title: string;
    notes?: string;
    remindAt: string;
    recurrence?: ReminderRecurrence;
  }) =>
    request<ReminderDto>("/api/v1/reminders", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  updateReminder: (
    id: string,
    body: {
      title?: string;
      notes?: string;
      remindAt?: string;
      recurrence?: ReminderRecurrence;
      status?: ReminderStatus;
    }
  ) =>
    request<ReminderActionResultDto>(`/api/v1/reminders/${id}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  deleteReminder: (id: string) =>
    request<void>(`/api/v1/reminders/${id}`, {
      method: "DELETE",
    }),

  getCommandCenter: () => request<CommandCenterDto>("/api/v1/command-center"),

  globalSearch: (query: string, types?: SearchEntityType[], limit = 20) => {
    const search = new URLSearchParams();
    search.set("q", query);
    if (types && types.length > 0) search.set("types", types.join(","));
    search.set("limit", String(limit));
    return request<SearchResponseDto>(`/api/v1/search?${search.toString()}`);
  },

  downloadExport: async (kind: "core.json" | "tasks.csv" | "core.zip"): Promise<string> => {
    const response = await fetch(`/api/v1/export/${kind}`, {
      method: "GET",
      credentials: "include",
    });
    if (!response.ok) {
      let payload: ApiErrorPayload | null = null;
      try {
        payload = (await response.json()) as ApiErrorPayload;
      } catch {
        payload = null;
      }
      throw new ApiClientError(
        response.status,
        payload?.message ?? `Export failed with HTTP ${response.status}`
      );
    }
    const disposition = response.headers.get("Content-Disposition") ?? "";
    const match = disposition.match(/filename="?([^"]+)"?/i);
    const filename = match?.[1] ?? `lifeos-${kind}`;
    const blob = await response.blob();
    const objectUrl = URL.createObjectURL(blob);
    try {
      const anchor = document.createElement("a");
      anchor.href = objectUrl;
      anchor.download = filename;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
    } finally {
      URL.revokeObjectURL(objectUrl);
    }
    return filename;
  },

  listKnowledgeCollections: () => request<KnowledgeCollectionDto[]>("/api/v1/knowledge/collections"),

  createKnowledgeCollection: (body: { name: string; description?: string; color?: string }) =>
    request<KnowledgeCollectionDto>("/api/v1/knowledge/collections", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  deleteKnowledgeCollection: (id: string) =>
    request<void>(`/api/v1/knowledge/collections/${id}`, {
      method: "DELETE",
    }),

  listKnowledgeItems: (params?: {
    collectionId?: string;
    itemType?: KnowledgeItemType;
    extractionStatus?: ExtractionStatus;
    tag?: string;
  }) => {
    const search = new URLSearchParams();
    if (params?.collectionId) search.set("collectionId", params.collectionId);
    if (params?.itemType) search.set("itemType", params.itemType);
    if (params?.extractionStatus) search.set("extractionStatus", params.extractionStatus);
    if (params?.tag) search.set("tag", params.tag);
    const qs = search.toString();
    return request<KnowledgeItemDto[]>(`/api/v1/knowledge/items${qs ? `?${qs}` : ""}`);
  },

  getKnowledgeItem: (id: string) => request<KnowledgeDetailDto>(`/api/v1/knowledge/items/${id}`),

  createKnowledgeItem: (body: {
    collectionId?: string | null;
    itemType?: KnowledgeItemType;
    title: string;
    description?: string;
    sourceUrl?: string;
    contentMd?: string;
    codeLanguage?: string;
    tags?: string[];
  }) =>
    request<KnowledgeItemDto>("/api/v1/knowledge/items", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  uploadKnowledgeDocument: (formData: FormData) =>
    request<KnowledgeItemDto>("/api/v1/knowledge/items/upload", {
      method: "POST",
      body: formData,
    }),

  downloadKnowledgeFile: async (itemId: string, fallbackFilename: string): Promise<void> => {
    const response = await fetch(`/api/v1/knowledge/items/${itemId}/file`, {
      method: "GET",
      credentials: "include",
    });
    if (!response.ok) {
      throw new ApiClientError(response.status, `Download failed with HTTP ${response.status}`);
    }
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    try {
      const a = document.createElement("a");
      a.href = url;
      a.download = fallbackFilename;
      document.body.appendChild(a);
      a.click();
      a.remove();
    } finally {
      URL.revokeObjectURL(url);
    }
  },

  updateKnowledgeItem: (
    id: string,
    body: {
      collectionId?: string | null;
      clearCollection?: boolean;
      itemType?: KnowledgeItemType;
      title?: string;
      description?: string;
      sourceUrl?: string;
      contentMd?: string;
      codeLanguage?: string;
      tags?: string[];
    }
  ) =>
    request<KnowledgeItemDto>(`/api/v1/knowledge/items/${id}`, {
      method: "PATCH",
      body: JSON.stringify(body),
    }),

  deleteKnowledgeItem: (id: string) =>
    request<void>(`/api/v1/knowledge/items/${id}`, {
      method: "DELETE",
    }),

  convertInboxToKnowledge: (
    inboxItemId: string,
    body?: { collectionId?: string; itemType?: KnowledgeItemType; title?: string }
  ) =>
    request<KnowledgeItemDto>(`/api/v1/knowledge/items/from-inbox/${inboxItemId}`, {
      method: "POST",
      body: JSON.stringify(body ?? {}),
    }),

  addKnowledgeLink: (
    itemId: string,
    body: { targetType: KnowledgeLinkTargetType; targetId: string; relationLabel?: string }
  ) =>
    request<KnowledgeLinkDto>(`/api/v1/knowledge/items/${itemId}/links`, {
      method: "POST",
      body: JSON.stringify(body),
    }),

  removeKnowledgeLink: (itemId: string, linkId: string) =>
    request<void>(`/api/v1/knowledge/items/${itemId}/links/${linkId}`, {
      method: "DELETE",
    }),

  getKnowledgeBacklinks: (targetType: KnowledgeLinkTargetType, targetId: string) =>
    request<KnowledgeLinkDto[]>(
      `/api/v1/knowledge/backlinks?targetType=${encodeURIComponent(targetType)}&targetId=${encodeURIComponent(targetId)}`
    ),

  listFinAccounts: () => request<FinAccountDto[]>("/api/v1/finance/accounts"),
  createFinAccount: (body: {
    name: string;
    accountType: FinAccountType;
    currency?: string;
    openingBalance?: number;
    institutionName?: string;
  }) => request<FinAccountDto>("/api/v1/finance/accounts", { method: "POST", body: JSON.stringify(body) }),
  deleteFinAccount: (id: string) => request<void>(`/api/v1/finance/accounts/${id}`, { method: "DELETE" }),

  listFinCategories: () => request<FinCategoryDto[]>("/api/v1/finance/categories"),
  createFinCategory: (body: { name: string; kind: FinCategoryKind; color?: string }) =>
    request<FinCategoryDto>("/api/v1/finance/categories", { method: "POST", body: JSON.stringify(body) }),
  deleteFinCategory: (id: string) => request<void>(`/api/v1/finance/categories/${id}`, { method: "DELETE" }),

  listFinTransactions: (params?: {
    accountId?: string;
    direction?: FinDirection;
    startDate?: string;
    endDate?: string;
  }) => {
    const search = new URLSearchParams();
    if (params?.accountId) search.set("accountId", params.accountId);
    if (params?.direction) search.set("direction", params.direction);
    if (params?.startDate) search.set("startDate", params.startDate);
    if (params?.endDate) search.set("endDate", params.endDate);
    const qs = search.toString();
    return request<FinTransactionDto[]>(`/api/v1/finance/transactions${qs ? `?${qs}` : ""}`);
  },
  createFinTransaction: (body: {
    accountId: string;
    transferAccountId?: string | null;
    categoryId?: string | null;
    direction: FinDirection;
    amount: number;
    txnDate: string;
    merchant?: string;
    notes?: string;
    splits?: { categoryId?: string | null; amount: number; notes?: string }[];
  }) => request<FinTransactionDto>("/api/v1/finance/transactions", { method: "POST", body: JSON.stringify(body) }),
  deleteFinTransaction: (id: string) =>
    request<void>(`/api/v1/finance/transactions/${id}`, { method: "DELETE" }),

  previewFinCsv: (accountId: string, file: File) => {
    const fd = new FormData();
    fd.append("accountId", accountId);
    fd.append("file", file);
    return request<CsvPreviewResponseDto>("/api/v1/finance/imports/preview", { method: "POST", body: fd });
  },
  commitFinCsv: (body: {
    accountId: string;
    rows: {
      txnDate: string;
      direction: FinDirection;
      amount: number;
      merchant?: string;
      notes?: string;
      categoryId?: string | null;
      rowHash?: string;
      rawRow?: Record<string, string>;
    }[];
  }) =>
    request<{ importBatchId: string; importedCount: number }>("/api/v1/finance/imports/commit", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  listFinBudgets: (month: string) =>
    request<FinBudgetStatusDto[]>(`/api/v1/finance/budgets?month=${encodeURIComponent(month)}`),
  upsertFinBudget: (body: { categoryId: string; yearMonth: string; limitAmount: number }) =>
    request<FinBudgetStatusDto>("/api/v1/finance/budgets", { method: "PUT", body: JSON.stringify(body) }),
  deleteFinBudget: (id: string) => request<void>(`/api/v1/finance/budgets/${id}`, { method: "DELETE" }),

  listFinRecurring: () => request<FinRecurringRuleDto[]>("/api/v1/finance/recurring"),
  createFinRecurring: (body: {
    accountId: string;
    categoryId?: string | null;
    direction: FinDirection;
    amount: number;
    merchant?: string;
    notes?: string;
    frequency: FinRecurringFrequency;
    nextRunDate: string;
  }) => request<FinRecurringRuleDto>("/api/v1/finance/recurring", { method: "POST", body: JSON.stringify(body) }),
  executeFinRecurring: (id: string) =>
    request<FinTransactionDto>(`/api/v1/finance/recurring/${id}/execute`, { method: "POST" }),
  deleteFinRecurring: (id: string) => request<void>(`/api/v1/finance/recurring/${id}`, { method: "DELETE" }),

  listFinLiabilities: () => request<FinLiabilityDto[]>("/api/v1/finance/liabilities"),
  createFinLiability: (body: {
    name: string;
    lender?: string;
    principalAmount: number;
    outstandingBalance: number;
    interestRate?: number;
    emiAmount?: number;
    dueDay?: number;
    tenureMonths?: number;
    notes?: string;
  }) => request<FinLiabilityDto>("/api/v1/finance/liabilities", { method: "POST", body: JSON.stringify(body) }),
  deleteFinLiability: (id: string) => request<void>(`/api/v1/finance/liabilities/${id}`, { method: "DELETE" }),

  listFinInvestments: () => request<FinInvestmentDto[]>("/api/v1/finance/investments"),
  createFinInvestment: (body: {
    name: string;
    investmentType: FinInvestmentType;
    investedAmount: number;
    currentValue: number;
    institution?: string;
    maturityDate?: string;
    valueAsOfDate?: string;
    valueSource?: string;
    notes?: string;
  }) => request<FinInvestmentDto>("/api/v1/finance/investments", { method: "POST", body: JSON.stringify(body) }),
  deleteFinInvestment: (id: string) => request<void>(`/api/v1/finance/investments/${id}`, { method: "DELETE" }),

  getFinMonthlyReport: (month: string) =>
    request<MonthlyReportDto>(`/api/v1/finance/reports/monthly?month=${encodeURIComponent(month)}`),

  downloadFinTransactionsCsv: async (): Promise<void> => {
    const response = await fetch("/api/v1/finance/export/transactions.csv", {
      method: "GET",
      credentials: "include",
    });
    if (!response.ok) {
      throw new ApiClientError(response.status, `Export failed with HTTP ${response.status}`);
    }
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    try {
      const a = document.createElement("a");
      a.href = url;
      a.download = `lifeos-transactions-${new Date().toISOString().slice(0, 10)}.csv`;
      document.body.appendChild(a);
      a.click();
      a.remove();
    } finally {
      URL.revokeObjectURL(url);
    }
  },

  getIntegrationsOverview: () => request<IntegrationOverviewDto>("/api/v1/integrations"),

  startGoogleOAuth: (includeWriteScopes = false) =>
    request<{ authorizationUrl: string; requestedScopes: string[] }>(
      `/api/v1/integrations/google/auth-url?includeWriteScopes=${includeWriteScopes}`,
      { method: "POST" }
    ),

  connectGithub: (personalAccessToken: string) =>
    request<IntegrationConnectionDto>("/api/v1/integrations/github/connect", {
      method: "POST",
      body: JSON.stringify({ personalAccessToken }),
    }),

  syncIntegration: (provider: IntegrationProvider) =>
    request<IntegrationSyncItemDto[]>(`/api/v1/integrations/${provider}/sync`, { method: "POST" }),

  disconnectIntegration: (provider: IntegrationProvider) =>
    request<void>(`/api/v1/integrations/${provider}`, { method: "DELETE" }),

  proposeIntegrationAction: (body: {
    provider: IntegrationProvider;
    actionType: IntegrationActionType;
    summary: string;
    payload: Record<string, unknown>;
  }) =>
    request<IntegrationProposalDto>("/api/v1/integrations/proposals", {
      method: "POST",
      body: JSON.stringify(body),
    }),

  approveIntegrationProposal: (id: string) =>
    request<IntegrationProposalDto>(`/api/v1/integrations/proposals/${id}/approve`, {
      method: "POST",
    }),

  rejectIntegrationProposal: (id: string) =>
    request<IntegrationProposalDto>(`/api/v1/integrations/proposals/${id}/reject`, {
      method: "POST",
    }),

  listAssistantThreads: () => request<AssistantThreadSummaryDto[]>("/api/v1/assistant/threads"),
  createAssistantThread: (title?: string) =>
    request<AssistantThreadSummaryDto>("/api/v1/assistant/threads", {
      method: "POST",
      body: JSON.stringify(title ? { title } : {}),
    }),
  getAssistantThread: (id: string) => request<AssistantThreadDetailDto>(`/api/v1/assistant/threads/${id}`),
  deleteAssistantThread: (id: string) =>
    request<void>(`/api/v1/assistant/threads/${id}`, { method: "DELETE" }),
  sendAssistantMessage: (threadId: string, content: string, inputMode: "TEXT" | "VOICE" = "TEXT") =>
    request<AssistantMessageDto>(`/api/v1/assistant/threads/${threadId}/messages`, {
      method: "POST",
      body: JSON.stringify({ content, inputMode }),
    }),
  approveAssistantProposal: (id: string) =>
    request<AssistantProposalDto>(`/api/v1/assistant/proposals/${id}/approve`, { method: "POST" }),
  rejectAssistantProposal: (id: string) =>
    request<AssistantProposalDto>(`/api/v1/assistant/proposals/${id}/reject`, { method: "POST" }),
  getAssistantSettings: () => request<AssistantSettingsDto>("/api/v1/assistant/settings"),
  updateAssistantSettings: (body: UpdateAssistantSettingsRequest) =>
    request<AssistantSettingsDto>("/api/v1/assistant/settings", {
      method: "PUT",
      body: JSON.stringify(body),
    }),
  testAssistantSettings: () =>
    request<TestAssistantConnectionDto>("/api/v1/assistant/settings/test", { method: "POST" }),
};
