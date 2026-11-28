import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  Activity,
  Archive,
  ArrowLeft,
  Calendar,
  CheckCircle2,
  FileText,
  Kanban,
  List,
  Milestone,
  Pencil,
  Plus,
  ShieldAlert,
  Trash2,
} from "lucide-react";
import {
  ApiClientError,
  api,
  type MilestoneStatus,
  type ProjectPriority,
  type ProjectStatus,
  type TaskDto,
  type TaskStatus,
} from "@/lib/api";

const PROJECT_STATUSES: ProjectStatus[] = ["PLANNED", "ACTIVE", "ON_HOLD", "COMPLETED", "ARCHIVED"];
const TASK_STATUSES: { value: TaskStatus; label: string }[] = [
  { value: "INBOX", label: "Inbox" },
  { value: "TODO", label: "Todo" },
  { value: "IN_PROGRESS", label: "In Progress" },
  { value: "BLOCKED", label: "Blocked" },
  { value: "DONE", label: "Done" },
];
const MILESTONE_STATUSES: MilestoneStatus[] = ["PLANNED", "IN_PROGRESS", "COMPLETED"];
const PRIORITIES: ProjectPriority[] = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];

const HEALTH_BADGE_CLASSES: Record<string, string> = {
  HEALTHY: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300",
  AT_RISK: "bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300",
  NEEDS_ATTENTION: "bg-rose-100 text-rose-800 dark:bg-rose-950/60 dark:text-rose-300",
  INACTIVE: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
};

function isOverdue(task: TaskDto): boolean {
  return task.status !== "DONE" && task.dueAt !== null && new Date(task.dueAt).getTime() < Date.now();
}

export function ProjectDetailPage() {
  const { projectId } = useParams<{ projectId: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useState<"tasks" | "milestones" | "notes" | "activity">("tasks");
  const [taskView, setTaskView] = useState<"list" | "kanban">("list");

  const [editingProject, setEditingProject] = useState(false);
  const [projTitle, setProjTitle] = useState("");
  const [projObjective, setProjObjective] = useState("");
  const [projScope, setProjScope] = useState("");
  const [projPriority, setProjPriority] = useState<ProjectPriority>("MEDIUM");
  const [projTargetDate, setProjTargetDate] = useState("");
  const [projTags, setProjTags] = useState("");
  const [confirmDeleteProject, setConfirmDeleteProject] = useState(false);

  const [taskTitle, setTaskTitle] = useState("");
  const [taskStatus, setTaskStatus] = useState<TaskStatus>("TODO");
  const [taskPriority, setTaskPriority] = useState<ProjectPriority>("MEDIUM");
  const [taskMilestoneId, setTaskMilestoneId] = useState("");
  const [taskDueDate, setTaskDueDate] = useState("");
  const [taskTags, setTaskTags] = useState("");
  const [taskError, setTaskError] = useState<string | null>(null);
  const [confirmDeleteTaskId, setConfirmDeleteTaskId] = useState<string | null>(null);
  const [draggedTaskId, setDraggedTaskId] = useState<string | null>(null);

  const [milestoneTitle, setMilestoneTitle] = useState("");
  const [milestoneDate, setMilestoneDate] = useState("");
  const [milestoneDesc, setMilestoneDesc] = useState("");
  const [confirmDeleteMilestoneId, setConfirmDeleteMilestoneId] = useState<string | null>(null);

  const [noteTitle, setNoteTitle] = useState("");
  const [noteContent, setNoteContent] = useState("");
  const [confirmDeleteNoteId, setConfirmDeleteNoteId] = useState<string | null>(null);

  const detailQuery = useQuery({
    queryKey: ["project-detail", projectId],
    queryFn: () => api.getProjectDetail(projectId!),
    enabled: Boolean(projectId),
  });

  const invalidateProjectQueries = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["project-detail", projectId] }),
      queryClient.invalidateQueries({ queryKey: ["projects"] }),
      queryClient.invalidateQueries({ queryKey: ["tasks"] }),
      queryClient.invalidateQueries({ queryKey: ["tags"] }),
    ]);
  };

  const updateProjectMutation = useMutation({
    mutationFn: (body: Parameters<typeof api.updateProject>[1]) => api.updateProject(projectId!, body),
    onSuccess: async () => {
      setEditingProject(false);
      await invalidateProjectQueries();
    },
  });

  const deleteProjectMutation = useMutation({
    mutationFn: () => api.deleteProject(projectId!),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["projects"] });
      await queryClient.invalidateQueries({ queryKey: ["tasks"] });
      navigate("/projects");
    },
  });

  const createTaskMutation = useMutation({
    mutationFn: api.createTask,
    onSuccess: async () => {
      setTaskTitle("");
      setTaskDueDate("");
      setTaskTags("");
      setTaskError(null);
      await invalidateProjectQueries();
    },
    onError: (err) => {
      setTaskError(err instanceof ApiClientError ? err.message : "Failed to create task.");
    },
  });

  const updateTaskMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: TaskStatus }) => api.updateTask(id, { status }),
    onSuccess: invalidateProjectQueries,
  });

  const deleteTaskMutation = useMutation({
    mutationFn: api.deleteTask,
    onSuccess: async () => {
      setConfirmDeleteTaskId(null);
      await invalidateProjectQueries();
    },
  });

  const createMilestoneMutation = useMutation({
    mutationFn: (body: Parameters<typeof api.createMilestone>[1]) => api.createMilestone(projectId!, body),
    onSuccess: async () => {
      setMilestoneTitle("");
      setMilestoneDate("");
      setMilestoneDesc("");
      await invalidateProjectQueries();
    },
  });

  const updateMilestoneMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: MilestoneStatus }) => api.updateMilestone(id, { status }),
    onSuccess: invalidateProjectQueries,
  });

  const deleteMilestoneMutation = useMutation({
    mutationFn: api.deleteMilestone,
    onSuccess: async () => {
      setConfirmDeleteMilestoneId(null);
      await invalidateProjectQueries();
    },
  });

  const createNoteMutation = useMutation({
    mutationFn: (body: { title: string; contentMd: string }) => api.createProjectNote(projectId!, body),
    onSuccess: async () => {
      setNoteTitle("");
      setNoteContent("");
      await invalidateProjectQueries();
    },
  });

  const deleteNoteMutation = useMutation({
    mutationFn: api.deleteProjectNote,
    onSuccess: async () => {
      setConfirmDeleteNoteId(null);
      await invalidateProjectQueries();
    },
  });

  if (detailQuery.isLoading) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
        Loading project workspace…
      </div>
    );
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <div className="rounded-xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300">
        <p className="font-semibold">Project not found or failed to load.</p>
        <Link to="/projects" className="mt-2 inline-block underline">
          ← Back to Projects
        </Link>
      </div>
    );
  }

  const { project, milestones, tasks, notes, activity } = detailQuery.data;

  function openEditProject() {
    setProjTitle(project.title);
    setProjObjective(project.objective ?? "");
    setProjScope(project.scope ?? "");
    setProjPriority(project.priority);
    setProjTargetDate(project.targetDate ?? "");
    setProjTags(project.tags.map((t) => t.name).join(", "));
    setEditingProject(true);
  }

  function handleSaveProject(e: FormEvent) {
    e.preventDefault();
    if (!projTitle.trim()) return;
    const tags = projTags
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);
    updateProjectMutation.mutate({
      title: projTitle.trim(),
      objective: projObjective,
      scope: projScope,
      priority: projPriority,
      targetDate: projTargetDate || undefined,
      tags,
    });
  }

  function handleCreateTask(e: FormEvent) {
    e.preventDefault();
    if (!taskTitle.trim()) {
      setTaskError("Task title is required.");
      return;
    }
    const tags = taskTags
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);

    createTaskMutation.mutate({
      projectId: project.id,
      milestoneId: taskMilestoneId || undefined,
      title: taskTitle.trim(),
      status: taskStatus,
      priority: taskPriority,
      dueAt: taskDueDate ? new Date(`${taskDueDate}T23:59:00`).toISOString() : undefined,
      tags,
    });
  }

  function handleCreateMilestone(e: FormEvent) {
    e.preventDefault();
    if (!milestoneTitle.trim()) return;
    createMilestoneMutation.mutate({
      title: milestoneTitle.trim(),
      description: milestoneDesc.trim() || undefined,
      targetDate: milestoneDate || undefined,
    });
  }

  function handleCreateNote(e: FormEvent) {
    e.preventDefault();
    if (!noteTitle.trim() || !noteContent.trim()) return;
    createNoteMutation.mutate({
      title: noteTitle.trim(),
      contentMd: noteContent.trim(),
    });
  }

  return (
    <div className="space-y-6">
      <div>
        <Link
          to="/projects"
          className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-slate-900 dark:hover:text-slate-200"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          <span>Back to Projects</span>
        </Link>

        <div className="mt-2 flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <span className={`rounded-md px-2 py-0.5 text-[11px] font-medium ${HEALTH_BADGE_CLASSES[project.health.level]}`}>
                {project.health.level.replace("_", " ")}
              </span>
              <span className="rounded-md border border-slate-200 px-2 py-0.5 text-[11px] dark:border-slate-700">
                Priority: {project.priority}
              </span>
              {project.targetDate && (
                <span className="inline-flex items-center gap-1 text-xs text-slate-500">
                  <Calendar className="h-3.5 w-3.5" />
                  Target: {project.targetDate}
                </span>
              )}
            </div>
            <h1 className="mt-2 text-2xl font-semibold tracking-tight">{project.title}</h1>
            {project.objective && (
              <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">{project.objective}</p>
            )}
            {project.tags.length > 0 && (
              <div className="mt-2 flex flex-wrap gap-1.5">
                {project.tags.map((tag) => (
                  <span key={tag.id} className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                    #{tag.name}
                  </span>
                ))}
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <select
              aria-label="Project status"
              value={project.status}
              onChange={(e) => updateProjectMutation.mutate({ status: e.target.value as ProjectStatus })}
              className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium dark:border-slate-700 dark:bg-slate-900"
            >
              {PROJECT_STATUSES.map((st) => (
                <option key={st} value={st}>
                  {st}
                </option>
              ))}
            </select>

            <button
              type="button"
              onClick={openEditProject}
              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
            >
              <Pencil className="h-3.5 w-3.5" />
              <span>Edit</span>
            </button>

            {project.status !== "ARCHIVED" && (
              <button
                type="button"
                onClick={() => updateProjectMutation.mutate({ status: "ARCHIVED" })}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
              >
                <Archive className="h-3.5 w-3.5" />
                <span>Archive</span>
              </button>
            )}

            <button
              type="button"
              onClick={() => setConfirmDeleteProject((v) => !v)}
              aria-label="Delete project"
              className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1.5 text-xs font-medium text-rose-600 hover:bg-rose-50 dark:border-rose-900/60 dark:hover:bg-rose-950/40"
            >
              <Trash2 className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      </div>

      {confirmDeleteProject && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-xs text-rose-800 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-200">
          <span>Delete "{project.title}" and all its milestones, tasks, and notes? This is logged in the audit trail.</span>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setConfirmDeleteProject(false)}
              className="rounded border border-rose-300 px-3 py-1 font-medium"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={deleteProjectMutation.isPending}
              onClick={() => deleteProjectMutation.mutate()}
              className="rounded bg-rose-600 px-3 py-1 font-medium text-white"
            >
              {deleteProjectMutation.isPending ? "Deleting…" : "Confirm delete project"}
            </button>
          </div>
        </div>
      )}

      {editingProject && (
        <form
          onSubmit={handleSaveProject}
          className="grid gap-3 rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-2"
        >
          <div className="sm:col-span-2">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Title</label>
            <input
              type="text"
              value={projTitle}
              onChange={(e) => setProjTitle(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Objective</label>
            <textarea
              rows={2}
              value={projObjective}
              onChange={(e) => setProjObjective(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Scope</label>
            <textarea
              rows={2}
              value={projScope}
              onChange={(e) => setProjScope(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Priority</label>
            <select
              value={projPriority}
              onChange={(e) => setProjPriority(e.target.value as ProjectPriority)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            >
              {PRIORITIES.map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Target Date</label>
            <input
              type="date"
              value={projTargetDate}
              onChange={(e) => setProjTargetDate(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400">Tags</label>
            <input
              type="text"
              value={projTags}
              onChange={(e) => setProjTags(e.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div className="sm:col-span-2 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setEditingProject(false)}
              className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium dark:border-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={updateProjectMutation.isPending}
              className="rounded-lg bg-slate-900 px-3.5 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              Save Overview
            </button>
          </div>
        </form>
      )}

      {/* Explained Project Health Card */}
      <section className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <ShieldAlert className="h-4 w-4 text-slate-500" />
            <h2 className="text-sm font-semibold">Project Health: {project.health.level.replace("_", " ")}</h2>
          </div>
          <span className="text-xs text-slate-500">
            {project.health.doneTaskCount} done · {project.health.openTaskCount} open · {project.health.overdueCount} overdue
          </span>
        </div>
        <p className="mt-1 text-xs text-slate-600 dark:text-slate-400">{project.health.explanation}</p>
      </section>

      {/* Studio Sub-tabs */}
      <div className="flex flex-wrap gap-2 border-b border-slate-200 dark:border-slate-800" role="tablist">
        {[
          { key: "tasks", label: `Tasks (${tasks.length})`, icon: CheckCircle2 },
          { key: "milestones", label: `Milestones (${milestones.length})`, icon: Milestone },
          { key: "notes", label: `Notes (${notes.length})`, icon: FileText },
          { key: "activity", label: `Activity (${activity.length})`, icon: Activity },
        ].map((tab) => {
          const Icon = tab.icon;
          return (
            <button
              key={tab.key}
              type="button"
              role="tab"
              aria-selected={activeTab === tab.key}
              onClick={() => setActiveTab(tab.key as typeof activeTab)}
              className={`inline-flex items-center gap-1.5 border-b-2 px-3 py-2 text-sm font-medium transition ${
                activeTab === tab.key
                  ? "border-slate-900 text-slate-900 dark:border-slate-100 dark:text-slate-100"
                  : "border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400"
              }`}
            >
              <Icon className="h-4 w-4" />
              <span>{tab.label}</span>
            </button>
          );
        })}
      </div>

      {/* TASKS TAB */}
      {activeTab === "tasks" && (
        <div className="space-y-4">
          <form
            onSubmit={handleCreateTask}
            className="grid gap-2.5 rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-6"
          >
            <div className="sm:col-span-3">
              <label htmlFor="new-task-title" className="sr-only">
                New task title
              </label>
              <input
                id="new-task-title"
                type="text"
                value={taskTitle}
                onChange={(e) => setTaskTitle(e.target.value)}
                placeholder="Add a project task…"
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>

            <select
              aria-label="Task status"
              value={taskStatus}
              onChange={(e) => setTaskStatus(e.target.value as TaskStatus)}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
            >
              {TASK_STATUSES.map((s) => (
                <option key={s.value} value={s.value}>
                  {s.label}
                </option>
              ))}
            </select>

            <select
              aria-label="Task priority"
              value={taskPriority}
              onChange={(e) => setTaskPriority(e.target.value as ProjectPriority)}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
            >
              {PRIORITIES.map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>

            <button
              type="submit"
              disabled={createTaskMutation.isPending}
              className="inline-flex items-center justify-center gap-1 rounded-lg bg-slate-900 px-3 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              <Plus className="h-3.5 w-3.5" />
              <span>Add Task</span>
            </button>

            <div className="sm:col-span-2">
              <select
                aria-label="Task milestone"
                value={taskMilestoneId}
                onChange={(e) => setTaskMilestoneId(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              >
                <option value="">No milestone</option>
                {milestones.map((m) => (
                  <option key={m.id} value={m.id}>
                    Milestone: {m.title}
                  </option>
                ))}
              </select>
            </div>

            <div className="sm:col-span-2">
              <input
                type="date"
                aria-label="Due date"
                value={taskDueDate}
                onChange={(e) => setTaskDueDate(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
            </div>

            <div className="sm:col-span-2">
              <input
                type="text"
                aria-label="Task tags"
                value={taskTags}
                onChange={(e) => setTaskTags(e.target.value)}
                placeholder="Tags (comma-separated)"
                className="w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
            </div>

            {taskError && <p className="sm:col-span-6 text-xs text-rose-600">{taskError}</p>}
          </form>

          {/* List vs Kanban Toggle */}
          <div className="flex items-center justify-end gap-1.5">
            <button
              type="button"
              onClick={() => setTaskView("list")}
              className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-medium ${
                taskView === "list"
                  ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                  : "border border-slate-200 bg-white text-slate-600 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
              }`}
            >
              <List className="h-3.5 w-3.5" />
              <span>List</span>
            </button>
            <button
              type="button"
              onClick={() => setTaskView("kanban")}
              className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-medium ${
                taskView === "kanban"
                  ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                  : "border border-slate-200 bg-white text-slate-600 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
              }`}
            >
              <Kanban className="h-3.5 w-3.5" />
              <span>Kanban</span>
            </button>
          </div>

          {tasks.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
              No tasks yet. Add your first task above to start executing.
            </div>
          ) : taskView === "list" ? (
            <div className="space-y-2">
              {tasks.map((task) => {
                const overdue = isOverdue(task);
                const milestoneName = milestones.find((m) => m.id === task.milestoneId)?.title;
                return (
                  <div
                    key={task.id}
                    className="rounded-xl border border-slate-200 bg-white p-3.5 dark:border-slate-800 dark:bg-slate-900"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="min-w-0 flex-1">
                        <p className={`text-sm font-medium ${task.status === "DONE" ? "line-through text-slate-400" : ""}`}>
                          {task.title}
                        </p>
                        <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-slate-500">
                          <span>{task.priority}</span>
                          {milestoneName && <span>· {milestoneName}</span>}
                          {task.dueAt && (
                            <span className={overdue ? "font-medium text-rose-600 dark:text-rose-400" : ""}>
                              · Due {new Date(task.dueAt).toLocaleDateString()}
                              {overdue ? " (Overdue)" : ""}
                            </span>
                          )}
                          {task.tags.map((tag) => (
                            <span key={tag.id} className="rounded bg-slate-100 px-1.5 py-0.5 text-[11px] dark:bg-slate-800">
                              #{tag.name}
                            </span>
                          ))}
                        </div>
                      </div>

                      <div className="flex items-center gap-1.5">
                        <select
                          aria-label={`Status for ${task.title}`}
                          value={task.status}
                          onChange={(e) =>
                            updateTaskMutation.mutate({ id: task.id, status: e.target.value as TaskStatus })
                          }
                          className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                        >
                          {TASK_STATUSES.map((s) => (
                            <option key={s.value} value={s.value}>
                              {s.label}
                            </option>
                          ))}
                        </select>
                        <button
                          type="button"
                          onClick={() => setConfirmDeleteTaskId(confirmDeleteTaskId === task.id ? null : task.id)}
                          aria-label={`Delete task ${task.title}`}
                          className="rounded-lg p-1.5 text-slate-500 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-950/40"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>

                    {confirmDeleteTaskId === task.id && (
                      <div className="mt-2 flex items-center justify-between rounded bg-rose-50 px-2.5 py-1.5 text-xs text-rose-800 dark:bg-rose-950/40 dark:text-rose-200">
                        <span>Delete this task?</span>
                        <div className="flex gap-2">
                          <button type="button" onClick={() => setConfirmDeleteTaskId(null)} className="underline">
                            Cancel
                          </button>
                          <button
                            type="button"
                            onClick={() => deleteTaskMutation.mutate(task.id)}
                            className="rounded bg-rose-600 px-2 py-0.5 font-medium text-white"
                          >
                            Confirm delete
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          ) : (
            <div className="grid gap-3 md:grid-cols-5">
              {TASK_STATUSES.map((col) => {
                const columnTasks = tasks.filter((t) => t.status === col.value);
                return (
                  <div
                    key={col.value}
                    onDragOver={(e) => e.preventDefault()}
                    onDrop={() => {
                      if (draggedTaskId) {
                        updateTaskMutation.mutate({ id: draggedTaskId, status: col.value });
                        setDraggedTaskId(null);
                      }
                    }}
                    className="rounded-xl border border-slate-200 bg-slate-100/60 p-2.5 dark:border-slate-800 dark:bg-slate-900/60"
                  >
                    <div className="mb-2 flex items-center justify-between px-1">
                      <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-600 dark:text-slate-300">
                        {col.label}
                      </h3>
                      <span className="text-xs text-slate-500">{columnTasks.length}</span>
                    </div>

                    <div className="space-y-2">
                      {columnTasks.map((task) => (
                        <div
                          key={task.id}
                          draggable
                          onDragStart={() => setDraggedTaskId(task.id)}
                          className="rounded-lg border border-slate-200 bg-white p-2.5 text-xs shadow-sm dark:border-slate-700 dark:bg-slate-950"
                        >
                          <p className="font-medium">{task.title}</p>
                          <div className="mt-1.5 flex items-center justify-between gap-1 text-[11px] text-slate-500">
                            <span>{task.priority}</span>
                            <select
                              aria-label={`Move ${task.title}`}
                              value={task.status}
                              onChange={(e) =>
                                updateTaskMutation.mutate({ id: task.id, status: e.target.value as TaskStatus })
                              }
                              className="rounded border border-slate-200 bg-white px-1 py-0.5 text-[11px] dark:border-slate-700 dark:bg-slate-900"
                            >
                              {TASK_STATUSES.map((s) => (
                                <option key={s.value} value={s.value}>
                                  {s.label}
                                </option>
                              ))}
                            </select>
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* MILESTONES TAB */}
      {activeTab === "milestones" && (
        <div className="space-y-4">
          <form
            onSubmit={handleCreateMilestone}
            className="grid gap-2.5 rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-4"
          >
            <input
              type="text"
              value={milestoneTitle}
              onChange={(e) => setMilestoneTitle(e.target.value)}
              placeholder="Milestone title…"
              className="sm:col-span-2 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
            <input
              type="date"
              value={milestoneDate}
              onChange={(e) => setMilestoneDate(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs dark:border-slate-700 dark:bg-slate-950"
            />
            <button
              type="submit"
              disabled={createMilestoneMutation.isPending}
              className="rounded-lg bg-slate-900 px-3 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              Add Milestone
            </button>
            <input
              type="text"
              value={milestoneDesc}
              onChange={(e) => setMilestoneDesc(e.target.value)}
              placeholder="Optional description"
              className="sm:col-span-4 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
            />
          </form>

          {milestones.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
              No milestones yet. Group related tasks into target milestones.
            </div>
          ) : (
            <div className="space-y-2.5">
              {milestones.map((m) => (
                <div
                  key={m.id}
                  className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <h3 className="text-sm font-semibold">{m.title}</h3>
                      {m.description && <p className="mt-0.5 text-xs text-slate-500">{m.description}</p>}
                      {m.targetDate && <p className="mt-1 text-xs text-slate-500">Target: {m.targetDate}</p>}
                    </div>
                    <div className="flex items-center gap-2">
                      <select
                        aria-label={`Milestone status for ${m.title}`}
                        value={m.status}
                        onChange={(e) =>
                          updateMilestoneMutation.mutate({ id: m.id, status: e.target.value as MilestoneStatus })
                        }
                        className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
                      >
                        {MILESTONE_STATUSES.map((st) => (
                          <option key={st} value={st}>
                            {st}
                          </option>
                        ))}
                      </select>
                      <button
                        type="button"
                        onClick={() => setConfirmDeleteMilestoneId(confirmDeleteMilestoneId === m.id ? null : m.id)}
                        className="rounded-lg p-1.5 text-slate-500 hover:text-rose-600"
                        aria-label={`Delete milestone ${m.title}`}
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                  {confirmDeleteMilestoneId === m.id && (
                    <div className="mt-2 flex items-center justify-between rounded bg-rose-50 px-2.5 py-1.5 text-xs text-rose-800">
                      <span>Delete this milestone?</span>
                      <button
                        type="button"
                        onClick={() => deleteMilestoneMutation.mutate(m.id)}
                        className="rounded bg-rose-600 px-2 py-0.5 text-white"
                      >
                        Confirm delete
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* NOTES TAB */}
      {activeTab === "notes" && (
        <div className="space-y-4">
          <form
            onSubmit={handleCreateNote}
            className="space-y-2.5 rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
          >
            <input
              type="text"
              value={noteTitle}
              onChange={(e) => setNoteTitle(e.target.value)}
              placeholder="Note title…"
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
            <textarea
              rows={3}
              value={noteContent}
              onChange={(e) => setNoteContent(e.target.value)}
              placeholder="Write project notes, decisions, or specs (Markdown/plain text)…"
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
            <div className="flex justify-end">
              <button
                type="submit"
                disabled={createNoteMutation.isPending}
                className="rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
              >
                Save Note
              </button>
            </div>
          </form>

          {notes.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
              No project notes yet.
            </div>
          ) : (
            <div className="space-y-3">
              {notes.map((note) => (
                <article
                  key={note.id}
                  className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
                >
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="text-sm font-semibold">{note.title}</h3>
                    <button
                      type="button"
                      onClick={() => setConfirmDeleteNoteId(confirmDeleteNoteId === note.id ? null : note.id)}
                      className="rounded p-1 text-slate-500 hover:text-rose-600"
                      aria-label={`Delete note ${note.title}`}
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                  <p className="mt-1.5 whitespace-pre-wrap text-sm text-slate-600 dark:text-slate-400">
                    {note.contentMd}
                  </p>
                  {confirmDeleteNoteId === note.id && (
                    <div className="mt-2 flex items-center justify-between rounded bg-rose-50 px-2.5 py-1.5 text-xs text-rose-800">
                      <span>Delete this note?</span>
                      <button
                        type="button"
                        onClick={() => deleteNoteMutation.mutate(note.id)}
                        className="rounded bg-rose-600 px-2 py-0.5 text-white"
                      >
                        Confirm delete
                      </button>
                    </div>
                  )}
                </article>
              ))}
            </div>
          )}
        </div>
      )}

      {/* ACTIVITY TAB */}
      {activeTab === "activity" && (
        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          {activity.length === 0 ? (
            <p className="text-sm text-slate-500">No activity recorded yet.</p>
          ) : (
            <ul className="divide-y divide-slate-100 dark:divide-slate-800">
              {activity.map((ev) => (
                <li key={ev.id} className="flex items-center justify-between gap-4 py-2.5 text-sm">
                  <span>{ev.summary}</span>
                  <span className="shrink-0 text-xs text-slate-500">
                    {new Date(ev.occurredAt).toLocaleString()}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
