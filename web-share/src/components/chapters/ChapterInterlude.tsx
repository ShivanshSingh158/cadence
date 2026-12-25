import { useRef } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';

export function ChapterInterlude() {
  const ref = useRef<HTMLDivElement>(null);
  const { prefersReduced } = useMotionPlayback();

  const { scrollYProgress } = useScroll({
    target: ref,
    offset: ['start end', 'end start'],
  });

  const opacity = useTransform(scrollYProgress, [0.1, 0.45, 0.65, 0.92], [0, 1, 1, 0]);
  const scale = useTransform(scrollYProgress, [0.1, 0.5, 0.9], [0.94, 1, 1.04]);

  return (
    <section
      ref={ref}
      aria-label="Chapter transition"
      className="relative flex min-h-[56svh] w-full items-center justify-center overflow-hidden px-5 py-24 text-center"
    >
      <div
        aria-hidden="true"
        className="pointer-events-none absolute left-1/2 top-1/2 h-[320px] w-[520px] -translate-x-1/2 -translate-y-1/2 rounded-full"
        style={{
          background:
            'radial-gradient(ellipse, rgba(244,114,182,0.16) 0%, rgba(251,146,60,0.08) 46%, transparent 72%)',
        }}
      />

      <motion.p
        style={prefersReduced ? undefined : { opacity, scale }}
        className="relative z-10 text-[clamp(32px,5.6vw,68px)] font-extrabold leading-[1.06] tracking-[-0.04em] text-transparent bg-clip-text"
      >
        <span
          style={{
            backgroundImage: 'linear-gradient(110deg, #f8f4f6 15%, #f472b6 58%, #fb923c 100%)',
            WebkitBackgroundClip: 'text',
            backgroundClip: 'text',
            color: 'transparent',
          }}
        >
          Beyond the first play.
        </span>
      </motion.p>
    </section>
  );
}
