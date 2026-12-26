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
        <TiltCard maxDeg={9} className="relative mb-5 rounded-full">
          <motion.div
            animate={animate ? { y: [0, -6, 0] } : { y: 0 }}
            transition={{ duration: 5.5, repeat: Infinity, ease: 'easeInOut' }}
            className="flex h-[184px] w-[184px] items-center justify-center rounded-full border border-[rgba(196,181,253,0.18)] bg-[#111018]"
            style={{
              boxShadow: '0 26px 60px rgba(0, 0, 0, 0.62)',
            }}
          >
            <CadenceLogo size={96} variant="rim" />
          </motion.div>
        </TiltCard>

        <h2 className="mt-2 text-[clamp(34px,5.6vw,58px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[{ text: 'Ready to press play?' }]}
          />
        </h2>

        <BlurFade delay={0.08}>
          <p className="mx-auto mt-4 max-w-[440px] text-[17px] leading-[1.55] text-[#c4c0d2]">
            Free, ad-free, and built for Android.
          </p>
        </BlurFade>

        <BlurFade delay={0.14} className="mt-9 flex flex-wrap items-center justify-center gap-3.5">
          <MagneticButton>
            <a
              href="/download?direct=1"
              className="sheen-pill inline-flex min-h-[54px] items-center gap-2.5 rounded-full bg-[#1ed760] px-8 text-[15.5px] font-bold text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-[0.98]"
            >
              <Download size={18} strokeWidth={2.2} aria-hidden="true" />
              <span>Download APK</span>
            </a>
          </MagneticButton>
          <AppLink
            href="/changelog"
            onNavigate={onNavigate}
            className="group inline-flex min-h-[54px] items-center gap-2 rounded-full border border-[rgba(196,181,253,0.2)] bg-[#111018] px-6 text-[15px] font-semibold text-[#ffffff] transition-colors hover:border-[#1ed760]/45 hover:bg-[#171521]"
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
