import { useRef, type ReactNode } from 'react';
import { motion, useReducedMotion, useScroll, useTransform } from 'motion/react';
import { AudioVideoFlipCard } from './cards/AudioVideoFlipCard';
import { StatsWrappedCard } from './cards/StatsWrappedCard';
import { CanvasMoodCard } from './cards/CanvasMoodCard';
import { LibraryRecentsCard } from './cards/LibraryRecentsCard';
import { TasteMatchCard } from './cards/TasteMatchCard';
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

  const targetScale = 1 - (total - 1 - index) * 0.02;
  const scale = useTransform(scrollYProgress, [0, 1], [1, targetScale]);
  const dimOpacity = useTransform(scrollYProgress, [0, 1], [0, index < total - 1 ? 0.24 : 0]);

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
          backgroundColor: background,
          borderColor: accentBorder,
          scale: prefersReduced ? 1 : scale,
          transformOrigin: 'top center',
          boxShadow: '0 24px 60px rgba(0, 0, 0, 0.58)',
        }}
        className="relative min-h-[400px] overflow-hidden rounded-[28px] border p-7 sm:p-10 md:p-12"
      >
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
  const cards = [
    {
      id: 'av',
      bg: '#13111c',
      border: 'rgba(196, 181, 253, 0.14)',
      node: <AudioVideoFlipCard onAnnounce={onAnnounce} />,
    },
    {
      id: 'stats',
      bg: '#101417',
      border: 'rgba(30, 215, 96, 0.18)',
      node: <StatsWrappedCard />,
    },
    {
      id: 'canvas',
      bg: '#14111d',
      border: 'rgba(192, 132, 252, 0.18)',
      node: <CanvasMoodCard />,
    },
    {
      id: 'library',
      bg: '#15111a',
      border: 'rgba(244, 114, 182, 0.18)',
      node: <LibraryRecentsCard />,
    },
    {
      id: 'match',
      bg: '#101618',
      border: 'rgba(30, 215, 96, 0.18)',
      node: <TasteMatchCard />,
    },
  ];

  return (
    <section id="features" className="scroll-mt-24 mx-auto max-w-[1160px] px-5 pt-10 pb-16 sm:px-6 sm:pt-12 sm:pb-20">
      <div className="mx-auto mb-10 flex max-w-[680px] flex-col items-center text-center">
        <h2 className="text-[clamp(32px,5vw,50px)] font-extrabold leading-[1.06] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal inView lines={[{ text: 'Built for daily listening' }]} />
        </h2>
        <BlurFade>
          <p className="mt-3.5 text-[17px] text-[#b3b3b3]">
            Music, lyrics, video podcasts, and private stats in one calm app.
          </p>
        </BlurFade>
      </div>

      <div className="relative flex flex-col gap-10 pb-12">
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
