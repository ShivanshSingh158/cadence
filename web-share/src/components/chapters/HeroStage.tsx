import { useRef, useState } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { ArrowRight } from 'lucide-react';
import { useMotionPlayback } from '../../context/MotionPlaybackContext';
import { APP_SCREENS, type ReleaseManifest } from '../../data/siteContent';
import { AppLink } from '../AppLink';
import { CadenceLogo } from '../CadenceLogo';
import { GlyphScrambleText } from '../GlyphScrambleText';

interface HeroStageProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
}

export function HeroStage({ release, onNavigate }: HeroStageProps) {
  const sectionRef = useRef<HTMLElement>(null);
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const [pointerPaused, setPointerPaused] = useState(false);

  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start start', 'end start'],
  });
  const headY = useTransform(scrollYProgress, [0, 1], [0, -54]);
  const headOpacity = useTransform(scrollYProgress, [0, 0.78], [1, 0.2]);

  return (
    <section
      id="hero"
      ref={sectionRef}
      className="relative flex min-h-[100svh] w-full flex-col justify-between overflow-x-clip pt-[88px]"
    >
      {/* Subtle rose-copper studio glow behind headline */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute left-1/2 top-[28%] h-[420px] w-[min(920px,96vw)] -translate-x-1/2 -translate-y-1/2 rounded-full opacity-90"
        style={{
          background:
            'radial-gradient(ellipse at 44% 48%, rgba(244,114,182,0.16) 0%, rgba(251,146,60,0.08) 44%, transparent 72%)',
        }}
      />

      {/* Centered Hero Copy */}
      <motion.div
        style={prefersReduced ? undefined : { y: headY, opacity: headOpacity }}
        className="relative z-10 mx-auto flex w-full max-w-[1040px] flex-1 flex-col items-center justify-center px-5 py-12 text-center sm:px-8"
      >
        <div className="mb-6 flex items-center gap-2.5">
          <CadenceLogo size={24} />
          <span className="font-mono text-[11.5px] font-medium tracking-[0.16em] text-[var(--ink-muted)] uppercase tabular-slashed">
            V{release.latestVersionName} · {release.sizeMb} MB · ANDROID 8.0+
          </span>
        </div>

        <h1
          id="main-heading"
          tabIndex={-1}
          className="max-w-[920px] text-[clamp(42px,8vw,104px)] font-extrabold leading-[1.0] tracking-[-0.045em] text-[var(--ink-primary)] focus:outline-none"
        >
          <GlyphScrambleText text="Sound, without the noise." />
        </h1>

        <p className="mt-6 max-w-[540px] text-[clamp(16px,2vw,20px)] leading-[1.55] text-[var(--ink-muted)]">
          An ad-free Android player built for uninterrupted listening.
        </p>

        <div className="mt-9 flex flex-wrap items-center justify-center gap-3.5">
          <a
            href="/download?direct=1"
            className="studio-btn studio-btn-primary group"
          >
            <span className="btn-dot h-1.5 w-1.5 rounded-full bg-[var(--accent-rose)]" aria-hidden="true" />
            <span>Download APK</span>
            <ArrowRight
              size={14}
              strokeWidth={2.2}
              className="transition-transform duration-150 group-hover:translate-x-1"
              aria-hidden="true"
            />
          </a>

          <AppLink
            href="/#experience"
            onNavigate={onNavigate}
            className="studio-btn group"
          >
            <span className="h-1.5 w-1.5 rounded-full bg-[var(--accent-copper)]" aria-hidden="true" />
            <span>Explore app</span>
            <ArrowRight
              size={14}
              strokeWidth={2.2}
              className="transition-transform duration-150 group-hover:translate-x-1"
              aria-hidden="true"
            />
          </AppLink>
        </div>
      </motion.div>

      {/* Bottom Live 8-Screen Real WebP Strip (visible above the fold!) */}
      <div
        className="hero-strip-mask relative z-10 w-full border-t border-[var(--line-subtle)] bg-[#0b080d]/55 py-6"
        data-paused={pointerPaused || !isPlaying ? 'true' : 'false'}
        onPointerDown={() => setPointerPaused(true)}
        onPointerUp={() => setPointerPaused(false)}
        onPointerLeave={() => setPointerPaused(false)}
        onPointerCancel={() => setPointerPaused(false)}
      >
        <div className="studio-marquee-track">
          {/* Primary accessible track */}
          <div className="flex items-end gap-4 pr-4 sm:gap-5 sm:pr-5">
            {APP_SCREENS.map((screen) => (
              <figure
                key={screen.id}
                className="group flex w-[164px] shrink-0 flex-col gap-2.5 sm:w-[192px] lg:w-[208px]"
              >
                <div className="relative overflow-hidden rounded-[12px] border border-[var(--line-subtle)] bg-[var(--bg-elevated)] transition-[transform,border-color,box-shadow] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] group-hover:-translate-y-2 group-hover:border-[var(--line-strong)] group-hover:shadow-[0_18px_40px_rgba(244,114,182,0.2)]">
                  <img
                    src={`/screenshots/${screen.file}`}
                    alt={`${screen.label} screen in Cadence Music`}
                    loading="eager"
                    draggable={false}
                    className="aspect-[9/19] w-full object-cover object-top"
                  />
                </div>
                <figcaption className="flex items-center justify-between gap-2 px-0.5 transition-transform duration-200 group-hover:translate-x-0.5">
                  <span className="truncate text-[13px] font-semibold text-[var(--ink-primary)]">
                    {screen.label}
                  </span>
                  <span className="shrink-0 font-mono text-[10.5px] text-[var(--ink-muted)]">
                    {screen.meta}
                  </span>
                </figcaption>
              </figure>
            ))}
          </div>

          {/* Seamless duplicate track (aria-hidden + inert) */}
          <div
            className="marquee-clone flex items-end gap-4 pr-4 sm:gap-5 sm:pr-5"
            aria-hidden="true"
            inert
          >
            {APP_SCREENS.map((screen) => (
              <figure
                key={`clone-${screen.id}`}
                className="group flex w-[164px] shrink-0 flex-col gap-2.5 sm:w-[192px] lg:w-[208px]"
              >
                <div className="relative overflow-hidden rounded-[12px] border border-[var(--line-subtle)] bg-[var(--bg-elevated)] transition-[transform,border-color,box-shadow] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] group-hover:-translate-y-2 group-hover:border-[var(--line-strong)] group-hover:shadow-[0_18px_40px_rgba(244,114,182,0.2)]">
                  <img
                    src={`/screenshots/${screen.file}`}
                    alt=""
                    loading="lazy"
                    draggable={false}
                    className="aspect-[9/19] w-full object-cover object-top"
                  />
                </div>
                <figcaption className="flex items-center justify-between gap-2 px-0.5">
                  <span className="truncate text-[13px] font-semibold text-[var(--ink-primary)]">
                    {screen.label}
                  </span>
                  <span className="shrink-0 font-mono text-[10.5px] text-[var(--ink-muted)]">
                    {screen.meta}
                  </span>
                </figcaption>
              </figure>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
