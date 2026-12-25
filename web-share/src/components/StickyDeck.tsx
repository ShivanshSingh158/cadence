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
  shadow: string;
}

function DeckCardShell({ children, index, total, background, shadow }: DeckCardShellProps) {
  const ref = useRef<HTMLDivElement>(null);
  const prefersReduced = useReducedMotion();

  const { scrollYProgress } = useScroll({
    target: ref,
    offset: ['start start', 'end start'],
  });

  const targetScale = 1 - (total - 1 - index) * 0.025;
  const scale = useTransform(scrollYProgress, [0, 1], [1, targetScale]);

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
          boxShadow: shadow,
          scale: prefersReduced ? 1 : scale,
          transformOrigin: 'top center',
        }}
        className="film-grain min-h-[420px] rounded-[28px] border border-white/15 p-7 sm:p-10 md:p-12"
      >
        {children}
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
      bg: 'linear-gradient(135deg, var(--band-orange-from) 0%, var(--band-orange-to) 100%)',
      shadow: 'var(--shadow-orange)',
      node: <AudioVideoFlipCard onAnnounce={onAnnounce} />,
    },
    {
      id: 'stats',
      bg: 'linear-gradient(135deg, var(--band-green-from) 0%, var(--band-green-to) 100%)',
      shadow: 'var(--shadow-emerald)',
      node: <StatsWrappedCard />,
    },
    {
      id: 'canvas',
      bg: 'linear-gradient(135deg, var(--band-violet-from) 0%, var(--band-violet-to) 100%)',
      shadow: 'var(--shadow-violet)',
      node: <CanvasMoodCard />,
    },
    {
      id: 'library',
      bg: 'linear-gradient(135deg, var(--band-magenta-from) 0%, var(--band-magenta-to) 100%)',
      shadow: 'var(--shadow-magenta)',
      node: <LibraryRecentsCard />,
    },
    {
      id: 'match',
      bg: 'linear-gradient(135deg, var(--band-emerald-from) 0%, var(--band-emerald-to) 100%)',
      shadow: 'var(--shadow-emerald)',
      node: <TasteMatchCard />,
    },
  ];

  return (
    <section id="features" className="mx-auto max-w-[1160px] px-5 pt-8 pb-14 sm:px-6 sm:pt-10 sm:pb-16">
      {/* Unified frameless Play-Wave mark directly above heading — zero lonely box */}
      <div ref={headRef} className="mx-auto mb-10 flex max-w-[680px] flex-col items-center text-center">
        <motion.div
          style={prefersReduced ? undefined : { scale: markScale, y: markY }}
          className="mb-5 flex flex-col items-center gap-2.5"
        >
          <div className="drop-shadow-[0_0_28px_rgba(29, 185, 84,0.55)]">
            <CadenceLogo size={54} />
          </div>
          <span className="text-[14px] font-semibold text-[#c084fc]">Cadence Music</span>
        </motion.div>

        <h2 className="text-[clamp(32px,5vw,52px)] font-extrabold leading-[1.05] tracking-[-0.035em] text-[#ffffff]">
          <MaskReveal inView lines={[{ text: 'Fresh ways to' }, { text: 'discover music', accent: true }]} />
        </h2>
        <BlurFade>
          <p className="mt-3.5 text-[17px] text-[#b3b3b3]">
            Made for how you actually listen.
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
            shadow={card.shadow}
          >
            {card.node}
          </DeckCardShell>
        ))}
      </div>
    </section>
  );
}
