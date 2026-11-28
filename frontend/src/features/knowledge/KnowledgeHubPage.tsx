import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import {
  BookOpen,
  Code2,
  ExternalLink,
  FileText,
  FolderPlus,
  Link2,
  Plus,
  Trash2,
  Upload,
} from "lucide-react";
import {
  ApiClientError,
  api,
  type ExtractionStatus,
  type KnowledgeItemType,
} from "@/lib/api";

const TYPE_OPTIONS: { value: KnowledgeItemType | "ALL"; label: string }[] = [
  { value: "ALL", label: "All Types" },
  { value: "LINK", label: "Links" },
  { value: "ARTICLE", label: "Articles" },
  { value: "NOTE", label: "Notes" },
  { value: "CODE_SNIPPET", label: "Code" },
  { value: "PDF", label: "PDFs" },
  { value: "DOCUMENT", label: "Documents" },
];

export const EXTRACTION_BADGE_CLASSES: Record<ExtractionStatus, string> = {
  NOT_APPLICABLE: "bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-400",
  EXTRACTED: "bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300",
  PARTIAL: "bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300",
  FAILED: "bg-rose-100 text-rose-800 dark:bg-rose-950/60 dark:text-rose-300",
  UNSUPPORTED: "bg-slate-200 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
};

function TypeIcon({ type }: { type: KnowledgeItemType }) {
  if (type === "LINK" || type === "ARTICLE") return <Link2 className="h-4 w-4 text-sky-600" />;
  if (type === "CODE_SNIPPET") return <Code2 className="h-4 w-4 text-violet-600" />;
  if (type === "PDF" || type === "DOCUMENT") return <FileText className="h-4 w-4 text-amber-600" />;
  return <BookOpen className="h-4 w-4 text-emerald-600" />;
}

export function KnowledgeHubPage() {
  const queryClient = useQueryClient();

  const [selectedCollectionId, setSelectedCollectionId] = useState<string>("ALL");
  const [selectedType, setSelectedType] = useState<KnowledgeItemType | "ALL">("ALL");
  const [tagFilter, setTagFilter] = useState("");
  const [showCreateForm, setShowCreateForm] = useState(false);
  const [showUploadForm, setShowUploadForm] = useState(false);
  const [showCollectionForm, setShowCollectionForm] = useState(false);

  const [colName, setColName] = useState("");
  const [colDesc, setColDesc] = useState("");

  const [itemType, setItemType] = useState<KnowledgeItemType>("LINK");
  const [title, setTitle] = useState("");
  const [sourceUrl, setSourceUrl] = useState("");
  const [collectionId, setCollectionId] = useState("");
  const [codeLanguage, setCodeLanguage] = useState("");
  const [description, setDescription] = useState("");
  const [contentMd, setContentMd] = useState("");
  const [tagsInput, setTagsInput] = useState("");
  const [formError, setFormError] = useState<string | null>(null);

  const [uploadFile, setUploadFile] = useState<File | null>(null);
  const [uploadTitle, setUploadTitle] = useState("");
  const [uploadCollectionId, setUploadCollectionId] = useState("");
  const [uploadDesc, setUploadDesc] = useState("");
  const [uploadTags, setUploadTags] = useState("");
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [uploadNotice, setUploadNotice] = useState<string | null>(null);

  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);

  const collectionsQuery = useQuery({
    queryKey: ["knowledge-collections"],
    queryFn: api.listKnowledgeCollections,
  });

  const itemsQuery = useQuery({
    queryKey: ["knowledge-items", selectedCollectionId, selectedType, tagFilter],
    queryFn: () =>
      api.listKnowledgeItems({
        collectionId: selectedCollectionId === "ALL" ? undefined : selectedCollectionId,
        itemType: selectedType === "ALL" ? undefined : selectedType,
        tag: tagFilter.trim() || undefined,
      }),
  });

  const createCollectionMutation = useMutation({
    mutationFn: api.createKnowledgeCollection,
    onSuccess: () => {
      setColName("");
      setColDesc("");
      setShowCollectionForm(false);
      void queryClient.invalidateQueries({ queryKey: ["knowledge-collections"] });
    },
  });

  const deleteCollectionMutation = useMutation({
    mutationFn: api.deleteKnowledgeCollection,
    onSuccess: () => {
      setSelectedCollectionId("ALL");
      void queryClient.invalidateQueries({ queryKey: ["knowledge-collections"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
    },
  });

  const createItemMutation = useMutation({
    mutationFn: api.createKnowledgeItem,
    onSuccess: () => {
      setTitle("");
      setSourceUrl("");
      setDescription("");
      setContentMd("");
      setCodeLanguage("");
      setTagsInput("");
      setFormError(null);
      setShowCreateForm(false);
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-collections"] });
      void queryClient.invalidateQueries({ queryKey: ["command-center"] });
    },
    onError: (err) => {
      setFormError(err instanceof ApiClientError ? err.message : "Failed to save knowledge item.");
    },
  });

  const uploadMutation = useMutation({
    mutationFn: api.uploadKnowledgeDocument,
    onSuccess: (created) => {
      setUploadFile(null);
      setUploadTitle("");
      setUploadDesc("");
      setUploadTags("");
      setUploadError(null);
      setShowUploadForm(false);
      const statusDetail = created.extractionError
        ? ` (${created.extractionStatus}: ${created.extractionError})`
        : ` (${created.extractionStatus})`;
      setUploadNotice(`Uploaded "${created.title}"${statusDetail}`);
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-collections"] });
      void queryClient.invalidateQueries({ queryKey: ["command-center"] });
    },
    onError: (err) => {
      setUploadError(err instanceof ApiClientError ? err.message : "Failed to upload document.");
    },
  });

  const deleteItemMutation = useMutation({
    mutationFn: api.deleteKnowledgeItem,
    onSuccess: () => {
      setConfirmDeleteId(null);
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-collections"] });
      void queryClient.invalidateQueries({ queryKey: ["command-center"] });
    },
  });

  function handleCreateItem(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!title.trim()) {
      setFormError("Title is required.");
      return;
    }
    const tags = tagsInput
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);

    createItemMutation.mutate({
      collectionId: collectionId || null,
      itemType,
      title: title.trim(),
      description: description.trim() || undefined,
      sourceUrl: sourceUrl.trim() || undefined,
      contentMd: contentMd.trim() || undefined,
      codeLanguage: itemType === "CODE_SNIPPET" ? codeLanguage.trim() || undefined : undefined,
      tags,
    });
  }

  function handleUploadSubmit(e: FormEvent) {
    e.preventDefault();
    setUploadError(null);
    if (!uploadFile) {
      setUploadError("Select a file to upload.");
      return;
    }
    const formData = new FormData();
    formData.append("file", uploadFile);
    if (uploadCollectionId) formData.append("collectionId", uploadCollectionId);
    if (uploadTitle.trim()) formData.append("title", uploadTitle.trim());
    if (uploadDesc.trim()) formData.append("description", uploadDesc.trim());
    const tags = uploadTags
      .split(",")
      .map((t) => t.trim())
      .filter(Boolean);
    for (const tag of tags) {
      formData.append("tags", tag);
    }
    uploadMutation.mutate(formData);
  }

  function handleCreateCollection(e: FormEvent) {
    e.preventDefault();
    if (!colName.trim()) return;
    createCollectionMutation.mutate({
      name: colName.trim(),
      description: colDesc.trim() || undefined,
    });
  }

  const collections = collectionsQuery.data ?? [];
  const items = itemsQuery.data ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Research Vault</p>
          <h1 className="text-2xl font-semibold tracking-tight">Knowledge Hub</h1>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => setShowCollectionForm((v) => !v)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <FolderPlus className="h-3.5 w-3.5" />
            New Collection
          </button>
          <button
            type="button"
            onClick={() => {
              setShowUploadForm((v) => !v);
              setShowCreateForm(false);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-800 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <Upload className="h-3.5 w-3.5" />
            Upload Document
          </button>
          <button
            type="button"
            onClick={() => {
              setShowCreateForm((v) => !v);
              setShowUploadForm(false);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white hover:bg-slate-800 dark:bg-slate-100 dark:text-slate-900"
          >
            <Plus className="h-3.5 w-3.5" />
            Save Link / Note
          </button>
        </div>
      </div>

      {uploadNotice && (
        <div className="flex items-center justify-between rounded-xl border border-sky-200 bg-sky-50 px-4 py-3 text-sm text-sky-900 dark:border-sky-900/60 dark:bg-sky-950/40 dark:text-sky-200">
          <span>{uploadNotice}</span>
          <button type="button" onClick={() => setUploadNotice(null)} className="text-xs font-medium underline">
            Dismiss
          </button>
        </div>
      )}

      {showCollectionForm && (
        <form
          onSubmit={handleCreateCollection}
          className="grid gap-3 rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-3"
        >
          <input
            type="text"
            required
            value={colName}
            onChange={(e) => setColName(e.target.value)}
            placeholder="Collection name (e.g. Distributed Systems)"
            aria-label="Collection name"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
          <input
            type="text"
            value={colDesc}
            onChange={(e) => setColDesc(e.target.value)}
            placeholder="Description (optional)"
            aria-label="Collection description"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
          />
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShowCollectionForm(false)}
              className="rounded-lg border border-slate-200 px-3 py-2 text-xs font-medium dark:border-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={createCollectionMutation.isPending}
              className="rounded-lg bg-slate-900 px-3.5 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              Create Collection
            </button>
          </div>
        </form>
      )}

      {showCreateForm && (
        <form
          onSubmit={handleCreateItem}
          className="grid gap-3 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-2"
        >
          <h2 className="sm:col-span-2 text-base font-semibold">Save Link, Note, or Code Snippet</h2>
          {formError && (
            <div role="alert" className="sm:col-span-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {formError}
            </div>
          )}
          <div>
            <label htmlFor="kh-type" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Type
            </label>
            <select
              id="kh-type"
              value={itemType}
              onChange={(e) => setItemType(e.target.value as KnowledgeItemType)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            >
              <option value="LINK">Bookmark / Link</option>
              <option value="ARTICLE">Article</option>
              <option value="NOTE">Markdown Note</option>
              <option value="CODE_SNIPPET">Code Snippet</option>
            </select>
          </div>
          <div>
            <label htmlFor="kh-collection" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Collection
            </label>
            <select
              id="kh-collection"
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
          <div className="sm:col-span-2">
            <label htmlFor="kh-title" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Title *
            </label>
            <input
              id="kh-title"
              type="text"
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. PostgreSQL GIN Indexing Guide"
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div>
            <label htmlFor="kh-url" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Source URL
            </label>
            <input
              id="kh-url"
              type="url"
              value={sourceUrl}
              onChange={(e) => setSourceUrl(e.target.value)}
              placeholder="https://..."
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          {itemType === "CODE_SNIPPET" ? (
            <div>
              <label htmlFor="kh-lang" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Language
              </label>
              <input
                id="kh-lang"
                type="text"
                value={codeLanguage}
                onChange={(e) => setCodeLanguage(e.target.value)}
                placeholder="e.g. sql, typescript, java"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
          ) : (
            <div>
              <label htmlFor="kh-tags" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Tags (comma-separated)
              </label>
              <input
                id="kh-tags"
                type="text"
                value={tagsInput}
                onChange={(e) => setTagsInput(e.target.value)}
                placeholder="postgres, search, architecture"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
          )}
          <div className="sm:col-span-2">
            <label htmlFor="kh-desc" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Summary / Description
            </label>
            <input
              id="kh-desc"
              type="text"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Short summary or takeaway"
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div className="sm:col-span-2">
            <label htmlFor="kh-md" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              {itemType === "CODE_SNIPPET" ? "Code Snippet" : "Markdown Notes"}
            </label>
            <textarea
              id="kh-md"
              rows={4}
              value={contentMd}
              onChange={(e) => setContentMd(e.target.value)}
              placeholder="Write notes, excerpts, or code..."
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-mono text-xs dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          {itemType === "CODE_SNIPPET" && (
            <div className="sm:col-span-2">
              <label htmlFor="kh-tags-code" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
                Tags (comma-separated)
              </label>
              <input
                id="kh-tags-code"
                type="text"
                value={tagsInput}
                onChange={(e) => setTagsInput(e.target.value)}
                placeholder="sql, snippet"
                className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
              />
            </div>
          )}
          <div className="sm:col-span-2 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShowCreateForm(false)}
              className="rounded-lg border border-slate-200 px-3 py-2 text-xs font-medium dark:border-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={createItemMutation.isPending}
              className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              {createItemMutation.isPending ? "Saving…" : "Save to Knowledge Hub"}
            </button>
          </div>
        </form>
      )}

      {showUploadForm && (
        <form
          onSubmit={handleUploadSubmit}
          className="grid gap-3 rounded-xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900 sm:grid-cols-2"
        >
          <div className="sm:col-span-2">
            <h2 className="text-base font-semibold">Upload Document (PDF, DOCX, Markdown, Text, CSV, JSON)</h2>
            <p className="mt-0.5 text-xs text-slate-500">
              Original files are stored in S3/MinIO object storage. Supported formats are text-extracted for search.
            </p>
          </div>
          {uploadError && (
            <div role="alert" className="sm:col-span-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
              {uploadError}
            </div>
          )}
          <div className="sm:col-span-2">
            <label htmlFor="kh-file" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              File (max 25 MB) *
            </label>
            <input
              id="kh-file"
              type="file"
              required
              onChange={(e) => setUploadFile(e.target.files?.[0] ?? null)}
              className="mt-1 block w-full text-sm text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-slate-900 file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-white dark:text-slate-300 dark:file:bg-slate-100 dark:file:text-slate-900"
            />
          </div>
          <div>
            <label htmlFor="kh-upload-title" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Title override (optional)
            </label>
            <input
              id="kh-upload-title"
              type="text"
              value={uploadTitle}
              onChange={(e) => setUploadTitle(e.target.value)}
              placeholder="Defaults to filename"
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div>
            <label htmlFor="kh-upload-col" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Collection
            </label>
            <select
              id="kh-upload-col"
              value={uploadCollectionId}
              onChange={(e) => setUploadCollectionId(e.target.value)}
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
            <label htmlFor="kh-upload-desc" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Description
            </label>
            <input
              id="kh-upload-desc"
              type="text"
              value={uploadDesc}
              onChange={(e) => setUploadDesc(e.target.value)}
              placeholder="Optional summary"
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div>
            <label htmlFor="kh-upload-tags" className="block text-xs font-medium text-slate-600 dark:text-slate-400">
              Tags (comma-separated)
            </label>
            <input
              id="kh-upload-tags"
              type="text"
              value={uploadTags}
              onChange={(e) => setUploadTags(e.target.value)}
              placeholder="paper, pdf"
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
          </div>
          <div className="sm:col-span-2 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShowUploadForm(false)}
              className="rounded-lg border border-slate-200 px-3 py-2 text-xs font-medium dark:border-slate-700"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={uploadMutation.isPending}
              className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
            >
              {uploadMutation.isPending ? "Uploading & Extracting…" : "Upload Document"}
            </button>
          </div>
        </form>
      )}

      {/* Collections + Type Filters */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => setSelectedCollectionId("ALL")}
            className={`rounded-lg px-2.5 py-1 text-xs font-medium transition ${
              selectedCollectionId === "ALL"
                ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                : "text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800"
            }`}
          >
            All Collections
          </button>
          {collections.map((c) => (
            <div key={c.id} className="inline-flex items-center gap-1">
              <button
                type="button"
                onClick={() => setSelectedCollectionId(c.id)}
                className={`rounded-lg px-2.5 py-1 text-xs font-medium transition ${
                  selectedCollectionId === c.id
                    ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                    : "text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800"
                }`}
              >
                {c.name} ({c.itemCount})
              </button>
              {selectedCollectionId === c.id && (
                <button
                  type="button"
                  title="Delete collection"
                  aria-label={`Delete collection ${c.name}`}
                  onClick={() => deleteCollectionMutation.mutate(c.id)}
                  className="rounded p-1 text-slate-400 hover:text-rose-600"
                >
                  <Trash2 className="h-3 w-3" />
                </button>
              )}
            </div>
          ))}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            aria-label="Filter by type"
            value={selectedType}
            onChange={(e) => setSelectedType(e.target.value as KnowledgeItemType | "ALL")}
            className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
          >
            {TYPE_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
          <input
            type="text"
            value={tagFilter}
            onChange={(e) => setTagFilter(e.target.value)}
            placeholder="Filter tag…"
            aria-label="Filter by tag"
            className="w-32 rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs dark:border-slate-700 dark:bg-slate-950"
          />
        </div>
      </div>

      {/* Knowledge Items List */}
      {itemsQuery.isLoading && <p className="text-sm text-slate-500">Loading Knowledge Hub…</p>}
      {itemsQuery.isError && (
        <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          Failed to load Knowledge Hub items.
        </div>
      )}
      {itemsQuery.data && items.length === 0 && (
        <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center dark:border-slate-700 dark:bg-slate-900">
          <p className="text-sm font-medium">No knowledge items yet</p>
          <p className="mt-1 text-xs text-slate-500">
            Save a bookmark, write a Markdown note, or upload a PDF/document to start building your Research Vault.
          </p>
        </div>
      )}

      <div className="grid gap-3 md:grid-cols-2">
        {items.map((item) => (
          <article
            key={item.id}
            className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900"
          >
            <div>
              <div className="flex items-start justify-between gap-2">
                <div className="flex flex-wrap items-center gap-1.5">
                  <TypeIcon type={item.itemType} />
                  <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold uppercase text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                    {item.itemType}
                  </span>
                  {item.collectionName && (
                    <span className="rounded bg-indigo-50 px-1.5 py-0.5 text-[10px] font-medium text-indigo-700 dark:bg-indigo-950/50 dark:text-indigo-300">
                      {item.collectionName}
                    </span>
                  )}
                  {item.extractionStatus !== "NOT_APPLICABLE" && (
                    <span
                      className={`rounded px-1.5 py-0.5 text-[10px] font-medium ${
                        EXTRACTION_BADGE_CLASSES[item.extractionStatus]
                      }`}
                    >
                      {item.extractionStatus}
                    </span>
                  )}
                </div>

                {confirmDeleteId === item.id ? (
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => deleteItemMutation.mutate(item.id)}
                      className="rounded bg-rose-600 px-2 py-0.5 text-[11px] font-medium text-white"
                    >
                      Confirm delete
                    </button>
                    <button
                      type="button"
                      onClick={() => setConfirmDeleteId(null)}
                      className="text-[11px] text-slate-500 hover:underline"
                    >
                      Cancel
                    </button>
                  </div>
                ) : (
                  <button
                    type="button"
                    onClick={() => setConfirmDeleteId(item.id)}
                    aria-label={`Delete ${item.title}`}
                    className="rounded p-1 text-slate-400 hover:bg-slate-100 hover:text-rose-600 dark:hover:bg-slate-800"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                )}
              </div>

              <Link
                to={`/knowledge/${item.id}`}
                className="mt-2 block text-base font-semibold text-slate-900 hover:underline dark:text-slate-100"
              >
                {item.title}
              </Link>

              {item.description && (
                <p className="mt-1 line-clamp-2 text-xs text-slate-600 dark:text-slate-400">{item.description}</p>
              )}

              {item.sourceUrl && (
                <a
                  href={item.sourceUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="mt-1.5 inline-flex items-center gap-1 text-xs text-sky-600 hover:underline dark:text-sky-400"
                >
                  <span>{item.sourceDomain ?? item.sourceUrl}</span>
                  <ExternalLink className="h-3 w-3" />
                </a>
              )}

              {item.extractionError && (
                <p className="mt-1.5 text-[11px] text-amber-700 dark:text-amber-400">{item.extractionError}</p>
              )}
            </div>

            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-2.5 text-[11px] text-slate-500 dark:border-slate-800">
              <div className="flex flex-wrap gap-1">
                {item.tags.map((t) => (
                  <span key={t.id} className="rounded bg-slate-100 px-1.5 py-0.5 dark:bg-slate-800">
                    #{t.name}
                  </span>
                ))}
              </div>
              <Link to={`/knowledge/${item.id}`} className="font-medium text-slate-700 hover:underline dark:text-slate-300">
                Open & Link →
              </Link>
            </div>
          </article>
        ))}
      </div>
    </div>
  );
}
