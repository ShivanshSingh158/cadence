import { motion } from 'motion/react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { ROADMAP_COLUMNS } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';
import { SpotlightCard } from './ui/SpotlightCard';

export function RoadmapStrip() {
  const { prefersReduced } = useMotionPlayback();

  return (
    <section id="roadmap" className="mx-auto w-full max-w-[1160px] px-5 py-20 sm:px-6">
      <div className="mx-auto mb-12 max-w-[640px] text-center">
        <BlurFade>
          <p className="text-[13px] font-semibold text-[#1ed760]">Roadmap</p>
        </BlurFade>
        <h2 className="mt-2.5 text-[clamp(30px,4.6vw,46px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal inView lines={[{ text: 'Where Cadence is headed.', accent: true }]} />
        </h2>
      </div>

      <div className="grid grid-cols-1 gap-5 md:grid-cols-3">
        {ROADMAP_COLUMNS.map((col, idx) => (
          <motion.div
            key={col.label}
            initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 18 }}
            whileInView={{ opacity: 1, y: 0 }}
            viewport={{ once: true, amount: 0.25 }}
            transition={{ duration: 0.45, delay: idx * 0.08, ease: [0.22, 1, 0.36, 1] }}
          >
            <SpotlightCard className="group relative flex h-full flex-col gap-5 overflow-hidden rounded-[22px] border border-[rgba(255, 255, 255,0.14)] bg-[#181818]/78 p-7 transition-colors hover:border-[rgba(30, 215, 96,0.34)]">
              <span
                aria-hidden="true"
                className="absolute inset-x-0 top-0 h-[2px] origin-left scale-x-0 transition-transform duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] group-hover:scale-x-100"
                style={{ background: 'var(--accent-gradient)' }}
              />

              <div>
                <div className="text-[12px] font-bold tracking-[0.14em] text-[#1ed760] uppercase">
                  {col.label}
                </div>
                <div className="mt-1 text-[13.5px] text-[#b3b3b3]">{col.sub}</div>
              </div>

              <ul className="flex flex-col gap-3">
                {col.items.map((item) => (
                  <li
                    key={item}
                    className="relative pl-4 text-[14.5px] leading-[1.52] text-[#e0e0e0]"
                  >
                    <span
                      aria-hidden="true"
                      className="absolute left-0 top-[0.66em] h-1.5 w-1.5 rounded-full bg-[#1ed760]"
                    />
                    {item}
                  </li>
                ))}
              </ul>
            </SpotlightCard>
          </motion.div>
        ))}
      </div>
    </section>
  );
}
