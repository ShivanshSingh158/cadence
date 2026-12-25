import { useEffect, useState } from 'react';
import { FALLBACK_RELEASE, type ReleaseManifest } from '../data/siteContent';

export function formatReleaseDate(raw?: string): string {
  if (!raw) return '';
  const m = String(raw).match(/^(\d{4})-(\d{2})-(\d{2})$/);
  if (!m) return raw;
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const name = months[Number(m[2]) - 1];
  return name ? `${Number(m[3])} ${name} ${m[1]}` : raw;
}

export function useReleaseManifest() {
  const [release, setRelease] = useState<ReleaseManifest>(FALLBACK_RELEASE);
  const [status, setStatus] = useState<'loading' | 'loaded' | 'fallback'>('loading');

  useEffect(() => {
    let active = true;
    fetch('/api/version', { headers: { Accept: 'application/json' } })
      .then((res) => (res.ok ? res.json() : Promise.reject(new Error(`HTTP ${res.status}`))))
      .then((data: Partial<ReleaseManifest>) => {
        if (!active || !data?.latestVersionName) return;
        setRelease({ ...FALLBACK_RELEASE, ...data });
        setStatus('loaded');
      })
      .catch(() => {
        if (!active) return;
        setStatus('fallback');
      });
    return () => {
      active = false;
    };
  }, []);

  return { release, status };
}
