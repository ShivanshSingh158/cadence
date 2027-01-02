import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import {
  purgeLegacyStoredTokens,
  type ActiveUsersStats,
  type AdminTab,
  type AdminToast,
  type BulkClearScope,
  type BuildFilter,
  type DiagnosticIssue,
  type DiagnosticReportRow,
  type DiagnosticStatusCounts,
  type DiagnosticSummary,
  type IssueStatus,
} from './admin/adminTypes';
import { AdminLoginGate } from './admin/AdminLoginGate';
import { AdminTopBar } from './admin/AdminTopBar';
import { AdminKpiStrip } from './admin/AdminKpiStrip';
import { AdminIssuesTab } from './admin/AdminIssuesTab';
import { AdminInsightsTab } from './admin/AdminInsightsTab';
import { AdminAppStatusTab } from './admin/AdminAppStatusTab';
import { AdminAuditTab } from './admin/AdminAuditTab';
import { AdminToastStack, DeleteConfirmModal } from './admin/AdminOverlays';

interface AdminPageProps {
  onNavigate: (href: string) => void;
  onAnnounce: (msg: string) => void;
}

interface CachedDetail {
  issue: DiagnosticIssue;
  reports: DiagnosticReportRow[];
  totalReports: number;
  fetchedAt: number;
}

interface DeleteModalState {
  open: boolean;
  mode: 'single' | 'bulk' | 'scope';
  scope?: BulkClearScope;
  fingerprints?: string[];
  heading: string;
  title: string;
  description?: string;
  confirmLabel: string;
  requireTypedConfirm?: string;
}

const CACHE_TTL_MS = 60_000;

const EMPTY_COUNTS: DiagnosticStatusCounts = {
  open: 0,
  investigating: 0,
  fixed: 0,
  ignored: 0,
  all: 0,
};

export function AdminPage({ onNavigate, onAnnounce }: AdminPageProps) {
  const prefersReduced = useReducedMotion();
  const [signedIn, setSignedIn] = useState(false);
  const [authChecking, setAuthChecking] = useState(true);
  const [authLoading, setAuthLoading] = useState(false);
  const [authError, setAuthError] = useState('');
  const [shakeKey, setShakeKey] = useState(0);

  const [activeTab, setActiveTab] = useState<AdminTab>('issues');
  const [autoRefresh, setAutoRefresh] = useState(true);
  const [loading, setLoading] = useState(false);
  const [allIssues, setAllIssues] = useState<DiagnosticIssue[]>([]);
  const [activeUsers, setActiveUsers] = useState<ActiveUsersStats | null>(null);
  const [activeUsersLoading, setActiveUsersLoading] = useState(false);

  const [statusFilter, setStatusFilter] = useState<IssueStatus | 'all'>('open');
  const [buildFilter, setBuildFilter] = useState<BuildFilter>('all');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [severityFilter, setSeverityFilter] = useState('ALL');
  const [sortMode, setSortMode] = useState<'recent' | 'count'>('recent');
  const [searchQuery, setSearchQuery] = useState('');

  const [selectedFp, setSelectedFp] = useState('');
  const [mobileDetailOpen, setMobileDetailOpen] = useState(false);
  const [checkedIds, setCheckedIds] = useState<Set<string>>(() => new Set());
  const lastCheckedFpRef = useRef<string>('');

  const reportCacheRef = useRef<Map<string, CachedDetail>>(new Map());
  const prefetchingRef = useRef<Set<string>>(new Set());

  const [detailLoading, setDetailLoading] = useState(false);
  const [detailIssue, setDetailIssue] = useState<DiagnosticIssue | null>(null);
  const [detailReports, setDetailReports] = useState<DiagnosticReportRow[]>([]);
  const [detailTotalReports, setDetailTotalReports] = useState(0);
  const [sampleIndex, setSampleIndex] = useState(0);
  const [savingStatus, setSavingStatus] = useState(false);
  const [savingNote, setSavingNote] = useState(false);
  const [bulkBusy, setBulkBusy] = useState(false);

  const [deleteModal, setDeleteModal] = useState<DeleteModalState>({
    open: false,
    mode: 'single',
    heading: 'Delete this bug report?',
    title: '',
    confirmLabel: 'Yes, delete',
  });
  const [deleting, setDeleting] = useState(false);

  const toastIdRef = useRef(1);
  const [toasts, setToasts] = useState<AdminToast[]>([]);

  const pushToast = useCallback(
    (message: string, tone: AdminToast['tone'] = 'info') => {
      const id = toastIdRef.current++;
      setToasts((prev) => [...prev.slice(-3), { id, message, tone }]);
      onAnnounce(message);
      window.setTimeout(() => {
        setToasts((prev) => prev.filter((t) => t.id !== id));
      }, 2800);
    },
    [onAnnounce]
  );

  // Set page title + noindex meta tag while mounted
  useEffect(() => {
    const prevTitle = document.title;
    document.title = 'Cadence Admin — Live Inbox & Users';
    let robots = document.querySelector('meta[name="robots"]') as HTMLMetaElement | null;
    let created = false;
    const prevContent = robots?.content || '';
    if (!robots) {
      robots = document.createElement('meta');
      robots.name = 'robots';
      document.head.appendChild(robots);
      created = true;
    }
    robots.content = 'noindex, nofollow';

    return () => {
      document.title = prevTitle;
      if (created && robots) robots.remove();
      else if (robots) robots.content = prevContent;
    };
  }, []);

  // Wipe legacy tokens and check HttpOnly session cookie once
  useEffect(() => {
    purgeLegacyStoredTokens();
    let cancelled = false;
    fetch('/api/admin-auth', { credentials: 'include' })
      .then((r) => r.json().catch(() => ({})))
      .then((data) => {
        if (!cancelled) setSignedIn(Boolean(data?.authenticated));
      })
      .catch(() => {
        if (!cancelled) setSignedIn(false);
      })
      .finally(() => {
        if (!cancelled) setAuthChecking(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const apiCall = useCallback(async (path: string, opts: RequestInit = {}) => {
    const resp = await fetch(path, {
      ...opts,
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        ...(opts.headers || {}),
      },
    });
    if (resp.status === 401) {
      setSignedIn(false);
      setSelectedFp('');
      setMobileDetailOpen(false);
      setDetailIssue(null);
      setDetailReports([]);
      setAuthError('Your session expired. Please sign in again.');
      setShakeKey((k) => k + 1);
      throw new Error('Unauthorized');
    }
    const data = await resp.json().catch(() => ({}));
    if (!resp.ok) throw new Error(data.error || `HTTP ${resp.status}`);
    return data;
  }, []);

  // Single fast list fetch + health RPC (zero redundant queries!)
  const loadData = useCallback(
    async (silent = false, bustCache = false) => {
      if (!signedIn) return;
      if (bustCache) reportCacheRef.current.clear();
      if (!silent) {
        setLoading(true);
        setActiveUsersLoading(true);
      }
      try {
        const [listRes, healthRes] = await Promise.all([
          apiCall('/api/admin-reports?status=all&limit=200'),
          apiCall('/api/admin-reports?view=health').catch(() => null),
        ]);
        const nextIssues: DiagnosticIssue[] = Array.isArray(listRes.issues) ? listRes.issues : [];
        setAllIssues(nextIssues);
        if (healthRes?.activeUsers) {
          setActiveUsers(healthRes.activeUsers);
        }
        // Prune checked IDs that no longer exist
        const liveSet = new Set(nextIssues.map((it) => it.fingerprint));
        setCheckedIds((prev) => {
          let changed = false;
          const next = new Set<string>();
          for (const id of prev) {
            if (liveSet.has(id)) next.add(id);
            else changed = true;
          }
          return changed ? next : prev;
        });
      } catch (err) {
        if (err instanceof Error && err.message !== 'Unauthorized' && !silent) {
          pushToast(`Couldn't load reports: ${err.message}`, 'error');
        }
      } finally {
        if (!silent) {
          setLoading(false);
          setActiveUsersLoading(false);
        }
      }
    },
    [apiCall, pushToast, signedIn]
  );

  useEffect(() => {
    if (signedIn) loadData(false);
  }, [signedIn, loadData]);

  // 30s background refresh (pauses while hidden or confirm modal open)
  useEffect(() => {
    if (!signedIn || !autoRefresh) return;
    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible' && !deleteModal.open) {
        loadData(true);
      }
    }, 30_000);
    return () => window.clearInterval(timer);
  }, [signedIn, autoRefresh, deleteModal.open, loadData]);

  // Instant 0ms client-side status counts + summary
  const { statusCounts, summary } = useMemo(() => {
    const counts: DiagnosticStatusCounts = { ...EMPTY_COUNTS };
    const catCounts: Record<string, number> = {};
    const dayAgo = Date.now() - 24 * 3600 * 1000;
    const weekAgo = Date.now() - 7 * 24 * 3600 * 1000;
    let openCount = 0;
    let fatal24h = 0;
    let maxAffected = 0;

    for (const r of allIssues) {
      counts.all++;
      if (r.status === 'open') counts.open++;
      else if (r.status === 'investigating') counts.investigating++;
      else if (r.status === 'fixed') counts.fixed++;
      else if (r.status === 'ignored') counts.ignored++;
      if (r.status === 'open' || r.status === 'investigating') openCount++;
      const ts = new Date(r.last_seen_at).getTime();
      if (r.severity === 'FATAL' && ts >= dayAgo) fatal24h++;
      if (ts >= weekAgo) maxAffected = Math.max(maxAffected, r.affected_installs || 0);
      catCounts[r.category] = (catCounts[r.category] || 0) + 1;
    }

    const topCategory = Object.entries(catCounts).sort((a, b) => b[1] - a[1])[0]?.[0] || 'NONE';
    const nextSummary: DiagnosticSummary = {
      openCount,
      fatal24h,
      affectedInstalls7d: maxAffected,
      topCategory,
      statusCounts: counts,
    };
    return { statusCounts: counts, summary: nextSummary };
  }, [allIssues]);

  // Instant 0ms client-side filter & sort
  const visibleIssues = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const list = allIssues.filter((it) => {
      if (statusFilter !== 'all' && it.status !== statusFilter) return false;
      if (buildFilter !== 'all' && String(it.build_type || 'release').toLowerCase() !== buildFilter) {
        return false;
      }
      if (categoryFilter !== 'ALL' && it.category !== categoryFilter) return false;
      if (severityFilter !== 'ALL' && it.severity !== severityFilter) return false;
      if (q) {
        const hay = `${it.title} ${it.category} ${it.version_name || ''} ${it.last_version_code} ${it.fingerprint}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
    if (sortMode === 'count') {
      list.sort(
        (a, b) =>
          (b.occurrence_count || 0) - (a.occurrence_count || 0) ||
          new Date(b.last_seen_at).getTime() - new Date(a.last_seen_at).getTime()
      );
    } else {
      list.sort(
        (a, b) => new Date(b.last_seen_at).getTime() - new Date(a.last_seen_at).getTime()
      );
    }
    return list;
  }, [allIssues, statusFilter, buildFilter, categoryFilter, severityFilter, searchQuery, sortMode]);

  const fetchDetail = useCallback(
    async (fp: string, sampleLimit = 10): Promise<CachedDetail> => {
      const data = await apiCall(
        `/api/admin-reports?fingerprint=${encodeURIComponent(fp)}&sampleLimit=${sampleLimit}`
      );
      const entry: CachedDetail = {
        issue: data.issue,
        reports: Array.isArray(data.reports) ? data.reports : [],
        totalReports: typeof data.totalReports === 'number' ? data.totalReports : (data.reports?.length || 0),
        fetchedAt: Date.now(),
      };
      reportCacheRef.current.set(fp, entry);
      return entry;
    },
    [apiCall]
  );

  const openDetail = useCallback(
    async (fp: string, openMobile = false) => {
      if (!signedIn || !fp) return;
      setSelectedFp(fp);
      setSampleIndex(0);
      if (openMobile) setMobileDetailOpen(true);

      const listMatch = allIssues.find((it) => it.fingerprint === fp) || null;
      const cached = reportCacheRef.current.get(fp);
      if (cached && Date.now() - cached.fetchedAt < CACHE_TTL_MS) {
        setDetailIssue(listMatch ? { ...cached.issue, ...listMatch } : cached.issue);
        setDetailReports(cached.reports);
        setDetailTotalReports(cached.totalReports);
        setDetailLoading(false);
        return;
      }

      if (listMatch) setDetailIssue(listMatch);
      setDetailReports(cached?.reports || []);
      setDetailTotalReports(cached?.totalReports || 0);
      setDetailLoading(true);
      try {
        const entry = await fetchDetail(fp, 10);
        setDetailIssue(entry.issue);
        setDetailReports(entry.reports);
        setDetailTotalReports(entry.totalReports);
      } catch (err) {
        if (err instanceof Error && err.message !== 'Unauthorized') {
          pushToast(`Couldn't open report: ${err.message}`, 'error');
        }
      } finally {
        setDetailLoading(false);
      }
    },
    [allIssues, fetchDetail, pushToast, signedIn]
  );

  const prefetchIssue = useCallback(
    (fp: string) => {
      if (!signedIn || !fp || prefetchingRef.current.has(fp)) return;
      const cached = reportCacheRef.current.get(fp);
      if (cached && Date.now() - cached.fetchedAt < CACHE_TTL_MS) return;
      prefetchingRef.current.add(fp);
      fetchDetail(fp, 10)
        .catch(() => {})
        .finally(() => prefetchingRef.current.delete(fp));
    },
    [fetchDetail, signedIn]
  );

  const handleLoadMoreSamples = useCallback(async () => {
    if (!selectedFp) return;
    setDetailLoading(true);
    try {
      const entry = await fetchDetail(selectedFp, 30);
      setDetailIssue(entry.issue);
      setDetailReports(entry.reports);
      setDetailTotalReports(entry.totalReports);
    } catch (err) {
      if (err instanceof Error && err.message !== 'Unauthorized') {
        pushToast(`Couldn't load older samples: ${err.message}`, 'error');
      }
    } finally {
      setDetailLoading(false);
    }
  }, [fetchDetail, pushToast, selectedFp]);

  // Auto-select first matching bug on desktop when none selected or removed
  useEffect(() => {
    if (!signedIn || activeTab !== 'issues') return;
    if (visibleIssues.length === 0) {
      if (selectedFp) {
        setSelectedFp('');
        setDetailIssue(null);
        setDetailReports([]);
      }
      return;
    }
    const stillVisible = visibleIssues.some((it) => it.fingerprint === selectedFp);
    if (!stillVisible) {
      openDetail(visibleIssues[0].fingerprint, false);
    }
  }, [signedIn, activeTab, visibleIssues, selectedFp, openDetail]);

  const pickNextAfterRemove = useCallback(
    (removedSet: Set<string>, currentFp: string) => {
      const idx = visibleIssues.findIndex((it) => it.fingerprint === currentFp);
      const remaining = visibleIssues.filter((it) => !removedSet.has(it.fingerprint));
      if (!remaining.length) {
        setSelectedFp('');
        setMobileDetailOpen(false);
        setDetailIssue(null);
        setDetailReports([]);
        return;
      }
      const nextItem =
        idx >= 0
          ? visibleIssues.slice(idx + 1).find((it) => !removedSet.has(it.fingerprint)) ||
            remaining[remaining.length - 1]
          : remaining[0];
      openDetail(nextItem.fingerprint, false);
    },
    [openDetail, visibleIssues]
  );

  const handleUpdateActiveStatus = useCallback(
    async (nextStatus: IssueStatus) => {
      if (!detailIssue) return;
      const fp = detailIssue.fingerprint;
      const willLeaveTab = statusFilter !== 'all' && nextStatus !== statusFilter;
      setSavingStatus(true);
      try {
        await apiCall('/api/admin-reports', {
          method: 'PATCH',
          body: JSON.stringify({ fingerprint: fp, status: nextStatus }),
        });
        setAllIssues((prev) =>
          prev.map((it) => (it.fingerprint === fp ? { ...it, status: nextStatus } : it))
        );
        const cached = reportCacheRef.current.get(fp);
        if (cached) cached.issue = { ...cached.issue, status: nextStatus };
        setDetailIssue((prev) => (prev && prev.fingerprint === fp ? { ...prev, status: nextStatus } : prev));
        pushToast(
          nextStatus === 'fixed'
            ? 'Marked solved'
            : nextStatus === 'ignored'
            ? 'Ignored'
            : nextStatus === 'investigating'
            ? 'Moved to investigating'
            : 'Reopened',
          'success'
        );
        if (willLeaveTab) pickNextAfterRemove(new Set([fp]), fp);
      } catch (err) {
        if (err instanceof Error && err.message !== 'Unauthorized') {
          pushToast(`Update failed: ${err.message}`, 'error');
        }
      } finally {
        setSavingStatus(false);
      }
    },
    [apiCall, detailIssue, pickNextAfterRemove, pushToast, statusFilter]
  );

  const handleSaveNote = useCallback(
    async (note: string) => {
      if (!detailIssue) return;
      const fp = detailIssue.fingerprint;
      setSavingNote(true);
      try {
        await apiCall('/api/admin-reports', {
          method: 'PATCH',
          body: JSON.stringify({ fingerprint: fp, notes: note }),
        });
        setAllIssues((prev) =>
          prev.map((it) => (it.fingerprint === fp ? { ...it, notes: note } : it))
        );
        const cached = reportCacheRef.current.get(fp);
        if (cached) cached.issue = { ...cached.issue, notes: note };
        setDetailIssue((prev) => (prev && prev.fingerprint === fp ? { ...prev, notes: note } : prev));
        pushToast('Note saved', 'success');
      } catch (err) {
        if (err instanceof Error && err.message !== 'Unauthorized') {
          pushToast(`Couldn't save note: ${err.message}`, 'error');
        }
      } finally {
        setSavingNote(false);
      }
    },
    [apiCall, detailIssue, pushToast]
  );

  // Checkbox toggling with Shift-click range select
  const handleToggleChecked = useCallback(
    (fp: string, shiftKey: boolean) => {
      setCheckedIds((prev) => {
        const next = new Set(prev);
        if (shiftKey && lastCheckedFpRef.current && lastCheckedFpRef.current !== fp) {
          const a = visibleIssues.findIndex((it) => it.fingerprint === lastCheckedFpRef.current);
          const b = visibleIssues.findIndex((it) => it.fingerprint === fp);
          if (a !== -1 && b !== -1) {
            const [lo, hi] = a < b ? [a, b] : [b, a];
            const shouldCheck = !prev.has(fp);
            for (let i = lo; i <= hi; i++) {
              const id = visibleIssues[i].fingerprint;
              if (shouldCheck) next.add(id);
              else next.delete(id);
            }
            lastCheckedFpRef.current = fp;
            return next;
          }
        }
        if (next.has(fp)) next.delete(fp);
        else next.add(fp);
        lastCheckedFpRef.current = fp;
        return next;
      });
    },
    [visibleIssues]
  );

  const handleToggleSelectAllVisible = useCallback(() => {
    setCheckedIds((prev) => {
      const visibleIds = visibleIssues.map((it) => it.fingerprint);
      const allSelected = visibleIds.length > 0 && visibleIds.every((id) => prev.has(id));
      if (allSelected) {
        const next = new Set(prev);
        for (const id of visibleIds) next.delete(id);
        return next;
      }
      const next = new Set(prev);
      for (const id of visibleIds) next.add(id);
      return next;
    });
  }, [visibleIssues]);

  const handleBulkStatus = useCallback(
    async (status: IssueStatus) => {
      const fps = [...checkedIds];
      if (!fps.length) return;
      setBulkBusy(true);
      try {
        await apiCall('/api/admin-reports', {
          method: 'POST',
          body: JSON.stringify({ action: 'bulk_status', fingerprints: fps, status }),
        });
        const fpSet = new Set(fps);
        setAllIssues((prev) =>
          prev.map((it) => (fpSet.has(it.fingerprint) ? { ...it, status } : it))
        );
        for (const fp of fps) {
          const cached = reportCacheRef.current.get(fp);
          if (cached) cached.issue = { ...cached.issue, status };
        }
        setCheckedIds(new Set());
        pushToast(`Updated ${fps.length} ${fps.length === 1 ? 'report' : 'reports'}`, 'success');
      } catch (err) {
        if (err instanceof Error && err.message !== 'Unauthorized') {
          pushToast(`Bulk update failed: ${err.message}`, 'error');
        }
      } finally {
        setBulkBusy(false);
      }
    },
    [apiCall, checkedIds, pushToast]
  );

  const openDeleteSingle = useCallback(() => {
    if (!detailIssue) return;
    setDeleteModal({
      open: true,
      mode: 'single',
      fingerprints: [detailIssue.fingerprint],
      heading: 'Delete this bug report?',
      title: detailIssue.title,
      confirmLabel: 'Yes, delete',
    });
  }, [detailIssue]);

  const openBulkDelete = useCallback(() => {
    const fps = [...checkedIds];
    if (!fps.length) return;
    setDeleteModal({
      open: true,
      mode: 'bulk',
      fingerprints: fps,
      heading: `Delete ${fps.length} selected ${fps.length === 1 ? 'report' : 'reports'}?`,
      title: `${fps.length} reports`,
      description: `This permanently deletes the ${fps.length} selected bug ${fps.length === 1 ? 'report' : 'reports'} and their saved phone samples. Your active user counts stay untouched.`,
      confirmLabel: `Delete ${fps.length}`,
    });
  }, [checkedIds]);

  const openClearScope = useCallback(
    (scope: BulkClearScope) => {
      if (scope === 'fixed') {
        setDeleteModal({
          open: true,
          mode: 'scope',
          scope: 'fixed',
          heading: `Clear all ${statusCounts.fixed} solved reports?`,
          title: 'Solved reports',
          description: `Removes every solved bug report and its samples permanently. Active user counts stay intact.`,
          confirmLabel: `Clear ${statusCounts.fixed} solved`,
        });
      } else if (scope === 'ignored') {
        setDeleteModal({
          open: true,
          mode: 'scope',
          scope: 'ignored',
          heading: `Clear all ${statusCounts.ignored} ignored reports?`,
          title: 'Ignored reports',
          description: `Removes every ignored bug report and its samples permanently. Active user counts stay intact.`,
          confirmLabel: `Clear ${statusCounts.ignored} ignored`,
        });
      } else if (scope === 'filtered') {
        const fps = visibleIssues.map((it) => it.fingerprint);
        setDeleteModal({
          open: true,
          mode: 'bulk',
          fingerprints: fps,
          heading: `Clear ${fps.length} shown ${fps.length === 1 ? 'report' : 'reports'}?`,
          title: `${fps.length} reports`,
          description: `Deletes only the ${fps.length} reports matching your current filters. Active user counts stay intact.`,
          confirmLabel: `Clear ${fps.length}`,
        });
      } else if (scope === 'all') {
        setDeleteModal({
          open: true,
          mode: 'scope',
          scope: 'all',
          heading: `Clear ALL ${statusCounts.all} bug logs?`,
          title: 'All logs',
          description: `This permanently wipes every bug issue and report sample from Supabase. Your daily active user counts (diagnostic_daily_installs) are preserved.`,
          confirmLabel: 'Clear ALL logs',
          requireTypedConfirm: 'DELETE',
        });
      }
    },
    [statusCounts, visibleIssues]
  );

  const handleConfirmDelete = useCallback(async () => {
    setDeleting(true);
    try {
      if (deleteModal.mode === 'single' && deleteModal.fingerprints?.[0]) {
        const fp = deleteModal.fingerprints[0];
        await apiCall(`/api/admin-reports?fingerprint=${encodeURIComponent(fp)}`, {
          method: 'DELETE',
        });
        reportCacheRef.current.delete(fp);
        setAllIssues((prev) => prev.filter((it) => it.fingerprint !== fp));
        pickNextAfterRemove(new Set([fp]), fp);
        pushToast('Report deleted', 'success');
      } else if (deleteModal.mode === 'bulk' && deleteModal.fingerprints?.length) {
        const fps = deleteModal.fingerprints;
        await apiCall('/api/admin-reports', {
          method: 'DELETE',
          body: JSON.stringify({ fingerprints: fps }),
        });
        const fpSet = new Set(fps);
        for (const fp of fps) reportCacheRef.current.delete(fp);
        setAllIssues((prev) => prev.filter((it) => !fpSet.has(it.fingerprint)));
        setCheckedIds(new Set());
        if (fpSet.has(selectedFp)) pickNextAfterRemove(fpSet, selectedFp);
        pushToast(`Cleared ${fps.length} reports`, 'success');
      } else if (deleteModal.mode === 'scope' && deleteModal.scope) {
        const scope = deleteModal.scope;
        const resp = await apiCall('/api/admin-reports', {
          method: 'DELETE',
          body: JSON.stringify({
            scope,
            ...(scope === 'all' ? { confirm: 'DELETE' } : {}),
          }),
        });
        reportCacheRef.current.clear();
        setCheckedIds(new Set());
        if (scope === 'all') {
          setAllIssues([]);
          setSelectedFp('');
          setMobileDetailOpen(false);
          setDetailIssue(null);
          setDetailReports([]);
        } else {
          setAllIssues((prev) => prev.filter((it) => it.status !== scope));
        }
        pushToast(`Cleared ${resp.count ?? 0} logs`, 'success');
      }
      setDeleteModal((prev) => ({ ...prev, open: false }));
    } catch (err) {
      if (err instanceof Error && err.message !== 'Unauthorized') {
        pushToast(`Delete failed: ${err.message}`, 'error');
      }
    } finally {
      setDeleting(false);
    }
  }, [apiCall, deleteModal, pickNextAfterRemove, pushToast, selectedFp]);

  // Rapid triage keyboard shortcuts
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      const typing =
        target &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.tagName === 'SELECT' ||
          target.isContentEditable);

      if (e.key === 'Escape') {
        if (deleteModal.open) setDeleteModal((prev) => ({ ...prev, open: false }));
        else if (mobileDetailOpen) setMobileDetailOpen(false);
        else if (checkedIds.size > 0) setCheckedIds(new Set());
        return;
      }
      if (!signedIn || typing || deleteModal.open) return;

      if ((e.key === 'r' || e.key === 'R') && !e.metaKey && !e.ctrlKey) {
        e.preventDefault();
        loadData(false, true);
        return;
      }
      if (activeTab !== 'issues') return;

      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'a') {
        e.preventDefault();
        handleToggleSelectAllVisible();
        return;
      }
      if (e.key === 'j' || e.key === 'J' || e.key === 'ArrowDown') {
        if (!visibleIssues.length) return;
        e.preventDefault();
        const idx = visibleIssues.findIndex((it) => it.fingerprint === selectedFp);
        const next = visibleIssues[Math.min(visibleIssues.length - 1, idx + 1)];
        if (next) openDetail(next.fingerprint, false);
      } else if (e.key === 'k' || e.key === 'K' || e.key === 'ArrowUp') {
        if (!visibleIssues.length) return;
        e.preventDefault();
        const idx = visibleIssues.findIndex((it) => it.fingerprint === selectedFp);
        const next = visibleIssues[Math.max(0, idx <= 0 ? 0 : idx - 1)];
        if (next) openDetail(next.fingerprint, false);
      } else if ((e.key === 'e' || e.key === 'E' || e.key === 's' || e.key === 'S') && detailIssue) {
        e.preventDefault();
        if (detailIssue.status !== 'fixed') handleUpdateActiveStatus('fixed');
      } else if ((e.key === 'i' || e.key === 'I') && detailIssue) {
        e.preventDefault();
        if (detailIssue.status !== 'ignored') handleUpdateActiveStatus('ignored');
      } else if ((e.key === 'x' || e.key === 'X') && selectedFp) {
        e.preventDefault();
        handleToggleChecked(selectedFp, false);
      } else if ((e.key === 'Delete' || e.key === 'Backspace') && detailIssue) {
        e.preventDefault();
        openDeleteSingle();
      } else if (detailReports.length > 1) {
        if (e.key === 'ArrowLeft') setSampleIndex((i) => Math.max(0, i - 1));
        if (e.key === 'ArrowRight')
          setSampleIndex((i) => Math.min(detailReports.length - 1, i + 1));
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [
    signedIn,
    activeTab,
    deleteModal.open,
    mobileDetailOpen,
    checkedIds.size,
    visibleIssues,
    selectedFp,
    detailIssue,
    detailReports.length,
    loadData,
    openDetail,
    handleToggleChecked,
    handleToggleSelectAllVisible,
    handleUpdateActiveStatus,
    openDeleteSingle,
  ]);

  const handleSignIn = async (password: string, remember: boolean) => {
    setAuthLoading(true);
    setAuthError('');
    try {
      const resp = await fetch('/api/admin-auth', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token: password, remember }),
      });
      const data = await resp.json().catch(() => ({}));
      if (!resp.ok) {
        setAuthError(
          resp.status === 429
            ? 'Too many attempts. Please wait a bit before trying again.'
            : data.error || 'That password did not match. Please try again.'
        );
        setShakeKey((k) => k + 1);
        return;
      }
      purgeLegacyStoredTokens();
      setSignedIn(true);
      pushToast('Signed in to Cadence Admin', 'success');
    } catch {
      setAuthError('Could not reach the server. Please try again.');
      setShakeKey((k) => k + 1);
    } finally {
      setAuthLoading(false);
    }
  };

  const handleSignOut = async () => {
    await fetch('/api/admin-auth', {
      method: 'DELETE',
      credentials: 'include',
    }).catch(() => {});
    purgeLegacyStoredTokens();
    reportCacheRef.current.clear();
    setSignedIn(false);
    setAllIssues([]);
    setSelectedFp('');
    setMobileDetailOpen(false);
    setCheckedIds(new Set());
    setDetailIssue(null);
    setDetailReports([]);
    setActiveUsers(null);
    setAuthError('');
    pushToast('Signed out safely', 'info');
  };

  return (
    <div className="min-h-[100svh] bg-[#09080e] text-[#ffffff]">
      <AnimatePresence mode="wait">
        {authChecking ? (
          <motion.div
            key="checking"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="flex min-h-[100svh] items-center justify-center"
          >
            <div className="h-8 w-8 animate-spin rounded-full border-2 border-[rgba(196,181,253,0.18)] border-t-[#1ed760]" />
          </motion.div>
        ) : !signedIn ? (
          <motion.div
            key="login"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: prefersReduced ? 0 : 0.22 }}
          >
            <AdminLoginGate
              loading={authLoading}
              error={authError}
              shakeKey={shakeKey}
              onSubmit={handleSignIn}
              onBackHome={() => onNavigate('/')}
            />
          </motion.div>
        ) : (
          <motion.div
            key="dashboard"
            initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: prefersReduced ? 0 : 0.22, ease: [0.22, 1, 0.36, 1] }}
            className="min-h-[100svh]"
          >
            <AdminTopBar
              activeTab={activeTab}
              openCount={summary.openCount}
              loading={loading}
              autoRefresh={autoRefresh}
              onTabChange={setActiveTab}
              onToggleAutoRefresh={() => setAutoRefresh((v) => !v)}
              onRefresh={() => loadData(false, true)}
              onSignOut={handleSignOut}
              onGoHome={() => onNavigate('/')}
            />

            <main className="mx-auto max-w-[1600px] space-y-2.5 px-3 py-3 pb-6 sm:px-5">
              <AdminKpiStrip
                summary={summary}
                activeUsers={activeUsers}
                activeUsersLoading={activeUsersLoading}
                loading={loading && allIssues.length === 0}
                onOpenUsers={() => setActiveTab('status')}
              />

              <AnimatePresence mode="wait">
                {activeTab === 'issues' && (
                  <motion.div
                    key="tab-issues"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -4 }}
                    transition={{ duration: prefersReduced ? 0 : 0.16, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminIssuesTab
                      issues={visibleIssues}
                      statusCounts={statusCounts}
                      loading={loading}
                      selectedFp={selectedFp}
                      checkedIds={checkedIds}
                      mobileDetailOpen={mobileDetailOpen}
                      statusFilter={statusFilter}
                      buildFilter={buildFilter}
                      categoryFilter={categoryFilter}
                      severityFilter={severityFilter}
                      sortMode={sortMode}
                      searchQuery={searchQuery}
                      detailLoading={detailLoading}
                      detailIssue={detailIssue}
                      detailReports={detailReports}
                      detailTotalReports={detailTotalReports}
                      sampleIndex={sampleIndex}
                      savingStatus={savingStatus}
                      savingNote={savingNote}
                      bulkBusy={bulkBusy}
                      onStatusChange={setStatusFilter}
                      onBuildChange={setBuildFilter}
                      onCategoryChange={setCategoryFilter}
                      onSeverityChange={setSeverityFilter}
                      onSortChange={setSortMode}
                      onSearchChange={setSearchQuery}
                      onClearFilters={() => {
                        setBuildFilter('all');
                        setCategoryFilter('ALL');
                        setSeverityFilter('ALL');
                        setSearchQuery('');
                      }}
                      onSelectIssue={openDetail}
                      onPrefetchIssue={prefetchIssue}
                      onToggleChecked={handleToggleChecked}
                      onToggleSelectAllVisible={handleToggleSelectAllVisible}
                      onClearSelection={() => setCheckedIds(new Set())}
                      onBulkStatus={handleBulkStatus}
                      onRequestBulkDelete={openBulkDelete}
                      onRequestClearScope={openClearScope}
                      onCloseMobileDetail={() => setMobileDetailOpen(false)}
                      onSampleIndexChange={setSampleIndex}
                      onLoadMoreSamples={handleLoadMoreSamples}
                      onUpdateActiveStatus={handleUpdateActiveStatus}
                      onSaveNote={handleSaveNote}
                      onRequestDeleteActive={openDeleteSingle}
                      onAnnounce={(m) => pushToast(m, 'success')}
                    />
                  </motion.div>
                )}

                {activeTab === 'insights' && (
                  <motion.div
                    key="tab-insights"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -4 }}
                    transition={{ duration: prefersReduced ? 0 : 0.16, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminInsightsTab issues={allIssues} loading={loading && allIssues.length === 0} />
                  </motion.div>
                )}

                {activeTab === 'status' && (
                  <motion.div
                    key="tab-status"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -4 }}
                    transition={{ duration: prefersReduced ? 0 : 0.16, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminAppStatusTab onAnnounce={(m) => pushToast(m, 'success')} />
                  </motion.div>
                )}

                {activeTab === 'audit' && (
                  <motion.div
                    key="tab-audit"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -4 }}
                    transition={{ duration: prefersReduced ? 0 : 0.16, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminAuditTab />
                  </motion.div>
                )}
              </AnimatePresence>
            </main>

            <DeleteConfirmModal
              open={deleteModal.open}
              heading={deleteModal.heading}
              title={deleteModal.title}
              description={deleteModal.description}
              confirmLabel={deleteModal.confirmLabel}
              requireTypedConfirm={deleteModal.requireTypedConfirm}
              deleting={deleting}
              onCancel={() => setDeleteModal((prev) => ({ ...prev, open: false }))}
              onConfirm={handleConfirmDelete}
            />
          </motion.div>
        )}
      </AnimatePresence>

      <AdminToastStack
        toasts={toasts}
        onDismiss={(id) => setToasts((prev) => prev.filter((t) => t.id !== id))}
      />
    </div>
  );
}
