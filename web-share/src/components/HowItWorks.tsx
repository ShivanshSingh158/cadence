import { useRef } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { ArrowRight, Download, Link2, Play } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { HOW_IT_WORKS_STEPS } from '../data/siteContent';
import { AppLink } from './AppLink';
import { BlurFade } from './ui/BlurFade';
import { Icon3D, type Icon3DName } from './ui/Icon3D';
import { MaskReveal } from './ui/MaskReveal';

const STEP_META: Array<{ icon3d: Icon3DName; fallback: typeof Download }> = [
  { icon3d: 'step-download', fallback: Download },
  { icon3d: 'step-connect', fallback: Link2 },
  { icon3d: 'step-play', fallback: Play },
];

export function HowItWorks({ onNavigate }: { onNavigate: (href: string) => void }) {
  const sectionRef = useRef<HTMLElement>(null);
  const { prefersReduced } = useMotionPlayback();

  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start 78%', 'end 62%'],
  });
  const lineScale = useTransform(scrollYProgress, [0, 1], [0, 1]);
  const headLeft = useTransform(scrollYProgress, [0, 1], ['0%', '100%']);

  return (
    <section
      id="how-it-works"
      ref={sectionRef}
      className="mx-auto max-w-[1160px] px-5 py-14 sm:px-6 sm:py-16"
    >
      <div className="mx-auto mb-10 max-w-[640px] text-center">
        <h2 className="text-[clamp(30px,4.6vw,48px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[
              { text: 'Three steps to' },
              { text: 'a calmer player', accent: true },
            ]}
          />
        </h2>
      </div>

      <div className="relative">
        {/* Desktop horizontal scroll-lit Violet→Emerald connector bounded strictly between Step 1 & Step 3 centers */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute left-[14px] right-[calc((100%-96px)/3-14px)] top-[13px] hidden h-[2px] rounded-full bg-[rgba(255,255,255,0.1)] md:block"
        >
          <motion.div
            className="h-full origin-left rounded-full bg-gradient-to-r from-[#a855f7] via-[#c084fc] to-[#1ed760]"
            style={prefersReduced ? { scaleX: 1 } : { scaleX: lineScale }}
          />
          {!prefersReduced && (
            <motion.span
              className="absolute top-1/2 h-2.5 w-2.5 -translate-x-1/2 -translate-y-1/2 rounded-full bg-[#1ed760] shadow-[0_0_12px_#1ed760,0_0_24px_rgba(168,85,247,0.7)]"
              style={{ left: headLeft }}
            />
          )}
        </div>

        {/* Mobile vertical scroll-lit Violet→Emerald timeline connector */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute bottom-4 left-[13px] top-4 w-[2px] rounded-full bg-[rgba(255,255,255,0.1)] md:hidden"
        >
          <motion.div
            className="h-full w-full origin-top rounded-full bg-gradient-to-b from-[#a855f7] via-[#c084fc] to-[#1ed760]"
            style={prefersReduced ? { scaleY: 1 } : { scaleY: lineScale }}
          />
        </div>

        <div className="grid grid-cols-1 gap-10 md:grid-cols-3 md:gap-12">
          {HOW_IT_WORKS_STEPS.map((step, idx) => {
            const meta = STEP_META[idx] ?? STEP_META[0];
            return (
              <BlurFade key={step.num} delay={idx * 0.08}>
                <article className="group relative flex h-full flex-col gap-3.5 pl-11 md:pl-0 md:pt-12">
                  <span
                    aria-hidden="true"
                    className="absolute left-0 top-1 z-10 flex h-7 w-7 items-center justify-center rounded-full border border-[rgba(192,132,252,0.5)] bg-[#0e0c16] text-[11px] font-bold text-[#1ed760] tabular-slashed shadow-[0_0_20px_rgba(168,85,247,0.28)] md:top-0"
                  >
                    {idx + 1}
                  </span>

                  <Icon3D name={meta.icon3d} fallback={meta.fallback} size={76} className="mb-1" />

                  <h3 className="text-[21px] font-bold tracking-[-0.02em] text-[#ffffff] transition-colors group-hover:text-[#1ed760]">
                    {step.title}
                  </h3>
                  <p className="text-[15px] leading-[1.55] text-[#b3b3b3]">{step.body}</p>
                </article>
              </BlurFade>
            );
          })}
        </div>
      </div>

      <div className="mt-12 text-center">
        <AppLink
          href="/download"
          onNavigate={onNavigate}
          className="inline-flex min-h-[44px] items-center gap-2 rounded-full px-5 text-[14px] font-semibold text-[#1ed760] transition-colors hover:bg-[rgba(30,215,96,0.1)]"
        >
          <span>Open download hub and checksum</span>
          <ArrowRight size={15} strokeWidth={2.2} aria-hidden="true" />
        </AppLink>
      </div>
    </section>
  );
}
