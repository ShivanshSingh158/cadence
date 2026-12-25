import { useRef } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { ArrowRight } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { VERIFIED_RELEASES, type ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from './AppLink';
import { MaskReveal } from './ui/MaskReveal';

interface ReleaseTimelineProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
}

export function ReleaseTimeline({ release, onNavigate }: ReleaseTimelineProps) {
  const trackRef = useRef<HTMLDivElement>(null);
  const mobileRef = useRef<HTMLDivElement>(null);
  const { prefersReduced } = useMotionPlayback();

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

  const { scrollYProgress } = useScroll({
    target: trackRef,
    offset: ['start start', 'end end'],
  });
  const x = useTransform(scrollYProgress, [0, 1], ['0%', '-56%']);
  const lineScale = useTransform(scrollYProgress, [0, 1], [0, 1]);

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
        className={`relative hidden lg:block ${prefersReduced ? 'py-24' : 'h-[240vh]'}`}
      >
        <div
          className={`${
            prefersReduced
              ? 'px-8'
              : 'sticky top-0 flex h-[100svh] flex-col justify-center overflow-hidden'
          }`}
        >
          <div className="mx-auto mb-12 flex w-full max-w-[1160px] items-end justify-between px-6">
            <div>
              <p className="text-[13px] font-semibold text-[#1ed760]">Release history</p>
              <h2 className="mt-2.5 text-[clamp(30px,4.2vw,48px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
                <MaskReveal
                  inView
                  lines={[{ text: 'Built in the open, update by update.', accent: true }]}
                />
              </h2>
            </div>

            <AppLink
              href="/changelog"
              onNavigate={onNavigate}
              className="group inline-flex items-center gap-2 text-[14px] font-semibold text-[#1ed760] hover:text-[#ffffff]"
            >
              <span>Full changelog</span>
              <ArrowRight
                size={15}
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
              <div
                aria-hidden="true"
                className="pointer-events-none absolute left-0 right-0 top-1/2 h-[2px] -translate-y-1/2 bg-[rgba(255, 255, 255,0.12)]"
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
                    className="relative flex h-[400px] w-[320px] shrink-0 flex-col justify-center"
                  >
                    <span
                      aria-hidden="true"
                      className={`absolute left-8 top-1/2 z-10 h-3 w-3 -translate-y-1/2 rounded-full ${
                        rel.live
                          ? 'bg-[#1ed760] shadow-[0_0_20px_rgba(30, 215, 96,0.9)]'
                          : 'border-2 border-[#1db954] bg-[#121212]'
                      }`}
                    />
                    <span
                      aria-hidden="true"
                      className={`absolute left-[37px] w-px bg-[rgba(255, 255, 255,0.2)] ${
                        top ? 'bottom-1/2 h-8' : 'top-1/2 h-8'
                      }`}
                    />

                    <article
                      className={`group rounded-[20px] border bg-[#181818]/92 p-6 backdrop-blur-md transition-[transform,border-color,box-shadow] duration-200 hover:-translate-y-1 hover:border-[rgba(30, 215, 96,0.4)] ${
                        top ? 'mb-[188px]' : 'mt-[188px]'
                      } ${
                        rel.live
                          ? 'border-[rgba(30, 215, 96,0.45)] shadow-[0_18px_44px_rgba(30, 215, 96,0.14)]'
                          : 'border-[rgba(255, 255, 255,0.14)]'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2 text-[12px] font-semibold tabular-slashed">
                        <span className={rel.live ? 'text-[#1ed760]' : 'text-[#1ed760]'}>
                          v{rel.version}
                        </span>
                        <span className="text-[#b3b3b3]">
                          {rel.date} · {rel.tag}
                        </span>
                      </div>
                      <h3 className="mt-2.5 text-[18px] font-bold text-[#ffffff]">
                        Build {rel.build}
                      </h3>
                      <p className="mt-1.5 text-[13.5px] leading-[1.55] text-[#b3b3b3]">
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

      {/* Mobile / Tablet vertical timeline */}
      <div
        ref={mobileRef}
        className="mx-auto w-full max-w-[1160px] px-5 py-20 sm:px-6 lg:hidden"
      >
        <div className="mb-12">
          <p className="text-[13px] font-semibold text-[#1ed760]">Release history</p>
          <h2 className="mt-2.5 text-[clamp(28px,6vw,44px)] font-extrabold leading-[1.08] tracking-[-0.035em] text-[#ffffff]">
            Built in the open, update by update.
          </h2>
        </div>

        <div className="relative pl-8">
          <div
            aria-hidden="true"
            className="pointer-events-none absolute bottom-2 left-[5px] top-2 w-[2px] bg-[rgba(255, 255, 255,0.12)]"
          >
            <motion.div
              className="h-full w-full origin-top"
              style={{
                scaleY: prefersReduced ? 1 : mobileLine,
                background: 'var(--accent-gradient)',
              }}
            />
          </div>

          <div className="flex flex-col gap-5">
            {[...items].reverse().map((rel) => (
              <article
                key={rel.version}
                className={`relative rounded-[18px] border bg-[#181818]/90 p-5 ${
                  rel.live ? 'border-[rgba(30, 215, 96,0.45)]' : 'border-[rgba(255, 255, 255,0.12)]'
                }`}
              >
                <span
                  aria-hidden="true"
                  className={`absolute -left-[32px] top-6 h-2.5 w-2.5 rounded-full ${
                    rel.live
                      ? 'bg-[#1ed760] shadow-[0_0_16px_rgba(30, 215, 96,0.9)]'
                      : 'border-2 border-[#1db954] bg-[#121212]'
                  }`}
                />
                <div className="flex flex-wrap items-center justify-between gap-2 text-[12px] font-semibold tabular-slashed">
                  <span className={rel.live ? 'text-[#1ed760]' : 'text-[#1ed760]'}>
                    v{rel.version} · Build {rel.build}
                  </span>
                  <span className="text-[#b3b3b3]">{rel.date}</span>
                </div>
                <p className="mt-2 text-[14px] leading-[1.55] text-[#d0d0d0]">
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
            className="inline-flex min-h-[44px] items-center gap-2 rounded-full border border-[rgba(255, 255, 255,0.2)] bg-[#181818] px-5 text-[14px] font-semibold text-[#1ed760] hover:border-[#1ed760]/50"
          >
            <span>Open full changelog</span>
            <ArrowRight size={15} />
          </AppLink>
        </div>
      </div>
    </section>
  );
}
