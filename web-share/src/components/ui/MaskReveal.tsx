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
 * Clean split-line mask entrance (zero hacker glyph scramble).
 * Slides each line crisply out of an overflow-hidden baseline clip.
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
              initial: { y: '108%', opacity: 0.001 },
              whileInView: { y: '0%', opacity: 1 },
              viewport: { once: true, amount: 0.25 },
            }
          : {
              initial: { y: '108%', opacity: 0.001 },
              animate: { y: '0%', opacity: 1 },
            };

        return (
          <span key={line.text} className="block overflow-hidden pb-[0.08em] -mb-[0.08em]">
            <motion.span
              {...baseProps}
              transition={
                prefersReduced
                  ? { duration: 0 }
                  : {
                      duration: 0.68,
                      delay: delay + idx * 0.09,
                      ease: [0.22, 1, 0.36, 1],
                    }
              }
              className={`block ${line.accent ? 'bg-clip-text text-transparent' : ''}`}
              style={
                line.accent
                  ? {
                      backgroundImage:
                        'linear-gradient(95deg, #ffffff 0%, #1ed760 44%, #1ed760 100%)',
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
