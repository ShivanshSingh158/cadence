import { useEffect, useState } from 'react';
import { ArrowLeft, Check, Copy, ExternalLink } from 'lucide-react';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';

interface AssetLinkEntry {
  target?: {
    package_name?: string;
    sha256_cert_fingerprints?: string[];
  };
}

interface VerifyPageProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
  onAnnounce: (msg: string) => void;
}

export function VerifyPage({ release, onNavigate, onAnnounce }: VerifyPageProps) {
  const [packageName, setPackageName] = useState('com.oshostream.music');
  const [fingerprint, setFingerprint] = useState('');
  const [copiedKey, setCopiedKey] = useState('');
  const dateLabel = formatReleaseDate(release.releaseDate);

  useEffect(() => {
    let active = true;
    fetch('/.well-known/assetlinks.json', { headers: { Accept: 'application/json' } })
      .then((res) => (res.ok ? res.json() : Promise.reject(new Error(`HTTP ${res.status}`))))
      .then((data: AssetLinkEntry[]) => {
        if (!active || !Array.isArray(data) || !data[0]?.target) return;
        if (data[0].target.package_name) setPackageName(data[0].target.package_name);
        const fp = data[0].target.sha256_cert_fingerprints?.[0];
        if (fp) setFingerprint(fp);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const copyValue = (key: string, val: string, label: string) => {
    if (!val || !navigator.clipboard) return;
    navigator.clipboard
      .writeText(val)
      .then(() => {
        setCopiedKey(key);
        onAnnounce(`${label} copied to clipboard.`);
        window.setTimeout(() => setCopiedKey(''), 1800);
      })
      .catch(() => onAnnounce(`Could not copy ${label}.`));
  };

  return (
    <div className="mx-auto min-h-[calc(100svh-120px)] max-w-[920px] px-5 pt-28 pb-16 sm:px-8">
      <AppLink
        href="/"
        onNavigate={onNavigate}
        className="mb-10 inline-flex items-center gap-2 font-mono text-[11.5px] font-medium tracking-[0.1em] text-[var(--ink-muted)] uppercase transition-colors hover:text-[var(--ink-primary)]"
      >
        <ArrowLeft size={14} aria-hidden="true" />
        <span>Back to home</span>
      </AppLink>

      <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--accent-rose)] uppercase">
        VERIFICATION &amp; APP LINKS
      </div>
      <h1
        id="main-heading"
        tabIndex={-1}
        className="mt-3 text-[clamp(36px,5.6vw,60px)] font-extrabold leading-[1.03] tracking-[-0.04em] text-[var(--ink-primary)] focus:outline-none"
      >
        Verify &amp; App Links.
      </h1>
      <p className="mt-3 max-w-[56ch] text-[16.5px] leading-[1.58] text-[var(--ink-muted)]">
        Inspect live release metadata, copy the official checksum, or check Android link settings.
      </p>

      <section className="mt-14 border-t border-[var(--line-subtle)] pt-10">
        <h2 className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--accent-copper)] uppercase">
          Current release check
        </h2>

        <dl className="mt-6 grid grid-cols-2 gap-x-8 gap-y-6 sm:grid-cols-4">
          {[
            ['Version', `v${release.latestVersionName}`],
            ['Build code', String(release.latestVersionCode)],
            ['Size', `${release.sizeMb} MB`],
            ['Published', dateLabel || release.releaseDate],
          ].map(([dt, dd]) => (
            <div key={dt}>
              <dt className="font-mono text-[11px] uppercase tracking-[0.1em] text-[var(--ink-muted)]">
                {dt}
              </dt>
              <dd className="mt-1 text-[20px] font-bold text-[var(--ink-primary)] tabular-slashed">
                {dd}
              </dd>
            </div>
          ))}
        </dl>

        {release.sha256 && (
          <div className="mt-8 border-t border-[var(--line-subtle)] pt-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <span className="font-mono text-[11px] font-medium tracking-[0.12em] text-[var(--ink-muted)] uppercase">
                APK SHA-256 Checksum
              </span>
              <button
                type="button"
                onClick={() => copyValue('sha', release.sha256 || '', 'APK checksum')}
                className="inline-flex items-center gap-1.5 font-mono text-[11px] font-medium tracking-[0.08em] text-[var(--accent-rose)] uppercase hover:text-[var(--ink-primary)]"
              >
                {copiedKey === 'sha' ? (
                  <>
                    <Check size={13} aria-hidden="true" />
                    <span>Copied</span>
                  </>
                ) : (
                  <>
                    <Copy size={13} aria-hidden="true" />
                    <span>Copy checksum</span>
                  </>
                )}
              </button>
            </div>
            <code className="mt-2.5 block text-[13px] leading-[1.6] text-[var(--ink-secondary)]">
              {release.sha256}
            </code>
          </div>
        )}
      </section>

      <section className="mt-14 border-t border-[var(--line-subtle)] pt-10">
        <h2 className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--accent-rose)] uppercase">
          Android App Links
        </h2>
        <p className="mt-3 max-w-[58ch] text-[15px] leading-[1.6] text-[var(--ink-muted)]">
          If shared links open in your browser instead of the app, go to{' '}
          <strong className="text-[var(--ink-primary)]">App Info → Open by default → Add links</strong>{' '}
          and enable <code>cadenceplay.vercel.app</code>.
        </p>

        <dl className="mt-6 space-y-5">
          <div>
            <dt className="font-mono text-[11px] uppercase tracking-[0.1em] text-[var(--ink-muted)]">
              Package name
            </dt>
            <dd className="mt-1">
              <code className="text-[14px] text-[var(--ink-primary)]">{packageName}</code>
            </dd>
          </div>
          {fingerprint && (
            <div>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <dt className="font-mono text-[11px] uppercase tracking-[0.1em] text-[var(--ink-muted)]">
                  Signing certificate fingerprint
                </dt>
                <button
                  type="button"
                  onClick={() => copyValue('fp', fingerprint, 'Signing fingerprint')}
                  className="inline-flex items-center gap-1.5 font-mono text-[11px] font-medium tracking-[0.08em] text-[var(--accent-copper)] uppercase hover:text-[var(--ink-primary)]"
                >
                  {copiedKey === 'fp' ? (
                    <>
                      <Check size={13} aria-hidden="true" />
                      <span>Copied</span>
                    </>
                  ) : (
                    <>
                      <Copy size={13} aria-hidden="true" />
                      <span>Copy</span>
                    </>
                  )}
                </button>
              </div>
              <dd className="mt-1.5">
                <code className="block text-[12.5px] leading-[1.6] text-[var(--ink-secondary)]">
                  {fingerprint}
                </code>
              </dd>
            </div>
          )}
        </dl>

        <div className="mt-8 flex flex-wrap gap-6 font-mono text-[11.5px] uppercase tracking-[0.08em]">
          <a
            href="/api/version"
            className="inline-flex items-center gap-1.5 text-[var(--accent-rose)] hover:text-[var(--ink-primary)]"
          >
            <span>Raw version JSON</span>
            <ExternalLink size={13} aria-hidden="true" />
          </a>
          <a
            href="/.well-known/assetlinks.json"
            className="inline-flex items-center gap-1.5 text-[var(--accent-copper)] hover:text-[var(--ink-primary)]"
          >
            <span>Raw assetlinks.json</span>
            <ExternalLink size={13} aria-hidden="true" />
          </a>
        </div>
      </section>
    </div>
  );
}
