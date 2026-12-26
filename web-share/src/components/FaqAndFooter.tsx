import { useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import { Plus } from 'lucide-react';
import { FAQ_ITEMS, FOOTER_COLUMNS } from '../data/siteContent';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';

export function FaqSection() {
  const [openIdx, setOpenIdx] = useState<number | null>(0);
  const prefersReduced = useReducedMotion();

  return (
    <section id="faq" aria-labelledby="faq-heading" className="scroll-mt-24 mx-auto max-w-[820px] px-5 py-16 sm:px-6 sm:py-20">
      <div className="mb-12 text-center">
        <h2
          id="faq-heading"
          className="text-[clamp(30px,4.4vw,46px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]"
        >
          <MaskReveal inView lines={[{ text: 'Good to know.' }]} />
        </h2>
      </div>

      <BlurFade>
        <div className="divide-y divide-[rgba(255,255,255,0.12)] border-y border-[rgba(255,255,255,0.12)]">
          {FAQ_ITEMS.map((item, idx) => {
            const isOpen = openIdx === idx;
            const panelId = `faq-panel-${idx}`;
            const btnId = `faq-btn-${idx}`;
            return (
              <div key={item.q}>
                <button
                  id={btnId}
                  type="button"
                  aria-expanded={isOpen}
                  aria-controls={panelId}
                  onClick={() => setOpenIdx(isOpen ? null : idx)}
                  className="flex min-h-[64px] w-full items-center gap-4 py-5 text-left text-[17px] font-semibold text-[#ffffff] transition-colors hover:text-[#1ed760]"
                >
                  <motion.span
                    animate={{ rotate: isOpen ? 45 : 0 }}
                    transition={
                      prefersReduced
                        ? { duration: 0 }
                        : { duration: 0.2, ease: [0.22, 1, 0.36, 1] }
                    }
                    className="shrink-0 text-[#1ed760]"
                    aria-hidden="true"
                  >
                    <Plus size={18} strokeWidth={2.2} />
                  </motion.span>
                  <span>{item.q}</span>
                </button>

                <AnimatePresence initial={false}>
                  {isOpen && (
                    <motion.div
                      id={panelId}
                      role="region"
                      aria-labelledby={btnId}
                      initial={prefersReduced ? { opacity: 1 } : { height: 0, opacity: 0 }}
                      animate={{ height: 'auto', opacity: 1 }}
                      exit={prefersReduced ? { opacity: 0 } : { height: 0, opacity: 0 }}
                      transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
                      className="overflow-hidden"
                    >
                      <motion.p
                        initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -4 }}
                        animate={{ opacity: 1, y: 0 }}
                        exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -4 }}
                        transition={prefersReduced ? { duration: 0 } : { duration: 0.2, delay: 0.04, ease: [0.22, 1, 0.36, 1] }}
                        className="pb-6 pl-[34px] text-[15px] leading-[1.6] text-[#b3b3b3]"
                      >
                        {item.a}
                      </motion.p>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>
            );
          })}
        </div>
      </BlurFade>
    </section>
  );
}

export function SiteFooter({ onNavigate }: { onNavigate: (href: string) => void }) {
  const year = new Date().getFullYear();

  return (
    <footer className="relative overflow-hidden border-t border-[rgba(255,255,255,0.1)] bg-[#09080e] pt-16">
      <div className="relative z-10 mx-auto max-w-[1160px] px-5 sm:px-6">
        <div className="grid grid-cols-1 gap-10 md:grid-cols-[1.5fr_repeat(3,1fr)]">
          <div>
            <AppLink
              href="/"
              onNavigate={onNavigate}
              className="inline-flex min-h-[44px] items-center gap-2.5 rounded-lg text-[17px] font-bold tracking-[-0.025em] text-[#ffffff] transition-colors hover:text-[#1ed760]"
            >
              <CadenceLogo size={26} />
              <span>Cadence Music</span>
            </AppLink>
            <p className="mt-3 max-w-[290px] text-[13.5px] leading-[1.55] text-[#b3b3b3]">
              Music, synced lyrics, and video podcasts on Android — with zero ads in your way.
            </p>
          </div>

          {FOOTER_COLUMNS.map((col) => (
            <nav key={col.heading} aria-label={col.heading}>
              <h2 className="mb-4 text-[12px] font-semibold tracking-[0.04em] text-[#b3b3b3]">
                {col.heading}
              </h2>
              <ul className="flex flex-col gap-3">
                {col.links.map((link) => {
                  const isExternal = 'external' in link && link.external;
                  const isRaw = 'raw' in link && link.raw;
                  if (isExternal || isRaw) {
                    return (
                      <li key={link.label}>
                        <a
                          href={link.href}
                          target={isExternal ? '_blank' : undefined}
                          rel={isExternal ? 'noopener noreferrer' : undefined}
                          className="text-[14px] font-medium text-[#ffffff] transition-colors hover:text-[#1ed760]"
                        >
                          {link.label}
                        </a>
                      </li>
                    );
                  }
                  return (
                    <li key={link.label}>
                      <AppLink
                        href={link.href}
                        onNavigate={onNavigate}
                        className="text-[14px] font-medium text-[#ffffff] transition-colors hover:text-[#1ed760]"
                      >
                        {link.label}
                      </AppLink>
                    </li>
                  );
                })}
              </ul>
            </nav>
          ))}
        </div>

        <div className="mt-12 flex flex-wrap items-center justify-between gap-4 border-t border-[rgba(255,255,255,0.08)] pt-6 text-[12px] text-[#b3b3b3] tabular-slashed">
          <span>&copy; {year} Cadence Music</span>
          <span>Made for listeners on Android</span>
        </div>
      </div>

      {/* Subtle colossal decorative CADENCE MUSIC wordmark */}
      <div
        aria-hidden="true"
        className="pointer-events-none mt-8 flex w-full items-end justify-center overflow-hidden pb-2"
      >
        <svg
          viewBox="0 0 1200 132"
          className="h-auto w-full max-w-[1440px] select-none"
          role="presentation"
          aria-hidden="true"
        >
          <text
            x="50%"
            y="112"
            textAnchor="middle"
            fill="rgba(255,255,255,0.06)"
            fontFamily="inherit"
            fontWeight="800"
            fontSize="126"
            letterSpacing="-5"
          >
            CADENCE MUSIC
          </text>
        </svg>
      </div>
    </footer>
  );
}
