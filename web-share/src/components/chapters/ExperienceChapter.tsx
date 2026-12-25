import { useRef, useState } from 'react';
import { AnimatePresence, motion, useScroll, useTransform } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { APP_SCREENS, SHOWCASES, type ShowcaseItem } from '../../data/siteContent';

const FAN_SCREENS = [
  APP_SCREENS[0], // home
  APP_SCREENS[1], // now-playing
  APP_SCREENS[2], // lyrics
  APP_SCREENS[3], // library
  APP_SCREENS[5], // podcast-video
];

function ShowcaseRow({ item, reversed }: { item: ShowcaseItem; reversed: boolean }) {
  const [tab, setTab] = useState<'preview' | 'details'>('preview');
  const [imgIdx, setImgIdx] = useState(0);
  const { prefersReduced } = useMotionPlayback();

  return (
    <article className="grid grid-cols-1 items-center gap-10 border-t border-[var(--line-subtle)] py-16 md:grid-cols-12 md:gap-12 md:py-24">
      {/* Copy column */}
      <div className={`md:col-span-6 ${reversed ? 'md:order-2' : ''}`}>
        <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--accent-rose)] tabular-slashed">
          {item.index}
        </div>
        <h3 className="mt-3 text-[clamp(26px,3.6vw,40px)] font-extrabold leading-[1.1] tracking-[-0.03em] text-[var(--ink-primary)]">
          {item.title}
        </h3>
        <p className="mt-4 max-w-[46ch] text-[16px] leading-[1.6] text-[var(--ink-muted)]">
          {item.summary}
        </p>

        {/* Underline tab toggle (zero pills!) */}
        <div
          role="tablist"
          aria-label={`${item.title} view`}
          className="mt-7 inline-flex items-center gap-6 border-b border-[var(--line-subtle)]"
        >
          {(['preview', 'details'] as const).map((key) => {
            const active = tab === key;
            return (
              <button
                key={key}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setTab(key)}
                className={`relative pb-3 font-mono text-[11.5px] font-medium tracking-[0.12em] uppercase transition-colors ${
                  active ? 'text-[var(--ink-primary)]' : 'text-[var(--ink-muted)] hover:text-[var(--ink-secondary)]'
                }`}
              >
                {key === 'preview' ? 'Preview' : 'Details'}
                {active && (
                  <motion.span
                    layoutId={`tab-line-${item.id}`}
                    transition={prefersReduced ? { duration: 0 } : { type: 'spring', stiffness: 380, damping: 32 }}
                    className="absolute bottom-[-1px] left-0 right-0 h-[2px]"
                    style={{ background: 'var(--accent-gradient)' }}
                  />
                )}
              </button>
            );
          })}
        </div>

        <AnimatePresence mode="wait">
          {tab === 'details' ? (
            <motion.ul
              key="details"
              initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
              transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
              className="mt-6 flex flex-col gap-3"
            >
              {item.details.map((line) => (
                <li
                  key={line}
                  className="relative pl-5 text-[14.5px] leading-[1.55] text-[var(--ink-secondary)]"
                >
                  <span
                    aria-hidden="true"
                    className="absolute left-0 top-[0.68em] h-1.5 w-1.5 rounded-full bg-[var(--accent-copper)]"
                  />
                  {line}
                </li>
              ))}
            </motion.ul>
          ) : (
            <motion.div
              key="preview-meta"
              initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
              animate={{ opacity: 1, y: 0 }}
              exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -4 }}
              transition={{ duration: 0.2 }}
              className="mt-6 flex flex-wrap items-center gap-5"
            >
              {item.images.length > 1 && item.imageFit !== 'pair' && (
                <div className="flex items-center gap-4">
                  {item.images.map((im, idx) => (
                    <button
                      key={im.label}
                      type="button"
                      onClick={() => setImgIdx(idx)}
                      className={`font-mono text-[11.5px] tracking-[0.08em] uppercase transition-colors ${
                        imgIdx === idx
                          ? 'text-[var(--accent-copper)] underline underline-offset-4'
                          : 'text-[var(--ink-muted)] hover:text-[var(--ink-primary)]'
                      }`}
                    >
                      {im.label}
                    </button>
                  ))}
                </div>
              )}
              <span className="font-mono text-[11.5px] text-[var(--ink-muted)]">
                Real Android build capture
              </span>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Visual column */}
      <div className={`flex justify-center md:col-span-6 ${reversed ? 'md:order-1' : ''}`}>
        {item.imageFit === 'pair' && item.images.length === 2 ? (
          <div className="flex w-full max-w-[460px] items-center justify-center gap-4 sm:gap-5">
            {item.images.map((im, idx) => (
              <div
                key={im.label}
                className={`w-1/2 overflow-hidden rounded-[16px] border border-[var(--line-default)] bg-[var(--bg-elevated)] p-1.5 transition-transform duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] hover:-translate-y-1.5 hover:border-[var(--line-strong)] ${
                  idx === 1 ? 'mt-8' : ''
                }`}
                style={{ boxShadow: 'var(--shadow-studio)' }}
              >
                <img
                  src={im.src}
                  alt={`${im.label} in Cadence Music`}
                  loading="lazy"
                  className="aspect-[9/19] w-full rounded-[11px] object-cover object-top"
                />
              </div>
            ))}
          </div>
        ) : (
          <div className="relative w-full max-w-[270px] sm:max-w-[292px]">
            <div
              aria-hidden="true"
              className="pointer-events-none absolute -inset-6 rounded-full opacity-70"
              style={{
                background:
                  'radial-gradient(circle, rgba(244,114,182,0.16) 0%, rgba(251,146,60,0.08) 46%, transparent 72%)',
              }}
            />
            <div
              className="relative overflow-hidden rounded-[22px] border border-[var(--line-default)] bg-[var(--bg-elevated)] p-2 transition-[transform,border-color] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] hover:-translate-y-1.5 hover:border-[var(--line-strong)]"
              style={{ boxShadow: 'var(--shadow-studio)' }}
            >
              <AnimatePresence mode="wait">
                <motion.img
                  key={item.images[imgIdx]?.src ?? item.images[0].src}
                  src={item.images[imgIdx]?.src ?? item.images[0].src}
                  alt={`${item.images[imgIdx]?.label ?? item.title} in Cadence Music`}
                  loading="lazy"
                  initial={prefersReduced ? { opacity: 1 } : { opacity: 0.2, scale: 0.985 }}
                  animate={{ opacity: 1, scale: 1 }}
                  exit={prefersReduced ? { opacity: 0 } : { opacity: 0.2 }}
                  transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
                  className="aspect-[9/19] w-full rounded-[15px] object-cover object-top"
                />
              </AnimatePresence>
            </div>
          </div>
        )}
      </div>
    </article>
  );
}

export function ExperienceChapter() {
  const fanRef = useRef<HTMLDivElement>(null);
  const { prefersReduced } = useMotionPlayback();

  const { scrollYProgress } = useScroll({
    target: fanRef,
    offset: ['start end', 'end start'],
  });

  // Fanned deck sweeps in cleanly from bottom-right
  const fanX = useTransform(scrollYProgress, [0.05, 0.52], [110, 0]);
  const fanSpread = useTransform(scrollYProgress, [0.05, 0.58], [0.25, 1]);

  return (
    <section id="experience" className="mx-auto w-full max-w-[1160px] px-5 pt-20 pb-12 sm:px-8">
      {/* Act A — Split Intro with Fanned Deck sweeping in from bottom-right */}
      <div
        ref={fanRef}
        className="grid grid-cols-1 items-end gap-10 pb-20 lg:grid-cols-12 lg:gap-8"
      >
        <div className="lg:col-span-5 lg:pb-12">
          <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
            01 / EXPERIENCE
          </div>
          <h2 className="mt-4 text-[clamp(30px,4.8vw,54px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[var(--ink-primary)]">
            Designed for daily listening, not endless feeds.
          </h2>
          <p className="mt-4 max-w-[44ch] text-[16px] leading-[1.6] text-[var(--ink-muted)]">
            Every screen is trimmed down to what matters when you just want to hear your music.
          </p>
        </div>

        {/* Fanned real Cadence WebP deck */}
        <div className="relative flex min-h-[280px] items-end justify-center overflow-hidden sm:min-h-[340px] lg:col-span-7 lg:justify-end">
          <motion.div
            style={prefersReduced ? undefined : { x: fanX }}
            className="relative flex h-[270px] w-full max-w-[540px] items-end justify-center sm:h-[330px]"
          >
            {FAN_SCREENS.map((screen, idx) => {
              const offset = idx - 2; // -2, -1, 0, +1, +2
              const rot = offset * 8;
              const tx = offset * 52;
              const ty = Math.abs(offset) * 14;
              return (
                <FanCard
                  key={screen.id}
                  src={`/screenshots/${screen.file}`}
                  alt={`${screen.label} preview`}
                  rot={rot}
                  tx={tx}
                  ty={ty}
                  z={idx + 1}
                  spread={fanSpread}
                  reduced={prefersReduced}
                />
              );
            })}
          </motion.div>
        </div>
      </div>

      {/* Act B — 4 Split Editorial Showcases */}
      <div>
        {SHOWCASES.map((item, idx) => (
          <ShowcaseRow key={item.id} item={item} reversed={idx % 2 === 1} />
        ))}
      </div>
    </section>
  );
}

function FanCard({
  src,
  alt,
  rot,
  tx,
  ty,
  z,
  spread,
  reduced,
}: {
  src: string;
  alt: string;
  rot: number;
  tx: number;
  ty: number;
  z: number;
  spread: ReturnType<typeof useTransform<number, number>>;
  reduced: boolean;
}) {
  const rotate = useTransform(spread, (v) => rot * v);
  const x = useTransform(spread, (v) => tx * v);
  const y = useTransform(spread, (v) => ty * v);

  return (
    <motion.div
      style={
        reduced
          ? { zIndex: z, transform: `translateX(${tx * 0.65}px) rotate(${rot * 0.65}deg)` }
          : { x, y, rotate, zIndex: z }
      }
      className="absolute bottom-0 w-[124px] overflow-hidden rounded-[14px] border border-[var(--line-default)] bg-[var(--bg-elevated)] p-1 shadow-[0_24px_48px_rgba(12,4,14,0.68)] sm:w-[154px]"
    >
      <img
        src={src}
        alt={alt}
        loading="lazy"
        className="aspect-[9/19] w-full rounded-[10px] object-cover object-top"
      />
    </motion.div>
  );
}
