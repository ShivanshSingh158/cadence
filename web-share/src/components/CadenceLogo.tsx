import type { CSSProperties } from 'react';

interface CadenceLogoProps {
  className?: string;
  size?: number;
  variant?: 'default' | 'rim';
  style?: CSSProperties;
}

export function CadenceLogo({
  className,
  size = 28,
  variant = 'default',
  style,
}: CadenceLogoProps) {
  if (variant === 'rim') {
    return (
      <svg
        viewBox="0 0 100 100"
        width={size}
        height={size}
        fill="none"
        className={className}
        style={style}
        aria-hidden="true"
      >
        <defs>
          <linearGradient id="cadence-rim-top" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#c084fc" />
            <stop offset="65%" stopColor="#a855f7" />
            <stop offset="100%" stopColor="#1ed760" />
          </linearGradient>
          <linearGradient id="cadence-rim-bottom" x1="0%" y1="100%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#a855f7" />
            <stop offset="100%" stopColor="#e9d5ff" />
          </linearGradient>
        </defs>
        <path
          d="M10,16.5 C10,7.2 20.1,1.6 28.1,6.3 L85.5,39.7 C87.8,41.0 89.4,42.8 90.2,44.8 C75.2,52.8 64.5,60.5 52.8,56.5 C40.5,52.2 31.5,36.8 10,44.5 Z"
          stroke="url(#cadence-rim-top)"
          strokeWidth="2.4"
          fill="rgba(168, 85, 247, 0.16)"
        />
        <path
          d="M10,54.8 C30.8,46.8 40.2,61.6 53.0,66.2 C66.2,70.9 77.2,62.4 90.8,53.8 C90.4,56.8 88.6,59.6 85.5,61.4 L28.1,94.7 C20.1,99.4 10,93.8 10,84.5 Z"
          stroke="url(#cadence-rim-bottom)"
          strokeWidth="2.4"
          fill="rgba(192, 132, 252, 0.14)"
        />
      </svg>
    );
  }

  return (
    <svg
      viewBox="0 0 100 100"
      width={size}
      height={size}
      fill="none"
      className={className}
      style={style}
      aria-hidden="true"
    >
      <path
        d="M10,16.5 C10,7.2 20.1,1.6 28.1,6.3 L85.5,39.7 C87.8,41.0 89.4,42.8 90.2,44.8 C75.2,52.8 64.5,60.5 52.8,56.5 C40.5,52.2 31.5,36.8 10,44.5 Z"
        fill="#A855F7"
      />
      <path
        d="M10,54.8 C30.8,46.8 40.2,61.6 53.0,66.2 C66.2,70.9 77.2,62.4 90.8,53.8 C90.4,56.8 88.6,59.6 85.5,61.4 L28.1,94.7 C20.1,99.4 10,93.8 10,84.5 Z"
        fill="#C084FC"
      />
    </svg>
  );
}
