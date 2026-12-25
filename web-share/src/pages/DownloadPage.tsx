import { useState } from 'react';
import { ArrowLeft, ArrowRight, Check, Copy, ExternalLink } from 'lucide-react';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';

const OPEN_APP_INTENT =
  'intent://#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;package=com.oshostream.music;end';

interface DownloadPageProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
  onAnnounce: (msg: string) => void;
}

export function DownloadPage({ release, onNavigate, onAnnounce }: DownloadPageProps) {
  const [copied, setCopied] = useState(false);
  const dateLabel = formatReleaseDate(release.releaseDate);
  const items = release.changelog?.[0]?.items ?? ['Performance improvements and bug fixes'];

  const copyChecksum = () => {
    if (!release.sha256 || !navigator.clipboard) return;
    navigator.clipboard
      .writeText(release.sha256)
      .then(() => {
        setCopied(true);
        onAnnounce('SHA-256 checksum copied to clipboard.');
        window.setTimeout(() => setCopied(false), 1800);
      })
      .catch(() => onAnnounce('Could not copy checksum.'));
  };

  return (
    <div className="mx-auto min-h-[calc(100svh-120px)] max-w-[1160px] px-5 pt-28 pb-16 sm:px-8">
      <AppLink
        href="/"
        onNavigate={onNavigate}
        className="mb-10 inline-flex items-center gap-2 font-mono text-[11.5px] font-medium tracking-[0.1em] text-[var(--ink-muted)] uppercase transition-colors hover:text-[var(--ink-primary)]"
      >
        <ArrowLeft size={14} aria-hidden="true" />
        <span>Back to home</span>
      </AppLink>

      <div className="grid grid-cols-1 items-start gap-12 lg:grid-cols-12">
        <div className="lg:col-span-7">
          <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--accent-rose)] uppercase tabular-slashed">
            V{release.latestVersionName} · BUILD {release.latestVersionCode} · {release.sizeMb} MB
            {dateLabel ? ` · ${dateLabel}` : ''}
          </div>

          <h1
            id="main-heading"
            tabIndex={-1}
            className="mt-4 text-[clamp(36px,5.8vw,64px)] font-extrabold leading-[1.03] tracking-[-0.04em] text-[var(--ink-primary)] focus:outline-none"
          >
            Download Cadence Music.
          </h1>

          <p className="mt-4 max-w-[54ch] text-[16.5px] leading-[1.6] text-[var(--ink-muted)]">
            {release.message}
          </p>

          <div className="mt-9 flex flex-wrap items-center gap-3.5">
            <a href="/download?direct=1" className="studio-btn studio-btn-primary group">
              <span className="btn-dot h-1.5 w-1.5 rounded-full bg-[var(--accent-rose)]" aria-hidden="true" />
              <span>Download APK</span>
              <ArrowRight
                size={14}
                className="transition-transform group-hover:translate-x-1"
                aria-hidden="true"
              />
            </a>

            <a href={OPEN_APP_INTENT} className="studio-btn">
              <span>Open installed app</span>
              <ExternalLink size={13} aria-hidden="true" />
            </a>
          </div>

          <div className="mt-14 border-t border-[var(--line-subtle)] pt-8">
            <h2 className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
              Install steps
            </h2>
            <div className="mt-5 space-y-4">
              {[
                ['01', 'Tap Download APK above to save the signed Android release.'],
                ['02', 'Open the file and allow Install unknown apps if Android prompts you.'],
                ['03', 'Tap Update — your playlists, likes, and offline music stay intact.'],
              ].map(([num, text]) => (
                <div key={num} className="flex gap-4 text-[15px] leading-[1.58] text-[var(--ink-secondary)]">
                  <span className="shrink-0 font-mono text-[12px] text-[var(--accent-copper)] tabular-slashed">
                    {num}
                  </span>
                  <span>{text}</span>
                </div>
              ))}
            </div>
          </div>
        </div>

        <div className="rounded-[16px] border border-[var(--line-default)] bg-[var(--bg-elevated)] p-7 lg:col-span-5">
          <h2 className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--accent-rose)] uppercase">
            What’s new in v{release.latestVersionName}
          </h2>
          <ul className="mt-5 flex flex-col gap-3">
            {items.map((item) => (
              <li
                key={item}
                className="relative pl-5 text-[14px] leading-[1.58] text-[var(--ink-secondary)]"
              >
                <span
                  aria-hidden="true"
                  className="absolute left-0 top-[0.68em] h-1.5 w-1.5 rounded-full bg-[var(--accent-copper)]"
                />
                {item}
              </li>
            ))}
          </ul>

          {release.sha256 && (
            <div className="mt-7 border-t border-[var(--line-subtle)] pt-6">
              <div className="flex items-center justify-between gap-3">
                <span className="font-mono text-[11px] font-medium tracking-[0.12em] text-[var(--ink-muted)] uppercase">
                  SHA-256 Checksum
                </span>
                <button
                  type="button"
                  onClick={copyChecksum}
                  className="inline-flex items-center gap-1.5 font-mono text-[11px] font-medium tracking-[0.08em] text-[var(--accent-rose)] uppercase hover:text-[var(--ink-primary)]"
                >
                  {copied ? (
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
              <code className="mt-2.5 block text-[12px] leading-[1.6] text-[var(--ink-muted)]">
                {release.sha256}
              </code>
            </div>
          )}

          <div className="mt-6 flex flex-wrap gap-6 border-t border-[var(--line-subtle)] pt-5 font-mono text-[11.5px] uppercase tracking-[0.08em]">
            <AppLink
              href="/changelog"
              onNavigate={onNavigate}
              className="text-[var(--accent-rose)] hover:text-[var(--ink-primary)]"
            >
              Full changelog →
            </AppLink>
            <AppLink
              href="/verify"
              onNavigate={onNavigate}
              className="text-[var(--accent-copper)] hover:text-[var(--ink-primary)]"
            >
              Verify &amp; links →
            </AppLink>
          </div>
        </div>
      </div>
    </div>
  );
}
