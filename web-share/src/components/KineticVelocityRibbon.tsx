import { useRef } from 'react';
import { motion, useScroll, useSpring, useTransform, useVelocity } from 'motion/react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';

interface KineticVelocityRibbonProps {
  topText: string;
  bottomText?: string;
}

/**
 * Dual-row kinetic text ribbon divider styled natively in Violet-Obsidian + Cyan-Mint.
 * Gently accelerates & leans with scroll velocity via Lenis + Motion useVelocity.
 */
export function KineticVelocityRibbon({ topText, bottomText }: KineticVelocityRibbonProps) {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const wrapperRef = useRef<HTMLDivElement>(null);
  const { scrollY } = useScroll();
  const scrollVelocity = useVelocity(scrollY);
  const smoothVelocity = useSpring(scrollVelocity, { stiffness: 120, damping: 24, mass: 0.4 });
  const shiftX = useTransform(smoothVelocity, [-1800, 1800], [-42, 42]);
  const shiftXRev = useTransform(smoothVelocity, [-1800, 1800], [42, -42]);
  const paused = !isPlaying || prefersReduced;

  const renderPhrase = (phrase: string) =>
    phrase
      .split('—')
      .map((s) => s.trim())
      .filter(Boolean);

  const itemsTop = Array.from({ length: 4 }, () => renderPhrase(topText)).flat();
  const itemsBottom = bottomText
    ? Array.from({ length: 4 }, () => renderPhrase(bottomText)).flat()
    : [];

  return (
    <div
      ref={wrapperRef}
      aria-hidden="true"
      className="relative w-full overflow-x-clip border-y border-[rgba(255, 255, 255,0.1)] bg-[#121212]/70 py-3.5 backdrop-blur-sm"
    >
      <motion.div style={paused ? undefined : { x: shiftX }}>
        <div
          className="ribbon-track text-[11.5px] font-bold tracking-[0.18em] text-[#d9f9e5]/75 uppercase"
          data-paused={paused ? 'true' : 'false'}
        >
          {[0, 1].map((dup) => (
            <span key={dup} className="flex shrink-0 items-center whitespace-nowrap">
              {itemsTop.map((seg, i) => (
                <span key={`${dup}-${i}`} className="inline-flex items-center">
                  <span>{seg}</span>
                  <span className="mx-5 inline-block h-1.5 w-1.5 rounded-full bg-[#1ed760]/80 shadow-[0_0_8px_rgba(30, 215, 96,0.7)]" />
                </span>
              ))}
            </span>
          ))}
        </div>
      </motion.div>

      {itemsBottom.length > 0 && (
        <motion.div style={paused ? undefined : { x: shiftXRev }} className="mt-2">
          <div
            className="ribbon-track-reverse text-[11px] font-semibold tracking-[0.2em] text-[#b3b3b3]/65 uppercase"
            data-paused={paused ? 'true' : 'false'}
          >
            {[0, 1].map((dup) => (
              <span key={dup} className="flex shrink-0 items-center whitespace-nowrap">
                {itemsBottom.map((seg, i) => (
                  <span key={`${dup}-${i}`} className="inline-flex items-center">
                    <span>{seg}</span>
                    <span className="mx-5 inline-block h-1 w-1 rounded-full bg-[#1db954]/80" />
                  </span>
                ))}
              </span>
            ))}
          </div>
        </motion.div>
      )}
    </div>
  );
}
