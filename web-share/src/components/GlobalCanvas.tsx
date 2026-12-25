import { useEffect, useRef } from 'react';
import { useMotionPlayback } from '../context/MotionPlaybackContext';

/**
 * Fixed global Midnight Rose-Copper atmosphere:
 * fine film grain + slow drifting radial washes + soft pointer spotlight (fine pointers only).
 */
export function GlobalCanvas() {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const spotRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (prefersReduced || typeof window === 'undefined') return;
    if (!window.matchMedia('(pointer: fine)').matches) return;

    let tx = window.innerWidth * 0.5;
    let ty = window.innerHeight * 0.35;
    let cx = tx;
    let cy = ty;
    let rafId = 0;

    const onMove = (e: PointerEvent) => {
      tx = e.clientX;
      ty = e.clientY;
    };

    const tick = () => {
      cx += (tx - cx) * 0.075;
      cy += (ty - cy) * 0.075;
      if (spotRef.current) {
        spotRef.current.style.transform = `translate3d(${cx - 320}px, ${cy - 320}px, 0)`;
      }
      rafId = requestAnimationFrame(tick);
    };

    window.addEventListener('pointermove', onMove, { passive: true });
    rafId = requestAnimationFrame(tick);

    return () => {
      window.removeEventListener('pointermove', onMove);
      cancelAnimationFrame(rafId);
    };
  }, [prefersReduced]);

  return (
    <div aria-hidden="true" className="pointer-events-none fixed inset-0 -z-10 overflow-hidden">
      {/* Drifting Rose nebula */}
      <div
        className={`absolute -right-[12%] -top-[10%] h-[60vw] w-[60vw] max-h-[760px] max-w-[760px] rounded-full ${
          isPlaying && !prefersReduced ? 'drift-a' : ''
        }`}
        style={{
          background:
            'radial-gradient(circle, rgba(244,114,182,0.16) 0%, rgba(244,114,182,0.04) 48%, transparent 72%)',
        }}
      />

      {/* Drifting Warm Copper nebula */}
      <div
        className={`absolute -bottom-[12%] -left-[8%] h-[56vw] w-[56vw] max-h-[700px] max-w-[700px] rounded-full ${
          isPlaying && !prefersReduced ? 'drift-b' : ''
        }`}
        style={{
          background:
            'radial-gradient(circle, rgba(251,146,60,0.13) 0%, rgba(251,146,60,0.03) 50%, transparent 74%)',
        }}
      />

      {/* Soft cursor-tracking spotlight (desktop only) */}
      {!prefersReduced && (
        <div
          ref={spotRef}
          className="hidden h-[640px] w-[640px] rounded-full opacity-80 lg:block"
          style={{
            background:
              'radial-gradient(circle, rgba(244,114,182,0.09) 0%, rgba(251,146,60,0.03) 45%, transparent 70%)',
            willChange: 'transform',
          }}
        />
      )}

      {/* Global ultra-fine film grain */}
      <div className="studio-grain absolute inset-0 opacity-[0.05] mix-blend-soft-light" />
    </div>
  );
}
