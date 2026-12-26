import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import { Check, Copy } from 'lucide-react';

interface AnimatedCopyButtonProps {
  value: string;
  label?: string;
  copiedLabel?: string;
  announceLabel?: string;
  onAnnounce: (msg: string) => void;
  className?: string;
}

/**
 * Animate UI-inspired copy control with a damped spring morph between Copy and Check icons.
 */
export function AnimatedCopyButton({
  value,
  label = 'Copy',
  copiedLabel = 'Copied',
  announceLabel = 'Value',
  onAnnounce,
  className = '',
}: AnimatedCopyButtonProps) {
  const [copied, setCopied] = useState(false);
  const timerRef = useRef<number | null>(null);
  const prefersReduced = useReducedMotion();

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) window.clearTimeout(timerRef.current);
    };
  }, []);

  const handleCopy = () => {
    if (!value || !navigator.clipboard) {
      onAnnounce(`Could not copy ${announceLabel}.`);
      return;
    }
    navigator.clipboard
      .writeText(value)
      .then(() => {
        setCopied(true);
        onAnnounce(`${announceLabel} copied to clipboard.`);
        if (timerRef.current !== null) window.clearTimeout(timerRef.current);
        timerRef.current = window.setTimeout(() => setCopied(false), 1800);
      })
      .catch(() => onAnnounce(`Could not copy ${announceLabel}.`));
  };

  const iconTransition = prefersReduced
    ? { duration: 0 }
    : { type: 'spring' as const, stiffness: 420, damping: 28 };

  return (
    <motion.button
      type="button"
      onClick={handleCopy}
      whileTap={prefersReduced ? undefined : { scale: 0.96 }}
      className={`inline-flex min-h-[40px] items-center gap-1.5 rounded-full border border-[rgba(196,181,253,0.18)] px-3.5 text-[12.5px] font-semibold text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.09)] ${className}`}
    >
      <span className="relative flex h-[13px] w-[13px] items-center justify-center">
        <AnimatePresence mode="wait" initial={false}>
          {copied ? (
            <motion.span
              key="check"
              initial={prefersReduced ? { opacity: 1 } : { opacity: 0, scale: 0.65, rotate: -18 }}
              animate={{ opacity: 1, scale: 1, rotate: 0 }}
              exit={prefersReduced ? { opacity: 0 } : { opacity: 0, scale: 0.65, rotate: 12 }}
              transition={iconTransition}
              className="flex items-center justify-center"
            >
              <Check size={13} className="text-[#1ed760]" aria-hidden="true" />
            </motion.span>
          ) : (
            <motion.span
              key="copy"
              initial={prefersReduced ? { opacity: 1 } : { opacity: 0, scale: 0.65 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={prefersReduced ? { opacity: 0 } : { opacity: 0, scale: 0.65 }}
              transition={iconTransition}
              className="flex items-center justify-center"
            >
              <Copy size={13} aria-hidden="true" />
            </motion.span>
          )}
        </AnimatePresence>
      </span>

      <AnimatePresence mode="wait" initial={false}>
        <motion.span
          key={copied ? 'copied' : 'idle'}
          initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 3 }}
          animate={{ opacity: 1, y: 0 }}
          exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -3 }}
          transition={prefersReduced ? { duration: 0 } : { duration: 0.16, ease: [0.22, 1, 0.36, 1] }}
        >
          {copied ? copiedLabel : label}
        </motion.span>
      </AnimatePresence>
    </motion.button>
  );
}
