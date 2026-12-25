import { useEffect, useState } from 'react';
import { ArrowLeft, Check, Copy, ExternalLink, ShieldCheck, Smartphone } from 'lucide-react';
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
  const [copiedKey, setCopiedKey] = useState<string>('');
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
      .catch(() => {
        // Leave graceful fallback
      });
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
    <div className="mx-auto min-h-[calc(100svh-160px)] max-w-[920px] px-5 pt-32 pb-24 sm:px-6">
      <AppLink
        href="/"
        onNavigate={onNavigate}
        className="mb-10 inline-flex items-center gap-2 text-[14px] font-semibold text-[#b3b3b3] transition-colors hover:text-[#ffffff]"
      >
        <ArrowLeft size={16} strokeWidth={2} aria-hidden="true" />
        <span>Back to home</span>
      </AppLink>

      <p className="text-[13px] font-semibold text-[#c084fc]">Trust &amp; links</p>
      <h1
        id="main-heading"
        tabIndex={-1}
        className="mt-2 text-[clamp(36px,5.6vw,56px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-[#ffffff] focus:outline-none"
      >
        Verify &amp; App Links
      </h1>
      <p className="mt-3 max-w-[600px] text-[17px] leading-[1.55] text-[#b3b3b3]">
        Inspect live release details, copy the official APK checksum, or check Android link settings.
      </p>

      {/* Live Release Verification */}
      <section className="mt-14 border-t border-[rgba(255,255,255,0.12)] pt-10">
        <div className="flex items-center gap-2.5 text-[#1ed760]">
          <ShieldCheck size={22} strokeWidth={2} aria-hidden="true" />
          <h2 className="text-[22px] font-bold tracking-[-0.02em] text-[#ffffff]">
            Current release check
          </h2>
        </div>

        <dl className="mt-6 grid grid-cols-2 gap-x-8 gap-y-6 sm:grid-cols-4">
          <div>
            <dt className="text-[13px] text-[#b3b3b3]">Version</dt>
            <dd className="mt-1 text-[18px] font-bold text-[#ffffff] tabular-slashed">
              v{release.latestVersionName}
            </dd>
          </div>
          <div>
            <dt className="text-[13px] text-[#b3b3b3]">Build code</dt>
            <dd className="mt-1 text-[18px] font-bold text-[#ffffff] tabular-slashed">
              {release.latestVersionCode}
            </dd>
          </div>
          <div>
            <dt className="text-[13px] text-[#b3b3b3]">Size</dt>
            <dd className="mt-1 text-[18px] font-bold text-[#ffffff] tabular-slashed">
              {release.sizeMb} MB
            </dd>
          </div>
          <div>
            <dt className="text-[13px] text-[#b3b3b3]">Published</dt>
            <dd className="mt-1 text-[18px] font-bold text-[#ffffff] tabular-slashed">
              {dateLabel || release.releaseDate}
            </dd>
          </div>
        </dl>

        {release.sha256 && (
          <div className="mt-8 border-t border-[rgba(255,255,255,0.08)] pt-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <span className="text-[14px] font-semibold text-[#ffffff]">APK SHA-256 checksum</span>
              <button
                type="button"
                onClick={() => copyValue('sha', release.sha256 || '', 'APK checksum')}
                className="inline-flex min-h-[36px] items-center gap-1.5 rounded-full border border-[rgba(255,255,255,0.18)] px-4 text-[12px] font-semibold text-[#ffffff] hover:bg-[rgba(255,255,255,0.09)]"
              >
                {copiedKey === 'sha' ? (
                  <>
                    <Check size={13} className="text-[#1ed760]" aria-hidden="true" />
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
            <code className="mt-2.5 block text-[13px] leading-[1.6] text-[#b3b3b3]">
              {release.sha256}
            </code>
          </div>
        )}
      </section>

      {/* Android App Links Inspector */}
      <section className="mt-14 border-t border-[rgba(255,255,255,0.12)] pt-10">
        <div className="flex items-center gap-2.5 text-[#1ed760]">
          <Smartphone size={22} strokeWidth={2} aria-hidden="true" />
          <h2 className="text-[22px] font-bold tracking-[-0.02em] text-[#ffffff]">
            Android App Links
          </h2>
        </div>

        <p className="mt-3 max-w-[600px] text-[15px] leading-[1.55] text-[#b3b3b3]">
          If shared songs or playlists open in your browser instead of Cadence Music, go to{' '}
          <strong className="text-[#ffffff]">App Info → Open by default → Add links</strong> and enable{' '}
          <code>cadenceplay.vercel.app</code>.
        </p>

        <dl className="mt-6 space-y-5">
          <div>
            <dt className="text-[13px] text-[#b3b3b3]">Package name</dt>
            <dd className="mt-1">
              <code className="text-[14px] text-[#ffffff]">{packageName}</code>
            </dd>
          </div>
          {fingerprint && (
            <div>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <dt className="text-[13px] text-[#b3b3b3]">Signing certificate fingerprint</dt>
                <button
                  type="button"
                  onClick={() => copyValue('fp', fingerprint, 'Signing fingerprint')}
                  className="inline-flex min-h-[34px] items-center gap-1.5 rounded-full border border-[rgba(255,255,255,0.18)] px-3.5 text-[12px] font-semibold text-[#ffffff] hover:bg-[rgba(255,255,255,0.09)]"
                >
                  {copiedKey === 'fp' ? (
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
              <dd className="mt-1.5">
                <code className="block text-[12.5px] leading-[1.6] text-[#b3b3b3]">
                  {fingerprint}
                </code>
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
    </div>
  );
}
