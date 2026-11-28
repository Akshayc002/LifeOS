import { FormEvent, useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import {
  Bot,
  CheckCircle2,
  MessageSquarePlus,
  Mic,
  MicOff,
  Send,
  Settings,
  ShieldCheck,
  Sparkles,
  Trash2,
  Volume2,
  VolumeX,
  XCircle,
  Zap,
} from "lucide-react";
import { api } from "@/lib/api";

interface BrowserSpeechRecognition {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

const QUICK_PROMPTS = [
  "Summarize my day",
  "Show finance summary",
  "Create task: Review weekly goals",
  "Log expense 250 for Coffee",
];

function speakReply(text: string) {
  if (typeof window === "undefined" || !("speechSynthesis" in window)) return;
  const clean = text.replace(/[#*_`[\]]/g, " ").replace(/\s+/g, " ").trim();
  if (!clean) return;
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(clean);
  utterance.rate = 1.02;
  window.speechSynthesis.speak(utterance);
}

export function AssistantPage() {
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const [activeThreadId, setActiveThreadId] = useState<string | null>(null);
  const [inputText, setInputText] = useState("");
  const [inputMode, setInputMode] = useState<"TEXT" | "VOICE">("TEXT");
  const [listening, setListening] = useState(false);
  const [voiceNotice, setVoiceNotice] = useState<string | null>(null);
  const recognitionRef = useRef<BrowserSpeechRecognition | null>(null);

  const settingsQuery = useQuery({
    queryKey: ["assistant-settings"],
    queryFn: api.getAssistantSettings,
  });

  const voiceRepliesEnabled = settingsQuery.data?.voiceRepliesEnabled ?? true;

  const toggleVoiceRepliesMutation = useMutation({
    mutationFn: (enabled: boolean) => api.updateAssistantSettings({ voiceRepliesEnabled: enabled }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["assistant-settings"] });
    },
  });

  const threadsQuery = useQuery({
    queryKey: ["assistant-threads"],
    queryFn: api.listAssistantThreads,
  });

  useEffect(() => {
    const list = threadsQuery.data;
    if (list && list.length > 0 && !activeThreadId) {
      setActiveThreadId(list[0].id);
    }
  }, [threadsQuery.data, activeThreadId]);

  const threadDetailQuery = useQuery({
    queryKey: ["assistant-thread", activeThreadId],
    queryFn: () => api.getAssistantThread(activeThreadId!),
    enabled: Boolean(activeThreadId),
  });

  const createThreadMutation = useMutation({
    mutationFn: () => api.createAssistantThread(),
    onSuccess: (created) => {
      setActiveThreadId(created.id);
      void queryClient.invalidateQueries({ queryKey: ["assistant-threads"] });
    },
  });

  const deleteThreadMutation = useMutation({
    mutationFn: api.deleteAssistantThread,
    onMutate: async (deletedId) => {
      await queryClient.cancelQueries({ queryKey: ["assistant-thread", deletedId] });
      queryClient.removeQueries({ queryKey: ["assistant-thread", deletedId] });
      if (activeThreadId === deletedId) {
        setActiveThreadId(null);
      }
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["assistant-threads"] });
    },
  });

  const sendMessageMutation = useMutation({
    mutationFn: async ({ text, mode }: { text: string; mode: "TEXT" | "VOICE" }) => {
      let threadId = activeThreadId;
      if (!threadId) {
        const created = await api.createAssistantThread();
        threadId = created.id;
        setActiveThreadId(created.id);
      }
      return api.sendAssistantMessage(threadId, text, mode);
    },
    onSuccess: (reply) => {
      setInputText("");
      setInputMode("TEXT");
      if (voiceRepliesEnabled && reply?.content) {
        speakReply(reply.content);
      }
      void queryClient.invalidateQueries({ queryKey: ["assistant-threads"] });
      void queryClient.invalidateQueries({ queryKey: ["command-center"] });
      void queryClient.invalidateQueries({ queryKey: ["tasks"] });
      void queryClient.invalidateQueries({ queryKey: ["reminders"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
      void queryClient.invalidateQueries({ queryKey: ["ideas"] });
      void queryClient.invalidateQueries({ queryKey: ["inbox"] });
      if (activeThreadId) {
        void queryClient.invalidateQueries({ queryKey: ["assistant-thread", activeThreadId] });
      }
    },
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => api.approveAssistantProposal(id),
    onSuccess: () => {
      if (activeThreadId) {
        void queryClient.invalidateQueries({ queryKey: ["assistant-thread", activeThreadId] });
      }
      void queryClient.invalidateQueries({ queryKey: ["command-center"] });
      void queryClient.invalidateQueries({ queryKey: ["tasks"] });
      void queryClient.invalidateQueries({ queryKey: ["reminders"] });
      void queryClient.invalidateQueries({ queryKey: ["knowledge-items"] });
      void queryClient.invalidateQueries({ queryKey: ["ideas"] });
      void queryClient.invalidateQueries({ queryKey: ["finance-transactions"] });
      void queryClient.invalidateQueries({ queryKey: ["finance-summary"] });
    },
  });

  const rejectMutation = useMutation({
    mutationFn: api.rejectAssistantProposal,
    onSuccess: () => {
      if (activeThreadId) {
        void queryClient.invalidateQueries({ queryKey: ["assistant-thread", activeThreadId] });
      }
    },
  });

  function toggleVoiceInput() {
    setVoiceNotice(null);
    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }

    const SpeechCtor =
      (window as unknown as { SpeechRecognition?: new () => BrowserSpeechRecognition; webkitSpeechRecognition?: new () => BrowserSpeechRecognition })
        .SpeechRecognition ??
      (window as unknown as { webkitSpeechRecognition?: new () => BrowserSpeechRecognition })
        .webkitSpeechRecognition;

    if (!SpeechCtor) {
      setVoiceNotice("Browser Speech Recognition is unavailable in this browser; please type your request.");
      return;
    }

    const recognition = new SpeechCtor();
    recognition.lang = "en-US";
    recognition.interimResults = false;
    recognition.maxAlternatives = 1;
    recognition.onresult = (event) => {
      const transcript = event.results?.[0]?.[0]?.transcript?.trim() ?? "";
      if (transcript) {
        setInputText(transcript);
        setInputMode("VOICE");
        sendMessageMutation.mutate({ text: transcript, mode: "VOICE" });
      }
    };
    recognition.onerror = () => {
      setListening(false);
      setVoiceNotice("Voice capture ended or microphone permission was denied.");
    };
    recognition.onend = () => {
      setListening(false);
    };
    recognitionRef.current = recognition;
    setListening(true);
    recognition.start();
  }

  useEffect(() => {
    if (searchParams.get("voice") === "1") {
      setSearchParams({}, { replace: true });
      if (!listening) {
        toggleVoiceInput();
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams]);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = inputText.trim();
    if (!trimmed) return;
    sendMessageMutation.mutate({ text: trimmed, mode: inputMode });
  }

  const threads = threadsQuery.data ?? [];
  const messages = threadDetailQuery.data?.messages ?? [];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Conversational Workspace</p>
          <h1 className="text-2xl font-semibold tracking-tight">Personal Assistant</h1>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <span className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-600 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-300">
            <ShieldCheck className="h-3.5 w-3.5 text-emerald-600" />
            {settingsQuery.data?.provider ?? "LOCAL_GROUNDED"}
          </span>
          <button
            type="button"
            onClick={() => toggleVoiceRepliesMutation.mutate(!voiceRepliesEnabled)}
            title={voiceRepliesEnabled ? "Mute spoken replies" : "Enable spoken replies"}
            aria-label={voiceRepliesEnabled ? "Mute spoken replies" : "Enable spoken replies"}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-300"
          >
            {voiceRepliesEnabled ? <Volume2 className="h-3.5 w-3.5 text-sky-600" /> : <VolumeX className="h-3.5 w-3.5 text-slate-400" />}
            {voiceRepliesEnabled ? "Voice On" : "Voice Off"}
          </button>
          <Link
            to="/settings"
            className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-300"
          >
            <Settings className="h-3.5 w-3.5" />
            AI Settings
          </Link>
          <button
            type="button"
            onClick={() => createThreadMutation.mutate()}
            className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-medium text-white dark:bg-slate-100 dark:text-slate-900"
          >
            <MessageSquarePlus className="h-3.5 w-3.5" />
            New Chat
          </button>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-4">
        {/* Threads Sidebar */}
        <aside className="rounded-xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900 lg:col-span-1">
          <p className="px-2 pb-2 text-xs font-semibold uppercase tracking-wider text-slate-500">Sessions</p>
          {threads.length === 0 ? (
            <p className="px-2 py-4 text-xs text-slate-500">No conversations yet. Send a message to start.</p>
          ) : (
            <ul className="space-y-1">
              {threads.map((t) => (
                <li key={t.id} className="flex items-center justify-between gap-1">
                  <button
                    type="button"
                    onClick={() => setActiveThreadId(t.id)}
                    className={`flex-1 truncate rounded-lg px-2.5 py-2 text-left text-xs font-medium transition ${
                      activeThreadId === t.id
                        ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                        : "text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
                    }`}
                  >
                    {t.title}
                  </button>
                  <button
                    type="button"
                    onClick={() => deleteThreadMutation.mutate(t.id)}
                    aria-label={`Delete session ${t.title}`}
                    className="rounded p-1 text-slate-400 hover:text-rose-600"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </li>
              ))}
            </ul>
          )}
        </aside>

        {/* Chat Area */}
        <section className="flex flex-col rounded-xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900 lg:col-span-3 min-h-[520px]">
          <div className="flex flex-wrap gap-1.5 border-b border-slate-100 p-3 dark:border-slate-800">
            {QUICK_PROMPTS.map((q) => (
              <button
                key={q}
                type="button"
                onClick={() => sendMessageMutation.mutate({ text: q, mode: "TEXT" })}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-300"
              >
                <Sparkles className="h-3 w-3 text-amber-500" />
                {q}
              </button>
            ))}
          </div>

          <div className="flex-1 space-y-4 overflow-y-auto p-4">
            {messages.length === 0 && (
              <div className="py-12 text-center text-sm text-slate-500">
                <Bot className="mx-auto h-8 w-8 text-slate-400" />
                <p className="mt-2 font-medium text-slate-700 dark:text-slate-300">
                  Ask anything across your Projects, Tasks, Knowledge Hub, Finance, and Reminders.
                </p>
                <p className="mt-1 text-xs">
                  All answers cite LifeOS records, and all write actions require explicit confirmation.
                </p>
              </div>
            )}

            {messages.map((m) => (
              <div
                key={m.id}
                className={`flex flex-col ${m.role === "USER" ? "items-end" : "items-start"}`}
              >
                <div
                  className={`max-w-2xl rounded-2xl px-4 py-3 text-sm ${
                    m.role === "USER"
                      ? "bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900"
                      : "border border-slate-200 bg-slate-50 text-slate-900 dark:border-slate-800 dark:bg-slate-950 dark:text-slate-100"
                  }`}
                >
                  <p className="whitespace-pre-wrap">{m.content}</p>

                  {m.sources.length > 0 && (
                    <div className="mt-3 flex flex-wrap gap-1.5 border-t border-slate-200/70 pt-2 dark:border-slate-800">
                      {m.sources.map((s) => (
                        <Link
                          key={`${s.entityType}-${s.id}`}
                          to={s.route}
                          className="rounded-md bg-white px-2 py-0.5 text-[11px] font-medium text-sky-700 shadow-sm hover:underline dark:bg-slate-900 dark:text-sky-400"
                        >
                          [{s.entityType}] {s.title}
                        </Link>
                      ))}
                    </div>
                  )}

                  {m.proposals.map((p) => (
                    <div
                      key={p.id}
                      className="mt-3 rounded-xl border border-slate-200 bg-white p-3 text-xs dark:border-slate-700 dark:bg-slate-900"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold">{p.summary}</span>
                        <span
                          className={`inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-[10px] font-semibold ${
                            p.status === "AUTO_EXECUTED" || p.status === "APPROVED"
                              ? "bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300"
                              : "bg-slate-100 dark:bg-slate-800"
                          }`}
                        >
                          {p.status === "AUTO_EXECUTED" && <Zap className="h-3 w-3" />}
                          {p.status}
                        </span>
                      </div>
                      {p.status === "PENDING" && (
                        <div className="mt-2.5 flex gap-2">
                          <button
                            type="button"
                            onClick={() => approveMutation.mutate(p.id)}
                            disabled={approveMutation.isPending}
                            className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-3 py-1 font-medium text-white hover:bg-emerald-700"
                          >
                            <CheckCircle2 className="h-3.5 w-3.5" />
                            Approve & Execute
                          </button>
                          <button
                            type="button"
                            onClick={() => rejectMutation.mutate(p.id)}
                            className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1 font-medium dark:border-slate-700"
                          >
                            <XCircle className="h-3.5 w-3.5" />
                            Reject
                          </button>
                        </div>
                      )}
                      {(p.status === "APPROVED" || p.status === "AUTO_EXECUTED") && p.createdRoute && (
                        <Link to={p.createdRoute} className="mt-2 inline-block font-medium text-emerald-700 underline dark:text-emerald-400">
                          Open created {p.createdEntityType?.toLowerCase()} →
                        </Link>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>

          {voiceNotice && (
            <div className="mx-4 mb-2 rounded-lg border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs text-amber-800">
              {voiceNotice}
            </div>
          )}

          <form onSubmit={handleSubmit} className="flex items-center gap-2 border-t border-slate-200 p-3 dark:border-slate-800">
            <button
              type="button"
              onClick={toggleVoiceInput}
              title={listening ? "Stop voice input" : "Start voice input"}
              aria-label={listening ? "Stop voice input" : "Start voice input"}
              className={`rounded-lg border p-2 transition ${
                listening
                  ? "border-rose-500 bg-rose-50 text-rose-600"
                  : "border-slate-200 text-slate-600 hover:bg-slate-100 dark:border-slate-700 dark:text-slate-300"
              }`}
            >
              {listening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
            </button>
            <input
              type="text"
              value={inputText}
              onChange={(e) => {
                setInputText(e.target.value);
                if (inputMode !== "TEXT") setInputMode("TEXT");
              }}
              placeholder="Ask LifeOS or propose an action (e.g. 'Create task: ...')"
              aria-label="Assistant message"
              className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm dark:border-slate-700 dark:bg-slate-950"
            />
            <button
              type="submit"
              disabled={sendMessageMutation.isPending}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white disabled:opacity-60 dark:bg-slate-100 dark:text-slate-900"
            >
              <Send className="h-3.5 w-3.5" />
              {sendMessageMutation.isPending ? "Sending…" : "Send"}
            </button>
          </form>
        </section>
      </div>
    </div>
  );
}
