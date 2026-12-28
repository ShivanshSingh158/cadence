import { useRef, type ReactNode } from 'react';
import { motion, useReducedMotion, useScroll, useSpring } from 'motion/react';

interface ScrollTimelineLineProps {
  children: ReactNode;
  className?: string;
  lineOffsetClassName?: string;
}

/**
 * Magic UI-inspired scroll-linked vertical progress rail using the site's Violet -> Emerald ramp.
 */
export function ScrollTimelineLine({
  children,
  className = '',
  lineOffsetClassName = 'left-0',
}: ScrollTimelineLineProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const prefersReduced = useReducedMotion();

  const { scrollYProgress } = useScroll({
    target: containerRef,
    offset: ['start 78%', 'end 55%'],
  });
  const scaleY = useSpring(scrollYProgress, {
    stiffness: 160,
    damping: 28,
    restDelta: 0.001,
  });

  return (
    <div ref={containerRef} className={`relative ${className}`}>
      <span
        aria-hidden="true"
        className={`pointer-events-none absolute top-0 bottom-0 w-px bg-[rgba(255,255,255,0.14)] ${lineOffsetClassName}`}
      />
      <motion.span
        aria-hidden="true"
        className={`pointer-events-none absolute top-0 bottom-0 w-[1.5px] origin-top ${lineOffsetClassName}`}
        style={{
          scaleY: prefersReduced ? 1 : scaleY,
          background: 'linear-gradient(180deg, #a855f7 0%, #c084fc 45%, #1ed760 100%)',
        }}
      />
      {children}
    </div>
  );
}
