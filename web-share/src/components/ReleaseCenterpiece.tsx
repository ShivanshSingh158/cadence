import { useRef, useState } from 'react';
import {
  motion,
  useScroll,
  useSpring,
  useTransform,
  useVelocity,
} from 'motion/react';
import { ArrowRight, Download } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import type { ReleaseManifest } from '../data/siteContent';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';
import { AnimatedCopyButton } from './ui/AnimatedCopyButton';
import { BlurFade } from './ui/BlurFade';
import { MagneticButton } from './ui/MagneticButton';
import { MaskReveal } from './ui/MaskReveal';
import { TiltCard } from './ui/TiltCard';

interface ReleaseCenterpieceProps {
  release: ReleaseManifest;
  status: 'loading' | 'loaded' | 'fallback';
  onNavigate: (href: string) => void;
  onAnnounce?: (msg: string) => void;
}

function formatShortHash(hash: string): string {
  if (hash.length <= 20) return hash;
  return `${hash.slice(0, 8)}…${hash.slice(-8)}`;
}

export function ReleaseCenterpiece({
  release,
  status,
  onNavigate,
  onAnnounce,
}: ReleaseCenterpieceProps) {
  const sectionRef = useRef<HTMLElement>(null);
  const [localAnnouncement, setLocalAnnouncement] = useState('');
  const { prefersReduced } = useMotionPlayback();

  const handleAnnounce = (msg: string) => {
    if (onAnnounce) {
      onAnnounce(msg);
    } else {
      setLocalAnnouncement(msg);
    }
  };

  // Pure scroll-inertia vinyl disc: rests quietly when idle, turns with scroll + momentum
  const { scrollY, scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start end', 'end start'],
  });
  const baseRotate = useTransform(scrollYProgress, [0, 1], [0, 240]);
  const scrollVel = useVelocity(scrollY);
  const rawImpulse = useTransform(scrollVel, [-2400, 0, 2400], [-22, 0, 22]);
  const smoothImpulse = useSpring(rawImpulse, {
    stiffness: 65,
    damping: 24,
    mass: 1.4,
  });
  const discRotate = useTransform(
    [baseRotate, smoothImpulse],
    ([base, impulse]) => (base as number) + (impulse as number)
  );
  const rimRotate = useTransform(discRotate, (deg) => deg * 0.65);

  const releaseLabel =
    status === 'loading' ? 'Checking latest release' : `Signed build ${release.latestVersionCode}`;

  return (
    <section
      id="release"
      ref={sectionRef}
      className="scroll-mt-24 relative mx-auto max-w-[1160px] px-5 py-20 text-center sm:px-6 sm:py-28"
    >
      {!onAnnounce && (
        <span className="sr-only" role="status" aria-live="polite">
          {localAnnouncement}
        </span>
      )}

      <div className="relative flex flex-col items-center">
        <TiltCard maxDeg={10} className="relative mb-5 rounded-full">
          <div
            aria-label={releaseLabel}
            className="relative flex h-[214px] w-[214px] items-center justify-center rounded-full p-[1.5px]"
            style={{
              boxShadow: '0 24px 64px rgba(0, 0, 0, 0.72)',
            }}
          >
            {/* Scroll-driven hairline metallic rim */}
            <motion.div
              aria-hidden="true"
              style={
                prefersReduced
                  ? { rotate: 0 }
                  : { rotate: rimRotate }
              }
              className="pointer-events-none absolute inset-0 rounded-full opacity-80"
            >
              <div
                className="h-full w-full rounded-full"
                style={{
                  background:
                    'conic-gradient(from 0deg, rgba(168,85,247,0.58), rgba(30,215,96,0.46) 24%, rgba(255,255,255,0.06) 50%, rgba(192,132,252,0.42) 76%, rgba(168,85,247,0.58))',
                }}
              />
            </motion.div>

            {/* Machined matte obsidian vinyl disc with concentric grooves */}
            <motion.div
              style={prefersReduced ? { rotate: 0 } : { rotate: discRotate }}
              className="vinyl-grooves relative flex h-full w-full items-center justify-center rounded-full will-change-transform"
            >
              {/* Subtle specular needle-arm highlight strip rotating with grooves */}
              <span
                aria-hidden="true"
                className="pointer-events-none absolute inset-0 rounded-full"
                style={{
                  background:
                    'conic-gradient(from 118deg, transparent 0deg, rgba(255,255,255,0.075) 18deg, transparent 42deg, transparent 180deg, rgba(192,132,252,0.07) 202deg, transparent 228deg)',
                }}
              />
              {/* Inner center spindle ring */}
              <span
                aria-hidden="true"
                className="pointer-events-none absolute h-[132px] w-[132px] rounded-full border border-[rgba(196,181,253,0.14)]"
              />
            </motion.div>

            {/* Stationary crisp center label mark */}
            <div className="pointer-events-none absolute flex h-[112px] w-[112px] items-center justify-center rounded-full bg-[#0e0c16] shadow-[inset_0_1px_1px_rgba(255,255,255,0.14)]">
              <CadenceLogo size={88} variant="rim" />
            </div>
          </div>
        </TiltCard>

        <h2 className="mt-2 text-[clamp(36px,6vw,64px)] font-extrabold leading-[1.01] tracking-[-0.045em] text-[#ffffff]">
          <MaskReveal
            inView
            lines={[
              { text: 'Press play.' },
              { text: 'Stay in the music.', accent: true },
            ]}
          />
        </h2>

        <BlurFade delay={0.08}>
          <p className="mx-auto mt-4 max-w-[46ch] text-[17px] leading-[1.58] text-[#c4c0d2]">
            Free, ad-free, and ready for Android.
          </p>
        </BlurFade>

        <BlurFade delay={0.14} className="mt-9 flex flex-wrap items-center justify-center gap-3.5">
          <MagneticButton>
            <a
              href="/download?direct=1"
              className="sheen-pill tactile-press inline-flex min-h-[54px] items-center gap-2.5 rounded-full bg-[#1ed760] px-8 text-[15.5px] font-bold text-[#000000] transition-[transform,filter,box-shadow] hover:brightness-105 hover:shadow-[0_14px_38px_rgba(30,215,96,0.32)]"
            >
              <Download size={18} strokeWidth={2.2} className="-translate-y-[1px]" aria-hidden="true" />
              <span>Download APK</span>
            </a>
          </MagneticButton>
          <AppLink
            href="/changelog"
            onNavigate={onNavigate}
            className="tactile-press group inline-flex min-h-[54px] items-center gap-2 rounded-full border border-[rgba(196,181,253,0.2)] bg-[#111018] px-6 text-[15px] font-semibold text-[#ffffff] transition-colors hover:border-[#1ed760]/45 hover:bg-[#171521]"
          >
            <span>What’s new</span>
            <ArrowRight
              size={15}
              className="transition-transform group-hover:translate-x-0.5"
              aria-hidden="true"
            />
          </AppLink>
        </BlurFade>

        <BlurFade delay={0.2} className="mt-6 flex flex-col items-center gap-3.5">
          <p className="font-mono-meta text-[12px] uppercase text-[#9b96ad]">
            v{release.latestVersionName} · BUILD {release.latestVersionCode} · {release.sizeMb} MB · ANDROID 8.0+
          </p>

          {release.sha256 && (
            <div className="inline-flex max-w-full flex-wrap items-center justify-center gap-2.5 rounded-full border border-[rgba(196,181,253,0.14)] bg-[#111018] py-1 pr-1.5 pl-4">
              <span className="font-mono-meta text-[11px] uppercase text-[#9b96ad]">
                SHA-256
              </span>
              <code
                title={release.sha256}
                className="text-[11.5px] text-[#c4c0d2]"
              >
                {formatShortHash(release.sha256)}
              </code>
              <AnimatedCopyButton
                value={release.sha256}
                label="Copy SHA-256"
                copiedLabel="Copied"
                announceLabel="SHA-256 checksum"
                onAnnounce={handleAnnounce}
                className="min-h-[32px] border-[rgba(196,181,253,0.16)] bg-[#171521] px-3 text-[11.5px]"
              />
            </div>
          )}
        </BlurFade>
      </div>
    </section>
  );
}
