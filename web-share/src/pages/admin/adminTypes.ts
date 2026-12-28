export type AdminTab = 'issues' | 'insights' | 'status' | 'audit';
export type IssueStatus = 'open' | 'investigating' | 'fixed' | 'ignored';
export type BuildFilter = 'all' | 'release' | 'debug';

export interface DiagnosticBreadcrumb {
  ts?: string;
  level?: string;
  category?: string;
  tag?: string;
  msg?: string;
  host?: string;
  httpStatus?: number;
  elapsedMs?: number;
}

export interface DiagnosticPayload {
  schemaVersion?: number;
  timestamp?: string;
  kind?: string;
  severity?: string;
  category?: string;
  title?: string;
  app?: {
    versionName?: string;
    versionCode?: number;
    arch?: string;
    flavor?: string;
    buildType?: string;
    package?: string;
  };
  device?: {
    manufacturer?: string;
    model?: string;
    androidRelease?: string;
    sdkInt?: number | null;
    usedHeapMb?: number | null;
    maxRamMb?: number | null;
    freeRamMb?: number | null;
    freeDiskMb?: number | null;
  };
  network?: {
    transport?: string;
    underlying?: string;
    validated?: boolean;
    ipVersion?: string;
    proxyEnabled?: boolean;
    offlineMode?: boolean;
    dataSaver?: boolean;
    lastHttpStatus?: number;
    lastProbeHost?: string;
  };
  playback?: {
    ytSignedIn?: boolean;
    ytPremium?: string;
    engine?: string;
    lastCipherHash?: string;
    cooldowns?: {
      saavnSec?: number;
      pipedSec?: number;
      quickJsSec?: number;
      addonRlSec?: number;
      addonStallSec?: number;
    };
    streamTrace?: {
      activeSource?: string;
      mimeType?: string;
      bitrate?: number;
      itag?: number;
      cacheState?: string;
      elapsedMs?: number;
      loudnessDb?: number | null;
      failedQjsHash?: string;
      fallbackChain?: string[];
    };
  };
  exitInfo?: {
    reason?: string;
    importance?: number | null;
    pssMb?: number | null;
    rssMb?: number | null;
    description?: string;
    processName?: string;
    traceSnippet?: string;
  };
  suppressedCount?: number;
  fingerprintVersion?: number;
  error?: {
    class?: string;
    message?: string;
    causeChain?: string[];
    topFrames?: string[];
  };
  breadcrumbs?: DiagnosticBreadcrumb[];
  userNote?: string;
}

export interface DiagnosticIssue {
  fingerprint: string;
  category: string;
  severity: 'FATAL' | 'ERROR' | 'WARN' | string;
  title: string;
  status: IssueStatus | string;
  occurrence_count: number;
  affected_installs: number;
  first_version_code: number;
  last_version_code: number;
  first_seen_at: string;
  last_seen_at: string;
  last_alerted_at?: string | null;
  notes?: string;
  build_type?: string;
  version_name?: string | null;
  regressed_from_version_code?: number | null;
  regression_count?: number;
  last_build_type?: string | null;
  latest_version_name?: string | null;
}

export interface AdminAuditLogRow {
  id: number | string;
  action: string;
  fingerprint?: string | null;
  ip_hash?: string | null;
  details?: Record<string, unknown> | null;
  created_at: string;
}

export interface DiagnosticReportRow {
  id: string;
  fingerprint: string;
  kind: string;
  severity: string;
  category: string;
  version_name: string;
  version_code: number;
  abi?: string | null;
  build_type?: string | null;
  manufacturer?: string | null;
  model?: string | null;
  sdk_int?: number | null;
  network_transport?: string | null;
  network_validated?: boolean | null;
  user_note?: string | null;
  payload_json: DiagnosticPayload;
  created_at: string;
}

export type BulkClearScope = 'fixed' | 'ignored' | 'filtered' | 'all' | 'selected';

export interface DiagnosticStatusCounts {
  open: number;
  investigating: number;
  fixed: number;
  ignored: number;
  all: number;
}

export interface DiagnosticSummary {
  openCount: number;
  fatal24h: number;
  affectedInstalls7d: number;
  topCategory: string;
  statusCounts?: DiagnosticStatusCounts;
}

export interface ActiveUsersDailyPoint {
  day: string;
  active: number;
  crashFree: number;
}

export interface VersionAdoptionRow {
  label: string;
  versionCode?: number;
  count: number;
  pct: number;
}

export interface ActiveUsersStats {
  dau: number;
  wau: number;
  mau: number;
  totalSeen: number;
  affectedPhones7d?: number;
  syncedAccounts: number;
  crashFree7dInstalls: number;
  crashFree7dPct: number | null;
  dailySeries: ActiveUsersDailyPoint[];
  versionAdoption: VersionAdoptionRow[];
}

export interface AdminToast {
  id: number;
  message: string;
  tone: 'success' | 'error' | 'info';
}

export const CATEGORY_LABELS: Record<string, string> = {
  NETWORK: 'Internet issue',
  TIMEOUT: 'Too slow',
  AUTH: 'Sign-in issue',
  HTTP_4XX: 'Server refused',
  HTTP_5XX: 'Server down',
  SCHEMA_DRIFT: 'Data mismatch',
  STORAGE: 'Phone storage',
  INTEGRITY: 'Corrupted file',
  OS_LIFECYCLE: 'System closed app',
  CRASH: 'App crash',
  OTHER: 'Other',
  NONE: 'All clear',
};

export const SEVERITY_META: Record<
  string,
  { label: string; color: string; bg: string; ring: string }
> = {
  FATAL: {
    label: 'Crash',
    color: '#ff5c6c',
    bg: 'rgba(255,92,108,0.14)',
    ring: 'rgba(255,92,108,0.34)',
  },
  ERROR: {
    label: 'Error',
    color: '#ff8c52',
    bg: 'rgba(255,140,82,0.14)',
    ring: 'rgba(255,140,82,0.34)',
  },
  WARN: {
    label: 'Warning',
    color: '#ffb020',
    bg: 'rgba(255,176,32,0.14)',
    ring: 'rgba(255,176,32,0.34)',
  },
};

export const STATUS_META: Record<string, { label: string; color: string; bg: string }> = {
  open: {
    label: 'Open',
    color: '#c084fc',
    bg: 'rgba(192,132,252,0.14)',
  },
  investigating: {
    label: 'Looking into it',
    color: '#ffb020',
    bg: 'rgba(255,176,32,0.14)',
  },
  fixed: {
    label: 'Solved',
    color: '#1ed760',
    bg: 'rgba(30,215,96,0.14)',
  },
  ignored: {
    label: 'Ignored',
    color: '#9ca3af',
    bg: 'rgba(156,163,175,0.14)',
  },
};

export const NETWORK_LABELS: Record<string, string> = {
  WIFI: 'Wi-Fi',
  CELLULAR: 'Mobile data',
  VPN: 'VPN',
  ETHERNET: 'Ethernet',
  NONE: 'Offline',
  OTHER: 'Other network',
};

export const KIND_LABELS: Record<string, string> = {
  CRASH: 'App crash',
  ANR: 'App freeze (ANR)',
  NATIVE_CRASH: 'Native crash',
  OS_KILL: 'System killed app',
  NON_FATAL: 'Background issue',
  SILENT_ANOMALY: 'Silent anomaly',
  PLAYBACK_ERROR: 'Playback failed',
  UPDATE_ERROR: 'Update failed',
  BACKUP_ERROR: 'Backup/restore failed',
  DOWNLOAD_ERROR: 'Download failed',
  USER_REPORT: 'Sent manually',
};

export function categoryLabel(cat?: string): string {
  if (!cat) return 'Other';
  return CATEGORY_LABELS[cat.toUpperCase()] || cat;
}

export function severityMeta(sev?: string) {
  return SEVERITY_META[(sev || '').toUpperCase()] || SEVERITY_META.WARN;
}

export function statusMeta(st?: string) {
  return STATUS_META[(st || 'open').toLowerCase()] || STATUS_META.open;
}

export function networkLabel(transport?: string | null): string {
  if (!transport) return 'Unknown';
  return NETWORK_LABELS[transport.toUpperCase()] || transport;
}

export function kindLabel(kind?: string): string {
  if (!kind) return 'Issue';
  return KIND_LABELS[kind.toUpperCase()] || kind;
}

export function relativeTime(iso?: string | null): string {
  if (!iso) return '—';
  const ts = new Date(iso).getTime();
  if (!Number.isFinite(ts)) return '—';
  const diffSec = Math.max(0, Math.round((Date.now() - ts) / 1000));
  if (diffSec < 45) return 'Just now';
  if (diffSec < 3600) return `${Math.floor(diffSec / 60)}m ago`;
  if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}h ago`;
  if (diffSec < 86400 * 7) return `${Math.floor(diffSec / 86400)}d ago`;
  return new Date(ts).toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
}

export function buildAiFixPrompt(issue: DiagnosticIssue, report?: DiagnosticReportRow): string {
  const p = report?.payload_json || {};
  const err = p.error || {};
  const dev = p.device || {};
  const net = p.network || {};
  const pb = p.playback || {};
  const crumbs = (p.breadcrumbs || []).slice(-20);

  const st = pb.streamTrace;
  const cd = pb.cooldowns;
  const ex = p.exitInfo;
  const traceLines = st
    ? [
        `StreamTrace: src=${st.activeSource || '?'} cache=${st.cacheState || '?'} elapsed=${st.elapsedMs ?? 0}ms mime=${st.mimeType || '-'} bitrate=${st.bitrate ?? 0} itag=${st.itag ?? 0}`,
        st.fallbackChain?.length ? `Fallback chain: ${st.fallbackChain.join(' -> ')}` : '',
        cd
          ? `Cooldowns(s): saavn=${cd.saavnSec ?? 0} piped=${cd.pipedSec ?? 0} qjs=${cd.quickJsSec ?? 0} addonRl=${cd.addonRlSec ?? 0} stall=${cd.addonStallSec ?? 0}`
          : '',
      ].filter(Boolean)
    : [];
  const exitLines = ex
    ? [`ExitInfo: reason=${ex.reason || '?'} importance=${ex.importance ?? '?'} pss=${ex.pssMb ?? '?'}MB desc=${ex.description || ''}`]
    : [];

  return [
    `Diagnose and fix this real redacted Cadence Music issue:`,
    `Title: ${issue.title} (${categoryLabel(issue.category)}, ${severityMeta(issue.severity).label}, happened ${issue.occurrence_count}x on ${issue.affected_installs} phones)`,
    `App: v${report?.version_name || issue.version_name || '?'} (build ${report?.version_code || issue.last_version_code}, ${report?.build_type || issue.build_type || 'release'}, ${report?.abi || p.app?.arch || '?'})`,
    `Phone: ${dev.manufacturer || report?.manufacturer || '?'} ${dev.model || report?.model || '?'} · Android ${dev.androidRelease || '?'} (SDK ${dev.sdkInt ?? report?.sdk_int ?? '?'}) · FreeRAM=${dev.freeRamMb ?? '?'}MB · FreeDisk=${dev.freeDiskMb ?? '?'}MB`,
    `Internet: ${net.transport || report?.network_transport || '?'}${net.underlying && net.underlying !== net.transport ? `/${net.underlying}` : ''} (valid=${net.validated ?? report?.network_validated ?? '?'}, dataSaver=${net.dataSaver ?? false}) · IP=${net.ipVersion || '?'} · proxy=${net.proxyEnabled ?? false} · lastHTTP=${net.lastHttpStatus ?? 0} ${net.lastProbeHost || ''}`.trim(),
    `Playback: ytSignedIn=${pb.ytSignedIn ?? '?'} (${pb.ytPremium || 'UNKNOWN'}) · engine=${pb.engine || '?'} · cipher=${pb.lastCipherHash || 'none'}`,
    ...traceLines,
    ...exitLines,
    `User note: ${report?.user_note || p.userNote || '(none)'}`,
    ``,
    `Error: ${err.class || issue.title}: ${err.message || ''}`,
    `Cause chain: ${(err.causeChain || []).join(' | ') || '(none)'}`,
    `Stack frames:\n${(err.topFrames || []).join('\n') || '(none)'}`,
    ``,
    `Recent steps:\n${crumbs.map((c) => `[${c.ts || '--:--'}] ${c.tag || 'App'}/${c.level || 'I'}: ${c.msg || ''}`).join('\n') || '(none)'}`,
    ``,
    `Please find the exact file:line root cause, explain why it happened on this phone/network, and propose the minimal safe fix.`,
  ].join('\n');
}

const LEGACY_SESSION_KEY = 'cadence_admin_token';
const LEGACY_LOCAL_KEY = 'cadence_admin_token_remember';

/**
 * Removes any legacy bearer tokens stored in Web Storage by older builds.
 * Admin authentication now relies exclusively on an HttpOnly; Secure; SameSite=Strict cookie.
 */
export function purgeLegacyStoredTokens(): void {
  if (typeof window === 'undefined') return;
  try {
    window.sessionStorage.removeItem(LEGACY_SESSION_KEY);
    window.localStorage.removeItem(LEGACY_LOCAL_KEY);
  } catch {
    // Ignore storage privacy restrictions
  }
}
