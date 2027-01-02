import { useEffect, useState } from 'react';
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

interface IssueDetailInspectorProps {
  loading: boolean;
  issue: DiagnosticIssue | null;
  reports: DiagnosticReportRow[];
  totalReports?: number;
  sampleIndex: number;
  savingStatus: boolean;
  savingNote: boolean;
  canLoadMoreSamples?: boolean;
  onLoadMoreSamples?: () => void;
  onSampleIndexChange: (next: number) => void;
  onCloseMobile?: () => void;
  onUpdateStatus: (status: IssueStatus) => void;
  onSaveNote: (note: string) => void;
  onRequestDelete: () => void;
  onAnnounce: (msg: string) => void;
}

const DEFAULT_VISIBLE_CRUMBS = 15;

export function IssueDetailInspector({
  loading,
  issue,
  reports,
  totalReports,
  sampleIndex,
  savingStatus,
  savingNote,
  canLoadMoreSamples,
  onLoadMoreSamples,
  onSampleIndexChange,
  onCloseMobile,
  onUpdateStatus,
  onSaveNote,
  onRequestDelete,
  onAnnounce,
}: IssueDetailInspectorProps) {
  const [notes, setNotes] = useState('');
  const [notesOpen, setNotesOpen] = useState(false);
  const [stackExpanded, setStackExpanded] = useState(true);
  const [errorsOnlyCrumbs, setErrorsOnlyCrumbs] = useState(false);
  const [showAllCrumbs, setShowAllCrumbs] = useState(false);

  useEffect(() => {
    setNotes(issue?.notes || '');
    setNotesOpen(Boolean(issue?.notes));
    setShowAllCrumbs(false);
  }, [issue?.fingerprint, issue?.notes]);

  if (!issue && !loading) {
    return (
      <div className="flex h-full min-h-[320px] flex-col items-center justify-center p-8 text-center">
        <p className="text-[15px] font-bold text-white">Pick a bug to inspect</p>
        <p className="mt-1 max-w-[300px] text-[13px] text-[#9b94ab]">
          Use <kbd className="font-mono-code rounded bg-white/[0.08] px-1.5 py-0.5 text-[11px] text-white">J</kbd> /{' '}
          <kbd className="font-mono-code rounded bg-white/[0.08] px-1.5 py-0.5 text-[11px] text-white">K</kbd> to step through issues,{' '}
          <kbd className="font-mono-code rounded bg-white/[0.08] px-1.5 py-0.5 text-[11px] text-white">E</kbd> to solve,{' '}
          <kbd className="font-mono-code rounded bg-white/[0.08] px-1.5 py-0.5 text-[11px] text-white">I</kbd> to ignore.
        </p>
      </div>
    );
  }

  const safeIndex = reports.length ? Math.min(sampleIndex, reports.length - 1) : 0;
  const activeReport = reports[safeIndex];
  const p = activeReport?.payload_json || {};
  const err = p.error || {};
  const dev = p.device || {};
  const net = p.network || {};
  const pb = p.playback || {};
  const allCrumbs = p.breadcrumbs || [];
  const filteredCrumbs = errorsOnlyCrumbs
    ? allCrumbs.filter((c) => c.level === 'E' || c.level === 'W')
    : allCrumbs;
  const visibleCrumbs = showAllCrumbs
    ? filteredCrumbs
    : filteredCrumbs.slice(0, DEFAULT_VISIBLE_CRUMBS);
  const hiddenCrumbCount = Math.max(0, filteredCrumbs.length - visibleCrumbs.length);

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

  // Smart auto-hide empty/zero playback telemetry
  const stTrace = pb.streamTrace;
  const hasMeaningfulTrace = Boolean(
    stTrace &&
      ((stTrace.activeSource && stTrace.activeSource !== 'idle') ||
        (stTrace.bitrate ?? 0) > 0 ||
        (stTrace.elapsedMs ?? 0) > 0 ||
        (stTrace.itag ?? 0) > 0 ||
        (stTrace.mimeType && stTrace.mimeType !== 'no mime') ||
        (stTrace.failedQjsHash && stTrace.failedQjsHash !== 'none') ||
        (stTrace.fallbackChain && stTrace.fallbackChain.length > 0))
  );
  const activeCooldowns = pb.cooldowns
    ? (
        [
          ['Saavn', pb.cooldowns.saavnSec],
          ['Piped', pb.cooldowns.pipedSec],
          ['QuickJS', pb.cooldowns.quickJsSec],
          ['AddonRL', pb.cooldowns.addonRlSec],
          ['Stall', pb.cooldowns.addonStallSec],
        ] as [string, number | undefined][]
      ).filter(([, val]) => Number(val) > 0)
    : [];

  const totalCount = totalReports ?? reports.length;
  const showDeviceName = `${dev.manufacturer || activeReport?.manufacturer || 'Unknown'} ${dev.model || activeReport?.model || ''}`.trim();
  const ramGb = dev.freeRamMb != null ? `${(dev.freeRamMb / 1024).toFixed(1)} GB` : null;
  const diskGb = dev.freeDiskMb != null ? `${Math.round(dev.freeDiskMb / 1024)} GB` : null;
  const netValid = net.validated ?? activeReport?.network_validated;
  const showCipher = pb.lastCipherHash && pb.lastCipherHash !== 'none';
  const showPlan = pb.ytPremium && String(pb.ytPremium).toUpperCase() !== 'UNKNOWN';

  return (
    <div className="flex h-full min-h-0 flex-col bg-[#0e0c15]">
      {/* Compact Sticky Header */}
      <div className="shrink-0 border-b border-[rgba(196,181,253,0.1)] bg-[#111018]/90 px-4 py-3 sm:px-5">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-1.5">
              <span
                className="rounded-full px-2 py-0.5 text-[11px] font-bold"
                style={{ color: sev.color, backgroundColor: sev.bg }}
              >
                {sev.label}
              </span>
              <span
                className="rounded-full px-2 py-0.5 text-[11px] font-semibold"
                style={{ color: st.color, backgroundColor: st.bg }}
              >
                {st.label}
              </span>
              {issue?.regression_count ? (
                <span className="rounded-full border border-[rgba(255,92,108,0.4)] bg-[rgba(255,92,108,0.16)] px-2 py-0.5 text-[10.5px] font-bold text-[#ff9aa4]">
                  Regressed ×{issue.regression_count}
                </span>
              ) : null}
              {p.suppressedCount ? (
                <span className="font-mono-code rounded-full bg-white/[0.08] px-2 py-0.5 text-[10.5px] text-[#d4d0e0]">
                  +{p.suppressedCount} suppressed
                </span>
              ) : null}
              {(issue?.build_type === 'debug' || activeReport?.build_type === 'debug') && (
                <span className="font-mono-code rounded bg-[rgba(168,85,247,0.2)] px-1.5 py-0.5 text-[10px] font-semibold text-[#e9d5ff]">
                  DEBUG
                </span>
              )}
              {issue && (
                <span className="text-[11.5px] text-[#9b94ab]">
                  · {categoryLabel(issue.category)} · {issue.occurrence_count}× on{' '}
                  {issue.affected_installs} {issue.affected_installs === 1 ? 'phone' : 'phones'} ·{' '}
                  {relativeTime(issue.last_seen_at)}
                </span>
              )}
            </div>
            <h2 className="mt-1.5 break-words text-[16px] font-extrabold leading-[1.25] tracking-[-0.015em] text-white sm:text-[18px]">
              {issue?.title || 'Loading report…'}
            </h2>
          </div>

          {onCloseMobile && (
            <button
              type="button"
              onClick={onCloseMobile}
              aria-label="Close details"
              className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full border border-[rgba(196,181,253,0.16)] bg-[#171521] text-[#b3b3b3] hover:text-white lg:hidden"
            >
              <X size={15} aria-hidden="true" />
            </button>
          )}
        </div>

        {/* Action Row */}
        {issue && (
          <div className="mt-2.5 flex flex-wrap items-center gap-1.5">
            <button
              type="button"
              disabled={savingStatus || issue.status === 'fixed'}
              onClick={() => onUpdateStatus('fixed')}
              title="Mark solved & advance (E)"
              className="inline-flex min-h-[32px] items-center gap-1.5 rounded-full bg-[#1ed760] px-3.5 text-[12px] font-bold text-[#051109] transition-all hover:brightness-105 active:scale-[0.97] disabled:opacity-45"
            >
              <Check size={13} strokeWidth={2.6} aria-hidden="true" />
              <span>Solve</span>
            </button>
            <button
              type="button"
              disabled={savingStatus || issue.status === 'investigating'}
              onClick={() => onUpdateStatus('investigating')}
              className="min-h-[32px] rounded-full border border-[rgba(255,176,32,0.3)] bg-[rgba(255,176,32,0.08)] px-3 text-[12px] font-semibold text-[#ffb020] hover:bg-[rgba(255,176,32,0.16)] disabled:opacity-45"
            >
              Investigate
            </button>
            <button
              type="button"
              disabled={savingStatus || issue.status === 'ignored'}
              onClick={() => onUpdateStatus('ignored')}
              title="Ignore & advance (I)"
              className="min-h-[32px] rounded-full border border-[rgba(196,181,253,0.16)] bg-[#171521] px-3 text-[12px] font-semibold text-[#b3b3b3] hover:text-white disabled:opacity-45"
            >
              Ignore
            </button>
            <AnimatedCopyButton
              value={buildAiFixPrompt(issue, activeReport)}
              label="Copy for AI fix"
              copiedLabel="Copied!"
              announceLabel="AI fix prompt"
              onAnnounce={onAnnounce}
              className="min-h-[32px] border-[rgba(192,132,252,0.3)] bg-[rgba(168,85,247,0.12)] px-3 text-[12px]"
            />

            <div className="flex-1" />

            <button
              type="button"
              onClick={onRequestDelete}
              title="Delete this issue (Del)"
              aria-label="Delete report"
              className="inline-flex min-h-[32px] items-center gap-1 rounded-full border border-[rgba(255,92,108,0.28)] bg-[rgba(255,92,108,0.08)] px-2.5 text-[12px] font-semibold text-[#ff9aa4] hover:bg-[rgba(255,92,108,0.18)]"
            >
              <Trash2 size={13} aria-hidden="true" />
              <span className="hidden sm:inline">Delete</span>
            </button>
          </div>
        )}
      </div>

      {/* Single Smooth Native Scroll Container — NO nested vertical scroll traps */}
      <div className="flex-1 space-y-4 overflow-y-auto overscroll-contain px-4 py-4 sm:px-5">
        {loading && !reports.length ? (
          <div className="space-y-3">
            <div className="admin-shimmer h-16 rounded-xl" />
            <div className="admin-shimmer h-40 rounded-xl" />
            <div className="admin-shimmer h-28 rounded-xl" />
          </div>
        ) : issue ? (
          <>
            {/* Sample Switcher (compact, only if >1 sample) */}
            {(reports.length > 1 || totalCount > reports.length) && (
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-[rgba(196,181,253,0.1)] bg-[#14121e] px-3 py-1.5 text-[12px]">
                <span className="text-[#b3b3b3]">
                  Sample{' '}
                  <strong className="font-mono-code text-white">
                    {safeIndex + 1} / {reports.length}
                  </strong>
                  {totalCount > reports.length ? ` (${totalCount} total)` : ''} ·{' '}
                  {kindLabel(activeReport?.kind)} · {relativeTime(activeReport?.created_at)}
                </span>
                <div className="flex items-center gap-1.5">
                  {canLoadMoreSamples && onLoadMoreSamples && (
                    <button
                      type="button"
                      onClick={onLoadMoreSamples}
                      className="rounded-md bg-white/[0.06] px-2 py-1 text-[11px] font-semibold text-[#d8b4fe] hover:bg-white/[0.12]"
                    >
                      Load older
                    </button>
                  )}
                  <button
                    type="button"
                    disabled={safeIndex <= 0}
                    onClick={() => onSampleIndexChange(safeIndex - 1)}
                    aria-label="Previous sample"
                    className="flex h-7 w-7 items-center justify-center rounded-md border border-[rgba(196,181,253,0.14)] bg-[#1d1a29] text-white hover:border-[#1ed760] disabled:opacity-30"
                  >
                    <ChevronLeft size={14} aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    disabled={safeIndex >= reports.length - 1}
                    onClick={() => onSampleIndexChange(safeIndex + 1)}
                    aria-label="Next sample"
                    className="flex h-7 w-7 items-center justify-center rounded-md border border-[rgba(196,181,253,0.14)] bg-[#1d1a29] text-white hover:border-[#1ed760] disabled:opacity-30"
                  >
                    <ChevronRight size={14} aria-hidden="true" />
                  </button>
                </div>
              </div>
            )}

            {/* User Note */}
            {(activeReport?.user_note || p.userNote) && (
              <div className="rounded-xl border border-[rgba(30,215,96,0.28)] bg-[rgba(30,215,96,0.08)] px-3.5 py-2.5">
                <div className="flex items-center gap-1.5 text-[11.5px] font-bold text-[#1ed760]">
                  <MessageSquareText size={13} aria-hidden="true" />
                  <span>User note</span>
                </div>
                <p className="mt-1 text-[13px] text-white">
                  “{activeReport?.user_note || p.userNote}”
                </p>
              </div>
            )}

            {/* Compact 3-column Metadata Strip */}
            <div className="grid grid-cols-1 gap-2 rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] p-3 text-[12px] sm:grid-cols-3 sm:divide-x sm:divide-white/[0.06]">
              <div className="sm:pr-3">
                <div className="flex items-center gap-1 text-[11px] font-semibold text-[#c084fc]">
                  <Cpu size={12} aria-hidden="true" />
                  <span>Device &amp; App</span>
                </div>
                <p className="mt-1 truncate font-semibold text-white">{showDeviceName}</p>
                <p className="font-mono-code text-[11px] text-[#9b94ab]">
                  Android {dev.androidRelease || '?'} (SDK {dev.sdkInt ?? activeReport?.sdk_int ?? '?'})
                </p>
                <p className="font-mono-code text-[11px] text-[#d4d0e0]">
                  v{activeReport?.version_name || issue.version_name || '?'} ({activeReport?.version_code || issue.last_version_code})
                  {ramGb ? ` · ${ramGb} RAM` : ''}
                  {diskGb ? ` · ${diskGb}` : ''}
                </p>
              </div>

              <div className="pt-2 sm:px-3 sm:pt-0">
                <div className="flex items-center gap-1 text-[11px] font-semibold text-[#1ed760]">
                  <Wifi size={12} aria-hidden="true" />
                  <span>Network</span>
                </div>
                <p className="mt-1 font-semibold text-white">
                  {networkLabel(net.transport || activeReport?.network_transport)}
                  <span
                    className={`ml-1.5 text-[11px] font-semibold ${
                      netValid ? 'text-[#1ed760]' : 'text-[#ffb020]'
                    }`}
                  >
                    · {netValid ? 'Working' : 'Unverified'}
                  </span>
                </p>
                <p className="font-mono-code text-[11px] text-[#9b94ab]">
                  IP {net.ipVersion || 'AUTO'} · Proxy {net.proxyEnabled ? 'On' : 'Off'}
                </p>
                {net.lastHttpStatus ? (
                  <p className="font-mono-code truncate text-[11px] text-[#d4d0e0]">
                    HTTP {net.lastHttpStatus} {net.lastProbeHost || ''}
                  </p>
                ) : null}
              </div>

              <div className="pt-2 sm:pl-3 sm:pt-0">
                <div className="flex items-center gap-1 text-[11px] font-semibold text-[#d8b4fe]">
                  <Music2 size={12} aria-hidden="true" />
                  <span>Playback</span>
                </div>
                <p className="mt-1 font-semibold text-white">
                  {pb.ytSignedIn ? 'YouTube signed in' : 'Guest / signed out'}
                </p>
                <p className="font-mono-code text-[11px] text-[#9b94ab]">
                  Engine: {pb.engine || 'unknown'}
                  {showPlan ? ` · ${pb.ytPremium}` : ''}
                </p>
                {showCipher && (
                  <p className="font-mono-code truncate text-[11px] text-[#9b94ab]">
                    Cipher: {pb.lastCipherHash}
                  </p>
                )}
              </div>
            </div>

            {/* Playback Trace & Cooldowns — ONLY shown when real non-zero data exists */}
            {(hasMeaningfulTrace || activeCooldowns.length > 0) && (
              <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] px-3.5 py-2.5 text-[11.5px]">
                <div className="flex flex-wrap items-center justify-between gap-2 font-semibold text-[#c084fc]">
                  <span>Playback resolution trace</span>
                  {hasMeaningfulTrace && stTrace && (
                    <span className="font-mono-code text-[#1ed760]">
                      {stTrace.activeSource || '—'} · {stTrace.cacheState || '?'} · {stTrace.elapsedMs ?? 0}ms
                    </span>
                  )}
                </div>
                {hasMeaningfulTrace && stTrace && (
                  <p className="font-mono-code mt-1 text-[#d4d0e0]">
                    {stTrace.mimeType || 'no mime'} · {stTrace.bitrate ?? 0}bps · itag={stTrace.itag ?? 0}
                    {stTrace.failedQjsHash && stTrace.failedQjsHash !== 'none'
                      ? ` · failedQjs=${stTrace.failedQjsHash}`
                      : ''}
                  </p>
                )}
                {stTrace?.fallbackChain?.length ? (
                  <div className="mt-1.5 flex flex-wrap gap-1.5">
                    {stTrace.fallbackChain.map((step, i) => (
                      <span
                        key={`${step}-${i}`}
                        className="font-mono-code rounded bg-white/[0.06] px-1.5 py-0.5 text-[10.5px] text-[#e5e2ee]"
                      >
                        {step}
                      </span>
                    ))}
                  </div>
                ) : null}
                {activeCooldowns.length > 0 && (
                  <div className="mt-2 flex flex-wrap gap-1.5">
                    {activeCooldowns.map(([label, val]) => (
                      <span
                        key={label}
                        className="font-mono-code rounded-full bg-[rgba(255,176,32,0.16)] px-2 py-0.5 text-[10.5px] text-[#ffb020]"
                      >
                        {label}: {Number(val)}s
                      </span>
                    ))}
                  </div>
                )}
              </div>
            )}

            {/* Android Process Exit Info (ANR / Native / LMK) */}
            {p.exitInfo && (
              <div className="rounded-xl border border-[rgba(255,92,108,0.28)] bg-[rgba(255,92,108,0.07)] p-3">
                <div className="flex items-center justify-between gap-2 text-[12px] font-bold text-[#ff9aa4]">
                  <span>Process exit · {p.exitInfo.reason}</span>
                  <span className="font-mono-code text-[11px]">
                    imp={p.exitInfo.importance ?? '?'} · PSS {p.exitInfo.pssMb ?? '?'}MB
                  </span>
                </div>
                {p.exitInfo.description && (
                  <p className="mt-1 text-[12px] text-[#e5e2ee]">{p.exitInfo.description}</p>
                )}
                {p.exitInfo.traceSnippet && (
                  <pre className="font-mono-code mt-2 overflow-x-auto rounded-lg bg-[#09080e] p-2.5 text-[11px] leading-[1.5] whitespace-pre-wrap text-[#e5e2ee]">
                    {p.exitInfo.traceSnippet}
                  </pre>
                )}
              </div>
            )}

            {/* Full Readable Stack Trace (NO inner vertical scrollbar trap!) */}
            <div className="overflow-hidden rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#09080e]">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[rgba(196,181,253,0.08)] px-3.5 py-2">
                <button
                  type="button"
                  onClick={() => setStackExpanded((v) => !v)}
                  className="flex items-center gap-1.5 text-[12.5px] font-bold text-white"
                >
                  {stackExpanded ? (
                    <ChevronUp size={14} className="text-[#c084fc]" aria-hidden="true" />
                  ) : (
                    <ChevronDown size={14} className="text-[#c084fc]" aria-hidden="true" />
                  )}
                  <span>Stack trace &amp; error</span>
                </button>
                <div className="flex items-center gap-1.5">
                  {stackText && (
                    <>
                      <AnimatedCopyButton
                        value={`python scripts/retrace_issue.py --version-code ${activeReport?.version_code || issue.last_version_code} --trace-text "${(err.topFrames || []).slice(0, 12).join('\\n')}"`}
                        label="Retrace cmd"
                        copiedLabel="Copied"
                        announceLabel="Retrace command"
                        onAnnounce={onAnnounce}
                        className="min-h-[28px] px-2.5 text-[11px]"
                      />
                      <AnimatedCopyButton
                        value={stackText}
                        label="Copy log"
                        copiedLabel="Copied"
                        announceLabel="Error log"
                        onAnnounce={onAnnounce}
                        className="min-h-[28px] px-2.5 text-[11px]"
                      />
                    </>
                  )}
                </div>
              </div>
              {stackExpanded && (
                <pre className="font-mono-code overflow-x-auto px-3.5 py-3 text-[11.5px] leading-[1.6] whitespace-pre-wrap break-words text-[#e5e2ee]">
                  {stackText || 'No stack trace recorded for this report.'}
                </pre>
              )}
            </div>

            {/* Inline Breadcrumbs (NO inner scrollbar trap!) */}
            <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] px-3.5 py-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-[12.5px] font-bold text-white">
                  Recent steps ({filteredCrumbs.length})
                </span>
                {allCrumbs.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setErrorsOnlyCrumbs((v) => !v)}
                    className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold transition-colors ${
                      errorsOnlyCrumbs
                        ? 'border-[rgba(255,92,108,0.4)] bg-[rgba(255,92,108,0.12)] text-[#ff9aa4]'
                        : 'border-[rgba(196,181,253,0.14)] text-[#b3b3b3] hover:text-white'
                    }`}
                  >
                    {errorsOnlyCrumbs ? 'Warnings/errors' : 'Errors only'}
                  </button>
                )}
              </div>

              {visibleCrumbs.length === 0 ? (
                <p className="mt-2 text-[12px] text-[#8d869f]">No steps recorded.</p>
              ) : (
                <div className="mt-2.5 space-y-1.5">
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
                        className="flex items-start gap-2 border-b border-white/[0.04] pb-1.5 text-[12px] last:border-0 last:pb-0"
                      >
                        <span
                          className="mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full"
                          style={{ backgroundColor: dotColor }}
                        />
                        <div className="min-w-0 flex-1">
                          <span className="font-mono-code mr-2 text-[11px] text-[#8d869f]">
                            {c.ts || '--:--'}
                          </span>
                          <span
                            className="font-mono-code mr-2 text-[11px] font-semibold"
                            style={{ color: dotColor }}
                          >
                            {c.tag || 'App'}
                          </span>
                          {c.httpStatus ? (
                            <span className="font-mono-code mr-2 rounded bg-white/[0.06] px-1 text-[10.5px] text-[#d4d0e0]">
                              HTTP {c.httpStatus}
                            </span>
                          ) : null}
                          <span className="break-words text-[#e5e2ee]">{c.msg || ''}</span>
                        </div>
                      </div>
                    );
                  })}

                  {hiddenCrumbCount > 0 && (
                    <button
                      type="button"
                      onClick={() => setShowAllCrumbs(true)}
                      className="mt-2 w-full rounded-lg border border-[rgba(196,181,253,0.12)] bg-white/[0.03] py-1.5 text-[11.5px] font-semibold text-[#d8b4fe] hover:bg-white/[0.07]"
                    >
                      Show {hiddenCrumbCount} more steps
                    </button>
                  )}
                </div>
              )}
            </div>

            {/* Collapsible Private Notes + Bug ID */}
            <div className="rounded-xl border border-[rgba(196,181,253,0.1)] bg-[#14121e] px-3.5 py-2.5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <button
                  type="button"
                  onClick={() => setNotesOpen((v) => !v)}
                  className="inline-flex items-center gap-1.5 text-[12px] font-semibold text-[#e5e2ee]"
                >
                  {notesOpen ? <ChevronUp size={13} /> : <ChevronDown size={13} />}
                  <span>Private note{issue.notes ? ' •' : ''}</span>
                </button>
                <div className="flex items-center gap-2">
                  <span className="font-mono-code text-[11px] text-[#7d768e]">
                    ID: {issue.fingerprint.slice(0, 12)}
                  </span>
                  <AnimatedCopyButton
                    value={issue.fingerprint}
                    label="Copy ID"
                    copiedLabel="Copied"
                    announceLabel="Bug ID"
                    onAnnounce={onAnnounce}
                    className="min-h-[26px] px-2 text-[11px]"
                  />
                </div>
              </div>
              {notesOpen && (
                <div className="mt-2 space-y-2">
                  <textarea
                    rows={2}
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    placeholder="e.g. 'Fixed in v1.4.44' or 'Kugou schema change'"
                    className="w-full resize-y rounded-lg border border-[rgba(196,181,253,0.14)] bg-[#09080e] p-2.5 text-[12.5px] text-white placeholder-[#716b82] focus:border-[rgba(30,215,96,0.5)]"
                  />
                  <div className="flex justify-end">
                    <button
                      type="button"
                      disabled={savingNote}
                      onClick={() => onSaveNote(notes)}
                      className="inline-flex min-h-[30px] items-center gap-1.5 rounded-full bg-[#221f30] px-3.5 text-[12px] font-semibold text-white hover:bg-[#2c283d] disabled:opacity-55"
                    >
                      <Save size={12.5} aria-hidden="true" />
                      <span>{savingNote ? 'Saving…' : 'Save note'}</span>
                    </button>
                  </div>
                </div>
              )}
            </div>
          </>
        ) : null}
      </div>
    </div>
  );
}
