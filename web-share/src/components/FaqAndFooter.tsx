import { useRef, useState } from 'react';
import { motion, useReducedMotion, useScroll, useTransform } from 'motion/react';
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
    <section
      id="faq"
      aria-labelledby="faq-heading"
      className="scroll-mt-24 mx-auto max-w-[820px] px-5 py-16 sm:px-6 sm:py-20"
    >
      <div className="mb-12 text-center">
        <span className="font-mono-meta mb-3 inline-block text-[12px] uppercase text-[#9b96ad]">
          04 / FAQ
        </span>
        <h2
          id="faq-heading"
          className="text-[clamp(30px,4.4vw,46px)] font-extrabold leading-[1.05] tracking-[-0.038em] text-[#ffffff]"
        >
          <MaskReveal inView lines={[{ text: 'Good to know.' }]} />
        </h2>
      </div>

      <BlurFade>
        <div className="divide-y divide-[rgba(196,181,253,0.12)] border-y border-[rgba(196,181,253,0.12)]">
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
                        : { type: 'spring', stiffness: 360, damping: 26 }
                    }
                    className="shrink-0 text-[#1ed760]"
                    aria-hidden="true"
                  >
                    <Plus size={18} strokeWidth={2.2} />
                  </motion.span>
                  <span>{item.q}</span>
                </button>

                {/* Zero-reflow CSS grid accordion */}
                <div
                  id={panelId}
                  role="region"
                  aria-labelledby={btnId}
                  aria-hidden={!isOpen}
                  data-open={isOpen ? 'true' : 'false'}
                  className="accordion-grid"
                >
                  <div>
                    <p className="max-w-[62ch] pb-6 pl-[34px] text-[15px] leading-[1.6] text-[#b3b3b3]">
                      {item.a}
                    </p>
                  </div>
                </div>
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
  const footerRef = useRef<HTMLElement>(null);
  const prefersReduced = useReducedMotion();
  const { scrollYProgress } = useScroll({
    target: footerRef,
    offset: ['start end', 'end end'],
  });
  const wordmarkY = useTransform(scrollYProgress, [0, 1], ['24%', '0%']);
  const wordmarkOpacity = useTransform(scrollYProgress, [0, 0.85], [0.35, 1]);

  return (
    <footer
      ref={footerRef}
      className="relative overflow-hidden border-t border-[rgba(196,181,253,0.12)] bg-[#09080e] pt-16"
    >
      <div className="relative z-10 mx-auto max-w-[1160px] px-5 sm:px-6">
        <div className="grid grid-cols-1 gap-10 lg:grid-cols-[1.35fr_2fr]">
          <div>
            <AppLink
              href="/"
              onNavigate={onNavigate}
              className="inline-flex min-h-[44px] items-center gap-2.5 rounded-lg text-[17px] font-bold tracking-[-0.025em] text-[#ffffff] transition-colors hover:text-[#1ed760]"
            >
              <CadenceLogo size={26} />
              <span>Cadence Music</span>
            </AppLink>
            <p className="mt-3 max-w-[30ch] text-[13.5px] leading-[1.58] text-[#b3b3b3]">
              Music, synced lyrics, and video podcasts on Android — with zero ads in your way.
            </p>
          </div>

          <div className="grid grid-cols-2 gap-8 sm:grid-cols-3">
            {FOOTER_COLUMNS.map((col) => (
              <nav key={col.heading} aria-label={col.heading}>
                <h2 className="font-mono-meta mb-4 text-[11px] font-semibold uppercase text-[#9b96ad]">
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
        </div>

        <div className="font-mono-meta mt-12 flex flex-wrap items-center justify-between gap-4 border-t border-[rgba(196,181,253,0.08)] pt-6 text-[11.5px] text-[#9b96ad]">
          <span>&copy; {year} Cadence Music · GPLv3</span>
          <span>Built on Echo Music &amp; Metrolist</span>
        </div>
      </div>

      {/* Monumental scrubbed arch wordmark */}
      <div
        aria-hidden="true"
        className="pointer-events-none mt-8 flex w-full items-end justify-center overflow-hidden pb-4"
      >
        <motion.span
          style={
            prefersReduced
              ? { y: 0, opacity: 1 }
              : { y: wordmarkY, opacity: wordmarkOpacity }
          }
          className="footer-arch-wordmark whitespace-nowrap text-[clamp(40px,12.2vw,176px)] font-extrabold leading-[0.88] tracking-[-0.045em] uppercase will-change-transform"
        >
          Cadence Music
        </motion.span>
      </div>
    </footer>
  );
}
