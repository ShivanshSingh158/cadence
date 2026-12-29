import { lazy, Suspense, useCallback, useRef, useState } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { ArrowRight, Check, Download, Pause, Play } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import type { ReleaseManifest } from '../data/siteContent';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';
import { MagneticButton } from './ui/MagneticButton';
import { MaskReveal } from './ui/MaskReveal';

const HeroScene3D = lazy(() => import('./HeroScene3D'));

interface AmbientHeroProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
}

function HeroStaticFallback() {
  return (
    <div aria-hidden="true" className="pointer-events-none relative h-full w-full">
      <div
        className="absolute inset-0"
        style={{
          background:
            'radial-gradient(ellipse 56% 58% at 26% 36%, rgba(168,85,247,0.28), rgba(91,43,224,0.12) 48%, rgba(9,8,14,0) 78%), radial-gradient(ellipse 46% 50% at 74% 48%, rgba(30,215,96,0.18), rgba(168,85,247,0.06) 52%, rgba(9,8,14,0) 80%)',
        }}
      />
      <div className="absolute right-[-4%] top-1/2 hidden -translate-y-1/2 opacity-[0.12] lg:block">
        <CadenceLogo size={460} variant="rim" />
      </div>
    </div>
  );
}

export function AmbientHero({ release, onNavigate }: AmbientHeroProps) {
  const sectionRef = useRef<HTMLElement>(null);
  const { isPlaying, prefersReduced, togglePlaying } = useMotionPlayback();
  const [webglUnavailable, setWebglUnavailable] = useState(false);

  const handleWebGLUnavailable = useCallback(() => {
    setWebglUnavailable(true);
  }, []);

  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start start', 'end start'],
  });
  const contentY = useTransform(scrollYProgress, [0, 0.78], [0, -58]);
  const contentScale = useTransform(scrollYProgress, [0, 0.78], [1, 0.962]);
  const contentOpacity = useTransform(scrollYProgress, [0, 0.35, 0.76], [1, 0.9, 0.14]);

  const enterProps = (delay: number) =>
    prefersReduced
      ? {}
      : {
          initial: { opacity: 0, y: 12 },
          animate: { opacity: 1, y: 0 },
          transition: { duration: 0.48, delay, ease: [0.16, 1, 0.3, 1] as const },
        };

  return (
    <section
      id="top"
      ref={sectionRef}
      className="relative flex min-h-[90svh] w-full flex-col justify-center overflow-hidden bg-[#09080e] pt-28 pb-20 sm:min-h-[92svh] sm:pt-24"
    >
      {/* Interactive 3D Play-Wave logo & calm gunmetal-mint sound ribbons */}
      <div className="absolute inset-0 h-full w-full">
        {webglUnavailable ? (
          <HeroStaticFallback />
        ) : (
          <Suspense fallback={<HeroStaticFallback />}>
            <HeroScene3D
              isPlaying={isPlaying}
              prefersReduced={prefersReduced}
              onWebGLUnavailable={handleWebGLUnavailable}
            />
          </Suspense>
        )}
      </div>

      {/* Seamless bottom fade into #09080e */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-x-0 bottom-0 h-44"
        style={{
          background:
            'linear-gradient(to bottom, rgba(9,8,14,0) 0%, rgba(9,8,14,0.22) 34%, rgba(9,8,14,0.68) 72%, #09080e 100%)',
        }}
      />

      <motion.div
        style={
          prefersReduced
            ? undefined
            : { y: contentY, scale: contentScale, opacity: contentOpacity }
        }
        className="pointer-events-none relative z-10 mx-auto flex w-full min-w-0 max-w-[1160px] flex-col items-start px-5 sm:px-6"
      >
        <motion.div {...enterProps(0.04)} className="pointer-events-auto mb-7 flex items-center gap-3.5">
          <AppLink
            href="/download"
            onNavigate={onNavigate}
            className="group inline-flex whitespace-nowrap items-center gap-2.5 text-[13px] font-medium text-[#b3b3b3] transition-colors hover:text-[#ffffff] font-mono-meta sm:text-[13.5px]"
          >
            {/* Settling acoustic frequency micro-bars (quiet mastering meter) */}
            <span aria-hidden="true" className="inline-flex h-3.5 items-end gap-[2px]">
              {[0.55, 1.0, 0.72, 0.9, 0.42].map((target, idx) => (
                <motion.span
                  key={idx}
                  initial={prefersReduced ? { scaleY: target } : { scaleY: 0.2 }}
                  animate={{ scaleY: target }}
                  transition={
                    prefersReduced
                      ? { duration: 0 }
                      : {
                          type: 'spring',
                          stiffness: 180,
                          damping: 22,
                          delay: 0.12 + idx * 0.055,
                        }
                  }
                  className="h-full w-[2px] origin-bottom rounded-full bg-[#1ed760]"
                />
              ))}
            </span>
            <span>
              v<strong className="font-semibold text-[#ffffff]">{release.latestVersionName}</strong>
              <span className="mx-1.5 opacity-45" aria-hidden="true">·</span>
              {release.sizeMb} MB
              <span className="mx-1.5 hidden opacity-45 sm:inline" aria-hidden="true">·</span>
              <span className="hidden sm:inline">ARM64 ANDROID</span>
            </span>
            <ArrowRight
              size={13}
              strokeWidth={2}
              className="text-[#1ed760] transition-transform duration-150 group-hover:translate-x-0.5"
              aria-hidden="true"
            />
          </AppLink>
        </motion.div>

        <h1
          id="main-heading"
          tabIndex={-1}
          className="w-full max-w-[800px] min-w-0 break-words text-[clamp(44px,6.8vw,88px)] font-extrabold leading-[0.98] tracking-[-0.045em] text-[#ffffff] focus:outline-none"
        >
          <MaskReveal
            delay={0.08}
            lines={[
              { text: 'Music & podcasts.' },
              { text: 'Zero noise.', accent: true },
            ]}
          />
        </h1>

        <motion.p
          {...enterProps(0.2)}
          className="mt-6 w-full max-w-[46ch] min-w-0 break-words text-[clamp(16px,1.5vw,18px)] leading-[1.58] text-white/[0.74]"
        >
          A familiar dark Android player for songs, synced lyrics, and video podcasts — built to keep playing on shaky networks, with no ads and open-source GPLv3 code.
        </motion.p>

        <motion.div
          {...enterProps(0.3)}
          className="pointer-events-auto mt-9 flex w-full flex-wrap items-center gap-3.5 sm:w-auto"
        >
          <MagneticButton>
            <a
              href="/download?direct=1"
              className="sheen-pill tactile-press inline-flex min-h-[52px] items-center justify-center gap-2.5 rounded-full bg-[#1ed760] px-7 text-[15px] font-bold text-[#000000] transition-[transform,filter,box-shadow] duration-150 hover:brightness-105 hover:shadow-[0_14px_34px_rgba(30,215,96,0.3)]"
            >
              <Download size={17} strokeWidth={2.2} className="-translate-y-[1px]" aria-hidden="true" />
              <span>Download arm64 APK</span>
            </a>
          </MagneticButton>

          <a
            href="https://github.com/ShivanshSingh158/cadence"
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex min-h-[52px] items-center justify-center rounded-full border border-[rgba(196,181,253,0.2)] bg-[#111018]/90 px-7 text-[15px] font-semibold text-[#ffffff] transition-colors hover:border-[rgba(30,215,96,0.45)] hover:bg-[#171521]"
          >
            View source on GitHub
          </a>
        </motion.div>

        <motion.div
          {...enterProps(0.4)}
          className="mt-8 flex flex-wrap items-center gap-x-5 gap-y-2 text-[12.5px] font-medium text-[#9a9aa6] tabular-slashed sm:gap-x-6 sm:text-[13px]"
        >
          <span className="inline-flex shrink-0 whitespace-nowrap items-center gap-1.5">
            <Check size={14} strokeWidth={2.4} className="text-[#1ed760]" aria-hidden="true" />
            Free · GPLv3
          </span>
          <span className="inline-flex shrink-0 whitespace-nowrap items-center gap-1.5">
            <Check size={14} strokeWidth={2.4} className="text-[#1ed760]" aria-hidden="true" />
            No ads
          </span>
          <span className="inline-flex shrink-0 whitespace-nowrap items-center gap-1.5">
            <Check size={14} strokeWidth={2.4} className="text-[#1ed760]" aria-hidden="true" />
            Verified SHA-256
          </span>
        </motion.div>
      </motion.div>

      <button
        type="button"
        onClick={togglePlaying}
        aria-pressed={!isPlaying}
        aria-label={isPlaying ? 'Pause site animations' : 'Play site animations'}
        className="absolute bottom-6 right-5 z-20 inline-flex h-11 w-11 items-center justify-center rounded-full border border-[rgba(196,181,253,0.2)] bg-[#111018]/92 text-[#ffffff] transition-colors hover:border-[#1ed760]/50 hover:bg-[#221f30] sm:right-6"
      >
        {isPlaying ? <Pause size={15} strokeWidth={2} /> : <Play size={15} strokeWidth={2} />}
      </button>
    </section>
  );
}
