import { motion } from 'motion/react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { ROADMAP_COLUMNS } from '../../data/siteContent';

export function RoadmapChapter() {
  const { prefersReduced } = useMotionPlayback();

  return (
    <section
      id="roadmap"
      className="mx-auto w-full max-w-[1160px] px-5 py-24 sm:px-8 md:py-32"
    >
      <div className="mb-14 max-w-[640px]">
        <div className="font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
          05 / ROADMAP
        </div>
        <h2 className="mt-4 text-[clamp(30px,4.8vw,52px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[var(--ink-primary)]">
          Where Cadence is headed.
        </h2>
      </div>

      <div className="grid grid-cols-1 gap-5 md:grid-cols-3">
        {ROADMAP_COLUMNS.map((col, idx) => (
          <motion.article
            key={col.label}
            initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 18 }}
            whileInView={{ opacity: 1, y: 0 }}
            viewport={{ once: true, amount: 0.25 }}
            transition={{ duration: 0.45, delay: idx * 0.08, ease: [0.22, 1, 0.36, 1] }}
            className="group relative flex flex-col gap-5 overflow-hidden rounded-[16px] border border-[var(--line-subtle)] bg-[var(--bg-elevated)] p-7 transition-colors hover:border-[var(--line-default)]"
          >
            {/* Hover top hairline sweep */}
            <span
              aria-hidden="true"
              className="absolute inset-x-0 top-0 h-[2px] origin-left scale-x-0 transition-transform duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] group-hover:scale-x-100"
              style={{ background: 'var(--accent-gradient)' }}
            />

            <div>
              <div className="font-mono text-[12px] font-semibold tracking-[0.16em] text-[var(--accent-rose)]">
                {col.label}
              </div>
              <div className="mt-1 text-[13.5px] text-[var(--ink-muted)]">{col.sub}</div>
            </div>

            <ul className="flex flex-col gap-3">
              {col.items.map((item) => (
                <li
                  key={item}
                  className="relative pl-4 text-[14.5px] leading-[1.52] text-[var(--ink-secondary)]"
                >
                  <span
                    aria-hidden="true"
                    className="absolute left-0 top-[0.68em] h-1.5 w-1.5 rounded-full bg-[var(--accent-copper)]/80"
                  />
                  {item}
                </li>
              ))}
            </ul>
          </motion.article>
        ))}
      </div>
    </section>
  );
}
