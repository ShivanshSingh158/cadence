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
  gradientAccent?: boolean;
}

/**
 * Clean split-line heading reveal.
 * Defaults to solid brand ink (keeps Hero unchanged); opt-in gradientAccent restores
 * the original white→lavender→green heading gradient where requested.
 */
export function MaskReveal({
  lines,
  className = '',
  inView = false,
  delay = 0,
  gradientAccent = false,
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
              className={`block ${
                line.accent
                  ? gradientAccent
                    ? 'bg-clip-text text-transparent'
                    : 'text-[#c084fc]'
                  : ''
              }`}
              style={
                line.accent && gradientAccent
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
