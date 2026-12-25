import { motion } from 'motion/react';
import {
  Ban,
  BarChart3,
  DownloadCloud,
  Gauge,
  ListOrdered,
  Mic2,
  RefreshCw,
  TvMinimalPlay,
} from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { FEATURE_LIST } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { Icon3D, type Icon3DName } from './ui/Icon3D';
import { MaskReveal } from './ui/MaskReveal';
import { SpotlightCard } from './ui/SpotlightCard';

const FEATURE_META: Record<
  (typeof FEATURE_LIST)[number]['id'],
  { icon3d: Icon3DName; fallback: typeof Ban }
> = {
  offline: { icon3d: 'offline', fallback: DownloadCloud },
  lyrics: { icon3d: 'lyrics', fallback: Mic2 },
  adfree: { icon3d: 'adfree', fallback: Ban },
  queue: { icon3d: 'queue', fallback: ListOrdered },
  sync: { icon3d: 'sync', fallback: RefreshCw },
  podcasts: { icon3d: 'podcasts', fallback: TvMinimalPlay },
  stats: { icon3d: 'stats', fallback: BarChart3 },
  datasaver: { icon3d: 'datasaver', fallback: Gauge },
};

export function BentoGrid() {
  const { prefersReduced } = useMotionPlayback();

  return (
    <section id="bento" className="mx-auto max-w-[1160px] px-5 py-14 sm:px-6 sm:py-16">
      <div className="mx-auto mb-10 max-w-[680px] text-center">
        <h2 className="text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[
              { text: 'Everything you need,' },
              { text: 'nothing you do not', accent: true },
            ]}
          />
        </h2>
        <BlurFade delay={0.08}>
          <p className="mt-4 text-[17px] leading-[1.5] text-[#b3b3b3]">
            Eight everyday essentials crafted with tactile depth, kept clean and out of your way.
          </p>
        </BlurFade>
      </div>

      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
        {FEATURE_LIST.map((item, idx) => {
          const meta = FEATURE_META[item.id];
          return (
            <BlurFade key={item.id} delay={idx * 0.04} yOffset={16}>
              <SpotlightCard className="group flex h-full flex-col items-start gap-3.5 rounded-[22px] border border-[rgba(255, 255, 255,0.1)] bg-[#111018]/66 p-6 transition-[transform,border-color,background-color] duration-250 hover:-translate-y-1 hover:border-[rgba(30, 215, 96,0.34)] hover:bg-[#171521]/80">
                <motion.div
                  aria-hidden="true"
                  initial={prefersReduced ? { scaleX: 1 } : { scaleX: 0 }}
                  whileInView={{ scaleX: 1 }}
                  viewport={{ once: true, amount: 0.3 }}
                  transition={{ duration: 0.55, delay: idx * 0.05, ease: [0.22, 1, 0.36, 1] }}
                  className="mb-1 h-px w-full origin-left bg-gradient-to-r from-[#1db954]/60 via-[rgba(255, 255, 255,0.18)] to-transparent transition-all duration-200 group-hover:from-[#1ed760] group-hover:via-[#1ed760]/60"
                />
                <Icon3D name={meta.icon3d} fallback={meta.fallback} size={66} />
                <h3 className="text-[19px] font-bold leading-[1.22] tracking-[-0.02em] text-[#ffffff] transition-colors group-hover:text-[#1ed760]">
                  {item.title}
                </h3>
                <p className="text-[14.5px] leading-[1.55] text-[#b3b3b3]">
                  {item.body}
                </p>
              </SpotlightCard>
            </BlurFade>
          );
        })}
      </div>
    </section>
  );
}
