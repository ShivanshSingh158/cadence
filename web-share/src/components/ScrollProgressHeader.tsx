import { useEffect, useRef, useState } from 'react';
import {
  AnimatePresence,
  motion,
  useMotionValueEvent,
  useReducedMotion,
  useScroll,
  useSpring,
} from 'motion/react';
import { Menu, X } from 'lucide-react';
import { useLenis } from 'lenis/react';
import type { AppRoute } from '../hooks/useRoute';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';

const HOME_NAV_ITEMS = [
  { id: 'showcase', label: 'Preview', href: '/#showcase' },
  { id: 'features', label: 'Features', href: '/#features' },
  { id: 'highlights', label: 'Moments', href: '/#highlights' },
  { id: 'studio-deck', label: 'Studio', href: '/#studio-deck' },
  { id: 'faq', label: 'FAQ', href: '/#faq' },
] as const;

interface ScrollProgressHeaderProps {
  route: AppRoute;
  onNavigate: (href: string) => void;
}

export function ScrollProgressHeader({ route, onNavigate }: ScrollProgressHeaderProps) {
  const [floating, setFloating] = useState(false);
  const [hidden, setHidden] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [activeSection, setActiveSection] = useState<string>('');
  const lastYRef = useRef(0);
  const toggleRef = useRef<HTMLButtonElement>(null);
  const prefersReduced = useReducedMotion();
  const lenis = useLenis();

  const { scrollY, scrollYProgress } = useScroll();
  const scaleX = useSpring(scrollYProgress, {
    stiffness: 180,
    damping: 30,
    restDelta: 0.001,
  });

  useMotionValueEvent(scrollY, 'change', (latest) => {
    const prev = lastYRef.current;
    const delta = latest - prev;
    lastYRef.current = latest;

    setFloating(latest > 48);

    if (menuOpen || prefersReduced || latest < 180) {
      setHidden(false);
      return;
    }
    if (delta > 8 && latest > 260) {
      setHidden(true);
    } else if (delta < -6) {
      setHidden(false);
    }
  });

  useEffect(() => {
    if (route !== '/') {
      setActiveSection('');
      return;
    }
    const ids = HOME_NAV_ITEMS.map((item) => item.id);
    const elements = ids
      .map((id) => document.getElementById(id))
      .filter((el): el is HTMLElement => Boolean(el));

    if (elements.length === 0 || !('IntersectionObserver' in window)) return;

    const obs = new IntersectionObserver(
      (entries) => {
        const visible = entries
          .filter((e) => e.isIntersecting)
          .sort((a, b) => b.intersectionRatio - a.intersectionRatio);
        if (visible[0]?.target.id) {
          setActiveSection(visible[0].target.id);
        }
      },
      { rootMargin: '-28% 0px -50% 0px', threshold: [0.05, 0.25, 0.5] }
    );

    elements.forEach((el) => obs.observe(el));
    return () => obs.disconnect();
  }, [route]);

  useEffect(() => {
    if (menuOpen) {
      lenis?.stop();
    } else {
      lenis?.start();
    }
    return () => {
      lenis?.start();
    };
  }, [menuOpen, lenis]);

  useEffect(() => {
    if (!menuOpen) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setMenuOpen(false);
        toggleRef.current?.focus();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [menuOpen]);

  return (
    <>
      {/* Top viewport scroll progress bar */}
      <motion.div
        aria-hidden="true"
        className="fixed top-0 left-0 right-0 z-[130] h-[2.5px] origin-left pointer-events-none"
        style={{
          scaleX,
          background: 'linear-gradient(90deg, #a855f7 0%, #c084fc 48%, #1ed760 100%)',
        }}
      />

      <div className="pointer-events-none fixed inset-x-0 top-0 z-[100] flex justify-center px-2.5 sm:px-6">
        <motion.header
          initial={false}
          animate={{
            y: hidden ? -104 : 0,
          }}
          transition={
            prefersReduced
              ? { duration: 0 }
              : { type: 'spring', stiffness: 320, damping: 34, mass: 0.7 }
          }
          className={`pointer-events-auto relative w-full transition-[max-width,margin-top,border-radius,height,background-color,border-color,box-shadow] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${
            floating
              ? 'mt-3 h-[56px] max-w-[940px] rounded-full border border-[rgba(255,255,255,0.2)] bg-[#111018]/86 backdrop-blur-xl shadow-[0_18px_48px_rgba(18,18,18,0.68)]'
              : 'mt-0 h-[72px] max-w-[1160px] rounded-none border border-transparent bg-transparent backdrop-blur-sm'
          }`}
        >
          <div className="flex h-full items-center justify-between gap-1.5 px-2.5 sm:gap-4 sm:px-5">
            <AppLink
              href="/"
              onNavigate={onNavigate}
              className="inline-flex min-h-[40px] shrink-0 items-center gap-1.5 whitespace-nowrap rounded-full px-1.5 text-[14px] font-bold tracking-[-0.025em] text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.09)] sm:gap-2 sm:px-2 sm:text-[16px]"
            >
              <CadenceLogo size={22} className="shrink-0 sm:h-6 sm:w-6" />
              <span>Cadence Music</span>
            </AppLink>

            <nav aria-label="Primary" className="hidden items-center gap-0.5 md:flex">
              {HOME_NAV_ITEMS.map((item) => {
                const isActive = route === '/' && activeSection === item.id;
                return (
                  <AppLink
                    key={item.id}
                    href={item.href}
                    onNavigate={onNavigate}
                    className={`relative rounded-full px-3.5 py-2 text-[13.5px] font-semibold transition-colors ${
                      isActive ? 'text-[#ffffff]' : 'text-[#b3b3b3] hover:text-[#ffffff]'
                    }`}
                  >
                    {isActive && (
                      <motion.span
                        layoutId="nav-active-pill"
                        transition={{ type: 'spring', stiffness: 380, damping: 32 }}
                        className="absolute inset-0 -z-10 rounded-full border border-[rgba(255,255,255,0.18)] bg-[rgba(29,185,84,0.16)]"
                      />
                    )}
                    {item.label}
                  </AppLink>
                );
              })}
            </nav>

            <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
              <AppLink
                href="/download"
                onNavigate={onNavigate}
                className="inline-flex min-h-[36px] items-center justify-center rounded-full bg-[#1ed760] px-3.5 text-[12.5px] font-bold text-[#000000] transition-[transform,filter,box-shadow] duration-150 hover:brightness-105 hover:shadow-[0_0_24px_rgba(30,215,96,0.38)] active:scale-[0.98] sm:min-h-[38px] sm:px-5 sm:text-[13.5px]"
              >
                Download
              </AppLink>

              <button
                ref={toggleRef}
                type="button"
                aria-label={menuOpen ? 'Close navigation menu' : 'Open navigation menu'}
                aria-expanded={menuOpen}
                aria-controls="mobile-nav-drawer"
                onClick={() => setMenuOpen((prev) => !prev)}
                className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full border border-[rgba(255,255,255,0.16)] bg-[#111018]/90 text-[#ffffff] transition-colors hover:bg-[#171521] sm:h-10 sm:w-10 md:hidden"
              >
                <AnimatePresence mode="wait" initial={false}>
                  {menuOpen ? (
                    <motion.span
                      key="close"
                      initial={prefersReduced ? { opacity: 1 } : { opacity: 0, rotate: -45, scale: 0.8 }}
                      animate={{ opacity: 1, rotate: 0, scale: 1 }}
                      exit={prefersReduced ? { opacity: 0 } : { opacity: 0, rotate: 45, scale: 0.8 }}
                      transition={prefersReduced ? { duration: 0 } : { duration: 0.14 }}
                      className="flex items-center justify-center"
                    >
                      <X size={17} strokeWidth={2} />
                    </motion.span>
                  ) : (
                    <motion.span
                      key="menu"
                      initial={prefersReduced ? { opacity: 1 } : { opacity: 0, rotate: 45, scale: 0.8 }}
                      animate={{ opacity: 1, rotate: 0, scale: 1 }}
                      exit={prefersReduced ? { opacity: 0 } : { opacity: 0, rotate: -45, scale: 0.8 }}
                      transition={prefersReduced ? { duration: 0 } : { duration: 0.14 }}
                      className="flex items-center justify-center"
                    >
                      <Menu size={17} strokeWidth={2} />
                    </motion.span>
                  )}
                </AnimatePresence>
              </button>
            </div>
          </div>

          <AnimatePresence>
            {menuOpen && (
              <motion.nav
                id="mobile-nav-drawer"
                aria-label="Mobile navigation"
                initial={{ opacity: 0, y: -8, scale: 0.98 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                exit={{ opacity: 0, y: -8, scale: 0.98 }}
                transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
                className="absolute left-0 right-0 top-[calc(100%+10px)] rounded-3xl border border-[rgba(255,255,255,0.16)] bg-[#111018]/96 p-3 backdrop-blur-xl shadow-[0_24px_56px_rgba(18,18,18,0.72)] md:hidden"
              >
                <ul className="flex flex-col gap-0.5">
                  {HOME_NAV_ITEMS.map((item) => (
                    <li key={item.id}>
                      <AppLink
                        href={item.href}
                        onNavigate={(href) => {
                          setMenuOpen(false);
                          onNavigate(href);
                        }}
                        className="flex min-h-[46px] items-center rounded-2xl px-4 text-[15px] font-semibold text-[#ffffff] transition-colors hover:bg-[rgba(255,255,255,0.1)]"
                      >
                        {item.label}
                      </AppLink>
                    </li>
                  ))}
                  <li className="mt-1 border-t border-[rgba(255,255,255,0.1)] pt-1">
                    <AppLink
                      href="/changelog"
                      onNavigate={(href) => {
                        setMenuOpen(false);
                        onNavigate(href);
                      }}
                      className="flex min-h-[44px] items-center rounded-2xl px-4 text-[14px] font-medium text-[#b3b3b3] transition-colors hover:bg-[rgba(255,255,255,0.08)] hover:text-[#ffffff]"
                    >
                      Changelog
                    </AppLink>
                  </li>
                  <li>
                    <AppLink
                      href="/verify"
                      onNavigate={(href) => {
                        setMenuOpen(false);
                        onNavigate(href);
                      }}
                      className="flex min-h-[44px] items-center rounded-2xl px-4 text-[14px] font-medium text-[#b3b3b3] transition-colors hover:bg-[rgba(255,255,255,0.08)] hover:text-[#ffffff]"
                    >
                      Verify &amp; App Links
                    </AppLink>
                  </li>
                </ul>
              </motion.nav>
            )}
          </AnimatePresence>
        </motion.header>
      </div>
    </>
  );
}
