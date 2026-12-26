import { useRef, type ReactNode } from 'react';
import { motion, useReducedMotion, useScroll, useTransform } from 'motion/react';
import { AudioVideoFlipCard } from './cards/AudioVideoFlipCard';
import { StatsWrappedCard } from './cards/StatsWrappedCard';
import { CanvasMoodCard } from './cards/CanvasMoodCard';
import { LibraryRecentsCard } from './cards/LibraryRecentsCard';
import { TasteMatchCard } from './cards/TasteMatchCard';
import { CadenceLogo } from './CadenceLogo';
import { BlurFade } from './ui/BlurFade';
import { MaskReveal } from './ui/MaskReveal';

interface DeckCardShellProps {
  children: ReactNode;
  index: number;
  total: number;
  background: string;
  accentBorder: string;
}

function DeckCardShell({ children, index, total, background, accentBorder }: DeckCardShellProps) {
  const ref = useRef<HTMLDivElement>(null);
  const prefersReduced = useReducedMotion();

  const { scrollYProgress } = useScroll({
    target: ref,
    offset: ['start start', 'end start'],
  });

  const targetScale = 1 - (total - 1 - index) * 0.025;
  const scale = useTransform(scrollYProgress, [0, 1], [1, targetScale]);
  const dimOpacity = useTransform(scrollYProgress, [0, 1], [0, index < total - 1 ? 0.28 : 0]);

  return (
    <div
      ref={ref}
      className="sticky"
      style={{
        top: `calc(80px + ${index * 16}px)`,
        zIndex: index + 1,
      }}
    >
      <motion.article
        style={{
          background,
          borderColor: accentBorder,
          scale: prefersReduced ? 1 : scale,
          transformOrigin: 'top center',
          boxShadow: '0 28px 72px rgba(0,0,0,0.68), inset 0 1px 0 rgba(255,255,255,0.12)',
        }}
        className="relative min-h-[420px] overflow-hidden rounded-[28px] border p-7 backdrop-blur-xl sm:p-10 md:p-12"
      >
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-x-0 top-0 h-px bg-gradient-to-r from-transparent via-white/25 to-transparent"
        />
        {children}
        {!prefersReduced && (
          <motion.div
            aria-hidden="true"
            style={{ opacity: dimOpacity }}
            className="pointer-events-none absolute inset-0 rounded-[28px] bg-[#09080e]"
          />
        )}
      </motion.article>
    </div>
  );
}

export function StickyDeck({ onAnnounce }: { onAnnounce: (msg: string) => void }) {
  const headRef = useRef<HTMLDivElement>(null);
  const prefersReduced = useReducedMotion();
  const { scrollYProgress } = useScroll({
    target: headRef,
    offset: ['start end', 'center center'],
  });
  const markScale = useTransform(scrollYProgress, [0, 1], [0.85, 1]);
  const markY = useTransform(scrollYProgress, [0, 1], [18, 0]);

  const cards = [
    {
      id: 'av',
      bg: 'radial-gradient(ellipse 68% 72% at 18% 20%, rgba(251,146,60,0.16), transparent 64%), linear-gradient(155deg, #15121f 0%, #0d0b14 100%)',
      border: 'rgba(251,146,60,0.22)',
      node: <AudioVideoFlipCard onAnnounce={onAnnounce} />,
    },
    {
      id: 'stats',
      bg: 'radial-gradient(ellipse 68% 72% at 18% 20%, rgba(30,215,96,0.15), transparent 64%), linear-gradient(155deg, #101718 0%, #0b0e12 100%)',
      border: 'rgba(30,215,96,0.22)',
      node: <StatsWrappedCard />,
    },
    {
      id: 'canvas',
      bg: 'radial-gradient(ellipse 68% 72% at 18% 20%, rgba(168,85,247,0.19), transparent 64%), linear-gradient(155deg, #151024 0%, #0c0a14 100%)',
      border: 'rgba(192,132,252,0.24)',
      node: <CanvasMoodCard />,
    },
    {
      id: 'library',
      bg: 'radial-gradient(ellipse 68% 72% at 18% 20%, rgba(244,114,182,0.14), transparent 64%), linear-gradient(155deg, #19101d 0%, #0d0b13 100%)',
      border: 'rgba(244,114,182,0.20)',
      node: <LibraryRecentsCard />,
    },
    {
      id: 'match',
      bg: 'radial-gradient(ellipse 68% 72% at 18% 20%, rgba(30,215,96,0.14), transparent 60%), radial-gradient(ellipse 52% 62% at 88% 82%, rgba(168,85,247,0.14), transparent 64%), linear-gradient(155deg, #101819 0%, #0c0b13 100%)',
      border: 'rgba(30,215,96,0.24)',
      node: <TasteMatchCard />,
    },
  ];

  return (
    <section id="features" className="scroll-mt-24 mx-auto max-w-[1160px] px-5 pt-10 pb-16 sm:px-6 sm:pt-12 sm:pb-20">
      {/* Unified frameless Play-Wave mark directly above heading */}
      <div ref={headRef} className="mx-auto mb-10 flex max-w-[680px] flex-col items-center text-center">
        <motion.div
          style={prefersReduced ? undefined : { scale: markScale, y: markY }}
          className="mb-5 flex flex-col items-center gap-2.5"
        >
          <div className="drop-shadow-[0_0_28px_rgba(29,185,84,0.55)]">
            <CadenceLogo size={54} />
          </div>
          <span className="text-[14px] font-semibold text-[#c084fc]">Features</span>
        </motion.div>

        <h2 className="text-[clamp(32px,5vw,52px)] font-extrabold leading-[1.05] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal inView gradientAccent lines={[{ text: 'Hit play on' }, { text: 'every feeling.', accent: true }]} />
        </h2>
        <BlurFade>
          <p className="mt-3.5 text-[17px] text-[#b3b3b3]">
            Music, lyrics, video, and stats — unified in one place.
          </p>
        </BlurFade>
      </div>

      <div className="relative flex flex-col gap-12 pb-16">
        {cards.map((card, i) => (
          <DeckCardShell
            key={card.id}
            index={i}
            total={cards.length}
            background={card.bg}
            accentBorder={card.border}
          >
            {card.node}
          </DeckCardShell>
        ))}
      </div>
    </section>
  );
}
