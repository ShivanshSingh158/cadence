import { ArrowLeft, Download, ExternalLink } from 'lucide-react';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';
import { BlurFade } from '../components/ui/BlurFade';
import { MaskReveal } from '../components/ui/MaskReveal';
import { ScrollTimelineLine } from '../components/ui/ScrollTimelineLine';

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
        className="mb-10 inline-flex items-center gap-2 text-[14px] font-semibold text-[#b3b3b3] transition-colors hover:text-[#ffffff]"
      >
        <ArrowLeft size={16} strokeWidth={2} aria-hidden="true" />
        <span>Back to home</span>
      </AppLink>

      <BlurFade delay={0}>
        <p className="text-[13px] font-semibold text-[#c084fc]">Release notes</p>
      </BlurFade>
      <h1
        id="main-heading"
        tabIndex={-1}
        className="mt-2 text-[clamp(36px,5.6vw,56px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-[#ffffff] focus:outline-none"
      >
        <MaskReveal lines={[{ text: 'Changelog' }]} />
      </h1>
      <BlurFade delay={0.06}>
        <p className="mt-3 text-[17px] leading-[1.55] text-[#b3b3b3]">
          Every update shipped to Cadence Music, straight from our live release feed.
        </p>
      </BlurFade>

      <ScrollTimelineLine className="mt-14 pl-7" lineOffsetClassName="left-0">
        <BlurFade delay={0.1}>
          <article className="relative pb-12">
            <span
              aria-hidden="true"
              className="absolute -left-[33.5px] top-1.5 h-3 w-3 rounded-full bg-[#1ed760] shadow-[0_0_16px_rgba(30,215,96,0.65)]"
            />

            <div className="flex flex-wrap items-center justify-between gap-4">
              <div>
                <h2 className="text-[26px] font-extrabold tracking-[-0.03em] text-[#ffffff] tabular-slashed">
                  v{release.latestVersionName}
                </h2>
                <p className="mt-1 text-[14px] text-[#b3b3b3] tabular-slashed">
                  Build {release.latestVersionCode} · {release.sizeMb} MB
                  {dateLabel ? ` · ${dateLabel}` : ''}
                </p>
              </div>
              <a
                href="/download?direct=1"
                className="inline-flex min-h-[42px] items-center gap-2 rounded-full bg-[#1ed760] px-5 text-[14px] font-bold text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-[0.98]"
              >
                <Download size={15} strokeWidth={2.2} aria-hidden="true" />
                <span>Download</span>
              </a>
            </div>

            <p className="mt-5 text-[15px] leading-[1.6] text-[#d0d0d0]">
              {release.message}
            </p>

            {sections.map((section) => (
              <div key={section.title} className="mt-6">
                <h3 className="text-[14px] font-bold text-[#ffffff]">{section.title}</h3>
                <ul className="mt-3 flex flex-col gap-3">
                  {section.items.map((item) => (
                    <li
                      key={item}
                      className="relative pl-5 text-[15px] leading-[1.58] text-[#b3b3b3]"
                    >
                      <span
                        aria-hidden="true"
                        className="absolute left-1 top-[0.65em] h-1.5 w-1.5 rounded-full bg-[#1ed760]"
                      />
                      {item}
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </article>
        </BlurFade>

        <BlurFade delay={0.14}>
          <article className="relative">
            <span
              aria-hidden="true"
              className="absolute -left-[33.5px] top-2 h-3 w-3 rounded-full border-2 border-[#b3b3b3] bg-[#09080e]"
            />
            <h2 className="text-[20px] font-bold text-[#ffffff]">Earlier releases</h2>
            <p className="mt-2 text-[15px] leading-[1.55] text-[#b3b3b3]">
              Browse all previous signed tags, APKs, and release notes directly on GitHub Releases.
            </p>
            <a
              href="https://github.com/ShivanshSingh158/cadence/releases"
              target="_blank"
              rel="noopener noreferrer"
              className="mt-4 inline-flex items-center gap-2 text-[14px] font-semibold text-[#1ed760] hover:text-[#ffffff]"
            >
              <span>Open GitHub Releases archive</span>
              <ExternalLink size={14} strokeWidth={2.2} aria-hidden="true" />
            </a>
          </article>
        </BlurFade>
      </ScrollTimelineLine>
    </div>
  );
}
