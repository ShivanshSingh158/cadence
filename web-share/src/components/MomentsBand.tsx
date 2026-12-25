import { useRef, useState } from 'react';
import { motion, useReducedMotion, useScroll, useTransform } from 'motion/react';
import { Disc3, Play, Volume2 } from 'lucide-react';
import { MOMENTS_CARDS } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';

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

  if (id === 'podcasts') {
    return (
      <div className="relative flex h-full w-full flex-col justify-between bg-gradient-to-br from-[#231047] via-[#13092b] to-[#0a0518] p-6">
        <div className="flex items-center justify-between text-white/75">
          <Volume2 size={20} strokeWidth={1.9} aria-hidden="true" />
          <div className="h-1 w-16 rounded-full bg-white/25">
            <div className="h-full w-10 rounded-full bg-[#1ed760]" />
          </div>
        </div>

        <div className="my-auto flex flex-col items-center gap-4">
          <div className="flex aspect-video w-full items-center justify-center rounded-2xl border border-white/15 bg-gradient-to-tr from-[#c93b0b]/60 to-[#5b2be0]/55">
            <div className="flex h-14 w-14 items-center justify-center rounded-full bg-white text-[#111018] shadow-lg">
              <Play size={22} className="ml-0.5 fill-current" aria-hidden="true" />
            </div>
          </div>
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-white/15">
            <div className="h-full w-3/5 rounded-full bg-[#1ed760]" />
          </div>
        </div>

        <div className="flex justify-between text-[12px] font-semibold text-white/70 tabular-slashed">
          <span>18:42</span>
          <span>42:10</span>
        </div>
      </div>
    );
  }

  if (id === 'sync') {
    return (
      <div className="relative flex h-full w-full flex-col justify-between bg-gradient-to-br from-[#0b4031] via-[#07261f] to-[#051412] p-6">
        <div className="grid grid-cols-3 gap-2.5">
          <div className="aspect-square rounded-xl bg-gradient-to-br from-[#1ed760] to-[#006e50]" />
          <div className="aspect-square rounded-xl bg-gradient-to-br from-[#a855f7] to-[#5b2be0]" />
          <div className="aspect-square rounded-xl bg-gradient-to-br from-[#fb7185] to-[#ad0c76]" />
        </div>
        <div className="mt-5 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-white/12 text-[#1ed760]">
              <Disc3 size={22} strokeWidth={1.9} aria-hidden="true" />
            </div>
            <div>
              <div className="text-[15px] font-bold text-white">Offline &amp; synced</div>
              <div className="text-[12px] text-white/70">Spotify &amp; YouTube Music</div>
            </div>
          </div>
          <div className="flex h-5 items-end gap-1" aria-hidden="true">
            <span className="eq-bar-1 h-4 w-1 rounded-full bg-[#1ed760]" />
            <span className="eq-bar-2 h-5 w-1 rounded-full bg-[#1ed760]" />
            <span className="eq-bar-3 h-3 w-1 rounded-full bg-[#1ed760]" />
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="relative flex h-full w-full flex-col justify-center gap-3 bg-gradient-to-br from-[#511044] via-[#2c0a33] to-[#12071c] p-7">
      <p className="text-[20px] font-bold leading-snug text-white/40">
        Turn the static down tonight
      </p>
      <p className="text-[24px] font-extrabold leading-tight tracking-[-0.025em] text-white">
        Every line moves right on beat
      </p>
      <p className="text-[20px] font-bold leading-snug text-white/40">
        Stay inside the music longer
      </p>
      <p className="text-[18px] font-bold leading-snug text-white/25">
        Nothing else gets in your way
      </p>
    </div>
  );
}

export function MomentsBand() {
  const bandRef = useRef<HTMLElement>(null);
  const prefersReduced = useReducedMotion();

  const { scrollYProgress } = useScroll({
    target: bandRef,
    offset: ['start end', 'end start'],
  });

  const y1 = useTransform(scrollYProgress, [0, 1], [32, -32]);
  const y2 = useTransform(scrollYProgress, [0, 1], [-18, 28]);
  const y3 = useTransform(scrollYProgress, [0, 1], [44, -22]);
  const ys = [y1, y2, y3];

  return (
    <section
      id="highlights"
      ref={bandRef}
      className="film-grain w-full overflow-x-clip py-24 sm:py-32"
      style={{
        background:
          'linear-gradient(160deg, var(--band-electric-from) 0%, var(--band-electric-to) 100%)',
      }}
    >
      <div className="relative z-10 mx-auto max-w-[1160px] px-5 sm:px-6">
        <BlurFade className="max-w-[680px]">
          <h2 className="text-[clamp(32px,5vw,54px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-white">
            Made for every listening moment
          </h2>
          <p className="mt-4 max-w-[520px] text-[17px] leading-[1.5] text-white/86">
            Real moments from Cadence Music, designed to feel effortless all day.
          </p>
        </BlurFade>

        <div className="mt-16 grid grid-cols-1 items-start gap-8 md:grid-cols-[0.88fr_1.28fr_0.92fr]">
          {MOMENTS_CARDS.map((card, i) => (
            <motion.figure
              key={card.id}
              style={prefersReduced ? undefined : { y: ys[i] }}
              className={`flex flex-col gap-4 ${i === 1 ? 'md:mt-14' : i === 2 ? 'md:mt-6' : ''}`}
            >
              <div
                className={`relative ${card.aspect} w-full overflow-hidden rounded-[20px] border border-white/18`}
                style={{ boxShadow: '0 24px 60px rgba(10, 5, 34, 0.45)' }}
              >
                <MomentVisual id={card.id} filename={card.screenshot} />
              </div>
              <figcaption>
                <div className="text-[17px] font-bold tracking-[-0.02em] text-white">
                  {card.title}
                </div>
                <p className="mt-1 text-[14px] leading-[1.5] text-white/82">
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
