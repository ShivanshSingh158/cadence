import { motion, useReducedMotion } from 'motion/react';

interface WordStaggerProps {
  lines: Array<{ text: string; accent?: boolean }>;
  className?: string;
}

export function WordStagger({ lines, className = '' }: WordStaggerProps) {
  const prefersReduced = useReducedMotion();
  let wordIndex = 0;

  return (
    <span className={className}>
      {lines.map((line, lineIdx) => (
        <span
          key={lineIdx}
          className={`block ${line.accent ? 'text-[#1ed760]' : 'text-[#ffffff]'}`}
        >
          {line.text.split(' ').map((word, idx) => {
            const delay = wordIndex * 0.055;
            wordIndex += 1;
            if (prefersReduced) {
              return (
                <span key={idx} className="inline-block mr-[0.26em] last:mr-0">
                  {word}
                </span>
              );
            }
            return (
              <motion.span
                key={idx}
                className="inline-block mr-[0.26em] last:mr-0"
                initial={{ opacity: 0, y: 24 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{
                  duration: 0.55,
                  delay,
                  ease: [0.22, 1, 0.36, 1],
                }}
              >
                {word}
              </motion.span>
            );
          })}
        </span>
      ))}
    </span>
  );
}
