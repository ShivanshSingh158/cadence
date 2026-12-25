import { useState } from 'react';
import { motion } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { PRINCIPLES } from '../../data/siteContent';

/**
 * Chapter 02 — Zero-box full-width hairline rows with a single luminous
 * sliding rose-copper highlight bar gliding behind cursor or keyboard focus.
 */
export function PrinciplesChapter() {
  const [activeIdx, setActiveIdx] = useState<number>(1);
  const { prefersReduced } = useMotionPlayback();

  return (
    <section
      id="principles"
      className="mx-auto w-full max-w-[1160px] px-5 py-24 sm:px-8 md:py-32"
    >
      <div className="mb-14 max-w-[680px]">
        <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
          02 / PRINCIPLES
        </div>
        <h2 className="mt-4 text-[clamp(30px,4.8vw,54px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[var(--ink-primary)]">
          What makes Cadence quiet.
        </h2>
      </div>

      <ul className="border-t border-[var(--line-subtle)]">
        {PRINCIPLES.map((row, i) => {
          const active = activeIdx === i;
          return (
            <li
              key={row.num}
              className="relative border-b border-[var(--line-subtle)]"
              onMouseEnter={() => setActiveIdx(i)}
            >
              {active && (
                <motion.span
                  aria-hidden="true"
                  layoutId="principle-hover-bar"
                  transition={
                    prefersReduced
                      ? { duration: 0 }
                      : { type: 'spring', stiffness: 340, damping: 34 }
                  }
                  className="pointer-events-none absolute inset-0"
                  style={{
                    background: 'var(--accent-row-wash)',
                    boxShadow: 'inset 0 1px 0 rgba(244,114,182,0.35), 0 0 44px rgba(244,114,182,0.16)',
                  }}
                />
              )}

              <button
                type="button"
                onFocus={() => setActiveIdx(i)}
                onClick={() => setActiveIdx(i)}
                className="relative z-10 grid w-full grid-cols-[44px_1fr] items-baseline gap-x-4 gap-y-2 px-4 py-7 text-left sm:px-6 md:grid-cols-[72px_1.15fr_1fr] md:py-9"
              >
                <span
                  className={`font-mono text-[12px] font-medium tabular-slashed transition-colors ${
                    active ? 'text-[var(--accent-copper)]' : 'text-[var(--ink-muted)]'
                  }`}
                >
                  {row.num}
                </span>

                <span
                  className={`text-[clamp(21px,2.8vw,32px)] font-bold leading-[1.15] tracking-[-0.03em] transition-[color,transform] duration-200 ease-[cubic-bezier(0.22,1,0.36,1)] ${
                    active
                      ? 'translate-x-1.5 text-[var(--ink-primary)]'
                      : 'text-[var(--ink-muted)]'
                  }`}
                >
                  {row.title}
                </span>

                <span
                  className={`col-start-2 text-[14.5px] leading-[1.58] transition-colors md:col-start-3 ${
                    active ? 'text-[var(--ink-primary)]' : 'text-[var(--ink-muted)]'
                  }`}
                >
                  {row.body}
                </span>
              </button>
            </li>
          );
        })}
      </ul>
    </section>
  );
}
