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
      <div className="absolute right-[-4%] top-1/2 hidden -translate-y-1/2 opacity-[0.14] lg:block">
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
  const contentY = useTransform(scrollYProgress, [0, 1], [0, -76]);
  const contentScale = useTransform(scrollYProgress, [0, 1], [1, 0.93]);
  const contentOpacity = useTransform(scrollYProgress, [0, 0.78], [1, 0.08]);

  const enterProps = (delay: number) =>
    prefersReduced
      ? {}
      : {
          initial: { opacity: 0, y: 14 },
          animate: { opacity: 1, y: 0 },
          transition: { duration: 0.48, delay, ease: [0.22, 1, 0.36, 1] as const },
        };

  return (
    <section
      id="top"
      ref={sectionRef}
      className="relative flex min-h-[90svh] w-full flex-col justify-center overflow-hidden bg-[#09080e] pt-28 pb-20 sm:min-h-[92svh] sm:pt-24"
    >
      {/* Interactive 3D Play-Wave logo, bendable sound ribbons & particle burst field */}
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

      {/* Seamless bottom fade into next section */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-x-0 bottom-0 h-40"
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
        <motion.div {...enterProps(0.04)} className="pointer-events-auto">
          <AppLink
            href="/download"
            onNavigate={onNavigate}
            className="group mb-7 inline-flex whitespace-nowrap items-center gap-2 text-[13.5px] font-medium text-[#b3b3b3] transition-colors hover:text-[#ffffff] tabular-slashed sm:text-[14px]"
          >
            <span
              className="h-2 w-2 shrink-0 rounded-full bg-[#1ed760] shadow-[0_0_12px_rgba(30,215,96,0.8)]"
              aria-hidden="true"
            />
            <span>
              Android <strong className="font-semibold text-[#ffffff]">v{release.latestVersionName}</strong>
              <span className="mx-1.5" aria-hidden="true">·</span>
              {release.sizeMb} MB
            </span>
            <ArrowRight
              size={14}
              strokeWidth={2.2}
              className="text-[#1ed760] transition-transform duration-150 group-hover:translate-x-0.5"
              aria-hidden="true"
            />
          </AppLink>
        </motion.div>

        <h1
          id="main-heading"
          tabIndex={-1}
          className="w-full max-w-[820px] min-w-0 break-words text-[clamp(42px,7.6vw,88px)] font-extrabold leading-[1.01] tracking-[-0.045em] focus:outline-none"
        >
          <MaskReveal
            delay={0.08}
            lines={[
              { text: 'Music first.' },
              { text: 'Zero noise.', accent: true },
            ]}
          />
        </h1>

        <motion.p
          {...enterProps(0.22)}
          className="mt-6 w-full max-w-[520px] min-w-0 break-words text-[clamp(16px,2vw,19px)] leading-[1.58] text-[#c4c0d2]"
        >
          Ad-free songs, synced lyrics, video podcasts, and your saved playlists — built for Android.
        </motion.p>

        <motion.div
          {...enterProps(0.32)}
          className="pointer-events-auto mt-9 flex w-full flex-wrap items-center gap-3.5 sm:w-auto"
        >
          <MagneticButton>
            <a
              href="/download?direct=1"
              className="sheen-pill inline-flex min-h-[52px] items-center justify-center gap-2.5 rounded-full bg-[#1ed760] px-7 text-[15px] font-bold text-[#000000] transition-[transform,filter,box-shadow] duration-150 hover:brightness-105 hover:shadow-[0_14px_34px_rgba(30,215,96,0.34)] active:scale-[0.98]"
            >
              <Download size={18} strokeWidth={2.2} aria-hidden="true" />
              <span>Download APK</span>
            </a>
          </MagneticButton>

          <AppLink
            href="/#showcase"
            onNavigate={onNavigate}
            className="inline-flex min-h-[52px] items-center justify-center rounded-full border border-[rgba(255,255,255,0.2)] bg-[#111018]/78 px-7 text-[15px] font-semibold text-[#ffffff] backdrop-blur-md transition-colors hover:border-[rgba(30,215,96,0.45)] hover:bg-[#171521]"
          >
            See previews
          </AppLink>
        </motion.div>

        <motion.div
          {...enterProps(0.42)}
          className="mt-8 flex flex-wrap items-center gap-x-5 gap-y-2 text-[12.5px] font-medium text-[#b3b3b3] tabular-slashed sm:gap-x-6 sm:text-[13px]"
        >
          <span className="inline-flex shrink-0 whitespace-nowrap items-center gap-1.5">
            <Check size={14} strokeWidth={2.4} className="text-[#1ed760]" aria-hidden="true" />
            Android 8.0+
          </span>
          <span className="inline-flex shrink-0 whitespace-nowrap items-center gap-1.5">
            <Check size={14} strokeWidth={2.4} className="text-[#1ed760]" aria-hidden="true" />
            No ads, ever
          </span>
          <span className="inline-flex shrink-0 whitespace-nowrap items-center gap-1.5">
            <Check size={14} strokeWidth={2.4} className="text-[#1ed760]" aria-hidden="true" />
            Offline ready
          </span>
        </motion.div>
      </motion.div>

      <button
        type="button"
        onClick={togglePlaying}
        aria-pressed={!isPlaying}
        aria-label={isPlaying ? 'Pause site animations' : 'Play site animations'}
        className="absolute bottom-6 right-5 z-20 inline-flex h-11 w-11 items-center justify-center rounded-full border border-[rgba(255,255,255,0.2)] bg-[#111018]/85 text-[#ffffff] backdrop-blur-md transition-colors hover:border-[#1ed760]/50 hover:bg-[#221f30] sm:right-6"
      >
        {isPlaying ? <Pause size={16} strokeWidth={2} /> : <Play size={16} strokeWidth={2} />}
      </button>
    </section>
  );
}
