import { useEffect, useState } from 'react';
import { ArrowLeft, ExternalLink, ShieldCheck, Smartphone } from 'lucide-react';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';
import { AnimatedCopyButton } from '../components/ui/AnimatedCopyButton';
import { BlurFade } from '../components/ui/BlurFade';
import { MaskReveal } from '../components/ui/MaskReveal';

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
  const dateLabel = formatReleaseDate(release.releaseDate);

  useEffect(() => {
    let active = true;
    fetch('/.well-known/assetlinks.json', { headers: { Accept: 'application/json' } })
      .then((res) => (res.ok ? res.json() : Promise.reject(new Error(`HTTP ${res.status}`))))
      .then((data: AssetLinkEntry[]) => {
        if (!active || !Array.isArray(data)) return;
        const entry =
          data.find((item) => item?.target?.package_name === 'com.oshostream.music') ?? data[0];
        if (!entry?.target) return;
        if (entry.target.package_name) setPackageName(entry.target.package_name);
        const fp = entry.target.sha256_cert_fingerprints?.[0];
        if (fp) setFingerprint(fp);
      })
      .catch(() => {
        // Leave graceful fallback
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="mx-auto min-h-[calc(100svh-160px)] max-w-[920px] px-5 pt-32 pb-24 sm:px-6">
      <AppLink
        href="/"
        onNavigate={onNavigate}
        className="mb-10 inline-flex items-center gap-2 text-[14px] font-semibold text-[#b3b3b3] transition-colors hover:text-[#ffffff]"
      >
        <ArrowLeft size={16} strokeWidth={2} aria-hidden="true" />
        <span>Back to home</span>
      </AppLink>

      <h1
        id="main-heading"
        tabIndex={-1}
        className="text-[clamp(36px,5.6vw,56px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-[#ffffff] focus:outline-none"
      >
        <MaskReveal lines={[{ text: 'Verify & App Links' }]} />
      </h1>
      <BlurFade delay={0.06}>
        <p className="mt-3 max-w-[56ch] text-[17px] leading-[1.6] text-[#c4c0d2]">
          Inspect live release details, copy the official APK checksum, or check Android link settings.
        </p>
      </BlurFade>

      {/* Live Release Verification */}
      <BlurFade delay={0.1}>
        <section className="mt-14 border-t border-[rgba(196,181,253,0.14)] pt-10">
          <div className="flex items-center gap-2.5 text-[#1ed760]">
            <ShieldCheck size={22} strokeWidth={2} aria-hidden="true" />
            <h2 className="text-[22px] font-bold tracking-[-0.02em] text-[#ffffff]">
              Current release check
            </h2>
          </div>

          <dl className="mt-6 grid grid-cols-2 gap-x-8 gap-y-6 sm:grid-cols-4">
            <div>
              <dt className="font-mono-meta text-[11px] uppercase text-[#9b96ad]">Version</dt>
              <dd className="font-mono-meta mt-1 text-[17px] font-bold text-[#ffffff]">
                v{release.latestVersionName}
              </dd>
            </div>
            <div>
              <dt className="font-mono-meta text-[11px] uppercase text-[#9b96ad]">Build code</dt>
              <dd className="font-mono-meta mt-1 text-[17px] font-bold text-[#ffffff]">
                {release.latestVersionCode}
              </dd>
            </div>
            <div>
              <dt className="font-mono-meta text-[11px] uppercase text-[#9b96ad]">Size</dt>
              <dd className="font-mono-meta mt-1 text-[17px] font-bold text-[#ffffff]">
                {release.sizeMb} MB
              </dd>
            </div>
            <div>
              <dt className="font-mono-meta text-[11px] uppercase text-[#9b96ad]">Published</dt>
              <dd className="font-mono-meta mt-1 text-[17px] font-bold text-[#ffffff]">
                {dateLabel || release.releaseDate}
              </dd>
            </div>
          </dl>

          {release.sha256 && (
            <div className="mt-8 border-t border-[rgba(196,181,253,0.08)] pt-6">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <span className="text-[14px] font-semibold text-[#ffffff]">APK SHA-256 checksum</span>
                <AnimatedCopyButton
                  value={release.sha256}
                  label="Copy checksum"
                  announceLabel="APK checksum"
                  onAnnounce={onAnnounce}
                  className="min-h-[36px] px-4"
                />
              </div>
              <p className="mt-2 max-w-[62ch] text-[13.5px] leading-[1.55] text-[#9b96ad]">
                A SHA-256 checksum is a fingerprint of the APK file. If even one byte changes during download or tampering, it won&apos;t match. Compare it with <code className="text-[#c4c0d2]">shasum -a 256</code>, <code className="text-[#c4c0d2]">certutil -hashfile</code>, or Obtainium before installing.
              </p>
              <div className="mt-2.5 overflow-x-auto rounded-[14px] border border-[rgba(196,181,253,0.12)] bg-[#0c0b12] px-3.5 py-2.5">
                <code className="block break-all text-[12.5px] leading-[1.6] text-[#c4c0d2] sm:break-normal sm:whitespace-nowrap">
                  {release.sha256}
                </code>
              </div>
            </div>
          )}

          <div className="mt-8 rounded-[18px] border border-[rgba(196,181,253,0.12)] bg-[#111018] p-5">
            <h3 className="text-[15px] font-bold text-[#ffffff]">How small delta updates (.cadpat) work</h3>
            <p className="mt-2 text-[14px] leading-[1.58] text-[#b3b3b3]">
              Instead of re-downloading the full {release.sizeMb} MB APK every release, Cadence compares your installed APK against a <code className="text-[#c4c0d2]">CADPAT01</code> delta patch (~9 MB), verifies both the base and rebuilt SHA-256 hashes, checks the signing certificate matches your installed app, and falls back to the full APK automatically if anything doesn&apos;t match.
            </p>
          </div>
        </section>
      </BlurFade>

      {/* Android App Links Inspector */}
      <BlurFade delay={0.14}>
        <section className="mt-14 border-t border-[rgba(196,181,253,0.14)] pt-10">
          <div className="flex items-center gap-2.5 text-[#1ed760]">
            <Smartphone size={22} strokeWidth={2} aria-hidden="true" />
            <h2 className="text-[22px] font-bold tracking-[-0.02em] text-[#ffffff]">
              Android App Links
            </h2>
          </div>

          <p className="mt-3 max-w-[56ch] text-[15px] leading-[1.6] text-[#b3b3b3]">
            If shared songs or playlists open in your browser instead of Cadence Music, go to{' '}
            <strong className="text-[#ffffff]">App Info → Open by default → Add links</strong> and enable{' '}
            <code>cadenceplay.vercel.app</code>.
          </p>

          <dl className="mt-6 space-y-5">
            <div>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <dt className="font-mono-meta text-[11px] uppercase text-[#9b96ad]">Package name</dt>
                <AnimatedCopyButton
                  value={packageName}
                  announceLabel="Package name"
                  onAnnounce={onAnnounce}
                />
              </div>
              <dd className="mt-1.5">
                <code className="break-all text-[14px] text-[#ffffff]">{packageName}</code>
              </dd>
            </div>
            {fingerprint && (
              <div>
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <dt className="font-mono-meta text-[11px] uppercase text-[#9b96ad]">Signing certificate fingerprint</dt>
                  <AnimatedCopyButton
                    value={fingerprint}
                    announceLabel="Signing fingerprint"
                    onAnnounce={onAnnounce}
                  />
                </div>
                <dd className="mt-1.5">
                  <div className="overflow-x-auto rounded-[14px] border border-[rgba(196,181,253,0.12)] bg-[#0c0b12] px-3.5 py-2.5">
                    <code className="block break-all text-[12px] leading-[1.6] text-[#c4c0d2]">
                      {fingerprint}
                    </code>
                  </div>
                </dd>
              </div>
            )}
          </dl>

          <div className="mt-8 flex flex-wrap gap-6 text-[14px] font-semibold">
            <a
              href="/api/version"
              className="inline-flex items-center gap-1.5 text-[#1ed760] hover:text-[#ffffff]"
            >
              <span>Raw version JSON</span>
              <ExternalLink size={14} strokeWidth={2} aria-hidden="true" />
            </a>
            <a
              href="/.well-known/assetlinks.json"
              className="inline-flex items-center gap-1.5 text-[#1ed760] hover:text-[#ffffff]"
            >
              <span>Raw assetlinks.json</span>
              <ExternalLink size={14} strokeWidth={2} aria-hidden="true" />
            </a>
          </div>
        </section>
      </BlurFade>
    </div>
  );
}
