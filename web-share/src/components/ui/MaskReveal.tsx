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
 * Clean split-line heading reveal using solid brand ink (zero gradient text).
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
          ? { initial: { opacity: 1, y: '0%' }, animate: { opacity: 1, y: '0%' } }
          : inView
          ? {
              initial: { y: '32%', opacity: 0.01 },
              whileInView: { y: '0%', opacity: 1 },
              viewport: { once: true, amount: 'some' as const },
            }
          : {
              initial: { y: '32%', opacity: 0.01 },
              animate: { y: '0%', opacity: 1 },
            };

        return (
          <span key={line.text} className="block overflow-hidden pb-[0.06em] -mb-[0.06em]">
            <motion.span
              {...baseProps}
              transition={
                prefersReduced
                  ? { duration: 0 }
                  : {
                      duration: 0.5,
                      delay: delay + idx * 0.06,
                      ease: [0.22, 1, 0.36, 1],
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
