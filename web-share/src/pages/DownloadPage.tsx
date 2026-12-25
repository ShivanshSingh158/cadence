import { useState } from 'react';
import { ArrowLeft, Check, Copy, Download, ExternalLink, ShieldCheck } from 'lucide-react';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';
import { BorderBeam } from '../components/ui/BorderBeam';
import { MagneticButton } from '../components/ui/MagneticButton';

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
    <div className="mx-auto min-h-[calc(100svh-160px)] max-w-[1160px] px-5 pt-32 pb-24 sm:px-6">
      <AppLink
        href="/"
        onNavigate={onNavigate}
        className="mb-10 inline-flex items-center gap-2 text-[14px] font-semibold text-[#b3b3b3] transition-colors hover:text-[#ffffff]"
      >
        <ArrowLeft size={16} strokeWidth={2} aria-hidden="true" />
        <span>Back to home</span>
      </AppLink>

      <div className="grid grid-cols-1 items-start gap-12 lg:grid-cols-[1.05fr_0.95fr]">
        <div>
          <div className="inline-flex items-center gap-2 text-[14px] font-semibold text-[#c084fc] tabular-slashed">
            <ShieldCheck size={17} strokeWidth={2.2} className="text-[#1ed760]" aria-hidden="true" />
            <span>
              Signed Android release · v{release.latestVersionName}
            </span>
          </div>

          <h1
            id="main-heading"
            tabIndex={-1}
            className="mt-4 text-[clamp(36px,5.6vw,60px)] font-extrabold leading-[1.03] tracking-[-0.04em] text-[#ffffff] focus:outline-none"
          >
            Download Cadence Music
          </h1>

          <p className="mt-4 max-w-[520px] text-[17px] leading-[1.58] text-[#b3b3b3]">
            {release.message}
          </p>

          <div className="mt-4 flex flex-wrap items-center gap-2 text-[14px] font-medium text-[#b3b3b3] tabular-slashed">
            <span>Version {release.latestVersionName} ({release.latestVersionCode})</span>
            <span aria-hidden="true">·</span>
            <span>{release.sizeMb} MB</span>
            {dateLabel && (
              <>
                <span aria-hidden="true">·</span>
                <span>{dateLabel}</span>
              </>
            )}
          </div>

          <div className="mt-8 flex flex-wrap items-center gap-3.5">
            <MagneticButton>
              <a
                href="/download?direct=1"
                className="sheen-pill inline-flex min-h-[52px] items-center gap-2.5 rounded-full bg-[#1ed760] px-7 text-[15px] font-bold text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-[0.98]"
              >
                <Download size={18} strokeWidth={2.2} aria-hidden="true" />
                <span>Download APK</span>
              </a>
            </MagneticButton>
            <a
              href={OPEN_APP_INTENT}
              className="inline-flex min-h-[52px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.18)] px-6 text-[15px] font-semibold text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.09)]"
            >
              <span>Open installed app</span>
              <ExternalLink size={15} strokeWidth={2} aria-hidden="true" />
            </a>
          </div>

          {/* Scannable desktop-to-phone APK QR handoff */}
          <div className="mt-8 inline-flex items-center gap-4 rounded-2xl border border-[rgba(192,132,252,0.2)] bg-[#111018]/90 p-3.5 pr-5">
            <div className="h-[92px] w-[92px] shrink-0 overflow-hidden rounded-xl bg-[#ffffff] p-1.5 shadow-[0_8px_24px_rgba(168,85,247,0.22)]">
              <img
                src="/download-qr.svg"
                alt="QR code to download Cadence Music APK directly on Android"
                width={80}
                height={80}
                className="h-full w-full object-contain"
              />
            </div>
            <div>
              <div className="text-[14px] font-bold text-[#ffffff]">Scan on your phone</div>
              <p className="mt-1 max-w-[200px] text-[12.5px] leading-[1.45] text-[#b3b3b3]">
                Point your Android camera here to grab the direct APK download.
              </p>
            </div>
          </div>

          <div className="mt-12 space-y-5 border-t border-[rgba(255,255,255,0.12)] pt-8">
            <h2 className="text-[16px] font-bold text-[#ffffff]">Quick install steps</h2>
            <div className="space-y-4">
              {[
                ['01', 'Tap Download APK above to save the signed Android build.'],
                ['02', 'Open the downloaded file and allow Install unknown apps if prompted.'],
                ['03', 'Tap Update — your playlists, likes, and offline music stay intact.'],
              ].map(([num, text]) => (
                <div key={num} className="flex gap-4 text-[15px] leading-[1.55] text-[#b3b3b3]">
                  <span className="shrink-0 font-bold text-[#1ed760] tabular-slashed">{num}</span>
                  <span>{text}</span>
                </div>
              ))}
            </div>
          </div>
        </div>

        <div
          className="relative overflow-hidden rounded-[26px] border border-[rgba(255,255,255,0.16)] bg-[#111018] p-7"
          style={{ boxShadow: 'var(--shadow-violet)' }}
        >
          <BorderBeam durationSeconds={9} />
          <div className="relative z-10">
            <h2 className="text-[18px] font-bold text-[#ffffff]">What’s new in v{release.latestVersionName}</h2>
            <ul className="mt-5 flex flex-col gap-3">
              {items.map((item) => (
                <li
                  key={item}
                  className="relative pl-5 text-[14px] leading-[1.55] text-[#b3b3b3]"
                >
                  <span
                    aria-hidden="true"
                    className="absolute left-1 top-[0.62em] h-1.5 w-1.5 rounded-full bg-[#1ed760]"
                  />
                  {item}
                </li>
              ))}
            </ul>

            {release.sha256 && (
              <div className="mt-7 border-t border-[rgba(255,255,255,0.12)] pt-6">
                <div className="flex items-center justify-between gap-3">
                  <span className="text-[13px] font-semibold text-[#ffffff]">
                    SHA-256 checksum
                  </span>
                  <button
                    type="button"
                    onClick={copyChecksum}
                    className="inline-flex min-h-[34px] items-center gap-1.5 rounded-full border border-[rgba(255,255,255,0.18)] px-3.5 text-[12px] font-semibold text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.09)]"
                  >
                    {copied ? (
                      <>
                        <Check size={13} className="text-[#1ed760]" aria-hidden="true" />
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
                <code className="mt-2.5 block text-[12px] leading-[1.6] text-[#b3b3b3]">
                  {release.sha256}
                </code>
              </div>
            )}

            <div className="mt-6 flex flex-wrap gap-5 border-t border-[rgba(255,255,255,0.12)] pt-5 text-[13px] font-semibold">
              <AppLink
                href="/changelog"
                onNavigate={onNavigate}
                className="text-[#1ed760] hover:text-[#ffffff]"
              >
                View changelog
              </AppLink>
              <AppLink
                href="/verify"
                onNavigate={onNavigate}
                className="text-[#1ed760] hover:text-[#ffffff]"
              >
                Verify &amp; App Links
              </AppLink>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
