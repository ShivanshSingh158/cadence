import type { CSSProperties } from 'react';

interface BorderBeamProps {
  className?: string;
  durationSeconds?: number;
  size?: number;
}

/**
 * Magic UI-inspired traveling rim light masked cleanly to a 1px border.
 * Reserved strictly for the Audio<->Video frosted glass frame and Live Release Panel.
 */
export function BorderBeam({ className = '', durationSeconds = 7 }: BorderBeamProps) {
  const style = {
    '--beam-duration': `${durationSeconds}s`,
  } as CSSProperties;

  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none absolute inset-0 rounded-[inherit] p-[1.5px] ${className}`}
      style={{
        WebkitMask:
          'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
        WebkitMaskComposite: 'xor',
        mask: 'linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0)',
        maskComposite: 'exclude',
      }}
    >
      <div
        className="border-beam-spinner absolute -inset-[100%]"
        style={{
          ...style,
          background:
            'conic-gradient(from 0deg, transparent 0deg, transparent 255deg, rgba(168, 85, 247,0.88) 295deg, rgba(30, 215, 96,0.96) 325deg, rgba(30, 215, 96,0.92) 348deg, transparent 360deg)',
        }}
      />
    </div>
  );
}
