import { useEffect, useRef, useState } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { Check, Disc3, Pause, Play, Volume2 } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { MOMENTS_CARDS } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';
import { TiltCard } from './ui/TiltCard';

const KARAOKE_LINES = [
  'Turn the static down tonight',
  'City lights blur past the glass',
  'Every line moves right on beat',
  'Stay inside the music longer',
  'Nothing else gets in your way',
  'Let the chorus carry home',
];

function formatClock(sec: number) {
  const m = Math.floor(sec / 60);
  const s = Math.floor(sec % 60);
  return `${m}:${String(s).padStart(2, '0')}`;
}

function PodcastMomentScene() {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const [localPlaying, setLocalPlaying] = useState(true);
  const [elapsed, setElapsed] = useState(1122);
  const total = 2530;

  const running = isPlaying && localPlaying && !prefersReduced;

  useEffect(() => {
    if (!running) return;
    const t = window.setInterval(() => {
      setElapsed((prev) => (prev >= total ? 0 : prev + 1));
    }, 1000);
    return () => window.clearInterval(t);
  }, [running]);

  const pct = (elapsed / total) * 100;

  return (
    <div className="relative flex h-full w-full flex-col justify-between bg-gradient-to-br from-[#231047] via-[#13092b] to-[#0a0518] p-6">
      <div className="flex items-center justify-between text-white/75">
        <Volume2 size={18} strokeWidth={1.9} aria-hidden="true" />
        <div className="flex h-3.5 items-end gap-1" aria-hidden="true">
          <span className={`h-2 w-1 rounded-full bg-[#1ed760] ${running ? 'eq-bar-1' : ''}`} />
          <span className={`h-3.5 w-1 rounded-full bg-[#c084fc] ${running ? 'eq-bar-2' : ''}`} />
          <span className={`h-2.5 w-1 rounded-full bg-[#1ed760] ${running ? 'eq-bar-3' : ''}`} />
        </div>
      </div>

      <div className="relative my-auto">
        <button
          type="button"
          onClick={() => setLocalPlaying((p) => !p)}
          aria-label={localPlaying ? 'Pause podcast preview' : 'Play podcast preview'}
          className="group relative flex aspect-video w-full items-center justify-center overflow-hidden rounded-2xl border border-white/15 bg-gradient-to-tr from-[#c93b0b]/70 via-[#7d2658]/55 to-[#5b2be0]/65 transition-transform duration-300 hover:scale-[1.02]"
        >
          <div className="flex h-14 w-14 items-center justify-center rounded-full bg-white text-[#111018] shadow-lg transition-transform duration-200 group-hover:scale-105">
            {localPlaying ? (
              <Pause size={21} className="fill-current" aria-hidden="true" />
            ) : (
              <Play size={21} className="ml-0.5 fill-current" aria-hidden="true" />
            )}
          </div>
        </button>

        <motion.div
          aria-hidden="true"
          animate={
            running
              ? { y: [0, -7, 0], x: [0, -3, 0] }
              : { y: 0, x: 0 }
          }
          transition={{ duration: 4.5, repeat: Infinity, ease: 'easeInOut' }}
          className="absolute -bottom-3 -right-2 flex h-12 w-20 items-center justify-center rounded-xl border border-white/25 bg-[#111018]/92 shadow-[0_12px_24px_rgba(0,0,0,0.45)] backdrop-blur-md"
        >
          <span className="h-2 w-2 rounded-full bg-[#1ed760]" />
        </motion.div>
      </div>

      <div>
        <div
          role="progressbar"
          aria-valuemin={0}
          aria-valuemax={total}
          aria-valuenow={elapsed}
          aria-label="Podcast preview progress"
          className="h-1.5 w-full overflow-hidden rounded-full bg-white/15"
        >
          <div
            className="h-full rounded-full bg-[#1ed760] transition-[width] duration-700 ease-linear"
            style={{ width: `${pct}%` }}
          />
        </div>
        <div className="mt-2.5 flex justify-between text-[12px] font-semibold text-white/75 tabular-slashed">
          <span>{formatClock(elapsed)}</span>
          <span>{formatClock(total)}</span>
        </div>
      </div>
    </div>
  );
}

function SyncLibraryMomentScene() {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const [fanned, setFanned] = useState(false);

  return (
    <div
      onMouseEnter={() => setFanned(true)}
      onMouseLeave={() => setFanned(false)}
      className="relative flex h-full w-full flex-col justify-between bg-gradient-to-br from-[#0e4047] via-[#0c2432] to-[#07111a] p-6"
    >
      <div className="relative flex h-36 items-center justify-center" aria-hidden="true">
        <motion.div
          animate={
            prefersReduced
              ? { rotate: -6, x: -34 }
              : fanned
              ? { rotate: -14, x: -64, y: 6 }
              : { rotate: -7, x: -42, y: 2 }
          }
          transition={{ type: 'spring', stiffness: 180, damping: 20 }}
          className="absolute h-28 w-28 rounded-2xl bg-gradient-to-br from-[#fb7185] to-[#ad0c76] shadow-[0_16px_32px_rgba(0,0,0,0.45)]"
        />
        <motion.div
          animate={
            prefersReduced
              ? { rotate: 6, x: 34 }
              : fanned
              ? { rotate: 14, x: 64, y: 6 }
              : { rotate: 7, x: 42, y: 2 }
          }
          transition={{ type: 'spring', stiffness: 180, damping: 20 }}
          className="absolute h-28 w-28 rounded-2xl bg-gradient-to-br from-[#a855f7] to-[#5b2be0] shadow-[0_16px_32px_rgba(0,0,0,0.45)]"
        />
        <motion.div
          animate={
            prefersReduced
              ? { scale: 1 }
              : fanned
              ? { scale: 1.07, y: -6 }
              : { scale: 1, y: 0 }
          }
          transition={{ type: 'spring', stiffness: 200, damping: 20 }}
          className="relative z-10 flex h-28 w-28 items-end justify-end rounded-2xl bg-gradient-to-br from-[#1ed760] to-[#0f766e] p-2.5 shadow-[0_20px_40px_rgba(0,0,0,0.5)]"
        >
          <span className="flex h-6 w-6 items-center justify-center rounded-full bg-black/55 text-[#1ed760]">
            <Check size={14} strokeWidth={2.8} />
          </span>
        </motion.div>
      </div>

      <div className="mt-4 flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <motion.div
            animate={isPlaying && !prefersReduced ? { rotate: 360 } : { rotate: 0 }}
            transition={{ duration: 10, repeat: Infinity, ease: 'linear' }}
            className="flex h-11 w-11 items-center justify-center rounded-xl bg-white/12 text-[#1ed760]"
          >
            <Disc3 size={22} strokeWidth={1.9} aria-hidden="true" />
          </motion.div>
          <div>
            <div className="text-[15px] font-bold text-white">Offline &amp; synced</div>
            <div className="text-[12px] text-white/75">Spotify &amp; YouTube Music</div>
          </div>
        </div>
        <div className="flex h-5 items-end gap-1" aria-hidden="true">
          <span className={`h-4 w-1 rounded-full bg-[#1ed760] ${isPlaying ? 'eq-bar-1' : ''}`} />
          <span className={`h-5 w-1 rounded-full bg-[#c084fc] ${isPlaying ? 'eq-bar-2' : ''}`} />
          <span className={`h-3 w-1 rounded-full bg-[#1ed760] ${isPlaying ? 'eq-bar-3' : ''}`} />
        </div>
      </div>
    </div>
  );
}

function KaraokeLyricsMomentScene() {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const [active, setActive] = useState(2);

  useEffect(() => {
    if (!isPlaying || prefersReduced) return;
    const t = window.setInterval(() => {
      setActive((prev) => (prev + 1) % KARAOKE_LINES.length);
    }, 2600);
    return () => window.clearInterval(t);
  }, [isPlaying, prefersReduced]);

  return (
    <div className="relative flex h-full w-full flex-col justify-center overflow-hidden bg-gradient-to-br from-[#59124b] via-[#2c0a33] to-[#12071c] p-6">
      <div className="flex flex-col gap-3" role="group" aria-label="Interactive synced lyrics preview">
        {KARAOKE_LINES.map((line, i) => {
          const isCurrent = i === active;
          const dist = Math.abs(i - active);
          return (
            <button
              key={line}
              type="button"
              onClick={() => setActive(i)}
              className={`min-h-[34px] origin-left text-left font-extrabold leading-snug tracking-[-0.02em] transition-all duration-500 ease-[cubic-bezier(0.22,1,0.36,1)] ${
                isCurrent
                  ? 'scale-[1.04] text-[20px] text-white opacity-100'
                  : dist === 1
                  ? 'text-[16px] text-white/55 hover:text-white/80'
                  : 'text-[15px] text-white/25 blur-[0.4px] hover:text-white/55'
              }`}
            >
              {line}
            </button>
          );
        })}
      </div>
    </div>
  );
}

function MomentVisual({ id, filename }: { id: string; filename: string }) {
  const [ext, setExt] = useState<'webp' | 'png' | 'fallback'>('webp');
  const baseName = filename.replace(/\.webp$/, '');
  const src = ext === 'webp' ? `/screenshots/${baseName}.webp` : `/screenshots/${baseName}.png`;

  if (ext !== 'fallback') {
    return (
      <img
        src={src}
        alt=""
        loading="lazy"
        onError={() => setExt((p) => (p === 'webp' ? 'png' : 'fallback'))}
        className="h-full w-full object-cover"
      />
    );
  }

  if (id === 'podcasts') return <PodcastMomentScene />;
  if (id === 'sync') return <SyncLibraryMomentScene />;
  return <KaraokeLyricsMomentScene />;
}

export function MomentsBand() {
  const bandRef = useRef<HTMLElement>(null);
  const { prefersReduced } = useMotionPlayback();

  const { scrollYProgress } = useScroll({
    target: bandRef,
    offset: ['start end', 'end start'],
  });

  const y1 = useTransform(scrollYProgress, [0, 1], [36, -36]);
  const y2 = useTransform(scrollYProgress, [0, 1], [-22, 32]);
  const y3 = useTransform(scrollYProgress, [0, 1], [48, -26]);
  const ys = [y1, y2, y3];

  return (
    <section
      id="highlights"
      ref={bandRef}
      className="relative w-full overflow-x-clip border-y border-white/[0.06] bg-[#09080e] py-16 sm:py-20"
      style={{
        backgroundImage:
          'radial-gradient(ellipse 62% 52% at 18% 24%, rgba(168,85,247,0.14), transparent 72%), radial-gradient(ellipse 56% 48% at 84% 72%, rgba(30,215,96,0.10), transparent 72%)',
      }}
    >
      <div className="relative z-10 mx-auto max-w-[1160px] px-5 sm:px-6">
        <div className="max-w-[680px]">
          <h2 className="text-[clamp(32px,5vw,54px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-white">
            <MaskReveal
              inView
              lines={[
                { text: 'Made for every' },
                { text: 'listening moment', accent: true },
              ]}
            />
          </h2>
          <BlurFade delay={0.08}>
            <p className="mt-4 max-w-[520px] text-[17px] leading-[1.55] text-[#b3b3b3]">
              Real screens from Cadence Music — video podcasts, unified offline library, and live synced lyrics.
            </p>
          </BlurFade>
        </div>

        <div className="mt-12 grid grid-cols-1 items-start gap-8 sm:grid-cols-3 md:gap-10">
          {MOMENTS_CARDS.map((card, i) => (
            <motion.figure
              key={card.id}
              style={prefersReduced ? undefined : { y: ys[i] }}
              className={`flex flex-col gap-4 ${i === 1 ? 'sm:mt-10' : i === 2 ? 'sm:mt-4' : ''}`}
            >
              <TiltCard maxDeg={5.5} className="w-full">
                <div
                  className={`group relative mx-auto max-w-[300px] ${card.aspect} w-full overflow-hidden rounded-[26px] border border-white/[0.14] bg-[#111018] p-2 shadow-[0_28px_64px_rgba(0,0,0,0.62)] transition-colors duration-300 hover:border-[#1ed760]/40`}
                >
                  <div className="relative h-full w-full overflow-hidden rounded-[20px]">
                    <MomentVisual id={card.id} filename={card.screenshot} />
                    <div
                      aria-hidden="true"
                      className="pointer-events-none absolute inset-x-0 top-0 h-20 bg-gradient-to-b from-white/[0.08] to-transparent"
                    />
                  </div>
                </div>
              </TiltCard>
              <figcaption className="mx-auto max-w-[300px] text-center sm:text-left">
                <div className="text-[17px] font-bold tracking-[-0.02em] text-white">
                  {card.title}
                </div>
                <p className="mt-1 text-[14px] leading-[1.55] text-[#b3b3b3]">
                  {card.caption}
                </p>
              </figcaption>
            </motion.figure>
          ))}
        </div>
      </div>
    </section>
  );
}
