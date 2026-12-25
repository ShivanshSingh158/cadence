import { useRef } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { ArrowRight } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { VERIFIED_RELEASES, type ReleaseManifest } from '../../data/siteContent';
import { formatReleaseDate } from '../../hooks/useReleaseManifest';
import { AppLink } from '../AppLink';

interface ReleaseTimelineChapterProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
}

export function ReleaseTimelineChapter({
  release,
  onNavigate,
}: ReleaseTimelineChapterProps) {
  const trackRef = useRef<HTMLDivElement>(null);
  const mobileRef = useRef<HTMLDivElement>(null);
  const { prefersReduced } = useMotionPlayback();

  // Merge latest live version into the final node
  const items = VERIFIED_RELEASES.map((item, idx) =>
    idx === VERIFIED_RELEASES.length - 1
      ? {
          ...item,
          version: release.latestVersionName,
          build: release.latestVersionCode,
          date: formatReleaseDate(release.releaseDate) || item.date,
          note: release.message || item.note,
        }
      : item
  );

  // Desktop pinned horizontal scroll
  const { scrollYProgress } = useScroll({
    target: trackRef,
    offset: ['start start', 'end end'],
  });
  const x = useTransform(scrollYProgress, [0, 1], ['0%', '-58%']);
  const lineScale = useTransform(scrollYProgress, [0, 1], [0, 1]);

  // Mobile vertical scroll-drawn line
  const { scrollYProgress: mobileProgress } = useScroll({
    target: mobileRef,
    offset: ['start 75%', 'end 65%'],
  });
  const mobileLine = useTransform(mobileProgress, [0, 1], [0, 1]);

  return (
    <section id="releases" className="w-full">
      {/* Desktop pinned horizontal scroll timeline */}
      <div
        ref={trackRef}
        className={`relative hidden lg:block ${prefersReduced ? 'py-24' : 'h-[260vh]'}`}
      >
        <div
          className={`${
            prefersReduced
              ? 'px-8'
              : 'sticky top-0 flex h-[100svh] flex-col justify-center overflow-hidden'
          }`}
        >
          <div className="mx-auto mb-12 flex w-full max-w-[1160px] items-end justify-between px-8">
            <div>
              <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
                04 / RELEASES
              </div>
              <h2 className="mt-3 text-[clamp(30px,4.2vw,48px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[var(--ink-primary)]">
                Built in the open, update by update.
              </h2>
            </div>

            <AppLink
              href="/changelog"
              onNavigate={onNavigate}
              className="group inline-flex items-center gap-2 font-mono text-[11.5px] font-medium tracking-[0.1em] text-[var(--accent-rose)] uppercase hover:text-[var(--ink-primary)]"
            >
              <span>Full changelog</span>
              <ArrowRight
                size={14}
                className="transition-transform group-hover:translate-x-1"
                aria-hidden="true"
              />
            </AppLink>
          </div>

          <div className="relative w-full overflow-x-clip">
            <motion.div
              style={prefersReduced ? undefined : { x }}
              className={`relative flex w-max items-center gap-8 px-[calc(max(32px,50vw-580px))] ${
                prefersReduced ? 'flex-wrap' : ''
              }`}
            >
              {/* Horizontal track spine behind nodes */}
              <div
                aria-hidden="true"
                className="pointer-events-none absolute left-0 right-0 top-1/2 h-px -translate-y-1/2 bg-[var(--line-subtle)]"
              >
                <motion.div
                  className="h-full origin-left"
                  style={{
                    scaleX: prefersReduced ? 1 : lineScale,
                    background: 'var(--accent-gradient)',
                  }}
                />
              </div>

              {items.map((rel, idx) => {
                const top = idx % 2 === 0;
                return (
                  <div
                    key={rel.version}
                    className="relative flex h-[420px] w-[320px] shrink-0 flex-col justify-center"
                  >
                    {/* Glowing timeline node */}
                    <span
                      aria-hidden="true"
                      className={`absolute left-8 top-1/2 z-10 h-3 w-3 -translate-y-1/2 rounded-full ${
                        rel.live
                          ? 'bg-[var(--accent-rose)] shadow-[0_0_20px_rgba(244,114,182,0.9)]'
                          : 'border border-[var(--accent-copper)] bg-[#09070a]'
                      }`}
                    />

                    {/* Vertical connector stem */}
                    <span
                      aria-hidden="true"
                      className={`absolute left-[37px] w-px bg-[var(--line-default)] ${
                        top ? 'bottom-1/2 h-8' : 'top-1/2 h-8'
                      }`}
                    />

                    <article
                      className={`group rounded-[14px] border bg-[var(--bg-elevated)] p-6 transition-[transform,border-color,box-shadow] duration-200 hover:-translate-y-1 hover:border-[var(--line-strong)] ${
                        top ? 'mb-[196px]' : 'mt-[196px]'
                      } ${
                        rel.live
                          ? 'border-[var(--line-strong)] shadow-[0_18px_44px_rgba(244,114,182,0.14)]'
                          : 'border-[var(--line-subtle)]'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2 font-mono text-[11px] tabular-slashed">
                        <span className={rel.live ? 'text-[var(--accent-rose)]' : 'text-[var(--accent-copper)]'}>
                          v{rel.version}
                        </span>
                        <span className="text-[var(--ink-muted)]">
                          {rel.date} · {rel.tag}
                        </span>
                      </div>
                      <h3 className="mt-3 text-[17px] font-bold text-[var(--ink-primary)]">
                        Build {rel.build}
                      </h3>
                      <p className="mt-2 text-[13.5px] leading-[1.55] text-[var(--ink-muted)]">
                        {rel.note}
                      </p>
                    </article>
                  </div>
                );
              })}
            </motion.div>
          </div>
        </div>
      </div>

      {/* Mobile / Tablet clean vertical timeline */}
      <div
        ref={mobileRef}
        className="mx-auto w-full max-w-[1160px] px-5 py-20 sm:px-8 lg:hidden"
      >
        <div className="mb-12">
          <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
            04 / RELEASES
          </div>
          <h2 className="mt-3 text-[clamp(28px,6vw,44px)] font-extrabold leading-[1.08] tracking-[-0.035em] text-[var(--ink-primary)]">
            Built in the open, update by update.
          </h2>
        </div>

        <div className="relative pl-8">
          <div
            aria-hidden="true"
            className="pointer-events-none absolute bottom-2 left-[5px] top-2 w-px bg-[var(--line-subtle)]"
          >
            <motion.div
              className="h-full w-full origin-top"
              style={{
                scaleY: prefersReduced ? 1 : mobileLine,
                background: 'var(--accent-gradient)',
              }}
            />
          </div>

          <div className="flex flex-col gap-6">
            {[...items].reverse().map((rel) => (
              <article
                key={rel.version}
                className={`relative rounded-[14px] border bg-[var(--bg-elevated)] p-5 ${
                  rel.live ? 'border-[var(--line-strong)]' : 'border-[var(--line-subtle)]'
                }`}
              >
                <span
                  aria-hidden="true"
                  className={`absolute -left-[32px] top-6 h-2.5 w-2.5 rounded-full ${
                    rel.live
                      ? 'bg-[var(--accent-rose)] shadow-[0_0_16px_rgba(244,114,182,0.85)]'
                      : 'border border-[var(--accent-copper)] bg-[#09070a]'
                  }`}
                />
                <div className="flex flex-wrap items-center justify-between gap-2 font-mono text-[11px] tabular-slashed">
                  <span className={rel.live ? 'text-[var(--accent-rose)]' : 'text-[var(--accent-copper)]'}>
                    v{rel.version} · Build {rel.build}
                  </span>
                  <span className="text-[var(--ink-muted)]">{rel.date}</span>
                </div>
                <p className="mt-2.5 text-[14px] leading-[1.55] text-[var(--ink-secondary)]">
                  {rel.note}
                </p>
              </article>
            ))}
          </div>
        </div>

        <div className="mt-8">
          <AppLink
            href="/changelog"
            onNavigate={onNavigate}
            className="studio-btn"
          >
            <span>Open full changelog</span>
            <ArrowRight size={14} />
          </AppLink>
        </div>
      </div>
    </section>
  );
}
