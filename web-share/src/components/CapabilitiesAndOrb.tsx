import { useRef } from 'react';
import { motion, useInView, useReducedMotion } from 'motion/react';
import { Ban, BarChart2, DownloadCloud, Shuffle } from 'lucide-react';
import { CAPABILITIES } from '../data/siteContent';
import { BlurFade } from './ui/BlurFade';
import { Icon3D, type Icon3DName } from './ui/Icon3D';
import { MaskReveal } from './ui/MaskReveal';

const CAP_META: Record<
  (typeof CAPABILITIES)[number]['id'],
  { icon3d: Icon3DName; fallback: typeof Ban; index: string }
> = {
  'ad-free': { icon3d: 'adfree', fallback: Ban, index: '01' },
  bitrate: { icon3d: 'bitrate', fallback: BarChart2, index: '02' },
  offline: { icon3d: 'offline', fallback: DownloadCloud, index: '03' },
  control: { icon3d: 'queue', fallback: Shuffle, index: '04' },
};

const WIPE_EASE = [0.22, 1, 0.36, 1] as const;

export function CapabilitiesAndOrb() {
  const gridRef = useRef<HTMLDivElement>(null);
  const inView = useInView(gridRef, { once: true, amount: 'some' });
  const prefersReduced = useReducedMotion();
  const draw = prefersReduced || inView;

  return (
    <section
      id="capabilities"
      className="scroll-mt-24 mx-auto max-w-[1160px] px-5 pt-14 pb-12 sm:px-6 sm:pt-18 sm:pb-14"
    >
      <div className="mx-auto mb-12 flex max-w-[680px] flex-col items-center text-center">
        <span className="font-mono-meta mb-3 text-[12px] uppercase text-[#9b96ad]">
          03 / Essentials
        </span>
        <h2 className="text-[clamp(30px,4.8vw,48px)] font-extrabold leading-[1.05] tracking-[-0.038em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[{ text: 'Essentials without interruptions' }]}
          />
        </h2>
      </div>

      {/* Flat hairline-divided capability grid with sequential rule draw-in */}
      <div ref={gridRef} className="relative">
        <motion.span
          aria-hidden="true"
          initial={prefersReduced ? { scaleX: 1 } : { scaleX: 0 }}
          animate={{ scaleX: draw ? 1 : 0 }}
          transition={
            prefersReduced
              ? { duration: 0 }
              : { duration: 0.65, ease: WIPE_EASE }
          }
          className="pointer-events-none absolute inset-x-0 top-0 h-px origin-left bg-[rgba(196,181,253,0.14)]"
        />

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4">
          {CAPABILITIES.map((cap, idx) => {
            const meta = CAP_META[cap.id];
            const mobileBorder = idx < CAPABILITIES.length - 1 ? 'border-b border-[rgba(196,181,253,0.12)]' : '';
            const tabletBorders = `${idx < 2 ? 'sm:border-b' : 'sm:border-b-0'} ${idx % 2 === 0 ? 'sm:border-r sm:border-[rgba(196,181,253,0.12)]' : ''}`;
            return (
              <BlurFade
                key={cap.id}
                delay={idx * 0.05}
                yOffset={12}
                className={`relative h-full ${mobileBorder} ${tabletBorders} lg:border-r-0 lg:border-b-0`}
              >
                {idx > 0 && (
                  <motion.span
                    aria-hidden="true"
                    initial={prefersReduced ? { scaleY: 1 } : { scaleY: 0 }}
                    animate={{ scaleY: draw ? 1 : 0 }}
                    transition={
                      prefersReduced
                        ? { duration: 0 }
                        : { duration: 0.55, delay: 0.1 + idx * 0.07, ease: WIPE_EASE }
                    }
                    className="pointer-events-none absolute inset-y-0 left-0 hidden w-px origin-top bg-[rgba(196,181,253,0.14)] lg:block"
                  />
                )}
                <div className="group flex h-full flex-col items-start gap-4 px-2 py-8 sm:px-6 lg:py-9">
                  <div className="flex w-full items-start justify-between">
                    <Icon3D name={meta.icon3d} fallback={meta.fallback} size={64} />
                    <span className="font-mono-meta pt-1 text-[11px] text-[#9b96ad]">
                      {meta.index}
                    </span>
                  </div>
                  <div>
                    <h3 className="text-[19px] font-bold leading-[1.22] tracking-[-0.02em] text-[#ffffff] transition-colors group-hover:text-[#1ed760]">
                      {cap.title}
                    </h3>
                    <p className="mt-2 text-[15px] leading-[1.58] text-[#b3b3b3]">
                      {cap.description}
                    </p>
                  </div>
                </div>
              </BlurFade>
            );
          })}
        </div>

        <motion.span
          aria-hidden="true"
          initial={prefersReduced ? { scaleX: 1 } : { scaleX: 0 }}
          animate={{ scaleX: draw ? 1 : 0 }}
          transition={
            prefersReduced
              ? { duration: 0 }
              : { duration: 0.65, delay: 0.18, ease: WIPE_EASE }
          }
          className="pointer-events-none absolute inset-x-0 bottom-0 h-px origin-left bg-[rgba(196,181,253,0.14)]"
        />
      </div>
    </section>
  );
}
