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
  chapterLabel: string;
  background: string;
  accentBorder: string;
}

function DeckCardShell({
  children,
  index,
  total,
  chapterLabel,
  background,
  accentBorder,
}: DeckCardShellProps) {
  const ref = useRef<HTMLDivElement>(null);
  const prefersReduced = useReducedMotion();

  const { scrollYProgress } = useScroll({
    target: ref,
    offset: ['start start', 'end start'],
  });

  const targetScale = 1 - (total - 1 - index) * 0.025;
  const scale = useTransform(scrollYProgress, [0, 1], [1, targetScale]);
  const dimOpacity = useTransform(scrollYProgress, [0, 1], [0, index < total - 1 ? 0.34 : 0]);
  const chapterNum = String(index + 1).padStart(2, '0');
  const chapterTotal = String(total).padStart(2, '0');

  return (
    <div
      ref={ref}
      className="sticky"
      style={{
        top: `calc(76px + ${index * 16}px)`,
        zIndex: index + 1,
      }}
    >
      <motion.article
        style={{
          background,
          borderColor: accentBorder,
          scale: prefersReduced ? 1 : scale,
          transformOrigin: 'top center',
          boxShadow: '0 28px 72px rgba(0,0,0,0.68), inset 0 1px 0 rgba(255,255,255,0.1)',
        }}
        className="relative min-h-[430px] overflow-hidden rounded-[28px] border p-7 sm:p-10 md:p-12"
      >
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-x-0 top-0 h-px bg-gradient-to-r from-transparent via-white/22 to-transparent"
        />
        {/* Quiet editorial chapter rail */}
        <div className="mb-7 flex items-center justify-between border-b border-white/[0.07] pb-3.5 font-mono-meta text-[11px] uppercase text-[#9b96ad]">
          <span>
            <span className="text-[#1ed760]">{chapterNum}</span>
            <span className="mx-1.5 opacity-40">/</span>
            <span>{chapterTotal}</span>
            <span className="mx-2 opacity-40">·</span>
            <span className="text-[#c4c0d2]">{chapterLabel}</span>
          </span>
          <span className="hidden opacity-60 sm:inline">CADENCE</span>
        </div>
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
      label: 'Podcasts',
      bg: 'radial-gradient(ellipse 68% 72% at 16% 18%, rgba(168,85,247,0.16), transparent 64%), linear-gradient(155deg, #151220 0%, #0d0b14 100%)',
      border: 'rgba(196,181,253,0.18)',
      node: <AudioVideoFlipCard onAnnounce={onAnnounce} />,
    },
    {
      id: 'stats',
      label: 'Stats',
      bg: 'radial-gradient(ellipse 68% 72% at 16% 18%, rgba(30,215,96,0.12), transparent 64%), linear-gradient(155deg, #101616 0%, #0b0d12 100%)',
      border: 'rgba(30,215,96,0.2)',
      node: <StatsWrappedCard />,
    },
    {
      id: 'canvas',
      label: 'Lyrics',
      bg: 'radial-gradient(ellipse 68% 72% at 16% 18%, rgba(192,132,252,0.16), transparent 64%), linear-gradient(155deg, #151024 0%, #0c0a14 100%)',
      border: 'rgba(192,132,252,0.2)',
      node: <CanvasMoodCard />,
    },
    {
      id: 'library',
      label: 'Library',
      bg: 'radial-gradient(ellipse 68% 72% at 16% 18%, rgba(168,85,247,0.13), transparent 64%), linear-gradient(155deg, #14111e 0%, #0c0a12 100%)',
      border: 'rgba(196,181,253,0.16)',
      node: <LibraryRecentsCard />,
    },
    {
      id: 'match',
      label: 'Sync',
      bg: 'radial-gradient(ellipse 68% 72% at 16% 18%, rgba(30,215,96,0.12), transparent 60%), radial-gradient(ellipse 52% 62% at 88% 82%, rgba(168,85,247,0.12), transparent 64%), linear-gradient(155deg, #101518 0%, #0c0b13 100%)',
      border: 'rgba(30,215,96,0.2)',
      node: <TasteMatchCard />,
    },
  ];

  return (
    <section
      id="features"
      className="scroll-mt-24 mx-auto max-w-[1160px] px-5 pt-10 pb-16 sm:px-6 sm:pt-12 sm:pb-20"
    >
      <div ref={headRef} className="mx-auto mb-10 flex max-w-[680px] flex-col items-center text-center">
        <motion.div
          style={prefersReduced ? undefined : { scale: markScale, y: markY }}
          className="mb-5 flex flex-col items-center gap-2.5"
        >
          <CadenceLogo size={54} />
          <span className="font-mono-meta text-[12px] font-medium uppercase text-[#c084fc]">
            02 / Features
          </span>
        </motion.div>

        <h2 className="text-[clamp(32px,5vw,52px)] font-extrabold leading-[1.04] tracking-[-0.038em] text-[#ffffff]">
          <MaskReveal inView lines={[{ text: 'Hit play on' }, { text: 'every feeling.', accent: true }]} />
        </h2>
        <BlurFade>
          <p className="mt-3.5 max-w-[50ch] text-[16.5px] leading-[1.6] text-[#b3b3b3]">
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
            chapterLabel={card.label}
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
