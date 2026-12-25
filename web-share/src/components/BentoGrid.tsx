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

const FEATURE_ICONS = {
  offline: DownloadCloud,
  lyrics: Mic2,
  adfree: Ban,
  queue: ListOrdered,
  sync: RefreshCw,
  podcasts: TvMinimalPlay,
  stats: BarChart3,
  datasaver: Gauge,
} as const;

const HOVER_CLASS: Record<keyof typeof FEATURE_ICONS, string> = {
  offline: 'group-hover:translate-y-1',
  lyrics: 'group-hover:scale-110',
  adfree: 'group-hover:rotate-12',
  queue: 'group-hover:translate-x-1',
  sync: 'group-hover:rotate-180 duration-500',
  podcasts: 'group-hover:-translate-y-1',
  stats: 'group-hover:scale-110',
  datasaver: 'group-hover:rotate-[18deg]',
};

export function BentoGrid() {
  const { prefersReduced } = useMotionPlayback();

  return (
    <section id="bento" className="mx-auto max-w-[1160px] px-5 py-24 sm:px-6">
      <BlurFade className="mx-auto mb-16 max-w-[680px] text-center">
        <h2 className="text-[clamp(30px,4.8vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#f8f7fc]">
          Everything you need, nothing you do not
        </h2>
        <p className="mt-4 text-[17px] leading-[1.5] text-[#a7a3b8]">
          Eight everyday essentials, kept clean and out of your way.
        </p>
      </BlurFade>

      <div className="grid grid-cols-1 gap-x-10 gap-y-12 sm:grid-cols-2 lg:grid-cols-4">
        {FEATURE_LIST.map((item, idx) => {
          const Icon = FEATURE_ICONS[item.id];
          return (
            <BlurFade key={item.id} delay={idx * 0.04} yOffset={16}>
              <article className="group flex h-full flex-col items-start gap-3.5 pt-2">
                <motion.div
                  aria-hidden="true"
                  initial={prefersReduced ? { scaleX: 1 } : { scaleX: 0 }}
                  whileInView={{ scaleX: 1 }}
                  viewport={{ once: true, amount: 0.3 }}
                  transition={{ duration: 0.55, delay: idx * 0.05, ease: [0.22, 1, 0.36, 1] }}
                  className="mb-2 h-px w-full origin-left bg-[rgba(196,181,253,0.14)] transition-colors duration-200 group-hover:bg-[#1ed760]"
                />
                <Icon
                  size={30}
                  strokeWidth={1.9}
                  className={`text-[#1ed760] transition-transform duration-200 ease-[cubic-bezier(0.22,1,0.36,1)] ${HOVER_CLASS[item.id]}`}
                  aria-hidden="true"
                />
                <h3 className="text-[20px] font-bold leading-[1.2] tracking-[-0.02em] text-[#f8f7fc]">
                  {item.title}
                </h3>
                <p className="text-[15px] leading-[1.55] text-[#a7a3b8]">
                  {item.body}
                </p>
              </article>
            </BlurFade>
          );
        })}
      </div>
    </section>
  );
}
