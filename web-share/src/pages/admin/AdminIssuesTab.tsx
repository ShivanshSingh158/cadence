import { motion, useReducedMotion } from 'motion/react';
import {
  CheckCircle2,
  ChevronRight,
  Clock,
  FilterX,
  Search,
  Smartphone,
  X,
} from 'lucide-react';
import { SpotlightCard } from '../../components/ui/SpotlightCard';
import {
  CATEGORY_LABELS,
  categoryLabel,
  relativeTime,
  severityMeta,
  statusMeta,
  type BuildFilter,
  type DiagnosticIssue,
  type IssueStatus,
} from './adminTypes';

interface AdminIssuesTabProps {
  issues: DiagnosticIssue[];
  loading: boolean;
  selectedFp: string;
  statusFilter: IssueStatus | 'all';
  buildFilter: BuildFilter;
  categoryFilter: string;
  severityFilter: string;
  sortMode: 'recent' | 'count';
  searchQuery: string;
  onStatusChange: (next: IssueStatus | 'all') => void;
  onBuildChange: (next: BuildFilter) => void;
  onCategoryChange: (next: string) => void;
  onSeverityChange: (next: string) => void;
  onSortChange: (next: 'recent' | 'count') => void;
  onSearchChange: (next: string) => void;
  onClearFilters: () => void;
  onSelectIssue: (fp: string) => void;
}

const STATUS_TABS: { id: IssueStatus | 'all'; label: string }[] = [
  { id: 'open', label: 'Open' },
  { id: 'investigating', label: 'Looking into it' },
  { id: 'fixed', label: 'Solved' },
  { id: 'ignored', label: 'Ignored' },
  { id: 'all', label: 'All' },
];

const BUILD_PILLS: { id: BuildFilter; label: string }[] = [
  { id: 'all', label: 'All builds' },
  { id: 'release', label: 'Release' },
  { id: 'debug', label: 'Debug' },
];

const CATEGORY_OPTIONS = Object.keys(CATEGORY_LABELS).filter((k) => k !== 'NONE');

export function AdminIssuesTab({
  issues,
  loading,
  selectedFp,
  statusFilter,
  buildFilter,
  categoryFilter,
  severityFilter,
  sortMode,
  searchQuery,
  onStatusChange,
  onBuildChange,
  onCategoryChange,
  onSeverityChange,
  onSortChange,
  onSearchChange,
  onClearFilters,
  onSelectIssue,
}: AdminIssuesTabProps) {
  const prefersReduced = useReducedMotion();
  const hasFilters =
    buildFilter !== 'all' ||
    categoryFilter !== 'ALL' ||
    severityFilter !== 'ALL' ||
    searchQuery.trim().length > 0;

  return (
    <div className="space-y-4">
      {/* Status Tabs + Build Filter Row */}
      <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
        <div
          className="flex flex-wrap items-center gap-1 rounded-2xl border border-[rgba(196,181,253,0.1)] bg-[#111018] p-1"
          role="tablist"
          aria-label="Filter by status"
        >
          {STATUS_TABS.map((t) => {
            const active = statusFilter === t.id;
            return (
              <button
                key={t.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => onStatusChange(t.id)}
                className={`relative rounded-xl px-3 py-1.5 text-[13px] font-semibold transition-colors ${
                  active ? 'text-[#051109]' : 'text-[#b3b3b3] hover:text-white'
                }`}
              >
                {active && (
                  <motion.span
                    layoutId="admin-status-pill"
                    transition={
                      prefersReduced
                        ? { duration: 0 }
                        : { type: 'spring', stiffness: 420, damping: 34 }
                    }
                    className="absolute inset-0 rounded-xl bg-[#1ed760]"
                  />
                )}
                <span className="relative z-10">{t.label}</span>
              </button>
            );
          })}
        </div>

        {/* All builds / Release / Debug toggle */}
        <div
          className="inline-flex w-fit items-center gap-1 rounded-full border border-[rgba(196,181,253,0.12)] bg-[#111018] p-1"
          role="group"
          aria-label="Filter by build type"
        >
          {BUILD_PILLS.map((bp) => {
            const active = buildFilter === bp.id;
            return (
              <button
                key={bp.id}
                type="button"
                onClick={() => onBuildChange(bp.id)}
                className={`relative rounded-full px-3 py-1.5 text-[12.5px] font-semibold transition-colors ${
                  active ? 'text-white' : 'text-[#9ca3af] hover:text-white'
                }`}
              >
                {active && (
                  <motion.span
                    layoutId="admin-build-pill"
                    transition={
                      prefersReduced
                        ? { duration: 0 }
                        : { type: 'spring', stiffness: 420, damping: 34 }
                    }
                    className="absolute inset-0 rounded-full bg-[rgba(168,85,247,0.34)] ring-1 ring-[rgba(192,132,252,0.45)]"
                  />
                )}
                <span className="relative z-10">{bp.label}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Filter & Search Bar */}
      <div className="flex flex-wrap items-center gap-2.5">
        <div className="relative min-w-[210px] flex-1">
          <Search
            size={15}
            className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-[#9b94ab]"
            aria-hidden="true"
          />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Search bug titles…"
            className="min-h-[42px] w-full rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#111018] py-2 pr-9 pl-10 text-[13.5px] text-white placeholder-[#7d768e] transition-colors focus:border-[rgba(192,132,252,0.48)]"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => onSearchChange('')}
              aria-label="Clear search"
              className="absolute top-1/2 right-2.5 -translate-y-1/2 rounded-full p-1 text-[#9ca3af] hover:bg-white/10 hover:text-white"
            >
              <X size={13} aria-hidden="true" />
            </button>
          )}
        </div>

        <select
          value={categoryFilter}
          onChange={(e) => onCategoryChange(e.target.value)}
          aria-label="Filter by problem type"
          className="min-h-[42px] rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#111018] px-3 text-[13px] font-medium text-[#e5e2ee] transition-colors hover:border-[rgba(196,181,253,0.24)]"
        >
          <option value="ALL">All problem types</option>
          {CATEGORY_OPTIONS.map((key) => (
            <option key={key} value={key}>
              {CATEGORY_LABELS[key]}
            </option>
          ))}
        </select>

        <select
          value={severityFilter}
          onChange={(e) => onSeverityChange(e.target.value)}
          aria-label="Filter by severity"
          className="min-h-[42px] rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#111018] px-3 text-[13px] font-medium text-[#e5e2ee] transition-colors hover:border-[rgba(196,181,253,0.24)]"
        >
          <option value="ALL">All levels</option>
          <option value="FATAL">Crashes only</option>
          <option value="ERROR">Errors only</option>
          <option value="WARN">Warnings only</option>
        </select>

        <select
          value={sortMode}
          onChange={(e) => onSortChange(e.target.value as 'recent' | 'count')}
          aria-label="Sort issues"
          className="min-h-[42px] rounded-xl border border-[rgba(196,181,253,0.12)] bg-[#111018] px-3 text-[13px] font-medium text-[#e5e2ee] transition-colors hover:border-[rgba(196,181,253,0.24)]"
        >
          <option value="recent">Newest first</option>
          <option value="count">Most frequent</option>
        </select>

        {hasFilters && (
          <button
            type="button"
            onClick={onClearFilters}
            className="inline-flex min-h-[42px] items-center gap-1.5 rounded-xl border border-[rgba(192,132,252,0.24)] bg-[rgba(168,85,247,0.1)] px-3.5 text-[13px] font-semibold text-[#d8b4fe] transition-colors hover:bg-[rgba(168,85,247,0.18)]"
          >
            <FilterX size={14} aria-hidden="true" />
            <span>Reset</span>
          </button>
        )}
      </div>

      {/* Issue List / Skeletons / Empty State */}
      {loading ? (
        <div className="space-y-2.5">
          {[0, 1, 2, 3].map((i) => (
            <div
              key={i}
              className="rounded-2xl border border-[rgba(196,181,253,0.08)] bg-[#111018] p-4"
            >
              <div className="flex items-center justify-between gap-3">
                <div className="admin-shimmer h-5 w-2/3 rounded-md" />
                <div className="admin-shimmer h-6 w-20 rounded-full" />
              </div>
              <div className="mt-3 flex gap-2">
                <div className="admin-shimmer h-5 w-24 rounded-full" />
                <div className="admin-shimmer h-5 w-20 rounded-full" />
                <div className="admin-shimmer h-5 w-16 rounded-full" />
              </div>
            </div>
          ))}
        </div>
      ) : issues.length === 0 ? (
        <motion.div
          initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          className="flex flex-col items-center justify-center rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/90 px-6 py-16 text-center"
        >
          <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-[rgba(30,215,96,0.12)] text-[#1ed760]">
            <CheckCircle2 size={28} strokeWidth={2} aria-hidden="true" />
          </div>
          <h3 className="text-[19px] font-bold tracking-[-0.02em] text-white">
            {hasFilters ? 'No matching reports' : 'All clear right now'}
          </h3>
          <p className="mt-1.5 max-w-[400px] text-[14.5px] leading-[1.55] text-[#9b94ab]">
            {hasFilters
              ? 'Try clearing one of your filters or switching to All builds.'
              : 'Automatic reports from v1.4.31+ will show up right here the moment any phone hits a crash or error.'}
          </p>
          {hasFilters && (
            <button
              type="button"
              onClick={onClearFilters}
              className="mt-5 inline-flex min-h-[40px] items-center gap-2 rounded-full bg-[#1ed760] px-5 text-[13.5px] font-bold text-[#051109] transition-transform hover:brightness-105 active:scale-[0.97]"
            >
              Clear filters
            </button>
          )}
        </motion.div>
      ) : (
        <div className="space-y-2.5">
          {issues.map((issue, idx) => {
            const sev = severityMeta(issue.severity);
            const st = statusMeta(issue.status);
            const isSelected = issue.fingerprint === selectedFp;
            const isDebug = String(issue.build_type || '').toLowerCase() === 'debug';

            return (
              <motion.div
                key={issue.fingerprint}
                layout
                initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 12 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{
                  duration: prefersReduced ? 0 : 0.28,
                  delay: prefersReduced ? 0 : Math.min(idx * 0.03, 0.24),
                  ease: [0.22, 1, 0.36, 1],
                }}
              >
                <SpotlightCard
                  spotlightColor={
                    issue.severity === 'FATAL'
                      ? 'rgba(255,92,108,0.16)'
                      : 'rgba(168,85,247,0.16)'
                  }
                  className={`rounded-2xl border transition-all ${
                    isSelected
                      ? 'border-[#1ed760] bg-[#171521] shadow-[0_12px_36px_rgba(30,215,96,0.14)]'
                      : 'border-[rgba(196,181,253,0.11)] bg-[#111018]/92 hover:border-[rgba(192,132,252,0.34)] hover:bg-[#171521]/90'
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => onSelectIssue(issue.fingerprint)}
                    className="flex w-full items-center gap-3 p-4 text-left sm:gap-4"
                  >
                    {/* Severity indicator dot */}
                    <span
                      className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl"
                      style={{ backgroundColor: sev.bg }}
                      title={sev.label}
                    >
                      <span
                        className={`h-2.5 w-2.5 rounded-full ${
                          issue.severity === 'FATAL' ? 'live-pulse' : ''
                        }`}
                        style={{ backgroundColor: sev.color }}
                      />
                    </span>

                    {/* Main content */}
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="truncate text-[14.5px] font-bold text-white sm:text-[15px]">
                          {issue.title}
                        </span>
                        {issue.regression_count ? (
                          <span className="rounded-md border border-[rgba(255,92,108,0.4)] bg-[rgba(255,92,108,0.16)] px-1.5 py-0.5 text-[10px] font-bold text-[#ff9aa4]">
                            REGRESSED
                          </span>
                        ) : null}
                        {isDebug && (
                          <span className="font-mono-code rounded-md border border-[rgba(192,132,252,0.35)] bg-[rgba(168,85,247,0.16)] px-1.5 py-0.5 text-[10px] font-semibold text-[#e9d5ff]">
                            DEBUG
                          </span>
                        )}
                      </div>

                      <div className="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-[12.5px] text-[#a6a0b6]">
                        <span style={{ color: sev.color }} className="font-semibold">
                          {sev.label}
                        </span>
                        <span>{categoryLabel(issue.category)}</span>
                        <span className="inline-flex items-center gap-1">
                          <Smartphone size={12} aria-hidden="true" />
                          {issue.affected_installs}{' '}
                          {issue.affected_installs === 1 ? 'phone' : 'phones'}
                        </span>
                        <span className="font-mono-code text-[12px]">
                          {issue.version_name
                            ? `v${issue.version_name} · Build ${issue.last_version_code}`
                            : `Build ${issue.last_version_code}`}
                        </span>
                        <span className="inline-flex items-center gap-1">
                          <Clock size={12} aria-hidden="true" />
                          {relativeTime(issue.last_seen_at)}
                        </span>
                      </div>
                    </div>

                    {/* Right badges */}
                    <div className="flex shrink-0 items-center gap-2.5">
                      <div className="hidden flex-col items-end gap-1 sm:flex">
                        <span
                          className="rounded-full px-2.5 py-0.5 text-[11.5px] font-semibold"
                          style={{ color: st.color, backgroundColor: st.bg }}
                        >
                          {st.label}
                        </span>
                        <span className="font-mono-code text-[11.5px] text-[#b3b3b3]">
                          Happened {issue.occurrence_count}×
                        </span>
                      </div>
                      <ChevronRight
                        size={17}
                        className={`transition-transform ${
                          isSelected ? 'translate-x-0.5 text-[#1ed760]' : 'text-[#6e6880]'
                        }`}
                        aria-hidden="true"
                      />
                    </div>
                  </button>
                </SpotlightCard>
              </motion.div>
            );
          })}
        </div>
      )}
    </div>
  );
}
