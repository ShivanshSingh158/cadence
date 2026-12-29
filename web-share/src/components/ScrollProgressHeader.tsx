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
  { id: 'studio-deck', index: '01', label: 'Preview', href: '/#studio-deck' },
  { id: 'features', index: '02', label: 'Features', href: '/#features' },
  { id: 'capabilities', index: '03', label: 'Why Cadence', href: '/#capabilities' },
  { id: 'faq', index: '04', label: 'FAQ', href: '/#faq' },
] as const;

interface ScrollProgressHeaderProps {
  route: AppRoute;
  onNavigate: (href: string) => void;
}

export function ScrollProgressHeader({ route, onNavigate }: ScrollProgressHeaderProps) {
  const [scrolled, setScrolled] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [activeSection, setActiveSection] = useState<string>('');
  const toggleRef = useRef<HTMLButtonElement>(null);
  const prefersReduced = useReducedMotion();
  const lenis = useLenis();

  const { scrollY, scrollYProgress } = useScroll();
  const scaleX = useSpring(scrollYProgress, {
    stiffness: 260,
    damping: 36,
    restDelta: 0.001,
  });
  const activeNavItem =
    route === '/' ? HOME_NAV_ITEMS.find((item) => item.id === activeSection) : undefined;

  useMotionValueEvent(scrollY, 'change', (latest) => {
    setScrolled(latest > 40);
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
      {/* Subtle 1.5px viewport scroll hairline */}
      <motion.div
        aria-hidden="true"
        className="fixed top-0 left-0 right-0 z-[130] h-[1.5px] origin-left bg-[#1ed760]/85 pointer-events-none"
        style={{ scaleX }}
      />

      <header
        className={`fixed inset-x-0 top-0 z-[100] h-[64px] border-b transition-[background-color,border-color] duration-200 ${
          scrolled
            ? 'border-[rgba(196,181,253,0.12)] bg-[#09080e]/90 backdrop-blur-md'
            : 'border-transparent bg-transparent'
        }`}
      >
        <div className="mx-auto flex h-full w-full max-w-[1160px] items-center justify-between gap-2 px-5 sm:px-6">
          <AppLink
            href="/"
            onNavigate={onNavigate}
            className="inline-flex min-h-[40px] shrink-0 items-center gap-2 whitespace-nowrap rounded-md text-[15px] font-bold tracking-[-0.025em] text-[#ffffff] transition-opacity hover:opacity-85 sm:text-[16px]"
          >
            <CadenceLogo size={22} className="shrink-0" />
            <span>Cadence Music</span>
          </AppLink>

          <nav aria-label="Primary" className="hidden items-center gap-6 md:flex">
            {HOME_NAV_ITEMS.map((item) => {
              const isActive = route === '/' && activeSection === item.id;
              return (
                <AppLink
                  key={item.id}
                  href={item.href}
                  onNavigate={onNavigate}
                  className={`relative py-2 text-[13.5px] font-medium transition-colors ${
                    isActive ? 'text-[#ffffff]' : 'text-[#b3b3b3] hover:text-[#ffffff]'
                  }`}
                >
                  {item.label}
                  {isActive && (
                    <motion.span
                      layoutId="nav-active-underline"
                      transition={
                        prefersReduced
                          ? { duration: 0 }
                          : { type: 'spring', stiffness: 420, damping: 36 }
                      }
                      className="absolute inset-x-0 bottom-0 h-[1.5px] bg-[#1ed760]"
                    />
                  )}
                </AppLink>
              );
            })}
          </nav>

          <div className="flex shrink-0 items-center gap-3">
            {route === '/' && activeNavItem && (
              <div
                aria-hidden="true"
                className="hidden h-5 min-w-[104px] items-center justify-end overflow-hidden font-mono-meta text-[11px] font-medium uppercase text-[#9b96ad] lg:flex"
              >
                <AnimatePresence mode="wait" initial={false}>
                  <motion.span
                    key={activeNavItem.id}
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, y: -6 }}
                    transition={
                      prefersReduced
                        ? { duration: 0 }
                        : { duration: 0.16, ease: [0.16, 1, 0.3, 1] }
                    }
                    className="whitespace-nowrap"
                  >
                    <span className="text-[#1ed760]">{activeNavItem.index}</span>
                    <span className="mx-1.5 opacity-40">/</span>
                    <span>{activeNavItem.label}</span>
                  </motion.span>
                </AnimatePresence>
              </div>
            )}
            <AppLink
              href="/download"
              onNavigate={onNavigate}
              className="tactile-press inline-flex min-h-[38px] items-center justify-center rounded-full bg-[#1ed760] px-4.5 text-[13px] font-bold text-[#000000] transition-[transform,filter] duration-150 hover:brightness-105 sm:px-5 sm:text-[13.5px]"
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
              className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-full border border-[rgba(196,181,253,0.16)] bg-[#111018] text-[#ffffff] transition-colors hover:bg-[#171521] md:hidden"
            >
              <AnimatePresence mode="wait" initial={false}>
                {menuOpen ? (
                  <motion.span
                    key="close"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, rotate: -45, scale: 0.85 }}
                    animate={{ opacity: 1, rotate: 0, scale: 1 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, rotate: 45, scale: 0.85 }}
                    transition={prefersReduced ? { duration: 0 } : { duration: 0.14 }}
                    className="flex items-center justify-center"
                  >
                    <X size={17} strokeWidth={2} />
                  </motion.span>
                ) : (
                  <motion.span
                    key="menu"
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, rotate: 45, scale: 0.85 }}
                    animate={{ opacity: 1, rotate: 0, scale: 1 }}
                    exit={prefersReduced ? { opacity: 0 } : { opacity: 0, rotate: -45, scale: 0.85 }}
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
              initial={{ opacity: 0, y: -6 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -6 }}
              transition={{ duration: 0.18, ease: [0.16, 1, 0.3, 1] }}
              className="border-b border-[rgba(196,181,253,0.14)] bg-[#111018] px-5 py-3 shadow-[0_24px_48px_rgba(0,0,0,0.65)] md:hidden"
            >
              <ul className="flex flex-col gap-0.5">
                {HOME_NAV_ITEMS.map((item, i) => (
                  <motion.li
                    key={item.id}
                    initial={prefersReduced ? { opacity: 1 } : { opacity: 0, y: -4 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={
                      prefersReduced
                        ? { duration: 0 }
                        : { duration: 0.18, delay: i * 0.025, ease: [0.16, 1, 0.3, 1] }
                    }
                  >
                    <AppLink
                      href={item.href}
                      onNavigate={(href) => {
                        setMenuOpen(false);
                        onNavigate(href);
                      }}
                      className="flex min-h-[46px] items-center justify-between rounded-xl px-3 text-[15px] font-semibold text-[#ffffff] transition-colors hover:bg-white/[0.06]"
                    >
                      <span>{item.label}</span>
                      <span className="font-mono-meta text-[11px] text-[#9b96ad]">{item.index}</span>
                    </AppLink>
                  </motion.li>
                ))}
                <li className="mt-1 border-t border-white/[0.08] pt-1">
                  <AppLink
                    href="/changelog"
                    onNavigate={(href) => {
                      setMenuOpen(false);
                      onNavigate(href);
                    }}
                    className="flex min-h-[44px] items-center rounded-xl px-3 text-[14px] font-medium text-[#b3b3b3] transition-colors hover:bg-white/[0.05] hover:text-[#ffffff]"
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
                    className="flex min-h-[44px] items-center rounded-xl px-3 text-[14px] font-medium text-[#b3b3b3] transition-colors hover:bg-white/[0.05] hover:text-[#ffffff]"
                  >
                    Verify &amp; App Links
                  </AppLink>
                </li>
              </ul>
            </motion.nav>
          )}
        </AnimatePresence>
      </header>
    </>
  );
}
