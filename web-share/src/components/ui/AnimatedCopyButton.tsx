import { useEffect, useRef, useState } from 'react';
import { motion, useReducedMotion } from 'motion/react';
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
    : { type: 'spring' as const, stiffness: 460, damping: 30 };

  const labelTransition = prefersReduced
    ? { duration: 0 }
    : { duration: 0.16, ease: [0.22, 1, 0.36, 1] as const };

  return (
    <motion.button
      type="button"
      onClick={handleCopy}
      whileTap={prefersReduced ? undefined : { scale: 0.96 }}
      className={`inline-flex min-h-[40px] items-center gap-1.5 rounded-full border border-[rgba(196,181,253,0.18)] px-3.5 text-[12.5px] font-semibold text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.09)] ${className}`}
    >
      <span className="relative grid h-[13px] w-[13px] place-items-center">
        <motion.span
          aria-hidden={!copied}
          initial={false}
          animate={{
            opacity: copied ? 1 : 0,
            scale: prefersReduced ? 1 : copied ? 1 : 0.65,
            rotate: prefersReduced ? 0 : copied ? 0 : -14,
          }}
          transition={iconTransition}
          className="col-start-1 row-start-1 flex items-center justify-center"
        >
          <Check size={13} className="text-[#1ed760]" aria-hidden="true" />
        </motion.span>
        <motion.span
          aria-hidden={copied}
          initial={false}
          animate={{
            opacity: copied ? 0 : 1,
            scale: prefersReduced ? 1 : copied ? 0.65 : 1,
            rotate: prefersReduced ? 0 : copied ? 14 : 0,
          }}
          transition={iconTransition}
          className="col-start-1 row-start-1 flex items-center justify-center"
        >
          <Copy size={13} aria-hidden="true" />
        </motion.span>
      </span>

      <span className="relative grid place-items-center whitespace-nowrap">
        <motion.span
          aria-hidden={!copied}
          initial={false}
          animate={{
            opacity: copied ? 1 : 0,
            y: prefersReduced ? 0 : copied ? 0 : 4,
          }}
          transition={labelTransition}
          className="col-start-1 row-start-1"
        >
          {copiedLabel}
        </motion.span>
        <motion.span
          aria-hidden={copied}
          initial={false}
          animate={{
            opacity: copied ? 0 : 1,
            y: prefersReduced ? 0 : copied ? -4 : 0,
          }}
          transition={labelTransition}
          className="col-start-1 row-start-1"
        >
          {label}
        </motion.span>
      </span>
    </motion.button>
  );
}
