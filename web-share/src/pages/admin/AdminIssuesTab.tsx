import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import {
  Check,
  CheckCircle2,
  ChevronDown,
  FilterX,
  RotateCcw,
  Search,
  Smartphone,
  Trash2,
  X,
} from 'lucide-react';
import { IssueDetailInspector } from './IssueDetailDrawer';
import {
  CATEGORY_LABELS,
  relativeTime,
  severityMeta,
  statusMeta,
  type BulkClearScope,
  type BuildFilter,
  type DiagnosticIssue,
  type DiagnosticReportRow,
  type DiagnosticStatusCounts,
  type IssueStatus,
} from './adminTypes';

interface AdminIssuesTabProps {
  issues: DiagnosticIssue[];
  statusCounts: DiagnosticStatusCounts;
  loading: boolean;
  selectedFp: string;
  checkedIds: Set<string>;
  mobileDetailOpen: boolean;
  statusFilter: IssueStatus | 'all';
  buildFilter: BuildFilter;
  categoryFilter: string;
  severityFilter: string;
  sortMode: 'recent' | 'count';
  searchQuery: string;
  detailLoading: boolean;
  detailIssue: DiagnosticIssue | null;
  detailReports: DiagnosticReportRow[];
  detailTotalReports: number;
  sampleIndex: number;
  savingStatus: boolean;
  savingNote: boolean;
  bulkBusy: boolean;
  onStatusChange: (next: IssueStatus | 'all') => void;
  onBuildChange: (next: BuildFilter) => void;
  onCategoryChange: (next: string) => void;
  onSeverityChange: (next: string) => void;
  onSortChange: (next: 'recent' | 'count') => void;
  onSearchChange: (next: string) => void;
  onClearFilters: () => void;
  onSelectIssue: (fp: string, openMobile?: boolean) => void;
  onPrefetchIssue: (fp: string) => void;
  onToggleChecked: (fp: string, shiftKey: boolean) => void;
  onToggleSelectAllVisible: () => void;
  onClearSelection: () => void;
  onBulkStatus: (status: IssueStatus) => void;
  onRequestBulkDelete: () => void;
  onRequestClearScope: (scope: BulkClearScope) => void;
  onCloseMobileDetail: () => void;
  onSampleIndexChange: (next: number) => void;
  onLoadMoreSamples: () => void;
  onUpdateActiveStatus: (status: IssueStatus) => void;
  onSaveNote: (note: string) => void;
  onRequestDeleteActive: () => void;
  onAnnounce: (msg: string) => void;
}

const STATUS_TABS: { id: IssueStatus | 'all'; label: string }[] = [
  { id: 'open', label: 'Open' },
  { id: 'investigating', label: 'Investigating' },
  { id: 'fixed', label: 'Solved' },
  { id: 'ignored', label: 'Ignored' },
  { id: 'all', label: 'All' },
];

const BUILD_PILLS: { id: BuildFilter; label: string }[] = [
  { id: 'all', label: 'All' },
  { id: 'release', label: 'Release' },
  { id: 'debug', label: 'Debug' },
];

const CATEGORY_OPTIONS = Object.keys(CATEGORY_LABELS).filter((k) => k !== 'NONE');

export function AdminIssuesTab({
  issues,
  statusCounts,
  loading,
  selectedFp,
  checkedIds,
  mobileDetailOpen,
  statusFilter,
  buildFilter,
  categoryFilter,
  severityFilter,
  sortMode,
  searchQuery,
  detailLoading,
  detailIssue,
  detailReports,
  detailTotalReports,
  sampleIndex,
  savingStatus,
  savingNote,
  bulkBusy,
  onStatusChange,
  onBuildChange,
  onCategoryChange,
  onSeverityChange,
  onSortChange,
  onSearchChange,
  onClearFilters,
  onSelectIssue,
  onPrefetchIssue,
  onToggleChecked,
  onToggleSelectAllVisible,
  onClearSelection,
  onBulkStatus,
  onRequestBulkDelete,
  onRequestClearScope,
  onCloseMobileDetail,
  onSampleIndexChange,
  onLoadMoreSamples,
  onUpdateActiveStatus,
  onSaveNote,
  onRequestDeleteActive,
  onAnnounce,
}: AdminIssuesTabProps) {
  const prefersReduced = useReducedMotion();
  const [clearMenuOpen, setClearMenuOpen] = useState(false);
  const clearMenuRef = useRef<HTMLDivElement>(null);
  const selectAllRef = useRef<HTMLInputElement>(null);

  const hasFilters =
    buildFilter !== 'all' ||
    categoryFilter !== 'ALL' ||
    severityFilter !== 'ALL' ||
    searchQuery.trim().length > 0;

  const visibleCheckedCount = issues.filter((it) => checkedIds.has(it.fingerprint)).length;
  const allVisibleChecked = issues.length > 0 && visibleCheckedCount === issues.length;
  const someVisibleChecked = visibleCheckedCount > 0 && !allVisibleChecked;

  useEffect(() => {
    if (selectAllRef.current) {
      selectAllRef.current.indeterminate = someVisibleChecked;
    }
  }, [someVisibleChecked]);

  // Close Clear logs dropdown on outside click
  useEffect(() => {
    if (!clearMenuOpen) return;
    const onDown = (e: MouseEvent) => {
      if (clearMenuRef.current && !clearMenuRef.current.contains(e.target as Node)) {
        setClearMenuOpen(false);
      }
    };
    window.addEventListener('mousedown', onDown);
    return () => window.removeEventListener('mousedown', onDown);
  }, [clearMenuOpen]);

  // Lock body scroll when mobile detail sheet is open
  useEffect(() => {
    if (!mobileDetailOpen) return;
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.body.style.overflow = prev;
    };
  }, [mobileDetailOpen]);

  return (
    <div className="space-y-2.5">
      {/* Unified Compact Toolbar */}
      <div className="flex flex-wrap items-center gap-2 rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#111018] p-2">
        {/* Status pills with counts */}
        <div
          className="flex flex-wrap items-center gap-0.5 rounded-lg bg-[#09080e]/70 p-0.5"
          role="tablist"
          aria-label="Filter by status"
        >
          {STATUS_TABS.map((t) => {
            const active = statusFilter === t.id;
            const count = statusCounts[t.id] ?? 0;
            return (
              <button
                key={t.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => onStatusChange(t.id)}
                className={`relative inline-flex items-center gap-1 rounded-md px-2.5 py-1 text-[12px] font-semibold transition-colors ${
                  active ? 'bg-[#1ed760] text-[#051109]' : 'text-[#b3b3b3] hover:text-white'
                }`}
              >
                <span>{t.label}</span>
                <span
                  className={`font-mono-code text-[10.5px] ${
                    active ? 'text-[#051109]/80' : 'text-[#7d768e]'
                  }`}
                >
                  {count}
                </span>
              </button>
            );
          })}
        </div>

        {/* Build pills */}
        <div
          className="inline-flex items-center gap-0.5 rounded-lg bg-[#09080e]/70 p-0.5"
          role="group"
          aria-label="Build type"
        >
          {BUILD_PILLS.map((bp) => {
            const active = buildFilter === bp.id;
            return (
              <button
                key={bp.id}
                type="button"
                onClick={() => onBuildChange(bp.id)}
                className={`rounded-md px-2 py-1 text-[11.5px] font-semibold transition-colors ${
                  active
                    ? 'bg-[rgba(168,85,247,0.34)] text-white ring-1 ring-[rgba(192,132,252,0.4)]'
                    : 'text-[#9ca3af] hover:text-white'
                }`}
              >
                {bp.label}
              </button>
            );
          })}
        </div>

        {/* Search */}
        <div className="relative min-w-[160px] flex-1">
          <Search
            size={13}
            className="pointer-events-none absolute top-1/2 left-2.5 -translate-y-1/2 text-[#9b94ab]"
            aria-hidden="true"
          />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Filter title, version, type…"
            className="min-h-[32px] w-full rounded-lg border border-[rgba(196,181,253,0.12)] bg-[#09080e] py-1 pr-7 pl-8 text-[12.5px] text-white placeholder-[#7d768e] focus:border-[rgba(192,132,252,0.48)]"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => onSearchChange('')}
              aria-label="Clear search"
              className="absolute top-1/2 right-1.5 -translate-y-1/2 rounded p-0.5 text-[#9ca3af] hover:text-white"
            >
              <X size={12} aria-hidden="true" />
            </button>
          )}
        </div>

        <select
          value={categoryFilter}
          onChange={(e) => onCategoryChange(e.target.value)}
          aria-label="Problem type"
          className="min-h-[32px] rounded-lg border border-[rgba(196,181,253,0.12)] bg-[#09080e] px-2 text-[12px] text-[#e5e2ee]"
        >
          <option value="ALL">All types</option>
          {CATEGORY_OPTIONS.map((key) => (
            <option key={key} value={key}>
              {CATEGORY_LABELS[key]}
            </option>
          ))}
        </select>

        <select
          value={severityFilter}
          onChange={(e) => onSeverityChange(e.target.value)}
          aria-label="Severity"
          className="min-h-[32px] rounded-lg border border-[rgba(196,181,253,0.12)] bg-[#09080e] px-2 text-[12px] text-[#e5e2ee]"
        >
          <option value="ALL">All levels</option>
          <option value="FATAL">Crashes</option>
          <option value="ERROR">Errors</option>
          <option value="WARN">Warnings</option>
        </select>

        <select
          value={sortMode}
          onChange={(e) => onSortChange(e.target.value as 'recent' | 'count')}
          aria-label="Sort order"
          className="min-h-[32px] rounded-lg border border-[rgba(196,181,253,0.12)] bg-[#09080e] px-2 text-[12px] text-[#e5e2ee]"
        >
          <option value="recent">Newest</option>
          <option value="count">Most frequent</option>
        </select>

        {hasFilters && (
          <button
            type="button"
            onClick={onClearFilters}
            title="Reset filters"
            className="inline-flex min-h-[32px] items-center gap-1 rounded-lg border border-[rgba(192,132,252,0.24)] bg-[rgba(168,85,247,0.1)] px-2.5 text-[12px] font-semibold text-[#d8b4fe] hover:bg-[rgba(168,85,247,0.18)]"
          >
            <FilterX size={12.5} aria-hidden="true" />
            <span>Reset</span>
          </button>
        )}

        {/* Clear logs menu */}
        <div className="relative" ref={clearMenuRef}>
          <button
            type="button"
            disabled={bulkBusy || statusCounts.all === 0}
            onClick={() => setClearMenuOpen((v) => !v)}
            className="inline-flex min-h-[32px] items-center gap-1 rounded-lg border border-[rgba(255,92,108,0.28)] bg-[rgba(255,92,108,0.08)] px-2.5 text-[12px] font-semibold text-[#ff9aa4] hover:bg-[rgba(255,92,108,0.16)] disabled:opacity-40"
          >
            <Trash2 size={12.5} aria-hidden="true" />
            <span>Clear logs</span>
            <ChevronDown size={12} aria-hidden="true" />
          </button>

          {clearMenuOpen && (
            <div className="absolute right-0 z-50 mt-1.5 w-[220px] rounded-xl border border-[rgba(196,181,253,0.18)] bg-[#171521] p-1.5 shadow-[0_20px_50px_rgba(0,0,0,0.65)]">
              <button
                type="button"
                disabled={statusCounts.fixed === 0}
                onClick={() => {
                  setClearMenuOpen(false);
                  onRequestClearScope('fixed');
                }}
                className="flex w-full items-center justify-between rounded-lg px-2.5 py-2 text-left text-[12.5px] text-[#e5e2ee] hover:bg-white/[0.06] disabled:opacity-40"
              >
                <span>Clear solved</span>
                <span className="font-mono-code text-[11px] text-[#9b94ab]">
                  {statusCounts.fixed}
                </span>
              </button>
              <button
                type="button"
                disabled={statusCounts.ignored === 0}
                onClick={() => {
                  setClearMenuOpen(false);
                  onRequestClearScope('ignored');
                }}
                className="flex w-full items-center justify-between rounded-lg px-2.5 py-2 text-left text-[12.5px] text-[#e5e2ee] hover:bg-white/[0.06] disabled:opacity-40"
              >
                <span>Clear ignored</span>
                <span className="font-mono-code text-[11px] text-[#9b94ab]">
                  {statusCounts.ignored}
                </span>
              </button>
              <button
                type="button"
                disabled={issues.length === 0}
                onClick={() => {
                  setClearMenuOpen(false);
                  onRequestClearScope('filtered');
                }}
                className="flex w-full items-center justify-between rounded-lg px-2.5 py-2 text-left text-[12.5px] text-[#e5e2ee] hover:bg-white/[0.06] disabled:opacity-40"
              >
                <span>Clear shown</span>
                <span className="font-mono-code text-[11px] text-[#9b94ab]">{issues.length}</span>
              </button>
              <div className="my-1 border-t border-white/[0.08]" />
              <button
                type="button"
                disabled={statusCounts.all === 0}
                onClick={() => {
                  setClearMenuOpen(false);
                  onRequestClearScope('all');
                }}
                className="flex w-full items-center justify-between rounded-lg px-2.5 py-2 text-left text-[12.5px] font-semibold text-[#ff9aa4] hover:bg-[rgba(255,92,108,0.14)] disabled:opacity-40"
              >
                <span>Clear ALL logs…</span>
                <span className="font-mono-code text-[11px]">{statusCounts.all}</span>
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Desktop Split-Pane Inbox */}
      <div className="overflow-hidden rounded-2xl border border-[rgba(196,181,253,0.12)] bg-[#111018] lg:grid lg:h-[calc(100svh-182px)] lg:min-h-[520px] lg:grid-cols-[390px_minmax(0,1fr)] xl:grid-cols-[430px_minmax(0,1fr)]">
        {/* LEFT PANE: Selectable Compact Issue List */}
        <div className="flex min-h-0 flex-col border-[rgba(196,181,253,0.1)] lg:border-r">
          {/* Select-All Header / Contextual Bulk Bar */}
          <div className="flex shrink-0 items-center justify-between gap-2 border-b border-[rgba(196,181,253,0.08)] bg-[#14121e] px-3 py-2">
            {checkedIds.size > 0 ? (
              <div className="flex w-full flex-wrap items-center gap-1.5">
                <input
                  ref={selectAllRef}
                  type="checkbox"
                  checked={allVisibleChecked}
                  onChange={onToggleSelectAllVisible}
                  aria-label="Select all visible issues"
                  className="h-4 w-4 cursor-pointer accent-[#1ed760]"
                />
                <span className="font-mono-code mr-1 text-[11.5px] font-bold text-[#1ed760]">
                  {checkedIds.size} selected
                </span>
                <button
                  type="button"
                  disabled={bulkBusy}
                  onClick={() => onBulkStatus('fixed')}
                  className="inline-flex items-center gap-1 rounded-md bg-[#1ed760] px-2 py-1 text-[11px] font-bold text-[#051109] hover:brightness-105 disabled:opacity-50"
                >
                  <Check size={12} strokeWidth={2.5} aria-hidden="true" />
                  Solve
                </button>
                <button
                  type="button"
                  disabled={bulkBusy}
                  onClick={() => onBulkStatus('ignored')}
                  className="rounded-md bg-white/[0.08] px-2 py-1 text-[11px] font-semibold text-[#e5e2ee] hover:bg-white/[0.14] disabled:opacity-50"
                >
                  Ignore
                </button>
                <button
                  type="button"
                  disabled={bulkBusy}
                  onClick={() => onBulkStatus('open')}
                  title="Reopen selected"
                  className="inline-flex items-center gap-1 rounded-md bg-white/[0.08] px-2 py-1 text-[11px] font-semibold text-[#e5e2ee] hover:bg-white/[0.14] disabled:opacity-50"
                >
                  <RotateCcw size={11} aria-hidden="true" />
                  Reopen
                </button>
                <button
                  type="button"
                  disabled={bulkBusy}
                  onClick={onRequestBulkDelete}
                  className="inline-flex items-center gap-1 rounded-md bg-[rgba(255,92,108,0.16)] px-2 py-1 text-[11px] font-semibold text-[#ff9aa4] hover:bg-[rgba(255,92,108,0.26)] disabled:opacity-50"
                >
                  <Trash2 size={11} aria-hidden="true" />
                  Delete
                </button>
                <button
                  type="button"
                  onClick={onClearSelection}
                  className="ml-auto text-[11px] text-[#9b94ab] hover:text-white"
                >
                  Clear
                </button>
              </div>
            ) : (
              <div className="flex w-full items-center justify-between gap-2 text-[11.5px] text-[#9b94ab]">
                <label className="inline-flex cursor-pointer items-center gap-2">
                  <input
                    ref={selectAllRef}
                    type="checkbox"
                    checked={allVisibleChecked}
                    disabled={issues.length === 0}
                    onChange={onToggleSelectAllVisible}
                    className="h-4 w-4 cursor-pointer accent-[#1ed760]"
                  />
                  <span>
                    {issues.length} {issues.length === 1 ? 'bug' : 'bugs'}
                  </span>
                </label>
                <span className="hidden text-[10.5px] text-[#7d768e] sm:inline">
                  Shift-click range · J/K move · E solve
                </span>
              </div>
            )}
          </div>

          {/* Scrollable List */}
          <div className="flex-1 overflow-y-auto overscroll-contain">
            {loading && issues.length === 0 ? (
              <div className="space-y-1 p-2">
                {[0, 1, 2, 3, 4, 5].map((i) => (
                  <div key={i} className="admin-shimmer h-14 rounded-lg" />
                ))}
              </div>
            ) : issues.length === 0 ? (
              <div className="flex flex-col items-center justify-center px-6 py-16 text-center">
                <div className="mb-3 flex h-11 w-11 items-center justify-center rounded-xl bg-[rgba(30,215,96,0.12)] text-[#1ed760]">
                  <CheckCircle2 size={22} strokeWidth={2} aria-hidden="true" />
                </div>
                <p className="text-[14.5px] font-bold text-white">
                  {hasFilters ? 'No matching reports' : 'Inbox zero'}
                </p>
                <p className="mt-1 text-[12.5px] text-[#9b94ab]">
                  {hasFilters
                    ? 'Try resetting filters or switching status tab.'
                    : 'Nothing waiting here right now.'}
                </p>
                {hasFilters && (
                  <button
                    type="button"
                    onClick={onClearFilters}
                    className="mt-4 rounded-full bg-[#1ed760] px-4 py-1.5 text-[12.5px] font-bold text-[#051109]"
                  >
                    Reset filters
                  </button>
                )}
              </div>
            ) : (
              <ul className="divide-y divide-white/[0.04]" role="listbox" aria-label="Bug reports">
                {issues.map((issue) => {
                  const sev = severityMeta(issue.severity);
                  const st = statusMeta(issue.status);
                  const isSelected = issue.fingerprint === selectedFp;
                  const isChecked = checkedIds.has(issue.fingerprint);
                  const isDebug = String(issue.build_type || '').toLowerCase() === 'debug';

                  return (
                    <li
                      key={issue.fingerprint}
                      onMouseEnter={() => onPrefetchIssue(issue.fingerprint)}
                      className={`group relative flex items-center gap-2.5 px-3 py-2.5 transition-colors ${
                        isSelected
                          ? 'bg-[#191626]'
                          : isChecked
                          ? 'bg-[rgba(30,215,96,0.06)] hover:bg-[#171522]'
                          : 'hover:bg-[#161420]'
                      }`}
                    >
                      {isSelected && (
                        <span
                          className="absolute inset-y-0 left-0 w-[3px] bg-[#1ed760]"
                          aria-hidden="true"
                        />
                      )}

                      <input
                        type="checkbox"
                        checked={isChecked}
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleChecked(issue.fingerprint, e.shiftKey);
                        }}
                        onChange={() => {}}
                        aria-label={`Select ${issue.title}`}
                        className="h-4 w-4 shrink-0 cursor-pointer accent-[#1ed760]"
                      />

                      <button
                        type="button"
                        onClick={() => onSelectIssue(issue.fingerprint, true)}
                        className="flex min-w-0 flex-1 items-center gap-2.5 text-left"
                      >
                        <span
                          className={`h-2 w-2 shrink-0 rounded-full ${
                            issue.severity === 'FATAL' ? 'live-pulse' : ''
                          }`}
                          style={{ backgroundColor: sev.color }}
                          title={sev.label}
                        />

                        <div className="min-w-0 flex-1">
                          <div className="flex items-center gap-1.5">
                            <span
                              className={`truncate text-[13px] font-semibold ${
                                isSelected ? 'text-white' : 'text-[#eae6f5]'
                              }`}
                            >
                              {issue.title}
                            </span>
                            {issue.regression_count ? (
                              <span className="shrink-0 rounded bg-[rgba(255,92,108,0.18)] px-1 text-[9.5px] font-bold text-[#ff9aa4]">
                                REG
                              </span>
                            ) : null}
                            {isDebug && (
                              <span className="font-mono-code shrink-0 rounded bg-[rgba(168,85,247,0.2)] px-1 text-[9.5px] font-semibold text-[#e9d5ff]">
                                DBG
                              </span>
                            )}
                          </div>

                          <div className="mt-0.5 flex items-center gap-2 text-[11px] text-[#9b94ab]">
                            <span className="inline-flex items-center gap-0.5">
                              <Smartphone size={10.5} aria-hidden="true" />
                              {issue.affected_installs}
                            </span>
                            <span className="font-mono-code">
                              {issue.version_name
                                ? `v${issue.version_name}`
                                : `#${issue.last_version_code}`}
                            </span>
                            <span className="font-mono-code text-[#c5bfd4]">
                              {issue.occurrence_count}×
                            </span>
                            <span>{relativeTime(issue.last_seen_at)}</span>
                          </div>
                        </div>

                        <span
                          className="shrink-0 rounded-full px-1.5 py-0.5 text-[10px] font-semibold"
                          style={{ color: st.color, backgroundColor: st.bg }}
                        >
                          {statusFilter === 'all' ? st.label : sev.label}
                        </span>
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>
        </div>

        {/* RIGHT PANE: Always-Visible Live Inspector (Desktop) */}
        <div className="hidden min-h-0 flex-col lg:flex">
          <IssueDetailInspector
            loading={detailLoading}
            issue={detailIssue}
            reports={detailReports}
            totalReports={detailTotalReports}
            sampleIndex={sampleIndex}
            savingStatus={savingStatus}
            savingNote={savingNote}
            canLoadMoreSamples={detailTotalReports > detailReports.length && detailReports.length < 30}
            onLoadMoreSamples={onLoadMoreSamples}
            onSampleIndexChange={onSampleIndexChange}
            onUpdateStatus={onUpdateActiveStatus}
            onSaveNote={onSaveNote}
            onRequestDelete={onRequestDeleteActive}
            onAnnounce={onAnnounce}
          />
        </div>
      </div>

      {/* MOBILE (<1024px) Full-Screen Inspector Overlay */}
      <AnimatePresence>
        {mobileDetailOpen && (selectedFp || detailIssue) && (
          <div
            className="fixed inset-0 z-[140] flex lg:hidden"
            role="dialog"
            aria-modal="true"
            aria-label="Issue details"
          >
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: prefersReduced ? 0 : 0.16 }}
              onClick={onCloseMobileDetail}
              className="absolute inset-0 bg-[#050408]/80 backdrop-blur-sm"
            />
            <motion.div
              initial={prefersReduced ? { opacity: 1 } : { y: '100%' }}
              animate={{ y: 0 }}
              exit={prefersReduced ? { opacity: 0 } : { y: '100%' }}
              transition={
                prefersReduced
                  ? { duration: 0 }
                  : { type: 'spring', stiffness: 360, damping: 36 }
              }
              className="relative z-10 mt-10 flex w-full flex-col overflow-hidden rounded-t-2xl border-t border-[rgba(196,181,253,0.18)] bg-[#0e0c15]"
            >
              <IssueDetailInspector
                loading={detailLoading}
                issue={detailIssue}
                reports={detailReports}
                totalReports={detailTotalReports}
                sampleIndex={sampleIndex}
                savingStatus={savingStatus}
                savingNote={savingNote}
                canLoadMoreSamples={detailTotalReports > detailReports.length && detailReports.length < 30}
                onLoadMoreSamples={onLoadMoreSamples}
                onSampleIndexChange={onSampleIndexChange}
                onCloseMobile={onCloseMobileDetail}
                onUpdateStatus={onUpdateActiveStatus}
                onSaveNote={onSaveNote}
                onRequestDelete={onRequestDeleteActive}
                onAnnounce={onAnnounce}
              />
            </motion.div>
          </div>
        )}
      </AnimatePresence>
    </div>
  );
}
