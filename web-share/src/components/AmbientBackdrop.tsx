import { motion, useReducedMotion, useScroll, useTransform } from 'motion/react';

/**
 * Scroll-linked chapter atmosphere — crossfades two pre-composited GPU radial layers
 * (strictly opacity only, zero animated blur filters) so OLED blacks subtly shift room temperature.
 */
export function AmbientBackdrop() {
  const prefersReduced = useReducedMotion();
  const { scrollYProgress } = useScroll();

  const violetOpacity = useTransform(scrollYProgress, [0, 0.42, 0.78, 1], [1, 0.35, 0.18, 0.55]);
  const mintOpacity = useTransform(scrollYProgress, [0, 0.38, 0.75, 1], [0.22, 0.78, 1, 0.38]);

  return (
    <div aria-hidden="true" className="pointer-events-none fixed inset-0 -z-10 bg-[#09080e]">
      <motion.div
        className="absolute inset-0"
        style={{
          opacity: prefersReduced ? 0.85 : violetOpacity,
          background:
            'radial-gradient(ellipse 68% 48% at 18% 0%, rgba(168,85,247,0.095), transparent 72%), radial-gradient(ellipse 46% 36% at 86% 24%, rgba(192,132,252,0.045), transparent 74%)',
        }}
      />
      <motion.div
        className="absolute inset-0"
        style={{
          opacity: prefersReduced ? 0.35 : mintOpacity,
          background:
            'radial-gradient(ellipse 62% 44% at 78% 72%, rgba(30,215,96,0.055), transparent 72%), radial-gradient(ellipse 52% 38% at 22% 96%, rgba(168,85,247,0.055), transparent 76%)',
        }}
      />
    </div>
  );
}
