import { useRef } from 'react';
import {
  motion,
  useReducedMotion,
  useScroll,
  useSpring,
  useTransform,
  useVelocity,
} from 'motion/react';
import { MARQUEE_SLOTS } from '../data/siteContent';

/**
 * Quiet, scroll-scrubbed horizontal showcase activating all 8 real Android screenshots.
 * Moves strictly with Lenis/native scroll progress (translate3d) + subtle damped velocity lean (skewX).
 * Falls back cleanly to a touch-scrollable horizontal rail on mobile and static row under reduced motion.
 */
export function PreviewFilmstrip() {
  const sectionRef = useRef<HTMLElement>(null);
  const prefersReduced = useReducedMotion();

  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start end', 'end start'],
  });
  const { scrollY } = useScroll();
  const scrollVelocity = useVelocity(scrollY);
  const smoothVel = useSpring(scrollVelocity, {
    stiffness: 140,
    damping: 26,
    mass: 0.8,
  });

  const x = useTransform(scrollYProgress, [0, 1], ['2%', '-16%']);
  const skewX = useTransform(smoothVel, [-2400, 0, 2400], [1.5, 0, -1.5]);

  return (
    <section
      ref={sectionRef}
      aria-label="Cadence Music screen previews"
      className="relative w-full overflow-x-clip border-y border-[rgba(196,181,253,0.08)] bg-[#09080e]/60 py-10 sm:py-14"
    >
      <div className="mx-auto mb-6 flex w-full max-w-[1160px] items-baseline justify-between gap-4 px-5 sm:px-6">
        <span className="font-mono-meta text-[11.5px] font-medium uppercase text-[#9b96ad]">
          <span className="text-[#1ed760]">01—08</span>
          <span className="mx-2 opacity-40">/</span>
          <span>Live Android Captures</span>
        </span>
        <span className="hidden font-mono-meta text-[11px] uppercase text-[#9b96ad]/80 sm:inline">
          Scroll to browse
        </span>
      </div>

      {/* Desktop: scrubbed velocity-reactive filmstrip */}
      <div className="hidden w-full overflow-x-clip md:block">
        <motion.div
          style={prefersReduced ? undefined : { x, skewX, willChange: 'transform' }}
          className="flex w-max items-end gap-5 pl-[max(24px,calc((100vw-1160px)/2+24px))] pr-16"
        >
          {MARQUEE_SLOTS.map((slot, idx) => {
            const indexLabel = String(idx + 1).padStart(2, '0');
            return (
              <figure key={slot.id} className="group w-[198px] shrink-0 lg:w-[214px]">
                <div
                  className="overflow-hidden rounded-[22px] border border-[rgba(196,181,253,0.14)] bg-[#111018] p-[6px] transition-[border-color,transform] duration-300 group-hover:-translate-y-1 group-hover:border-[rgba(196,181,253,0.3)]"
                  style={{ boxShadow: '0 22px 48px rgba(0,0,0,0.52)' }}
                >
                  <div className="aspect-[9/19.5] w-full overflow-hidden rounded-[16px] bg-[#09080e]">
                    <img
                      src={`/screenshots/${slot.filename}`}
                      alt={`${slot.title} — ${slot.caption}`}
                      loading="lazy"
                      decoding="async"
                      className="h-full w-full object-cover object-top"
                    />
                  </div>
                </div>
                <figcaption className="mt-3 flex items-baseline gap-2.5 px-1">
                  <span className="font-mono-meta text-[10.5px] font-medium text-[#1ed760]">
                    {indexLabel}
                  </span>
                  <span className="truncate text-[13px] font-semibold tracking-[-0.015em] text-[#e7e5ee]">
                    {slot.title}
                  </span>
                </figcaption>
              </figure>
            );
          })}
        </motion.div>
      </div>

      {/* Mobile: native crisp horizontal snap-scroll rail */}
      <div className="flex gap-3.5 overflow-x-auto px-5 pb-1 snap-x snap-mandatory [scrollbar-width:none] [&::-webkit-scrollbar]:hidden md:hidden">
        {MARQUEE_SLOTS.map((slot, idx) => {
          const indexLabel = String(idx + 1).padStart(2, '0');
          return (
            <figure key={slot.id} className="w-[158px] shrink-0 snap-start">
              <div className="overflow-hidden rounded-[20px] border border-[rgba(196,181,253,0.14)] bg-[#111018] p-[5px]">
                <div className="aspect-[9/19.5] w-full overflow-hidden rounded-[15px] bg-[#09080e]">
                  <img
                    src={`/screenshots/${slot.filename}`}
                    alt={`${slot.title} — ${slot.caption}`}
                    loading="lazy"
                    decoding="async"
                    className="h-full w-full object-cover object-top"
                  />
                </div>
              </div>
              <figcaption className="mt-2.5 flex items-baseline gap-2 px-0.5">
                <span className="font-mono-meta text-[10px] font-medium text-[#1ed760]">
                  {indexLabel}
                </span>
                <span className="truncate text-[12.5px] font-semibold text-[#e7e5ee]">
                  {slot.title}
                </span>
              </figcaption>
            </figure>
          );
        })}
      </div>
    </section>
  );
}
