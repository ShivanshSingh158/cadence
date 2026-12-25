import { useEffect, useRef } from 'react';
import { motion, useScroll, useTransform } from 'motion/react';
import { ArrowRight, Check, Download, Pause, Play } from 'lucide-react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';
import type { ReleaseManifest } from '../data/siteContent';
import { AppLink } from './AppLink';
import { CadenceLogo } from './CadenceLogo';
import { MagneticButton } from './ui/MagneticButton';
import { WordStagger } from './ui/WordStagger';

interface AmbientHeroProps {
  release: ReleaseManifest;
  onNavigate: (href: string) => void;
}

export function AmbientHero({ release, onNavigate }: AmbientHeroProps) {
  const sectionRef = useRef<HTMLElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const { isPlaying, prefersReduced, togglePlaying } = useMotionPlayback();

  // Scroll-depth curtain: gentle upward glide & fade as you scroll down
  const { scrollYProgress } = useScroll({
    target: sectionRef,
    offset: ['start start', 'end start'],
  });
  const contentY = useTransform(scrollYProgress, [0, 1], [0, -64]);
  const contentOpacity = useTransform(scrollYProgress, [0, 0.8], [1, 0.16]);
  const markScale = useTransform(scrollYProgress, [0, 1], [1, 1.1]);
  const markY = useTransform(scrollYProgress, [0, 1], [0, 48]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let width = 0;
    let height = 0;
    let rafId = 0;
    let t = 0;

    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = canvas.clientWidth;
      height = canvas.clientHeight;
      canvas.width = Math.max(1, Math.floor(width * dpr));
      canvas.height = Math.max(1, Math.floor(height * dpr));
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };

    const drawFrame = (time: number) => {
      ctx.clearRect(0, 0, width, height);

      const g1 = ctx.createRadialGradient(
        width * (0.26 + Math.sin(time * 0.25) * 0.05),
        height * (0.34 + Math.cos(time * 0.2) * 0.04),
        20,
        width * 0.28,
        height * 0.36,
        Math.max(width, height) * 0.56
      );
      g1.addColorStop(0, 'rgba(168, 85, 247, 0.26)');
      g1.addColorStop(0.45, 'rgba(91, 43, 224, 0.10)');
      g1.addColorStop(1, 'rgba(7, 6, 11, 0)');
      ctx.fillStyle = g1;
      ctx.fillRect(0, 0, width, height);

      const g2 = ctx.createRadialGradient(
        width * (0.74 + Math.cos(time * 0.22) * 0.06),
        height * (0.48 + Math.sin(time * 0.18) * 0.05),
        20,
        width * 0.72,
        height * 0.5,
        Math.max(width, height) * 0.5
      );
      g2.addColorStop(0, 'rgba(30, 215, 96, 0.16)');
      g2.addColorStop(0.5, 'rgba(0, 110, 80, 0.06)');
      g2.addColorStop(1, 'rgba(7, 6, 11, 0)');
      ctx.fillStyle = g2;
      ctx.fillRect(0, 0, width, height);

      const ribbons = [
        { amp: 46, freq: 0.0032, speed: 0.5, yBase: 0.64, color: 'rgba(168, 85, 247, 0.24)', lw: 1.7 },
        { amp: 60, freq: 0.0024, speed: 0.36, yBase: 0.7, color: 'rgba(192, 132, 252, 0.18)', lw: 1.3 },
        { amp: 38, freq: 0.0041, speed: 0.62, yBase: 0.76, color: 'rgba(30, 215, 96, 0.17)', lw: 1.2 },
      ];

      for (const r of ribbons) {
        ctx.beginPath();
        for (let x = 0; x <= width; x += 18) {
          const y =
            height * r.yBase +
            Math.sin(x * r.freq + time * r.speed) * r.amp +
            Math.cos(x * r.freq * 0.55 - time * r.speed * 0.7) * (r.amp * 0.45);
          if (x === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        }
        ctx.strokeStyle = r.color;
        ctx.lineWidth = r.lw;
        ctx.stroke();
      }
    };

    resize();
    drawFrame(t);

    if (isPlaying) {
      let last = performance.now();
      const loop = (now: number) => {
        const dt = Math.min(0.05, (now - last) / 1000);
        last = now;
        t += dt;
        drawFrame(t);
        rafId = requestAnimationFrame(loop);
      };
      rafId = requestAnimationFrame(loop);
    }

    window.addEventListener('resize', resize);
    return () => {
      cancelAnimationFrame(rafId);
      window.removeEventListener('resize', resize);
    };
  }, [isPlaying]);

  return (
    <section
      id="top"
      ref={sectionRef}
      className="relative flex min-h-[90svh] w-full flex-col justify-center overflow-hidden pt-28 pb-20 sm:min-h-[92svh] sm:pt-24"
    >
      <canvas
        ref={canvasRef}
        aria-hidden="true"
        className="pointer-events-none absolute inset-0 h-full w-full"
      />

      <motion.div
        aria-hidden="true"
        style={prefersReduced ? undefined : { scale: markScale, y: markY }}
        className="pointer-events-none absolute right-[-6%] top-1/2 hidden -translate-y-1/2 opacity-[0.075] lg:block"
      >
        <CadenceLogo size={460} />
      </motion.div>

      <div
        aria-hidden="true"
        className="pointer-events-none absolute inset-x-0 bottom-0 h-44"
        style={{
          background:
            'linear-gradient(to bottom, rgba(7,6,11,0) 0%, rgba(7,6,11,0.14) 24%, rgba(7,6,11,0.42) 52%, rgba(7,6,11,0.78) 78%, #07060b 100%)',
        }}
      />

      <motion.div
        style={prefersReduced ? undefined : { y: contentY, opacity: contentOpacity }}
        className="relative z-10 mx-auto flex w-full min-w-0 max-w-[1160px] flex-col items-start px-5 sm:px-6"
      >
        <AppLink
          href="/download"
          onNavigate={onNavigate}
          className="group mb-7 inline-flex items-center gap-2 text-[14px] font-medium text-[#a7a3b8] transition-colors hover:text-[#f8f7fc] tabular-slashed"
        >
          <span className="h-2 w-2 shrink-0 rounded-full bg-[#1ed760]" aria-hidden="true" />
          <span>
            Android <strong className="font-semibold text-[#f8f7fc]">v{release.latestVersionName}</strong>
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

        <h1
          id="main-heading"
          tabIndex={-1}
          className="w-full max-w-[820px] min-w-0 break-words text-[clamp(38px,7.2vw,84px)] font-extrabold leading-[1.03] tracking-[-0.04em] focus:outline-none"
        >
          <WordStagger
            lines={[
              { text: 'Same clean habit.' },
              { text: 'None of the clutter.', accent: true },
            ]}
          />
        </h1>

        <p className="mt-6 w-full max-w-[540px] min-w-0 break-words text-[clamp(16px,2vw,19px)] leading-[1.58] text-[#a7a3b8]">
          One calm, ad-free Android player for music, synced lyrics, video podcasts, and your saved playlists.
        </p>

        <div className="mt-9 flex w-full flex-wrap items-center gap-3.5 sm:w-auto">
          <MagneticButton>
            <a
              href="/download?direct=1"
              className="sheen-pill inline-flex min-h-[52px] items-center justify-center gap-2.5 rounded-full bg-[#1ed760] px-7 text-[15px] font-bold text-black transition-[transform,filter] duration-150 hover:brightness-105 active:scale-[0.98]"
            >
              <Download size={18} strokeWidth={2.2} aria-hidden="true" />
              <span>Download APK</span>
            </a>
          </MagneticButton>

          <AppLink
            href="/#showcase"
            onNavigate={onNavigate}
            className="inline-flex min-h-[52px] items-center justify-center rounded-full border border-[rgba(196,181,253,0.18)] bg-[#111018]/75 px-7 text-[15px] font-semibold text-[#f8f7fc] backdrop-blur-md transition-colors hover:border-[rgba(196,181,253,0.34)] hover:bg-[#171521]"
          >
            See previews
          </AppLink>
        </div>

        <div className="mt-8 flex flex-wrap items-center gap-x-6 gap-y-2.5 text-[13px] font-medium text-[#a7a3b8] tabular-slashed">
          <span className="inline-flex items-center gap-1.5">
            <Check size={15} strokeWidth={2.2} className="text-[#1ed760]" aria-hidden="true" />
            Android 8.0+
          </span>
          <span className="inline-flex items-center gap-1.5">
            <Check size={15} strokeWidth={2.2} className="text-[#1ed760]" aria-hidden="true" />
            No ads, ever
          </span>
          <span className="inline-flex items-center gap-1.5">
            <Check size={15} strokeWidth={2.2} className="text-[#1ed760]" aria-hidden="true" />
            Signed release
          </span>
        </div>
      </motion.div>

      <button
        type="button"
        onClick={togglePlaying}
        aria-pressed={!isPlaying}
        aria-label={isPlaying ? 'Pause site animations' : 'Play site animations'}
        className="absolute bottom-6 right-5 z-20 inline-flex h-11 w-11 items-center justify-center rounded-full border border-[rgba(196,181,253,0.2)] bg-[#111018]/85 text-[#f8f7fc] backdrop-blur-md transition-colors hover:bg-[#221f30] sm:right-6"
      >
        {isPlaying ? <Pause size={16} strokeWidth={2} /> : <Play size={16} strokeWidth={2} />}
      </button>
    </section>
  );
}
