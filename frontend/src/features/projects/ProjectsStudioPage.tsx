import { FormEvent, useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import {
  ArrowRight,
  CheckSquare,
  FolderKanban,
  Lightbulb,
  Pencil,
  Plus,
  Rocket,
  Trash2,
} from "lucide-react";
import {
  ApiClientError,
  api,
  type EffortEstimate,
  type IdeaDto,
  type IdeaStatus,
  type ProjectPriority,
  type ProjectStatus,
  type TaskStatus,
} from "@/lib/api";

const IDEA_STATUS_TABS: { value: IdeaStatus | "ALL"; label: string }[] = [
  { value: "ALL", label: "All" },
  { value: "CAPTURED", label: "Captured" },
  { value: "REVIEWING", label: "Reviewing" },
  { value: "ACCEPTED", label: "Accepted" },
  { value: "PARKED", label: "Parked" },
  { value: "REJECTED", label: "Rejected" },
];

const PROJECT_STATUS_TABS: { value: ProjectStatus | "ALL"; label: string }[] = [
  { value: "ALL", label: "All" },
  { value: "ACTIVE", label: "Active" },
  { value: "PLANNED", label: "Planned" },
  { value: "ON_HOLD", label: "On Hold" },
  { value: "COMPLETED", label: "Completed" },
  { value: "ARCHIVED", label: "Archived" },
];

const EFFORT_OPTIONS: EffortEstimate[] = ["SMALL", "MEDIUM", "LARGE", "XL"];
const PRIORITY_OPTIONS: ProjectPriority[] = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];
const TASK_STATUSES: TaskStatus[] = ["INBOX", "TODO", "IN_PROGRESS", "BLOCKED", "DONE"];

const STATUS_BADGE_CLASSES: Record<IdeaStatus, string> = {
  CAPTURED: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
  REVIEWING: "bg-sky-100 text-sky-800 dark:bg-sky-950/60 dark:text-sky-300",
  ACCEPTED: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300",
  PARKED: "bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300",
  REJECTED: "bg-rose-100 text-rose-800 dark:bg-rose-950/60 dark:text-rose-300",
};

const HEALTH_BADGE_CLASSES: Record<string, string> = {
  HEALTHY: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300",
  AT_RISK: "bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300",
  NEEDS_ATTENTION: "bg-rose-100 text-rose-800 dark:bg-rose-950/60 dark:text-rose-300",
  INACTIVE: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
};

export function ProjectsStudioPage() {
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();

  const tabParam = searchParams.get("tab");
  const initialTab: "projects" | "ideas" | "tasks" =
    tabParam === "ideas" || tabParam === "tasks" ? tabParam : "projects";

  const [activeTab, setActiveTabState] = useState<"projects" | "ideas" | "tasks">(initialTab);

  useEffect(() => {
    const param = searchParams.get("tab");
    if (param === "ideas" || param === "tasks" || param === "projects") {
      setActiveTabState(param);
    }
  }, [searchParams]);

  function setActiveTab(tab: "projects" | "ideas" | "tasks") {
    setActiveTabState(tab);
    setSearchParams(tab === "projects" ? {} : { tab }, { replace: true });
  }
  const [statusFilter, setStatusFilter] = useState<IdeaStatus | "ALL">("ALL");
  const [projectStatusFilter, setProjectStatusFilter] = useState<ProjectStatus | "ALL">("ALL");
  const [showCreateForm, setShowCreateForm] = useState(false);
  const [showNewProjectForm, setShowNewProjectForm] = useState(false);

  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [problemStatement, setProblemStatement] = useState("");
  const [targetUser, setTargetUser] = useState("");
  const [potentialValue, setPotentialValue] = useState("");
  const [effortEstimate, setEffortEstimate] = useState<EffortEstimate | "">("");
  const [tagInput, setTagInput] = useState("");
  const [formError, setFormError] = useState<string | null>(null);

  const [newProjTitle, setNewProjTitle] = useState("");
  const [newProjObjective, setNewProjObjective] = useState("");
  const [newProjPriority, setNewProjPriority] = useState<ProjectPriority>("MEDIUM");
  const [newProjTargetDate, setNewProjTargetDate] = useState("");
  const [newProjTags, setNewProjTags] = useState("");
  const [projFormError, setProjFormError] = useState<string | null>(null);

  const [quickTaskTitle, setQuickTaskTitle] = useState("");

  const [editingId, setEditingId] = useState<string | null>(null);
  const [editTitle, setEditTitle] = useState("");
  const [editDescription, setEditDescription] = useState("");
  const [editProblem, setEditProblem] = useState("");
  const [editTargetUser, setEditTargetUser] = useState("");
  const [editPotentialValue, setEditPotentialValue] = useState("");
  const [editEffort, setEditEffort] = useState<EffortEstimate | "">("");
  const [editTags, setEditTags] = useState("");
  const [editError, setEditError] = useState<string | null>(null);

  const [convertingIdeaId, setConvertingIdeaId] = useState<string | null>(null);
  const [convertPriority, setConvertPriority] = useState<ProjectPriority>("MEDIUM");
  const [convertError, setConvertError] = useState<string | null>(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);

  const ideasQuery = useQuery({
    queryKey: ["ideas", statusFilter],
    queryFn: () => api.listIdeas({ status: statusFilter, page: 0, size: 50 }),
  });

  const projectsQuery = useQuery({
    queryKey: ["projects", projectStatusFilter],
    queryFn: () => api.listProjects(projectStatusFilter),
  });

  const tasksQuery = useQuery({
    queryKey: ["tasks", "all"],
    queryFn: () => api.listTasks(),
  });

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["ideas"] }),
      queryClient.invalidateQueries({ queryKey: ["projects"] }),
      queryClient.invalidateQueries({ queryKey: ["tasks"] }),
      queryClient.invalidateQueries({ queryKey: ["tags"] }),
    ]);
  };

  const createMutation = useMutation({
    mutationFn: api.createIdea,
    onSuccess: async () => {
      setTitle("");
      setDescription("");
      setProblemStatement("");
      setTargetUser("");
      setPotentialValue("");
      setEffortEstimate("");
      setTagInput("");
      setFormError(null);
      setShowCreateForm(false);
      await invalidateAll();
    },
    onError: (err) => {
      setFormError(err instanceof ApiClientError ? err.message : "Failed to create idea.");
    },
  });

  const createProjectMutation = useMutation({
    mutationFn: api.createProject,
    onSuccess: async () => {
      setNewProjTitle("");
      setNewProjObjective("");
      setNewProjPriority("MEDIUM");
      setNewProjTargetDate("");
      setNewProjTags("");
      setProjFormError(null);
      setShowNewProjectForm(false);
      await invalidateAll();
    },
    onError: (err) => {
      setProjFormError(err instanceof ApiClientError ? err.message : "Failed to create project.");
    },
  });

  const createQuickTaskMutation = useMutation({
    mutationFn: (taskTitle: string) => api.createTask({ title: taskTitle }),
    onSuccess: async () => {
      setQuickTaskTitle("");
      await invalidateAll();
    },
  });

  const updateTaskStatusMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: TaskStatus }) => api.updateTask(id, { status }),
    onSuccess: invalidateAll,
  });

  const deleteTaskMutation = useMutation({
    mutationFn: api.deleteTask,
    onSuccess: invalidateAll,
  });

  const updateMutation = useMutation({
    mutationFn: ({
      id,
      body,
    }: {
      id: string;
      body: Parameters<typeof api.updateIdea>[1];
    }) => api.updateIdea(id, body),
    onSuccess: async () => {
      setEditingId(null);
      setEditError(null);
      await invalidateAll();
    },
    onError: (err) => {
      setEditError(err instanceof ApiClientError ? err.message : "Failed to update idea.");
    },
  });

  const deleteMutation = useMutation({
    mutationFn: api.deleteIdea,
    onSuccess: async () => {
      setConfirmDeleteId(null);
      await invalidateAll();
    },
  });

  const convertMutation = useMutation({
    mutationFn: ({ ideaId, priority }: { ideaId: string; priority: ProjectPriority }) =>
      api.convertIdeaToProject(ideaId, { priority }),
    onSuccess: async () => {
      setConvertingIdeaId(null);
      setConvertError(null);
      await invalidateAll();
      setActiveTab("projects");
    },
    onError: (err) => {
      setConvertError(err instanceof ApiClientError ? err.message : "Failed to convert idea.");
    },
  });

  function handleCreateSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!title.trim()) {
      setFormError("Idea title is required.");
      return;
    }
    const tags = tagInput
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);

    createMutation.mutate({
      title: title.trim(),
      description: description.trim() || undefined,
      problemStatement: problemStatement.trim() || undefined,
      targetUser: targetUser.trim() || undefined,
      potentialValue: potentialValue.trim() || undefined,
      effortEstimate: effortEstimate || undefined,
      tags,
    });
  }

  function handleCreateProjectSubmit(e: FormEvent) {
    e.preventDefault();
    setProjFormError(null);
    if (!newProjTitle.trim()) {
      setProjFormError("Project title is required.");
      return;
    }
    const tags = newProjTags
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);

    createProjectMutation.mutate({
      title: newProjTitle.trim(),
      objective: newProjObjective.trim() || undefined,
      status: "ACTIVE",
      priority: newProjPriority,
      targetDate: newProjTargetDate || undefined,
      tags,
    });
  }

  function startEdit(idea: IdeaDto) {
    setEditingId(idea.id);
    setEditTitle(idea.title);
    setEditDescription(idea.description ?? "");
    setEditProblem(idea.problemStatement ?? "");
    setEditTargetUser(idea.targetUser ?? "");
    setEditPotentialValue(idea.potentialValue ?? "");
    setEditEffort(idea.effortEstimate ?? "");
    setEditTags(idea.tags.map((t) => t.name).join(", "));
    setEditError(null);
  }

  function handleEditSubmit(e: FormEvent, id: string) {
    e.preventDefault();
    if (!editTitle.trim()) {
      setEditError("Idea title cannot be blank.");
      return;
    }
    const tags = editTags
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);

    updateMutation.mutate({
      id,
      body: {
        title: editTitle.trim(),
        description: editDescription,
        problemStatement: editProblem,
        targetUser: editTargetUser,
        potentialValue: editPotentialValue,
        effortEstimate: editEffort || undefined,
        tags,
      },
    });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Project Studio</p>
          <h1 className="text-2xl font-semibold tracking-tight">Projects, Ideas & Tasks</h1>
        </div>
        <div className="flex gap-2">
          {activeTab === "projects" && (
            <button
              type="button"
              onClick={() => setShowNewProjectForm((v) => !v)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3.5 py-2 text-sm font-medium text-white transition hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900"
            >
              <Plus className="h-4 w-4" />
              <span>New Project</span>
            </button>
          )}
          {activeTab === "ideas" && (
            <button
              type="button"
              onClick={() => setShowCreateForm((v) => !v)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3.5 py-2 text-sm font-medium text-white transition hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900"
            >
              <Plus className="h-4 w-4" />
              <span>New Idea</span>
            </button>
          )}
        </div>
      </div>

      {/* Primary Studio Tabs */}
      <div className="flex gap-2 border-b border-slate-200 dark:border-slate-800" role="tablist" aria-label="Studio sections">
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === "projects"}
          onClick={() => setActiveTab("projects")}
          className={`inline-flex items-center gap-2 border-b-2 px-3 py-2.5 text-sm font-medium transition ${
            activeTab === "projects"
              ? "border-slate-900 text-slate-900 dark:border-slate-100 dark:text-slate-100"
              : "border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400"
          }`}
        >
          <FolderKanban className="h-4 w-4" />
          <span>Projects ({projectsQuery.data?.length ?? 0})</span>
        </button>

        <button
          type="button"
          role="tab"
          aria-selected={activeTab === "ideas"}
          onClick={() => setActiveTab("ideas")}
          className={`inline-flex items-center gap-2 border-b-2 px-3 py-2.5 text-sm font-medium transition ${
            activeTab === "ideas"
              ? "border-slate-900 text-slate-900 dark:border-slate-100 dark:text-slate-100"
              : "border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400"
          }`}
        >
          <Lightbulb className="h-4 w-4" />
          <span>Ideas Backlog</span>
        </button>

        <button
          type="button"
          role="tab"
          aria-selected={activeTab === "tasks"}
          onClick={() => setActiveTab("tasks")}
          className={`inline-flex items-center gap-2 border-b-2 px-3 py-2.5 text-sm font-medium transition ${
            activeTab === "tasks"
              ? "border-slate-900 text-slate-900 dark:border-slate-100 dark:text-slate-100"
              : "border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400"
          }`}
        >
          <CheckSquare className="h-4 w-4" />
          <span>All Tasks ({tasksQuery.data?.length ?? 0})</span>
        </button>
      </div>

      {/* PROJECTS TAB */}
      {activeTab === "projects" && (
        <div className="space-y-4">
          {showNewProjectForm && (
            <form
              onSubmit={handleCreateProjectSubmit}
              className="grid gap-3 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-2"
            >
              <h2 className="sm:col-span-2 text-base font-semibold">Create Project</h2>
              {projFormError && (
                <div role="alert" className="sm:col-span-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
                  {projFormError}
                </div>
              )}
              <div className="sm:col-span-2">
                <label htmlFor="proj-title" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Title *
                </label>
                <input
                  id="proj-title"
                  type="text"
                  required
                  value={newProjTitle}
                  onChange={(e) => setNewProjTitle(e.target.value)}
                  placeholder="e.g. LifeOS Finance Tracker"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </div>
              <div className="sm:col-span-2">
                <label htmlFor="proj-objective" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Objective
                </label>
                <textarea
                  id="proj-objective"
                  rows={2}
                  value={newProjObjective}
                  onChange={(e) => setNewProjObjective(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </div>
              <div>
                <label htmlFor="proj-priority" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Priority
                </label>
                <select
                  id="proj-priority"
                  value={newProjPriority}
                  onChange={(e) => setNewProjPriority(e.target.value as ProjectPriority)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                >
                  {PRIORITY_OPTIONS.map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor="proj-target" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Target date
                </label>
                <input
                  id="proj-target"
                  type="date"
                  value={newProjTargetDate}
                  onChange={(e) => setNewProjTargetDate(e.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </div>
              <div className="sm:col-span-2">
                <label htmlFor="proj-tags" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                  Tags
                </label>
                <input
                  id="proj-tags"
                  type="text"
                  value={newProjTags}
                  onChange={(e) => setNewProjTags(e.target.value)}
                  placeholder="e.g. lifeos, backend"
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                />
              </div>
              <div className="sm:col-span-2 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setShowNewProjectForm(false)}
                  className="rounded-lg border border-slate-200 px-3.5 py-2 text-xs font-medium dark:border-slate-700"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createProjectMutation.isPending}
                  className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
                >
                  {createProjectMutation.isPending ? "Creating…" : "Create Project"}
                </button>
              </div>
            </form>
          )}

          <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Project status filter">
            {PROJECT_STATUS_TABS.map((tab) => (
              <button
                key={tab.value}
                type="button"
                role="tab"
                aria-selected={projectStatusFilter === tab.value}
                onClick={() => setProjectStatusFilter(tab.value)}
                className={`rounded-lg px-3 py-1.5 text-xs font-medium transition ${
                  projectStatusFilter === tab.value
                    ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                    : "border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-300"
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>

          {projectsQuery.isLoading && (
            <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
              Loading projects…
            </div>
          )}

          {projectsQuery.isError && (
            <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-5 text-sm text-rose-700">
              Unable to load projects.
            </div>
          )}

          {projectsQuery.data && projectsQuery.data.length === 0 && (
            <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center dark:border-slate-700 dark:bg-slate-900">
              <FolderKanban className="mx-auto h-8 w-8 text-slate-400" />
              <h2 className="mt-3 text-base font-semibold">No projects yet</h2>
              <p className="mt-1 text-sm text-slate-500">
                Create a project directly or accept an idea in the Ideas Backlog and convert it.
              </p>
            </div>
          )}

          {projectsQuery.data &&
            projectsQuery.data.map((project) => (
              <article
                key={project.id}
                className="rounded-xl border border-slate-200 bg-white p-4 transition hover:border-slate-300 dark:border-slate-800 dark:bg-slate-900 dark:hover:border-slate-700"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                      {project.status}
                    </span>
                    <span className={`rounded-md px-2 py-0.5 text-[11px] font-medium ${HEALTH_BADGE_CLASSES[project.health.level]}`}>
                      {project.health.level.replace("_", " ")}
                    </span>
                    <span className="rounded-md border border-slate-200 px-2 py-0.5 text-[11px] text-slate-600 dark:border-slate-700 dark:text-slate-300">
                      Priority: {project.priority}
                    </span>
                    {project.sourceIdeaId && (
                      <span className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] text-slate-500 dark:bg-slate-800 dark:text-slate-400">
                        From Idea
                      </span>
                    )}
                  </div>

                  <Link
                    to={`/projects/${project.id}`}
                    className="inline-flex items-center gap-1 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900"
                  >
                    <span>Open Studio</span>
                    <ArrowRight className="h-3.5 w-3.5" />
                  </Link>
                </div>

                <Link to={`/projects/${project.id}`} className="mt-2 block text-base font-semibold hover:underline">
                  {project.title}
                </Link>
                {project.objective && (
                  <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{project.objective}</p>
                )}
                <p className="mt-2 text-xs text-slate-500">
                  {project.health.explanation} ({project.health.doneTaskCount} done /{" "}
                  {project.health.doneTaskCount + project.health.openTaskCount} tasks)
                </p>

                {project.tags.length > 0 && (
                  <div className="mt-2.5 flex flex-wrap gap-1.5">
                    {project.tags.map((tag) => (
                      <span
                        key={tag.id}
                        className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-700 dark:bg-slate-800 dark:text-slate-300"
                      >
                        #{tag.name}
                      </span>
                    ))}
                  </div>
                )}
              </article>
            ))}
        </div>
      )}

      {/* IDEAS BACKLOG TAB */}
      {activeTab === "ideas" && (
        <div className="space-y-5">
          {showCreateForm && (
            <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
              <h2 className="text-base font-semibold">Add Idea to Backlog</h2>
              {formError && (
                <div
                  role="alert"
                  className="mt-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300"
                >
                  {formError}
                </div>
              )}

              <form onSubmit={handleCreateSubmit} className="mt-4 grid gap-3 sm:grid-cols-2">
                <div className="sm:col-span-2">
                  <label htmlFor="idea-title" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                    Title *
                  </label>
                  <input
                    id="idea-title"
                    type="text"
                    required
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                    placeholder="e.g. Monthly UPI CSV Importer"
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </div>

                <div className="sm:col-span-2">
                  <label htmlFor="idea-desc" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                    Description
                  </label>
                  <textarea
                    id="idea-desc"
                    rows={2}
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    placeholder="What is the core idea?"
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </div>

                <div>
                  <label htmlFor="idea-problem" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                    Problem it solves
                  </label>
                  <input
                    id="idea-problem"
                    type="text"
                    value={problemStatement}
                    onChange={(e) => setProblemStatement(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </div>

                <div>
                  <label htmlFor="idea-target" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                    Target user
                  </label>
                  <input
                    id="idea-target"
                    type="text"
                    value={targetUser}
                    onChange={(e) => setTargetUser(e.target.value)}
                    placeholder="Personal / Developers / ..."
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </div>

                <div>
                  <label htmlFor="idea-value" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                    Potential value
                  </label>
                  <input
                    id="idea-value"
                    type="text"
                    value={potentialValue}
                    onChange={(e) => setPotentialValue(e.target.value)}
                    placeholder="Saves 2 hrs/week"
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </div>

                <div>
                  <label htmlFor="idea-effort" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                    Effort estimate
                  </label>
                  <select
                    id="idea-effort"
                    value={effortEstimate}
                    onChange={(e) => setEffortEstimate(e.target.value as EffortEstimate | "")}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                  >
                    <option value="">Unspecified</option>
                    {EFFORT_OPTIONS.map((opt) => (
                      <option key={opt} value={opt}>
                        {opt}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="sm:col-span-2">
                  <label htmlFor="idea-tags" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                    Tags (comma-separated)
                  </label>
                  <input
                    id="idea-tags"
                    type="text"
                    value={tagInput}
                    onChange={(e) => setTagInput(e.target.value)}
                    placeholder="e.g. finance, automation"
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
                  />
                </div>

                <div className="sm:col-span-2 flex justify-end gap-2 pt-1">
                  <button
                    type="button"
                    onClick={() => setShowCreateForm(false)}
                    className="rounded-lg border border-slate-200 px-3.5 py-2 text-sm font-medium dark:border-slate-700"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={createMutation.isPending}
                    className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900"
                  >
                    {createMutation.isPending ? "Saving…" : "Save Idea"}
                  </button>
                </div>
              </form>
            </section>
          )}

          <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Idea status filter">
            {IDEA_STATUS_TABS.map((tab) => (
              <button
                key={tab.value}
                type="button"
                role="tab"
                aria-selected={statusFilter === tab.value}
                onClick={() => setStatusFilter(tab.value)}
                className={`rounded-lg px-3 py-1.5 text-xs font-medium transition ${
                  statusFilter === tab.value
                    ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                    : "border border-slate-200 bg-white text-slate-600 hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-300"
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>

          {ideasQuery.isLoading && (
            <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
              Loading ideas…
            </div>
          )}

          {ideasQuery.data && ideasQuery.data.content.length === 0 && (
            <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center dark:border-slate-700 dark:bg-slate-900">
              <Lightbulb className="mx-auto h-8 w-8 text-slate-400" />
              <h2 className="mt-3 text-base font-semibold">No ideas in this view</h2>
              <p className="mt-1 text-sm text-slate-500">
                Add an idea directly here or convert an item from Capture Inbox to begin triage.
              </p>
            </div>
          )}

          {ideasQuery.data &&
            ideasQuery.data.content.map((idea) => {
              const isEditing = editingId === idea.id;
              const isConverting = convertingIdeaId === idea.id;
              const isConfirmingDelete = confirmDeleteId === idea.id;

              return (
                <article
                  key={idea.id}
                  className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
                >
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className={`rounded-md px-2 py-0.5 text-[11px] font-medium ${STATUS_BADGE_CLASSES[idea.status]}`}>
                        {idea.status}
                      </span>
                      {idea.effortEstimate && (
                        <span className="rounded-md border border-slate-200 px-2 py-0.5 text-[11px] text-slate-600 dark:border-slate-700 dark:text-slate-300">
                          Effort: {idea.effortEstimate}
                        </span>
                      )}
                      {idea.sourceInboxItemId && (
                        <span className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] text-slate-500 dark:bg-slate-800 dark:text-slate-400">
                          From Inbox
                        </span>
                      )}
                    </div>

                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => (isEditing ? setEditingId(null) : startEdit(idea))}
                        aria-label={`Edit ${idea.title}`}
                        className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                      >
                        <Pencil className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => setConfirmDeleteId(isConfirmingDelete ? null : idea.id)}
                        aria-label={`Delete ${idea.title}`}
                        className="rounded-lg p-1.5 text-slate-500 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </div>
                  </div>

                  <h3 className="mt-2 text-base font-semibold">{idea.title}</h3>
                  {idea.description && (
                    <p className="mt-1 whitespace-pre-wrap text-sm text-slate-600 dark:text-slate-400">
                      {idea.description}
                    </p>
                  )}

                  {(idea.problemStatement || idea.targetUser || idea.potentialValue) && (
                    <dl className="mt-3 grid gap-2 rounded-lg bg-slate-50 p-2.5 text-xs dark:bg-slate-950 sm:grid-cols-3">
                      {idea.problemStatement && (
                        <div>
                          <dt className="text-slate-500">Problem</dt>
                          <dd className="font-medium">{idea.problemStatement}</dd>
                        </div>
                      )}
                      {idea.targetUser && (
                        <div>
                          <dt className="text-slate-500">Target User</dt>
                          <dd className="font-medium">{idea.targetUser}</dd>
                        </div>
                      )}
                      {idea.potentialValue && (
                        <div>
                          <dt className="text-slate-500">Potential Value</dt>
                          <dd className="font-medium">{idea.potentialValue}</dd>
                        </div>
                      )}
                    </dl>
                  )}

                  {idea.tags.length > 0 && (
                    <div className="mt-2.5 flex flex-wrap gap-1.5">
                      {idea.tags.map((tag) => (
                        <span
                          key={tag.id}
                          className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-700 dark:bg-slate-800 dark:text-slate-300"
                        >
                          #{tag.name}
                        </span>
                      ))}
                    </div>
                  )}

                  <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3 dark:border-slate-800">
                    <div className="flex flex-wrap gap-1.5">
                      {(["REVIEWING", "ACCEPTED", "PARKED", "REJECTED"] as IdeaStatus[])
                        .filter((next) => next !== idea.status)
                        .map((next) => (
                          <button
                            key={next}
                            type="button"
                            disabled={updateMutation.isPending}
                            onClick={() => updateMutation.mutate({ id: idea.id, body: { status: next } })}
                            className="rounded-md border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
                          >
                            Mark {next.charAt(0) + next.slice(1).toLowerCase()}
                          </button>
                        ))}
                    </div>

                    {idea.convertedProjectId ? (
                      <Link
                        to={`/projects/${idea.convertedProjectId}`}
                        className="inline-flex items-center gap-1 rounded-md bg-emerald-50 px-2.5 py-1 text-xs font-medium text-emerald-800 hover:bg-emerald-100 dark:bg-emerald-950/40 dark:text-emerald-300"
                      >
                        <span>Open Project</span>
                        <ArrowRight className="h-3.5 w-3.5" />
                      </Link>
                    ) : (
                      idea.status === "ACCEPTED" && (
                        <button
                          type="button"
                          onClick={() => {
                            setConvertingIdeaId(isConverting ? null : idea.id);
                            setConvertPriority("MEDIUM");
                            setConvertError(null);
                          }}
                          className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900"
                        >
                          <Rocket className="h-3.5 w-3.5" />
                          <span>Convert to Project</span>
                        </button>
                      )
                    )}
                  </div>

                  {isConverting && (
                    <div className="mt-3 flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3 text-xs dark:border-slate-700 dark:bg-slate-950">
                      <div className="flex items-center gap-2">
                        <label htmlFor={`proj-prio-${idea.id}`} className="font-medium">
                          Project priority:
                        </label>
                        <select
                          id={`proj-prio-${idea.id}`}
                          value={convertPriority}
                          onChange={(e) => setConvertPriority(e.target.value as ProjectPriority)}
                          className="rounded border border-slate-300 bg-white px-2 py-1 dark:border-slate-700 dark:bg-slate-900"
                        >
                          {PRIORITY_OPTIONS.map((p) => (
                            <option key={p} value={p}>
                              {p}
                            </option>
                          ))}
                        </select>
                      </div>
                      {convertError && <p className="text-rose-600">{convertError}</p>}
                      <div className="flex gap-2">
                        <button
                          type="button"
                          onClick={() => setConvertingIdeaId(null)}
                          className="rounded border border-slate-300 px-2.5 py-1 font-medium dark:border-slate-700"
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          disabled={convertMutation.isPending}
                          onClick={() => convertMutation.mutate({ ideaId: idea.id, priority: convertPriority })}
                          className="rounded bg-slate-900 px-3 py-1 font-medium text-white dark:bg-slate-100 dark:text-slate-900"
                        >
                          {convertMutation.isPending ? "Creating…" : "Create Project"}
                        </button>
                      </div>
                    </div>
                  )}

                  {isConfirmingDelete && (
                    <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200">
                      <span>Permanently delete this idea?</span>
                      <div className="flex gap-2">
                        <button
                          type="button"
                          onClick={() => setConfirmDeleteId(null)}
                          className="rounded border border-rose-300 px-2.5 py-1 font-medium"
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          onClick={() => deleteMutation.mutate(idea.id)}
                          disabled={deleteMutation.isPending}
                          className="rounded bg-rose-600 px-2.5 py-1 font-medium text-white"
                        >
                          {deleteMutation.isPending ? "Deleting…" : "Confirm delete"}
                        </button>
                      </div>
                    </div>
                  )}

                  {isEditing && (
                    <form
                      onSubmit={(e) => handleEditSubmit(e, idea.id)}
                      className="mt-3 grid gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3 dark:border-slate-800 dark:bg-slate-950 sm:grid-cols-2"
                    >
                      {editError && <p className="sm:col-span-2 text-xs text-rose-600">{editError}</p>}
                      <div className="sm:col-span-2">
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Title</label>
                        <input
                          type="text"
                          value={editTitle}
                          onChange={(e) => setEditTitle(e.target.value)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                      <div className="sm:col-span-2">
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Description</label>
                        <textarea
                          rows={2}
                          value={editDescription}
                          onChange={(e) => setEditDescription(e.target.value)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Problem</label>
                        <input
                          type="text"
                          value={editProblem}
                          onChange={(e) => setEditProblem(e.target.value)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Target user</label>
                        <input
                          type="text"
                          value={editTargetUser}
                          onChange={(e) => setEditTargetUser(e.target.value)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Potential value</label>
                        <input
                          type="text"
                          value={editPotentialValue}
                          onChange={(e) => setEditPotentialValue(e.target.value)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Effort</label>
                        <select
                          value={editEffort}
                          onChange={(e) => setEditEffort(e.target.value as EffortEstimate | "")}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        >
                          <option value="">Unspecified</option>
                          {EFFORT_OPTIONS.map((opt) => (
                            <option key={opt} value={opt}>
                              {opt}
                            </option>
                          ))}
                        </select>
                      </div>
                      <div className="sm:col-span-2">
                        <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Tags</label>
                        <input
                          type="text"
                          value={editTags}
                          onChange={(e) => setEditTags(e.target.value)}
                          className="mt-1 w-full rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-900"
                        />
                      </div>
                      <div className="sm:col-span-2 flex justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => setEditingId(null)}
                          className="rounded border border-slate-300 px-3 py-1 text-xs font-medium dark:border-slate-700"
                        >
                          Cancel
                        </button>
                        <button
                          type="submit"
                          disabled={updateMutation.isPending}
                          className="rounded bg-slate-900 px-3 py-1 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
                        >
                          {updateMutation.isPending ? "Saving…" : "Save changes"}
                        </button>
                      </div>
                    </form>
                  )}
                </article>
              );
            })}
        </div>
      )}

      {/* ALL TASKS TAB */}
      {activeTab === "tasks" && (
        <div className="space-y-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (quickTaskTitle.trim()) createQuickTaskMutation.mutate(quickTaskTitle.trim());
            }}
            className="flex gap-2 rounded-xl border border-slate-200 bg-white p-3.5 dark:border-slate-800 dark:bg-slate-900"
          >
            <input
              type="text"
              value={quickTaskTitle}
              onChange={(e) => setQuickTaskTitle(e.target.value)}
              placeholder="Add a standalone task…"
              className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
            <button
              type="submit"
              disabled={createQuickTaskMutation.isPending}
              className="rounded-lg bg-slate-900 px-4 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              Add Task
            </button>
          </form>

          {tasksQuery.data && tasksQuery.data.length === 0 && (
            <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
              No tasks yet.
            </div>
          )}

          {tasksQuery.data && tasksQuery.data.length > 0 && (
            <div className="space-y-2">
              {tasksQuery.data.map((task) => (
                <div
                  key={task.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-white p-3.5 dark:border-slate-800 dark:bg-slate-900"
                >
                  <div>
                    <p className={`text-sm font-medium ${task.status === "DONE" ? "line-through text-slate-400" : ""}`}>
                      {task.title}
                    </p>
                    <p className="text-xs text-slate-500">
                      {task.priority}
                      {task.projectId ? " · Project Task" : " · Standalone"}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    {task.projectId && (
                      <Link
                        to={`/projects/${task.projectId}`}
                        className="text-xs font-medium text-slate-600 hover:underline dark:text-slate-300"
                      >
                        Project →
                      </Link>
                    )}
                    <select
                      aria-label={`Status for ${task.title}`}
                      value={task.status}
                      onChange={(e) =>
                        updateTaskStatusMutation.mutate({ id: task.id, status: e.target.value as TaskStatus })
                      }
                      className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                    >
                      {TASK_STATUSES.map((s) => (
                        <option key={s} value={s}>
                          {s}
                        </option>
                      ))}
                    </select>
                    <button
                      type="button"
                      onClick={() => deleteTaskMutation.mutate(task.id)}
                      aria-label={`Delete task ${task.title}`}
                      className="rounded-lg p-1.5 text-slate-500 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
