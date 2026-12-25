import { motion } from 'motion/react';
import { Download } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import type { ReleaseManifest } from '../data/siteContent';
import { formatReleaseDate } from '../hooks/useReleaseManifest';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';
import { BorderBeam } from './ui/BorderBeam';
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
  status,
  onNavigate,
}: ReleaseCenterpieceProps) {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const animate = isPlaying && !prefersReduced;
  const dateLabel = formatReleaseDate(release.releaseDate);
  const changelogItems =
    release.changelog?.[0]?.items && release.changelog[0].items.length > 0
      ? release.changelog[0].items
      : ['Performance improvements and bug fixes'];

  return (
    <section id="release" className="relative mx-auto max-w-[1160px] px-5 py-14 text-center sm:px-6 sm:py-16">
      <div className="relative flex flex-col items-center">
        <TiltCard maxDeg={11} className="relative mb-2 rounded-full">
          <motion.div
            animate={animate ? { y: [0, -7, 0] } : { y: 0 }}
            transition={{ duration: 5.5, repeat: Infinity, ease: 'easeInOut' }}
            className="relative flex h-[216px] w-[216px] items-center justify-center rounded-full p-[1.5px]"
            style={{
              boxShadow:
                '0 24px 80px rgba(0,0,0,0.65), 0 0 88px rgba(168,85,247,0.24)',
            }}
          >
            {/* Subtle rotating conic-gradient violet/emerald rim */}
            <motion.div
              aria-hidden="true"
              animate={animate ? { rotate: 360 } : { rotate: 0 }}
              transition={{ duration: 14, repeat: Infinity, ease: 'linear' }}
              className="pointer-events-none absolute inset-0 rounded-full opacity-80"
              style={{
                background:
                  'conic-gradient(from 0deg, rgba(168,85,247,0.72), rgba(30,215,96,0.62) 28%, rgba(255,255,255,0.08) 52%, rgba(192,132,252,0.55) 78%, rgba(168,85,247,0.72))',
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
              <CadenceLogo size={118} variant="rim" />
            </div>
          </motion.div>
        </TiltCard>

        <div className="-mt-4">
          <h2 className="text-[clamp(34px,5.2vw,56px)] font-extrabold leading-[1.04] tracking-[-0.04em] text-[#ffffff]">
            <MaskReveal inView lines={[{ text: 'Listen the calm way.', accent: true }]} />
          </h2>
          <BlurFade delay={0.08}>
            <p className="mx-auto mt-3.5 max-w-[520px] text-[17px] leading-[1.55] text-[#b3b3b3]">
              One signed Android release. Zero ads. Updates cleanly over your existing copy with everything intact.
            </p>
          </BlurFade>
        </div>
      </div>

      <BlurFade delay={0.1} className="mx-auto mt-12 max-w-[760px] text-left">
        <div
          className="relative overflow-hidden rounded-[24px] border border-[rgba(255,255,255,0.18)] bg-[#111018] p-6 sm:p-8"
          style={{ boxShadow: 'var(--shadow-violet)' }}
        >
          <BorderBeam durationSeconds={9} />

          <div className="relative z-10 flex flex-wrap items-center justify-between gap-4 border-b border-[rgba(255,255,255,0.1)] pb-5">
            <div>
              <div className="text-[22px] font-bold tracking-[-0.02em] text-[#ffffff] tabular-slashed">
                Cadence Music v{release.latestVersionName}
              </div>
              <div className="mt-1 flex flex-wrap items-center gap-2 text-[13px] text-[#b3b3b3] tabular-slashed">
                <span>{release.sizeMb} MB</span>
                {dateLabel && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span>{dateLabel}</span>
                  </>
                )}
                {status === 'loading' && (
                  <>
                    <span aria-hidden="true">·</span>
                    <span>Checking latest…</span>
                  </>
                )}
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2.5">
              <MagneticButton>
                <a
                  href="/download?direct=1"
                  className="sheen-pill inline-flex min-h-[42px] items-center gap-2 rounded-full bg-[#1ed760] px-5 text-[14px] font-bold text-[#000000] transition-[transform,filter] hover:brightness-105 active:scale-[0.98]"
                >
                  <Download size={15} strokeWidth={2.2} aria-hidden="true" />
                  <span>Download APK</span>
                </a>
              </MagneticButton>
              <AppLink
                href="/download"
                onNavigate={onNavigate}
                className="inline-flex min-h-[42px] items-center rounded-full border border-[rgba(255,255,255,0.2)] px-5 text-[14px] font-semibold text-[#ffffff] transition-colors hover:border-[#1ed760]/50 hover:bg-[rgba(255,255,255,0.09)]"
              >
                Release hub
              </AppLink>
            </div>
          </div>

          <p className="relative z-10 mt-5 text-[14px] leading-[1.6] text-[#d0d0d0]">
            {release.message}
          </p>

          <ul className="relative z-10 mt-5 flex flex-col gap-2.5">
            {changelogItems.map((item) => (
              <li
                key={item}
                className="relative pl-5 text-[14px] leading-[1.55] text-[#b3b3b3]"
              >
                <span
                  aria-hidden="true"
                  className="absolute left-1 top-[0.62em] h-1.5 w-1.5 rounded-full bg-[#1ed760]"
                />
                {item}
              </li>
            ))}
          </ul>
        </div>
      </BlurFade>
    </section>
  );
}
