import { useEffect, useState } from 'react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';

const GLYPHS = '+/—·#=01';

interface GlyphScrambleTextProps {
  text: string;
  className?: string;
}

export function GlyphScrambleText({ text, className = '' }: GlyphScrambleTextProps) {
  const { prefersReduced } = useMotionPlayback();
  const [display, setDisplay] = useState(text);

  useEffect(() => {
    if (prefersReduced) {
      setDisplay(text);
      return;
    }

    let frame = 0;
    const totalFrames = 26;
    const id = window.setInterval(() => {
      frame += 1;
      const revealed = Math.floor((frame / totalFrames) * text.length);
      const next = text
        .split('')
        .map((ch, idx) => {
          if (ch === ' ' || ch === '.' || ch === ',') return ch;
          if (idx < revealed) return ch;
          return GLYPHS[(idx + frame * 3) % GLYPHS.length];
        })
        .join('');
      setDisplay(next);
      if (frame >= totalFrames) {
        setDisplay(text);
        window.clearInterval(id);
      }
    }, 30);

    return () => window.clearInterval(id);
  }, [text, prefersReduced]);

  return <span className={className}>{display}</span>;
}
