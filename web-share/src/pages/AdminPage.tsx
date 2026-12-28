import { useCallback, useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import {
  purgeLegacyStoredTokens,
  type ActiveUsersStats,
  type AdminTab,
  type AdminToast,
  type BuildFilter,
  type DiagnosticIssue,
  type DiagnosticReportRow,
  type DiagnosticSummary,
  type IssueStatus,
} from './admin/adminTypes';
import { AdminLoginGate } from './admin/AdminLoginGate';
import { AdminTopBar } from './admin/AdminTopBar';
import { AdminKpiStrip } from './admin/AdminKpiStrip';
import { AdminIssuesTab } from './admin/AdminIssuesTab';
import { IssueDetailDrawer } from './admin/IssueDetailDrawer';
import { AdminInsightsTab } from './admin/AdminInsightsTab';
import { AdminAppStatusTab } from './admin/AdminAppStatusTab';
import { AdminAuditTab } from './admin/AdminAuditTab';
import { AdminToastStack, DeleteConfirmModal } from './admin/AdminOverlays';

interface AdminPageProps {
  onNavigate: (href: string) => void;
  onAnnounce: (msg: string) => void;
}

const EMPTY_SUMMARY: DiagnosticSummary = {
  openCount: 0,
  fatal24h: 0,
  affectedInstalls7d: 0,
  topCategory: 'NONE',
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
  const [issues, setIssues] = useState<DiagnosticIssue[]>([]);
  const [allIssues, setAllIssues] = useState<DiagnosticIssue[]>([]);
  const [summary, setSummary] = useState<DiagnosticSummary>(EMPTY_SUMMARY);
  const [activeUsers, setActiveUsers] = useState<ActiveUsersStats | null>(null);
  const [activeUsersLoading, setActiveUsersLoading] = useState(false);

  const [statusFilter, setStatusFilter] = useState<IssueStatus | 'all'>('open');
  const [buildFilter, setBuildFilter] = useState<BuildFilter>('all');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [severityFilter, setSeverityFilter] = useState('ALL');
  const [sortMode, setSortMode] = useState<'recent' | 'count'>('recent');
  const [searchQuery, setSearchQuery] = useState('');

  const [selectedFp, setSelectedFp] = useState('');
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailIssue, setDetailIssue] = useState<DiagnosticIssue | null>(null);
  const [detailReports, setDetailReports] = useState<DiagnosticReportRow[]>([]);
  const [sampleIndex, setSampleIndex] = useState(0);
  const [savingStatus, setSavingStatus] = useState(false);
  const [savingNote, setSavingNote] = useState(false);
  const [deleteOpen, setDeleteOpen] = useState(false);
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
    document.title = 'Cadence Admin — App Health & Bug Reports';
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

  // Wipe legacy localStorage/sessionStorage tokens and check HttpOnly session cookie once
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

  const loadIssues = useCallback(
    async (silent = false) => {
      if (!signedIn) return;
      if (!silent) {
        setLoading(true);
        setActiveUsersLoading(true);
      }
      try {
        const params = new URLSearchParams({
          status: statusFilter,
          category: categoryFilter,
          severity: severityFilter,
          sort: sortMode,
        });
        if (buildFilter !== 'all') params.set('buildType', buildFilter);
        if (searchQuery.trim()) params.set('q', searchQuery.trim());

        const [filtered, everything, healthData] = await Promise.all([
          apiCall(`/api/admin-reports?${params}`),
          apiCall('/api/admin-reports?status=all&limit=100'),
          apiCall('/api/admin-reports?view=health').catch(() => null),
        ]);
        setIssues(Array.isArray(filtered.issues) ? filtered.issues : []);
        setSummary(filtered.summary || EMPTY_SUMMARY);
        setAllIssues(Array.isArray(everything.issues) ? everything.issues : []);
        if (healthData?.activeUsers) {
          setActiveUsers(healthData.activeUsers);
        }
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
    [
      apiCall,
      buildFilter,
      categoryFilter,
      pushToast,
      searchQuery,
      severityFilter,
      signedIn,
      sortMode,
      statusFilter,
    ]
  );

  useEffect(() => {
    if (signedIn) {
      loadIssues(false);
    }
  }, [signedIn, loadIssues]);

  // Optional 30s auto-refresh (pauses while tab is hidden)
  useEffect(() => {
    if (!signedIn || !autoRefresh) return;
    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        loadIssues(true);
      }
    }, 30_000);
    return () => window.clearInterval(timer);
  }, [signedIn, autoRefresh, loadIssues]);

  const openDetail = useCallback(
    async (fp: string) => {
      if (!signedIn) return;
      setSelectedFp(fp);
      setSampleIndex(0);
      setDetailLoading(true);
      try {
        const data = await apiCall(
          `/api/admin-reports?fingerprint=${encodeURIComponent(fp)}`
        );
        setDetailIssue(data.issue || null);
        setDetailReports(Array.isArray(data.reports) ? data.reports : []);
      } catch (err) {
        if (err instanceof Error && err.message !== 'Unauthorized') {
          pushToast(`Couldn't open bug details: ${err.message}`, 'error');
        }
        setSelectedFp('');
      } finally {
        setDetailLoading(false);
      }
    },
    [apiCall, pushToast, signedIn]
  );

  // Keyboard shortcuts: Esc closes modal/drawer, R refreshes, arrows switch samples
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
        if (deleteOpen) setDeleteOpen(false);
        else if (selectedFp) {
          setSelectedFp('');
          setDetailIssue(null);
        }
        return;
      }
      if (!signedIn || typing) return;
      if ((e.key === 'r' || e.key === 'R') && !e.metaKey && !e.ctrlKey) {
        e.preventDefault();
        loadIssues(false);
      } else if (selectedFp && detailReports.length > 1) {
        if (e.key === 'ArrowLeft') setSampleIndex((i) => Math.max(0, i - 1));
        if (e.key === 'ArrowRight')
          setSampleIndex((i) => Math.min(detailReports.length - 1, i + 1));
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [deleteOpen, detailReports.length, loadIssues, selectedFp, signedIn]);

  const handleLogin = async (nextToken: string, remember: boolean) => {
    setAuthLoading(true);
    setAuthError('');
    try {
      const resp = await fetch('/api/admin-auth', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token: nextToken, remember }),
      });
      const data = await resp.json().catch(() => ({}));
      if (!resp.ok || !data?.authenticated) {
        setAuthError(
          data?.error || "That passkey didn't match. Please double-check and try again."
        );
        setShakeKey((k) => k + 1);
        return;
      }
      purgeLegacyStoredTokens();
      setSignedIn(true);
      pushToast('Signed in to Cadence Admin', 'success');
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : 'Unable to reach auth server');
      setShakeKey((k) => k + 1);
    } finally {
      setAuthLoading(false);
    }
  };

  const handleSignOut = async () => {
    try {
      await fetch('/api/admin-auth', {
        method: 'DELETE',
        credentials: 'include',
      });
    } catch {
      // Clear local UI state regardless
    }
    purgeLegacyStoredTokens();
    setSignedIn(false);
    setSelectedFp('');
    setDetailIssue(null);
    setDetailReports([]);
    setIssues([]);
    setAllIssues([]);
    setSummary(EMPTY_SUMMARY);
    pushToast('Signed out', 'info');
  };

  const handleUpdateStatus = async (status: IssueStatus) => {
    if (!signedIn || !detailIssue) return;
    setSavingStatus(true);
    try {
      const data = await apiCall('/api/admin-reports', {
        method: 'PATCH',
        body: JSON.stringify({ fingerprint: detailIssue.fingerprint, status }),
      });
      if (data.issue) setDetailIssue(data.issue);
      const label =
        status === 'fixed'
          ? 'Marked as solved'
          : status === 'investigating'
          ? 'Moved to Looking into it'
          : 'Ignored for now';
      pushToast(label, 'success');
      await loadIssues(true);
    } catch (err) {
      if (err instanceof Error && err.message !== 'Unauthorized') {
        pushToast(`Update failed: ${err.message}`, 'error');
      }
    } finally {
      setSavingStatus(false);
    }
  };

  const handleSaveNote = async (note: string) => {
    if (!signedIn || !detailIssue) return;
    setSavingNote(true);
    try {
      const data = await apiCall('/api/admin-reports', {
        method: 'PATCH',
        body: JSON.stringify({ fingerprint: detailIssue.fingerprint, notes: note }),
      });
      if (data.issue) setDetailIssue(data.issue);
      pushToast('Saved your note', 'success');
      await loadIssues(true);
    } catch (err) {
      if (err instanceof Error && err.message !== 'Unauthorized') {
        pushToast(`Couldn't save note: ${err.message}`, 'error');
      }
    } finally {
      setSavingNote(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!signedIn || !detailIssue) return;
    setDeleting(true);
    try {
      await apiCall(
        `/api/admin-reports?fingerprint=${encodeURIComponent(detailIssue.fingerprint)}`,
        { method: 'DELETE' }
      );
      setDeleteOpen(false);
      setSelectedFp('');
      setDetailIssue(null);
      setDetailReports([]);
      pushToast('Report deleted', 'success');
      await loadIssues(true);
    } catch (err) {
      if (err instanceof Error && err.message !== 'Unauthorized') {
        pushToast(`Delete failed: ${err.message}`, 'error');
      }
    } finally {
      setDeleting(false);
    }
  };

  if (authChecking) {
    return (
      <div className="flex min-h-[100svh] items-center justify-center">
        <div className="h-9 w-9 animate-spin rounded-full border-2 border-[rgba(196,181,253,0.18)] border-t-[#1ed760]" />
      </div>
    );
  }

  return (
    <div className="min-h-[100svh]">
      <AnimatePresence mode="wait">
        {!signedIn ? (
          <motion.div
            key="gate"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={prefersReduced ? { opacity: 0 } : { opacity: 0, scale: 0.985, filter: 'blur(6px)' }}
            transition={{ duration: prefersReduced ? 0 : 0.28, ease: [0.22, 1, 0.36, 1] }}
          >
            <AdminLoginGate
              loading={authLoading}
              error={authError}
              shakeKey={shakeKey}
              onSubmit={handleLogin}
              onBackHome={() => onNavigate('/')}
            />
          </motion.div>
        ) : (
          <motion.div
            key="studio"
            initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0 }}
            transition={{ duration: prefersReduced ? 0 : 0.3, ease: [0.22, 1, 0.36, 1] }}
          >
            <AdminTopBar
              activeTab={activeTab}
              openCount={summary.openCount}
              loading={loading}
              autoRefresh={autoRefresh}
              onTabChange={setActiveTab}
              onToggleAutoRefresh={() => setAutoRefresh((v) => !v)}
              onRefresh={() => loadIssues(false)}
              onSignOut={handleSignOut}
              onGoHome={() => onNavigate('/')}
            />

            <main className="mx-auto max-w-[1240px] space-y-6 px-4 py-6 pb-16 sm:px-6 sm:py-8">
              <AdminKpiStrip
                summary={summary}
                activeUsers={activeUsers}
                activeUsersLoading={activeUsersLoading}
                loading={loading && issues.length === 0 && allIssues.length === 0}
                onOpenUsers={() => setActiveTab('status')}
              />

              <AnimatePresence mode="wait">
                {activeTab === 'issues' && (
                  <motion.div
                    key="tab-issues"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: prefersReduced ? 0 : 0.22, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminIssuesTab
                      issues={issues}
                      loading={loading}
                      selectedFp={selectedFp}
                      statusFilter={statusFilter}
                      buildFilter={buildFilter}
                      categoryFilter={categoryFilter}
                      severityFilter={severityFilter}
                      sortMode={sortMode}
                      searchQuery={searchQuery}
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
                    />
                  </motion.div>
                )}

                {activeTab === 'insights' && (
                  <motion.div
                    key="tab-insights"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: prefersReduced ? 0 : 0.22, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminInsightsTab issues={allIssues} loading={loading && allIssues.length === 0} />
                  </motion.div>
                )}

                {activeTab === 'status' && (
                  <motion.div
                    key="tab-status"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: prefersReduced ? 0 : 0.22, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminAppStatusTab onAnnounce={(m) => pushToast(m, 'success')} />
                  </motion.div>
                )}

                {activeTab === 'audit' && (
                  <motion.div
                    key="tab-audit"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={{ duration: prefersReduced ? 0 : 0.22, ease: [0.22, 1, 0.36, 1] }}
                  >
                    <AdminAuditTab />
                  </motion.div>
                )}
              </AnimatePresence>
            </main>

            <IssueDetailDrawer
              open={Boolean(selectedFp)}
              loading={detailLoading}
              issue={detailIssue}
              reports={detailReports}
              sampleIndex={sampleIndex}
              savingStatus={savingStatus}
              savingNote={savingNote}
              onSampleIndexChange={setSampleIndex}
              onClose={() => {
                setSelectedFp('');
                setDetailIssue(null);
              }}
              onUpdateStatus={handleUpdateStatus}
              onSaveNote={handleSaveNote}
              onRequestDelete={() => setDeleteOpen(true)}
              onAnnounce={(m) => pushToast(m, 'success')}
            />

            <DeleteConfirmModal
              open={deleteOpen}
              title={detailIssue?.title || 'this report'}
              deleting={deleting}
              onCancel={() => setDeleteOpen(false)}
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
