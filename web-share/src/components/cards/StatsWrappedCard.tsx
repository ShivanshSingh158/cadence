import { NumberTicker } from '../ui/NumberTicker';

export function StatsWrappedCard() {
  return (
    <div className="grid h-full grid-cols-1 items-center gap-8 md:grid-cols-[1fr_1fr] md:gap-12">
      <div className="relative z-10 flex items-center justify-center">
        <div
          className="w-full max-w-[380px] -rotate-1 rounded-[22px] bg-[#f4f3ef] p-6 text-[#111018]"
          style={{ boxShadow: '0 24px 48px rgba(34, 62, 0, 0.36)' }}
        >
          <div className="relative mb-6 h-24 overflow-hidden rounded-xl bg-[#111018]">
            <svg viewBox="0 0 360 96" className="h-full w-full" aria-hidden="true">
              <rect x="0" y="14" width="360" height="10" fill="#a855f7" opacity="0.88" />
              <rect x="0" y="36" width="360" height="10" fill="#c084fc" opacity="0.72" />
              <rect x="0" y="58" width="360" height="10" fill="#1ed760" opacity="0.82" />
              <path
                d="M-10 74 Q 80 18, 175 56 T 370 30"
                fill="none"
                stroke="#f4f3ef"
                strokeWidth="2.5"
              />
              <path
                d="M-10 42 Q 110 88, 220 34 T 370 68"
                fill="none"
                stroke="#111018"
                strokeWidth="2"
              />
            </svg>
          </div>

          <div className="grid grid-cols-2 gap-4 text-[12px] font-semibold text-[#3f3c4c]">
            <div>
              <div>Top Artists</div>
              <div className="mt-2 h-2 w-24 rounded-full bg-[#111018]/15" />
              <div className="mt-1.5 h-2 w-20 rounded-full bg-[#111018]/12" />
            </div>
            <div>
              <div>Top Songs</div>
              <div className="mt-2 h-2 w-24 rounded-full bg-[#111018]/15" />
              <div className="mt-1.5 h-2 w-16 rounded-full bg-[#111018]/12" />
            </div>
          </div>

          <div className="mt-6 border-t border-[#111018]/10 pt-4">
            <div className="text-[12px] font-semibold text-[#3f3c4c]">Minutes listened</div>
            <div className="mt-1 text-[42px] font-extrabold leading-none tracking-[-0.04em] text-[#111018]">
              <NumberTicker value={92876} start={92100} durationMs={1600} />
            </div>
          </div>
        </div>
      </div>

      <div className="relative z-10 flex flex-col gap-3">
        <h3 className="text-[clamp(28px,3.8vw,40px)] font-extrabold leading-[1.08] tracking-[-0.03em] text-white">
          Your listening year, kept private
        </h3>
        <p className="max-w-[400px] text-[16px] leading-[1.55] text-white/90">
          See your top artists, favorite songs, and weekly streaks — all calculated right on your own phone.
        </p>
      </div>
    </div>
  );
}
