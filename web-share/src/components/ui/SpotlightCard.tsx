import { useState, type ReactNode, type PointerEvent } from 'react';

interface SpotlightCardProps {
  children: ReactNode;
  className?: string;
  spotlightColor?: string;
  style?: React.CSSProperties;
}

/**
 * Cursor-following violet + cyan-mint radial sheen inside cards.
 * Keeps {children} directly in the card container so flex/grid/gap classes work naturally.
 */
export function SpotlightCard({
  children,
  className = '',
  spotlightColor = 'rgba(192, 132, 252, 0.16)',
  style,
}: SpotlightCardProps) {
  const [pos, setPos] = useState<{ x: number; y: number; active: boolean }>({
    x: 0,
    y: 0,
    active: false,
  });

  const handleMove = (e: PointerEvent<HTMLDivElement>) => {
    if (e.pointerType !== 'mouse') return;
    const rect = e.currentTarget.getBoundingClientRect();
    setPos({
      x: e.clientX - rect.left,
      y: e.clientY - rect.top,
      active: true,
    });
  };

  return (
    <div
      onPointerMove={handleMove}
      onPointerLeave={() => setPos((p) => ({ ...p, active: false }))}
      className={`relative isolate overflow-hidden ${className}`}
      style={style}
    >
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -inset-px -z-10 rounded-[inherit] transition-opacity duration-300"
        style={{
          opacity: pos.active ? 1 : 0,
          background: `radial-gradient(360px circle at ${pos.x}px ${pos.y}px, ${spotlightColor}, rgba(45, 212, 191, 0.06) 44%, transparent 72%)`,
        }}
      />
      {children}
    </div>
  );
}
