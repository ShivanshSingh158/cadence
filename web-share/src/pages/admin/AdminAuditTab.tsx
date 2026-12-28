import { useEffect, useState } from 'react';
import { ScrollText } from 'lucide-react';
import { SpotlightCard } from '../../components/ui/SpotlightCard';
import { relativeTime, type AdminAuditLogRow } from './adminTypes';

export function AdminAuditTab() {
  const [logs, setLogs] = useState<AdminAuditLogRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError('');
      try {
        const resp = await fetch('/api/admin-reports?view=audit&limit=60', {
          credentials: 'include',
          cache: 'no-store',
        });
        if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
        const data = await resp.json();
        if (active) setLogs(Array.isArray(data?.logs) ? data.logs : []);
      } catch {
        if (active) setError('Could not load audit trail right now.');
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, []);

  if (loading) {
    return (
      <div className="space-y-2.5">
        {[0, 1, 2, 3].map((i) => (
          <div key={i} className="admin-shimmer h-14 rounded-xl" />
        ))}
      </div>
    );
  }

  if (error) {
    return (
      <div className="rounded-2xl border border-[rgba(255,92,108,0.28)] bg-[#111018] p-6 text-center text-[13.5px] text-[#ff9aa4]">
        {error}
      </div>
    );
  }

  if (logs.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center rounded-2xl border border-[rgba(196,181,253,0.11)] bg-[#111018]/90 px-6 py-16 text-center">
        <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-[rgba(168,85,247,0.14)] text-[#c084fc]">
          <ScrollText size={26} aria-hidden="true" />
        </div>
        <h3 className="text-[18px] font-bold text-white">No admin actions yet</h3>
        <p className="mt-1.5 max-w-[380px] text-[14px] text-[#9b94ab]">
          Sign-ins, status updates, note edits, and deletions are recorded here automatically.
        </p>
      </div>
    );
  }

  return (
    <SpotlightCard className="overflow-hidden rounded-2xl border border-[rgba(196,181,253,0.12)] bg-[#111018]">
      <div className="border-b border-[rgba(196,181,253,0.08)] px-5 py-3.5">
        <h3 className="text-[15px] font-bold text-white">Recent Admin Actions</h3>
        <p className="text-[12px] text-[#9b94ab]">Immutable trail stored in Supabase Postgres</p>
      </div>
      <div className="divide-y divide-white/[0.05]">
        {logs.map((row) => (
          <div
            key={String(row.id)}
            className="flex flex-wrap items-center justify-between gap-2 px-5 py-3 text-[13px]"
          >
            <div className="min-w-0 flex-1">
              <span className="font-mono-code rounded-md bg-white/[0.06] px-2 py-0.5 text-[11.5px] font-semibold text-[#d8b4fe]">
                {row.action}
              </span>
              {row.fingerprint && (
                <span className="font-mono-code ml-2 text-[12px] text-[#9b94ab]">
                  #{row.fingerprint.slice(0, 10)}
                </span>
              )}
              {row.details && Object.keys(row.details).length > 0 && (
                <span className="ml-2 text-[12px] text-[#c5bfd4]">
                  {Object.entries(row.details)
                    .map(([k, v]) => `${k}=${String(v)}`)
                    .join(' · ')}
                </span>
              )}
            </div>
            <span className="font-mono-code text-[11.5px] text-[#8d869f]">
              {relativeTime(row.created_at)}
            </span>
          </div>
        ))}
      </div>
    </SpotlightCard>
  );
}
