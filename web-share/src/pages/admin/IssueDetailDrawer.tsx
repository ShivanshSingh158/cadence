import { useEffect, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import {
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Cpu,
  MessageSquareText,
  Music2,
  Save,
  Trash2,
  Wifi,
  X,
} from 'lucide-react';
import { AnimatedCopyButton } from '../../components/ui/AnimatedCopyButton';
import {
  buildAiFixPrompt,
  categoryLabel,
  kindLabel,
  networkLabel,
  relativeTime,
  severityMeta,
  statusMeta,
  type DiagnosticIssue,
  type DiagnosticReportRow,
  type IssueStatus,
} from './adminTypes';

interface IssueDetailDrawerProps {
  open: boolean;
  loading: boolean;
  issue: DiagnosticIssue | null;
  reports: DiagnosticReportRow[];
  sampleIndex: number;
  savingStatus: boolean;
  savingNote: boolean;
  onSampleIndexChange: (next: number) => void;
  onClose: () => void;
  onUpdateStatus: (status: IssueStatus) => void;
  onSaveNote: (note: string) => void;
  onRequestDelete: () => void;
  onAnnounce: (msg: string) => void;
}

export function IssueDetailDrawer({
  open,
  loading,
  issue,
  reports,
  sampleIndex,
  savingStatus,
  savingNote,
  onSampleIndexChange,
  onClose,
  onUpdateStatus,
  onSaveNote,
  onRequestDelete,
  onAnnounce,
}: IssueDetailDrawerProps) {
  const prefersReduced = useReducedMotion();
  const [notes, setNotes] = useState('');
  const [stackExpanded, setStackExpanded] = useState(true);
  const [errorsOnlyCrumbs, setErrorsOnlyCrumbs] = useState(false);

  useEffect(() => {
    setNotes(issue?.notes || '');
  }, [issue?.fingerprint, issue?.notes]);

  const safeIndex = reports.length ? Math.min(sampleIndex, reports.length - 1) : 0;
  const activeReport = reports[safeIndex];
  const p = activeReport?.payload_json || {};
  const err = p.error || {};
  const dev = p.device || {};
  const net = p.network || {};
  const pb = p.playback || {};
  const allCrumbs = p.breadcrumbs || [];
  const visibleCrumbs = errorsOnlyCrumbs
    ? allCrumbs.filter((c) => c.level === 'E' || c.level === 'W')
    : allCrumbs;

  const sev = severityMeta(issue?.severity);
  const st = statusMeta(issue?.status);

  const stackText = [
    `${err.class || ''}${err.message ? `: ${err.message}` : ''}`,
    ...(err.causeChain || []).map((c) => `Caused by: ${c}`),
    ...(err.topFrames || []).length ? ['', ...(err.topFrames || [])] : [],
  ]
    .filter((line, i, arr) => !(line === '' && arr[i - 1] === ''))
    .join('\n')
    .trim();

  return (
    <AnimatePresence>
      {open && (
        <div
          className="fixed inset-0 z-[120] flex justify-end"
          role="dialog"
          aria-modal="true"
          aria-label="Issue details"
        >
          {/* Dimmed backdrop */}
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: prefersReduced ? 0 : 0.2 }}
            onClick={onClose}
            className="absolute inset-0 bg-[#050408]/72 backdrop-blur-sm"
          />

          {/* Slide-over glass panel (desktop right / mobile bottom sheet) */}
          <motion.aside
            initial={
              prefersReduced
                ? { opacity: 1 }
                : { x: '100%', opacity: 0.9 }
            }
            animate={{ x: 0, opacity: 1 }}
            exit={prefersReduced ? { opacity: 0 } : { x: '100%', opacity: 0.9 }}
            transition={
              prefersReduced
                ? { duration: 0 }
                : { type: 'spring', stiffness: 330, damping: 34 }
            }
            className="relative z-10 flex h-full w-full max-w-[620px] flex-col overflow-hidden border-l border-[rgba(196,181,253,0.16)] bg-[#0e0c15] shadow-[-24px_0_72px_rgba(0,0,0,0.68)]"
          >

            {/* Sticky Drawer Header */}
            <div className="relative z-10 flex items-start justify-between gap-3 border-b border-[rgba(196,181,253,0.1)] px-5 py-4">
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span
                    className="rounded-full px-2.5 py-0.5 text-[11.5px] font-bold"
                    style={{ color: sev.color, backgroundColor: sev.bg }}
                  >
                    {sev.label}
                  </span>
                  <span
                    className="rounded-full px-2.5 py-0.5 text-[11.5px] font-semibold"
                    style={{ color: st.color, backgroundColor: st.bg }}
                  >
                    {st.label}
                  </span>
                  {issue?.regression_count ? (
                    <span className="rounded-full border border-[rgba(255,92,108,0.4)] bg-[rgba(255,92,108,0.16)] px-2.5 py-0.5 text-[11.5px] font-bold text-[#ff9aa4]">
                      Regressed ×{issue.regression_count}
                    </span>
                  ) : null}
                  {p.suppressedCount ? (
                    <span className="font-mono-code rounded-full bg-white/[0.08] px-2 py-0.5 text-[11px] font-semibold text-[#d4d0e0]">
                      +{p.suppressedCount} suppressed
                    </span>
                  ) : null}
                  {activeReport?.build_type === 'debug' && (
                    <span className="font-mono-code rounded-md border border-[rgba(192,132,252,0.35)] bg-[rgba(168,85,247,0.16)] px-1.5 py-0.5 text-[10px] font-semibold text-[#e9d5ff]">
                      DEBUG
                    </span>
                  )}
                </div>
                <h2 className="mt-2 break-words text-[18px] font-extrabold leading-[1.25] tracking-[-0.02em] text-white sm:text-[20px]">
                  {issue?.title || 'Loading report…'}
                </h2>
                {issue && (
                  <p className="mt-1 text-[12.5px] text-[#9b94ab]">
                    {categoryLabel(issue.category)} · Happened{' '}
                    <span className="font-semibold text-[#e5e2ee]">
                      {issue.occurrence_count}×
                    </span>{' '}
                    on{' '}
                    <span className="font-semibold text-[#e5e2ee]">
                      {issue.affected_installs}{' '}
                      {issue.affected_installs === 1 ? 'phone' : 'phones'}
                    </span>{' '}
                    · Last seen {relativeTime(issue.last_seen_at)}
                  </p>
                )}
              </div>

              <button
                type="button"
                onClick={onClose}
                aria-label="Close details (Esc)"
                title="Close (Esc)"
                className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full border border-[rgba(196,181,253,0.14)] bg-[#171521] text-[#b3b3b3] transition-colors hover:border-[rgba(196,181,253,0.32)] hover:text-white"
              >
                <X size={16} aria-hidden="true" />
              </button>
            </div>

            {/* Scrollable Body */}
            <div className="relative z-10 flex-1 space-y-5 overflow-y-auto px-5 py-5">
              {loading || !issue ? (
                <div className="space-y-4">
                  <div className="admin-shimmer h-12 rounded-xl" />
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                    <div className="admin-shimmer h-28 rounded-xl" />
                    <div className="admin-shimmer h-28 rounded-xl" />
                    <div className="admin-shimmer h-28 rounded-xl" />
                  </div>
                  <div className="admin-shimmer h-40 rounded-xl" />
                </div>
              ) : (
                <>
                  {/* Quick Action Row */}
                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      disabled={savingStatus || issue.status === 'investigating'}
                      onClick={() => onUpdateStatus('investigating')}
                      className="min-h-[36px] rounded-full border border-[rgba(255,176,32,0.32)] bg-[rgba(255,176,32,0.09)] px-3.5 text-[12.5px] font-semibold text-[#ffb020] transition-colors hover:bg-[rgba(255,176,32,0.18)] disabled:opacity-45"
                    >
                      Looking into it
                    </button>
                    <button
                      type="button"
                      disabled={savingStatus || issue.status === 'fixed'}
                      onClick={() => onUpdateStatus('fixed')}
                      className="inline-flex min-h-[36px] items-center gap-1.5 rounded-full bg-[#1ed760] px-4 text-[12.5px] font-bold text-[#051109] transition-all hover:brightness-105 active:scale-[0.97] disabled:opacity-50"
                    >
                      <Check size={14} strokeWidth={2.5} aria-hidden="true" />
                      <span>Mark solved</span>
                    </button>
                    <button
                      type="button"
                      disabled={savingStatus || issue.status === 'ignored'}
                      onClick={() => onUpdateStatus('ignored')}
                      className="min-h-[36px] rounded-full border border-[rgba(196,181,253,0.16)] bg-[#171521] px-3.5 text-[12.5px] font-semibold text-[#b3b3b3] transition-colors hover:text-white disabled:opacity-45"
                    >
                      Ignore for now
                    </button>
                    <div className="flex-1" />
                    <AnimatedCopyButton
                      value={buildAiFixPrompt(issue, activeReport)}
                      label="Copy for AI fix"
                      copiedLabel="Copied!"
                      announceLabel="AI fix prompt"
                      onAnnounce={onAnnounce}
                      className="min-h-[36px] border-[rgba(192,132,252,0.32)] bg-[rgba(168,85,247,0.12)]"
                    />
                  </div>

                  {/* Sample Device Switcher */}
                  {reports.length > 1 && (
                    <div className="flex items-center justify-between gap-3 rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#14121e] px-3.5 py-2.5">
                      <span className="text-[12.5px] font-medium text-[#b3b3b3]">
                        Phone sample{' '}
                        <span className="font-mono-code font-bold text-white">
                          {safeIndex + 1} of {reports.length}
                        </span>{' '}
                        · {kindLabel(activeReport?.kind)} ·{' '}
                        {relativeTime(activeReport?.created_at)}
                      </span>
                      <div className="flex items-center gap-1.5">
                        <button
                          type="button"
                          disabled={safeIndex <= 0}
                          onClick={() => onSampleIndexChange(safeIndex - 1)}
                          aria-label="Previous phone sample"
                          className="flex h-10 w-10 items-center justify-center rounded-lg border border-[rgba(196,181,253,0.14)] bg-[#1d1a29] text-white transition-colors hover:border-[#1ed760] disabled:opacity-35"
                        >
                          <ChevronLeft size={16} aria-hidden="true" />
                        </button>
                        <button
                          type="button"
                          disabled={safeIndex >= reports.length - 1}
                          onClick={() => onSampleIndexChange(safeIndex + 1)}
                          aria-label="Next phone sample"
                          className="flex h-10 w-10 items-center justify-center rounded-lg border border-[rgba(196,181,253,0.14)] bg-[#1d1a29] text-white transition-colors hover:border-[#1ed760] disabled:opacity-35"
                        >
                          <ChevronRight size={16} aria-hidden="true" />
                        </button>
                      </div>
                    </div>
                  )}

                  {/* Animated Sample Snapshot Cards */}
                  <AnimatePresence mode="wait">
                    <motion.div
                      key={activeReport?.id || 'empty'}
                      initial={prefersReduced ? { opacity: 1 } : { opacity: 0, x: 10 }}
                      animate={{ opacity: 1, x: 0 }}
                      exit={prefersReduced ? { opacity: 0 } : { opacity: 0, x: -10 }}
                      transition={{ duration: prefersReduced ? 0 : 0.18, ease: [0.22, 1, 0.36, 1] }}
                      className="space-y-4"
                    >
                      {/* User note if present */}
                      {(activeReport?.user_note || p.userNote) && (
                        <div className="rounded-xl border border-[rgba(30,215,96,0.28)] bg-[rgba(30,215,96,0.08)] p-3.5">
                          <div className="flex items-center gap-1.5 text-[12px] font-bold text-[#1ed760]">
                            <MessageSquareText size={14} aria-hidden="true" />
                            <span>What the user wrote</span>
                          </div>
                          <p className="mt-1 text-[13.5px] leading-[1.5] text-white">
                            “{activeReport?.user_note || p.userNote}”
                          </p>
                        </div>
                      )}

                      {/* 3 Info Cards */}
                      <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                        <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] p-3.5">
                          <div className="flex items-center gap-1.5 text-[12px] font-semibold text-[#c084fc]">
                            <Cpu size={14} aria-hidden="true" />
                            <span>Phone &amp; App</span>
                          </div>
                          <p className="mt-2 text-[13.5px] font-bold text-white">
                            {dev.manufacturer || activeReport?.manufacturer || 'Unknown'}{' '}
                            {dev.model || activeReport?.model || ''}
                          </p>
                          <p className="mt-0.5 text-[12px] text-[#9b94ab]">
                            Android {dev.androidRelease || '?'} (SDK{' '}
                            {dev.sdkInt ?? activeReport?.sdk_int ?? '?'})
                          </p>
                          <p className="font-mono-code mt-2 text-[11.5px] text-[#d4d0e0]">
                            v{activeReport?.version_name || issue.version_name || '?'} (
                            {activeReport?.version_code || issue.last_version_code})
                            {activeReport?.abi ? ` · ${activeReport.abi}` : ''}
                          </p>
                          {(dev.freeRamMb != null || dev.freeDiskMb != null) && (
                            <p className="font-mono-code mt-1 text-[11px] text-[#9b94ab]">
                              RAM {dev.freeRamMb ?? '?'}MB · Disk {dev.freeDiskMb ?? '?'}MB
                            </p>
                          )}
                        </div>

                        <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] p-3.5">
                          <div className="flex items-center gap-1.5 text-[12px] font-semibold text-[#1ed760]">
                            <Wifi size={14} aria-hidden="true" />
                            <span>Internet</span>
                          </div>
                          <p className="mt-2 text-[13.5px] font-bold text-white">
                            {networkLabel(net.transport || activeReport?.network_transport)}
                          </p>
                          <p className="mt-0.5 text-[12px] text-[#9b94ab]">
                            Connection check:{' '}
                            <span
                              className={
                                (net.validated ?? activeReport?.network_validated)
                                  ? 'font-semibold text-[#1ed760]'
                                  : 'font-semibold text-[#ffb020]'
                              }
                            >
                              {(net.validated ?? activeReport?.network_validated)
                                ? 'Working'
                                : 'Unverified'}
                            </span>
                          </p>
                          <p className="font-mono-code mt-2 text-[11.5px] text-[#d4d0e0]">
                            IP {net.ipVersion || 'AUTO'} · Proxy {net.proxyEnabled ? 'On' : 'Off'}
                          </p>
                          {net.lastHttpStatus ? (
                            <p className="font-mono-code mt-1 truncate text-[11px] text-[#9b94ab]">
                              HTTP {net.lastHttpStatus} {net.lastProbeHost || ''}
                            </p>
                          ) : null}
                        </div>

                        <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] p-3.5">
                          <div className="flex items-center gap-1.5 text-[12px] font-semibold text-[#d8b4fe]">
                            <Music2 size={14} aria-hidden="true" />
                            <span>Playback</span>
                          </div>
                          <p className="mt-2 text-[13.5px] font-bold text-white">
                            {pb.ytSignedIn ? 'YouTube signed in' : 'Guest / signed out'}
                          </p>
                          <p className="mt-0.5 text-[12px] text-[#9b94ab]">
                            Plan: {pb.ytPremium || 'Unknown'}
                          </p>
                          <p className="font-mono-code mt-2 text-[11.5px] text-[#d4d0e0]">
                            Engine: {pb.engine || 'unknown'}
                          </p>
                          <p className="font-mono-code mt-1 truncate text-[11px] text-[#9b94ab]">
                            Cipher: {pb.lastCipherHash || 'none'}
                          </p>
                        </div>
                      </div>

                      {/* Stream Trace & Cooldowns (if captured) */}
                      {(pb.streamTrace || pb.cooldowns) && (
                        <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] p-3.5">
                          <div className="flex flex-wrap items-center justify-between gap-2 text-[12px] font-bold text-[#c084fc]">
                            <span>Playback resolution trace</span>
                            {pb.streamTrace && (
                              <span className="font-mono-code text-[11px] font-semibold text-[#1ed760]">
                                {pb.streamTrace.activeSource || 'idle'} · {pb.streamTrace.cacheState || '?'} · {pb.streamTrace.elapsedMs ?? 0}ms
                              </span>
                            )}
                          </div>
                          {pb.streamTrace && (
                            <p className="font-mono-code mt-1.5 text-[11px] text-[#d4d0e0]">
                              {pb.streamTrace.mimeType || 'no mime'} · {pb.streamTrace.bitrate ?? 0}bps · itag={pb.streamTrace.itag ?? 0}
                              {pb.streamTrace.failedQjsHash && pb.streamTrace.failedQjsHash !== 'none'
                                ? ` · failedQjs=${pb.streamTrace.failedQjsHash}`
                                : ''}
                            </p>
                          )}
                          {pb.streamTrace?.fallbackChain?.length ? (
                            <div className="mt-2 flex flex-wrap gap-1.5">
                              {pb.streamTrace.fallbackChain.map((step, i) => (
                                <span
                                  key={`${step}-${i}`}
                                  className="font-mono-code rounded-md bg-white/[0.06] px-2 py-0.5 text-[11px] text-[#e5e2ee]"
                                >
                                  {step}
                                </span>
                              ))}
                            </div>
                          ) : null}
                          {pb.cooldowns && (
                            <div className="mt-2 flex flex-wrap gap-1.5 text-[10.5px]">
                              {[
                                ['Saavn', pb.cooldowns.saavnSec],
                                ['Piped', pb.cooldowns.pipedSec],
                                ['QuickJS', pb.cooldowns.quickJsSec],
                                ['AddonRL', pb.cooldowns.addonRlSec],
                                ['Stall', pb.cooldowns.addonStallSec],
                              ].map(([label, val]) => (
                                <span
                                  key={String(label)}
                                  className={`font-mono-code rounded-full px-2 py-0.5 ${
                                    Number(val) > 0
                                      ? 'bg-[rgba(255,176,32,0.16)] text-[#ffb020]'
                                      : 'bg-white/[0.04] text-[#8d869f]'
                                  }`}
                                >
                                  {label}: {Number(val) || 0}s
                                </span>
                              ))}
                            </div>
                          )}
                        </div>
                      )}

                      {/* Android Process Exit Info (ANR / Native / LMK) */}
                      {p.exitInfo && (
                        <div className="rounded-xl border border-[rgba(255,92,108,0.28)] bg-[rgba(255,92,108,0.07)] p-3.5">
                          <div className="flex items-center justify-between gap-2 text-[12px] font-bold text-[#ff9aa4]">
                            <span>Process exit info · {p.exitInfo.reason}</span>
                            <span className="font-mono-code text-[11px]">
                              imp={p.exitInfo.importance ?? '?'} · PSS {p.exitInfo.pssMb ?? '?'}MB
                            </span>
                          </div>
                          {p.exitInfo.description && (
                            <p className="mt-1 text-[12px] text-[#e5e2ee]">{p.exitInfo.description}</p>
                          )}
                          {p.exitInfo.traceSnippet && (
                            <pre className="font-mono-code mt-2 max-h-[160px] overflow-auto rounded-lg bg-[#09080e] p-2.5 text-[10.5px] leading-[1.5] whitespace-pre-wrap text-[#e5e2ee]">
                              {p.exitInfo.traceSnippet}
                            </pre>
                          )}
                        </div>
                      )}

                      {/* Error & Stack Trace */}
                      <div className="overflow-hidden rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#09080e]">
                        <div className="flex items-center justify-between gap-2 border-b border-[rgba(196,181,253,0.08)] px-3.5 py-2.5">
                          <button
                            type="button"
                            onClick={() => setStackExpanded((v) => !v)}
                            className="flex items-center gap-1.5 text-[13px] font-bold text-white"
                          >
                            {stackExpanded ? (
                              <ChevronUp size={15} className="text-[#c084fc]" aria-hidden="true" />
                            ) : (
                              <ChevronDown size={15} className="text-[#c084fc]" aria-hidden="true" />
                            )}
                            <span>Technical error details</span>
                          </button>
                          {stackText && (
                            <AnimatedCopyButton
                              value={stackText}
                              label="Copy log"
                              copiedLabel="Copied"
                              announceLabel="Error log"
                              onAnnounce={onAnnounce}
                              className="min-h-[30px] px-3 text-[11.5px]"
                            />
                          )}
                        </div>
                        {stackExpanded && (
                          <pre className="font-mono-code max-h-[260px] overflow-auto px-3.5 py-3 text-[11.5px] leading-[1.6] whitespace-pre-wrap break-words text-[#e5e2ee]">
                            {stackText || 'No stack trace recorded for this report.'}
                          </pre>
                        )}
                      </div>

                      {/* Breadcrumbs Timeline */}
                      <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] p-3.5">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="text-[13px] font-bold text-white">
                            Steps right before it happened ({visibleCrumbs.length})
                          </span>
                          {allCrumbs.length > 0 && (
                            <button
                              type="button"
                              onClick={() => setErrorsOnlyCrumbs((v) => !v)}
                              className={`rounded-full border px-2.5 py-1 text-[11.5px] font-semibold transition-colors ${
                                errorsOnlyCrumbs
                                  ? 'border-[rgba(255,92,108,0.4)] bg-[rgba(255,92,108,0.12)] text-[#ff9aa4]'
                                  : 'border-[rgba(196,181,253,0.14)] text-[#b3b3b3] hover:text-white'
                              }`}
                            >
                              {errorsOnlyCrumbs ? 'Showing warnings/errors' : 'Show errors only'}
                            </button>
                          )}
                        </div>

                        {visibleCrumbs.length === 0 ? (
                          <p className="mt-3 text-[12.5px] text-[#8d869f]">
                            No steps recorded for this sample.
                          </p>
                        ) : (
                          <div className="mt-3 max-h-[230px] space-y-2 overflow-y-auto pr-1">
                            {visibleCrumbs.map((c, idx) => {
                              const dotColor =
                                c.level === 'E'
                                  ? '#ff5c6c'
                                  : c.level === 'W'
                                  ? '#ffb020'
                                  : '#c084fc';
                              return (
                                <div
                                  key={`${c.ts || idx}-${idx}`}
                                  className="flex items-start gap-2.5 border-b border-white/[0.04] pb-2 last:border-0 last:pb-0"
                                >
                                  <span
                                    className="mt-1.5 h-2 w-2 shrink-0 rounded-full"
                                    style={{ backgroundColor: dotColor }}
                                  />
                                  <div className="min-w-0 flex-1">
                                    <div className="flex flex-wrap items-center gap-2 text-[11px]">
                                      <span className="font-mono-code text-[#8d869f]">
                                        {c.ts || '--:--'}
                                      </span>
                                      <span
                                        className="font-mono-code font-semibold"
                                        style={{ color: dotColor }}
                                      >
                                        {c.tag || 'App'}
                                      </span>
                                      {c.httpStatus ? (
                                        <span className="font-mono-code rounded bg-white/[0.06] px-1.5 text-[#d4d0e0]">
                                          HTTP {c.httpStatus}
                                        </span>
                                      ) : null}
                                    </div>
                                    <p className="mt-0.5 break-words text-[12.5px] text-[#e5e2ee]">
                                      {c.msg || ''}
                                    </p>
                                  </div>
                                </div>
                              );
                            })}
                          </div>
                        )}
                      </div>
                    </motion.div>
                  </AnimatePresence>

                  {/* Admin Notes */}
                  <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] p-3.5">
                    <label
                      htmlFor="admin-notes-box"
                      className="block text-[13px] font-bold text-white"
                    >
                      Your private notes
                    </label>
                    <textarea
                      id="admin-notes-box"
                      rows={3}
                      value={notes}
                      onChange={(e) => setNotes(e.target.value)}
                      placeholder="Write a quick reminder, e.g. 'Fixed in v1.4.32' or 'Happens on slow 4G'"
                      className="mt-2 w-full resize-y rounded-xl border border-[rgba(196,181,253,0.14)] bg-[#09080e] p-3 text-[13px] text-white placeholder-[#716b82] transition-colors focus:border-[rgba(30,215,96,0.5)]"
                    />
                    <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <AnimatedCopyButton
                          value={issue.fingerprint}
                          label="Copy Bug ID"
                          copiedLabel="ID copied"
                          announceLabel="Bug ID"
                          onAnnounce={onAnnounce}
                          className="min-h-[34px] text-[12px]"
                        />
                        {stackText && (
                          <AnimatedCopyButton
                            value={`python scripts/retrace_issue.py --version-code ${activeReport?.version_code || issue.last_version_code} --trace-text "${(err.topFrames || []).slice(0, 12).join('\\n')}"`}
                            label="Copy retrace cmd"
                            copiedLabel="Cmd copied"
                            announceLabel="Retrace command"
                            onAnnounce={onAnnounce}
                            className="min-h-[34px] text-[12px]"
                          />
                        )}
                      </div>
                      <button
                        type="button"
                        disabled={savingNote}
                        onClick={() => onSaveNote(notes)}
                        className="inline-flex min-h-[36px] items-center gap-1.5 rounded-full bg-[#221f30] px-4 text-[12.5px] font-semibold text-white transition-colors hover:bg-[#2c283d] disabled:opacity-55"
                      >
                        <Save size={13.5} aria-hidden="true" />
                        <span>{savingNote ? 'Saving…' : 'Save note'}</span>
                      </button>
                    </div>
                  </div>
                </>
              )}
            </div>

            {/* Sticky Footer */}
            {issue && (
              <div className="relative z-10 flex items-center justify-between border-t border-[rgba(196,181,253,0.1)] bg-[#09080e]/80 px-5 py-3">
                <span className="font-mono-code text-[11.5px] text-[#7d768e]">
                  ID: {issue.fingerprint.slice(0, 12)}
                </span>
                <button
                  type="button"
                  onClick={onRequestDelete}
                  className="inline-flex min-h-[36px] items-center gap-1.5 rounded-full border border-[rgba(255,92,108,0.3)] bg-[rgba(255,92,108,0.08)] px-3.5 text-[12.5px] font-semibold text-[#ff9aa4] transition-colors hover:bg-[rgba(255,92,108,0.18)]"
                >
                  <Trash2 size={13.5} aria-hidden="true" />
                  <span>Delete report</span>
                </button>
              </div>
            )}
          </motion.aside>
        </div>
      )}
    </AnimatePresence>
  );
}
