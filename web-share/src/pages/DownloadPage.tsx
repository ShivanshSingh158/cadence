import { ArrowLeft, Download, ExternalLink, ShieldCheck } from 'lucide-react';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';
import { AnimatedCopyButton } from '../components/ui/AnimatedCopyButton';
import { BlurFade } from '../components/ui/BlurFade';
import { MagneticButton } from '../components/ui/MagneticButton';
import { MaskReveal } from '../components/ui/MaskReveal';
import { ScrollTimelineLine } from '../components/ui/ScrollTimelineLine';

const OPEN_APP_INTENT =
  'intent://#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;package=com.oshostream.music;end';

interface DownloadPageProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
  onAnnounce: (msg: string) => void;
}

export function DownloadPage({ release, onNavigate, onAnnounce }: DownloadPageProps) {
  const dateLabel = formatReleaseDate(release.releaseDate);
  const items = release.changelog?.[0]?.items ?? ['Performance improvements and bug fixes'];
  const arm64Variant = release.variants?.['arm64-v8a'];
  const universalVariant =
    release.variants?.['universal'] ??
    (release.apkUrl && !/arm64|armeabi|x86/i.test(release.apkUrl)
      ? { apkUrl: release.apkUrl, sizeMb: release.sizeMb, sha256: release.sha256 }
      : undefined);
  const isArm64Only = Boolean(!universalVariant && /arm64/i.test(arm64Variant?.apkUrl || release.apkUrl || ''));
  const patchSizeLabel = release.patches?.[0]?.sizeMb ? `~${release.patches[0].sizeMb} MB` : 'a small delta patch';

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
          <BlurFade delay={0}>
            <div className="font-mono-meta inline-flex items-center gap-2 text-[12px] font-semibold uppercase text-[#c084fc]">
              <ShieldCheck size={16} strokeWidth={2.2} className="text-[#1ed760]" aria-hidden="true" />
              <span>
                Signed Android release · v{release.latestVersionName}
              </span>
            </div>
          </BlurFade>

          <h1
            id="main-heading"
            tabIndex={-1}
            className="mt-4 text-[clamp(36px,5.6vw,60px)] font-extrabold leading-[1.03] tracking-[-0.04em] text-[#ffffff] focus:outline-none"
          >
            <MaskReveal lines={[{ text: 'Download Cadence Music' }]} />
          </h1>

          <BlurFade delay={0.06}>
            <p className="mt-4 max-w-[56ch] text-[17px] leading-[1.6] text-[#c4c0d2]">
              {release.message}
            </p>

            <div className="font-mono-meta mt-4 flex flex-wrap items-center gap-2 text-[12.5px] uppercase text-[#9b96ad]">
              <span>v{release.latestVersionName} · BUILD {release.latestVersionCode}</span>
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
                  className="sheen-pill tactile-press inline-flex min-h-[52px] items-center gap-2.5 rounded-full bg-[#1ed760] px-7 text-[15px] font-bold text-[#000000] transition-[transform,filter] hover:brightness-105"
                >
                  <Download size={18} strokeWidth={2.2} className="-translate-y-[1px]" aria-hidden="true" />
                  <span>{isArm64Only ? 'Download arm64 APK' : 'Download APK'}</span>
                </a>
              </MagneticButton>
              {arm64Variant?.apkUrl && universalVariant?.apkUrl && (
                <a
                  href={universalVariant.apkUrl}
                  rel="noopener noreferrer"
                  className="tactile-press inline-flex min-h-[52px] items-center gap-2 rounded-full border border-[rgba(196,181,253,0.2)] px-6 text-[15px] font-semibold text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.09)]"
                >
                  <span>Universal APK ({universalVariant.sizeMb || release.sizeMb} MB)</span>
                </a>
              )}
              <a
                href={OPEN_APP_INTENT}
                className="tactile-press inline-flex min-h-[52px] items-center gap-2 rounded-full border border-[rgba(196,181,253,0.2)] px-6 text-[15px] font-semibold text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.09)]"
              >
                <span>Open installed app</span>
                <ExternalLink size={15} strokeWidth={2} aria-hidden="true" />
              </a>
            </div>
            <p className="mt-4 max-w-[54ch] text-[13px] leading-[1.55] text-[#9b96ad]">
              {isArm64Only ? (
                <>
                  Current build targets <strong className="text-[#c4c0d2]">arm64-v8a</strong> (most Android phones made after 2018).{' '}
                </>
              ) : (
                <>
                  Modern phones automatically pick the smaller <strong className="text-[#c4c0d2]">arm64-v8a</strong> build when available.{' '}
                </>
              )}
              Already installed? The in-app updater fetches {patchSizeLabel} instead of the full {release.sizeMb} MB APK. Also trackable via{' '}
              <a
                href="https://github.com/ShivanshSingh158/cadence"
                target="_blank"
                rel="noopener noreferrer"
                className="font-semibold text-[#1ed760] hover:text-[#ffffff]"
              >
                Obtainium
              </a>.
            </p>
          </BlurFade>

          {/* Scannable desktop-to-phone APK QR handoff */}
          <BlurFade delay={0.1}>
            <div className="mt-8 inline-flex items-center gap-4 rounded-2xl border border-[rgba(196,181,253,0.16)] bg-[#111018] p-3.5 pr-5">
              <div className="h-[92px] w-[92px] shrink-0 overflow-hidden rounded-xl bg-[#ffffff] p-1.5 shadow-[0_8px_20px_rgba(0,0,0,0.45)]">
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
          </BlurFade>

          <BlurFade delay={0.12}>
            <div className="mt-12 border-t border-[rgba(255,255,255,0.12)] pt-8">
              <h2 className="text-[16px] font-bold text-[#ffffff]">Quick install steps</h2>
              <ScrollTimelineLine className="mt-5 pl-6" lineOffsetClassName="left-[5px]">
                <div className="space-y-4">
                  {[
                    ['01', 'Tap Download APK above to save the signed Android build.'],
                    ['02', 'Open the downloaded file and allow Install unknown apps if prompted.'],
                    ['03', 'Tap Update — your playlists, likes, and offline music stay intact.'],
                  ].map(([num, text]) => (
                    <div key={num} className="relative flex gap-4 text-[15px] leading-[1.55] text-[#b3b3b3]">
                      <span className="shrink-0 font-bold text-[#1ed760] tabular-slashed">{num}</span>
                      <span>{text}</span>
                    </div>
                  ))}
                </div>
              </ScrollTimelineLine>
            </div>
          </BlurFade>
        </div>

        <BlurFade delay={0.12}>
          <div
            className="relative overflow-hidden rounded-[26px] border border-[rgba(196,181,253,0.14)] bg-[#111018] p-7"
            style={{ boxShadow: 'var(--shadow-neutral)' }}
          >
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
                <div className="mt-7 border-t border-[rgba(196,181,253,0.12)] pt-6">
                  <div className="flex items-center justify-between gap-3">
                    <span className="font-mono-meta text-[11.5px] font-semibold uppercase text-[#c4c0d2]">
                      SHA-256 checksum
                    </span>
                    <AnimatedCopyButton
                      value={release.sha256}
                      announceLabel="SHA-256 checksum"
                      onAnnounce={onAnnounce}
                    />
                  </div>
                  <div className="mt-2.5 overflow-x-auto rounded-[14px] border border-[rgba(196,181,253,0.12)] bg-[#0c0b12] px-3.5 py-2.5">
                    <code className="block break-all text-[12px] leading-[1.6] text-[#c4c0d2]">
                      {release.sha256}
                    </code>
                  </div>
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
        </BlurFade>
      </div>
    </div>
  );
}
