import { motion } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';

interface MaskRevealLine {
  text: string;
  accent?: boolean;
}

interface MaskRevealProps {
  lines: MaskRevealLine[];
  className?: string;
  inView?: boolean;
  delay?: number;
}

/**
 * Pure clip-mask editorial line reveal (GPU transform only — no blur or rainbow gradient fills).
 */
export function MaskReveal({
  lines,
  className = '',
  inView = false,
  delay = 0,
}: MaskRevealProps) {
  const { prefersReduced } = useMotionPlayback();

  return (
    <span className={`block ${className}`}>
      {lines.map((line, idx) => {
        const baseProps = prefersReduced
          ? { initial: { y: '0%' }, animate: { y: '0%' } }
          : inView
          ? {
              initial: { y: '104%' },
              whileInView: { y: '0%' },
              viewport: { once: true, amount: 'some' as const },
            }
          : {
              initial: { y: '104%' },
              animate: { y: '0%' },
            };

        return (
          <span key={line.text} className="block overflow-hidden pb-[0.08em] -mb-[0.08em]">
            <motion.span
              {...baseProps}
              transition={
                prefersReduced
                  ? { duration: 0 }
                  : {
                      duration: 0.62,
                      delay: delay + idx * 0.07,
                      ease: [0.16, 1, 0.3, 1],
                    }
              }
              className={`block ${line.accent ? 'text-[#c084fc]' : ''}`}
            >
              {line.text}
            </motion.span>
          </span>
        );
      })}
    </span>
  );
}
