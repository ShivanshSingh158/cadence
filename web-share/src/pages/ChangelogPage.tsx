import { ArrowLeft, Download, ExternalLink } from 'lucide-react';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';

interface ChangelogPageProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
}

export function ChangelogPage({ release, onNavigate }: ChangelogPageProps) {
  const dateLabel = formatReleaseDate(release.releaseDate);
  const sections =
    release.changelog && release.changelog.length > 0
      ? release.changelog
      : [{ title: "What's new", items: ['Performance improvements and bug fixes'] }];

  return (
    <div className="mx-auto min-h-[calc(100svh-160px)] max-w-[820px] px-5 pt-32 pb-24 sm:px-6">
      <AppLink
        href="/"
        onNavigate={onNavigate}
        className="mb-10 inline-flex items-center gap-2 text-[14px] font-semibold text-[#a7a3b8] transition-colors hover:text-[#f8f7fc]"
      >
        <ArrowLeft size={16} strokeWidth={2} aria-hidden="true" />
        <span>Back to home</span>
      </AppLink>

      <h1
        id="main-heading"
        tabIndex={-1}
        className="text-[clamp(36px,5.6vw,56px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-[#f8f7fc] focus:outline-none"
      >
        Changelog
      </h1>
      <p className="mt-3 text-[17px] leading-[1.55] text-[#a7a3b8]">
        Every update shipped to Cadence Music, straight from our live release feed.
      </p>

      <div className="mt-14 border-l border-[rgba(196,181,253,0.18)] pl-7">
        <article className="relative pb-12">
          <span
            aria-hidden="true"
            className="absolute -left-[33px] top-1.5 h-3 w-3 rounded-full bg-[#2dd4bf]"
          />

          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="text-[26px] font-extrabold tracking-[-0.03em] text-[#f8f7fc] tabular-slashed">
                v{release.latestVersionName}
              </h2>
              <p className="mt-1 text-[14px] text-[#a7a3b8] tabular-slashed">
                Build {release.latestVersionCode} · {release.sizeMb} MB
                {dateLabel ? ` · ${dateLabel}` : ''}
              </p>
            </div>
            <a
              href="/download?direct=1"
              className="inline-flex min-h-[42px] items-center gap-2 rounded-full bg-[#2dd4bf] px-5 text-[14px] font-bold text-[#041614] transition-[transform,filter] hover:brightness-105 active:scale-[0.98]"
            >
              <Download size={15} strokeWidth={2.2} aria-hidden="true" />
              <span>Download</span>
            </a>
          </div>

          <p className="mt-5 text-[15px] leading-[1.6] text-[#c7c2d6]">
            {release.message}
          </p>

          {sections.map((section) => (
            <div key={section.title} className="mt-6">
              <h3 className="text-[14px] font-bold text-[#f8f7fc]">{section.title}</h3>
              <ul className="mt-3 flex flex-col gap-3">
                {section.items.map((item) => (
                  <li
                    key={item}
                    className="relative pl-5 text-[15px] leading-[1.58] text-[#a7a3b8]"
                  >
                    <span
                      aria-hidden="true"
                      className="absolute left-1 top-[0.65em] h-1.5 w-1.5 rounded-full bg-[#2dd4bf]"
                    />
                    {item}
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </article>

        <article className="relative">
          <span
            aria-hidden="true"
            className="absolute -left-[33px] top-2 h-3 w-3 rounded-full border-2 border-[#a7a3b8] bg-[#07060b]"
          />
          <h2 className="text-[20px] font-bold text-[#f8f7fc]">Earlier releases</h2>
          <p className="mt-2 text-[15px] leading-[1.55] text-[#a7a3b8]">
            Browse all previous signed tags, APKs, and release notes directly on GitHub Releases.
          </p>
          <a
            href="https://github.com/ShivanshSingh158/cadence/releases"
            target="_blank"
            rel="noopener noreferrer"
            className="mt-4 inline-flex items-center gap-2 text-[14px] font-semibold text-[#2dd4bf] hover:text-[#f8f7fc]"
          >
            <span>Open GitHub Releases archive</span>
            <ExternalLink size={14} strokeWidth={2.2} aria-hidden="true" />
          </a>
        </article>
      </div>
    </div>
  );
}
