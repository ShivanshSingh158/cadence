import { useMotionPlayback } from '../context/MotionPlaybackContext';

export function KineticRibbon({ text }: { text: string }) {
  const { isPlaying, prefersReduced } = useMotionPlayback();
  const repeated = Array.from({ length: 4 }, () => text).join('');

  return (
    <div
      aria-hidden="true"
      className="w-full overflow-hidden border-y border-[var(--line-subtle)] bg-[#0c090e]/60 py-3.5"
    >
      <div
        className="ribbon-track font-mono text-[11.5px] font-medium tracking-[0.18em] text-[var(--ink-muted)] uppercase"
        data-paused={!isPlaying || prefersReduced ? 'true' : 'false'}
      >
        <span className="whitespace-nowrap pr-6">{repeated}</span>
        <span className="whitespace-nowrap pr-6">{repeated}</span>
      </div>
    </div>
  );
}
