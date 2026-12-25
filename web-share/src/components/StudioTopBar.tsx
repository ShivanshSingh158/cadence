import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useScroll, useSpring } from 'motion/react';
import { ArrowRight, Menu, Pause, Play, X } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import { CHAPTERS } from '../data/siteContent';
import type { AppRoute } from '../hooks/useRoute';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';

interface StudioTopBarProps {
  route: AppRoute;
  onNavigate: (href: string) => void;
}

const ROUTE_LABELS: Record<AppRoute, string> = {
  '/': 'CADENCEPLAY.VERCEL.APP',
  '/download': 'CADENCE / DOWNLOAD',
  '/changelog': 'CADENCE / CHANGELOG',
  '/verify': 'CADENCE / VERIFY',
};

export function StudioTopBar({ route, onNavigate }: StudioTopBarProps) {
  const { isPlaying, togglePlaying, prefersReduced } = useMotionPlayback();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const toggleRef = useRef<HTMLButtonElement>(null);

  const { scrollYProgress } = useScroll();
  const scaleX = useSpring(scrollYProgress, {
    stiffness: 180,
    damping: 30,
    restDelta: 0.001,
  });

  useEffect(() => {
    if (!drawerOpen) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setDrawerOpen(false);
        toggleRef.current?.focus();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [drawerOpen]);

  return (
    <>
      {/* Top 2px gradient progress line */}
      <motion.div
        aria-hidden="true"
        className="pointer-events-none fixed left-0 right-0 top-0 z-[130] h-[2px] origin-left"
        style={{
          scaleX: prefersReduced ? scrollYProgress : scaleX,
          background: 'var(--accent-gradient)',
        }}
      />

      {/* Minimal top strip */}
      <header className="fixed left-0 right-0 top-0 z-[100] h-[64px] border-b border-[var(--line-subtle)] bg-[#09070a]/78 backdrop-blur-md lg:left-[72px]">
        <div className="mx-auto flex h-full max-w-[1280px] items-center justify-between gap-3 px-4 sm:px-8">
          {/* Left: Mobile menu button + brand or desktop breadcrumb */}
          <div className="flex min-w-0 items-center gap-2.5">
            <button
              ref={toggleRef}
              type="button"
              aria-label={drawerOpen ? 'Close menu' : 'Open menu'}
              aria-expanded={drawerOpen}
              aria-controls="mobile-studio-drawer"
              onClick={() => setDrawerOpen(true)}
              className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg border border-[var(--line-default)] text-[var(--ink-primary)] transition-colors hover:border-[var(--line-strong)] lg:hidden"
            >
              <Menu size={17} strokeWidth={1.9} />
            </button>

            <AppLink
              href="/"
              onNavigate={onNavigate}
              className="inline-flex min-w-0 items-center gap-2 whitespace-nowrap lg:hidden"
            >
              <CadenceLogo size={22} />
              <span className="truncate text-[15px] font-bold tracking-[-0.025em] text-[var(--ink-primary)]">
                Cadence Music
              </span>
            </AppLink>

            <AppLink
              href="/"
              onNavigate={onNavigate}
              className="hidden font-mono text-[11.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] transition-colors hover:text-[var(--ink-primary)] lg:inline-flex"
            >
              {ROUTE_LABELS[route]}
            </AppLink>
          </div>

          {/* Right: Quiet secondary route links (desktop) + single hairline CTA */}
          <div className="flex shrink-0 items-center gap-6">
            <nav aria-label="Secondary" className="hidden items-center gap-5 md:flex">
              <AppLink
                href="/changelog"
                onNavigate={onNavigate}
                className={`font-mono text-[11.5px] font-medium tracking-[0.08em] uppercase transition-colors ${
                  route === '/changelog'
                    ? 'text-[var(--accent-rose)]'
                    : 'text-[var(--ink-muted)] hover:text-[var(--ink-primary)]'
                }`}
              >
                Changelog
              </AppLink>
              <AppLink
                href="/verify"
                onNavigate={onNavigate}
                className={`font-mono text-[11.5px] font-medium tracking-[0.08em] uppercase transition-colors ${
                  route === '/verify'
                    ? 'text-[var(--accent-rose)]'
                    : 'text-[var(--ink-muted)] hover:text-[var(--ink-primary)]'
                }`}
              >
                Verify
              </AppLink>
            </nav>

            <AppLink
              href="/download"
              onNavigate={onNavigate}
              className="studio-btn studio-btn-primary group !min-h-[38px] !px-3.5 sm:!px-4 !text-[11px]"
            >
              <span className="btn-dot h-1.5 w-1.5 rounded-full bg-[var(--accent-rose)]" aria-hidden="true" />
              <span className="hidden sm:inline">Download APK</span>
              <span className="sm:hidden">Download</span>
              <ArrowRight
                size={13}
                strokeWidth={2.2}
                className="transition-transform duration-150 group-hover:translate-x-0.5"
                aria-hidden="true"
              />
            </AppLink>
          </div>
        </div>
      </header>

      {/* Mobile slide-in LEFT Studio Drawer */}
      <AnimatePresence>
        {drawerOpen && (
          <>
            <motion.div
              aria-hidden="true"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.2 }}
              onClick={() => {
                setDrawerOpen(false);
                toggleRef.current?.focus();
              }}
              className="fixed inset-0 z-[140] bg-black/70 backdrop-blur-sm lg:hidden"
            />
            <motion.nav
              id="mobile-studio-drawer"
              aria-label="Mobile chapters and pages"
              initial={prefersReduced ? { opacity: 0 } : { x: '-100%' }}
              animate={{ x: 0, opacity: 1 }}
              exit={prefersReduced ? { opacity: 0 } : { x: '-100%' }}
              transition={{ duration: 0.26, ease: [0.22, 1, 0.36, 1] }}
              className="fixed bottom-0 left-0 top-0 z-[150] flex w-[280px] max-w-[85vw] flex-col justify-between border-r border-[var(--line-default)] bg-[#0d0a0f] p-6 lg:hidden"
            >
              <div>
                <div className="mb-8 flex items-center justify-between border-b border-[var(--line-subtle)] pb-4">
                  <AppLink
                    href="/"
                    onNavigate={(href) => {
                      setDrawerOpen(false);
                      onNavigate(href);
                    }}
                    className="inline-flex items-center gap-2.5 text-[16px] font-bold text-[var(--ink-primary)]"
                  >
                    <CadenceLogo size={24} />
                    <span>Cadence Music</span>
                  </AppLink>
                  <button
                    type="button"
                    aria-label="Close menu"
                    onClick={() => {
                      setDrawerOpen(false);
                      toggleRef.current?.focus();
                    }}
                    className="flex h-9 w-9 items-center justify-center rounded-lg border border-[var(--line-default)] text-[var(--ink-primary)]"
                  >
                    <X size={16} />
                  </button>
                </div>

                <div className="font-mono text-[10.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
                  Chapters
                </div>
                <ul className="mt-3 flex flex-col gap-1">
                  {CHAPTERS.map((ch) => (
                    <li key={ch.id}>
                      <AppLink
                        href={`/#${ch.id}`}
                        onNavigate={(href) => {
                          setDrawerOpen(false);
                          onNavigate(href);
                        }}
                        className="flex min-h-[44px] items-center gap-3 rounded-lg px-2 text-[15px] font-semibold text-[var(--ink-primary)] transition-colors hover:bg-[rgba(244,114,182,0.1)]"
                      >
                        <span className="font-mono text-[11px] text-[var(--accent-rose)] tabular-slashed">
                          {ch.num}
                        </span>
                        <span>{ch.label}</span>
                      </AppLink>
                    </li>
                  ))}
                </ul>

                <div className="mt-7 font-mono text-[10.5px] font-medium tracking-[0.14em] text-[var(--ink-muted)] uppercase">
                  Pages
                </div>
                <ul className="mt-3 flex flex-col gap-1">
                  {[
                    ['/download', 'Download Hub'],
                    ['/changelog', 'Changelog'],
                    ['/verify', 'Verify & App Links'],
                  ].map(([href, label]) => (
                    <li key={href}>
                      <AppLink
                        href={href}
                        onNavigate={(target) => {
                          setDrawerOpen(false);
                          onNavigate(target);
                        }}
                        className="flex min-h-[42px] items-center rounded-lg px-2 text-[14.5px] font-medium text-[var(--ink-secondary)] transition-colors hover:bg-[rgba(244,114,182,0.08)] hover:text-[var(--ink-primary)]"
                      >
                        {label}
                      </AppLink>
                    </li>
                  ))}
                </ul>
              </div>

              <button
                type="button"
                onClick={togglePlaying}
                className="studio-btn w-full justify-between"
              >
                <span>{isPlaying ? 'Motion: Playing' : 'Motion: Paused'}</span>
                {isPlaying ? <Pause size={14} /> : <Play size={14} />}
              </button>
            </motion.nav>
          </>
        )}
      </AnimatePresence>
    </>
  );
}
