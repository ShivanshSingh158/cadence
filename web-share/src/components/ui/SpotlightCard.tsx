import { type ReactNode, type PointerEvent } from 'react';
import { motion, useMotionTemplate, useMotionValue, useReducedMotion } from 'motion/react';

interface SpotlightCardProps {
  children: ReactNode;
  className?: string;
  spotlightColor?: string;
  style?: React.CSSProperties;
}

/**
 * Zero-re-render cursor-following radial sheen inside cards (useMotionValue + useMotionTemplate).
 */
export function SpotlightCard({
  children,
  className = '',
  spotlightColor = 'rgba(30,215,96,0.14)',
  style,
}: SpotlightCardProps) {
  const prefersReduced = useReducedMotion();
  const x = useMotionValue(0);
  const y = useMotionValue(0);
  const active = useMotionValue(0);
  const background = useMotionTemplate`radial-gradient(360px circle at ${x}px ${y}px, ${spotlightColor}, rgba(168,85,247,0.05) 46%, transparent 74%)`;

  const handleMove = (e: PointerEvent<HTMLDivElement>) => {
    if (prefersReduced || e.pointerType !== 'mouse') return;
    const rect = e.currentTarget.getBoundingClientRect();
    x.set(e.clientX - rect.left);
    y.set(e.clientY - rect.top);
    active.set(1);
  };

  const handleLeave = () => {
    active.set(0);
  };

  return (
    <div
      onPointerMove={handleMove}
      onPointerLeave={handleLeave}
      className={`relative isolate overflow-hidden ${className}`}
      style={style}
    >
      {!prefersReduced && (
        <motion.div
          aria-hidden="true"
          className="pointer-events-none absolute -inset-px -z-10 rounded-[inherit] transition-opacity duration-300"
          style={{ opacity: active, background }}
        />
      )}
      {children}
    </div>
  );
}
