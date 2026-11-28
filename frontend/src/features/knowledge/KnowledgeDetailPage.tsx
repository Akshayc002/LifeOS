import { FormEvent, useEffect, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, Download, ExternalLink, Link2, Trash2 } from "lucide-react";
import {
  ApiClientError,
  api,
  type KnowledgeLinkTargetType,
} from "@/lib/api";
import { EXTRACTION_BADGE_CLASSES } from "@/features/knowledge/KnowledgeHubPage";

export function KnowledgeDetailPage() {
  const { itemId = "" } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [sourceUrl, setSourceUrl] = useState("");
  const [contentMd, setContentMd] = useState("");
  const [collectionId, setCollectionId] = useState("");
  const [tagsInput, setTagsInput] = useState("");
  const [saveMessage, setSaveMessage] = useState<string | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);

  const [linkTargetType, setLinkTargetType] = useState<KnowledgeLinkTargetType>("PROJECT");
  const [linkTargetId, setLinkTargetId] = useState("");
  const [relationLabel, setRelationLabel] = useState("");
  const [linkError, setLinkError] = useState<string | null>(null);
  const [confirmDelete, setConfirmDelete] = useState(false);

  const detailQuery = useQuery({
    queryKey: ["knowledge-item", itemId],
    queryFn: () => api.getKnowledgeItem(itemId),
    enabled: Boolean(itemId),
  });

  const collectionsQuery = useQuery({
    queryKey: ["knowledge-collections"],
    queryFn: api.listKnowledgeCollections,
  });

  const projectsQuery = useQuery({
    queryKey: ["projects-for-linking"],
    queryFn: () => api.listProjects(),
  });

  const tasksQuery = useQuery({
    queryKey: ["tasks-for-linking"],
    queryFn: () => api.listTasks(),
  });

  const ideasQuery = useQuery({
    queryKey: ["ideas-for-linking"],
    queryFn: () => api.listIdeas({ size: 50 }),
  });

  const knowledgeListQuery = useQuery({
    queryKey: ["knowledge-for-linking"],
    queryFn: () => api.listKnowledgeItems(),
  });

  useEffect(() => {
    const item = detailQuery.data?.item;
    if (!item) return;
    setTitle(item.title);
    setDescription(item.description ?? "");
    setSourceUrl(item.sourceUrl ?? "");
    setContentMd(item.contentMd ?? "");
    setCollectionId(item.collectionId ?? "");
    setTagsInput(item.tags.map((t) => t.name).join(", "));
  }, [detailQuery.data]);

  const updateMutation = useMutation({
    mutationFn: (body: Parameters<typeof api.updateKnowledgeItem>[1]) =>
      api.updateKnowledgeItem(itemId, body),
    onSuccess: () => {
      setSaveMessage("Saved changes.");
      setSaveError(null);
      void queryClient.invalidateQueries({ queryKey: ["knowledge-item", itemId] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-collections"] });
    },
    onError: (err) => {
      setSaveError(err instanceof ApiClientError ? err.message : "Failed to save.");
    },
  });

  const deleteMutation = useMutation({
    mutationFn: () => api.deleteKnowledgeItem(itemId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-collections"] });
      navigate("/knowledge");
    },
  });

  const addLinkMutation = useMutation({
    mutationFn: (body: Parameters<typeof api.addKnowledgeLink>[1]) =>
      api.addKnowledgeLink(itemId, body),
    onSuccess: () => {
      setLinkTargetId("");
      setRelationLabel("");
      setLinkError(null);
      void queryClient.invalidateQueries({ queryKey: ["knowledge-item", itemId] });
    },
    onError: (err) => {
      setLinkError(err instanceof ApiClientError ? err.message : "Failed to add link.");
    },
  });

  const removeLinkMutation = useMutation({
    mutationFn: (linkId: string) => api.removeKnowledgeLink(itemId, linkId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["knowledge-item", itemId] });
    },
  });

  if (detailQuery.isLoading) {
    return <p className="text-sm text-slate-500">Loading knowledge item…</p>;
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <div className="space-y-3">
        <Link to="/knowledge" className="inline-flex items-center gap-1.5 text-sm text-slate-600 hover:underline">
          <ArrowLeft className="h-4 w-4" />
          Back to Knowledge Hub
        </Link>
        <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          Knowledge item not found.
        </div>
      </div>
    );
  }

  const { item, outgoingLinks, backlinks } = detailQuery.data;
  const collections = collectionsQuery.data ?? [];

  const targetOptions: { id: string; label: string }[] = (() => {
    if (linkTargetType === "PROJECT") {
      return (projectsQuery.data ?? []).map((p) => ({ id: p.id, label: p.title }));
    }
    if (linkTargetType === "TASK") {
      return (tasksQuery.data ?? []).map((t) => ({ id: t.id, label: t.title }));
    }
    if (linkTargetType === "IDEA") {
      return (ideasQuery.data?.content ?? []).map((i) => ({ id: i.id, label: i.title }));
    }
    return (knowledgeListQuery.data ?? [])
      .filter((k) => k.id !== item.id)
      .map((k) => ({ id: k.id, label: k.title }));
  })();

  function handleSave(e: FormEvent) {
    e.preventDefault();
    setSaveMessage(null);
    setSaveError(null);
    const tags = tagsInput
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);
    updateMutation.mutate({
      title: title.trim(),
      description: description.trim(),
      sourceUrl: sourceUrl.trim(),
      contentMd,
      collectionId: collectionId || null,
      clearCollection: !collectionId,
      tags,
    });
  }

  function handleAddLink(e: FormEvent) {
    e.preventDefault();
    if (!linkTargetId) {
      setLinkError("Select a target item to link.");
      return;
    }
    addLinkMutation.mutate({
      targetType: linkTargetType,
      targetId: linkTargetId,
      relationLabel: relationLabel.trim() || undefined,
    });
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Link to="/knowledge" className="inline-flex items-center gap-1.5 text-sm text-slate-600 hover:underline dark:text-slate-400">
          <ArrowLeft className="h-4 w-4" />
          Back to Knowledge Hub
        </Link>

        <div className="flex items-center gap-2">
          {item.storedFileId && item.originalFilename && (
            <button
              type="button"
              onClick={() => void api.downloadKnowledgeFile(item.id, item.originalFilename!)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
            >
              <Download className="h-3.5 w-3.5" />
              Download {item.originalFilename}
            </button>
          )}
          {confirmDelete ? (
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => deleteMutation.mutate()}
                className="rounded-lg bg-rose-600 px-3 py-1.5 text-xs font-medium text-white"
              >
                Confirm delete item
              </button>
              <button
                type="button"
                onClick={() => setConfirmDelete(false)}
                className="text-xs text-slate-500 hover:underline"
              >
                Cancel
              </button>
            </div>
          ) : (
            <button
              type="button"
              onClick={() => setConfirmDelete(true)}
              className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-1.5 text-xs font-medium text-rose-700 hover:bg-rose-50 dark:border-rose-900/60 dark:text-rose-300"
            >
              <Trash2 className="h-3.5 w-3.5" />
              Delete
            </button>
          )}
        </div>
      </div>

      {/* Extraction Status & File Metadata Banner */}
      {item.extractionStatus !== "NOT_APPLICABLE" && (
        <section className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Document Text Extraction
              </span>
              <span
                className={`rounded px-2 py-0.5 text-xs font-semibold ${
                  EXTRACTION_BADGE_CLASSES[item.extractionStatus]
                }`}
              >
                {item.extractionStatus}
              </span>
              {item.pageCount != null && (
                <span className="text-xs text-slate-500">{item.pageCount} page(s)</span>
              )}
              {item.fileSizeBytes != null && (
                <span className="text-xs text-slate-500">
                  {(item.fileSizeBytes / 1024).toFixed(1)} KB
                </span>
              )}
            </div>
          </div>
          {item.extractionError && (
            <p className="mt-2 text-xs text-amber-700 dark:text-amber-400">{item.extractionError}</p>
          )}
          {item.extractedText && (
            <details className="mt-3">
              <summary className="cursor-pointer text-xs font-medium text-slate-700 hover:underline dark:text-slate-300">
                View extracted searchable text ({item.extractedText.length.toLocaleString()} chars)
              </summary>
              <pre className="mt-2 max-h-64 overflow-y-auto whitespace-pre-wrap rounded-lg bg-slate-50 p-3 text-xs text-slate-700 dark:bg-slate-950 dark:text-slate-300">
                {item.extractedText}
              </pre>
            </details>
          )}
        </section>
      )}

      {/* Edit Item Form */}
      <form
        onSubmit={handleSave}
        className="grid gap-4 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-2"
      >
        <div className="sm:col-span-2 flex flex-wrap items-center justify-between gap-2">
          <h1 className="text-xl font-semibold">{item.title}</h1>
          {item.sourceUrl && (
            <a
              href={item.sourceUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 text-xs font-medium text-sky-600 hover:underline dark:text-sky-400"
            >
              Open original URL <ExternalLink className="h-3.5 w-3.5" />
            </a>
          )}
        </div>

        {saveMessage && (
          <div className="sm:col-span-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs text-emerald-700">
            {saveMessage}
          </div>
        )}
        {saveError && (
          <div role="alert" className="sm:col-span-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
            {saveError}
          </div>
        )}

        <div>
          <label htmlFor="kd-title" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Title
          </label>
          <input
            id="kd-title"
            type="text"
            required
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </div>

        <div>
          <label htmlFor="kd-col" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Collection
          </label>
          <select
            id="kd-col"
            value={collectionId}
            onChange={(e) => setCollectionId(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">Uncollected</option>
            {collections.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="kd-url" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Source URL
          </label>
          <input
            id="kd-url"
            type="url"
            value={sourceUrl}
            onChange={(e) => setSourceUrl(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </div>

        <div>
          <label htmlFor="kd-tags" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Tags (comma-separated)
          </label>
          <input
            id="kd-tags"
            type="text"
            value={tagsInput}
            onChange={(e) => setTagsInput(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </div>

        <div className="sm:col-span-2">
          <label htmlFor="kd-desc" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Description
          </label>
          <input
            id="kd-desc"
            type="text"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
        </div>

        <div className="sm:col-span-2">
          <label htmlFor="kd-md" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
            Notes / Annotations (Markdown)
          </label>
          <textarea
            id="kd-md"
            rows={6}
            value={contentMd}
            onChange={(e) => setContentMd(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-xs dark:border-slate-700 dark:bg-slate-950"
          />
        </div>

        <div className="sm:col-span-2 flex justify-end">
          <button
            type="submit"
            disabled={updateMutation.isPending}
            className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
          >
            {updateMutation.isPending ? "Saving…" : "Save Changes"}
          </button>
        </div>
      </form>

      {/* Links & Backlinks */}
      <div className="grid gap-4 lg:grid-cols-2">
        <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="flex items-center gap-2 text-base font-semibold">
            <Link2 className="h-4 w-4" />
            Linked Projects, Tasks & Notes
          </h2>

          <form onSubmit={handleAddLink} className="mt-3 grid gap-2 sm:grid-cols-3">
            <select
              aria-label="Link target type"
              value={linkTargetType}
              onChange={(e) => {
                setLinkTargetType(e.target.value as KnowledgeLinkTargetType);
                setLinkTargetId("");
              }}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="PROJECT">Project</option>
              <option value="KNOWLEDGE_ITEM">Knowledge Item</option>
              <option value="TASK">Task</option>
              <option value="IDEA">Idea</option>
            </select>
            <select
              aria-label="Link target item"
              value={linkTargetId}
              onChange={(e) => setLinkTargetId(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="">Select target…</option>
              {targetOptions.map((opt) => (
                <option key={opt.id} value={opt.id}>
                  {opt.label}
                </option>
              ))}
            </select>
            <div className="flex gap-1.5">
              <input
                type="text"
                value={relationLabel}
                onChange={(e) => setRelationLabel(e.target.value)}
                placeholder="Label (optional)"
                aria-label="Relation label"
                className="min-w-0 flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-950"
              />
              <button
                type="submit"
                disabled={addLinkMutation.isPending}
                className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
              >
                Link
              </button>
            </div>
          </form>

          {linkError && <p className="mt-2 text-xs text-rose-600">{linkError}</p>}

          <ul className="mt-4 space-y-2">
            {outgoingLinks.length === 0 && (
              <li className="text-xs text-slate-500">No outgoing links yet.</li>
            )}
            {outgoingLinks.map((l) => (
              <li
                key={l.id}
                className="flex items-center justify-between gap-2 rounded-lg border border-slate-100 px-3 py-2 text-xs dark:border-slate-800"
              >
                <div>
                  <span className="mr-2 rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold uppercase dark:bg-slate-800">
                    {l.targetType}
                  </span>
                  <Link to={l.targetRoute} className="font-medium hover:underline">
                    {l.targetTitle}
                  </Link>
                  {l.relationLabel && <span className="ml-2 text-slate-500">· {l.relationLabel}</span>}
                </div>
                <button
                  type="button"
                  onClick={() => removeLinkMutation.mutate(l.id)}
                  aria-label={`Remove link to ${l.targetTitle}`}
                  className="text-slate-400 hover:text-rose-600"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </li>
            ))}
          </ul>
        </section>

        <section className="rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-base font-semibold">Backlinks (Referenced By)</h2>
          <p className="mt-0.5 text-xs text-slate-500">
            Other Knowledge Hub notes and documents that reference this item.
          </p>
          <ul className="mt-4 space-y-2">
            {backlinks.length === 0 && (
              <li className="text-xs text-slate-500">No incoming backlinks yet.</li>
            )}
            {backlinks.map((b) => (
              <li
                key={b.id}
                className="flex items-center justify-between rounded-lg border border-slate-100 px-3 py-2 text-xs dark:border-slate-800"
              >
                <Link to={`/knowledge/${b.sourceItemId}`} className="font-medium hover:underline">
                  {b.sourceTitle}
                </Link>
                {b.relationLabel && <span className="text-slate-500">{b.relationLabel}</span>}
              </li>
            ))}
          </ul>
        </section>
      </div>
    </div>
  );
}
