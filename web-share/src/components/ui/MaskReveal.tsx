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
 * Clean split-line heading reveal that is always reliable on every viewport height.
 * Uses amount: "some" (never leaves headings blank/hidden) and a balanced V4 white→lavender→green accent.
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
              initial: { y: '36%', opacity: 0.01 },
              whileInView: { y: '0%', opacity: 1 },
              viewport: { once: true, amount: 'some' as const },
            }
          : {
              initial: { y: '36%', opacity: 0.01 },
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
                      duration: 0.56,
                      delay: delay + idx * 0.07,
                      ease: [0.22, 1, 0.36, 1],
                    }
              }
              className={`block ${line.accent ? 'bg-clip-text text-transparent' : ''}`}
              style={
                line.accent
                  ? {
                      backgroundImage:
                        'linear-gradient(95deg, #f8f7fc 0%, #c084fc 52%, #1ed760 100%)',
                      WebkitBackgroundClip: 'text',
                      backgroundClip: 'text',
                      color: 'transparent',
                    }
                  : undefined
              }
            >
              {line.text}
            </motion.span>
          </span>
        );
      })}
    </span>
  );
}
