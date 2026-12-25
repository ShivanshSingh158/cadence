import { ArrowLeft, ArrowRight, ExternalLink } from 'lucide-react';
import { VERIFIED_RELEASES, type ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from '../components/AppLink';

interface ChangelogPageProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
}

export function ChangelogPage({ release, onNavigate }: ChangelogPageProps) {
  const dateLabel = formatReleaseDate(release.releaseDate);
  const currentItems =
    release.changelog?.[0]?.items ?? ['Performance improvements and bug fixes'];
  const history = [...VERIFIED_RELEASES].reverse().slice(1);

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
        RELEASE HISTORY
      </div>
      <h1
        id="main-heading"
        tabIndex={-1}
        className="mt-3 text-[clamp(36px,5.6vw,60px)] font-extrabold leading-[1.03] tracking-[-0.04em] text-[var(--ink-primary)] focus:outline-none"
      >
        Changelog.
      </h1>
      <p className="mt-3 max-w-[54ch] text-[16.5px] leading-[1.58] text-[var(--ink-muted)]">
        Every shipped update, pulled directly from our release history.
      </p>

      <div className="mt-14 border-l border-[var(--line-default)] pl-7">
        {/* Live latest build */}
        <article className="relative pb-12">
          <span
            aria-hidden="true"
            className="absolute -left-[33px] top-2 h-2.5 w-2.5 rounded-full bg-[var(--accent-rose)] shadow-[0_0_16px_rgba(244,114,182,0.9)]"
          />

          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <div className="font-mono text-[11.5px] tracking-[0.12em] text-[var(--accent-rose)] uppercase tabular-slashed">
                LIVE · BUILD {release.latestVersionCode} · {release.sizeMb} MB
                {dateLabel ? ` · ${dateLabel}` : ''}
              </div>
              <h2 className="mt-1.5 text-[28px] font-extrabold tracking-[-0.03em] text-[var(--ink-primary)] tabular-slashed">
                v{release.latestVersionName}
              </h2>
            </div>

            <a href="/download?direct=1" className="studio-btn studio-btn-primary group !min-h-[40px]">
              <span className="btn-dot h-1.5 w-1.5 rounded-full bg-[var(--accent-rose)]" aria-hidden="true" />
              <span>Download</span>
              <ArrowRight
                size={13}
                className="transition-transform group-hover:translate-x-0.5"
                aria-hidden="true"
              />
            </a>
          </div>

          <p className="mt-4 text-[15px] leading-[1.6] text-[var(--ink-secondary)]">
            {release.message}
          </p>

          <ul className="mt-5 flex flex-col gap-2.5">
            {currentItems.map((item) => (
              <li
                key={item}
                className="relative pl-5 text-[14.5px] leading-[1.58] text-[var(--ink-muted)]"
              >
                <span
                  aria-hidden="true"
                  className="absolute left-0 top-[0.68em] h-1.5 w-1.5 rounded-full bg-[var(--accent-copper)]"
                />
                {item}
              </li>
            ))}
          </ul>
        </article>

        {/* Historical verified releases */}
        {history.map((rel) => (
          <article key={rel.version} className="relative border-t border-[var(--line-subtle)] py-8">
            <span
              aria-hidden="true"
              className="absolute -left-[32px] top-10 h-2 w-2 rounded-full border border-[var(--accent-copper)] bg-[#09070a]"
            />
            <div className="font-mono text-[11.5px] tracking-[0.1em] text-[var(--ink-muted)] uppercase tabular-slashed">
              <span className="text-[var(--accent-copper)]">v{rel.version}</span> · BUILD {rel.build} · {rel.date} · {rel.tag}
            </div>
            <p className="mt-2.5 text-[15px] leading-[1.58] text-[var(--ink-secondary)]">
              {rel.note}
            </p>
          </article>
        ))}

        <div className="border-t border-[var(--line-subtle)] pt-8">
          <a
            href="https://github.com/ShivanshSingh158/cadence/releases"
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 font-mono text-[12px] font-medium tracking-[0.08em] text-[var(--accent-rose)] uppercase hover:text-[var(--ink-primary)]"
          >
            <span>Open GitHub Releases archive</span>
            <ExternalLink size={13} aria-hidden="true" />
          </a>
        </div>
      </div>
    </div>
  );
}
