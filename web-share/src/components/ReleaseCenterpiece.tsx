import { motion } from 'motion/react';
import { ArrowRight, Download } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import type { ReleaseManifest } from '../data/siteContent';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';
import { BlurFade } from './ui/BlurFade';
import { MagneticButton } from './ui/MagneticButton';
import { MaskReveal } from './ui/MaskReveal';
import { TiltCard } from './ui/TiltCard';

interface ReleaseCenterpieceProps {
  release: ReleaseManifest;
  status: 'loading' | 'loaded' | 'fallback';
  onNavigate: (href: string) => void;
}

export function ReleaseCenterpiece({
  release,
  onNavigate,
}: ReleaseCenterpieceProps) {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const animate = isPlaying && !prefersReduced;

  return (
    <section
      id="release"
      className="scroll-mt-24 relative mx-auto max-w-[1160px] px-5 py-20 text-center sm:px-6 sm:py-28"
    >
      <div className="relative flex flex-col items-center">
        <TiltCard maxDeg={11} className="relative mb-3 rounded-full">
          <motion.div
            animate={animate ? { y: [0, -7, 0] } : { y: 0 }}
            transition={{ duration: 5.5, repeat: Infinity, ease: 'easeInOut' }}
            className="relative flex h-[212px] w-[212px] items-center justify-center rounded-full p-[1.5px]"
            style={{
              boxShadow:
                '0 24px 80px rgba(0,0,0,0.65), 0 0 88px rgba(168,85,247,0.28)',
            }}
          >
            {/* Subtle rotating conic-gradient violet/emerald rim */}
            <motion.div
              aria-hidden="true"
              animate={animate ? { rotate: 360 } : { rotate: 0 }}
              transition={{ duration: 14, repeat: Infinity, ease: 'linear' }}
              className="pointer-events-none absolute inset-0 rounded-full opacity-85"
              style={{
                background:
                  'conic-gradient(from 0deg, rgba(168,85,247,0.75), rgba(30,215,96,0.65) 28%, rgba(255,255,255,0.08) 52%, rgba(192,132,252,0.58) 78%, rgba(168,85,247,0.75))',
              }}
            />
            {/* Frosted obsidian glass disc */}
            <div
              className="relative flex h-full w-full items-center justify-center rounded-full backdrop-blur-xl"
              style={{
                background:
                  'radial-gradient(circle at 38% 28%, rgba(168,85,247,0.28) 0%, rgba(17,15,26,0.92) 56%, rgba(11,10,16,0.98) 100%)',
                boxShadow:
                  'inset 0 1px 1px rgba(255,255,255,0.22), inset 0 -18px 38px rgba(30,215,96,0.1)',
              }}
            >
              <CadenceLogo size={114} variant="rim" />
            </div>
          </motion.div>
        </TiltCard>

        <h2 className="mt-2 text-[clamp(36px,6vw,64px)] font-extrabold leading-[1.02] tracking-[-0.045em] text-[#ffffff]">
          <MaskReveal
            inView
            gradientAccent
            lines={[
              { text: 'Press play.' },
              { text: 'Stay in the music.', accent: true },
            ]}
          />
        </h2>

        <BlurFade delay={0.08}>
          <p className="mx-auto mt-4 max-w-[460px] text-[17px] leading-[1.55] text-[#c4c0d2]">
            Free, ad-free, and ready for Android.
          </p>
        </BlurFade>

        <BlurFade delay={0.14} className="mt-9 flex flex-wrap items-center justify-center gap-3.5">
          <MagneticButton>
            <a
              href="/download?direct=1"
              className="sheen-pill inline-flex min-h-[54px] items-center gap-2.5 rounded-full bg-[#1ed760] px-8 text-[15.5px] font-bold text-[#000000] transition-[transform,filter,box-shadow] hover:brightness-105 hover:shadow-[0_14px_38px_rgba(30,215,96,0.36)] active:scale-[0.98]"
            >
              <Download size={18} strokeWidth={2.2} aria-hidden="true" />
              <span>Download APK</span>
            </a>
          </MagneticButton>
          <AppLink
            href="/changelog"
            onNavigate={onNavigate}
            className="group inline-flex min-h-[54px] items-center gap-2 rounded-full border border-[rgba(255,255,255,0.2)] bg-[#111018]/78 px-6 text-[15px] font-semibold text-[#ffffff] backdrop-blur-md transition-colors hover:border-[#1ed760]/45 hover:bg-[#171521]"
          >
            <span>What’s new</span>
            <ArrowRight
              size={15}
              className="transition-transform group-hover:translate-x-0.5"
              aria-hidden="true"
            />
          </AppLink>
        </BlurFade>

        <BlurFade delay={0.2}>
          <p className="mt-5 text-[13px] font-medium text-[#9b96ad] tabular-slashed">
            Android 8.0+ · v{release.latestVersionName} · {release.sizeMb} MB
          </p>
        </BlurFade>
      </div>
    </section>
  );
}
