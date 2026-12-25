import { useRef } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { Download, FileText, Github, ShieldCheck } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { AppLink } from '../AppLink';

const DOCK_ITEMS = [
  { label: 'Download', href: '/download', Icon: Download, external: false },
  { label: 'Changelog', href: '/changelog', Icon: FileText, external: false },
  { label: 'Verify', href: '/verify', Icon: ShieldCheck, external: false },
  {
    label: 'GitHub',
    href: 'https://github.com/ShivanshSingh158/cadence/releases',
    Icon: Github,
    external: true,
  },
] as const;

export function StudioFinale({ onNavigate }: { onNavigate: (href: string) => void }) {
  const orbRef = useRef<HTMLDivElement>(null);
  const { prefersReduced } = useMotionPlayback();
  const year = new Date().getFullYear();

  const { scrollYProgress } = useScroll({
    target: orbRef,
    offset: ['start end', 'end end'],
  });
  const ringScale = useTransform(scrollYProgress, [0, 1], [0.88, 1.06]);

  return (
    <footer className="relative w-full overflow-hidden pt-20">
      {/* Monumental glowing orb statement */}
      <div
        ref={orbRef}
        className="relative flex min-h-[68svh] flex-col items-center justify-center px-5 text-center sm:px-8"
      >
        <motion.div
          aria-hidden="true"
          style={prefersReduced ? undefined : { scale: ringScale }}
          className="pointer-events-none absolute left-1/2 top-1/2 h-[300px] w-[300px] -translate-x-1/2 -translate-y-1/2 rounded-full border border-[rgba(244,114,182,0.22)] sm:h-[440px] sm:w-[440px]"
        >
          <div
            className="h-full w-full rounded-full"
            style={{
              background:
                'radial-gradient(circle, rgba(244,114,182,0.22) 0%, rgba(251,146,60,0.10) 44%, transparent 72%)',
            }}
          />
        </motion.div>

        <h2 className="relative z-10 text-[clamp(44px,8.6vw,108px)] font-extrabold leading-[1.0] tracking-[-0.045em] text-[var(--ink-primary)]">
          <span>Just press </span>
          <span
            style={{
              backgroundImage: 'var(--accent-gradient)',
              WebkitBackgroundClip: 'text',
              backgroundClip: 'text',
              color: 'transparent',
            }}
          >
            play.
          </span>
        </h2>

        <p className="relative z-10 mt-5 max-w-[460px] text-[16px] leading-[1.58] text-[var(--ink-muted)]">
          One signed Android release. Zero ads. Everything you listen to kept in one quiet place.
        </p>

        {/* Centered 4-icon Action Dock (circles reserved strictly here!) */}
        <nav
          aria-label="Quick actions"
          className="relative z-10 mt-12 flex items-center gap-3 rounded-[20px] border border-[var(--line-default)] bg-[#110d13]/88 p-3 backdrop-blur-md sm:gap-5 sm:px-6 sm:py-4"
          style={{ boxShadow: 'var(--shadow-glow)' }}
        >
          {DOCK_ITEMS.map(({ label, href, Icon, external }) => {
            const inner = (
              <>
                <span className="flex h-12 w-12 items-center justify-center rounded-full border border-[var(--line-default)] bg-[#18121b] text-[var(--ink-secondary)] transition-[transform,background-color,border-color,color,box-shadow] duration-200 group-hover:-translate-y-1 group-hover:border-[var(--accent-rose)] group-hover:bg-[rgba(244,114,182,0.18)] group-hover:text-[var(--ink-primary)] group-hover:shadow-[0_12px_28px_rgba(244,114,182,0.28)] sm:h-14 sm:w-14">
                  <Icon size={20} strokeWidth={1.85} aria-hidden="true" />
                </span>
                <span className="font-mono text-[10.5px] font-medium tracking-[0.06em] text-[var(--ink-muted)] transition-colors group-hover:text-[var(--ink-primary)]">
                  {label}
                </span>
              </>
            );

            if (external) {
              return (
                <a
                  key={label}
                  href={href}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="group flex flex-col items-center gap-2 px-1 sm:px-2"
                >
                  {inner}
                </a>
              );
            }

            return (
              <AppLink
                key={label}
                href={href}
                onNavigate={onNavigate}
                className="group flex flex-col items-center gap-2 px-1 sm:px-2"
              >
                {inner}
              </AppLink>
            );
          })}
        </nav>

        <div className="relative z-10 mt-10 flex flex-wrap items-center justify-center gap-x-4 gap-y-2 font-mono text-[11px] tracking-[0.04em] text-[var(--ink-muted)] tabular-slashed">
          <span>&copy; {year} Cadence Music</span>
          <span aria-hidden="true">·</span>
          <span>Android 8.0+</span>
          <span aria-hidden="true">·</span>
          <span>Does not host audio files</span>
          <span aria-hidden="true">·</span>
          <span>Made by Shivansh</span>
        </div>
      </div>

      {/* Colossal edge-to-edge CADENCE MUSIC arch wordmark */}
      <div className="mx-auto mt-10 w-full max-w-[1440px] px-3 sm:px-6">
        <div
          aria-hidden="true"
          className="relative flex w-full items-end justify-center overflow-hidden rounded-t-[36px] border-x border-t border-[rgba(244,114,182,0.28)] px-3 pt-6 pb-2 sm:rounded-t-[64px] sm:pt-10"
          style={{
            background:
              'linear-gradient(180deg, rgba(244,114,182,0.24) 0%, rgba(251,146,60,0.12) 48%, rgba(9,7,10,0.92) 100%)',
          }}
        >
          <span className="select-none whitespace-nowrap text-center text-[clamp(36px,11.6vw,176px)] font-extrabold leading-[0.86] tracking-[-0.055em] text-[#f8f4f6]">
            CADENCE MUSIC
          </span>
        </div>
      </div>
    </footer>
  );
}
