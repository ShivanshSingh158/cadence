import { motion, useReducedMotion } from 'motion/react';
import type { ReactNode } from 'react';

interface BlurFadeProps {
  children: ReactNode;
  delay?: number;
  yOffset?: number;
  className?: string;
}

/**
 * Scroll-up entrance animation applied cleanly at wrapper level (group opacity).
 */
export function BlurFade({
  children,
  delay = 0,
  yOffset = 20,
  className = '',
}: BlurFadeProps) {
  const prefersReduced = useReducedMotion();

  if (prefersReduced) {
    return <div className={className}>{children}</div>;
  }

  return (
    <motion.div
      className={className}
      initial={{ opacity: 0, y: yOffset, filter: 'blur(6px)' }}
      whileInView={{ opacity: 1, y: 0, filter: 'blur(0px)' }}
      viewport={{ once: true, amount: 0.2 }}
      transition={{
        duration: 0.56,
        delay,
        ease: [0.22, 1, 0.36, 1],
      }}
    >
      {children}
    </motion.div>
  );
}
